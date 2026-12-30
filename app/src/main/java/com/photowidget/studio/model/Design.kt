package com.photowidget.studio.model

import com.photowidget.studio.render.LayoutType
import com.photowidget.studio.render.Pt
import com.photowidget.studio.render.ShapeType
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

enum class PhotoFilter(val label: String) {
    NONE("Original"), MONO("B&W"), NOIR("Noir"), SEPIA("Sepia"), VINTAGE("Vintage"),
    WARM("Warm"), COOL("Cool"), PASTEL("Pastel"), VIVID("Vivid"), FADE("Fade"),
}

/** One photo: its shape and how it sits inside that shape. */
data class Slot(
    val photo: String? = null,
    val shape: ShapeType = ShapeType.ROUNDED_SQUARE,
    val zoom: Float = 1f,
    val panX: Float = 0f,
    val panY: Float = 0f,
    val rotation: Float = 0f,
    val custom: List<Pt> = emptyList(),
)

/** Look shared by all photos in a design; also what a theme stores. */
data class Style(
    val filter: PhotoFilter = PhotoFilter.NONE,
    val brightness: Float = 0f,
    val contrast: Float = 1f,
    val borderWidth: Float = 0f,
    val borderColor: Int = 0xFFFFFFFF.toInt(),
    val corner: Float = 0.18f,
    val shadow: Float = 0.3f,
    val glow: Float = 0f,
    val glowColor: Int = 0xFFFF8FB8.toInt(),
    val background: Int = 0,
    val gap: Float = 0.025f,
)

data class Design(
    val id: String = UUID.randomUUID().toString(),
    val name: String = "My widget",
    val layout: LayoutType = LayoutType.SINGLE,
    val slots: List<Slot> = listOf(Slot()),
    val aspect: Float = 1f,
    val style: Style = Style(),
    val caption: String = "",
    val seed: Int = 7,
    val updatedAt: Long = 0L,
)

private inline fun <reified T : Enum<T>> enumOr(name: String, fallback: T): T =
    enumValues<T>().firstOrNull { it.name == name } ?: fallback

private fun JSONObject.float(key: String, fallback: Float) = optDouble(key, fallback.toDouble()).toFloat()

fun Style.toJson(): JSONObject = JSONObject()
    .put("filter", filter.name).put("brightness", brightness.toDouble()).put("contrast", contrast.toDouble())
    .put("borderWidth", borderWidth.toDouble()).put("borderColor", borderColor).put("corner", corner.toDouble())
    .put("shadow", shadow.toDouble()).put("glow", glow.toDouble()).put("glowColor", glowColor)
    .put("background", background).put("gap", gap.toDouble())

fun styleFromJson(o: JSONObject): Style {
    val d = Style()
    return Style(
        filter = enumOr(o.optString("filter"), d.filter),
        brightness = o.float("brightness", d.brightness),
        contrast = o.float("contrast", d.contrast),
        borderWidth = o.float("borderWidth", d.borderWidth),
        borderColor = o.optInt("borderColor", d.borderColor),
        corner = o.float("corner", d.corner),
        shadow = o.float("shadow", d.shadow),
        glow = o.float("glow", d.glow),
        glowColor = o.optInt("glowColor", d.glowColor),
        background = o.optInt("background", d.background),
        gap = o.float("gap", d.gap),
    )
}

private fun Slot.toJson(): JSONObject {
    val pts = JSONArray()
    custom.forEach { pts.put(it.x.toDouble()); pts.put(it.y.toDouble()) }
    return JSONObject().put("photo", photo ?: "").put("shape", shape.name)
        .put("zoom", zoom.toDouble()).put("panX", panX.toDouble()).put("panY", panY.toDouble())
        .put("rotation", rotation.toDouble()).put("custom", pts)
}

private fun slotFromJson(o: JSONObject): Slot {
    val a = o.optJSONArray("custom") ?: JSONArray()
    return Slot(
        photo = o.optString("photo").ifEmpty { null },
        shape = enumOr(o.optString("shape"), ShapeType.ROUNDED_SQUARE),
        zoom = o.float("zoom", 1f),
        panX = o.float("panX", 0f),
        panY = o.float("panY", 0f),
        rotation = o.float("rotation", 0f),
        custom = (0 until a.length() / 2).map { Pt(a.getDouble(it * 2).toFloat(), a.getDouble(it * 2 + 1).toFloat()) },
    )
}

fun Design.toJson(): JSONObject {
    val arr = JSONArray()
    slots.forEach { arr.put(it.toJson()) }
    return JSONObject().put("id", id).put("name", name).put("layout", layout.name).put("slots", arr)
        .put("aspect", aspect.toDouble()).put("style", style.toJson()).put("caption", caption)
        .put("seed", seed).put("updatedAt", updatedAt)
}

fun designFromJson(o: JSONObject): Design {
    val a = o.getJSONArray("slots")
    return Design(
        id = o.getString("id"),
        name = o.optString("name", "My widget"),
        layout = enumOr(o.optString("layout"), LayoutType.SINGLE),
        slots = (0 until a.length()).map { slotFromJson(a.getJSONObject(it)) },
        aspect = o.float("aspect", 1f),
        style = styleFromJson(o.optJSONObject("style") ?: JSONObject()),
        caption = o.optString("caption"),
        seed = o.optInt("seed", 7),
        updatedAt = o.optLong("updatedAt"),
    )
}
