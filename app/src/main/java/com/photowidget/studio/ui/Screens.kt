package com.photowidget.studio.ui

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.photowidget.studio.model.Design
import com.photowidget.studio.render.LayoutType
import com.photowidget.studio.render.Layouts
import com.photowidget.studio.render.ShapeType
import com.photowidget.studio.widget.WidgetSize
import com.photowidget.studio.widget.WidgetUpdater

private val imagesOnly = PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)

@Composable
fun AppRoot(vm: AppViewModel) {
    StudioTheme(vm.palette) {
        Surface(Modifier.fillMaxSize()) {
            BackHandler(enabled = vm.screen != Screen.HOME) { vm.back() }
            Box(Modifier.systemBarsPadding()) {
                AnimatedContent(
                    targetState = vm.screen,
                    transitionSpec = { (fadeIn() + slideInVertically { it / 12 }) togetherWith fadeOut() },
                    label = "screen",
                ) { screen ->
                    when (screen) {
                        Screen.HOME -> HomeScreen(vm)
                        Screen.LAYOUTS -> LayoutsScreen(vm)
                        Screen.SHAPES -> ShapesScreen(vm)
                        Screen.EDITOR -> EditorScreen(vm)
                        Screen.DRAW -> DrawShapeScreen(vm)
                        Screen.PREVIEW -> PreviewScreen(vm)
                        Screen.ADD -> AddScreen(vm)
                        Screen.SETTINGS -> SettingsScreen(vm)
                    }
                }
                if (vm.busy) {
                    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.25f)).clickable { }, Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeScreen(vm: AppViewModel) {
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) vm.newSingle(uri)
    }
    LazyVerticalStaggeredGrid(
        columns = StaggeredGridCells.Adaptive(160.dp),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalItemSpacing = 12.dp,
    ) {
        item(span = StaggeredGridItemSpan.FullLine) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Photo Widget\nStudio", Modifier.weight(1f), style = MaterialTheme.typography.headlineLarge)
                    IconButton(onClick = { vm.go(Screen.SETTINGS) }) { Icon(Icons.Default.Settings, "Themes and settings") }
                }
                val colors = MaterialTheme.colorScheme
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp))
                        .background(Brush.linearGradient(listOf(colors.primary, colors.primary.copy(alpha = 0.65f))))
                        .clickable { picker.launch(imagesOnly) }.padding(24.dp),
                ) {
                    Icon(Icons.Default.Add, null, Modifier.size(36.dp), tint = colors.onPrimary)
                    Text("Create Photo Widget", color = colors.onPrimary, style = MaterialTheme.typography.titleLarge)
                    Text("Pick a memory, give it a shape", color = colors.onPrimary)
                }
                OutlinedButton(onClick = { vm.go(Screen.LAYOUTS) }, modifier = Modifier.fillMaxWidth().height(52.dp)) {
                    Text("Create a collage widget")
                }
                val onHome = vm.placed.mapNotNull { id -> vm.designs.firstOrNull { it.id == id } }
                if (onHome.isNotEmpty()) {
                    Text("On your home screen", style = MaterialTheme.typography.titleLarge)
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        onHome.forEach { d ->
                            DesignImage(d, Modifier.width(96.dp).clickable { vm.edit(d.id) }, ratio = 1f, pixels = 260)
                        }
                    }
                }
                Text("Saved designs", style = MaterialTheme.typography.titleLarge)
                if (vm.designs.isEmpty()) Text("Your saved widgets will appear here.")
            }
        }
        items(vm.designs, key = { it.id }) { d -> DesignCard(vm, d) }
    }
}

@Composable
private fun DesignCard(vm: AppViewModel, design: Design) {
    var menu by remember { mutableStateOf(false) }
    val single = design.layout == LayoutType.SINGLE
    Card(Modifier.fillMaxWidth().clickable { vm.edit(design.id) }) {
        Column(Modifier.padding(8.dp)) {
            DesignImage(design, Modifier.fillMaxWidth(), ratio = if (single) design.aspect.coerceIn(0.7f, 1.4f) else 1f)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(design.name, Modifier.weight(1f).padding(start = 6.dp), maxLines = 1)
                Box {
                    IconButton(onClick = { menu = true }) { Icon(Icons.Default.MoreVert, "More") }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(text = { Text("Add to home screen") }, onClick = {
                            menu = false
                            vm.draft = design
                            vm.go(Screen.ADD)
                        })
                        DropdownMenuItem(text = { Text("Duplicate") }, onClick = { menu = false; vm.duplicate(design) })
                        DropdownMenuItem(text = { Text("Delete") }, onClick = { menu = false; vm.delete(design) })
                    }
                }
            }
        }
    }
}

