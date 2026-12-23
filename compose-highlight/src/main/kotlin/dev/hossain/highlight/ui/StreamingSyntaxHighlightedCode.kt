package dev.hossain.highlight.ui

import android.content.ClipData
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
 * Displays streaming, syntax-highlighted code in a styled block tailored for real-time token generation
 * (e.g. LLM responses, terminal logs, and live code generators).
 *
 * This composable is marked **experimental** ([ExperimentalHighlightApi]). Call sites must
 * opt in with `@OptIn(ExperimentalHighlightApi::class)` or propagate the annotation.
 *
 * ## Differences from [SyntaxHighlightedCode]
 * - **0 ms Streaming Latency:** As incoming text grows, new characters render immediately while
 *   spans from previous lines are preserved via span-transfer ([rememberStreamingHighlightedCode]).
 * - **No Animation Thrash:** Updates spans in-place without `AnimatedContent` cross-fading, avoiding
 *   visual ghosting during active token generation.
 * - **Streaming-Aware Scroll:** Horizontal scroll position is preserved while new tokens are appended
 *   to the stream, rather than resetting to `0` on every token.
 *
 * ## Usage
 *
 * ```kotlin
 * HighlightThemeProvider(
 *     lightHighlightTheme = rememberTomorrowLightTheme(),
 *     darkHighlightTheme  = rememberAtomOneDarkTheme(),
 * ) {
 *     StreamingSyntaxHighlightedCode(
 *         code     = streamingLlmResponse,
 *         language = "kotlin",
 *         style    = CodeBlockStyle(lineNumbers = LineNumberStyle.Default),
 *     )
 * }
 * ```
 *
 * @param code The source code to display (actively growing or static).
 * @param language Highlight.js language identifier (e.g. `"python"`, `"kotlin"`, `"json"`).
 * @param modifier Modifier for the outer container. Applies `testTag("streaming-syntax-highlighted-code")`
 *   to the outer surface.
 * @param theme The theme to use. Defaults to [LocalHighlightTheme].
 * @param style Visual style configuration - shape, padding, line-number gutter ([CodeBlockStyle.lineNumbers]),
 *   typography, etc.
 * @param lineConfig Optional line range windowing, starting line number offset, and per-line
 *   background decorations. Highlighting runs on the full [code] before slicing so multi-line
 *   constructs stay accurately colored as tokens arrive. When [LineConfig.lineRange] is set,
 *   the copy action copies the displayed window text.
 * @param debounceMs Delay in milliseconds to debounce highlight engine calls after token arrival.
 *   Defaults to [StreamingSyntaxHighlightedCodeDefaults.DEBOUNCE_MS] (200 ms).
 * @param triggerOnNewline Whether to trigger a background highlight run when a new newline (`\n`)
 *   is detected in the stream, progressively styling completed lines. Defaults to `true`.
 * @param minThrottleMs Minimum interval in milliseconds between consecutive newline-triggered
 *   highlight runs to avoid engine overload. Defaults to
 *   [StreamingSyntaxHighlightedCodeDefaults.MIN_THROTTLE_MS] (150 ms).
 * @param scrollState Hoisted scroll state for horizontal scrolling.
 * @param gutterContent Optional composable slot replacing the default line-number gutter for each
 *   displayed line. Each slot receives [GutterLineInfo] and is vertically aligned with the
 *   corresponding line in the code body. When non-null, the gutter is shown regardless of
 *   [CodeBlockStyle.lineNumbers].
 * @param languageLabel Optional composable for the language badge in the header. `null` hides it.
 *   Ignored when [header] is customized.
 * @param actions Optional composable slot for trailing header actions (copy, edit, share, etc.).
 *   `null` hides all trailing actions. Runs with a [RowScope] receiver and receives an `onCopy`
 *   action pre-wired to copy the displayed code (windowed by [LineConfig.lineRange] if set) to the
 *   system clipboard (or call [onCopyClick] if provided).
 *   The default renders [SyntaxHighlightedCodeDefaults.CopyButton].
 *   Ignored when [header] is customized.
 * @param header Optional coarse-grained slot that replaces the entire header row. `null` renders
 *   no header chrome at all. Receives an `onCopy` action pre-wired to copy the displayed code to
 *   the system clipboard (or call [onCopyClick] if provided). When customized, [languageLabel] and
 *   [actions] are ignored. The default delegates to [SyntaxHighlightedCodeDefaults.Header].
 * @param onCopyClick Optional custom copy callback receiving the displayed code (windowed by
 *   [LineConfig.lineRange] if set). When `null`, copies to the system clipboard.
 * @param onHighlightComplete Optional callback invoked with [HighlightResult] when highlighting succeeds.
 * @param onError Optional callback invoked with [HighlightException] when highlighting fails.
 */
