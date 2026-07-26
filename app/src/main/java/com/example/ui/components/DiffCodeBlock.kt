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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.DiffGreenBg
import com.example.ui.theme.DiffGreenText
import com.example.ui.theme.DiffRedBg
import com.example.ui.theme.DiffRedText
import com.example.ui.theme.VsCodeEditorBackground

enum class DiffViewMode {
    UNIFIED,
    SPLIT
}

sealed class DiffLine {
    data class Addition(val text: String) : DiffLine()
    data class Deletion(val text: String) : DiffLine()
    data class Unchanged(val text: String) : DiffLine()
}

@Composable
fun DiffCodeBlock(
    oldContent: String,
    newContent: String,
    viewMode: DiffViewMode = DiffViewMode.UNIFIED,
    modifier: Modifier = Modifier
) {
    val diffLines = computeDiffLines(oldContent, newContent)
    val scrollState = rememberScrollState()

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(VsCodeEditorBackground)
            .horizontalScroll(scrollState)
    ) {
        if (viewMode == DiffViewMode.UNIFIED) {
            diffLines.forEachIndexed { index, line ->
                UnifiedDiffRow(lineNumber = index + 1, diffLine = line)
            }
        } else {
            SplitDiffRows(oldContent = oldContent, newContent = newContent)
        }
    }
}

@Composable
private fun UnifiedDiffRow(lineNumber: Int, diffLine: DiffLine) {
    val (bgColor, textColor, prefix) = when (diffLine) {
        is DiffLine.Addition -> Triple(DiffGreenBg.copy(alpha = 0.4f), DiffGreenText, "+")
        is DiffLine.Deletion -> Triple(DiffRedBg.copy(alpha = 0.4f), DiffRedText, "-")
        is DiffLine.Unchanged -> Triple(Color.Transparent, MaterialTheme.colorScheme.onSurface, " ")
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(bgColor)
            .padding(vertical = 2.dp, horizontal = 4.dp)
    ) {
        Text(
            text = prefix,
            style = MaterialTheme.typography.bodySmall.copy(
                fontFamily = FontFamily.Monospace,
                color = textColor,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp
            ),
            modifier = Modifier.width(16.dp)
        )
        Text(
            text = lineNumber.toString().padStart(3, ' '),
            style = MaterialTheme.typography.bodySmall.copy(
                fontFamily = FontFamily.Monospace,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                fontSize = 11.sp
            ),
            modifier = Modifier.width(32.dp)
        )
        Text(
            text = when (diffLine) {
                is DiffLine.Addition -> diffLine.text
                is DiffLine.Deletion -> diffLine.text
                is DiffLine.Unchanged -> diffLine.text
            },
            style = MaterialTheme.typography.bodySmall.copy(
                fontFamily = FontFamily.Monospace,
                color = textColor,
                fontSize = 12.sp
            )
        )
    }
}

@Composable
private fun SplitDiffRows(oldContent: String, newContent: String) {
    val oldLines = oldContent.lines()
    val newLines = newContent.lines()
    val maxLines = maxOf(oldLines.size, newLines.size)

    Column(modifier = Modifier.fillMaxWidth()) {
        for (i in 0 until maxLines) {
            val oldLine = oldLines.getOrNull(i)
            val newLine = newLines.getOrNull(i)

            Row(modifier = Modifier.fillMaxWidth()) {
                // Left side: Old Code
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .background(if (oldLine != null && oldLine != newLine) DiffRedBg.copy(alpha = 0.3f) else Color.Transparent)
                        .padding(2.dp)
                ) {
                    Text(
                        text = oldLine ?: "",
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = FontFamily.Monospace,
                            color = if (oldLine != newLine) DiffRedText else MaterialTheme.colorScheme.onSurface,
                            fontSize = 11.sp
                        )
                    )
                }

                Spacer(modifier = Modifier.width(2.dp))

                // Right side: New Code
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .background(if (newLine != null && oldLine != newLine) DiffGreenBg.copy(alpha = 0.3f) else Color.Transparent)
                        .padding(2.dp)
                ) {
                    Text(
                        text = newLine ?: "",
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = FontFamily.Monospace,
                            color = if (oldLine != newLine) DiffGreenText else MaterialTheme.colorScheme.onSurface,
                            fontSize = 11.sp
                        )
                    )
                }
            }
        }
    }
}

/**
 * Line by line diff algorithm for display.
 */
fun computeDiffLines(oldContent: String, newContent: String): List<DiffLine> {
    val oldLines = oldContent.lines()
    val newLines = newContent.lines()
    val result = mutableListOf<DiffLine>()

    val oldSet = oldLines.toSet()
    val newSet = newLines.toSet()

    oldLines.forEach { line ->
        if (!newSet.contains(line) && line.isNotBlank()) {
            result.add(DiffLine.Deletion(line))
        } else if (line.isNotBlank()) {
            result.add(DiffLine.Unchanged(line))
        }
    }

    newLines.forEach { line ->
        if (!oldSet.contains(line) && line.isNotBlank()) {
            result.add(DiffLine.Addition(line))
        }
    }

    return if (result.isEmpty()) listOf(DiffLine.Unchanged(newContent)) else result
}
