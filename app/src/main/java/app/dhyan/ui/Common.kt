package app.dhyan.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.dhyan.Graph

@Composable
fun AppIcon(pkg: String, graph: Graph, size: Dp = 40.dp) {
    val bitmap = remember(pkg) { graph.apps.icon(pkg)?.toImageBitmap() }
    if (bitmap != null) {
        Image(
            bitmap = bitmap,
            contentDescription = null,
            modifier = Modifier.size(size).clip(RoundedCornerShape(size / 4)),
        )
    } else {
        Box(
            modifier = Modifier
                .size(size)
                .clip(CircleShape)
                .background(Surface2),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = graph.apps.label(pkg).take(1).uppercase(),
                color = Muted,
                style = MaterialTheme.typography.titleMedium,
            )
        }
    }
}

private fun Drawable.toImageBitmap(): androidx.compose.ui.graphics.ImageBitmap? = try {
    if (this is BitmapDrawable && bitmap != null) {
        bitmap.asImageBitmap()
    } else {
        val w = intrinsicWidth.takeIf { it > 0 } ?: 96
        val h = intrinsicHeight.takeIf { it > 0 } ?: 96
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        setBounds(0, 0, canvas.width, canvas.height)
        draw(canvas)
        bmp.asImageBitmap()
    }
} catch (e: Exception) {
    null
}

@Composable
fun SectionTitle(text: String, trailing: String? = null) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, style = MaterialTheme.typography.titleMedium, color = Muted)
        if (trailing != null) {
            Text(trailing, style = MaterialTheme.typography.labelLarge, color = Muted)
        }
    }
}

@Composable
fun CardBox(
    modifier: Modifier = Modifier,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = Surface1,
        border = androidx.compose.foundation.BorderStroke(1.dp, Outline1),
    ) {
        Column(modifier = Modifier.padding(18.dp), content = content)
    }
}

@Composable
fun AppRow(
    pkg: String,
    label: String,
    value: String,
    fraction: Float,
    graph: Graph,
    accent: Color = Accent,
    trailing: (@Composable () -> Unit)? = null,
    onClick: (() -> Unit)? = null,
) {
    val row: @Composable () -> Unit = {
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AppIcon(pkg, graph, 38.dp)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.bodyLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(value, style = MaterialTheme.typography.labelLarge, color = Muted)
                }
                Spacer(Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = { fraction.coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp)),
                    color = accent,
                    trackColor = Surface2,
                    drawStopIndicator = {},
                    gapSize = 0.dp,
                )
                if (trailing != null) {
                    Spacer(Modifier.height(6.dp))
                    trailing()
                }
            }
        }
    }
    if (onClick != null) {
        Surface(
            color = Color.Transparent,
            onClick = onClick,
            shape = MaterialTheme.shapes.small,
        ) { row() }
    } else {
        row()
    }
}

@Composable
fun BigStat(value: String, label: String, color: Color = Color.Unspecified) {
    Column {
        Text(
            text = value,
            style = MaterialTheme.typography.headlineMedium,
            color = if (color == Color.Unspecified) MaterialTheme.colorScheme.onSurface else color,
        )
        Text(label, style = MaterialTheme.typography.bodyMedium, color = Muted)
    }
}

@Composable
fun EmptyHint(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = Muted,
        modifier = Modifier.padding(vertical = 12.dp),
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChipRow(selected: String, options: List<String>, onSelect: (String) -> Unit) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        options.forEach { option ->
            val isSelected = option == selected
            Surface(
                shape = CircleShape,
                color = if (isSelected) Accent else Surface2,
                onClick = { onSelect(option) },
            ) {
                Text(
                    text = option,
                    color = if (isSelected) OnAccent else Muted,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                )
            }
        }
    }
}
