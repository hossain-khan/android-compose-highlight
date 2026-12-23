package dev.hossain.highlight.ui

import android.content.ClipData
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.tooling.preview.Preview
import dev.hossain.highlight.engine.HighlightException
import dev.hossain.highlight.engine.HighlightResult
import dev.hossain.highlight.engine.HighlightTheme
import dev.hossain.highlight.ui.internal.CodeBlockHeader
import dev.hossain.highlight.ui.internal.CodeLineBlock
import dev.hossain.highlight.ui.internal.DefaultActionsSentinel
import dev.hossain.highlight.ui.internal.DefaultHeaderSentinel
import dev.hossain.highlight.ui.internal.DefaultLanguageLabelSentinel
import dev.hossain.highlight.ui.internal.HorizontallyScrollableCodeContainer
import dev.hossain.highlight.ui.internal.ViewportWidthRef
import dev.hossain.highlight.ui.internal.isDarkColor
import dev.hossain.highlight.ui.internal.sliceAnnotatedStringOrNull
import dev.hossain.highlight.ui.internal.sliceTextOrNull
import kotlinx.coroutines.launch

/**
 * Displays syntax-highlighted code in a styled block.
 *
 * Shows unstyled monospace code immediately while async highlighting runs,
 * then fades in the highlighted version when ready (no visible flicker).
 *
 * This composable reads the active theme from [LocalHighlightTheme], so a
 * [HighlightThemeProvider] ancestor **must** exist in the composition tree, or you
 * must pass an explicit [theme] parameter.
 *
 * ## Usage - with HighlightThemeProvider (recommended)
 *
 * ```kotlin
 * HighlightThemeProvider(
 *     lightHighlightTheme = rememberTomorrowLightTheme(),
 *     darkHighlightTheme  = rememberAtomOneDarkTheme(),
 * ) {
 *     SyntaxHighlightedCode(
 *         code     = """fun greet(name: String) = "Hello, ${'$'}name!"""",
 *         language = "kotlin",
 *         style    = CodeBlockStyle(lineNumbers = LineNumberStyle.Default),
 *     )
 * }
 * ```
 *
 * ## Usage - line range windowing and diff background highlights
 *
 * ```kotlin
 * SyntaxHighlightedCode(
 *     code       = source,
 *     language   = "kotlin",
 *     style      = CodeBlockStyle(lineNumbers = LineNumberStyle.Default),
 *     lineConfig = LineConfig(
 *         lineRange = 10..24,
 *         decorations = mapOf(
 *             12 to LineDecoration.Removed,
 *             13 to LineDecoration.Added,
 *         ),
 *     ),
 * )
 * ```
 *
 * ## Usage - custom gutter slot (diff markers, breakpoints, formatting)
 *
 * ```kotlin
 * SyntaxHighlightedCode(
 *     code          = snippet,
 *     language      = "kotlin",
 *     lineConfig    = LineConfig(startLine = 10, decorations = mapOf(12 to LineDecoration.Added)),
 *     gutterContent = { info ->
 *         val marker = if (info.decoration == LineDecoration.Added) "+" else " "
 *         Text("$marker ${info.lineNumber}", style = lineNumStyle)
 *     },
 * )
 * ```
 *
 * ## Usage - with an explicit theme
 *
 * ```kotlin
 * SyntaxHighlightedCode(
 *     code     = "SELECT * FROM users WHERE active = 1",
 *     language = "sql",
 *     theme    = rememberTomorrowLightTheme(),
 * )
 * ```
 *
 * ## Custom header actions
 *
 * ```kotlin
 * SyntaxHighlightedCode(
 *     code = snippet,
 *     language = "kotlin",
 *     actions = { onCopy ->
 *         IconButton(onClick = onEdit) {
 *             Icon(Icons.Default.Edit, contentDescription = "Edit")
 *         }
 *         SyntaxHighlightedCodeDefaults.CopyButton(onClick = onCopy)
 *     },
 * )
 * ```
 *
 * ## Custom header chrome
 *
 * ```kotlin
 * SyntaxHighlightedCode(
 *     code = snippet,
 *     language = "kotlin",
 *     header = { onCopy ->
 *         Row(Modifier.fillMaxWidth().background(Color(0xFF2D2D2D))) {
 *             Text("MainActivity.kt", color = Color.White)
 *             Spacer(Modifier.weight(1f))
 *             SyntaxHighlightedCodeDefaults.CopyButton(onClick = onCopy)
 *         }
 *     },
 * )
 * ```
 *
 * ## Hide header elements
 *
 * ```kotlin
 * SyntaxHighlightedCode(
 *     code = jsonSnippet,
 *     language = "json",
 *     languageLabel = null,   // hide the language badge
 *     actions = null,         // hide the default copy button
 * )
 * ```
 *
 * ## Custom placeholder while loading
 *
 * ```kotlin
 * SyntaxHighlightedCode(
 *     code = myCode,
 *     language = "kotlin",
 *     placeholder = { rawCode ->
 *         Text(
 *             text = rawCode,
 *             color = Color.Gray.copy(alpha = 0.5f),
 *             fontFamily = FontFamily.Monospace,
 *         )
 *     },
 * )
 * ```
 *
 * @param code The source code to display.
 * @param language Highlight.js language identifier (e.g. `"python"`, `"kotlin"`). If blank or
 *   unrecognized by Highlight.js, the code is rendered as plain text with the theme's base styling
 *   without triggering auto-detection.
 * @param modifier Modifier for the outer container. The composable also applies a
 *   `testTag("syntax-highlighted-code")` on the outer surface to support UI testing.
 * @param theme The theme to use. Defaults to [LocalHighlightTheme]. Throws if no
 *   [HighlightThemeProvider] is present and no explicit theme is passed.
 * @param style Visual style configuration - shape, padding, line-number gutter ([CodeBlockStyle.lineNumbers]),
 *   font, etc. Use [CodeBlockStyle.textStyle] to override typography (font family, size, line height).
 *   See [SyntaxHighlightedCodeDefaults] for the default values.
 * @param lineConfig Optional line range windowing, starting line number offset, and per-line
 *   background decorations. Highlighting runs on the full [code] before slicing so multi-line
 *   constructs stay accurately colored. When [LineConfig.lineRange] is set, the copy action
 *   copies the displayed window text.
 * @param scrollState Hoisted scroll state for horizontal scrolling. Defaults to `rememberScrollState()`.
 * @param gutterContent Optional composable slot replacing the default line-number gutter for each
 *   displayed line. Each slot receives [GutterLineInfo] and is vertically aligned with the
 *   corresponding line in the code body. When non-null, the gutter is shown regardless of
 *   [CodeBlockStyle.lineNumbers].
 * @param languageLabel Optional composable content for the language badge in the header.
 *   `null` hides the badge entirely. The default shows [language] in a dimmed style derived from
 *   the active theme. Renders inside a [Surface] whose [LocalContentColor] is the theme foreground
 *   - use `LocalContentColor.current` inside your slot to inherit it automatically.
 *   Use [SyntaxHighlightedCodeDefaults.LanguageLabel] as a starting point for customisation.
 *   Wrap your lambda in `remember` if it captures an unstable value.
 *   Ignored when [header] is customized.
 * @param actions Optional composable slot for trailing header actions (copy, edit, share, etc.).
 *   `null` hides all trailing actions. The slot runs with a [RowScope] receiver so multiple
 *   actions lay out in a row without building your own [Row], and receives an `onCopy` action
 *   pre-wired to copy the displayed code (windowed by [LineConfig.lineRange] if set) to the
 *   system clipboard (or call [onCopyClick] if provided).
 *   The default renders [SyntaxHighlightedCodeDefaults.CopyButton].
 *   Wrap your lambda in `remember` if it captures unstable values.
 *   Ignored when [header] is customized.
 * @param header Optional coarse-grained slot that replaces the entire header row (language badge
 *   and actions). `null` renders no header chrome at all. The slot receives an `onCopy` action
 *   pre-wired to copy the displayed code to the system clipboard (or call [onCopyClick] if provided).
 *   When customized, [languageLabel] and [actions] are ignored - the custom header
 *   owns the chrome. The default delegates to [SyntaxHighlightedCodeDefaults.Header], which lays
 *   out [languageLabel] on the left and [actions] on the right.
 *   Wrap your lambda in `remember` if it captures unstable values.
 * @param onCopyClick Optional custom copy handler receiving the displayed code (windowed by
 *   [LineConfig.lineRange] if set). If `null`, copies to the system clipboard.
 *   This callback is your signal that a copy occurred - use it to show your own feedback
 *   (e.g. a `Snackbar`, `Toast`, or animated indicator). The library does not show any
 *   built-in "Copied!" confirmation.
 * @param onHighlightComplete Optional callback invoked with a [HighlightResult] when highlighting
 *   succeeds. Use [HighlightResult.durationMs] for timing, [HighlightResult.spanCount] to detect
 *   silent failures (0 = no tokens produced), and [HighlightResult.language] to confirm the
 *   language that was highlighted. Useful for performance metrics and test harnesses.
 * @param onError Optional callback invoked with the [HighlightException] when highlighting fails.
 *   The composable always falls back to plain unstyled text on failure - this callback is purely
 *   observational and does not affect the rendered output.
 * @param placeholder Optional composable rendered while highlighting is in progress (before the
 *   first highlight result is available). When `null` (default), the raw unstyled code is shown
 *   until highlighting completes - preserving the existing behavior. The displayed code string
 *   (windowed by [LineConfig.lineRange] if set) is passed so the placeholder can render it styled
 *   differently (e.g., dimmed or with a shimmer overlay).
 */
