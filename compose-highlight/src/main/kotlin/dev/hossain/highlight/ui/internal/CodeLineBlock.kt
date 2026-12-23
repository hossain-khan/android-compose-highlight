package dev.hossain.highlight.ui.internal

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.AlignmentLine
import androidx.compose.ui.layout.FirstBaseline
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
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
import dev.hossain.highlight.ui.LineDecoration
import dev.hossain.highlight.ui.LineNumberStyle
import dev.hossain.highlight.ui.SyntaxHighlightedCodeDefaults
import kotlin.math.roundToInt

/**
 * Mutable holder carrying the bounded viewport width in pixels from the outer layout modifier
 * (before `horizontalScroll` relaxes `maxWidth` to `Infinity`) into [CodeLineBlock], without
 * using `SubcomposeLayout` / `BoxWithConstraints` so parent intrinsic measurements work.
 *
 * Marked `@Stable` because [px] is only written and read during the layout phase and never
 * triggers composition invalidations.
 */
@Stable
internal class ViewportWidthRef {
    var px: Int = 0
}

/**
 * A single precomputed decorated row (`rowIndex` 0-based within displayed lines) and its
 * resolved background [color].
 */
private class DecoratedRow(
    val rowIndex: Int,
    val color: Color,
)

/**
 * Wraps [content] in a horizontally scrollable container that captures the bounded viewport
 * width via [Modifier.layout] (preserving full intrinsic measurement support unlike
 * `BoxWithConstraints`).
 */
@Composable
internal fun HorizontallyScrollableCodeContainer(
    scrollState: ScrollState,
    viewportWidthRef: ViewportWidthRef,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Box(
        modifier =
            modifier
                .layout { measurable, constraints ->
                    viewportWidthRef.px = if (constraints.hasBoundedWidth) constraints.maxWidth else 0
                    val placeable = measurable.measure(constraints)
                    layout(placeable.width, placeable.height) {
                        placeable.placeRelative(0, 0)
                    }
                }.horizontalScroll(scrollState),
    ) {
        content()
    }
}

