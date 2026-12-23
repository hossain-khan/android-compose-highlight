<picture>
  <source media="(prefers-color-scheme: dark)" srcset="resources/banner/readme-banner-dark.png" />
  <source media="(prefers-color-scheme: light)" srcset="resources/banner/readme-banner-light.png" />
  <img alt="Compose Highlight for Android" src="resources/banner/readme-banner-dark.png" />
</picture>

[![CI](https://github.com/hossain-khan/android-compose-highlight/actions/workflows/ci.yml/badge.svg)](https://github.com/hossain-khan/android-compose-highlight/actions/workflows/ci.yml)
[![codecov](https://codecov.io/github/hossain-khan/android-compose-highlight/graph/badge.svg?token=MHCCHQVSLX)](https://codecov.io/github/hossain-khan/android-compose-highlight) [![Maven Central](https://img.shields.io/maven-central/v/dev.hossain/compose-highlight?color=brown)](https://central.sonatype.com/artifact/dev.hossain/compose-highlight)
[![Android Weekly](https://androidweekly.net/issues/issue-727/badge)](https://androidweekly.net/issues/issue-727) [![Downloads for dev.hossain.codesnippet](https://playbadges.pavi2410.com/badge/downloads?id=dev.hossain.codesnippet&pretty)](https://play.google.com/store/apps/details?id=dev.hossain.codesnippet&pcampaignid=web_share)

# <img src="docs/assets/images/logo-plain.png" height="26" alt="Compose Code Highlight Logo"> Compose Highlight for Android

A Jetpack Compose library for beautiful syntax highlighting - powered by
[Highlight.js](https://highlightjs.org/) running in a hidden WebView, converting tokenised HTML to
native Compose `AnnotatedString`. Supports 190+ languages with no custom lexers to maintain.

**[📚 Full documentation →](https://hossain-khan.github.io/android-compose-highlight/)**

## Install

```kotlin
dependencies {
    implementation("dev.hossain:compose-highlight:0.41.1")
}
```

## Quick Start

Wrap your UI hierarchy in `HighlightThemeProvider`, then use any of the three built-in composables:

```kotlin
HighlightThemeProvider(
    lightHighlightTheme = rememberTomorrowLightTheme(),
    darkHighlightTheme = rememberTomorrowNightTheme(),
) {
    // 1. Static Code Block (for docs, snippets, guides)
    // Note: LineNumberStyle ships in the next release after 0.41.1 (use showLineNumbers = true on 0.41.1).
    SyntaxHighlightedCode(
        code     = "data class Config(val enableHighlight: Boolean = true)",
        language = "kotlin",
        style    = CodeBlockStyle(lineNumbers = LineNumberStyle.Default),
    )

    // 2. Real-time / LLM Streaming Code Block (zero-flicker progressive rendering)
    StreamingSyntaxHighlightedCode(
        code     = streamedText,
        language = "typescript",
        style    = CodeBlockStyle(lineNumbers = LineNumberStyle.Default),
    )

    // 3. Interactive Code Editor (debounced inline syntax highlighting)
    var editorValue by remember { mutableStateOf(TextFieldValue("val x = 42")) }
    SyntaxHighlightedTextEditor(
        value           = editorValue,
        onValueChange   = { editorValue = it },
        language        = "kotlin",
    )
}
```

## Demo

> 📊 Performance: Cold start ~120-180ms & warm start ~8-20ms, see more details and comparison [here](https://github.com/hossain-khan/android-syntax-highlighter-compose#quick-comparison). Or, use the performance check UI in sample app 📱

<!-- markdownlint-disable MD013 MD033 -->
| Sample App | All Themes |
| ---- | ----- |
| <video src="https://github.com/user-attachments/assets/5dc18969-396a-45de-849b-0f8e3e9ffd26"> | <video src="https://github.com/user-attachments/assets/ed155002-be9b-4ba4-898b-35597cced0da"> |
<!-- markdownlint-enable MD013 MD033 -->

### Production App Demo

See it in action in the <img alt="google-play" src="https://github.com/user-attachments/assets/18725aa7-ea0b-4d6d-962a-e0358703041c" height="14"> [CodeMateX](https://play.google.com/store/apps/details?id=dev.hossain.codematex&pcampaignid=web_share) app's code block settings.

<!--img width="2560" height="1600" alt="Demo Settings Screen for Compose Highlight Code Block Settings" src="https://github.com/user-attachments/assets/d9aac6fd-9e64-4b67-8958-7f87b897c1a3" /-->

<img width="1784" height="1120" alt="CodeMateX Demo" src="https://github.com/user-attachments/assets/e04b5bd0-3832-4321-859f-73b77a767066" />


### Official Demo App

Checkout the official library demo app <img alt="google-play" src="https://github.com/user-attachments/assets/18725aa7-ea0b-4d6d-962a-e0358703041c" height="14"> [Snippet](https://play.google.com/store/apps/details?id=dev.hossain.codesnippet&pcampaignid=web_share) from the Google Play store.

<img width="300" alt="snippet-app" src="https://github.com/user-attachments/assets/b815aec8-1edb-4173-a16d-5da5bf88e288" />


## Links

- 📚 **Docs:** [github.io/android-compose-highlight/](https://hossain-khan.github.io/android-compose-highlight/)
- 🔖 **API Reference:** [github.io/android-compose-highlight/api/](https://hossain-khan.github.io/android-compose-highlight/api/)
- 📝 **Blog:** [hossain.dev/syntax-highlighting-on-android-highlight-js-native-compose-engine/](https://hossain.dev/posts/syntax-highlighting-on-android-highlight-js-native-compose-engine/)
- 📱 **Sample App:** [sample](https://github.com/hossain-khan/android-compose-highlight/tree/main/sample) [[⬇️ APK]](https://github.com/hossain-khan/android-compose-highlight/releases/latest)
- 📽️ **Official Demo App:** [Snippet - Code Notebook](https://play.google.com/store/apps/details?id=dev.hossain.codesnippet&pcampaignid=web_share)
- ✨ **Compare Other Libs:** [github.com/android-syntax-highlighter-compose](https://github.com/hossain-khan/android-syntax-highlighter-compose)

## License

MIT
