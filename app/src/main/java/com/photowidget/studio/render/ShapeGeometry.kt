package com.photowidget.studio.render

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/*
 * Pure Kotlin (no Android imports) so shapes are identical in the app,
 * in the home screen widget, and testable on a desktop JVM.
 */

data class Pt(val x: Float, val y: Float)

enum class ShapeType(val label: String, val defaultAspect: Float) {
    CIRCLE("Circle", 1f),
    ROUNDED_SQUARE("Rounded", 1f),
    RECTANGLE("Rectangle", 1.4f),
    OVAL("Oval", 0.75f),
    HEART("Heart", 1.1f),
    STAR("Star", 1.05f),
    DIAMOND("Diamond", 0.85f),
    HEXAGON("Hexagon", 1.155f),
    PENTAGON("Pentagon", 1.05f),
    TRIANGLE("Triangle", 1.155f),
    FLOWER("Flower", 1f),
    CLOUD("Cloud", 1.45f),
    POLAROID("Polaroid", 0.83f),
    ARCH("Arch", 0.72f),
    FREEFORM("Freeform", 1f),
}

interface PathSink {
    fun moveTo(x: Float, y: Float)
    fun lineTo(x: Float, y: Float)
    fun quadTo(x1: Float, y1: Float, x: Float, y: Float)
    fun cubicTo(x1: Float, y1: Float, x2: Float, y2: Float, x: Float, y: Float)
    fun close()
}

/** Records a path in any coordinate space, then stretches it to fill a rectangle exactly. */
private class Recorder : PathSink {
    private class Seg(val type: Int, val p: FloatArray)

    private val segs = ArrayList<Seg>()
    override fun moveTo(x: Float, y: Float) { segs += Seg(0, floatArrayOf(x, y)) }
    override fun lineTo(x: Float, y: Float) { segs += Seg(1, floatArrayOf(x, y)) }
    override fun quadTo(x1: Float, y1: Float, x: Float, y: Float) { segs += Seg(2, floatArrayOf(x1, y1, x, y)) }
    override fun cubicTo(x1: Float, y1: Float, x2: Float, y2: Float, x: Float, y: Float) {
        segs += Seg(3, floatArrayOf(x1, y1, x2, y2, x, y))
    }
    override fun close() { segs += Seg(4, FloatArray(0)) }

    fun emit(left: Float, top: Float, right: Float, bottom: Float, sink: PathSink) {
        var minX = Float.MAX_VALUE; var minY = Float.MAX_VALUE
        var maxX = -Float.MAX_VALUE; var maxY = -Float.MAX_VALUE
        fun include(x: Float, y: Float) {
            minX = min(minX, x); maxX = max(maxX, x); minY = min(minY, y); maxY = max(maxY, y)
        }
        var cx = 0f; var cy = 0f
        for (s in segs) {
            val p = s.p
            when (s.type) {
                0, 1 -> include(p[0], p[1])
                2 -> for (i in 0..24) {
                    val t = i / 24f; val u = 1 - t
                    include(u * u * cx + 2 * u * t * p[0] + t * t * p[2], u * u * cy + 2 * u * t * p[1] + t * t * p[3])
                }
                3 -> for (i in 0..24) {
                    val t = i / 24f; val u = 1 - t
                    include(
                        u * u * u * cx + 3 * u * u * t * p[0] + 3 * u * t * t * p[2] + t * t * t * p[4],
                        u * u * u * cy + 3 * u * u * t * p[1] + 3 * u * t * t * p[3] + t * t * t * p[5],
                    )
                }
            }
            if (p.isNotEmpty()) { cx = p[p.size - 2]; cy = p[p.size - 1] }
        }
        val sx = (right - left) / max(maxX - minX, 0.0001f)
        val sy = (bottom - top) / max(maxY - minY, 0.0001f)
        fun x(v: Float) = left + (v - minX) * sx
        fun y(v: Float) = top + (v - minY) * sy
        for (s in segs) {
            val p = s.p
            when (s.type) {
                0 -> sink.moveTo(x(p[0]), y(p[1]))
                1 -> sink.lineTo(x(p[0]), y(p[1]))
                2 -> sink.quadTo(x(p[0]), y(p[1]), x(p[2]), y(p[3]))
                3 -> sink.cubicTo(x(p[0]), y(p[1]), x(p[2]), y(p[3]), x(p[4]), y(p[5]))
                else -> sink.close()
            }
        }
    }
}