/**
 * Shared code-body renderer used by `SyntaxHighlightedCode`, its placeholder state, and
 * `StreamingSyntaxHighlightedCode`.
 *
 * Responsibilities:
 * - Preserves a single `Text` composable for the code body so `SelectionContainer` selection
 *   and text measurement stay fast and accurate.
 * - Uses a single `Text` fast-path for default sequential line numbers (zero extra layout nodes).
 * - Uses a [TextLayoutResult]-driven [PixelAlignedGutter] when a custom `gutterContent` slot
 *   is provided, wrapping each line slot in a `Box` so every logical line contributes exactly
 *   one measurable and aligning text lines by `FirstBaseline`.
 * - Keys `textLayoutResult` by the displayed text so updates that add/remove lines never read
 *   stale layout offsets.
 * - Caches decorated rows so `drawBehind` only iterates decorated lines rather than scanning
 *   every line on redraw.
 * - Skips line counting completely when no gutter and no decorations are active.
 * - Renders no gutter entries or decorations when [isOutOfRange] is `true`.
 * - Draws full-width line decoration background tints behind gutter, spacing, padding, and code,
 *   extending to at least [viewportWidthRef]`.px` for short code blocks while supporting
 *   intrinsic measurements.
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
    isOutOfRange: Boolean = false,
    viewportWidthRef: ViewportWidthRef? = null,
    placeholder: (@Composable () -> Unit)? = null,
) {
    val lineNumbersStyle = style.lineNumbers
    val showAnyGutter = !isOutOfRange && (gutterContent != null || lineNumbersStyle != null)
    val layoutDirection = LocalLayoutDirection.current
    val padding = style.padding
    val startPadding = padding.calculateStartPadding(layoutDirection)
    val endPadding = padding.calculateEndPadding(layoutDirection)
    val topPadding = padding.calculateTopPadding()
    val bottomPadding = padding.calculateBottomPadding()

    // Text rendered inside the code body (guaranteed to match what the gutter aligns against).
    val effectiveText = displayAnnotated?.text ?: displayRaw
    val hasDecorations = !isOutOfRange && placeholder == null && lineConfig.decorations.isNotEmpty()

    // Memoize line-start offsets only when needed for highlight drawing or custom gutter alignment.
    val needsOffsets = !isOutOfRange && placeholder == null && (hasDecorations || gutterContent != null)
    val lineStartOffsets =
        remember(effectiveText, needsOffsets) {
            if (needsOffsets) computeLineStartOffsets(effectiveText) else LineStartOffsets.Empty
        }
    val lineCount =
        remember(effectiveText, isOutOfRange, needsOffsets, showAnyGutter, lineStartOffsets) {
            when {
                isOutOfRange -> 0
                needsOffsets -> lineStartOffsets.size
                showAnyGutter -> countLines(effectiveText)
                else -> 0
            }
        }

    // Cache only the rows that actually have a visible decoration so drawBehind is O(decorated).
    val decoratedRows =
        remember(hasDecorations, lineCount, lineConfig.startLine, lineConfig.decorations, isDarkTheme) {
            if (!hasDecorations || lineCount <= 0) {
                emptyList()
            } else {
                buildList {
                    for (i in 0 until lineCount) {
                        val decoration = lineConfig.decorations[lineConfig.startLine + i] ?: continue
                        val color = resolveLineBackgroundColor(decoration, isDarkTheme)
                        if (color != Color.Unspecified && color.alpha > 0f) {
                            add(DecoratedRow(rowIndex = i, color = color))
                        }
                    }
                }
            }
        }

    // Key layout state to the displayed text so line additions/removals never read stale offsets.
    var textLayoutResult by remember(effectiveText) { mutableStateOf<TextLayoutResult?>(null) }

    val density = LocalDensity.current
    val fallbackLineHeightDp =
        remember(codeTextStyle.lineHeight, density) {
            with(density) {
                if (codeTextStyle.lineHeight.isSp) {
                    codeTextStyle.lineHeight.toDp()
                } else {
                    SyntaxHighlightedCodeDefaults.codeTextStyle.lineHeight.toDp()
                }
            }
        }

    val highlightDrawModifier =
        if (decoratedRows.isNotEmpty()) {
            Modifier.drawBehind {
                val layout = textLayoutResult ?: return@drawBehind
                val layoutText = layout.layoutInput.text.text
                if (layoutText != effectiveText) return@drawBehind
                val maxLineIndex = layout.lineCount - 1
                if (maxLineIndex < 0) return@drawBehind

                for (row in decoratedRows) {
                    val i = row.rowIndex
                    if (i >= lineStartOffsets.size) continue
                    val startOffset = lineStartOffsets[i].coerceIn(0, layoutText.length)
                    val endOffset =
                        if (i + 1 < lineStartOffsets.size) {
                            computeLineEndOffset(layoutText, startOffset, lineStartOffsets[i + 1])
                        } else {
                            layoutText.length
                        }
                    val firstVisualLine = layout.getLineForOffset(startOffset).coerceIn(0, maxLineIndex)
                    val lastVisualLine = layout.getLineForOffset(endOffset).coerceIn(firstVisualLine, maxLineIndex)
                    val top = layout.getLineTop(firstVisualLine)
                    val bottom = layout.getLineBottom(lastVisualLine)

                    drawRect(
                        color = row.color,
                        topLeft = Offset(0f, top),
                        size = Size(size.width, bottom - top),
                    )
                }
            }
        } else {
            Modifier
        }

    val minWidthModifier =
        if (decoratedRows.isNotEmpty() && viewportWidthRef != null) {
            Modifier.layout { measurable, constraints ->
                val minW = viewportWidthRef.px
                val childConstraints =
                    if (minW > constraints.minWidth && minW <= constraints.maxWidth) {
                        constraints.copy(minWidth = minW)
                    } else {
                        constraints
                    }
                val placeable = measurable.measure(childConstraints)
                layout(placeable.width, placeable.height) {
                    placeable.placeRelative(0, 0)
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
                .then(minWidthModifier)
                .then(highlightDrawModifier),
    ) {
        if (isOutOfRange) {
            // Window starts past the end of the source (e.g. during streaming): render no
            // phantom blank line number or decorations.
            if (placeholder != null) {
                Box(modifier = Modifier.padding(start = startPadding, end = endPadding)) {
                    placeholder()
                }
            }
        } else if (!showAnyGutter && placeholder == null) {
            // Fast path: no gutter at all.
            CodeText(
                annotated = displayAnnotated,
                raw = displayRaw,
                style = codeTextStyle,
                onTextLayout = if (decoratedRows.isNotEmpty()) { result -> textLayoutResult = result } else null,
                modifier = Modifier.padding(start = startPadding, end = endPadding),
            )
        } else {
            Row(modifier = Modifier.padding(start = startPadding, end = endPadding)) {
                if (gutterContent != null) {
                    CompositionLocalProvider(LocalTextStyle provides lineNumTextStyle) {
                        PixelAlignedGutter(
                            lineCount = lineCount,
                            lineStartOffsets = lineStartOffsets,
                            expectedText = effectiveText,
                            startLine = lineConfig.startLine,
                            decorations = lineConfig.decorations,
                            textLayoutResult = if (placeholder == null) textLayoutResult else null,
                            fallbackLineHeightDp = fallbackLineHeightDp,
                            minWidth = lineNumbersStyle?.width ?: SyntaxHighlightedCodeDefaults.lineNumberWidth,
                            gutterContent = gutterContent,
                        )
                    }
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
                            if (decoratedRows.isNotEmpty() || gutterContent != null) { result -> textLayoutResult = result } else null,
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
 *
 * Each slot invocation is wrapped in a [Box] so callers may emit zero, one, or multiple child
 * composables without breaking the 1:1 line-to-measurable mapping.
 */
