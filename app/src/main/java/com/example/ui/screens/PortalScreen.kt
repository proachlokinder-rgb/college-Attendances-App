package com.example.ui.screens

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.local.PortalBookmarkEntity
import com.example.domain.AttendanceCalculator
import com.example.portal.ExtractedSubjectCandidate
import com.example.portal.SmartTableExtractor
import com.example.portal.SyncProgressStep
import com.example.ui.AttendanceUiState
import com.example.ui.theme.LocalAttendanceColors
import java.util.Locale

@Composable
fun PortalScreen(
    uiState: AttendanceUiState,
    onBackToDashboard: () -> Unit,
    onSaveCredentialsAndSync: (loginUrl: String, attendanceUrl: String, studentId: String, password: String) -> Unit,
    onSyncNow: () -> Unit,
    onClearCredentials: () -> Unit,
    onToggleAutoSyncOnLaunch: (Boolean) -> Unit,
    onTogglePeriodicSync: (Boolean) -> Unit,
    onUpdateSyncIntervalHours: (Int) -> Unit,
    onStartExtraction: () -> Unit,
    onExtractionCompleted: (String?, String) -> Unit,
    onToggleCandidate: (String) -> Unit,
    onUpdateCandidate: (String, String, Int, Int) -> Unit,
    onDismissExtraction: () -> Unit,
    onConfirmImport: (replaceExistingPortal: Boolean) -> Unit,
    onSaveBookmark: (url: String, title: String?) -> Unit,
    onDeleteBookmark: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    var showLiveBrowser by remember { mutableStateOf(false) }

    if (!showLiveBrowser) {
        BackHandler(onBack = onBackToDashboard)

        PortalAutoSyncSetupView(
            uiState = uiState,
            onSaveCredentialsAndSync = onSaveCredentialsAndSync,
            onSyncNow = onSyncNow,
            onClearCredentials = onClearCredentials,
            onToggleAutoSyncOnLaunch = onToggleAutoSyncOnLaunch,
            onTogglePeriodicSync = onTogglePeriodicSync,
            onUpdateSyncIntervalHours = onUpdateSyncIntervalHours,
            onOpenLiveBrowser = { showLiveBrowser = true },
            modifier = modifier,
        )
    } else {
        LivePortalBrowserView(
            uiState = uiState,
            onExitLiveBrowser = { showLiveBrowser = false },
            onStartExtraction = onStartExtraction,
            onExtractionCompleted = onExtractionCompleted,
            onToggleCandidate = onToggleCandidate,
            onUpdateCandidate = onUpdateCandidate,
            onDismissExtraction = onDismissExtraction,
            onConfirmImport = onConfirmImport,
            onSaveBookmark = onSaveBookmark,
            onDeleteBookmark = onDeleteBookmark,
            modifier = modifier,
        )
    }
}

