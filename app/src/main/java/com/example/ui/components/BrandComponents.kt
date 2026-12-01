package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.engine.LanguageSpec
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.VikkuBlue
import com.example.ui.theme.VikkuCoral
import com.example.ui.theme.VikkuCyan
import com.example.ui.theme.VikkuEmerald

@Composable
fun VikkuBrandMark(
    size: Dp = 52.dp,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(size * 0.24f))
            .background(
                Brush.linearGradient(
                    colors = listOf(Color(0xFF061126), Color(0xFF0B224B), Color(0xFF050B18))
                )
            )
            .border(
                width = 1.4.dp,
                brush = Brush.linearGradient(
                    colors = listOf(VikkuCyan.copy(alpha = 0.7f), VikkuBlue.copy(alpha = 0.35f))
                ),
                shape = RoundedCornerShape(size * 0.24f)
            ),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(size * 0.18f)) {
            val w = this.size.width
            val h = this.size.height
            val stroke = Stroke(
                width = w * 0.14f,
                cap = StrokeCap.Round,
                join = StrokeJoin.Round
            )
            val leftPath = Path().apply {
                moveTo(w * 0.32f, h * 0.24f)
                lineTo(w * 0.08f, h * 0.50f)
                lineTo(w * 0.32f, h * 0.76f)
            }
            drawPath(
                path = leftPath,
                brush = Brush.linearGradient(listOf(VikkuCyan, VikkuBlue)),
                style = stroke
            )
            val rightPath = Path().apply {
                moveTo(w * 0.68f, h * 0.24f)
                lineTo(w * 0.92f, h * 0.50f)
                lineTo(w * 0.68f, h * 0.76f)
            }
            drawPath(
                path = rightPath,
                brush = Brush.linearGradient(listOf(VikkuBlue, Color(0xFF0057E7))),
                style = stroke
            )
            drawLine(
                brush = Brush.linearGradient(listOf(VikkuCyan, VikkuBlue)),
                start = Offset(w * 0.58f, h * 0.14f),
                end = Offset(w * 0.42f, h * 0.86f),
                strokeWidth = w * 0.13f,
                cap = StrokeCap.Round
            )
        }
    }
}

@Composable
fun LanguageBadge(
    spec: LanguageSpec,
    size: Dp = 36.dp,
    modifier: Modifier = Modifier
) {
    val darkText = spec.id == "javascript"
    Surface(
        modifier = modifier.size(size),
        shape = RoundedCornerShape(10.dp),
        color = spec.badgeColor.copy(alpha = if (darkText) 0.95f else 0.18f),
        border = BorderStroke(1.dp, spec.badgeColor.copy(alpha = 0.6f))
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = spec.shortBadge,
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = if (spec.shortBadge.length >= 4) 9.sp else 11.sp,
                color = if (darkText) Color(0xFF0F172A) else spec.badgeColor
            )
        }
    }
}

@Composable
fun StatusPill(
    label: String,
    accent: Color = MaterialTheme.colorScheme.primary,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        color = accent.copy(alpha = 0.15f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f))
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = accent,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun DiffPreviewBlock(
    oldContent: String,
    newContent: String,
    modifier: Modifier = Modifier
) {
    val oldLines = oldContent.lines().take(24)
    val newLines = newContent.lines().take(28)
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            if (oldContent.isNotBlank()) {
                val removed = oldLines.filterNot { it in newLines }.take(6)
                removed.forEach { line ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(VikkuCoral.copy(alpha = 0.14f))
                            .padding(horizontal = 6.dp, vertical = 1.dp)
                    ) {
                        Text("-", color = VikkuCoral, fontFamily = JetBrainsMonoFontFamily, fontSize = 11.sp)
                        Spacer(Modifier.width(6.dp))
                        Text(line, color = VikkuCoral, fontFamily = JetBrainsMonoFontFamily, fontSize = 11.sp, maxLines = 1)
                    }
                }
            }
            val added = if (oldContent.isBlank()) newLines.take(12) else newLines.filterNot { it in oldLines }.take(10)
            added.forEach { line ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(VikkuEmerald.copy(alpha = 0.13f))
                        .padding(horizontal = 6.dp, vertical = 1.dp)
                ) {
                    Text("+", color = VikkuEmerald, fontFamily = JetBrainsMonoFontFamily, fontSize = 11.sp)
                    Spacer(Modifier.width(6.dp))
                    Text(line, color = VikkuEmerald, fontFamily = JetBrainsMonoFontFamily, fontSize = 11.sp, maxLines = 1)
                }
            }
        }
    }
}
