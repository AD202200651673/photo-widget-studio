package com.photowidget.studio.render

import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.graphics.Typeface
import com.photowidget.studio.model.Design
import com.photowidget.studio.model.PhotoFilter
import com.photowidget.studio.model.Slot
import com.photowidget.studio.model.Style
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

class AndroidPathSink(val path: Path) : PathSink {
    override fun moveTo(x: Float, y: Float) = path.moveTo(x, y)
    override fun lineTo(x: Float, y: Float) = path.lineTo(x, y)
    override fun quadTo(x1: Float, y1: Float, x: Float, y: Float) = path.quadTo(x1, y1, x, y)
    override fun cubicTo(x1: Float, y1: Float, x2: Float, y2: Float, x: Float, y: Float) =
        path.cubicTo(x1, y1, x2, y2, x, y)
    override fun close() = path.close()
}

/**
 * Draws a design to a bitmap. The editor preview and the home screen widget both use
 * this, so what you see in the app is what appears on the home screen.
 */
class DesignRenderer(private val load: (name: String, maxSide: Int) -> Bitmap?) {

    fun render(design: Design, width: Int, height: Int): Bitmap {
        val bmp = Bitmap.createBitmap(max(width, 1), max(height, 1), Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val style = design.style
        val minSide = min(width, height).toFloat()

        if (style.background != 0) {
            val r = minSide * style.corner * 0.5f
            val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = style.background }
            canvas.drawRoundRect(RectF(0f, 0f, width.toFloat(), height.toFloat()), r, r, p)
        }

        slotRects(design, width, height).forEachIndexed { i, rect ->
            val slot = design.slots.getOrNull(i) ?: Slot()
            drawSlot(canvas, design, slot, rect)
        }
        return bmp
    }

    fun slotRects(design: Design, width: Int, height: Int): List<RectF> {
        val style = design.style
        val minSide = min(width, height).toFloat()
        val margin = minSide * (0.015f + 0.065f * max(style.shadow, style.glow)) +
            if (style.background != 0) minSide * 0.03f else 0f
        val area = RectF(margin, margin, width - margin, height - margin)

        if (design.layout == LayoutType.SINGLE) {
            val shape = design.slots.firstOrNull()?.shape
            val aspect = if (shape == ShapeType.CIRCLE) 1f else design.aspect.coerceIn(0.4f, 2.5f)
            var w = area.width()
            var h = w / aspect
            if (h > area.height()) {
                h = area.height()
                w = h * aspect
            }
            val cx = area.centerX()
            val cy = area.centerY()
            return listOf(RectF(cx - w / 2, cy - h / 2, cx + w / 2, cy + h / 2))
        }

        val half = minSide * style.gap / 2
        return Layouts.cells(design.layout, design.seed).map { c ->
            RectF(
                area.left + c.l * area.width() + if (c.l > 0.001f) half else 0f,
                area.top + c.t * area.height() + if (c.t > 0.001f) half else 0f,
                area.left + c.r * area.width() - if (c.r < 0.999f) half else 0f,
                area.top + c.b * area.height() - if (c.b < 0.999f) half else 0f,
            )
        }
    }

    private fun pathFor(slot: Slot, rect: RectF, corner: Float): Path {
        val path = Path()
        ShapeGeometry.build(slot.shape, rect.left, rect.top, rect.right, rect.bottom, corner, slot.custom, AndroidPathSink(path))
        return path
    }

