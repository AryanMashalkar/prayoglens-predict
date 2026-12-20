package com.prayoglens.predict.ui

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.clearAndSetSemantics
import com.prayoglens.ncert.NcertTopic
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Line-art figure for each syllabus topic, in the same poster style as [ExperimentDoodle]: 100 x 100 box, 3.2-unit round
 * strokes, hand-dashed trails, 55% ink for secondary lines, paper fill. Decorative, so hidden from screen readers.
 */
@Composable
fun TopicIllustration(topic: NcertTopic, modifier: Modifier = Modifier, ink: Color = LabColors.Ink, fill: Color = LabColors.Paper) {
    Canvas(modifier.clearAndSetSemantics {}) {
        val pen = Pen(this, size.minDimension / 100f, ink, fill)
        when (topic) {
            NcertTopic.KINEMATICS_1D -> pen.kinematics()
            NcertTopic.FREE_FALL -> pen.freeFall()
            NcertTopic.PROJECTILE -> pen.projectile()
            NcertTopic.SHM_PENDULUM -> pen.pendulum()
            NcertTopic.WORK_ENERGY -> pen.workEnergy()
            NcertTopic.CIRCULAR_MOTION -> pen.circular()
            NcertTopic.OPTICS_MIRROR -> pen.mirror()
            NcertTopic.OPTICS_LENS -> pen.lens()
            NcertTopic.VECTORS -> pen.vectors()
        }
    }
}

private class Pen(val s: DrawScope, val u: Float, val ink: Color, val fill: Color) {
    val w = 3.2f * u
    fun o(x: Float, y: Float) = Offset(x * u, y * u)

    fun ln(x1: Float, y1: Float, x2: Float, y2: Float, k: Float = 1f, a: Float = 1f) =
        s.drawLine(ink.copy(alpha = a), o(x1, y1), o(x2, y2), strokeWidth = w * k, cap = StrokeCap.Round)

    /** Dashed by hand, like the bounce arcs: [n] short strokes along the segment. */
    fun dash(x1: Float, y1: Float, x2: Float, y2: Float, n: Int = 4, k: Float = 0.8f, a: Float = 1f) {
        for (i in 0 until n) {
            val t0 = i / n.toFloat()
            val t1 = t0 + 0.55f / n
            ln(x1 + (x2 - x1) * t0, y1 + (y2 - y1) * t0, x1 + (x2 - x1) * t1, y1 + (y2 - y1) * t1, k, a)
        }
    }

    fun arrow(x1: Float, y1: Float, x2: Float, y2: Float, k: Float = 1f) {
        ln(x1, y1, x2, y2, k)
        val ang = atan2(y2 - y1, x2 - x1)
        for (d in listOf(2.6f, -2.6f)) {
            ln(x2, y2, x2 + 8f * cos(ang + d), y2 + 8f * sin(ang + d), k)
        }
    }

    fun dot(x: Float, y: Float, r: Float) = s.drawCircle(ink, radius = r * u, center = o(x, y))

    fun ball(x: Float, y: Float, r: Float) {
        s.drawCircle(fill, radius = r * u, center = o(x, y))
        s.drawCircle(ink, radius = r * u, center = o(x, y), style = Stroke(w, cap = StrokeCap.Round))
    }

    fun box(x: Float, y: Float, wd: Float, h: Float) {
        val r = CornerRadius(3f * u)
        s.drawRoundRect(fill, topLeft = o(x, y), size = Size(wd * u, h * u), cornerRadius = r)
        s.drawRoundRect(ink, topLeft = o(x, y), size = Size(wd * u, h * u), cornerRadius = r, style = Stroke(w, join = StrokeJoin.Round))
    }

