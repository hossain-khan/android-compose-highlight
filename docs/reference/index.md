# API Reference

Use this section as the human guide to the public API surface.

These pages focus on:

- when to use each API
- recommended integration patterns
- pitfalls and lifecycle/performance guidance

For exhaustive signatures, parameters, properties, and generated KDoc, use Dokka.

## Human reference guides

### UI APIs

- [`SyntaxHighlightedCode`](syntax-highlighted-code.md) - primary read-only code block composable
- [`StreamingSyntaxHighlightedCode`](streaming-syntax-highlighted-code.md) - experimental streaming code block composable
- [`SyntaxHighlightedTextEditor`](syntax-highlighted-text-editor.md) - experimental editable code field
- [`CodeBlockStyle`](code-block-style.md) - visual styling for code block layout, density, and `lineNumbers` (`LineNumberStyle`)
- [Line numbers, windowing, and diff highlights guide](../guides/line-numbers.md) - `LineConfig`, `LineDecoration`, and custom `gutterContent` slots

### Engine and theme APIs

- [`HighlightEngine`](highlight-engine.md) - low-level highlighting pipeline and lifecycle control
- [`HighlightTheme`](highlight-theme.md) - theme creation and identity behavior
- [`HighlightLanguage`](highlight-language.md) - extension-to-language mapping helper

## Full generated API (Dokka)

- [Dokka API Docs](https://hossain-khan.github.io/android-compose-highlight/api/)

Quick-entry Dokka pages:

- [dev.hossain.highlight.ui](https://hossain-khan.github.io/android-compose-highlight/api/compose-highlight/dev.hossain.highlight.ui/index.html)
- [dev.hossain.highlight.engine](https://hossain-khan.github.io/android-compose-highlight/api/compose-highlight/dev.hossain.highlight.engine/index.html)
