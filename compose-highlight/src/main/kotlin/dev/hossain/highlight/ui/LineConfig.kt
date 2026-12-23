package dev.hossain.highlight.ui

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import java.util.Collections

/**
 * Styling and visibility configuration for the line-number gutter in [SyntaxHighlightedCode]
 * and [StreamingSyntaxHighlightedCode].
 *
 * Pass a [LineNumberStyle] instance to [CodeBlockStyle.lineNumbers] to enable line numbers,
 * or `null` (the default) to hide the gutter.
 *
 * ## Usage
 *
 * ```kotlin
 * // Enable line numbers with default width and theme-derived color
 * SyntaxHighlightedCode(
 *     code = snippet,
 *     language = "kotlin",
 *     style = CodeBlockStyle(lineNumbers = LineNumberStyle.Default),
 * )
 *
 * // Customize gutter width and fixed color
 * SyntaxHighlightedCode(
 *     code = snippet,
 *     language = "kotlin",
 *     style = CodeBlockStyle(
 *         lineNumbers = LineNumberStyle(
 *             width = 48.dp,
 *             color = Color(0xFF888888),
 *         ),
 *     ),
 * )
 * ```
 */
@Immutable
public data class LineNumberStyle(
    /**
     * Minimum width reserved for the line number gutter.
     *
     * The gutter automatically expands beyond this value for code blocks with 1,000+ lines
     * or larger typography to fit multi-digit line numbers without wrapping.
     */
    public val width: Dp = SyntaxHighlightedCodeDefaults.lineNumberWidth,
    /**
     * Color of the line number gutter text.
     *
     * Defaults to [Color.Unspecified], which derives the color from the active theme's
     * foreground color at 40% opacity. Override to use a fixed color.
     */
    public val color: Color = Color.Unspecified,
) {
    public companion object {
        /** Default line-number gutter style (32 dp minimum width, theme-derived color). */
        public val Default: LineNumberStyle = LineNumberStyle()
    }
}

/**
 * Configuration for line numbering offset, range windowing, and per-line background
 * decorations in [SyntaxHighlightedCode] and [StreamingSyntaxHighlightedCode].
 *
 * Line numbers in [decorations] correspond to **displayed** line numbers
 * (matching [startLine] / [lineRange]).
 *
 * ## Usage - Windowing and uniform highlighting
 *
 * ```kotlin
 * SyntaxHighlightedCode(
 *     code = fullSource,
 *     language = "kotlin",
 *     style = CodeBlockStyle(lineNumbers = LineNumberStyle.Default),
 *     lineConfig = LineConfig.highlighted(
 *         lineRange = 35..48,
 *         lines = setOf(38, 39, 44, 45),
 *     ),
 * )
 * ```
 *
 * ## Usage - Diff background highlights
 *
 * ```kotlin
 * SyntaxHighlightedCode(
 *     code = diffSnippet,
 *     language = "kotlin",
 *     style = CodeBlockStyle(lineNumbers = LineNumberStyle.Default),
 *     lineConfig = LineConfig(
 *         startLine = 120,
 *         decorations = mapOf(
 *             122 to LineDecoration.Removed,
 *             123 to LineDecoration.Added,
 *         ),
 *     ),
 * )
 * ```
 */
