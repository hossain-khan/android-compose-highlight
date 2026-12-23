# Line Numbers, Windowing, and Diff Highlights

`SyntaxHighlightedCode` and `StreamingSyntaxHighlightedCode` configure line numbers through `CodeBlockStyle.lineNumbers` (`LineNumberStyle?`), line windowing and background highlights through `LineConfig`, and custom per-line gutter content through `gutterContent`.

## Enable line numbers

```kotlin
import dev.hossain.highlight.ui.CodeBlockStyle
import dev.hossain.highlight.ui.LineNumberStyle
import dev.hossain.highlight.ui.SyntaxHighlightedCode

SyntaxHighlightedCode(
    code     = snippet,
    language = "kotlin",
    style    = CodeBlockStyle(lineNumbers = LineNumberStyle.Default),
)
```

## Customize gutter width and color

The default gutter is `32.dp` wide. Increase it for snippets with many lines:

```kotlin
import dev.hossain.highlight.ui.CodeBlockStyle
import dev.hossain.highlight.ui.LineNumberStyle
import dev.hossain.highlight.ui.SyntaxHighlightedCode

SyntaxHighlightedCode(
    code     = snippet,
    language = "kotlin",
    style    = CodeBlockStyle(
        lineNumbers = LineNumberStyle(
            width = 48.dp,
            color = Color(0xFF888888),
        ),
    ),
)
```

When `LineNumberStyle.color` is `Color.Unspecified` (the default), the line numbers inherit the active theme's foreground color at reduced opacity, so they remain readable against any theme background without manual configuration.

## Windowing, starting line offset, and line highlighting

Use `LineConfig` to crop to a 1-indexed inclusive `lineRange`, start numbering from a custom offset (`startLine`), or apply per-line background tints (`decorations`). Highlighting still runs on the full `code` string before slicing so multi-line comments and strings remain accurately colored. When `lineRange` is set, the copy action copies the displayed window.

```kotlin
import dev.hossain.highlight.ui.CodeBlockStyle
import dev.hossain.highlight.ui.LineConfig
import dev.hossain.highlight.ui.LineDecoration
import dev.hossain.highlight.ui.LineNumberStyle
import dev.hossain.highlight.ui.SyntaxHighlightedCode

// Crop to lines 35..48 and emphasize lines 38, 39, and 44
SyntaxHighlightedCode(
    code       = fullSource,
    language   = "kotlin",
    style      = CodeBlockStyle(lineNumbers = LineNumberStyle.Default),
    lineConfig = LineConfig.highlighted(
        lineRange = 35..48,
        lines     = setOf(38, 39, 44),
    ),
)

// Diff background highlights starting at line 120 (tints only)
SyntaxHighlightedCode(
    code       = diffSnippet,
    language   = "kotlin",
    style      = CodeBlockStyle(lineNumbers = LineNumberStyle.Default),
    lineConfig = LineConfig(
        startLine   = 120,
        decorations = mapOf(
            122 to LineDecoration.Removed,
            123 to LineDecoration.Added,
        ),
    ),
)
```

## `LineDecoration` presets and custom colors

Preset `LineDecoration` values apply subtle, theme-aware background tints only (no gutter icons or symbols are added unless you provide `gutterContent`):

| Preset | Purpose |
| :--- | :--- |
| `LineDecoration.Highlight` | General emphasis or tutorial focus (black/white subtle tint) |
| `LineDecoration.Added` | Diff additions (subtle green tint) |
| `LineDecoration.Removed` | Diff deletions (subtle red tint) |
| `LineDecoration.Warning` | Warning lines (subtle amber tint) |
| `LineDecoration.Error` | Error lines (stronger red tint) |

Because `LineDecoration` is an `@Immutable data class`, you can define custom light/dark color pairs (`darkBackgroundColor` defaults to `backgroundColor` if omitted):

```kotlin
val focusTint = LineDecoration(
    backgroundColor     = Color(0x221F6FEB),
    darkBackgroundColor = Color(0x3358A6FF),
)

SyntaxHighlightedCode(
    code       = source,
    language   = "kotlin",
    style      = CodeBlockStyle(lineNumbers = LineNumberStyle.Default),
    lineConfig = LineConfig.highlighted(
        lines      = setOf(4, 5),
        decoration = focusTint,
    ),
)
```

Full API details are in Dokka under `LineNumberStyle`, `LineConfig`, `LineDecoration`, and `GutterLineInfo`.

## Custom gutter slot (`gutterContent`)

To display custom diff symbols (`+`/`-`), diagnostic markers, icons, or custom line-number formatting (such as zero-padding), provide a `gutterContent` slot. Each slot receives a `GutterLineInfo` and is aligned by `FirstBaseline` with the matching code line.

```kotlin
SyntaxHighlightedCode(
    code       = diffSnippet,
    language   = "kotlin",
    lineConfig = LineConfig(
        startLine   = 42,
        decorations = mapOf(
            44 to LineDecoration.Removed,
            45 to LineDecoration.Added,
        ),
    ),
    gutterContent = { info ->
        val marker = when (info.decoration) {
            LineDecoration.Added -> "+"
            LineDecoration.Removed -> "-"
            else -> " "
        }
        Text("$marker ${info.lineNumber}", fontFamily = FontFamily.Monospace)
    },
)
```

## Typical line count thresholds

| Lines | Recommended `LineNumberStyle.width` |
|---|---|
| 1-99 | `32.dp` (default) |
| 100-999 | `48.dp` |
| 1000+ | `56.dp` |

## Combining with scroll

For long snippets, pair with a `verticalScroll` modifier:

```kotlin
import dev.hossain.highlight.ui.CodeBlockStyle
import dev.hossain.highlight.ui.LineNumberStyle
import dev.hossain.highlight.ui.SyntaxHighlightedCode

SyntaxHighlightedCode(
    code     = longSnippet,
    language = "kotlin",
    style    = CodeBlockStyle(lineNumbers = LineNumberStyle.Default),
    modifier = Modifier
        .fillMaxWidth()
        .heightIn(max = 400.dp)
        .verticalScroll(rememberScrollState()),
)
```
