package dev.hossain.highlight.sample.sections

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.hossain.highlight.ui.CodeBlockStyle
import dev.hossain.highlight.ui.LineConfig
import dev.hossain.highlight.ui.LineDecoration
import dev.hossain.highlight.ui.LineNumberStyle
import dev.hossain.highlight.ui.SyntaxHighlightedCode

private val FULL_SERVICE_SNIPPET =
    """
    package dev.hossain.example

    /**
     * Multi-line block comment spanning above the cropped window.
     * Even when lineRange starts inside this comment, highlighting
     * stays accurate because the full source is tokenized first.
     */
    class UserRepository(private val api: UserApi) {
        private val cache = mutableMapOf<String, User>()

        suspend fun fetchUser(id: String): User? {
            cache[id]?.let { return it }
            val user = api.getUser(id) ?: return null
            cache[id] = user
            return user
        }

        fun invalidate(id: String) {
            cache.remove(id)
        }
    }
    """.trimIndent()

private val DIFF_SNIPPET =
    """
    data class RetryPolicy(
        val maxAttempts: Int = 3,
        val initialDelayMs: Long = 100L,
        val initialDelayMs: Long = 250L,
        val backoffMultiplier: Double = 2.0,
        val jitterEnabled: Boolean = true,
    )
    """.trimIndent()

private val DIAGNOSTICS_SNIPPET =
    """
    fun parsePort(raw: String): Int {
        val port = raw.toInt()
        if (port < 1024) {
            println("Privileged port selected")
        }
        return port
    }
    """.trimIndent()

/**
 * Showcases `LineNumberStyle`, `LineConfig` (windowing, `startLine`, background decorations),
 * and the customizable `gutterContent` slot.
 */
@Composable
internal fun LineConfigAndDiffSection(
    onCopyClick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var cropEnabled by remember { mutableStateOf(true) }
    val windowedConfig =
        remember(cropEnabled) {
            if (cropEnabled) {
                LineConfig.highlighted(
                    lineRange = 6..17,
                    lines = setOf(11, 13, 14),
                )
            } else {
                LineConfig.highlighted(
                    lines = setOf(11, 13, 14),
                )
            }
        }

    val diffConfig =
        remember {
            LineConfig(
                startLine = 42,
                decorations =
                    mapOf(
                        44 to LineDecoration.Removed,
                        45 to LineDecoration.Added,
                        47 to LineDecoration.Added,
                    ),
            )
        }

    val diagnosticsConfig =
        remember {
            LineConfig(
                startLine = 10,
                decorations =
                    mapOf(
                        11 to LineDecoration.Error,
                        13 to LineDecoration.Warning,
                    ),
            )
        }

    val numberedStyle = remember { CodeBlockStyle(lineNumbers = LineNumberStyle.Default) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // ── 1. Line range windowing + uniform highlight ────────────────────────
        SubSectionHeader("1. Line Range Windowing & Highlighting")
        Text(
            text =
                "Crop to lines 6..17 while highlighting lines 11, 13, and 14. The copy button " +
                    "copies the displayed window when lineRange is active.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = cropEnabled,
                onClick = { cropEnabled = true },
                label = { Text("Window (6..17)") },
            )
            FilterChip(
                selected = !cropEnabled,
                onClick = { cropEnabled = false },
                label = { Text("Full File (1..22)") },
            )
        }
        SyntaxHighlightedCode(
            code = FULL_SERVICE_SNIPPET,
            language = "kotlin",
            modifier = Modifier.fillMaxWidth(),
            style = numberedStyle,
            lineConfig = windowedConfig,
            onCopyClick = onCopyClick,
        )

        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

        // ── 2. Diff background tints (default gutter) ──────────────────────────
        SubSectionHeader("2. Diff Background Highlights (Default Gutter)")
        Text(
            text =
                "LineDecoration.Added and LineDecoration.Removed apply subtle theme-aware " +
                    "background tints only, starting at line 42.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        SyntaxHighlightedCode(
            code = DIFF_SNIPPET,
            language = "kotlin",
            modifier = Modifier.fillMaxWidth(),
            style = numberedStyle,
            lineConfig = diffConfig,
            onCopyClick = onCopyClick,
        )

        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

        // ── 3. Custom gutterContent slot (diff markers) ────────────────────────
        SubSectionHeader("3. Custom Gutter Slot: Diff Markers (+/-)")
        Text(
            text =
                "Provide gutterContent = { info -> ... } to render custom +/- indicators " +
                    "and formatting aligned pixel-for-pixel with each code line.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        SyntaxHighlightedCode(
            code = DIFF_SNIPPET,
            language = "kotlin",
            modifier = Modifier.fillMaxWidth(),
            style = numberedStyle,
            lineConfig = diffConfig,
            onCopyClick = onCopyClick,
            gutterContent = { info ->
                val (symbol, symbolColor) =
                    when (info.decoration) {
                        LineDecoration.Added -> "+" to Color(0xFF2EA043)
                        LineDecoration.Removed -> "-" to Color(0xFFF85149)
                        else -> " " to Color.Transparent
                    }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = info.lineNumber.toString(),
                        fontFamily = FontFamily.Monospace,
                        fontSize = 13.sp,
                        color = LocalContentColor.current.copy(alpha = 0.45f),
                    )
                    Text(
                        text = symbol,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = symbolColor,
                        modifier = Modifier.width(10.dp),
                    )
                }
            },
        )

        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

        // ── 4. Custom gutterContent slot (error/warning dots & zero-padding) ──
        SubSectionHeader("4. Custom Gutter Slot: Diagnostics & Zero-Padded Numbers")
        Text(
            text =
                "LineDecoration.Error and LineDecoration.Warning paired with a custom " +
                    "gutterContent dot marker and zero-padded line numbers.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        SyntaxHighlightedCode(
            code = DIAGNOSTICS_SNIPPET,
            language = "kotlin",
            modifier = Modifier.fillMaxWidth(),
            style = numberedStyle,
            lineConfig = diagnosticsConfig,
            onCopyClick = onCopyClick,
            gutterContent = { info ->
                val (markerSymbol, markerColor, severityLabel) =
                    when (info.decoration) {
                        LineDecoration.Error -> Triple("×", Color(0xFFF85149), "Error")
                        LineDecoration.Warning -> Triple("▲", Color(0xFFD29922), "Warning")
                        else -> Triple("", null, null)
                    }
                val description =
                    if (severityLabel != null) {
                        "$severityLabel on line ${info.lineNumber}"
                    } else {
                        "Line ${info.lineNumber}"
                    }
                Row(
                    modifier = Modifier.semantics(mergeDescendants = true) { contentDescription = description },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(modifier = Modifier.widthIn(min = 12.dp), contentAlignment = Alignment.Center) {
                        if (markerColor != null) {
                            Text(
                                text = markerSymbol,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = markerColor,
                            )
                        }
                    }
                    Text(
                        text = info.lineNumber.toString().padStart(2, '0'),
                        fontFamily = FontFamily.Monospace,
                        fontSize = 13.sp,
                        color = markerColor ?: LocalContentColor.current.copy(alpha = 0.45f),
                    )
                }
            },
        )
    }
}
