package com.example.portal

import android.annotation.SuppressLint
import android.content.Context
import android.webkit.CookieManager
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import com.example.security.PortalCredentials
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject

enum class SyncProgressStep(val label: String) {
    IDLE(""),
    CONNECTING("Connecting to college portal..."),
    SIGNING_IN("Signing in with saved credentials..."),
    FINDING_ATTENDANCE("Opening your attendance section..."),
    EXTRACTING("Extracting attendance records..."),
    SUCCESS("Attendance synced"),
    ERROR("Background sync paused"),
}

sealed class HeadlessSyncResult {
    data class Success(
        val subjects: List<ExtractedSubjectCandidate>,
        val resolvedUrl: String,
    ) : HeadlessSyncResult()

    data class Failure(val reason: String) : HeadlessSyncResult()
}

object PortalAutoLoginScripts {

    fun buildFillAndSubmitJs(studentId: String, password: String): String {
        val safeId = JSONObject.quote(studentId)
        val safePw = JSONObject.quote(password)
        return """
            (function() {
                try {
                    function setNativeValue(el, val) {
                        var descriptor = Object.getOwnPropertyDescriptor(window.HTMLInputElement.prototype, 'value');
                        if (descriptor && descriptor.set) {
                            descriptor.set.call(el, val);
                        } else {
                            el.value = val;
                        }
                        el.dispatchEvent(new Event('input', { bubbles: true }));
                        el.dispatchEvent(new Event('change', { bubbles: true }));
                    }

                    function isVisible(el) {
                        if (!el) return false;
                        var style = window.getComputedStyle(el);
                        return style && style.display !== 'none' && style.visibility !== 'hidden' && !el.disabled;
                    }

                    function collectDocs(root) {
                        var docs = [root];
                        var frames = root.querySelectorAll('iframe, frame');
                        for (var i = 0; i < frames.length; i++) {
                            try {
                                var cd = frames[i].contentDocument || (frames[i].contentWindow && frames[i].contentWindow.document);
                                if (cd) docs = docs.concat(collectDocs(cd));
                            } catch (e) {}
                        }
                        return docs;
                    }

                    var docs = collectDocs(document);
                    for (var d = 0; d < docs.length; d++) {
                        var doc = docs[d];
                        var pwInputs = doc.querySelectorAll('input[type="password"]');
                        var pwField = null;
                        for (var p = 0; p < pwInputs.length; p++) {
                            if (isVisible(pwInputs[p])) {
                                pwField = pwInputs[p];
                                break;
                            }
                        }
                        if (!pwField) continue;

                        var scope = pwField.form || doc;
                        var textInputs = scope.querySelectorAll('input[type="text"], input[type="email"], input[type="tel"], input:not([type])');
                        var userField = null;
                        var bestScore = -1;
                        for (var u = 0; u < textInputs.length; u++) {
                            var inp = textInputs[u];
                            if (!isVisible(inp) || inp === pwField) continue;
                            var meta = ((inp.name || '') + ' ' + (inp.id || '') + ' ' + (inp.placeholder || '')).toLowerCase();
                            if (/captcha|otp|search/.test(meta)) continue;
                            var score = 1;
                            if (/user|roll|reg|enroll|student|login|email|uid|id/.test(meta)) score = 10;
                            if (score > bestScore) {
                                bestScore = score;
                                userField = inp;
                            }
                        }

                        if (!userField) continue;

                        setNativeValue(userField, $safeId);
                        setNativeValue(pwField, $safePw);

                        var submitBtn = scope.querySelector('button[type="submit"], input[type="submit"], button:not([type="button"]):not([type="reset"])');
                        if (!submitBtn) {
                            var allBtns = scope.querySelectorAll('button, input[type="button"], a[role="button"]');
                            for (var b = 0; b < allBtns.length; b++) {
                                var txt = (allBtns[b].innerText || allBtns[b].value || '').toLowerCase();
                                if (/login|sign in|submit|log in/.test(txt)) {
                                    submitBtn = allBtns[b];
                                    break;
                                }
                            }
                        }

                        if (submitBtn) {
                            submitBtn.click();
                            return 'SUBMITTED';
                        } else if (pwField.form) {
                            pwField.form.submit();
                            return 'SUBMITTED';
                        }
                    }
                    return 'NO_FORM';
                } catch (e) {
                    return 'ERROR';
                }
            })();
        """.trimIndent()
    }