@Immutable
public class LineConfig(
    /**
     * Optional 1-indexed inclusive line range to crop and display from the source `code`
     * (e.g. `35..48`). Highlighting still runs on the full source before slicing so
     * multi-line comments and strings remain accurately colored.
     *
     * When `null`, all lines are displayed.
     */
    public val lineRange: IntRange? = null,
    /**
     * First line number displayed in the gutter.
     *
     * Defaults to [lineRange]`.first` when [lineRange] is provided, or `1` otherwise.
     */
    public val startLine: Int = lineRange?.first ?: 1,
    decorations: Map<Int, LineDecoration> = emptyMap(),
) {
    /**
     * Optional per-line background decorations keyed by **displayed** line number.
     *
     * The map is defensively snapshotted into an unmodifiable copy at construction time
     * so mutating the caller's map afterwards cannot leave Compose state stale.
     */
    public val decorations: Map<Int, LineDecoration> =
        if (decorations.isEmpty()) {
            emptyMap()
        } else {
            Collections.unmodifiableMap(LinkedHashMap(decorations))
        }

    init {
        require(startLine >= 0) { "startLine must be non-negative, was $startLine" }
        require(lineRange == null || (!lineRange.isEmpty() && lineRange.first >= 1)) {
            "lineRange must be a non-empty 1-indexed range, was $lineRange"
        }
    }

    public operator fun component1(): IntRange? = lineRange

    public operator fun component2(): Int = startLine

    public operator fun component3(): Map<Int, LineDecoration> = decorations

    public fun copy(
        lineRange: IntRange? = this.lineRange,
        startLine: Int = this.startLine,
        decorations: Map<Int, LineDecoration> = this.decorations,
    ): LineConfig =
        LineConfig(
            lineRange = lineRange,
            startLine = startLine,
            decorations = decorations,
        )

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is LineConfig) return false
        return lineRange == other.lineRange &&
            startLine == other.startLine &&
            decorations == other.decorations
    }

    override fun hashCode(): Int {
        var result = lineRange?.hashCode() ?: 0
        result = 31 * result + startLine
        result = 31 * result + decorations.hashCode()
        return result
    }

    override fun toString(): String = "LineConfig(lineRange=$lineRange, startLine=$startLine, decorations=$decorations)"

    public companion object {
        /** Default configuration showing all lines starting at 1 with no decorations. */
        public val Default: LineConfig = LineConfig()

        /**
         * Convenience factory for highlighting a uniform set of displayed lines with the same
         * [decoration] (defaults to [LineDecoration.Highlight]).
         *
         * @param lines Displayed line numbers to decorate.
         * @param lineRange Optional 1-indexed inclusive range to display.
         * @param startLine First displayed line number (defaults to `lineRange.first` or `1`).
         * @param decoration Decoration applied to every line in [lines].
         */
        public fun highlighted(
            lines: Set<Int>,
            lineRange: IntRange? = null,
            startLine: Int = lineRange?.first ?: 1,
            decoration: LineDecoration = LineDecoration.Highlight,
        ): LineConfig =
            LineConfig(
                lineRange = lineRange,
                startLine = startLine,
                decorations = lines.associateWith { decoration },
            )
    }
}

/**
 * Visual background decoration applied to a single displayed line.
 *
 * Preset values ([Highlight], [Added], [Removed], [Warning], [Error]) render subtle
 * background tints only. To render custom gutter visuals (such as `+`/`-` symbols,
 * warning icons, breakpoint dots, or custom line-number formatting), supply a
 * `gutterContent` slot on [SyntaxHighlightedCode] or [StreamingSyntaxHighlightedCode].
 *
 * ## Usage
 *
 * ```kotlin
 * val custom = LineDecoration(
 *     backgroundColor = Color(0x22FFC107),
 *     darkBackgroundColor = Color(0x33FFC107),
 * )
 * ```
 */
@Immutable
public data class LineDecoration(
    /** Line background tint in light mode (or both modes if [darkBackgroundColor] matches). */
    public val backgroundColor: Color = Color.Unspecified,
    /** Optional line background tint when the active theme is dark. */
    public val darkBackgroundColor: Color = backgroundColor,
) {
    public companion object {
        /** Subtle theme-aware line emphasis. */
        public val Highlight: LineDecoration =
            LineDecoration(
                backgroundColor = Color.Black.copy(alpha = 0.06f),
                darkBackgroundColor = Color.White.copy(alpha = 0.10f),
            )

        /** Subtle green background tint for added diff lines. */
        public val Added: LineDecoration =
            LineDecoration(
                backgroundColor = Color(0x222EA043),
                darkBackgroundColor = Color(0x332EA043),
            )

        /** Subtle red background tint for removed diff lines. */
        public val Removed: LineDecoration =
            LineDecoration(
                backgroundColor = Color(0x22F85149),
                darkBackgroundColor = Color(0x33F85149),
            )

        /** Subtle amber background tint for warning lines. */
        public val Warning: LineDecoration =
            LineDecoration(
                backgroundColor = Color(0x22D29922),
                darkBackgroundColor = Color(0x33D29922),
            )

        /** Subtle red background tint for error lines. */
        public val Error: LineDecoration =
            LineDecoration(
                backgroundColor = Color(0x29F85149),
                darkBackgroundColor = Color(0x3DF85149),
            )
    }
}

/**
 * Metadata passed to custom `gutterContent` slots for each displayed line.
 *
 * Wrapping fields in a data class allows adding new properties in future releases
 * without breaking existing lambda signatures.
 */
@Immutable
public data class GutterLineInfo(
    /** Displayed line number (offset by [LineConfig.startLine]). */
    public val lineNumber: Int,
    /** 0-based line index within the displayed code block. */
    public val lineIndex: Int,
    /** Total number of displayed lines. */
    public val totalLines: Int,
    /** Active [LineDecoration] for this line, if any. */
    public val decoration: LineDecoration? = null,
)