@ExperimentalHighlightApi
@Composable
public fun StreamingSyntaxHighlightedCode(
    code: String,
    language: String,
    modifier: Modifier = Modifier,
    theme: HighlightTheme = LocalHighlightTheme.current,
    style: CodeBlockStyle = CodeBlockStyle.Default,
    lineConfig: LineConfig = LineConfig.Default,
    debounceMs: Long = StreamingSyntaxHighlightedCodeDefaults.DEBOUNCE_MS,
    triggerOnNewline: Boolean = true,
    minThrottleMs: Long = StreamingSyntaxHighlightedCodeDefaults.MIN_THROTTLE_MS,
    scrollState: ScrollState = rememberScrollState(),
    gutterContent: (@Composable (GutterLineInfo) -> Unit)? = null,
    languageLabel: (@Composable () -> Unit)? =
        if (language.isNotBlank()) DefaultLanguageLabelSentinel else null,
    actions: (@Composable RowScope.(onCopy: () -> Unit) -> Unit)? = DefaultActionsSentinel,
    header: (@Composable (onCopy: () -> Unit) -> Unit)? = DefaultHeaderSentinel,
    onCopyClick: ((String) -> Unit)? = null,
    onHighlightComplete: ((HighlightResult) -> Unit)? = null,
    onError: ((HighlightException) -> Unit)? = null,
) {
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

    val themedCodeStyle = remember(theme, style, isThemeResolved) { style.textStyle.copy(color = textColor) }
    val themedLineNumStyle = remember(theme, style, isThemeResolved) { style.textStyle.copy(color = lineNumberColor) }

    val lineRange = lineConfig.lineRange
    val displayedRawCodeOrNull =
        remember(code, lineRange) {
            if (lineRange != null) sliceTextOrNull(code, lineRange) else code
        }
    val isOutOfRange = displayedRawCodeOrNull == null
    val displayedRawCode = displayedRawCodeOrNull ?: ""

    if (LocalInspectionMode.current) {
        Surface(
            modifier = modifier.testTag("streaming-syntax-highlighted-code"),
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

    val highlightedCode =
        rememberStreamingHighlightedCode(
            code = code,
            language = language,
            theme = theme,
            debounceMs = debounceMs,
            triggerOnNewline = triggerOnNewline,
            minThrottleMs = minThrottleMs,
            onHighlightComplete = onHighlightComplete,
            onError = onError,
        )
    val displayedAnnotated =
        remember(highlightedCode, lineRange, displayedRawCode) {
            val sliced =
                if (lineRange != null) {
                    sliceAnnotatedStringOrNull(highlightedCode, lineRange)
                } else {
                    highlightedCode
                }
            if (sliced != null && sliced.text.isEmpty() && displayedRawCode.isNotEmpty()) {
                null
            } else {
                sliced
            }
        }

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

    var previousCode by rememberSaveable { mutableStateOf(code) }
    var previousLanguage by rememberSaveable { mutableStateOf(language) }

    LaunchedEffect(code, language) {
        val prev = previousCode
        val isAppend = code.startsWith(prev) && language == previousLanguage
        if (!isAppend) {
            scrollState.scrollTo(0)
        }
        previousCode = code
        previousLanguage = language
    }

    Surface(
        modifier = modifier.testTag("streaming-syntax-highlighted-code"),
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

            val viewportWidthRef = remember { ViewportWidthRef() }
            HorizontallyScrollableCodeContainer(
                scrollState = scrollState,
                viewportWidthRef = viewportWidthRef,
            ) {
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

@OptIn(ExperimentalHighlightApi::class)
@Preview(showBackground = true)
@Composable
private fun StreamingSyntaxHighlightedCodePreview() {
    StreamingSyntaxHighlightedCode(
        code = "fun stream() = println(\"Streaming...\")",
        language = "kotlin",
        theme = rememberTomorrowLightTheme(),
    )
}