    val CHECK_LOGIN_ERROR_JS: String = """
        (function() {
            try {
                var body = (document.body && document.body.innerText || '').toLowerCase();
                var hasPwField = !!document.querySelector('input[type="password"]');
                if (!hasPwField) return 'LOGGED_IN';
                if (/invalid.*password|incorrect.*password|wrong.*credentials|authentication failed|invalid user|invalid login/.test(body)) {
                    return 'INVALID_CREDENTIALS';
                }
                if (/captcha|enter code|verification code|otp/.test(body)) {
                    return 'CAPTCHA_REQUIRED';
                }
                return 'STILL_ON_LOGIN';
            } catch (e) {
                return 'UNKNOWN';
            }
        })();
    """.trimIndent()

    val NAVIGATE_ATTENDANCE_JS: String = """
        (function() {
            try {
                function collectDocs(root) {
                    var docs = [root];
                    var frames = root.querySelectorAll('iframe, frame');
                    for (var i = 0; i < frames.length; i++) {
                        try {
                            var cd = frames[i].contentDocument || (frames[i].contentWindow && frames[i].contentWindow.document);
                            if (cd) docs = docs.concat(collectDocs(cd));
                        } catch (e) {}
                    }
                    return docs;
                }

                var docs = collectDocs(document);
                var bestEl = null;
                var bestScore = 0;

                for (var d = 0; d < docs.length; d++) {
                    var els = docs[d].querySelectorAll('a, button, [role="menuitem"], .nav-link, li');
                    for (var i = 0; i < els.length; i++) {
                        var el = els[i];
                        var text = (el.innerText || el.textContent || '').replace(/\s+/g, ' ').trim().toLowerCase();
                        var href = (el.getAttribute && (el.getAttribute('href') || '')).toLowerCase();
                        if (!text && !href) continue;
                        if (text.length > 60) continue;
                        if (/logout|sign out|password|profile|fee|exam/.test(text) && !/attend/.test(text)) continue;

                        var score = 0;
                        if (text === 'attendance' || text === 'my attendance' || text === 'view attendance') score = 20;
                        else if (/attendance/.test(text)) score = 15;
                        else if (/attend/.test(href)) score = 10;

                        if (score > bestScore) {
                            bestScore = score;
                            bestEl = el;
                        }
                    }
                }

                if (bestEl) {
                    var targetHref = bestEl.getAttribute && bestEl.getAttribute('href');
                    bestEl.click();
                    if (targetHref && targetHref !== '#' && targetHref.indexOf('javascript:') !== 0) {
                        return 'CLICKED:' + bestEl.href;
                    }
                    return 'CLICKED';
                }
                return 'NOT_FOUND';
            } catch (e) {
                return 'ERROR';
            }
        })();
    """.trimIndent()
}

class HeadlessPortalSyncEngine(private val context: Context) {

