package dev.hossain.highlight.ui.internal

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import dev.hossain.highlight.ui.CodeBlockStyle
import dev.hossain.highlight.ui.GutterLineInfo
import dev.hossain.highlight.ui.LineConfig
import dev.hossain.highlight.ui.LineNumberStyle
import dev.hossain.highlight.ui.SyntaxHighlightedCodeDefaults
import kotlin.math.roundToInt

/**
 * Shared code-body renderer used by `SyntaxHighlightedCode`, its placeholder state, and
 * `StreamingSyntaxHighlightedCode`.
 *
 * Responsibilities:
 * - Preserves a single `Text` composable for the code body so `SelectionContainer` selection
 *   and text measurement stay fast and accurate.
 * - Uses a single `Text` fast-path for default sequential line numbers (zero extra layout nodes).
 * - Uses a [TextLayoutResult]-driven [PixelAlignedGutter] when a custom `gutterContent` slot
 *   is provided, guaranteeing exact vertical alignment with every logical line.
 * - Draws full-width line decoration background tints behind gutter, spacing, padding, and code.
 */
@Composable
internal fun CodeLineBlock(
    displayAnnotated: AnnotatedString?,
    displayRaw: String,
    codeTextStyle: TextStyle,
    lineNumTextStyle: TextStyle,
    isDarkTheme: Boolean,
    style: CodeBlockStyle,
    lineConfig: LineConfig,
    gutterContent: (@Composable (GutterLineInfo) -> Unit)?,
    modifier: Modifier = Modifier,
    placeholder: (@Composable () -> Unit)? = null,
) {
    val lineNumbersStyle = style.lineNumbers
    val showAnyGutter = gutterContent != null || lineNumbersStyle != null
    val layoutDirection = LocalLayoutDirection.current
    val padding = style.padding
    val startPadding = padding.calculateStartPadding(layoutDirection)
    val endPadding = padding.calculateEndPadding(layoutDirection)
    val topPadding = padding.calculateTopPadding()
    val bottomPadding = padding.calculateBottomPadding()

    // Text rendered inside the code body (guaranteed to match what the gutter aligns against).
    val effectiveText = displayAnnotated?.text ?: displayRaw
    val hasDecorations = placeholder == null && lineConfig.decorations.isNotEmpty()

    // Memoize line-start offsets only when needed for highlight drawing or custom gutter alignment.
    val needsOffsets = placeholder == null && (hasDecorations || gutterContent != null)
    val lineStartOffsets =
        remember(effectiveText, needsOffsets) {
            if (needsOffsets) computeLineStartOffsets(effectiveText) else IntArray(0)
        }
    val lineCount =
        remember(effectiveText, needsOffsets, lineStartOffsets) {
            if (needsOffsets) lineStartOffsets.size else countLines(effectiveText)
        }

    var textLayoutResult by remember { mutableStateOf<TextLayoutResult?>(null) }

    val highlightDrawModifier =
        if (hasDecorations) {
            Modifier.drawBehind {
                val layout = textLayoutResult ?: return@drawBehind
                val maxLineIndex = layout.lineCount - 1
                if (maxLineIndex < 0) return@drawBehind

                for (i in 0 until lineCount) {
                    val lineNumber = lineConfig.startLine + i
                    val decoration = lineConfig.decorations[lineNumber] ?: continue
                    val color = resolveLineBackgroundColor(decoration, isDarkTheme)
                    if (color == Color.Unspecified || color.alpha == 0f) continue

                    val startOffset = lineStartOffsets[i].coerceIn(0, layout.layoutInput.text.length)
                    val endOffset =
                        if (i + 1 < lineCount) {
                            (lineStartOffsets[i + 1] - 1).coerceIn(startOffset, layout.layoutInput.text.length)
                        } else {
                            layout.layoutInput.text.length
                        }
                    val firstVisualLine = layout.getLineForOffset(startOffset).coerceIn(0, maxLineIndex)
                    val lastVisualLine = layout.getLineForOffset(endOffset).coerceIn(firstVisualLine, maxLineIndex)
                    val top = layout.getLineTop(firstVisualLine)
                    val bottom = layout.getLineBottom(lastVisualLine)

                    drawRect(
                        color = color,
                        topLeft = Offset(0f, top),
                        size = Size(size.width, bottom - top),
                    )
                }
            }
        } else {
            Modifier
        }

    // Apply vertical padding outside the highlight container so layout.getLineTop(0) == 0f
    // aligns directly with the drawBehind origin; keep horizontal padding inside so background
    // highlights span smoothly across start and end padding.
    Box(
        modifier =
            modifier
                .padding(top = topPadding, bottom = bottomPadding)
                .then(highlightDrawModifier),
    ) {
        if (!showAnyGutter && placeholder == null) {
            // Fast path: no gutter at all.
            CodeText(
                annotated = displayAnnotated,
                raw = displayRaw,
                style = codeTextStyle,
                onTextLayout = if (hasDecorations) { result -> textLayoutResult = result } else null,
                modifier = Modifier.padding(start = startPadding, end = endPadding),
            )
        } else {
            Row(modifier = Modifier.padding(start = startPadding, end = endPadding)) {
                if (gutterContent != null) {
                    PixelAlignedGutter(
                        lineCount = lineCount,
                        lineStartOffsets = lineStartOffsets,
                        startLine = lineConfig.startLine,
                        decorations = lineConfig.decorations,
                        textLayoutResult = if (placeholder == null) textLayoutResult else null,
                        fallbackLineHeightDp = with(LocalDensity.current) { codeTextStyle.lineHeight.toDp() },
                        minWidth = lineNumbersStyle?.width ?: SyntaxHighlightedCodeDefaults.lineNumberWidth,
                        gutterContent = gutterContent,
                    )
                    Spacer(modifier = Modifier.width(SyntaxHighlightedCodeDefaults.lineNumberGutterSpacing))
                } else if (lineNumbersStyle != null) {
                    DefaultLineNumberGutter(
                        lineCount = lineCount,
                        startLine = lineConfig.startLine,
                        style = lineNumbersStyle,
                        textStyle = lineNumTextStyle,
                    )
                    Spacer(modifier = Modifier.width(SyntaxHighlightedCodeDefaults.lineNumberGutterSpacing))
                }

                if (placeholder != null) {
                    Box {
                        placeholder()
                    }
                } else {
                    CodeText(
                        annotated = displayAnnotated,
                        raw = displayRaw,
                        style = codeTextStyle,
                        onTextLayout =
                            if (hasDecorations || gutterContent != null) { result -> textLayoutResult = result } else null,
                    )
                }
            }
        }
    }
}

