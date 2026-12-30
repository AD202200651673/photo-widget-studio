package com.photowidget.studio.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.photowidget.studio.model.PhotoFilter
import com.photowidget.studio.model.Themes
import com.photowidget.studio.render.LayoutType
import com.photowidget.studio.render.Pt
import com.photowidget.studio.render.ShapeType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.withContext
import kotlin.math.hypot

private enum class Tool(val label: String) {
    PHOTO("Photo"), SHAPE("Shape"), FILTER("Filters"), BORDER("Border"),
    EFFECTS("Effects"), BACKGROUND("Background"), THEMES("Themes"),
}

@Composable
fun EditorScreen(vm: AppViewModel) {
    var tool by remember { mutableStateOf(Tool.PHOTO) }
    Column(Modifier.fillMaxSize()) {
        TopBar("Edit", vm::back) { Button(onClick = { vm.go(Screen.PREVIEW) }) { Text("Preview") } }
        LivePreview(vm, Modifier.fillMaxWidth().weight(1f))
        Row(
            Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Tool.values().forEach {
                FilterChip(selected = tool == it, onClick = { tool = it }, label = { Text(it.label) })
            }
        }
        Column(
            Modifier.fillMaxWidth().height(230.dp).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
        ) {
            when (tool) {
                Tool.PHOTO -> PhotoTool(vm)
                Tool.SHAPE -> ShapeTool(vm)
                Tool.FILTER -> FilterTool(vm)
                Tool.BORDER -> BorderTool(vm)
                Tool.EFFECTS -> EffectsTool(vm)
                Tool.BACKGROUND -> BackgroundTool(vm)
                Tool.THEMES -> ThemeTool(vm)
            }
        }
    }
}

/** Drag to move, pinch to zoom, twist to rotate; tap a collage cell to select it. */
@Composable
private fun LivePreview(vm: AppViewModel, modifier: Modifier) {
    val renderer = vm.repo.renderer
    BoxWithConstraints(modifier.padding(16.dp), contentAlignment = Alignment.Center) {
        val density = LocalDensity.current
        val boxW = with(density) { maxWidth.toPx() }
        val boxH = with(density) { maxHeight.toPx() }
        val side = minOf(boxW, boxH).toInt().coerceAtLeast(1)
        var image by remember { mutableStateOf<ImageBitmap?>(null) }

        // conflate: while dragging, skip frames instead of cancelling every render.
        LaunchedEffect(side) {
            snapshotFlow { vm.draft }.conflate().collect { design ->
                image = withContext(Dispatchers.Default) { renderer.render(design, side, side).asImageBitmap() }
            }
        }

        val sideDp = with(density) { side.toDp() }
        Box(
            Modifier.size(sideDp)
                .pointerInput(side) {
                    detectTapGestures { tap ->
                        val i = renderer.slotRects(vm.draft, side, side).indexOfFirst { it.contains(tap.x, tap.y) }
                        if (i >= 0) vm.selected = i
                    }
                }
                .pointerInput(side) {
                    detectTransformGestures { _, pan, zoom, rotation ->
                        val rect = renderer.slotRects(vm.draft, side, side).getOrNull(vm.selected)
                        if (rect != null) {
                            vm.updateSlot {
                                val turned = (it.rotation + rotation + 540f) % 360f - 180f
                                renderer.pan(
                                    it.copy(zoom = (it.zoom * zoom).coerceIn(0.5f, 6f), rotation = turned),
                                    rect, pan.x, pan.y,
                                )
                            }
                        }
                    }
                },
        ) {
            // Checkerboard marks transparent areas.
            Canvas(Modifier.fillMaxSize()) {
                val cell = 12.dp.toPx()
                var y = 0
                while (y * cell < size.height) {
                    var x = 0
                    while (x * cell < size.width) {
                        if ((x + y) % 2 == 0) drawRect(Color.Gray.copy(alpha = 0.12f), Offset(x * cell, y * cell), Size(cell, cell))
                        x++
                    }
                    y++
                }
            }
            image?.let { Image(it, "Widget preview", Modifier.fillMaxSize()) }
            val color = MaterialTheme.colorScheme.primary
            if (vm.draft.layout != LayoutType.SINGLE) {
                Canvas(Modifier.fillMaxSize()) {
                    renderer.slotRects(vm.draft, side, side).getOrNull(vm.selected)?.let { r ->
                        drawRect(color, Offset(r.left, r.top), Size(r.width(), r.height()), style = Stroke(2.dp.toPx()))
                    }
                }
            }
        }
    }
}

