package com.rajiya.ai.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rajiya.ai.ui.theme.ArcCyan
import com.rajiya.ai.ui.theme.EmeraldReady
import com.rajiya.ai.ui.theme.InkSecondary
import com.rajiya.ai.ui.theme.VoidBlack

private sealed class MdBlock {
    data class TextBlock(val text: String) : MdBlock()
    data class CodeBlock(val language: String, val code: String) : MdBlock()
}

@Composable
fun MarkdownMessageView(
    text: String,
    textColor: Color,
    onCopyCode: (String) -> Unit
) {
    val blocks = remember(text) { splitMarkdownBlocks(text) }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        blocks.forEach { block ->
            when (block) {
                is MdBlock.TextBlock -> {
                    val annotated = remember(block.text, textColor) {
                        parseFormattedText(block.text, textColor)
                    }
                    Text(
                        text = annotated,
                        fontSize = 14.sp,
                        lineHeight = 20.sp,
                        color = textColor
                    )
                }
                is MdBlock.CodeBlock -> {
                    CodeBlockCard(
                        language = block.language,
                        code = block.code,
                        onCopyCode = onCopyCode
                    )
                }
            }
        }
    }
}

@Composable
private fun CodeBlockCard(
    language: String,
    code: String,
    onCopyCode: (String) -> Unit
) {
    var copied by remember(code) { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = VoidBlack.copy(alpha = 0.88f),
        border = BorderStroke(1.dp, ArcCyan.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ArcCyan.copy(alpha = 0.12f))
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = language.ifBlank { "code" }.uppercase(),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = ArcCyan
                )
                Text(
                    text = if (copied) "Copied!" else "Copy Code",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (copied) EmeraldReady else ArcCyan,
                    modifier = Modifier.clickable {
                        onCopyCode(code)
                        copied = true
                    }
                )
            }
            Text(
                text = code,
                fontFamily = FontFamily.Monospace,
                fontSize = 12.sp,
                lineHeight = 17.sp,
                color = Color(0xFFE0F7FA),
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(10.dp)
            )
        }
    }
}

private fun splitMarkdownBlocks(raw: String): List<MdBlock> {
    val result = mutableListOf<MdBlock>()
    val regex = Regex("```([a-zA-Z0-9_+-]*)\\s*\\n([\\s\\S]*?)```")
    var lastEnd = 0

    regex.findAll(raw).forEach { match ->
        if (match.range.first > lastEnd) {
            val plain = raw.substring(lastEnd, match.range.first).trim()
            if (plain.isNotEmpty()) result.add(MdBlock.TextBlock(plain))
        }
        val lang = match.groupValues[1].trim()
        val code = match.groupValues[2].trimEnd()
        result.add(MdBlock.CodeBlock(lang, code))
        lastEnd = match.range.last + 1
    }

    if (lastEnd < raw.length) {
        val tail = raw.substring(lastEnd).trim()
        if (tail.isNotEmpty()) result.add(MdBlock.TextBlock(tail))
    }

    if (result.isEmpty() && raw.isNotBlank()) {
        result.add(MdBlock.TextBlock(raw))
    }
    return result
}

private fun parseFormattedText(raw: String, baseColor: Color): AnnotatedString {
    val lines = raw.lines()
    return buildAnnotatedString {
        lines.forEachIndexed { idx, line ->
            val trimmed = line.trimStart()
            when {
                trimmed.startsWith("### ") || trimmed.startsWith("## ") || trimmed.startsWith("# ") -> {
                    val heading = trimmed.replaceFirst(Regex("^#{1,6}\\s+"), "")
                    pushStyle(SpanStyle(fontWeight = FontWeight.Bold, color = ArcCyan, fontSize = 15.sp))
                    appendInlineMarkdown(heading, baseColor)
                    pop()
                }
                trimmed.startsWith("- ") || trimmed.startsWith("* ") -> {
                    pushStyle(SpanStyle(fontWeight = FontWeight.Bold, color = ArcCyan))
                    append("• ")
                    pop()
                    appendInlineMarkdown(trimmed.drop(2), baseColor)
                }
                else -> {
                    appendInlineMarkdown(line, baseColor)
                }
            }
            if (idx < lines.lastIndex) append("\n")
        }
    }
}

private fun AnnotatedString.Builder.appendInlineMarkdown(text: String, baseColor: Color) {
    var i = 0
    while (i < text.length) {
        when {
            text.startsWith("**", i) -> {
                val end = text.indexOf("**", i + 2)
                if (end != -1) {
                    pushStyle(SpanStyle(fontWeight = FontWeight.Bold, color = baseColor))
                    append(text.substring(i + 2, end))
                    pop()
                    i = end + 2
                } else {
                    append(text[i])
                    i++
                }
            }
            text[i] == '`' -> {
                val end = text.indexOf('`', i + 1)
                if (end != -1) {
                    pushStyle(
                        SpanStyle(
                            fontFamily = FontFamily.Monospace,
                            background = VoidBlack.copy(alpha = 0.45f),
                            color = ArcCyan
                        )
                    )
                    append(" ${text.substring(i + 1, end)} ")
                    pop()
                    i = end + 1
                } else {
                    append(text[i])
                    i++
                }
            }
            text[i] == '*' && i + 1 < text.length && text[i + 1] != ' ' -> {
                val end = text.indexOf('*', i + 1)
                if (end != -1) {
                    pushStyle(SpanStyle(fontStyle = FontStyle.Italic, color = InkSecondary))
                    append(text.substring(i + 1, end))
                    pop()
                    i = end + 1
                } else {
                    append(text[i])
                    i++
                }
            }
            else -> {
                append(text[i])
                i++
            }
        }
    }
}
