package com.photowidget.studio.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Text
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.photowidget.studio.data.Repository
import com.photowidget.studio.model.Design
import com.photowidget.studio.render.PathSink
import com.photowidget.studio.render.ShapeGeometry
import com.photowidget.studio.render.ShapeType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

val paletteNames = listOf("Blush", "Sage", "Lilac", "Midnight")

private fun light(primary: Long, container: Long, background: Long) = lightColorScheme(
    primary = Color(primary),
    onPrimary = Color.White,
    primaryContainer = Color(container),
    onPrimaryContainer = Color(0xFF2C2226),
    secondaryContainer = Color(container),
    onSecondaryContainer = Color(0xFF2C2226),
    background = Color(background),
    surface = Color(background),
    surfaceVariant = Color(container),
)

@Composable
fun StudioTheme(palette: Int, content: @Composable () -> Unit) {
    val colors = when (palette) {
        1 -> light(0xFF5F7D66, 0xFFE0EBDD, 0xFFFAFBF7)
        2 -> light(0xFF75649F, 0xFFE9E2F7, 0xFFFBF9FE)
        3 -> darkColorScheme(primary = Color(0xFFF2B5C8), background = Color(0xFF151216), surface = Color(0xFF151216))
        else -> light(0xFFB4607A, 0xFFF8E1E8, 0xFFFFFAF8)
    }
    val base = Typography()
    fun serif(size: androidx.compose.ui.text.TextStyle) =
        size.copy(fontFamily = FontFamily.Serif, fontWeight = FontWeight.SemiBold)
    MaterialTheme(
        colorScheme = colors,
        typography = base.copy(
            headlineLarge = serif(base.headlineLarge),
            headlineMedium = serif(base.headlineMedium),
            titleLarge = serif(base.titleLarge),
        ),
        shapes = Shapes(medium = RoundedCornerShape(20.dp), large = RoundedCornerShape(28.dp)),
        content = content,
    )
}

/** Renders a design off the main thread, exactly as the widget will. */
@Composable
fun DesignImage(design: Design, modifier: Modifier, ratio: Float, pixels: Int = 420) {
    val context = LocalContext.current
    val bitmap by produceState<androidx.compose.ui.graphics.ImageBitmap?>(null, design, ratio) {
        value = withContext(Dispatchers.Default) {
            val w = if (ratio >= 1f) pixels else (pixels * ratio).toInt()
            val h = if (ratio >= 1f) (pixels / ratio).toInt() else pixels
            Repository.get(context).renderer.render(design, w, h).asImageBitmap()
        }
    }
    Box(modifier.aspectRatio(ratio)) {
        bitmap?.let { Image(it, design.name, Modifier.fillMaxWidth().aspectRatio(ratio)) }
    }
}

private class ComposePathSink(val path: Path) : PathSink {
    override fun moveTo(x: Float, y: Float) = path.moveTo(x, y)
    override fun lineTo(x: Float, y: Float) = path.lineTo(x, y)
    override fun quadTo(x1: Float, y1: Float, x: Float, y: Float) = path.quadraticBezierTo(x1, y1, x, y)
    override fun cubicTo(x1: Float, y1: Float, x2: Float, y2: Float, x: Float, y: Float) =
        path.cubicTo(x1, y1, x2, y2, x, y)
    override fun close() = path.close()
}

@Composable
fun ShapeIcon(shape: ShapeType, color: Color, size: Dp) {
    Canvas(Modifier.size(size)) {
        val aspect = shape.defaultAspect
        val w = if (aspect >= 1f) this.size.width else this.size.width * aspect
        val h = if (aspect >= 1f) this.size.height / aspect else this.size.height
        val l = (this.size.width - w) / 2
        val t = (this.size.height - h) / 2
        val path = Path()
        ShapeGeometry.build(shape, l, t, l + w, t + h, 0.18f, emptyList(), ComposePathSink(path))
        drawPath(path, color)
    }
}

@Composable
fun TopBar(title: String, onBack: () -> Unit, action: @Composable () -> Unit = {}) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
        Column(Modifier.weight(1f)) { Text(title, style = MaterialTheme.typography.titleLarge, maxLines = 1) }
        action()
    }
}