@Composable
private fun PixelAlignedGutter(
    lineCount: Int,
    lineStartOffsets: LineStartOffsets,
    expectedText: String,
    startLine: Int,
    decorations: Map<Int, LineDecoration>,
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
                Box(contentAlignment = Alignment.CenterEnd) {
                    gutterContent(
                        GutterLineInfo(
                            lineNumber = lineNumber,
                            lineIndex = i,
                            totalLines = lineCount,
                            decoration = decorations[lineNumber],
                        ),
                    )
                }
            }
        },
    ) { measurables, constraints ->
        val rawLayout = textLayoutResult
        val layoutResult =
            if (rawLayout != null && rawLayout.layoutInput.text.text == expectedText) {
                rawLayout
            } else {
                null
            }
        val maxVisualLine = (layoutResult?.lineCount ?: 0) - 1
        val layoutText =
            layoutResult
                ?.layoutInput
                ?.text
                ?.text
                .orEmpty()

        val lineTops = IntArray(measurables.size)
        val lineHeights = IntArray(measurables.size)
        val lineBaselines = IntArray(measurables.size) { Int.MIN_VALUE }

        for (i in measurables.indices) {
            if (layoutResult != null && maxVisualLine >= 0 && i < lineStartOffsets.size) {
                val startOffset = lineStartOffsets[i].coerceIn(0, layoutText.length)
                val endOffset =
                    if (i + 1 < lineStartOffsets.size) {
                        computeLineEndOffset(layoutText, startOffset, lineStartOffsets[i + 1])
                    } else {
                        layoutText.length
                    }
                val firstVisual = layoutResult.getLineForOffset(startOffset).coerceIn(0, maxVisualLine)
                val lastVisual = layoutResult.getLineForOffset(endOffset).coerceIn(firstVisual, maxVisualLine)
                val top = layoutResult.getLineTop(firstVisual).roundToInt()
                val bottom = layoutResult.getLineBottom(lastVisual).roundToInt()
                lineTops[i] = top
                lineHeights[i] = (bottom - top).coerceAtLeast(0)
                lineBaselines[i] = layoutResult.getLineBaseline(firstVisual).roundToInt()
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
                val childBaseline = placeable[FirstBaseline]
                val targetBaseline = lineBaselines[i]
                val y =
                    if (targetBaseline != Int.MIN_VALUE && childBaseline != AlignmentLine.Unspecified) {
                        targetBaseline - childBaseline
                    } else {
                        lineTops[i]
                    }
                placeable.placeRelative(x = x, y = y)
            }
        }
    }
}