    private fun drawSlot(canvas: Canvas, design: Design, slot: Slot, rect: RectF) {
        val style = design.style
        val outline = pathFor(slot, rect, style.corner)
        drawEffects(canvas, outline, rect, style)

        if (slot.shape != ShapeType.POLAROID) {
            drawPhoto(canvas, outline, rect, slot, style, style.borderWidth * min(rect.width(), rect.height()))
            return
        }

        val frameColor = if (style.borderWidth > 0f) style.borderColor else Color.WHITE
        canvas.drawPath(outline, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = frameColor })
        val side = rect.width() * (0.06f + style.borderWidth * 0.5f)
        val window = RectF(rect.left + side, rect.top + side, rect.right - side, rect.bottom - rect.height() * 0.19f)
        val windowPath = Path().apply { addRect(window, Path.Direction.CW) }
        drawPhoto(canvas, windowPath, window, slot, style, 0f)
        if (design.caption.isNotBlank()) {
            val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (luminance(frameColor) > 0.5f) 0xFF3A3236.toInt() else Color.WHITE
                textAlign = Paint.Align.CENTER
                typeface = Typeface.create(Typeface.SERIF, Typeface.ITALIC)
                textSize = rect.height() * 0.075f
            }
            val available = rect.width() - side * 2
            val measured = text.measureText(design.caption)
            if (measured > available) text.textSize *= available / measured
            canvas.drawText(design.caption, rect.centerX(), rect.bottom - rect.height() * 0.07f, text)
        }
    }

    private fun drawEffects(canvas: Canvas, path: Path, rect: RectF, style: Style) {
        if (style.shadow <= 0.01f && style.glow <= 0.01f) return
        val side = min(rect.width(), rect.height())
        canvas.save()
        canvas.clipOutPath(path) // keep effects outside, so transparent areas stay clean
        if (style.glow > 0.01f) {
            val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = style.glowColor
                alpha = (style.glow * 255).toInt().coerceIn(0, 255)
                maskFilter = BlurMaskFilter(max(1f, side * 0.07f), BlurMaskFilter.Blur.NORMAL)
            }
            canvas.drawPath(path, p)
            canvas.drawPath(path, p)
        }
        if (style.shadow > 0.01f) {
            val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb((style.shadow * 170).toInt().coerceIn(0, 255), 0, 0, 0)
                maskFilter = BlurMaskFilter(max(1f, side * 0.04f), BlurMaskFilter.Blur.NORMAL)
            }
            canvas.translate(0f, side * 0.025f)
            canvas.drawPath(path, p)
        }
        canvas.restore()
    }

    /** Antialiased mask first, then photo and inner border composited with SRC_IN. */
    private fun drawPhoto(canvas: Canvas, path: Path, rect: RectF, slot: Slot, style: Style, border: Float) {
        canvas.saveLayer(rect, null)
        canvas.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
        canvas.saveLayer(rect, Paint().apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN) })
        if (style.background != 0) canvas.drawColor(style.background)

        val bmp = slot.photo?.let { load(it, (max(rect.width(), rect.height()) * max(1f, slot.zoom)).toInt()) }
        if (bmp == null) {
            canvas.drawColor(0xFFEADDE3.toInt())
            val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFFA88A96.toInt()
                textAlign = Paint.Align.CENTER
                textSize = min(rect.width(), rect.height()) * 0.3f
            }
            canvas.drawText("+", rect.centerX(), rect.centerY() + p.textSize * 0.35f, p)
        } else {
            val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            paint.colorFilter = ColorMatrixColorFilter(colorMatrix(style))
            canvas.drawBitmap(bmp, photoMatrix(slot, rect, bmp.width, bmp.height), paint)
        }

        if (border > 0.5f) {
            val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.style = Paint.Style.STROKE
                strokeWidth = border * 2 // outer half is masked away
                strokeJoin = Paint.Join.ROUND
                color = style.borderColor
            }
            canvas.drawPath(path, stroke)
        }
        canvas.restore()
        canvas.restore()
    }

    private fun photoMatrix(slot: Slot, rect: RectF, pw: Int, ph: Int): Matrix {
        val (scale, slackX, slackY) = fit(slot, rect, pw, ph)
        return Matrix().apply {
            postTranslate(-pw / 2f, -ph / 2f)
            postScale(scale, scale)
            postTranslate(slot.panX * slackX, slot.panY * slackY)
            postRotate(slot.rotation)
            postTranslate(rect.centerX(), rect.centerY())
        }
    }

    /** Scale that still covers the shape when rotated, plus how far the photo can move. */
    private fun fit(slot: Slot, rect: RectF, pw: Int, ph: Int): Triple<Float, Float, Float> {
        val rad = Math.toRadians(slot.rotation.toDouble())
        val c = abs(cos(rad)).toFloat()
        val s = abs(sin(rad)).toFloat()
        val needW = rect.width() * c + rect.height() * s
        val needH = rect.width() * s + rect.height() * c
        val scale = max(needW / pw, needH / ph) * slot.zoom
        return Triple(scale, abs(pw * scale - needW) / 2, abs(ph * scale - needH) / 2)
    }

    /** Converts a finger drag (in bitmap pixels) into new pan values. */
    fun pan(slot: Slot, rect: RectF, dx: Float, dy: Float): Slot {
        val name = slot.photo ?: return slot
        val bmp = load(name, max(rect.width(), rect.height()).toInt()) ?: return slot
        val (_, slackX, slackY) = fit(slot, rect, bmp.width, bmp.height)
        val rad = Math.toRadians(-slot.rotation.toDouble())
        val x = (dx * cos(rad) - dy * sin(rad)).toFloat()
        val y = (dx * sin(rad) + dy * cos(rad)).toFloat()
        // When zoomed out below 1x the photo is smaller than the shape, so the direction flips.
        val dir = if (slot.zoom < 1f) -1f else 1f
        return slot.copy(
            panX = if (slackX > 1f) (slot.panX + dir * x / slackX).coerceIn(-1f, 1f) else slot.panX,
            panY = if (slackY > 1f) (slot.panY + dir * y / slackY).coerceIn(-1f, 1f) else slot.panY,
        )
    }

    private fun luminance(c: Int) = (0.299f * Color.red(c) + 0.587f * Color.green(c) + 0.114f * Color.blue(c)) / 255f

    private fun colorMatrix(style: Style): ColorMatrix {
        val m = ColorMatrix()
        fun apply(values: FloatArray) = m.postConcat(ColorMatrix(values))
        fun saturation(v: Float) = m.postConcat(ColorMatrix().apply { setSaturation(v) })
        fun scale(r: Float, g: Float, b: Float, add: Float = 0f) = apply(
            floatArrayOf(r, 0f, 0f, 0f, add, 0f, g, 0f, 0f, add, 0f, 0f, b, 0f, add, 0f, 0f, 0f, 1f, 0f),
        )
        fun contrast(v: Float) = scale(v, v, v, 128f * (1 - v))

        when (style.filter) {
            PhotoFilter.NONE -> Unit
            PhotoFilter.MONO -> saturation(0f)
            PhotoFilter.NOIR -> { saturation(0f); contrast(1.3f) }
            PhotoFilter.SEPIA -> { saturation(0f); scale(1.08f, 0.95f, 0.75f, 8f) }
            PhotoFilter.VINTAGE -> { saturation(0.65f); scale(1.02f, 0.94f, 0.82f, 18f) }
            PhotoFilter.WARM -> scale(1.1f, 1.02f, 0.9f)
            PhotoFilter.COOL -> scale(0.9f, 1f, 1.12f)
            PhotoFilter.PASTEL -> { saturation(0.8f); contrast(0.82f); scale(1f, 1f, 1f, 18f) }
            PhotoFilter.VIVID -> { saturation(1.45f); contrast(1.08f) }
            PhotoFilter.FADE -> { saturation(0.75f); contrast(0.78f); scale(1f, 1f, 1f, 12f) }
        }
        contrast(style.contrast)
        scale(1f, 1f, 1f, style.brightness * 100f)
        return m
    }
}
