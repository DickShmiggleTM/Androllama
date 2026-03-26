package com.dickshmiggletm.androllama.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * A lightweight Markdown renderer for chat messages.
 * Supports: **bold**, *italic*, `code`, ```code blocks```,
 * # headings, - bullet lists, numbered lists.
 */
@Composable
fun MarkdownText(
    text: String,
    modifier: Modifier = Modifier
) {
    val blocks = parseMarkdownBlocks(text)

    Column(modifier = modifier) {
        blocks.forEach { block ->
            when (block) {
                is MarkdownBlock.Paragraph -> {
                    Text(
                        text = buildInlineAnnotated(block.content),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(4.dp))
                }
                is MarkdownBlock.CodeBlock -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.6f))
                            .padding(8.dp)
                    ) {
                        Text(
                            text = block.content,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = FontFamily.Monospace
                            ),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                }
                is MarkdownBlock.Heading -> {
                    Text(
                        text = block.content,
                        style = when (block.level) {
                            1 -> MaterialTheme.typography.titleLarge
                            2 -> MaterialTheme.typography.titleMedium
                            else -> MaterialTheme.typography.titleSmall
                        },
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(4.dp))
                }
                is MarkdownBlock.BulletItem -> {
                    Row {
                        Text(
                            "• ",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = buildInlineAnnotated(block.content),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
                is MarkdownBlock.NumberedItem -> {
                    Row {
                        Text(
                            "${block.number}. ",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = buildInlineAnnotated(block.content),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
                is MarkdownBlock.HorizontalRule -> {
                    androidx.compose.material3.HorizontalDivider(
                        modifier = Modifier.padding(vertical = 4.dp)
                    )
                }
            }
        }
    }
}

// ─── Block Types ──────────────────────────────────────────────────────────────

sealed class MarkdownBlock {
    data class Paragraph(val content: String) : MarkdownBlock()
    data class CodeBlock(val content: String, val language: String = "") : MarkdownBlock()
    data class Heading(val content: String, val level: Int) : MarkdownBlock()
    data class BulletItem(val content: String) : MarkdownBlock()
    data class NumberedItem(val content: String, val number: Int) : MarkdownBlock()
    object HorizontalRule : MarkdownBlock()
}

// ─── Parser ───────────────────────────────────────────────────────────────────

fun parseMarkdownBlocks(text: String): List<MarkdownBlock> {
    val blocks = mutableListOf<MarkdownBlock>()
    val lines = text.lines()
    var i = 0

    while (i < lines.size) {
        val line = lines[i]

        // Code block
        if (line.startsWith("```")) {
            val lang = line.removePrefix("```").trim()
            val codeLines = mutableListOf<String>()
            i++
            while (i < lines.size && !lines[i].startsWith("```")) {
                codeLines.add(lines[i])
                i++
            }
            blocks.add(MarkdownBlock.CodeBlock(codeLines.joinToString("\n"), lang))
            i++
            continue
        }

        // Heading
        val headingMatch = Regex("^(#{1,6})\\s+(.*)").find(line)
        if (headingMatch != null) {
            blocks.add(MarkdownBlock.Heading(
                content = headingMatch.groupValues[2],
                level = headingMatch.groupValues[1].length
            ))
            i++
            continue
        }

        // Horizontal rule
        if (line.matches(Regex("^---+|\\*\\*\\*+|___+"))) {
            blocks.add(MarkdownBlock.HorizontalRule)
            i++
            continue
        }

        // Bullet list
        val bulletMatch = Regex("^[*\\-+]\\s+(.*)").find(line)
        if (bulletMatch != null) {
            blocks.add(MarkdownBlock.BulletItem(bulletMatch.groupValues[1]))
            i++
            continue
        }

        // Numbered list
        val numberedMatch = Regex("^(\\d+)\\.\\s+(.*)").find(line)
        if (numberedMatch != null) {
            blocks.add(MarkdownBlock.NumberedItem(
                content = numberedMatch.groupValues[2],
                number = numberedMatch.groupValues[1].toIntOrNull() ?: 1
            ))
            i++
            continue
        }

        // Regular paragraph — accumulate until blank line
        if (line.isBlank()) {
            i++
            continue
        }

        val paraLines = mutableListOf(line)
        i++
        while (i < lines.size && lines[i].isNotBlank() &&
            !lines[i].startsWith("```") &&
            !Regex("^#{1,6}\\s").containsMatchIn(lines[i]) &&
            !Regex("^[*\\-+]\\s").containsMatchIn(lines[i]) &&
            !Regex("^\\d+\\.\\s").containsMatchIn(lines[i])
        ) {
            paraLines.add(lines[i])
            i++
        }
        blocks.add(MarkdownBlock.Paragraph(paraLines.joinToString(" ")))
    }

    return blocks
}

// ─── Inline Styles ────────────────────────────────────────────────────────────

fun buildInlineAnnotated(text: String): AnnotatedString = buildAnnotatedString {
    var remaining = text
    while (remaining.isNotEmpty()) {
        when {
            // Bold+italic ***text***
            remaining.startsWith("***") -> {
                val end = remaining.indexOf("***", 3)
                if (end != -1) {
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold, fontStyle = FontStyle.Italic)) {
                        append(remaining.substring(3, end))
                    }
                    remaining = remaining.substring(end + 3)
                } else {
                    append(remaining[0]); remaining = remaining.drop(1)
                }
            }
            // Bold **text**
            remaining.startsWith("**") -> {
                val end = remaining.indexOf("**", 2)
                if (end != -1) {
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                        append(remaining.substring(2, end))
                    }
                    remaining = remaining.substring(end + 2)
                } else {
                    append(remaining[0]); remaining = remaining.drop(1)
                }
            }
            // Italic *text*
            remaining.startsWith("*") && !remaining.startsWith("**") -> {
                val end = remaining.indexOf("*", 1)
                if (end != -1) {
                    withStyle(SpanStyle(fontStyle = FontStyle.Italic)) {
                        append(remaining.substring(1, end))
                    }
                    remaining = remaining.substring(end + 1)
                } else {
                    append(remaining[0]); remaining = remaining.drop(1)
                }
            }
            // Inline code `code`
            remaining.startsWith("`") -> {
                val end = remaining.indexOf("`", 1)
                if (end != -1) {
                    withStyle(SpanStyle(
                        fontFamily = FontFamily.Monospace,
                        fontSize = 13.sp,
                        background = androidx.compose.ui.graphics.Color(0x22888888)
                    )) {
                        append(remaining.substring(1, end))
                    }
                    remaining = remaining.substring(end + 1)
                } else {
                    append(remaining[0]); remaining = remaining.drop(1)
                }
            }
            else -> {
                append(remaining[0]); remaining = remaining.drop(1)
            }
        }
    }
}
