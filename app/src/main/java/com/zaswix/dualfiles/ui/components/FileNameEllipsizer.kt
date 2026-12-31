package com.zaswix.dualfiles.ui.components

import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle

/**
 * Pure Kotlin helper that truncates long file names in the middle so the trailing
 * extension (for example ".apk", ".mp4", ".zip") stays visible on narrow panes.
 * Directories and extensionless names keep standard end ellipsis.
 */
fun ellipsizePreserveExtension(
    rawName: String,
    isDirectory: Boolean,
    maxWidthPx: Float,
    textMeasurer: TextMeasurer,
    style: TextStyle
): String {
    if (rawName.isEmpty() || maxWidthPx <= 0f) return rawName
    fun measure(text: String): Float =
        textMeasurer.measure(text = text, style = style, maxLines = 1, softWrap = false).size.width.toFloat()

    if (measure(rawName) <= maxWidthPx) return rawName
    if (isDirectory) return rawName

    val dotIndex = rawName.lastIndexOf('.')
    if (dotIndex <= 0 || dotIndex >= rawName.lastIndex) return rawName

    val ext = rawName.substring(dotIndex) // includes '.'
    val stem = rawName.substring(0, dotIndex)
    // Skip very long "extensions" that are really part of the name.
    if (ext.length > 10 || stem.length <= 2) return rawName

    val ellipsis = "…"
    if (measure(ellipsis + ext) > maxWidthPx) return rawName

    var lo = 1
    var hi = stem.length - 1
    var best = rawName.first().toString() + ellipsis + ext
    while (lo <= hi) {
        val mid = (lo + hi) / 2
        val candidate = stem.substring(0, mid) + ellipsis + ext
        if (measure(candidate) <= maxWidthPx) {
            best = candidate
            lo = mid + 1
        } else {
            hi = mid - 1
        }
    }
    return best
}