    @SuppressLint("SetJavaScriptEnabled")
    suspend fun sync(
        credentials: PortalCredentials,
        onStep: (SyncProgressStep) -> Unit = {},
    ): HeadlessSyncResult {
        val loginUrl = SmartTableExtractor.normalizePortalUrl(credentials.loginUrl)
        if (loginUrl.isBlank()) {
            return HeadlessSyncResult.Failure("Portal URL is invalid.")
        }

        val result = withTimeoutOrNull(SYNC_TIMEOUT_MS) {
            withContext(Dispatchers.Main) {
                val webView = try {
                    WebView(context.applicationContext)
                } catch (t: Throwable) {
                    return@withContext HeadlessSyncResult.Failure(
                        "System WebView is unavailable on this device: ${t.message ?: "init error"}"
                    )
                }
                var pageFinishedSignal = CompletableDeferred<String>()
                var lastError: String? = null

                try {
                    CookieManager.getInstance().setAcceptCookie(true)
                    CookieManager.getInstance().setAcceptThirdPartyCookies(webView, true)
                    webView.settings.apply {
                        javaScriptEnabled = true
                        domStorageEnabled = true
                        loadWithOverviewMode = true
                        useWideViewPort = true
                        mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                    }

                    webView.webViewClient = object : WebViewClient() {
                        override fun onPageFinished(view: WebView?, url: String?) {
                            val resolved = url.orEmpty()
                            if (!pageFinishedSignal.isCompleted) {
                                pageFinishedSignal.complete(resolved)
                            }
                        }

                        override fun onReceivedError(
                            view: WebView?,
                            request: WebResourceRequest?,
                            error: WebResourceError?,
                        ) {
                            if (request?.isForMainFrame == true) {
                                lastError = error?.description?.toString() ?: "Network error"
                                if (!pageFinishedSignal.isCompleted) {
                                    pageFinishedSignal.complete("")
                                }
                            }
                        }
                    }

                    onStep(SyncProgressStep.CONNECTING)
                    webView.loadUrl(loginUrl)
                    pageFinishedSignal.await()
                    if (lastError != null) {
                        return@withContext HeadlessSyncResult.Failure("Couldn't reach portal: $lastError")
                    }
                    delay(900)

                    // Step 1: Attempt auto-login if login form is present
                    onStep(SyncProgressStep.SIGNING_IN)
                    val loginAction = evalJs(
                        webView,
                        PortalAutoLoginScripts.buildFillAndSubmitJs(
                            studentId = credentials.studentId,
                            password = credentials.password,
                        ),
                    ).trim('"')

                    if (loginAction == "SUBMITTED") {
                        pageFinishedSignal = CompletableDeferred()
                        withTimeoutOrNull(10_000L) {
                            pageFinishedSignal.await()
                        }
                        delay(1_800)
                    }

                    // Check for explicit login rejection or CAPTCHA
                    val loginState = evalJs(webView, PortalAutoLoginScripts.CHECK_LOGIN_ERROR_JS).trim('"')
                    when (loginState) {
                        "INVALID_CREDENTIALS" -> {
                            return@withContext HeadlessSyncResult.Failure(
                                "Portal rejected your student ID or password. Update credentials in Portal Setup."
                            )
                        }
                        "CAPTCHA_REQUIRED" -> {
                            return@withContext HeadlessSyncResult.Failure(
                                "Portal requested a CAPTCHA or OTP. Open Live Portal View once to sign in."
                            )
                        }
                    }

                    // Step 2: Try extracting directly if post-login landing page already shows attendance
                    onStep(SyncProgressStep.EXTRACTING)
                    val initialRaw = evalJs(webView, SmartTableExtractor.EXTRACTION_JS)
                    val initialParsed = SmartTableExtractor.parseExtractionResult(initialRaw)
                    if (initialParsed.isNotEmpty()) {
                        onStep(SyncProgressStep.SUCCESS)
                        return@withContext HeadlessSyncResult.Success(
                            subjects = initialParsed,
                            resolvedUrl = webView.url ?: loginUrl,
                        )
                    }

                    // Step 3: Navigate to direct attendance URL or click Attendance nav link
                    onStep(SyncProgressStep.FINDING_ATTENDANCE)
                    val directAttendanceUrl = SmartTableExtractor.normalizePortalUrl(credentials.attendanceUrl)
                    if (directAttendanceUrl.isNotBlank()) {
                        pageFinishedSignal = CompletableDeferred()
                        webView.loadUrl(directAttendanceUrl)
                        withTimeoutOrNull(10_000L) { pageFinishedSignal.await() }
                        delay(1_500)
                    } else {
                        val navResult = evalJs(webView, PortalAutoLoginScripts.NAVIGATE_ATTENDANCE_JS).trim('"')
                        if (navResult.startsWith("CLICKED")) {
                            pageFinishedSignal = CompletableDeferred()
                            withTimeoutOrNull(10_000L) { pageFinishedSignal.await() }
                            delay(1_800)
                        }
                    }

                    onStep(SyncProgressStep.EXTRACTING)
                    val finalRaw = evalJs(webView, SmartTableExtractor.EXTRACTION_JS)
                    val finalParsed = SmartTableExtractor.parseExtractionResult(finalRaw)
                    if (finalParsed.isNotEmpty()) {
                        onStep(SyncProgressStep.SUCCESS)
                        HeadlessSyncResult.Success(
                            subjects = finalParsed,
                            resolvedUrl = webView.url ?: loginUrl,
                        )
                    } else {
                        val reason = if (loginState == "STILL_ON_LOGIN") {
                            "Auto-login couldn't locate the submit flow. Try adding your direct Attendance URL or check Live Portal View."
                        } else {
                            "Signed in, but no attendance table was detected automatically. Add your direct Attendance URL in Portal Setup."
                        }
                        HeadlessSyncResult.Failure(reason)
                    }
                } finally {
                    webView.stopLoading()
                    webView.destroy()
                }
            }
        }

        return result ?: HeadlessSyncResult.Failure("Portal sync timed out. Check your internet connection and retry.")
    }

    private suspend fun evalJs(webView: WebView, script: String): String {
        val deferred = CompletableDeferred<String>()
        webView.evaluateJavascript(script) { value ->
            deferred.complete(value ?: "null")
        }
        return deferred.await()
    }

    companion object {
        private const val SYNC_TIMEOUT_MS = 35_000L
    }
}