object ShapeGeometry {
    private const val K = 0.5523f

    /**
     * @param corner corner softness, 0..0.5
     * @param custom freeform points (any scale)
     */
    fun build(
        shape: ShapeType, left: Float, top: Float, right: Float, bottom: Float,
        corner: Float, custom: List<Pt>, sink: PathSink,
    ) {
        val w = right - left
        val h = bottom - top
        when (shape) {
            ShapeType.CIRCLE -> {
                val r = min(w, h) / 2f
                val cx = left + w / 2f
                val cy = top + h / 2f
                oval(cx - r, cy - r, cx + r, cy + r, sink)
            }
            ShapeType.OVAL -> oval(left, top, right, bottom, sink)
            ShapeType.ROUNDED_SQUARE -> roundRect(left, top, right, bottom, min(w, h) * corner, sink)
            ShapeType.RECTANGLE -> roundRect(left, top, right, bottom, min(w, h) * corner * 0.5f, sink)
            ShapeType.POLAROID -> roundRect(left, top, right, bottom, min(w, h) * 0.025f, sink)
            ShapeType.ARCH -> {
                val rx = w / 2f
                val ry = min(w / 2f, h * 0.75f)
                val cx = left + rx
                sink.moveTo(left, bottom)
                sink.lineTo(left, top + ry)
                sink.cubicTo(left, top + ry * (1 - K), cx - rx * K, top, cx, top)
                sink.cubicTo(cx + rx * K, top, right, top + ry * (1 - K), right, top + ry)
                sink.lineTo(right, bottom)
                sink.close()
            }
            else -> {
                val rec = Recorder()
                unit(shape, corner, custom, rec)
                rec.emit(left, top, right, bottom, sink)
            }
        }
    }

    private fun unit(shape: ShapeType, corner: Float, custom: List<Pt>, s: PathSink) {
        when (shape) {
            ShapeType.HEART -> {
                s.moveTo(0.5f, 0.24f)
                s.cubicTo(0.5f, 0.09f, 0.38f, 0f, 0.26f, 0f)
                s.cubicTo(0.11f, 0f, 0f, 0.13f, 0f, 0.31f)
                s.cubicTo(0f, 0.59f, 0.29f, 0.76f, 0.5f, 0.96f)
                s.cubicTo(0.71f, 0.76f, 1f, 0.59f, 1f, 0.31f)
                s.cubicTo(1f, 0.13f, 0.89f, 0f, 0.74f, 0f)
                s.cubicTo(0.62f, 0f, 0.5f, 0.09f, 0.5f, 0.24f)
                s.close()
            }
            ShapeType.STAR -> polygon(radial(10) { if (it % 2 == 0) 1f else 0.5f }, corner * 0.6f, s)
            ShapeType.DIAMOND -> polygon(radial(4) { 1f }, corner * 0.6f, s)
            ShapeType.HEXAGON -> polygon(radial(6, start = 0.0) { 1f }, corner * 0.6f, s)
            ShapeType.PENTAGON -> polygon(radial(5) { 1f }, corner * 0.6f, s)
            ShapeType.TRIANGLE -> polygon(radial(3) { 1f }, corner * 0.5f, s)
            ShapeType.FLOWER -> {
                val n = 6
                val step = 2 * PI / n
                fun p(a: Double, r: Float) = Pt((r * cos(a)).toFloat(), (r * sin(a)).toFloat())
                val start = -PI / 2 - step / 2
                val first = p(start, 0.55f)
                s.moveTo(first.x, first.y)
                for (i in 0 until n) {
                    val a = start + i * step
                    val c1 = p(a, 1.18f)
                    val c2 = p(a + step, 1.18f)
                    val end = p(a + step, 0.55f)
                    s.cubicTo(c1.x, c1.y, c2.x, c2.y, end.x, end.y)
                }
                s.close()
            }
            ShapeType.CLOUD -> {
                s.moveTo(0.22f, 0.95f)
                s.cubicTo(0.08f, 0.95f, 0f, 0.84f, 0f, 0.70f)
                s.cubicTo(0f, 0.55f, 0.09f, 0.45f, 0.21f, 0.45f)
                s.cubicTo(0.20f, 0.23f, 0.33f, 0.07f, 0.49f, 0.07f)
                s.cubicTo(0.62f, 0.07f, 0.73f, 0.16f, 0.76f, 0.30f)
                s.cubicTo(0.88f, 0.28f, 0.97f, 0.39f, 0.95f, 0.52f)
                s.cubicTo(0.99f, 0.56f, 1f, 0.63f, 1f, 0.70f)
                s.cubicTo(1f, 0.84f, 0.91f, 0.95f, 0.78f, 0.95f)
                s.close()
            }
            ShapeType.FREEFORM -> freeform(custom, s)
            else -> roundRect(0f, 0f, 1f, 1f, 0f, s)
        }
    }