@Composable
private fun LayoutsScreen(vm: AppViewModel) {
    var chosen by remember { mutableStateOf(LayoutType.TWO) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(6)) { uris ->
        vm.newCollage(chosen, uris)
    }
    Column(Modifier.fillMaxSize()) {
        TopBar("Choose a collage", vm::back)
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            contentPadding = PaddingValues(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(LayoutType.values().filter { it != LayoutType.SINGLE }) { layout ->
                Card(Modifier.clickable { chosen = layout; picker.launch(imagesOnly) }) {
                    Column(Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        val color = MaterialTheme.colorScheme.primary
                        androidx.compose.foundation.Canvas(Modifier.size(100.dp)) {
                            Layouts.cells(layout, 7).forEach { c ->
                                drawRoundRect(
                                    color.copy(alpha = 0.6f),
                                    topLeft = androidx.compose.ui.geometry.Offset(c.l * size.width + 4, c.t * size.height + 4),
                                    size = androidx.compose.ui.geometry.Size((c.r - c.l) * size.width - 8, (c.b - c.t) * size.height - 8),
                                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(12f, 12f),
                                )
                            }
                        }
                        Text(layout.label)
                    }
                }
            }
        }
    }
}

@Composable
private fun ShapesScreen(vm: AppViewModel) {
    Column(Modifier.fillMaxSize()) {
        TopBar("Choose a shape", vm::back)
        LazyVerticalGrid(
            columns = GridCells.Adaptive(100.dp),
            contentPadding = PaddingValues(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(ShapeType.values().toList()) { shape ->
                Card(
                    Modifier.clickable {
                        if (shape == ShapeType.FREEFORM) {
                            vm.go(Screen.DRAW)
                        } else {
                            vm.chooseShape(shape)
                            vm.go(Screen.EDITOR)
                        }
                    },
                ) {
                    Column(Modifier.fillMaxWidth().padding(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        ShapeIcon(shape, MaterialTheme.colorScheme.primary, 56.dp)
                        Spacer(Modifier.height(8.dp))
                        Text(shape.label, maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
private fun PreviewScreen(vm: AppViewModel) {
    var size by remember { mutableStateOf(WidgetSize.MEDIUM) }
    Column(Modifier.fillMaxSize()) {
        TopBar("Preview", vm::back)
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // A stand-in wallpaper so transparency, shadows and glow can be judged.
            Box(
                Modifier.fillMaxWidth().height(320.dp).clip(RoundedCornerShape(28.dp))
                    .background(Brush.verticalGradient(listOf(Color(0xFF6E7FA8), Color(0xFFD9A7A0)))),
                Alignment.Center,
            ) {
                DesignImage(vm.draft, Modifier.width((size.cols * 76).dp), ratio = size.cols.toFloat() / size.rows, pixels = 720)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                WidgetSize.values().forEach { s ->
                    FilterChip(selected = s == size, onClick = { size = s }, label = { Text(s.label) })
                }
            }
            OutlinedTextField(
                value = vm.draft.name,
                onValueChange = { vm.draft = vm.draft.copy(name = it.take(30)) },
                label = { Text("Name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Button(onClick = vm::save, modifier = Modifier.fillMaxWidth().height(54.dp)) { Text("Save Widget") }
        }
    }
}

@Composable
private fun AddScreen(vm: AppViewModel) {
    val context = LocalContext.current
    Column(Modifier.fillMaxSize()) {
        TopBar("Add to home screen", vm::back)
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("“${vm.draft.name}” is saved. Pick a size to place it now:")
            WidgetSize.values().forEach { size ->
                Button(
                    onClick = {
                        if (!WidgetUpdater.requestPin(context, vm.draft.id, size)) {
                            Toast.makeText(context, "Your launcher needs the manual steps below", Toast.LENGTH_LONG).show()
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Add ${size.label} widget") }
            }
            Text("Or add it yourself", style = MaterialTheme.typography.titleLarge)
            Text(
                "1. Touch and hold an empty area of your home screen.\n" +
                    "2. Tap Widgets and find Photo Widget Studio.\n" +
                    "3. Drag a size onto the screen.\n" +
                    "4. Choose “${vm.draft.name}” from the list.\n\n" +
                    "To resize, touch and hold the widget and drag its handles.",
            )
            OutlinedButton(onClick = { vm.go(Screen.HOME) }, modifier = Modifier.fillMaxWidth()) { Text("Done") }
        }
    }
}

@Composable
private fun SettingsScreen(vm: AppViewModel) {
    Column(Modifier.fillMaxSize()) {
        TopBar("Themes & settings", vm::back)
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("App colours", style = MaterialTheme.typography.titleLarge)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                paletteNames.forEachIndexed { i, name ->
                    FilterChip(selected = vm.palette == i, onClick = { vm.choosePalette(i) }, label = { Text(name) })
                }
            }
            Text("My widget themes", style = MaterialTheme.typography.titleLarge)
            if (vm.themes.isEmpty()) Text("Style a widget, then use Themes → Save this look in the editor.")
            vm.themes.forEach { theme ->
                Card(Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(start = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(theme.name, Modifier.weight(1f))
                        IconButton(onClick = { vm.deleteTheme(theme) }) { Icon(Icons.Default.Delete, "Delete theme") }
                    }
                }
            }
        }
    }
}
