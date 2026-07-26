package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.SyntaxComment
import com.example.ui.theme.SyntaxFunction
import com.example.ui.theme.SyntaxKeyword
import com.example.ui.theme.SyntaxNumber
import com.example.ui.theme.SyntaxString
import com.example.ui.theme.VsCodeEditorBackground

@Composable
fun SyntaxCodeViewer(
    code: String,
    language: String = "kt",
    modifier: Modifier = Modifier
) {
    val lines = code.lines()
    val scrollState = rememberScrollState()

    LazyColumn(
        modifier = modifier
            .fillMaxWidth()
            .background(VsCodeEditorBackground)
            .horizontalScroll(scrollState)
    ) {
        itemsIndexed(lines) { index, line ->
            CodeLineRow(lineNumber = index + 1, lineContent = line, language = language)
        }
    }
}

@Composable
private fun CodeLineRow(lineNumber: Int, lineContent: String, language: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 1.dp)
    ) {
        // Line number
        Text(
            text = lineNumber.toString().padStart(3, ' '),
            style = MaterialTheme.typography.bodySmall.copy(
                fontFamily = FontFamily.Monospace,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                fontSize = 12.sp
            ),
            modifier = Modifier
                .width(36.dp)
                .padding(end = 8.dp)
        )

        // Highlighted code content
        Text(
            text = highlightCodeLine(lineContent, language),
            style = MaterialTheme.typography.bodySmall.copy(
                fontFamily = FontFamily.Monospace,
                fontSize = 12.sp,
                lineHeight = 16.sp
            )
        )
    }
}

/**
 * Tokenize and highlight keywords, strings, functions, comments in line.
 */
fun highlightCodeLine(line: String, language: String): AnnotatedString {
    return buildAnnotatedString {
        if (line.trim().startsWith("//") || line.trim().startsWith("#") || line.trim().startsWith("/*")) {
            withStyle(SpanStyle(color = SyntaxComment)) {
                append(line)
            }
            return@buildAnnotatedString
        }

        val tokens = line.split(Regex("(?<=\\s)|(?=\\s)|(?<=[(),.:;{}<>\\[\\]])|(?=[(),.:;{}<>\\[\\]])"))
        val keywords = setOf("fun", "class", "import", "package", "val", "var", "const", "return", "if", "else", "suspend", "private", "public", "try", "catch", "async", "await", "function", "const", "export", "interface", "type", "def", "service")

        for (token in tokens) {
            when {
                keywords.contains(token) -> {
                    withStyle(SpanStyle(color = SyntaxKeyword, fontWeight = FontWeight.Bold)) {
                        append(token)
                    }
                }
                token.startsWith("\"") || token.endsWith("\"") || token.startsWith("'") || token.endsWith("'") -> {
                    withStyle(SpanStyle(color = SyntaxString)) {
                        append(token)
                    }
                }
                token.all { it.isDigit() } -> {
                    withStyle(SpanStyle(color = SyntaxNumber)) {
                        append(token)
                    }
                }
                token.firstOrNull()?.isUpperCase() == true -> {
                    withStyle(SpanStyle(color = SyntaxFunction)) {
                        append(token)
                    }
                }
                else -> {
                    append(token)
                }
            }
        }
    }
}
