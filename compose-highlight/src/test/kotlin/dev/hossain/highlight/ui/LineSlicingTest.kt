package dev.hossain.highlight.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.colorspace.ColorSpaces
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import com.google.common.truth.Truth.assertThat
import dev.hossain.highlight.ui.internal.computeLineEndOffset
import dev.hossain.highlight.ui.internal.computeLineStartOffsets
import dev.hossain.highlight.ui.internal.countLines
import dev.hossain.highlight.ui.internal.findLineRangeOffsets
import dev.hossain.highlight.ui.internal.isDarkColor
import dev.hossain.highlight.ui.internal.resolveLineBackgroundColor
import dev.hossain.highlight.ui.internal.sliceAnnotatedString
import dev.hossain.highlight.ui.internal.sliceAnnotatedStringOrNull
import dev.hossain.highlight.ui.internal.sliceText
import dev.hossain.highlight.ui.internal.sliceTextOrNull
import org.junit.Test

/**
 * Pure JVM unit tests for [LineConfig], [LineDecoration], [LineNumberStyle],
 * and the internal line slicing / offset helpers.
 */
class LineSlicingTest {
    @Test
    fun `countLines handles empty, single line, multiline, and trailing newline`() {
        assertThat(countLines("")).isEqualTo(1)
        assertThat(countLines("hello")).isEqualTo(1)
        assertThat(countLines("a\nb\nc")).isEqualTo(3)
        assertThat(countLines("a\nb\n")).isEqualTo(3)
    }

    @Test
    fun `computeLineStartOffsets returns expected start indices`() {
        assertThat(computeLineStartOffsets("").values.toList()).containsExactly(0)
        assertThat(computeLineStartOffsets("abc").values.toList()).containsExactly(0)
        assertThat(computeLineStartOffsets("ab\ncde\nf").values.toList()).containsExactly(0, 3, 7).inOrder()
        assertThat(computeLineStartOffsets("a\n\nb").values.toList()).containsExactly(0, 2, 3).inOrder()
    }

    @Test
    fun `findLineRangeOffsets returns expected ranges and clamps upper bound`() {
        val text = "line1\nline2\nline3\nline4"
        assertThat(findLineRangeOffsets(text, 1..2)).isEqualTo(0 until 11)
        assertThat(findLineRangeOffsets(text, 2..3)).isEqualTo(6 until 17)
        assertThat(findLineRangeOffsets(text, 3..10)).isEqualTo(12 until text.length)
        assertThat(findLineRangeOffsets(text, 4..4)).isEqualTo(18 until text.length)
        assertThat(findLineRangeOffsets(text, 5..6)).isNull()
    }

    @Test
    fun `sliceText crops to 1-indexed inclusive range`() {
        val text = "l1\nl2\nl3\nl4\nl5"
        assertThat(sliceText(text, 2..4)).isEqualTo("l2\nl3\nl4")
        assertThat(sliceText(text, 1..1)).isEqualTo("l1")
        assertThat(sliceText(text, 4..99)).isEqualTo("l4\nl5")
        assertThat(sliceText(text, 10..20)).isEqualTo("")
    }

    @Test
    fun `sliceAnnotatedString preserves spans crossing slice boundaries`() {
        val green = SpanStyle(color = Color.Green)
        val blue = SpanStyle(color = Color.Blue)
        val source =
            buildAnnotatedString {
                withStyle(green) {
                    append("/* comment line 1\ncomment line 2\ncomment line 3 */\n")
                }
                withStyle(blue) {
                    append("val x = 1\nval y = 2")
                }
            }

        val sliced = sliceAnnotatedString(source, 2..4)
        assertThat(sliced.text).isEqualTo("comment line 2\ncomment line 3 */\nval x = 1")
        assertThat(sliced.spanStyles).hasSize(2)
        // Green comment span should cover lines 2 and 3 inside the slice.
        assertThat(sliced.spanStyles[0].item).isEqualTo(green)
        assertThat(sliced.spanStyles[0].start).isEqualTo(0)
        assertThat(sliced.spanStyles[0].end).isEqualTo("comment line 2\ncomment line 3 */\n".length)
        // Blue span should cover line 4.
        assertThat(sliced.spanStyles[1].item).isEqualTo(blue)
        assertThat(sliced.spanStyles[1].start).isEqualTo("comment line 2\ncomment line 3 */\n".length)
        assertThat(sliced.spanStyles[1].end).isEqualTo(sliced.text.length)
    }

