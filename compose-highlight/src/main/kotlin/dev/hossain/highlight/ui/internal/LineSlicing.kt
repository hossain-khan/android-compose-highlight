package dev.hossain.highlight.ui.internal

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import dev.hossain.highlight.ui.LineDecoration

/**
 * Counts logical lines separated by `\n` without allocating an intermediate `List<String>`.
 */
internal fun countLines(text: String): Int {
    if (text.isEmpty()) return 1
    var count = 1
    for (i in 0 until text.length) {
        if (text[i] == '\n') count++
    }
    return count
}

/**
 * Computes the starting character offset of each logical line in [text].
 * The returned array length always equals [countLines]`(text)`.
 */
internal fun computeLineStartOffsets(text: String): IntArray {
    val lineCount = countLines(text)
    val offsets = IntArray(lineCount)
    var lineIdx = 1
    for (i in 0 until text.length) {
        if (text[i] == '\n') {
            offsets[lineIdx++] = i + 1
        }
    }
    return offsets
}

/**
 * Computes the character index range `[startOffset, endOffset)` corresponding to the
 * 1-indexed inclusive [lineRange] within [text].
 *
 * - Clamps `lineRange.last` to the actual number of lines in [text].
 * - Excludes the trailing `\n` after the last included line so no spurious blank row is added.
 * - Returns `null` if `lineRange.first` exceeds the number of lines in [text].
 */
internal fun findLineRangeOffsets(
    text: String,
    lineRange: IntRange,
): IntRange? {
    if (lineRange.isEmpty() || lineRange.first < 1) return null

    var currentLine = 1
    var startOffset = if (lineRange.first == 1) 0 else -1
    var endOffset = text.length

    for (i in 0 until text.length) {
        if (text[i] == '\n') {
            if (currentLine == lineRange.last) {
                endOffset = i
                break
            }
            currentLine++
            if (currentLine == lineRange.first) {
                startOffset = i + 1
            }
        }
    }

    if (startOffset == -1) return null
    return startOffset until endOffset
}

/**
 * Slices [source] to the 1-indexed inclusive [lineRange], or returns `""` if the range starts
 * past the end of [source].
 */
internal fun sliceText(
    source: String,
    lineRange: IntRange,
): String {
    val offsets = findLineRangeOffsets(source, lineRange) ?: return ""
    if (offsets.first == 0 && offsets.last == source.length - 1) return source
    return if (offsets.isEmpty()) "" else source.substring(offsets.first, offsets.last + 1)
}

/**
 * Slices [source] to the 1-indexed inclusive [lineRange] while preserving all overlapping
 * `SpanStyle` and annotation ranges via [AnnotatedString.subSequence].
 */
internal fun sliceAnnotatedString(
    source: AnnotatedString,
    lineRange: IntRange,
): AnnotatedString {
    val offsets = findLineRangeOffsets(source.text, lineRange) ?: return AnnotatedString("")
    if (offsets.first == 0 && offsets.last == source.text.length - 1) return source
    return if (offsets.isEmpty()) {
        AnnotatedString("")
    } else {
        source.subSequence(offsets.first, offsets.last + 1)
    }
}

/**
 * Resolves the effective background color for [decoration] based on whether the active theme
 * is dark or light.
 */
internal fun resolveLineBackgroundColor(
    decoration: LineDecoration,
    isDarkTheme: Boolean,
): Color =
    when {
        isDarkTheme && decoration.darkBackgroundColor != Color.Unspecified -> decoration.darkBackgroundColor
        decoration.backgroundColor != Color.Unspecified -> decoration.backgroundColor
        isDarkTheme -> Color.White.copy(alpha = 0.10f)
        else -> Color.Black.copy(alpha = 0.06f)
    }