@Composable
public fun SyntaxHighlightedCode(
    code: String,
    language: String,
    modifier: Modifier = Modifier,
    theme: HighlightTheme = LocalHighlightTheme.current,
    style: CodeBlockStyle = CodeBlockStyle.Default,
    lineConfig: LineConfig = LineConfig.Default,
    scrollState: ScrollState = rememberScrollState(),
    gutterContent: (@Composable (GutterLineInfo) -> Unit)? = null,
    languageLabel: (@Composable () -> Unit)? =
        if (language.isNotBlank()) DefaultLanguageLabelSentinel else null,
    actions: (@Composable RowScope.(onCopy: () -> Unit) -> Unit)? = DefaultActionsSentinel,
    header: (@Composable (onCopy: () -> Unit) -> Unit)? = DefaultHeaderSentinel,
    onCopyClick: ((String) -> Unit)? = null,
    onHighlightComplete: ((HighlightResult) -> Unit)? = null,
    onError: ((HighlightException) -> Unit)? = null,
    placeholder: (@Composable (code: String) -> Unit)? = null,
) {
    // Remember derived colors and text styles keyed on theme, style, and resolution state.
    // Base colors use safe theme metadata without blocking asset I/O or CSS parsing on the
    // Main thread, falling back to style defaults until the theme is resolved.
    val isThemeResolved = theme.isColorMapInitialized
    val backgroundColor =
        remember(theme, style, isThemeResolved) {
            theme.safeBackgroundColor()?.takeIf { it != Color.Unspecified }
                ?: style.fallbackBackgroundColor
        }
    val textColor =
        remember(theme, style, isThemeResolved) {
            theme.safeDefaultTextColor()?.takeIf { it != Color.Unspecified }
                ?: style.fallbackTextColor
        }
    val lineNumberColor =
        remember(theme, style, isThemeResolved) {
            style.lineNumbers?.color?.takeIf { it != Color.Unspecified }
                ?: (theme.safeDefaultTextColor()?.takeIf { it != Color.Unspecified } ?: style.fallbackTextColor).copy(alpha = 0.4f)
        }
    val isDarkTheme = remember(backgroundColor) { isDarkColor(backgroundColor) }

    // Apply the theme's foreground color on top of the caller-supplied text style.
    val themedCodeStyle = remember(theme, style, isThemeResolved) { style.textStyle.copy(color = textColor) }
    val themedLineNumStyle = remember(theme, style, isThemeResolved) { style.textStyle.copy(color = lineNumberColor) }

    val lineRange = lineConfig.lineRange
    val displayedRawCodeOrNull =
        remember(code, lineRange) {
            if (lineRange != null) sliceTextOrNull(code, lineRange) else code
        }
    val isOutOfRange = displayedRawCodeOrNull == null
    val displayedRawCode = displayedRawCodeOrNull ?: ""

    // In Android Studio Preview, WebView cannot be created. Render a themed fallback
    // (using the active theme's background and text colors) so that @Preview composables
    // work without crashing.
    if (LocalInspectionMode.current) {
        Surface(
            modifier = modifier.testTag("syntax-highlighted-code"),
            shape = style.shape,
            color = backgroundColor,
            contentColor = textColor,
        ) {
            CodeLineBlock(
                displayAnnotated = null,
                displayRaw = displayedRawCode,
                codeTextStyle = themedCodeStyle,
                lineNumTextStyle = themedLineNumStyle,
                isDarkTheme = isDarkTheme,
                style = style,
                lineConfig = lineConfig,
                gutterContent = gutterContent,
                isOutOfRange = isOutOfRange,
            )
        }
        return
    }

    val latestOnError = rememberUpdatedState(onError)
    var highlightFailed by remember(code, language, theme) { mutableStateOf(false) }
    val highlightedState =
        rememberHighlightedCode(
            code = code,
            language = language,
            theme = theme,
            onHighlightComplete = onHighlightComplete,
            onError = { error ->
                highlightFailed = true
                latestOnError.value?.invoke(error)
            },
        )
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    val onCopyAction: () -> Unit =
        remember(displayedRawCode, onCopyClick, clipboard, scope) {
            {
                val handler = onCopyClick
                if (handler != null) {
                    handler(displayedRawCode)
                } else {
                    scope.launch {
                        clipboard.setClipEntry(
                            ClipEntry(ClipData.newPlainText("code", displayedRawCode)),
                        )
                    }
                }
            }
        }

    Surface(
        modifier = modifier.testTag("syntax-highlighted-code"),
        shape = style.shape,
        color = backgroundColor,
        contentColor = textColor,
    ) {
        Column {
            // Header: language badge + actions (or a fully custom header slot)
            CodeBlockHeader(
                language = language,
                style = style,
                onCopy = onCopyAction,
                languageLabel = languageLabel,
                actions = actions,
                header = header,
            )

            // Code content with horizontal scroll. Scroll position resets to 0 when code
            // changes, but survives configuration changes via rememberSaveable and rememberScrollState.
            var previousCode by rememberSaveable { mutableStateOf(code) }
            LaunchedEffect(code) {
                if (code != previousCode) {
                    previousCode = code
                    scrollState.scrollTo(0)
                }
            }

            val viewportWidthRef = remember { ViewportWidthRef() }
            HorizontallyScrollableCodeContainer(
                scrollState = scrollState,
                viewportWidthRef = viewportWidthRef,
            ) {
                val highlighted = highlightedState.value
                val placeholderContent = placeholder
                val shouldShowPlaceholder = highlighted == null && placeholderContent != null && !highlightFailed
                if (shouldShowPlaceholder) {
                    SelectionContainer {
                        CodeLineBlock(
                            displayAnnotated = null,
                            displayRaw = displayedRawCode,
                            codeTextStyle = themedCodeStyle,
                            lineNumTextStyle = themedLineNumStyle,
                            isDarkTheme = isDarkTheme,
                            style = style,
                            lineConfig = lineConfig,
                            gutterContent = gutterContent,
                            isOutOfRange = isOutOfRange,
                            viewportWidthRef = viewportWidthRef,
                            placeholder = { placeholderContent(displayedRawCode) },
                        )
                    }
                } else {
                    AnimatedContent(
                        targetState = highlighted,
                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                        label = "syntax-highlight-fade",
                    ) { animatedHighlighted ->
                        val displayedAnnotated =
                            remember(animatedHighlighted, lineRange, displayedRawCode) {
                                val sliced =
                                    if (animatedHighlighted != null && lineRange != null) {
                                        sliceAnnotatedStringOrNull(animatedHighlighted, lineRange)
                                    } else {
                                        animatedHighlighted
                                    }
                                if (sliced != null && sliced.text.isEmpty() && displayedRawCode.isNotEmpty()) {
                                    null
                                } else {
                                    sliced
                                }
                            }
                        SelectionContainer {
                            CodeLineBlock(
                                displayAnnotated = displayedAnnotated,
                                displayRaw = displayedRawCode,
                                codeTextStyle = themedCodeStyle,
                                lineNumTextStyle = themedLineNumStyle,
                                isDarkTheme = isDarkTheme,
                                style = style,
                                lineConfig = lineConfig,
                                gutterContent = gutterContent,
                                isOutOfRange = isOutOfRange,
                                viewportWidthRef = viewportWidthRef,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun SyntaxHighlightedCodeDefaultPreview() {
    SyntaxHighlightedCode(
        code = "fun hello() = println(\"Hello!\")",
        language = "kotlin",
        theme = rememberTomorrowLightTheme(),
    )
}

@Preview(showBackground = true)
@Composable
private fun SyntaxHighlightedCodeLineNumbersPreview() {
    SyntaxHighlightedCode(
        code = "fun hello() = println(\"Hello!\")\nval x = 42\nprintln(x)",
        language = "kotlin",
        style = CodeBlockStyle(lineNumbers = LineNumberStyle.Default),
        theme = rememberTomorrowLightTheme(),
    )
}

@Preview(showBackground = true)
@Composable
private fun SyntaxHighlightedCodeDiffPreview() {
    SyntaxHighlightedCode(
        code = "fun hello() {\n    println(\"Old\")\n    println(\"New\")\n}",
        language = "kotlin",
        style = CodeBlockStyle(lineNumbers = LineNumberStyle.Default),
        lineConfig =
            LineConfig(
                startLine = 10,
                decorations =
                    mapOf(
                        11 to LineDecoration.Removed,
                        12 to LineDecoration.Added,
                    ),
            ),
        theme = rememberTomorrowLightTheme(),
    )
}

@Preview(showBackground = true)
@Composable
private fun SyntaxHighlightedCodeHeaderPreview() {
    SyntaxHighlightedCode(
        code = "fun hello() = println(\"Hello!\")",
        language = "kotlin",
        theme = rememberTomorrowLightTheme(),
    )
}