    @Test
    fun `sliceAnnotatedString returns empty AnnotatedString for out-of-bounds range`() {
        val source = AnnotatedString("one\ntwo")
        assertThat(sliceAnnotatedString(source, 5..8).text).isEmpty()
    }

    @Test
    fun `LineConfig defaults and highlighted factory work as expected`() {
        assertThat(LineConfig.Default.lineRange).isNull()
        assertThat(LineConfig.Default.startLine).isEqualTo(1)
        assertThat(LineConfig.Default.decorations).isEmpty()

        val highlighted = LineConfig.highlighted(lines = setOf(12, 13), lineRange = 10..20)
        assertThat(highlighted.startLine).isEqualTo(10)
        assertThat(highlighted.lineRange).isEqualTo(10..20)
        assertThat(highlighted.decorations).containsEntry(12, LineDecoration.Highlight)
        assertThat(highlighted.decorations).containsEntry(13, LineDecoration.Highlight)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `LineConfig rejects negative startLine`() {
        LineConfig(startLine = -1)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `LineConfig rejects empty lineRange`() {
        LineConfig(lineRange = IntRange.EMPTY)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `LineConfig rejects zero-based lineRange`() {
        LineConfig(lineRange = 0..5)
    }

    @Test
    fun `resolveLineBackgroundColor respects light and dark theme`() {
        val dec = LineDecoration(backgroundColor = Color.Red, darkBackgroundColor = Color.Blue)
        assertThat(resolveLineBackgroundColor(dec, isDarkTheme = false)).isEqualTo(Color.Red)
        assertThat(resolveLineBackgroundColor(dec, isDarkTheme = true)).isEqualTo(Color.Blue)

        val unspecified = LineDecoration()
        assertThat(resolveLineBackgroundColor(unspecified, isDarkTheme = false)).isNotEqualTo(Color.Unspecified)
        assertThat(resolveLineBackgroundColor(unspecified, isDarkTheme = true)).isNotEqualTo(Color.Unspecified)
    }

    @Test
    fun `countLines, offsets, and slicing handle CRLF and CR delimiters`() {
        val crlf = "one\r\ntwo\r\nthree"
        assertThat(countLines(crlf)).isEqualTo(3)
        assertThat(computeLineStartOffsets(crlf).values.toList()).containsExactly(0, 5, 10).inOrder()
        assertThat(computeLineEndOffset(crlf, 0, 5)).isEqualTo(3)
        assertThat(sliceText(crlf, 1..1)).isEqualTo("one")
        assertThat(sliceText(crlf, 2..3)).isEqualTo("two\r\nthree")

        val crOnly = "a\rb\rc"
        assertThat(countLines(crOnly)).isEqualTo(3)
        assertThat(computeLineStartOffsets(crOnly).values.toList()).containsExactly(0, 2, 4).inOrder()
        assertThat(computeLineEndOffset(crOnly, 0, 2)).isEqualTo(1)
        assertThat(sliceText(crOnly, 1..1)).isEqualTo("a")
        assertThat(sliceText(crOnly, 2..2)).isEqualTo("b")
    }

    @Test
    fun `sliceOrNull distinguishes out-of-range from blank line`() {
        assertThat(sliceTextOrNull("a\nb", 5..8)).isNull()
        assertThat(sliceAnnotatedStringOrNull(AnnotatedString("a\nb"), 5..8)).isNull()
        assertThat(sliceTextOrNull("a\n\nb", 2..2)).isEqualTo("")
    }

    @Test
    fun `LineConfig snapshots caller decorations map defensively`() {
        val mutable = mutableMapOf(2 to LineDecoration.Added)
        val config = LineConfig(decorations = mutable)

        mutable[3] = LineDecoration.Removed
        mutable.remove(2)

        assertThat(config.decorations).containsExactly(2, LineDecoration.Added)
    }

    @Test
    fun `isDarkColor handles non-RGB color spaces without throwing`() {
        val darkLab = Color(10f, 0f, 0f, 1f, ColorSpaces.CieLab)
        val lightLab = Color(90f, 0f, 0f, 1f, ColorSpaces.CieLab)
        assertThat(isDarkColor(darkLab)).isTrue()
        assertThat(isDarkColor(lightLab)).isFalse()
    }
}
