package dev.hossain.highlight.ui

import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.colorspace.ColorSpaces
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.em
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import dev.hossain.highlight.engine.HighlightTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * Robolectric Compose UI tests for [LineNumberStyle], [LineConfig], [LineDecoration],
 * and the `gutterContent` slot on [SyntaxHighlightedCode].
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [30])
class LineConfigAndGutterRobolectricTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    private val emptyTheme = HighlightTheme.fromCss("", "test-empty-theme")

    @Test
    fun `startLine offsets default line numbers`() {
        composeTestRule.setContent {
            HighlightThemeProvider {
                SyntaxHighlightedCode(
                    code = "val a = 1\nval b = 2\nval c = 3",
                    language = "kotlin",
                    theme = emptyTheme,
                    style = CodeBlockStyle(lineNumbers = LineNumberStyle.Default),
                    lineConfig = LineConfig(startLine = 42),
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("42\n43\n44", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun `lineRange crops displayed code and copies displayed window`() {
        var copiedText: String? = null
        val fullCode = "line1\nline2\nline3\nline4\nline5"

        composeTestRule.setContent {
            HighlightThemeProvider {
                SyntaxHighlightedCode(
                    code = fullCode,
                    language = "kotlin",
                    theme = emptyTheme,
                    style = CodeBlockStyle(lineNumbers = LineNumberStyle.Default),
                    lineConfig = LineConfig(lineRange = 2..4),
                    onCopyClick = { copiedText = it },
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("2\n3\n4", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithText("line2\nline3\nline4", useUnmergedTree = true).assertIsDisplayed()

        composeTestRule.onNodeWithContentDescription("Copy code").performClick()
        assertThat(copiedText).isEqualTo("line2\nline3\nline4")
    }

    @Test
    fun `gutterContent renders even when lineNumbers is null and receives GutterLineInfo`() {
        val seenInfos = mutableListOf<GutterLineInfo>()
        val config =
            LineConfig(
                startLine = 10,
                decorations =
                    mapOf(
                        11 to LineDecoration.Added,
                        12 to LineDecoration.Removed,
                    ),
            )

        composeTestRule.setContent {
            HighlightThemeProvider {
                SyntaxHighlightedCode(
                    code = "alpha\nbeta\ngamma",
                    language = "kotlin",
                    theme = emptyTheme,
                    style = CodeBlockStyle.Default, // lineNumbers is null
                    lineConfig = config,
                    gutterContent = { info ->
                        seenInfos.add(info)
                        val prefix =
                            when (info.decoration) {
                                LineDecoration.Added -> "+"
                                LineDecoration.Removed -> "-"
                                else -> " "
                            }
                        Text("$prefix${info.lineNumber}")
                    },
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText(" 10", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithText("+11", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithText("-12", useUnmergedTree = true).assertIsDisplayed()

        assertThat(seenInfos.map { it.lineNumber }).containsAtLeast(10, 11, 12)
        assertThat(seenInfos.first { it.lineNumber == 10 }.totalLines).isEqualTo(3)
        assertThat(seenInfos.first { it.lineNumber == 11 }.decoration).isEqualTo(LineDecoration.Added)
        assertThat(seenInfos.first { it.lineNumber == 12 }.decoration).isEqualTo(LineDecoration.Removed)
    }

    @Test
    fun `diff background decorations render without crashing on out-of-range keys`() {
        composeTestRule.setContent {
            HighlightThemeProvider {
                SyntaxHighlightedCode(
                    code = "val x = 1\nval y = 2",
                    language = "kotlin",
                    theme = emptyTheme,
                    style = CodeBlockStyle(lineNumbers = LineNumberStyle.Default),
                    lineConfig =
                        LineConfig(
                            startLine = 1,
                            decorations =
                                mapOf(
                                    1 to LineDecoration.Added,
                                    99 to LineDecoration.Removed,
                                ),
                        ),
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("val x = 1\nval y = 2", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun `custom gutter does not crash with unspecified lineHeight`() {
        composeTestRule.setContent {
            HighlightThemeProvider {
                SyntaxHighlightedCode(
                    code = "line1\nline2",
                    language = "kotlin",
                    theme = emptyTheme,
                    style = CodeBlockStyle(textStyle = TextStyle(lineHeight = TextUnit.Unspecified)),
                    gutterContent = { info -> Text("${info.lineNumber}") },
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("1", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun `custom gutter does not crash with em lineHeight`() {
        composeTestRule.setContent {
            HighlightThemeProvider {
                SyntaxHighlightedCode(
                    code = "line1\nline2",
                    language = "kotlin",
                    theme = emptyTheme,
                    style = CodeBlockStyle(textStyle = TextStyle(lineHeight = 1.4.em)),
                    gutterContent = { info -> Text("${info.lineNumber}") },
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("1", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun `custom gutter handles conditional empty and multi-child slots without crashing`() {
        composeTestRule.setContent {
            HighlightThemeProvider {
                SyntaxHighlightedCode(
                    code = "line1\nline2\nline3",
                    language = "kotlin",
                    theme = emptyTheme,
                    lineConfig = LineConfig(decorations = mapOf(2 to LineDecoration.Added)),
                    gutterContent = { info ->
                        if (info.decoration == LineDecoration.Added) {
                            Text("+")
                            Text("${info.lineNumber}")
                        }
                    },
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("+", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithText("2", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun `out-of-range lineRange renders no phantom gutter line number`() {
        composeTestRule.setContent {
            HighlightThemeProvider {
                SyntaxHighlightedCode(
                    code = "only one line",
                    language = "kotlin",
                    theme = emptyTheme,
                    style = CodeBlockStyle(lineNumbers = LineNumberStyle.Default),
                    lineConfig = LineConfig(lineRange = 35..40),
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("35", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun `code block supports intrinsic measurement without crashing`() {
        composeTestRule.setContent {
            HighlightThemeProvider {
                Row(modifier = Modifier.height(IntrinsicSize.Min)) {
                    SyntaxHighlightedCode(
                        code = "val a = 1\nval b = 2",
                        language = "kotlin",
                        theme = emptyTheme,
                        style = CodeBlockStyle(lineNumbers = LineNumberStyle.Default),
                        lineConfig = LineConfig(decorations = mapOf(1 to LineDecoration.Added)),
                    )
                }
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("1\n2", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun `custom gutter handles appending new lines without crashing on stale layout`() {
        var code by mutableStateOf("line1\nline2")
        composeTestRule.setContent {
            HighlightThemeProvider {
                SyntaxHighlightedCode(
                    code = code,
                    language = "kotlin",
                    theme = emptyTheme,
                    lineConfig = LineConfig(decorations = mapOf(4 to LineDecoration.Added)),
                    gutterContent = { info -> Text("${info.lineNumber}") },
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("2", useUnmergedTree = true).assertIsDisplayed()

        composeTestRule.runOnIdle {
            code = "line1\nline2\nline3\nline4"
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("4", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun `non-RGB fallback background color does not crash luminance check`() {
        val labBackground = Color(15f, 0f, 0f, 1f, ColorSpaces.CieLab)
        composeTestRule.setContent {
            HighlightThemeProvider {
                SyntaxHighlightedCode(
                    code = "val x = 1",
                    language = "kotlin",
                    theme = emptyTheme,
                    style = CodeBlockStyle(fallbackBackgroundColor = labBackground),
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("val x = 1", useUnmergedTree = true).assertIsDisplayed()
    }

    @OptIn(ExperimentalHighlightApi::class)
    @Test
    fun `streaming code handles out-of-range window becoming populated and copies displayed window`() {
        var streamedCode by mutableStateOf("l1\nl2")
        var copiedText: String? = null

        composeTestRule.setContent {
            HighlightThemeProvider {
                StreamingSyntaxHighlightedCode(
                    code = streamedCode,
                    language = "kotlin",
                    theme = emptyTheme,
                    style = CodeBlockStyle(lineNumbers = LineNumberStyle.Default),
                    lineConfig = LineConfig(lineRange = 3..4),
                    onCopyClick = { copiedText = it },
                )
            }
        }
        composeTestRule.waitForIdle()
        // Before line 3 arrives, no phantom gutter row should appear.
        composeTestRule.onNodeWithText("3", useUnmergedTree = true).assertDoesNotExist()

        composeTestRule.runOnIdle {
            streamedCode = "l1\nl2\nl3\nl4\nl5"
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("3\n4", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithText("l3\nl4", useUnmergedTree = true).assertIsDisplayed()

        composeTestRule.onNodeWithContentDescription("Copy code").performClick()
        assertThat(copiedText).isEqualTo("l3\nl4")
    }

    @OptIn(ExperimentalHighlightApi::class)
    @Test
    fun `streaming code supports custom gutter with line appends and decorations`() {
        var streamedCode by mutableStateOf("a\nb")
        val seenInfos = mutableListOf<GutterLineInfo>()

        composeTestRule.setContent {
            HighlightThemeProvider {
                StreamingSyntaxHighlightedCode(
                    code = streamedCode,
                    language = "kotlin",
                    theme = emptyTheme,
                    lineConfig =
                        LineConfig(
                            startLine = 10,
                            decorations = mapOf(12 to LineDecoration.Added),
                        ),
                    gutterContent = { info ->
                        seenInfos.add(info)
                        val prefix = if (info.decoration == LineDecoration.Added) "+" else " "
                        Text("$prefix${info.lineNumber}")
                    },
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText(" 10", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithText(" 11", useUnmergedTree = true).assertIsDisplayed()

        composeTestRule.runOnIdle {
            streamedCode = "a\nb\nc"
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("+12", useUnmergedTree = true).assertIsDisplayed()
        assertThat(seenInfos.first { it.lineNumber == 12 }.decoration).isEqualTo(LineDecoration.Added)
    }

    @OptIn(ExperimentalHighlightApi::class)
    @Test
    fun `streaming code supports intrinsic measurement without crashing`() {
        composeTestRule.setContent {
            HighlightThemeProvider {
                Row(modifier = Modifier.height(IntrinsicSize.Min)) {
                    StreamingSyntaxHighlightedCode(
                        code = "val a = 1\nval b = 2",
                        language = "kotlin",
                        theme = emptyTheme,
                        style = CodeBlockStyle(lineNumbers = LineNumberStyle.Default),
                        lineConfig = LineConfig(decorations = mapOf(2 to LineDecoration.Removed)),
                    )
                }
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("1\n2", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun `windowed CRLF copy excludes trailing carriage return`() {
        var copiedText: String? = null
        composeTestRule.setContent {
            HighlightThemeProvider {
                SyntaxHighlightedCode(
                    code = "one\r\ntwo\r\nthree",
                    language = "kotlin",
                    theme = emptyTheme,
                    style = CodeBlockStyle(lineNumbers = LineNumberStyle.Default),
                    lineConfig = LineConfig(lineRange = 1..1),
                    onCopyClick = { copiedText = it },
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithContentDescription("Copy code").performClick()
        assertThat(copiedText).isEqualTo("one")
    }
}