@Composable
private fun CodeText(
    annotated: AnnotatedString?,
    raw: String,
    style: TextStyle,
    onTextLayout: ((TextLayoutResult) -> Unit)?,
    modifier: Modifier = Modifier,
) {
    if (annotated != null) {
        if (onTextLayout != null) {
            Text(text = annotated, style = style, onTextLayout = onTextLayout, modifier = modifier)
        } else {
            Text(text = annotated, style = style, modifier = modifier)
        }
    } else {
        if (onTextLayout != null) {
            Text(text = raw, style = style, onTextLayout = onTextLayout, modifier = modifier)
        } else {
            Text(text = raw, style = style, modifier = modifier)
        }
    }
}

/**
 * Default fast-path gutter rendered as a single [Text] composable so line-height metrics match
 * the code body with zero per-line layout nodes.
 */
@Composable
private fun DefaultLineNumberGutter(
    lineCount: Int,
    startLine: Int,
    style: LineNumberStyle,
    textStyle: TextStyle,
) {
    val lineNumbers =
        remember(lineCount, startLine) {
            buildString {
                for (i in 0 until lineCount) {
                    if (i > 0) append('\n')
                    append(startLine + i)
                }
            }
        }

    Text(
        text = lineNumbers,
        style = textStyle,
        modifier = Modifier.widthIn(min = style.width),
        textAlign = TextAlign.End,
        softWrap = false,
    )
}