@Composable
private fun Labeled(label: String, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.width(96.dp), style = MaterialTheme.typography.labelLarge)
        Slider(value.coerceIn(range), onChange, Modifier.weight(1f), valueRange = range)
    }
}

private val swatches = listOf(
    0xFFFFFFFF, 0xFF111111, 0xFFFFF4E6, 0xFFFF9EC2, 0xFFE9546B, 0xFFFFB38A, 0xFFFFD45C,
    0xFFB8E0C2, 0xFF9BE8FF, 0xFF6C8CFF, 0xFFD9CCF5, 0xFFC44BFF, 0xFF8B6B4F,
).map { it.toInt() }

@Composable
private fun Swatches(selected: Int, allowClear: Boolean, onPick: (Int) -> Unit) {
    Column {
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (allowClear) FilterChip(selected = selected == 0, onClick = { onPick(0) }, label = { Text("Clear") })
            swatches.forEach { c ->
                Box(
                    Modifier.size(36.dp).background(Color(c), CircleShape)
                        .border(
                            if (c == selected) 3.dp else 1.dp,
                            if (c == selected) MaterialTheme.colorScheme.primary else Color.Gray.copy(alpha = 0.4f),
                            CircleShape,
                        )
                        .clickable { onPick(c) },
                )
            }
        }
        // Any other colour: slide through hues.
        val hsv = FloatArray(3)
        android.graphics.Color.colorToHSV(selected, hsv)
        Labeled("Any colour", hsv[0], 0f..360f) { onPick(Color.hsv(it.coerceIn(0f, 359.9f), 0.65f, 0.95f).toArgb()) }
    }
}

@Composable
private fun PhotoTool(vm: AppViewModel) {
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) vm.replacePhoto(uri)
    }
    val slot = vm.slot
    Text("Drag, pinch and twist on the preview", style = MaterialTheme.typography.bodySmall)
    Labeled("Zoom", slot.zoom, 0.5f..6f) { v -> vm.updateSlot { it.copy(zoom = v) } }
    Labeled("Rotate", slot.rotation, -180f..180f) { v -> vm.updateSlot { it.copy(rotation = v) } }
    Labeled("Left / right", slot.panX, -1f..1f) { v -> vm.updateSlot { it.copy(panX = v) } }
    Labeled("Up / down", slot.panY, -1f..1f) { v -> vm.updateSlot { it.copy(panY = v) } }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick = {
            picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        }) { Text("Replace photo") }
        TextButton(onClick = { vm.updateSlot { it.copy(zoom = 1f, panX = 0f, panY = 0f, rotation = 0f) } }) { Text("Reset") }
    }
}

