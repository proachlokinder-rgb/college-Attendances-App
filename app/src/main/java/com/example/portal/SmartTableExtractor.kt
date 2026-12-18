package com.example.portal

import org.json.JSONArray
import org.json.JSONTokener
import kotlin.math.roundToInt

data class ExtractedSubjectCandidate(
    val tempId: String,
    val name: String,
    val code: String,
    val attended: Int,
    val total: Int,
    val selected: Boolean = true,
)

object SmartTableExtractor {

    fun normalizePortalUrl(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""
        val lower = trimmed.lowercase()
        if (lower.startsWith("javascript:") || lower.startsWith("data:") || lower.startsWith("file:")) {
            return ""
        }
        return if (lower.startsWith("http://") || lower.startsWith("https://")) {
            trimmed
        } else {
            "https://$trimmed"
        }
    }

    /**
     * Self-contained JavaScript analyzer injected into the WebView via evaluateJavascript().
     * Scans main document and same-origin iframes for HTML tables or card/row grids containing
     * subject names and attended/total lecture counts.
     */
    val EXTRACTION_JS: String = """
        (function() {
            try {
                function clean(text) {
                    return (text || '').replace(/\s+/g, ' ').trim();
                }

                function collectDocuments(rootDoc) {
                    var docs = [rootDoc];
                    try {
                        var frames = rootDoc.querySelectorAll('iframe, frame');
                        for (var i = 0; i < frames.length; i++) {
                            try {
                                var childDoc = frames[i].contentDocument || (frames[i].contentWindow && frames[i].contentWindow.document);
                                if (childDoc) {
                                    docs = docs.concat(collectDocuments(childDoc));
                                }
                            } catch (e) {}
                        }
                    } catch (e) {}
                    return docs;
                }

                function isSummaryRow(name) {
                    var lower = name.toLowerCase();
                    return lower === 'total' ||
                        lower === 'overall' ||
                        lower === 'grand total' ||
                        lower === 'aggregate' ||
                        lower.indexOf('overall attendance') !== -1 ||
                        lower.indexOf('total attendance') !== -1 ||
                        lower.indexOf('subject') === 0 && lower.length < 15 ||
                        lower.indexOf('course') === 0 && lower.length < 15;
                }

                function parseIntStrict(str) {
                    var m = clean(str).match(/^\d+(\.\d+)?$/);
                    if (!m) return null;
                    return Math.round(parseFloat(m[0]));
                }

                function extractFraction(str) {
                    var m = clean(str).match(/(\d+)\s*\/\s*(\d+)/);
                    if (!m) return null;
                    return { attended: parseInt(m[1], 10), total: parseInt(m[2], 10) };
                }

                function extractFromTables(doc) {
                    var results = [];
                    var tables = doc.querySelectorAll('table');
                    for (var t = 0; t < tables.length; t++) {
                        var rows = tables[t].querySelectorAll('tr');
                        if (rows.length < 2) continue;

                        var headerIdx = -1;
                        var headers = [];
                        for (var r = 0; r < Math.min(rows.length, 4); r++) {
                            var ths = rows[r].querySelectorAll('th, td');
                            var rowText = clean(rows[r].innerText).toLowerCase();
                            if (rows[r].querySelectorAll('th').length >= 2 ||
                                /subject|course|paper|present|attend|total|held|conduct|deliver/.test(rowText)) {
                                headerIdx = r;
                                headers = [];
                                for (var c = 0; c < ths.length; c++) {
                                    headers.push(clean(ths[c].innerText).toLowerCase());
                                }
                                break;
                            }
                        }

                        var nameCol = -1, codeCol = -1, attCol = -1, totCol = -1, absCol = -1, pctCol = -1;
                        for (var h = 0; h < headers.length; h++) {
                            var label = headers[h];
                            if (codeCol === -1 && /(sub.*code|course.*code|\bcode\b)/.test(label)) {
                                codeCol = h;
                            } else if (nameCol === -1 && /(subject|course|paper|title|module)/.test(label)) {
                                nameCol = h;
                            } else if (attCol === -1 && /(attend|present|\bpres\b|\bpresent\b)/.test(label) && !/percent|%/.test(label)) {
                                attCol = h;
                            } else if (totCol === -1 && /(total|held|conduct|deliver|max|schedul)/.test(label) && !/percent|%/.test(label)) {
                                totCol = h;
                            } else if (absCol === -1 && /(absent|miss)/.test(label)) {
                                absCol = h;
                            } else if (pctCol === -1 && /(percent|%|att.*%)/.test(label)) {
                                pctCol = h;
                            }
                        }

                        var startRow = headerIdx >= 0 ? headerIdx + 1 : 0;
                        for (var i = startRow; i < rows.length; i++) {
                            var cells = rows[i].querySelectorAll('td, th');
                            if (cells.length < 2) continue;
                            var texts = [];
                            for (var j = 0; j < cells.length; j++) {
                                texts.push(clean(cells[j].innerText));
                            }

                            var name = '';
                            var code = '';
                            var attended = null;
                            var total = null;
                            var absent = null;
                            var pct = null;

                            if (codeCol >= 0 && codeCol < texts.length) code = texts[codeCol];
                            if (nameCol >= 0 && nameCol < texts.length) name = texts[nameCol];

                            if (!name) {
                                for (var k = 0; k < texts.length; k++) {
                                    var cellVal = texts[k];
                                    if (cellVal.length >= 3 && /[a-zA-Z]{3,}/.test(cellVal) && !/^\d+(\.\d+)?%?$/.test(cellVal)) {
                                        if (/^[A-Z]{2,5}[- ]?\d{2,4}$/i.test(cellVal) && !code) {
                                            code = cellVal;
                                        } else {
                                            name = cellVal;
                                            break;
                                        }
                                    }
                                }
                            }

                            if (!name || isSummaryRow(name)) continue;

                            // Try fraction anywhere in row first if explicit columns missing
                            for (var f = 0; f < texts.length; f++) {
                                var frac = extractFraction(texts[f]);
                                if (frac && frac.total > 0 && frac.attended <= frac.total) {
                                    attended = frac.attended;
                                    total = frac.total;
                                    break;
                                }
                            }

                            if (attended === null && attCol >= 0 && attCol < texts.length) {
                                attended = parseIntStrict(texts[attCol]);
                            }
                            if (total === null && totCol >= 0 && totCol < texts.length) {
                                total = parseIntStrict(texts[totCol]);
                            }
                            if (absCol >= 0 && absCol < texts.length) {
                                absent = parseIntStrict(texts[absCol]);
                            }
                            if (pctCol >= 0 && pctCol < texts.length) {
                                var pm = texts[pctCol].match(/(\d+(?:\.\d+)?)/);
                                if (pm) pct = parseFloat(pm[1]);
                            }

                            if (attended !== null && total === null && absent !== null) {
                                total = attended + absent;
                            }

                            // Heuristic fallback on numeric cells if headers didn't match
                            if (attended === null || total === null) {
                                var nums = [];
                                for (var n = 0; n < texts.length; n++) {
                                    if (n === nameCol || n === codeCol) continue;
                                    var v = texts[n];
                                    if (/^\d+$/.test(v)) {
                                        var num = parseInt(v, 10);
                                        if (num >= 0 && num <= 500) nums.push(num);
                                    } else if (pct === null && /^\d+(\.\d+)?\s*%$/.test(v)) {
                                        pct = parseFloat(v);
                                    }
                                }
                                // Skip leading serial number (1, 2, 3...) if 3+ integers exist
                                if (nums.length >= 3 && nums[0] === i - startRow + 1) {
                                    nums.shift();
                                }
                                if (nums.length >= 2) {
                                    var a = nums[0], b = nums[1];
                                    if (a <= b && b > 0) {
                                        attended = a; total = b;
                                    } else if (b <= a && a > 0) {
                                        attended = b; total = a;
                                    }
                                }
                            }

                            if (attended === null && total !== null && total > 0 && pct !== null && pct <= 100) {
                                attended = Math.round((pct / 100.0) * total);
                            }

                            if (name && attended !== null && total !== null && total > 0 && attended >= 0 && attended <= total) {
                                results.push({
                                    name: name,
                                    code: code,
                                    attended: attended,
                                    total: total
                                });
                            }
                        }
                    }
                    return results;
                }

                function extractFromCards(doc) {
                    var results = [];
                    var candidates = doc.querySelectorAll('[class*="subject"], [class*="course"], [class*="attend"], .card, li');
                    var seen = {};
                    for (var i = 0; i < candidates.length; i++) {
                        var el = candidates[i];
                        var text = clean(el.innerText);
                        if (text.length < 6 || text.length > 220) continue;
                        var frac = extractFraction(text);
                        if (!frac || frac.total <= 0 || frac.attended > frac.total) continue;
                        var title = clean(text.replace(/\d+\s*\/\s*\d+.*$/, '').replace(/\d+(?:\.\d+)?\s*%/g, ''));
                        if (!title || title.length < 3 || isSummaryRow(title)) continue;
                        var key = title.toLowerCase() + '|' + frac.attended + '|' + frac.total;
                        if (seen[key]) continue;
                        seen[key] = true;
                        results.push({
                            name: title.slice(0, 64),
                            code: '',
                            attended: frac.attended,
                            total: frac.total
                        });
                    }
                    return results;
                }

                var docs = collectDocuments(document);
                var allRows = [];
                for (var d = 0; d < docs.length; d++) {
                    var tableRows = extractFromTables(docs[d]);
                    allRows = allRows.concat(tableRows);
                }
                if (allRows.length === 0) {
                    for (var d2 = 0; d2 < docs.length; d2++) {
                        allRows = allRows.concat(extractFromCards(docs[d2]));
                    }
                }

                // Deduplicate by lowercase subject name
                var deduped = [];
                var seenNames = {};
                for (var x = 0; x < allRows.length; x++) {
                    var item = allRows[x];
                    var k = item.name.toLowerCase();
                    if (!seenNames[k]) {
                        seenNames[k] = true;
                        deduped.push(item);
                    }
                }
                return JSON.stringify(deduped);
            } catch (err) {
                return JSON.stringify([]);
            }
        })();
    """.trimIndent()

    fun parseExtractionResult(rawJsResult: String?): List<ExtractedSubjectCandidate> {
        if (rawJsResult.isNullOrBlank() || rawJsResult == "null") return emptyList()
        return try {
            // evaluateJavascript returns a JSON-encoded string when JS returns a string
            val unwrapped = when (val token = JSONTokener(rawJsResult).nextValue()) {
                is String -> token
                is JSONArray -> token.toString()
                else -> rawJsResult
            }
            val array = JSONArray(unwrapped)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    val name = obj.optString("name").trim()
                    val code = obj.optString("code").trim()
                    val attended = obj.optInt("attended", -1)
                    val total = obj.optInt("total", -1)
                    if (name.isNotBlank() && total > 0 && attended in 0..total) {
                        add(
                            ExtractedSubjectCandidate(
                                tempId = "row_${i}_${name.hashCode()}",
                                name = name,
                                code = code,
                                attended = attended,
                                total = total,
                                selected = true,
                            )
                        )
                    }
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun calculateSafeAttended(percentage: Float, total: Int): Int {
        return ((percentage / 100f) * total).roundToInt().coerceIn(0, total)
    }
}
