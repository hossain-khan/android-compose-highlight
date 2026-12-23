# Changelog

Full release history is maintained in [`CHANGELOG.md`](https://github.com/hossain-khan/android-compose-highlight/blob/main/CHANGELOG.md) in the repository root.

For release artifacts and APK downloads, see the [GitHub Releases page](https://github.com/hossain-khan/android-compose-highlight/releases).

## Recent highlights

### 0.42.0 - Line config, diff highlights, custom gutters, and highlight.js 11.13.0

- Added `LineConfig`, `LineDecoration` (`Highlight`, `Added`, `Removed`, `Warning`, `Error` tints), `GutterLineInfo`, and optional `gutterContent` slot on `SyntaxHighlightedCode` and `StreamingSyntaxHighlightedCode`
- Highlighting now runs on the full source before `lineRange` slicing so multi-line comments and strings stay accurate, and copy returns the displayed window
- BREAKING: Replaced `showLineNumbers` and `CodeBlockStyle.lineNumberWidth` / `lineNumberColor` with `CodeBlockStyle.lineNumbers: LineNumberStyle?` (defaults to `null`)
- Upgraded bundled highlight.js to 11.13.0 with ReDoS security fixes across 15+ grammars, Kotlin number literal fixes, new `odin` language, and refreshed sample themes
- Added a `Lines & Diff` showcase tab in the sample app and clarified focus observation (`state.hasFocus`) in `SyntaxHighlightedTextEditor` docs

### 0.41.1 - Editor horizontal scrolling arrow key navigation fix

- Restored vertical line navigation with Up and Down arrow keys when horizontal scrolling is enabled in `SyntaxHighlightedTextEditor`
- Trapped directional arrow keys at document boundaries to prevent accidental focus escape to outside UI controls
- Added support for Shift-based selection expansion during manual vertical line traversal

### 0.41.0 - Packaging fixes, dynamic engine recreation, and custom fonts

- Scoped ABI-exposed dependencies as `api` in published POM and Gradle module metadata
- Restarted highlighting effects dynamically when the active `HighlightEngine` changes or is recreated
- Added Fira Code custom font and programming ligature showcase to the sample app
- Upgraded WebKit to 1.18.0 and fixed documentation code snippets

### 0.40.0 - Reliability, lifecycle hardening, and theme safety

- Formalized explicit WebView lifecycle state machine with generation tracking to prevent destruction races
- Handled WebView renderer process crashes (`onRenderProcessGone`) with auto-recreation and typed exceptions
- Offloaded custom theme resolution from Main thread during initial composition with safe fallbacks and typed errors
- Unified build-time and runtime CSS theme parser behavior for hex colors, font styles, and `!important`
- Consolidated sample app demo tabs into 10 focused hubs with dedicated README Quick Start validation tab

### 0.39.0 - Actions and header slots

- Added `actions` trailing slot with `RowScope` receiver and pre-wired `onCopy` action to `SyntaxHighlightedCode` and `StreamingSyntaxHighlightedCode`
- Added coarse-grained `header` chrome slot for full top bar replacement (tabs, titlebars) and clean single-parameter headerless mode (`header = null`)
- Added `SyntaxHighlightedCodeDefaults.Header` exposing the standard header layout as a reusable composable
- BREAKING: Removed legacy `copyButton` parameter in favor of the more flexible `actions` and `header` slots
- Enabled Kotlin `explicitApi()` mode across `:compose-highlight` to enforce public API boundaries and explicit visibility

---

View the full CHANGELOG in the repo root.