@Composable
private fun ShapeTool(vm: AppViewModel) {
    val slot = vm.slot
    val color = MaterialTheme.colorScheme.primary
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        ShapeType.values().forEach { shape ->
            Column(
                Modifier.clickable { if (shape == ShapeType.FREEFORM) vm.go(Screen.DRAW) else vm.chooseShape(shape) }
                    .padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                ShapeIcon(shape, if (slot.shape == shape) color else color.copy(alpha = 0.35f), 40.dp)
                Text(shape.label, style = MaterialTheme.typography.labelSmall)
            }
        }
    }
    if (vm.draft.layout == LayoutType.SINGLE && slot.shape != ShapeType.CIRCLE) {
        Labeled("Proportions", vm.draft.aspect, 0.5f..2f) { vm.draft = vm.draft.copy(aspect = it) }
    }
    Labeled("Corners", vm.draft.style.corner, 0f..0.5f) { v -> vm.updateStyle { it.copy(corner = v) } }
    if (vm.draft.layout != LayoutType.SINGLE) {
        Labeled("Spacing", vm.draft.style.gap, 0f..0.08f) { v -> vm.updateStyle { it.copy(gap = v) } }
        OutlinedButton(onClick = {
            vm.draft = vm.draft.copy(slots = vm.draft.slots.map { it.copy(shape = slot.shape, custom = slot.custom) })
        }) { Text("Use this shape for all") }
        if (vm.draft.layout == LayoutType.RANDOM) {
            OutlinedButton(onClick = { vm.draft = vm.draft.copy(seed = (1..100000).random()) }) { Text("Shuffle layout") }
        }
    }
    if (slot.shape == ShapeType.POLAROID) {
        OutlinedTextField(
            value = vm.draft.caption,
            onValueChange = { vm.draft = vm.draft.copy(caption = it.take(40)) },
            label = { Text("Polaroid caption") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun FilterTool(vm: AppViewModel) {
    val style = vm.draft.style
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        PhotoFilter.values().forEach { f ->
            FilterChip(selected = style.filter == f, onClick = { vm.updateStyle { it.copy(filter = f) } }, label = { Text(f.label) })
        }
    }
    Labeled("Brightness", style.brightness, -0.6f..0.6f) { v -> vm.updateStyle { it.copy(brightness = v) } }
    Labeled("Contrast", style.contrast, 0.5f..1.6f) { v -> vm.updateStyle { it.copy(contrast = v) } }
}

@Composable
private fun BorderTool(vm: AppViewModel) {
    val style = vm.draft.style
    Labeled("Thickness", style.borderWidth, 0f..0.12f) { v -> vm.updateStyle { it.copy(borderWidth = v) } }
    Swatches(style.borderColor, allowClear = false) { c -> vm.updateStyle { it.copy(borderColor = c) } }
}

@Composable
private fun EffectsTool(vm: AppViewModel) {
    val style = vm.draft.style
    Labeled("Shadow", style.shadow, 0f..1f) { v -> vm.updateStyle { it.copy(shadow = v) } }
    Labeled("Glow", style.glow, 0f..1f) { v -> vm.updateStyle { it.copy(glow = v) } }
    Text("Glow colour", style = MaterialTheme.typography.labelLarge)
    Swatches(style.glowColor, allowClear = false) { c -> vm.updateStyle { it.copy(glowColor = c) } }
}

@Composable
private fun BackgroundTool(vm: AppViewModel) {
    Text("“Clear” lets your wallpaper show through.", style = MaterialTheme.typography.bodySmall)
    Swatches(vm.draft.style.background, allowClear = true) { c -> vm.updateStyle { it.copy(background = c) } }
}

@Composable
private fun ThemeTool(vm: AppViewModel) {
    var naming by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        (vm.themes + Themes.builtIn).forEach { theme ->
            FilterChip(
                selected = vm.draft.style == theme.style,
                onClick = { vm.updateStyle { theme.style } },
                label = { Text(if (theme.custom) "★ ${theme.name}" else theme.name) },
            )
        }
    }
    OutlinedButton(onClick = { name = ""; naming = true }) { Text("Save this look as my theme") }
    if (naming) {
        AlertDialog(
            onDismissRequest = { naming = false },
            title = { Text("Name your theme") },
            text = { OutlinedTextField(name, { name = it.take(24) }, singleLine = true) },
            confirmButton = {
                TextButton(enabled = name.isNotBlank(), onClick = { vm.saveTheme(name.trim()); naming = false }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { naming = false }) { Text("Cancel") } },
        )
    }
}

@Composable
fun DrawShapeScreen(vm: AppViewModel) {
    val points = remember { mutableStateListOf<Offset>() }
    Column(Modifier.fillMaxSize()) {
        TopBar("Draw your shape", vm::back)
        Text("Draw one closed outline with your finger.", Modifier.padding(horizontal = 16.dp))
        val color = MaterialTheme.colorScheme.primary
        Canvas(
            Modifier.padding(16.dp).fillMaxWidth().aspectRatio(1f)
                .background(color.copy(alpha = 0.08f))
                .pointerInput(Unit) {
                    detectDragGestures(
                        onDragStart = { points.clear(); points.add(it) },
                        onDrag = { change, _ ->
                            val p = change.position
                            val last = points.lastOrNull()
                            if (last == null || hypot(p.x - last.x, p.y - last.y) > 14f) points.add(p)
                        },
                    )
                },
        ) {
            if (points.size > 1) {
                for (i in points.indices) {
                    drawLine(color, points[i], points[(i + 1) % points.size], strokeWidth = 5.dp.toPx())
                }
            }
        }
        Button(
            enabled = points.size >= 6,
            onClick = {
                val minX = points.minOf { it.x }
                val minY = points.minOf { it.y }
                val width = (points.maxOf { it.x } - minX).coerceAtLeast(1f)
                val height = (points.maxOf { it.y } - minY).coerceAtLeast(1f)
                vm.useFreeform(points.map { Pt((it.x - minX) / width, (it.y - minY) / height) })
                // Keep the proportions of what was drawn.
                if (vm.draft.layout == LayoutType.SINGLE) vm.draft = vm.draft.copy(aspect = (width / height).coerceIn(0.5f, 2f))
            },
            modifier = Modifier.fillMaxWidth().padding(16.dp),
        ) { Text("Use this shape") }
    }
}