/**
 * Custom [Layout] placing each caller-provided `gutterContent` slot at the exact vertical
 * coordinate reported by [textLayoutResult], keeping icons, dots, and custom formatted numbers
 * pixel-aligned with the single code `Text`.
 */
@Composable
private fun PixelAlignedGutter(
    lineCount: Int,
    lineStartOffsets: IntArray,
    startLine: Int,
    decorations: Map<Int, dev.hossain.highlight.ui.LineDecoration>,
    textLayoutResult: TextLayoutResult?,
    fallbackLineHeightDp: Dp,
    minWidth: Dp,
    gutterContent: @Composable (GutterLineInfo) -> Unit,
) {
    val density = LocalDensity.current
    val minWidthPx = with(density) { minWidth.roundToPx() }
    val fallbackHeightPx = with(density) { fallbackLineHeightDp.roundToPx().coerceAtLeast(1) }

    Layout(
        content = {
            for (i in 0 until lineCount) {
                val lineNumber = startLine + i
                gutterContent(
                    GutterLineInfo(
                        lineNumber = lineNumber,
                        lineIndex = i,
                        totalLines = lineCount,
                        decoration = decorations[lineNumber],
                    ),
                )
            }
        },
    ) { measurables, constraints ->
        val layoutResult = textLayoutResult
        val maxVisualLine = (layoutResult?.lineCount ?: 0) - 1
        val textLength = layoutResult?.layoutInput?.text?.length ?: 0

        val lineTops = IntArray(measurables.size)
        val lineHeights = IntArray(measurables.size)

        for (i in measurables.indices) {
            if (layoutResult != null && maxVisualLine >= 0 && i < lineStartOffsets.size) {
                val startOffset = lineStartOffsets[i].coerceIn(0, textLength)
                val endOffset =
                    if (i + 1 < lineStartOffsets.size) {
                        (lineStartOffsets[i + 1] - 1).coerceIn(startOffset, textLength)
                    } else {
                        textLength
                    }
                val firstVisual = layoutResult.getLineForOffset(startOffset).coerceIn(0, maxVisualLine)
                val lastVisual = layoutResult.getLineForOffset(endOffset).coerceIn(firstVisual, maxVisualLine)
                val top = layoutResult.getLineTop(firstVisual).roundToInt()
                val bottom = layoutResult.getLineBottom(lastVisual).roundToInt()
                lineTops[i] = top
                lineHeights[i] = (bottom - top).coerceAtLeast(0)
            } else {
                lineTops[i] = i * fallbackHeightPx
                lineHeights[i] = fallbackHeightPx
            }
        }

        val childBaseConstraints = constraints.copy(minWidth = 0, minHeight = 0)
        var maxChildWidth = minWidthPx
        val placeables =
            measurables.mapIndexed { i, measurable ->
                val heightPx = lineHeights[i]
                val placeable =
                    measurable.measure(
                        childBaseConstraints.copy(minHeight = heightPx, maxHeight = heightPx),
                    )
                if (placeable.width > maxChildWidth) {
                    maxChildWidth = placeable.width
                }
                placeable
            }

        val totalHeight =
            if (layoutResult != null && maxVisualLine >= 0) {
                layoutResult.size.height
            } else {
                measurables.size * fallbackHeightPx
            }

        layout(width = maxChildWidth, height = totalHeight) {
            placeables.forEachIndexed { i, placeable ->
                val x = (maxChildWidth - placeable.width).coerceAtLeast(0)
                placeable.placeRelative(x = x, y = lineTops[i])
            }
        }
    }
}