    fun path(k: Float = 1f, a: Float = 1f, close: Boolean = false, fillIt: Boolean = false, build: Path.(Float) -> Unit) {
        val p = Path().apply { build(u); if (close) close() }
        if (fillIt) s.drawPath(p, fill)
        s.drawPath(p, ink.copy(alpha = a), style = Stroke(w * k, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }

    fun floor(y: Float) = ln(8f, y, 92f, y)

    // ---- figures

    fun kinematics() {
        floor(84f)
        dash(8f, 66f, 36f, 66f, n = 4, a = 0.55f)
        box(40f, 52f, 34f, 20f)
        ball(48f, 76f, 5f)
        ball(66f, 76f, 5f)
        arrow(44f, 34f, 84f, 34f)
    }

    fun freeFall() {
        floor(92f)
        ln(36f, 86f, 30f, 80f, 0.8f); ln(64f, 86f, 70f, 80f, 0.8f)
        dash(50f, 8f, 50f, 40f, n = 4, a = 0.55f)
        ball(50f, 62f, 15f)
        arrow(82f, 22f, 82f, 70f)
    }

    fun projectile() {
        floor(90f)
        val x0 = 14f; val y0 = 84f; val cx = 50f; val cy = -8f; val x1 = 88f; val y1 = 84f
        fun px(t: Float) = (1 - t) * (1 - t) * x0 + 2 * t * (1 - t) * cx + t * t * x1
        fun py(t: Float) = (1 - t) * (1 - t) * y0 + 2 * t * (1 - t) * cy + t * t * y1
        for (i in 0 until 9) {
            val t0 = i / 9f
            val t1 = t0 + 0.5f / 9f
            ln(px(t0), py(t0), px(t1), py(t1), 0.8f, 0.55f)
        }
        dot(x0, y0, 3.5f)
        arrow(x0, y0, 36f, 62f)
        ball(px(0.68f), py(0.68f), 7f)
    }

    fun pendulum() {
        val pvx = 50f; val pvy = 8f
        ln(30f, pvy, 70f, pvy)
        path(0.7f, 0.55f) { m -> moveTo(25f * m, 65f * m); quadraticTo(50f * m, 75f * m, 75f * m, 65f * m) }
        // Left bob at 24 degrees, string and a ghost bob on the far side of the swing.
        val bx = 25f; val by = 64.6f
        s.drawCircle(ink.copy(alpha = 0.35f), radius = 8f * u, center = o(75f, by), style = Stroke(w * 0.7f))
        ln(pvx, pvy, bx + 3.6f, by - 8f)
        ball(bx, by, 8.5f)
        ln(12f, 52f, 20f, 55f, 0.8f); ln(10f, 62f, 18f, 62f, 0.8f)
    }

    fun workEnergy() {
        floor(82f)
        arrow(6f, 67f, 24f, 67f)
        box(26f, 54f, 28f, 26f)
        // Two level bars: energy before and after.
        s.drawRect(ink.copy(alpha = 0.55f), topLeft = o(66f, 62f), size = Size(10f * u, 18f * u))
        box(66f, 62f, 10f, 18f)
        s.drawRect(ink, topLeft = o(82f, 46f), size = Size(10f * u, 34f * u))
        box(82f, 46f, 10f, 34f)
    }

    fun circular() {
        val cx = 50f; val cy = 52f; val r = 32f
        s.drawCircle(ink.copy(alpha = 0.55f), radius = r * u, center = o(cx, cy), style = Stroke(w * 0.8f))
        val th = -0.7f
        val ux = cos(th); val uy = sin(th)
        val bx = cx + r * ux; val by = cy + r * uy
        dot(cx, cy, 2.6f)
        dash(cx, cy, bx - 9f * ux, by - 9f * uy, n = 3)
        arrow(bx + 8f * -uy, by + 8f * ux, bx + 28f * -uy, by + 28f * ux)
        arrow(bx - 9f * ux, by - 9f * uy, bx - 24f * ux, by - 24f * uy, 0.8f)
        ball(bx, by, 7f)
    }

    private fun mirrorPt(t: Float): Pair<Float, Float> {
        val x = (1 - t) * (1 - t) * 74f + 2 * t * (1 - t) * 98f + t * t * 74f
        val y = (1 - t) * (1 - t) * 16f + 2 * t * (1 - t) * 50f + t * t * 84f
        return x to y
    }

    fun mirror() {
        ln(6f, 50f, 94f, 50f, 0.7f, 0.55f)
        // Shaded back of the concave mirror.
        for (i in 1..6) {
            val (x, y) = mirrorPt(i / 7f)
            ln(x, y, x + 5f, y + 4f, 0.7f)
        }
        path { m -> moveTo(74f * m, 16f * m); quadraticTo(98f * m, 50f * m, 74f * m, 84f * m) }
        val fx = 58f; val fy = 50f
        for (t in listOf(0.265f, 0.735f)) {
            val (hx, hy) = mirrorPt(t)
            ln(8f, hy, hx, hy, 0.8f)
            ln(hx, hy, hx + 1.4f * (fx - hx), hy + 1.4f * (fy - hy), 0.8f)
        }
        dot(fx, fy, 2.6f)
    }

    fun lens() {
        ln(6f, 50f, 94f, 50f, 0.7f, 0.55f)
        val fx = 86f
        for (ry in listOf(32f, 68f)) {
            ln(6f, ry, 50f, ry, 0.8f)
            ln(50f, ry, fx, 50f, 0.8f)
            ln(fx, 50f, fx + 6f, 50f + (50f - ry) * 0.17f, 0.8f)
        }
        path(close = true, fillIt = true) { m ->
            moveTo(50f * m, 14f * m); quadraticTo(68f * m, 50f * m, 50f * m, 86f * m); quadraticTo(32f * m, 50f * m, 50f * m, 14f * m)
        }
        dot(fx, 50f, 2.6f)
    }

    fun vectors() {
        val ox = 20f; val oy = 78f
        val ax = 64f; val ay = 72f     // vector A tip
        val bx = 38f; val by = 28f     // vector B tip
        val rx = ax + bx - ox; val ry = ay + by - oy
        dash(ax, ay, rx, ry, n = 4, k = 0.7f, a = 0.55f)
        dash(bx, by, rx, ry, n = 4, k = 0.7f, a = 0.55f)
        arrow(ox, oy, ax, ay)
        arrow(ox, oy, bx, by)
        val len = sqrt((rx - ox) * (rx - ox) + (ry - oy) * (ry - oy))
        dash(ox, oy, ox + (rx - ox) * (len - 8f) / len, oy + (ry - oy) * (len - 8f) / len, n = 6)
        val ang = atan2(ry - oy, rx - ox)
        for (d in listOf(2.6f, -2.6f)) ln(rx, ry, rx + 8f * cos(ang + d), ry + 8f * sin(ang + d))
        dot(ox, oy, 3.2f)
    }
}
