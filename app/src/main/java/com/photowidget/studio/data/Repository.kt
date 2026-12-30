package com.photowidget.studio.data

import android.content.Context
import android.util.AtomicFile
import com.photowidget.studio.model.Design
import com.photowidget.studio.model.NamedTheme
import com.photowidget.studio.model.Style
import com.photowidget.studio.model.designFromJson
import com.photowidget.studio.model.styleFromJson
import com.photowidget.studio.model.toJson
import com.photowidget.studio.render.DesignRenderer
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** Persistent storage: designs, custom themes, and which widget shows which design. */
class Repository private constructor(context: Context) {
    val photos = PhotoStore(context)
    val renderer = DesignRenderer(photos::load)

    private val designFile = AtomicFile(File(context.filesDir, "designs.json"))
    private val widgets = context.getSharedPreferences("widgets", Context.MODE_PRIVATE)
    private val settings = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    private var cache: List<Design> = read()

    @Synchronized
    fun designs(): List<Design> = cache

    @Synchronized
    fun design(id: String): Design? = cache.firstOrNull { it.id == id }

    @Synchronized
    fun save(design: Design) {
        val stamped = design.copy(updatedAt = System.currentTimeMillis())
        cache = listOf(stamped) + cache.filter { it.id != design.id }
        write()
    }

    @Synchronized
    fun delete(id: String) {
        cache = cache.filter { it.id != id }
        write()
    }

    fun cleanUpPhotos() = photos.cleanUp(designs().flatMap { d -> d.slots.mapNotNull { it.photo } }.toSet())

    private fun read(): List<Design> = try {
        val a = JSONArray(String(designFile.readFully(), Charsets.UTF_8))
        (0 until a.length()).map { designFromJson(a.getJSONObject(it)) }
    } catch (e: Exception) {
        emptyList()
    }

    private fun write() {
        val a = JSONArray()
        cache.forEach { a.put(it.toJson()) }
        var out: java.io.FileOutputStream? = null
        try {
            out = designFile.startWrite()
            out.write(a.toString().toByteArray(Charsets.UTF_8))
            designFile.finishWrite(out)
        } catch (e: java.io.IOException) {
            designFile.failWrite(out)
        }
    }

    fun bind(widgetId: Int, designId: String) = widgets.edit().putString(widgetId.toString(), designId).apply()
    fun unbind(widgetId: Int) = widgets.edit().remove(widgetId.toString()).apply()
    fun designIdFor(widgetId: Int): String? = widgets.getString(widgetId.toString(), null)

    fun customThemes(): List<NamedTheme> = try {
        val a = JSONArray(settings.getString("themes", "[]"))
        (0 until a.length()).map {
            val o = a.getJSONObject(it)
            NamedTheme(o.getString("name"), styleFromJson(o.getJSONObject("style")), custom = true)
        }
    } catch (e: Exception) {
        emptyList()
    }

    fun saveTheme(name: String, style: Style) =
        writeThemes(customThemes().filter { it.name != name } + NamedTheme(name, style, true))

    fun deleteTheme(name: String) = writeThemes(customThemes().filter { it.name != name })

    private fun writeThemes(list: List<NamedTheme>) {
        val a = JSONArray()
        list.forEach { a.put(JSONObject().put("name", it.name).put("style", it.style.toJson())) }
        settings.edit().putString("themes", a.toString()).apply()
    }

    var appPalette: Int
        get() = settings.getInt("palette", 0)
        set(value) = settings.edit().putInt("palette", value).apply()

    companion object {
        @Volatile
        private var instance: Repository? = null

        fun get(context: Context): Repository = instance ?: synchronized(this) {
            instance ?: Repository(context.applicationContext).also { instance = it }
        }
    }
}
