package dev.hossain.highlight.ui.internal

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.colorspace.ColorSpaces
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.AnnotatedString
import dev.hossain.highlight.ui.LineDecoration

/**
 * Returns the length of the line delimiter starting at [index] (`2` for CRLF `\r\n`,
 * `1` for LF `\n` or CR `\r`, and `0` otherwise).
 */
internal fun lineDelimiterLengthAt(
    text: String,
    index: Int,
): Int {
    val ch = text[index]
    return when {
        ch == '\n' -> 1
        ch == '\r' && index + 1 < text.length && text[index + 1] == '\n' -> 2
        ch == '\r' -> 1
        else -> 0
    }
}

/**
 * Counts logical lines separated by LF (`\n`), CRLF (`\r\n`), or CR (`\r`)
 * without allocating an intermediate `List<String>`.
 */
internal fun countLines(text: String): Int {
    if (text.isEmpty()) return 1
    var count = 1
    var i = 0
    val len = text.length
    while (i < len) {
        val delim = lineDelimiterLengthAt(text, i)
        if (delim > 0) {
            count++
            i += delim
        } else {
            i++
        }
    }
    return count
}

/**
 * Immutable wrapper around the starting character offsets of each logical line in a text string.
 *
 * Wrapping [IntArray] in an `@Immutable` class tells the Compose compiler that the array is never
 * mutated after construction so internal composables such as `PixelAlignedGutter` stay skippable.
 */
@Immutable
internal class LineStartOffsets(
    val values: IntArray,
) {
    val size: Int get() = values.size

    operator fun get(index: Int): Int = values[index]

    companion object {
        val Empty: LineStartOffsets = LineStartOffsets(IntArray(0))
    }
}

/**
 * Computes the starting character offset of each logical line in [text],
 * supporting LF (`\n`), CRLF (`\r\n`), and CR (`\r`) delimiters.
 * The returned array length always equals [countLines]`(text)`.
 */
internal fun computeLineStartOffsets(text: String): LineStartOffsets {
    val lineCount = countLines(text)
    val offsets = IntArray(lineCount)
    var lineIdx = 1
    var i = 0
    val len = text.length
    while (i < len) {
        val delim = lineDelimiterLengthAt(text, i)
        if (delim > 0) {
            i += delim
            offsets[lineIdx++] = i
        } else {
            i++
        }
    }
    return LineStartOffsets(offsets)
}

/**
 * Computes the end character offset (exclusive of its trailing line delimiter) for the logical
 * line starting at [startOffset] given [nextLineStartOffset].
 */
internal fun computeLineEndOffset(
    text: String,
    startOffset: Int,
    nextLineStartOffset: Int,
): Int {
    var end = nextLineStartOffset
    if (end > startOffset && text[end - 1] == '\n') {
        end--
        if (end > startOffset && text[end - 1] == '\r') {
            end--
        }
    } else if (end > startOffset && text[end - 1] == '\r') {
        end--
    }
    return end.coerceIn(startOffset, text.length)
}

/**
 * Computes the character index range `[startOffset, endOffset)` corresponding to the
 * 1-indexed inclusive [lineRange] within [text].
 *
 * - Supports LF (`\n`), CRLF (`\r\n`), and CR (`\r`) delimiters.
 * - Clamps `lineRange.last` to the actual number of lines in [text].
 * - Excludes the entire trailing delimiter after the last included line so no partial `\r`
 *   or spurious blank row is included.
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
    var i = 0
    val len = text.length

    while (i < len) {
        val delim = lineDelimiterLengthAt(text, i)
        if (delim > 0) {
            if (currentLine == lineRange.last) {
                endOffset = i
                break
            }
            i += delim
            currentLine++
            if (currentLine == lineRange.first) {
                startOffset = i
            }
        } else {
            i++
        }
    }

    if (startOffset == -1) return null
    return startOffset until endOffset
}

/**
 * Slices [source] to the 1-indexed inclusive [lineRange], or returns `null` if the range starts
 * past the end of [source].
 */
internal fun sliceTextOrNull(
    source: String,
    lineRange: IntRange,
): String? {
    val offsets = findLineRangeOffsets(source, lineRange) ?: return null
    if (offsets.first == 0 && offsets.last == source.length - 1) return source
    return if (offsets.isEmpty()) "" else source.substring(offsets.first, offsets.last + 1)
}

/**
 * Slices [source] to the 1-indexed inclusive [lineRange], or returns `""` if the range starts
 * past the end of [source].
 */
internal fun sliceText(
    source: String,
    lineRange: IntRange,
): String = sliceTextOrNull(source, lineRange) ?: ""

/**
 * Slices [source] to the 1-indexed inclusive [lineRange] while preserving all overlapping
 * `SpanStyle` and annotation ranges via [AnnotatedString.subSequence]. Returns `null` if the
 * range starts past the end of [source].
 */
internal fun sliceAnnotatedStringOrNull(
    source: AnnotatedString,
    lineRange: IntRange,
): AnnotatedString? {
    val offsets = findLineRangeOffsets(source.text, lineRange) ?: return null
    if (offsets.first == 0 && offsets.last == source.text.length - 1) return source
    return if (offsets.isEmpty()) {
        AnnotatedString("")
    } else {
        source.subSequence(offsets.first, offsets.last + 1)
    }
}

/**
 * Slices [source] to the 1-indexed inclusive [lineRange] while preserving all overlapping
 * `SpanStyle` and annotation ranges via [AnnotatedString.subSequence].
 */
internal fun sliceAnnotatedString(
    source: AnnotatedString,
    lineRange: IntRange,
): AnnotatedString = sliceAnnotatedStringOrNull(source, lineRange) ?: AnnotatedString("")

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

/**
 * Safely determines whether [color] is dark, converting non-RGB color spaces (such as
 * CIE Lab or XYZ) to sRGB before calling [Color.luminance] so it never throws.
 */
internal fun isDarkColor(color: Color): Boolean =
    (if (color.colorSpace == ColorSpaces.Srgb) color else color.convert(ColorSpaces.Srgb)).luminance() < 0.5f
