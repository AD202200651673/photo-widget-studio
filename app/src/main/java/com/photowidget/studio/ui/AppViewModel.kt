package com.photowidget.studio.ui

import android.app.Application
import android.net.Uri
import android.widget.Toast
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.photowidget.studio.data.Repository
import com.photowidget.studio.model.Design
import com.photowidget.studio.model.NamedTheme
import com.photowidget.studio.model.Slot
import com.photowidget.studio.model.Style
import com.photowidget.studio.render.LayoutType
import com.photowidget.studio.render.Pt
import com.photowidget.studio.render.ShapeType
import com.photowidget.studio.widget.WidgetUpdater
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

enum class Screen { HOME, LAYOUTS, SHAPES, EDITOR, DRAW, PREVIEW, ADD, SETTINGS }

class AppViewModel(app: Application) : AndroidViewModel(app) {
    val repo = Repository.get(app)

    var screen by mutableStateOf(Screen.HOME)
        private set
    var draft by mutableStateOf(Design())
    var selected by mutableIntStateOf(0)
    var busy by mutableStateOf(false)
        private set
    var designs by mutableStateOf(repo.designs())
        private set
    var themes by mutableStateOf(repo.customThemes())
        private set
    var palette by mutableIntStateOf(repo.appPalette)
        private set

    /** Design id for each widget currently on the home screen. */
    var placed by mutableStateOf(emptyList<String>())
        private set

    private var drawReturn = Screen.EDITOR

    init {
        viewModelScope.launch(Dispatchers.IO) { repo.cleanUpPhotos() }
    }

    fun refresh() {
        designs = repo.designs()
        val app = getApplication<Application>()
        placed = WidgetUpdater.allIds(app).toList().mapNotNull { repo.designIdFor(it) }
    }

    fun go(to: Screen) {
        if (to == Screen.DRAW) drawReturn = screen
        if (to == Screen.HOME) refresh()
        screen = to
    }

    fun back() {
        go(
            when (screen) {
                Screen.DRAW -> drawReturn
                Screen.PREVIEW -> Screen.EDITOR
                else -> Screen.HOME
            },
        )
    }

    val slot: Slot get() = draft.slots.getOrElse(selected) { draft.slots.first() }

    fun updateSlot(change: (Slot) -> Slot) {
        val i = selected.coerceIn(0, draft.slots.lastIndex)
        draft = draft.copy(slots = draft.slots.mapIndexed { n, s -> if (n == i) change(s) else s })
    }

    fun updateStyle(change: (Style) -> Style) {
        draft = draft.copy(style = change(draft.style))
    }

    private fun importAll(uris: List<Uri>, done: (List<String>) -> Unit) {
        if (uris.isEmpty()) return
        busy = true
        viewModelScope.launch {
            val names = withContext(Dispatchers.IO) { uris.mapNotNull { repo.photos.import(it) } }
            busy = false
            if (names.isEmpty()) {
                Toast.makeText(getApplication(), "Couldn't read that photo", Toast.LENGTH_SHORT).show()
            } else {
                done(names)
            }
        }
    }

    fun newSingle(uri: Uri) = importAll(listOf(uri)) { names ->
        draft = Design(name = "Widget ${designs.size + 1}", slots = listOf(Slot(photo = names.first())))
        selected = 0
        go(Screen.SHAPES)
    }

    fun newCollage(layout: LayoutType, uris: List<Uri>) = importAll(uris.take(layout.count)) { names ->
        draft = Design(
            name = "Collage ${designs.size + 1}",
            layout = layout,
            slots = List(layout.count) { Slot(photo = names.getOrNull(it)) },
            seed = (1..100000).random(),
        )
        selected = 0
        go(Screen.EDITOR)
    }

    fun replacePhoto(uri: Uri) = importAll(listOf(uri)) { names ->
        updateSlot { it.copy(photo = names.first(), zoom = 1f, panX = 0f, panY = 0f, rotation = 0f) }
    }

    fun chooseShape(shape: ShapeType) {
        updateSlot { it.copy(shape = shape) }
        if (draft.layout == LayoutType.SINGLE) draft = draft.copy(aspect = shape.defaultAspect)
    }

    fun useFreeform(points: List<Pt>) {
        chooseShape(ShapeType.FREEFORM)
        updateSlot { it.copy(custom = points) }
        screen = Screen.EDITOR
    }

    fun edit(id: String) {
        val d = repo.design(id) ?: return
        draft = d
        selected = 0
        screen = Screen.EDITOR
    }

    fun save() {
        repo.save(draft)
        designs = repo.designs()
        WidgetUpdater.updateDesign(getApplication(), draft.id)
        go(Screen.ADD)
    }

    fun duplicate(d: Design) {
        repo.save(d.copy(id = UUID.randomUUID().toString(), name = d.name + " copy"))
        designs = repo.designs()
    }

    fun delete(d: Design) {
        repo.delete(d.id)
        WidgetUpdater.updateDesign(getApplication(), d.id)
        refresh()
    }

    fun saveTheme(name: String) {
        repo.saveTheme(name, draft.style)
        themes = repo.customThemes()
    }

    fun deleteTheme(theme: NamedTheme) {
        repo.deleteTheme(theme.name)
        themes = repo.customThemes()
    }

    fun choosePalette(index: Int) {
        repo.appPalette = index
        palette = index
    }
}