    private fun radial(n: Int, start: Double = -PI / 2, radius: (Int) -> Float): List<Pt> =
        List(n) {
            val a = start + 2 * PI * it / n
            Pt((radius(it) * cos(a)).toFloat(), (radius(it) * sin(a)).toFloat())
        }

    private fun polygon(v: List<Pt>, corner: Float, s: PathSink) {
        val n = v.size
        for (i in 0 until n) {
            val p = v[i]
            val a = v[(i + n - 1) % n]
            val b = v[(i + 1) % n]
            val la = hypot(a.x - p.x, a.y - p.y)
            val lb = hypot(b.x - p.x, b.y - p.y)
            val d = min(la, lb) * corner.coerceIn(0f, 0.45f)
            val inX = p.x + (a.x - p.x) / la * d
            val inY = p.y + (a.y - p.y) / la * d
            val outX = p.x + (b.x - p.x) / lb * d
            val outY = p.y + (b.y - p.y) / lb * d
            if (i == 0) s.moveTo(inX, inY) else s.lineTo(inX, inY)
            s.quadTo(p.x, p.y, outX, outY)
        }
        s.close()
    }

    private fun freeform(pts: List<Pt>, s: PathSink) {
        if (pts.size < 3) {
            oval(0f, 0f, 1f, 1f, s)
            return
        }
        fun mid(a: Pt, b: Pt) = Pt((a.x + b.x) / 2, (a.y + b.y) / 2)
        val start = mid(pts.last(), pts.first())
        s.moveTo(start.x, start.y)
        for (i in pts.indices) {
            val m = mid(pts[i], pts[(i + 1) % pts.size])
            s.quadTo(pts[i].x, pts[i].y, m.x, m.y)
        }
        s.close()
    }

    private fun oval(l: Float, t: Float, r: Float, b: Float, s: PathSink) {
        val cx = (l + r) / 2
        val cy = (t + b) / 2
        val kx = (r - l) / 2 * K
        val ky = (b - t) / 2 * K
        s.moveTo(cx, t)
        s.cubicTo(cx + kx, t, r, cy - ky, r, cy)
        s.cubicTo(r, cy + ky, cx + kx, b, cx, b)
        s.cubicTo(cx - kx, b, l, cy + ky, l, cy)
        s.cubicTo(l, cy - ky, cx - kx, t, cx, t)
        s.close()
    }

    private fun roundRect(l: Float, t: Float, r: Float, b: Float, radius: Float, s: PathSink) {
        val c = radius.coerceIn(0f, min(r - l, b - t) / 2)
        val o = c * (1 - K)
        s.moveTo(l + c, t)
        s.lineTo(r - c, t)
        s.cubicTo(r - o, t, r, t + o, r, t + c)
        s.lineTo(r, b - c)
        s.cubicTo(r, b - o, r - o, b, r - c, b)
        s.lineTo(l + c, b)
        s.cubicTo(l + o, b, l, b - o, l, b - c)
        s.lineTo(l, t + c)
        s.cubicTo(l, t + o, l + o, t, l + c, t)
        s.close()
    }
}