@Composable
private fun PortalAutoSyncSetupView(
    uiState: AttendanceUiState,
    onSaveCredentialsAndSync: (loginUrl: String, attendanceUrl: String, studentId: String, password: String) -> Unit,
    onSyncNow: () -> Unit,
    onClearCredentials: () -> Unit,
    onToggleAutoSyncOnLaunch: (Boolean) -> Unit,
    onTogglePeriodicSync: (Boolean) -> Unit,
    onUpdateSyncIntervalHours: (Int) -> Unit,
    onOpenLiveBrowser: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val focusManager = LocalFocusManager.current
    val statusColors = LocalAttendanceColors.current

    var loginUrl by remember(uiState.savedPortal.loginUrl) {
        mutableStateOf(
            uiState.savedPortal.loginUrl.ifBlank { uiState.settings.activePortalUrl }
        )
    }
    var attendanceUrl by remember(uiState.savedPortal.attendanceUrl) {
        mutableStateOf(uiState.savedPortal.attendanceUrl)
    }
    var studentId by remember(uiState.savedPortal.studentId) {
        mutableStateOf(uiState.savedPortal.studentId)
    }
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 640.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = "College Portal Auto-Sync",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                text = "Save your college website, student ID, and password once. Attend75 encrypts your credentials on-device and fetches your attendance silently in the background.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            // Sync Status Card (Live Progress or Last Result)
            if (uiState.isBackgroundSyncing || uiState.settings.lastSyncStatusMessage.isNotBlank() || !uiState.backgroundSyncError.isNullOrBlank()) {
                val isError = !uiState.isBackgroundSyncing && (!uiState.backgroundSyncError.isNullOrBlank() || !uiState.settings.lastSyncSucceeded)
                val bg = when {
                    uiState.isBackgroundSyncing -> MaterialTheme.colorScheme.primaryContainer
                    isError -> statusColors.warningContainer
                    else -> statusColors.safeContainer
                }
                val fg = when {
                    uiState.isBackgroundSyncing -> MaterialTheme.colorScheme.onPrimaryContainer
                    isError -> statusColors.onWarningContainer
                    else -> statusColors.onSafeContainer
                }
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = bg,
                    modifier = Modifier.fillMaxWidth().testTag("portal_sync_status_card"),
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        if (uiState.isBackgroundSyncing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        } else {
                            Icon(
                                imageVector = if (isError) Icons.Filled.ErrorOutline else Icons.Filled.CheckCircle,
                                contentDescription = null,
                                tint = fg,
                            )
                        }
                        val statusText = when {
                            uiState.isBackgroundSyncing -> uiState.syncStep.label
                            !uiState.backgroundSyncError.isNullOrBlank() -> uiState.backgroundSyncError
                            else -> uiState.settings.lastSyncStatusMessage
                        }
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = fg,
                        )
                    }
                }
            }

            // Encrypted Credentials Form Card
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, statusColors.cardBorder),
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = if (uiState.savedPortal.hasCredentials) {
                                "Saved Student Credentials (Encrypted)"
                            } else {
                                "Student Login Credentials"
                            },
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }

                    OutlinedTextField(
                        value = loginUrl,
                        onValueChange = { loginUrl = it },
                        label = { Text("College Portal Login URL") },
                        placeholder = { Text("https://erp.yourcollege.edu/login") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Uri,
                            imeAction = ImeAction.Next,
                        ),
                        modifier = Modifier.fillMaxWidth().testTag("setup_login_url_input"),
                    )

                    OutlinedTextField(
                        value = attendanceUrl,
                        onValueChange = { attendanceUrl = it },
                        label = { Text("Attendance Page URL (Optional)") },
                        placeholder = { Text("Leave blank to auto-detect from menu") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Uri,
                            imeAction = ImeAction.Next,
                        ),
                        modifier = Modifier.fillMaxWidth().testTag("setup_attendance_url_input"),
                    )

                    OutlinedTextField(
                        value = studentId,
                        onValueChange = { studentId = it },
                        label = { Text("Student ID / Roll No. / Username") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                        modifier = Modifier.fillMaxWidth().testTag("setup_student_id_input"),
                    )

                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = {
                            Text(
                                if (uiState.savedPortal.hasCredentials) {
                                    "Password (re-enter to update)"
                                } else {
                                    "Portal Password"
                                }
                            )
                        },
                        singleLine = true,
                        visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { showPassword = !showPassword }) {
                                Icon(
                                    imageVector = if (showPassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                    contentDescription = if (showPassword) "Hide password" else "Show password",
                                )
                            }
                        },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Password,
                            imeAction = ImeAction.Done,
                        ),
                        keyboardActions = KeyboardActions(
                            onDone = { focusManager.clearFocus() },
                        ),
                        modifier = Modifier.fillMaxWidth().testTag("setup_password_input"),
                    )

                    Button(
                        onClick = {
                            focusManager.clearFocus()
                            onSaveCredentialsAndSync(loginUrl, attendanceUrl, studentId, password)
                            password = ""
                        },
                        enabled = !uiState.isBackgroundSyncing &&
                            loginUrl.isNotBlank() &&
                            studentId.isNotBlank() &&
                            password.isNotBlank(),
                        modifier = Modifier.fillMaxWidth().testTag("save_and_sync_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Sync,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            if (uiState.isBackgroundSyncing) "Syncing..."
                            else "Save Credentials & Sync Now"
                        )
                    }

                    if (uiState.savedPortal.hasCredentials) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            OutlinedButton(
                                onClick = onSyncNow,
                                enabled = !uiState.isBackgroundSyncing,
                                modifier = Modifier.weight(1f).testTag("saved_sync_now_button"),
                            ) {
                                Text("Sync Saved Login")
                            }
                            OutlinedButton(
                                onClick = onClearCredentials,
                                enabled = !uiState.isBackgroundSyncing,
                                modifier = Modifier.weight(1f).testTag("clear_credentials_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.DeleteOutline,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Clear Login")
                            }
                        }
                    }
                }
            }

            // Background Schedule Card
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, statusColors.cardBorder),
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = "Automatic Refresh Schedule",
                        style = MaterialTheme.typography.titleMedium,
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                            Text("Sync on app launch", style = MaterialTheme.typography.bodyLarge)
                            Text(
                                "Quietly refreshes attendance when you open Attend75",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = uiState.settings.autoSyncOnLaunch,
                            onCheckedChange = onToggleAutoSyncOnLaunch,
                            modifier = Modifier.testTag("auto_sync_launch_switch"),
                        )
                    }

                    HorizontalDivider()

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                            Text("Periodic background sync", style = MaterialTheme.typography.bodyLarge)
                            Text(
                                "Checks portal automatically and notifies if attendance drops below ${uiState.settings.thresholdPercent.toInt()}%",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = uiState.settings.periodicSyncEnabled,
                            onCheckedChange = onTogglePeriodicSync,
                            modifier = Modifier.testTag("periodic_sync_switch"),
                        )
                    }

                    if (uiState.settings.periodicSyncEnabled) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Every:",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            listOf(3, 6, 12).forEach { hours ->
                                FilterChip(
                                    selected = uiState.settings.syncIntervalHours == hours,
                                    onClick = { onUpdateSyncIntervalHours(hours) },
                                    label = { Text("${hours}h") },
                                )
                            }
                        }
                    }
                }
            }

            // Live Portal Browser Fallback
            OutlinedButton(
                onClick = onOpenLiveBrowser,
                modifier = Modifier.fillMaxWidth().testTag("open_live_browser_button"),
            ) {
                Icon(
                    imageVector = Icons.Filled.Language,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Open Live Portal View (Manual Fallback)")
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun LivePortalBrowserView(
    uiState: AttendanceUiState,
    onExitLiveBrowser: () -> Unit,
    onStartExtraction: () -> Unit,
    onExtractionCompleted: (String?, String) -> Unit,
    onToggleCandidate: (String) -> Unit,
    onUpdateCandidate: (String, String, Int, Int) -> Unit,
    onDismissExtraction: () -> Unit,
    onConfirmImport: (replaceExistingPortal: Boolean) -> Unit,
    onSaveBookmark: (url: String, title: String?) -> Unit,
    onDeleteBookmark: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current

    val webView = remember {
        WebView(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            )
            CookieManager.getInstance().setAcceptCookie(true)
            CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                loadWithOverviewMode = true
                useWideViewPort = true
                builtInZoomControls = true
                displayZoomControls = false
                mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
            }
        }
    }

    var urlInput by remember {
        mutableStateOf(
            uiState.savedPortal.loginUrl.ifBlank { uiState.settings.activePortalUrl }
        )
    }
    var currentLoadedUrl by remember {
        mutableStateOf(
            uiState.savedPortal.loginUrl.ifBlank { uiState.settings.activePortalUrl }
        )
    }
    var currentPageTitle by remember { mutableStateOf("") }
    var loadProgress by remember { mutableIntStateOf(100) }
    var isLoading by remember { mutableStateOf(false) }
    var canGoBack by remember { mutableStateOf(false) }
    var pageError by remember { mutableStateOf<String?>(null) }

    DisposableEffect(webView) {
        webView.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                loadProgress = newProgress
            }

            override fun onReceivedTitle(view: WebView?, title: String?) {
                if (!title.isNullOrBlank()) {
                    currentPageTitle = title
                }
            }
        }
        webView.webViewClient = object : WebViewClient() {
            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                isLoading = true
                pageError = null
                if (!url.isNullOrBlank()) {
                    currentLoadedUrl = url
                    urlInput = url
                }
                canGoBack = view?.canGoBack() == true
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                isLoading = false
                if (!url.isNullOrBlank()) {
                    currentLoadedUrl = url
                    urlInput = url
                }
                canGoBack = view?.canGoBack() == true
            }

            override fun onReceivedError(
                view: WebView?,
                request: WebResourceRequest?,
                error: WebResourceError?,
            ) {
                if (request?.isForMainFrame == true) {
                    isLoading = false
                    pageError = error?.description?.toString() ?: "Unable to load portal page."
                }
            }
        }
        onDispose {
            webView.stopLoading()
            webView.destroy()
        }
    }

    LaunchedEffect(currentLoadedUrl) {
        if (currentLoadedUrl.isNotBlank() && webView.url.isNullOrBlank()) {
            val normalized = SmartTableExtractor.normalizePortalUrl(currentLoadedUrl)
            if (normalized.isNotBlank()) {
                webView.loadUrl(normalized)
            }
        }
    }

    BackHandler {
        if (webView.canGoBack()) {
            webView.goBack()
        } else {
            onExitLiveBrowser()
        }
    }

    fun navigateTo(rawUrl: String) {
        val normalized = SmartTableExtractor.normalizePortalUrl(rawUrl)
        if (normalized.isNotBlank()) {
            focusManager.clearFocus()
            pageError = null
            urlInput = normalized
            currentLoadedUrl = normalized
            webView.loadUrl(normalized)
            onSaveBookmark(normalized, null)
        }
    }

    val isBookmarked = remember(currentLoadedUrl, uiState.bookmarks) {
        uiState.bookmarks.any { it.url == currentLoadedUrl }
    }

    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            Surface(
                tonalElevation = 2.dp,
                color = MaterialTheme.colorScheme.surface,
            ) {
                Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        IconButton(
                            onClick = {
                                if (webView.canGoBack()) webView.goBack() else onExitLiveBrowser()
                            },
                            modifier = Modifier.testTag("portal_back_button"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back",
                            )
                        }

                        OutlinedTextField(
                            value = urlInput,
                            onValueChange = { urlInput = it },
                            placeholder = { Text("Enter college student portal URL") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Uri,
                                imeAction = ImeAction.Go,
                            ),
                            keyboardActions = KeyboardActions(
                                onGo = { navigateTo(urlInput) },
                            ),
                            modifier = Modifier.weight(1f).testTag("portal_url_input"),
                        )

                        IconButton(
                            onClick = {
                                if (currentLoadedUrl.isNotBlank()) {
                                    val existing = uiState.bookmarks.find { it.url == currentLoadedUrl }
                                    if (existing != null) {
                                        onDeleteBookmark(existing.id)
                                    } else {
                                        onSaveBookmark(currentLoadedUrl, currentPageTitle.ifBlank { null })
                                    }
                                }
                            },
                            enabled = currentLoadedUrl.isNotBlank(),
                        ) {
                            Icon(
                                imageVector = if (isBookmarked) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                                contentDescription = "Bookmark college portal",
                            )
                        }

                        IconButton(
                            onClick = {
                                if (currentLoadedUrl.isNotBlank()) {
                                    webView.reload()
                                } else {
                                    navigateTo(urlInput)
                                }
                            },
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Refresh,
                                contentDescription = "Reload portal page",
                            )
                        }

                        IconButton(onClick = onExitLiveBrowser) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Close live portal view",
                            )
                        }
                    }

                    if (uiState.bookmarks.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            uiState.bookmarks.forEach { bookmark: PortalBookmarkEntity ->
                                FilterChip(
                                    selected = currentLoadedUrl == bookmark.url,
                                    onClick = { navigateTo(bookmark.url) },
                                    label = {
                                        Text(
                                            text = bookmark.title,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    },
                                )
                            }
                        }
                    }
                }
            }

            if (isLoading && loadProgress in 1..99) {
                LinearProgressIndicator(
                    progress = { loadProgress / 100f },
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                AndroidView(
                    factory = {
                        (webView.parent as? ViewGroup)?.removeView(webView)
                        webView
                    },
                    onRelease = { view ->
                        (view.parent as? ViewGroup)?.removeView(view)
                    },
                    modifier = Modifier.fillMaxSize().testTag("portal_webview"),
                )

                pageError?.let { err ->
                    Surface(
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                text = "Couldn't open this portal page",
                                style = MaterialTheme.typography.titleLarge,
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = err,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            Button(onClick = { webView.reload() }) {
                                Text("Retry")
                            }
                        }
                    }
                }
            }
        }

        if (currentLoadedUrl.isNotBlank()) {
            ExtendedFloatingActionButton(
                onClick = {
                    onStartExtraction()
                    webView.evaluateJavascript(SmartTableExtractor.EXTRACTION_JS) { result ->
                        onExtractionCompleted(result, currentLoadedUrl)
                    }
                },
                icon = {
                    if (uiState.isExtracting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Filled.DocumentScanner,
                            contentDescription = "Scan attendance table",
                        )
                    }
                },
                text = {
                    Text(if (uiState.isExtracting) "Scanning..." else "Scan Attendance")
                },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(16.dp)
                    .testTag("scan_attendance_fab"),
            )
        }
    }

    uiState.extractedCandidates?.let { candidates ->
        ExtractionPreviewSheet(
            candidates = candidates,
            threshold = uiState.settings.thresholdPercent,
            onToggle = onToggleCandidate,
            onUpdate = onUpdateCandidate,
            onDismiss = onDismissExtraction,
            onConfirm = onConfirmImport,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ExtractionPreviewSheet(
    candidates: List<ExtractedSubjectCandidate>,
    threshold: Float,
    onToggle: (String) -> Unit,
    onUpdate: (String, String, Int, Int) -> Unit,
    onDismiss: () -> Unit,
    onConfirm: (replaceExistingPortal: Boolean) -> Unit,
) {
    var replaceExisting by remember { mutableStateOf(true) }
    var editingCandidate by remember { mutableStateOf<ExtractedSubjectCandidate?>(null) }
    val statusColors = LocalAttendanceColors.current

    val selected = candidates.filter { it.selected }
    val totalAtt = selected.sumOf { it.attended }
    val totalCls = selected.sumOf { it.total }
    val previewPct = AttendanceCalculator.computePercentage(totalAtt, totalCls)

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = "Detected ${candidates.size} Courses",
                        style = MaterialTheme.typography.titleLarge,
                    )
                    Text(
                        text = "Preview overall: ${String.format(Locale.US, "%.1f%%", previewPct)} ($totalAtt/$totalCls)",
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (previewPct < threshold && totalCls > 0) statusColors.danger else statusColors.safe,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Filled.Close, contentDescription = "Close preview")
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxWidth().height(260.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 4.dp),
            ) {
                items(candidates, key = { it.tempId }) { item ->
                    val pct = AttendanceCalculator.computePercentage(item.attended, item.total)
                    val isLow = pct < threshold
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        border = BorderStroke(
                            1.dp,
                            if (item.selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
                            else MaterialTheme.colorScheme.outline,
                        ),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(
                                checked = item.selected,
                                onCheckedChange = { onToggle(item.tempId) },
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "${item.attended}/${item.total} (${String.format(Locale.US, "%.1f%%", pct)})",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isLow) statusColors.danger else statusColors.safe,
                                )
                            }
                            IconButton(onClick = { editingCandidate = item }) {
                                Icon(Icons.Filled.Edit, contentDescription = "Edit extracted row")
                            }
                        }
                    }
                }
            }

            HorizontalDivider()

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Replace previously synced portal courses",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f),
                )
                Switch(
                    checked = replaceExisting,
                    onCheckedChange = { replaceExisting = it },
                )
            }

            Button(
                onClick = { onConfirm(replaceExisting) },
                enabled = selected.isNotEmpty(),
                modifier = Modifier.fillMaxWidth().testTag("confirm_portal_import_button"),
            ) {
                Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Save & Sync ${selected.size} Courses")
            }
        }
    }

    editingCandidate?.let { target ->
        var name by remember(target.tempId) { mutableStateOf(target.name) }
        var att by remember(target.tempId) { mutableStateOf(target.attended.toString()) }
        var tot by remember(target.tempId) { mutableStateOf(target.total.toString()) }
        AlertDialog(
            onDismissRequest = { editingCandidate = null },
            title = { Text("Adjust Extracted Course") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Subject Name") },
                        singleLine = true,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = att,
                            onValueChange = { att = it.filter { c -> c.isDigit() } },
                            label = { Text("Attended") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedTextField(
                            value = tot,
                            onValueChange = { tot = it.filter { c -> c.isDigit() } },
                            label = { Text("Total") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val a = att.toIntOrNull() ?: target.attended
                        val t = (tot.toIntOrNull() ?: target.total).coerceAtLeast(1)
                        onUpdate(target.tempId, name, a.coerceIn(0, t), t)
                        editingCandidate = null
                    },
                ) {
                    Text("Update")
                }
            },
            dismissButton = {
                TextButton(onClick = { editingCandidate = null }) {
                    Text("Cancel")
                }
            },
        )
    }
}
