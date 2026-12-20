package com.prayoglens.predict.ui

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.prayoglens.ncert.NcertTopic
import com.prayoglens.ncert.VerifiedSolution
import java.math.BigDecimal
import java.math.MathContext
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sign
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

// Physics colour code (also shown in the legend strip): force red, velocity blue, acceleration orange, dimensions teal.
private val CF = Color(0xFFC62839)
private val CV = Color(0xFF1F5FD6)
private val CA = Color(0xFFE07B00)
private val CD = Color(0xFF1B5E63)
private const val VW = 600f
private const val VH = 300f
private const val DURATION_NS = 4.0e9f

/** Solved NCERT values keyed by the solver's own keys (givens first, answers override). Empty = symbolic mode. */
internal fun sceneValues(s: VerifiedSolution?): Map<String, Double> {
    val m = HashMap<String, Double>()
    s?.givens?.forEach { m[it.key] = it.value }
    s?.answers?.forEach { m[it.key] = it.value }
    return m
}

private fun fmt(v: Double): String {
    if (v.isNaN() || v.isInfinite()) return "?"
    if (v == 0.0) return "0"
    return BigDecimal(v).round(MathContext(3)).stripTrailingZeros().toPlainString()
}

private fun lab(sym: String, v: Double?, unit: String = ""): String =
    if (v == null) sym else "$sym = ${fmt(v)}${if (unit.isEmpty()) "" else " $unit"}"

private fun lerp(a: Float, b: Float, t: Float) = a + (b - a) * t
private fun seg(p: Float, from: Float, to: Float) = ((p - from) / (to - from)).coerceIn(0f, 1f)

/** Fills in the missing members of u, v, a, t, s (free fall: a = g, s = h) from the three the solver knew. */
private fun kin(V: Map<String, Double>, free: Boolean): Map<String, Double> {
    val m = HashMap<String, Double>()
    for (k in listOf("u", "v", "a", "t", "s")) {
        val src = if (free) when (k) { "s" -> "h"; "a" -> "g"; else -> k } else k
        V[src]?.let { m[k] = it }
    }
    if (free) {
        if ("a" !in m) m["a"] = 9.8
        if ("u" !in m && ("v" in m || "t" in m || "s" in m)) m["u"] = 0.0
    }
    repeat(6) {
        val u = m["u"]; val v = m["v"]; val a = m["a"]; val t = m["t"]; val s = m["s"]
        if (u != null && a != null && t != null) { if (v == null) m["v"] = u + a * t; if (s == null) m["s"] = u * t + 0.5 * a * t * t }
        if (u != null && v != null && t != null && t != 0.0) { if (a == null) m["a"] = (v - u) / t; if (s == null) m["s"] = (u + v) / 2 * t }
        if (u == null && v != null && a != null && t != null) m["u"] = v - a * t
        if (t == null && u != null && v != null && a != null && a != 0.0) m["t"] = (v - u) / a
        if (s == null && u != null && v != null && a != null && a != 0.0) m["s"] = (v * v - u * u) / (2 * a)
        if (v == null && u != null && a != null && s != null) { val d = u * u + 2 * a * s; if (d >= 0) m["v"] = sign(if (u != 0.0) u else s) * sqrt(d) }
        if (t == null && u != null && v != null && s != null && u + v != 0.0) m["t"] = 2 * s / (u + v)
        if (a == null && u != null && v != null && s != null && s != 0.0) m["a"] = (v * v - u * u) / (2 * s)
        if (u == null && a != null && s != null && t != null && t != 0.0) m["u"] = (s - 0.5 * a * t * t) / t
        if (u == null && v != null && a != null && s != null) { val d = v * v - 2 * a * s; if (d >= 0) m["u"] = sqrt(d) }
    }
    return m
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PhysicsScenePlayer(
    topic: NcertTopic,
    solution: VerifiedSolution?,
    modifier: Modifier = Modifier,
    autoPlay: Boolean = true,
) {
    val labels = remember(solution, topic) { sceneValues(solution) }
    var progress by remember(topic, labels) { mutableFloatStateOf(if (autoPlay) 0f else 1f) }
    var isPlaying by remember(topic, labels) { mutableStateOf(autoPlay) }
    val paint = remember { Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) } }

    LaunchedEffect(isPlaying, topic, labels) {
        if (!isPlaying) return@LaunchedEffect
        if (progress >= 1f) progress = 0f
        var last = withFrameNanos { it }
        while (progress < 1f) {
            val now = withFrameNanos { it }
            progress = (progress + (now - last) / DURATION_NS).coerceAtMost(1f)
            last = now
        }
        isPlaying = false
    }

    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.fillMaxWidth().clipCard(fill = LabColors.Paper)) {
            Canvas(
                Modifier.fillMaxWidth().aspectRatio(VW / VH).semantics {
                    contentDescription = "Animated physics diagram: ${topic.title}. Use play, replay or the slider."
                },
            ) {
                val k = min(size.width / VW, size.height / VH)
                Stage(this, k, (size.width - VW * k) / 2f, (size.height - VH * k) / 2f, paint, labels).draw(topic, progress)
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = {
                    if (isPlaying) isPlaying = false else { if (progress >= 1f) progress = 0f; isPlaying = true }
                },
                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
            ) { Text(if (isPlaying) "Pause" else "Play") }
            OutlinedButton(
                onClick = { progress = 0f; isPlaying = true },
                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
            ) { Text("Replay") }
        }
        Slider(
            value = progress,
            onValueChange = { isPlaying = false; progress = it },
            valueRange = 0f..1f,
            modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Timeline scrubber" },
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            LegendItem(CF, "Force: mg, T, F, ma")
            LegendItem(CV, "Velocity: u, v")
            LegendItem(CA, "Acceleration: a, g")
            LegendItem(CD, "Dimensions: s, H, R, f, r")
        }
        if (solution != null) {
            val items = (solution.givens + solution.answers).filter { it.display.isNotBlank() }
            if (items.isNotEmpty()) {
                Text("Values in diagram", style = MaterialTheme.typography.labelLarge, color = LabColors.Ink)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items.forEach {
                        Text(
                            "${it.label}: ${it.display}",
                            style = MaterialTheme.typography.bodySmall,
                            color = LabColors.Ink,
                            modifier = Modifier.clipCard(fill = LabColors.Paper).padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LegendItem(c: Color, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(Modifier.size(10.dp).background(c))
        Text(text, style = MaterialTheme.typography.bodySmall, color = LabColors.Ink)
    }
}

/** Draws one frame in a 600 x 300 virtual box; every label is a halo pill and avoids earlier pills. */
private class Stage(
    val ds: DrawScope, val k: Float, val ox: Float, val oy: Float,
    val paint: Paint, val V: Map<String, Double>,
) {
    private val ink = LabColors.Ink
    private val placed = ArrayList<FloatArray>()
    val numeric get() = V.isNotEmpty()

    fun o(x: Float, y: Float) = Offset(ox + x * k, oy + y * k)
    fun d(key: String) = V[key]

    fun line(x1: Float, y1: Float, x2: Float, y2: Float, c: Color = ink, w: Float = 2.6f, a: Float = 1f, dash: Boolean = false) {
        ds.drawLine(
            c.copy(alpha = a), o(x1, y1), o(x2, y2), strokeWidth = w * k, cap = StrokeCap.Round,
            pathEffect = if (dash) PathEffect.dashPathEffect(floatArrayOf(7f * k, 6f * k)) else null,
        )
    }

    fun poly(pts: List<Pair<Float, Float>>, c: Color = ink, w: Float = 2.6f, close: Boolean = false) {
        for (i in 0 until pts.size - 1) line(pts[i].first, pts[i].second, pts[i + 1].first, pts[i + 1].second, c, w)
        if (close) line(pts.last().first, pts.last().second, pts[0].first, pts[0].second, c, w)
    }

    fun arrow(x1: Float, y1: Float, x2: Float, y2: Float, c: Color, label: String? = null, w: Float = 3.2f, lx: Float = 0f, ly: Float = 0f, dash: Boolean = false) {
        val dx = x2 - x1; val dy = y2 - y1
        val len = hypot(dx, dy)
        if (len < 3f) return
        val ux = dx / len; val uy = dy / len
        val hl = min(13f, len * 0.7f)
        line(x1, y1, x2 - ux * hl * 0.5f, y2 - uy * hl * 0.5f, c, w, dash = dash)
        val head = Path().apply {
            moveTo(ox + x2 * k, oy + y2 * k)
            lineTo(ox + (x2 - ux * hl + uy * hl * 0.45f) * k, oy + (y2 - uy * hl - ux * hl * 0.45f) * k)
            lineTo(ox + (x2 - ux * hl - uy * hl * 0.45f) * k, oy + (y2 - uy * hl + ux * hl * 0.45f) * k)
            close()
        }
        ds.drawPath(head, c)
        if (label != null) {
            val tw = measure(label)
            text(label, x2 + ux * (abs(ux) * tw / 2f + 9f) + lx, y2 + uy * (abs(uy) * 11f + 9f) + ly, c)
        }
    }

    fun measure(s: String, size: Float = 18f): Float { paint.textSize = size * k; return paint.measureText(s) / k }

    fun text(s: String, cx: Float, cy: Float, c: Color = ink, size: Float = 18f, pill: Boolean = true) {
        paint.textSize = size * k
        paint.color = c.toArgb()
        val tw = paint.measureText(s) / k
        val hh = size + 6f
        val x = (cx - tw / 2f).coerceIn(5f, max(5f, VW - tw - 9f))
        var y = cy.coerceIn(hh / 2f + 2f, VH - hh / 2f - 2f)
        val up = y > VH / 2f
        var tries = 0
        while (tries < 8 && placed.any { r -> x - 4 < r[2] && x + tw + 4 > r[0] && y - hh / 2 < r[3] && y + hh / 2 > r[1] }) {
            y = (y + if (up) -(hh + 1f) else hh + 1f).coerceIn(hh / 2f + 2f, VH - hh / 2f - 2f)
            tries++
        }
        placed.add(floatArrayOf(x - 4, y - hh / 2, x + tw + 4, y + hh / 2))
        if (pill) ds.drawRoundRect(LabColors.Paper.copy(alpha = 0.93f), o(x - 4, y - hh / 2), Size((tw + 8) * k, hh * k), CornerRadius(5f * k))
        ds.drawContext.canvas.nativeCanvas.drawText(s, ox + x * k, oy + (y + size * 0.34f) * k, paint)
    }

    fun ball(x: Float, y: Float, r: Float, fill: Color = LabColors.Yellow) {
        ds.drawCircle(fill, r * k, o(x, y))
        ds.drawCircle(ink, r * k, o(x, y), style = Stroke(2.6f * k))
    }

    fun dot(x: Float, y: Float, r: Float, c: Color = ink) = ds.drawCircle(c, r * k, o(x, y))

    fun ground(y: Float, x1: Float = 20f, x2: Float = 580f) {
        line(x1, y, x2, y, w = 3f)
        var x = x1 + 6f
        while (x < x2 - 10f) { line(x, y, x - 9f, y + 9f, a = 0.55f, w = 2f); x += 22f }
    }

    /** Teal dimension bracket with end ticks and a label at its middle. */
    fun bracket(x1: Float, y1: Float, x2: Float, y2: Float, label: String, lx: Float = 0f, ly: Float = 0f) {
        line(x1, y1, x2, y2, CD, 2.4f, dash = true)
        val vertical = abs(y2 - y1) > abs(x2 - x1)
        for ((x, y) in listOf(x1 to y1, x2 to y2)) {
            if (vertical) line(x - 6, y, x + 6, y, CD, 2.4f) else line(x, y - 6, x, y + 6, CD, 2.4f)
        }
        text(label, (x1 + x2) / 2f + lx, (y1 + y2) / 2f + ly, CD)
    }

    fun arc(cx: Float, cy: Float, r: Float, startDeg: Float, sweepDeg: Float, c: Color, w: Float = 2.4f, dash: Boolean = false) {
        ds.drawArc(
            c, startDeg, sweepDeg, false, o(cx - r, cy - r), Size(2 * r * k, 2 * r * k),
            style = Stroke(w * k, cap = StrokeCap.Round, pathEffect = if (dash) PathEffect.dashPathEffect(floatArrayOf(6f * k, 6f * k)) else null),
        )
    }

    /** A line drawn only up to fraction [t] of its length. */
    fun grow(x1: Float, y1: Float, x2: Float, y2: Float, t: Float, c: Color, w: Float = 2.6f, dash: Boolean = false) {
        if (t > 0f) line(x1, y1, lerp(x1, x2, t), lerp(y1, y2, t), c, w, dash = dash)
    }

    fun draw(topic: NcertTopic, p: Float) {
        when (topic) {
            NcertTopic.FREE_FALL -> freeFall(p)
            NcertTopic.PROJECTILE -> projectile(p)
            NcertTopic.KINEMATICS_1D -> kinematics(p)
            NcertTopic.SHM_PENDULUM -> pendulum(p)
            NcertTopic.WORK_ENERGY -> workEnergy(p)
            NcertTopic.CIRCULAR_MOTION -> circular(p)
            NcertTopic.OPTICS_MIRROR -> optics(p, lens = false)
            NcertTopic.OPTICS_LENS -> optics(p, lens = true)
            NcertTopic.VECTORS -> vectors(p)
        }
    }

    // ---------------------------------------------------------------- 1. free fall
    private fun freeFall(p: Float) {
        val m = kin(V, true)
        val g = m["a"] ?: 9.8
        val u = m["u"] ?: 0.0
        val up = u > 0.0
        val gy = 268f; val r = 14f; val top = 62f
        val cx = 300f
        ground(gy)
        val bottom = gy - r
        val hm = m["s"]
        val tTot = if (up) 2 * u / g else m["t"] ?: hm?.let { sqrt(2 * it / g) }
        val y: Float
        val vNow: Double?
        if (up) {
            val tau = p
            y = bottom - (bottom - top) * 4f * tau * (1f - tau)
            vNow = if (numeric) u * (1 - 2 * tau) else null
            // thrower's hand under the ball, pushing only at launch
            line(cx - 40, gy - 2, cx - 40, gy - 22, w = 3f)
            line(cx - 40, gy - 22, cx - 20, bottom - 4, w = 3f)
            ball(cx, y, r)
            if (p < 0.1f) arrow(cx - 70, bottom + 4, cx - 28, bottom - 8, CF, "F (push at t = 0)", lx = -30f, ly = 6f)
        } else {
            val q = p * p
            y = top + (bottom - top) * q
            val vF = m["v"]
            val v0 = abs(u)
            vNow = if (vF != null) v0 + (abs(vF) - v0) * p else null
            // dropper's hand holds the ball until the first moments of the fall
            line(cx + 110, 24f, cx + 24, 40f, w = 3f)
            line(cx + 24, 40f, cx + 10, top - r - 3, w = 3f)
            ball(cx, y, r)
        }
        // mg and g point down along the fall; arrow length shrinks near the floor so it stays above the ground line
        val len = max(18f, min(46f, gy - y - 4f))
        arrow(cx, y, cx, y + len, CF, "mg", ly = -4f, lx = 24f)
        arrow(cx + 38, y, cx + 38, y + len, CA, "g = ${fmt(g)}", lx = 28f)
        val vLen = if (up) 16f + 40f * abs((1 - 2 * p)) else 10f + 76f * p
        val vDown = if (up) (1 - 2 * p) < 0 else true
        val vy2 = if (vDown) y + max(8f, min(vLen, gy - y - 4f)) else y - vLen
        arrow(cx - 38, y, cx - 38, vy2, CV, lab("v", vNow, "m/s"), lx = -34f)
        // height bracket
        val h0 = if (up) bottom else top
        bracket(cx - 130, h0, cx - 130, bottom, lab("h", hm, "m"), lx = -4f)
        if (!up) dashedLevel(cx - 130, top, cx - r - 6)
        val tNow = tTot?.let { it * p }
        text(lab("t", tNow, "s"), 70f, 28f, ink)
        text("a_y = -g (only mg acts)", 470f, 28f, CF, 16f)
    }

    private fun dashedLevel(x1: Float, y: Float, x2: Float) = line(x1, y, x2, y, CD, 1.8f, 0.6f, dash = true)

    // ---------------------------------------------------------------- 2. projectile
    private fun projectile(p: Float) {
        val u = d("u"); val th = d("theta"); val tf = d("T"); val rr = d("R"); val hh = d("H")
        val thd = th ?: 45.0
        val thr = Math.toRadians(thd.coerceIn(15.0, 75.0))
        val rPx = min(400f, (130f * 4f / tan(thr)).toFloat())
        val hPx = min(200f, rPx * tan(thr).toFloat() / 4f * 2f) // vertical exaggeration so arc fills ~2/3 of card
        val x0 = 96f; val baseY = 236f; val gy = 262f
        ground(gy)
        val launch = seg(p, 0f, 0.12f)
        val tau = seg(p, 0.12f, 1f)
        // stick figure: arm extends during the first 12 percent
        val handX = lerp(40f, x0, launch); val handY = lerp(222f, baseY, launch)
        ds.drawCircle(ink, 9f * k, o(58f, 200f), style = Stroke(2.8f * k))
        line(58f, 209f, 58f, 240f, w = 3f)
        line(58f, 240f, 48f, gy, w = 3f); line(58f, 240f, 68f, gy, w = 3f)
        line(58f, 216f, 44f, 232f, w = 3f)
        line(58f, 216f, handX, handY, w = 3f)
        // level, dotted arc, brackets
        line(x0, baseY, x0 + rPx, baseY, CD, 1.8f, 0.55f, dash = true)
        var prev = x0 to baseY
        for (i in 1..40) {
            val t = i / 40f
            val pt = (x0 + rPx * t) to (baseY - 4f * hPx * t * (1f - t))
            if (i % 2 == 0) line(prev.first, prev.second, pt.first, pt.second, ink, 2.4f, 0.55f)
            prev = pt
        }
        val bx = x0 + rPx * tau
        val by = baseY - 4f * hPx * tau * (1f - tau)
        val uL = 64f
        val ux = uL * cos(thr).toFloat(); val uy = uL * sin(thr).toFloat()
        if (p >= 0.12f) {
            arrow(x0, baseY, x0 + ux, baseY - uy, CV, lab("u", u, "m/s"), lx = 8f, ly = -4f)
            arrow(x0, baseY, x0 + ux, baseY, CV, lab("u_x = u cosθ", u?.let { it * cos(Math.toRadians(thd)) }), 2.2f, dash = true, ly = 20f)
            arrow(x0, baseY, x0, baseY - uy, CV, lab("u_y = u sinθ", u?.let { it * sin(Math.toRadians(thd)) }), 2.2f, dash = true, lx = -52f)
            arc(x0, baseY, 30f, -Math.toDegrees(thr).toFloat(), Math.toDegrees(thr).toFloat(), CV, 2.2f)
            text(lab("θ", th, "°"), x0 + 52f, baseY - 12f, CV)
        } else {
            arrow(handX - 44, handY + 6, handX - 4, handY + 1, CF, "F (hand push)", ly = 6f)
        }
        ball(if (p < 0.12f) handX else bx, if (p < 0.12f) handY else by, 8f)
        if (p >= 0.12f) {
            val vx = u?.let { it * cos(Math.toRadians(thd)) }
            val vy = u?.let { it * sin(Math.toRadians(thd)) * (1 - 2 * tau) }
            arrow(bx, by, bx + 46f, by, CV, lab("v_x", vx), 2.8f)
            val vyLen = 46f * (1 - 2 * tau) * sin(thr).toFloat() / 0.9f
            arrow(bx, by, bx, by - vyLen, CV, lab("v_y", vy), 2.8f)
            arrow(bx, by, bx, by + 38f, CF, "mg (F_net)", 3f, lx = 36f)
        }
        if (tau >= 0.5f) {
            val ax = x0 + rPx / 2f
            bracket(ax, baseY, ax, baseY - hPx, lab("H", hh, "m"), lx = 34f)
        }
        if (tau > 0f) bracket(x0, 280f, bx, 280f, if (tau >= 0.99f) lab("R", rr, "m") else "R", ly = 0f)
        val tNow = tf?.let { it * tau }
        text(if (tau >= 0.99f) lab("T (flight)", tf, "s") else lab("t", tNow, "s"), 500f, 28f, ink)
        text("In flight only mg acts: a_y = -g", 440f, 52f, CF, 16f)
    }

    // ---------------------------------------------------------------- 3. kinematics 1D
    private fun kinematics(p: Float) {
        val m = kin(V, false)
        val uu = m["u"] ?: 0.0
        val aa = m["a"] ?: if (numeric) 0.0 else 1.5
        val vEnd = m["v"]
        var tt = m["t"] ?: 2.0
        if (tt <= 0.0) tt = 2.0
        if (aa < 0 && uu > 0) tt = min(tt, -uu / aa)
        val tNow = tt * p
        val dist = uu * tNow + 0.5 * aa * tNow * tNow
        val dTot = uu * tt + 0.5 * aa * tt * tt
        val f = if (abs(dTot) < 1e-6) p else (dist / dTot).toFloat().coerceIn(0f, 1f)
        val x0 = 70f; val ty = 242f
        val x = x0 + 330f * f
        line(30f, ty, 570f, ty, w = 3f)
        line(x0, ty - 70f, x0, ty + 18f, CD, 1.8f, 0.6f, dash = true)
        // car: body, cabin, wheels
        ds.drawRoundRect(LabColors.Yellow, o(x, 206f), Size(72f * k, 26f * k), CornerRadius(5f * k))
        ds.drawRoundRect(ink, o(x, 206f), Size(72f * k, 26f * k), CornerRadius(5f * k), Stroke(2.6f * k))
        poly(listOf((x + 14) to 206f, (x + 22) to 190f, (x + 50) to 190f, (x + 60) to 206f))
        ball(x + 16, 236f, 7f, LabColors.Paper); ball(x + 56, 236f, 7f, LabColors.Paper)
        val cx = x + 36f
        val vNow = uu + aa * tNow
        val vMax = max(max(abs(uu), abs(vEnd ?: 0.0)), 0.1)
        val vLen = (14.0 + 76.0 * abs(vNow) / vMax).toFloat()
        // ghost u at the start
        val uLen = if (numeric) (14.0 + 76.0 * abs(uu) / vMax).toFloat() else 70f
        if (uu != 0.0 || !numeric) arrow(x0, 130f, x0 + uLen, 130f, CV, lab("u", m["u"], "m/s"), 2.4f, ly = 2f)
        arrow(cx, 168f, cx + vLen, 168f, CV, lab("v", if (numeric) vNow else null, "m/s"))
        val dirA = if (aa >= 0) 1f else -1f
        val aLen = if (numeric) (20f + 36f * min(1.0, abs(aa) / 10.0).toFloat()) else 52f
        arrow(cx, 144f, cx + dirA * aLen, 144f, CA, lab("a", m["a"], "m/s²"))
        // net force only here: it is a real push/brake on the car
        val fx = if (dirA > 0) x + 74f else x - 2f
        arrow(fx, 219f, fx + dirA * 54f, 219f, CF, "F_net = ma")
        bracket(x0, 266f, x, 266f, lab("s", if (numeric) dist else null, "m"))
        text(lab("t", if (numeric) tNow else null, "s"), 520f, 28f, ink)
        text(if (aa < 0) "braking: a opposes v" else "speeding up: a along v", 230f, 28f, CA, 16f)
    }

    // ---------------------------------------------------------------- 4. pendulum
    private fun pendulum(p: Float) {
        val th0d = (d("theta0") ?: 28.0).coerceIn(8.0, 60.0)
        val th0 = Math.toRadians(th0d)
        val th = th0 * cos(2 * PI * 0.85 * p)
        val thd = -(th0 * 2 * PI * 0.85 * sin(2 * PI * 0.85 * p)) // rate sign only
        val px = 300f; val py = 40f; val len = 190f; val m = 58f
        line(220f, py - 6f, 380f, py - 6f, w = 3.4f)
        for (i in 0..7) line(228f + i * 20f, py - 6f, 218f + i * 20f, py - 16f, a = 0.55f, w = 2f)
        line(px, py, px, py + len + 24f, ink, 1.8f, 0.5f, dash = true)
        arc(px, py, len, (90 - th0d).toFloat(), (2 * th0d).toFloat(), ink.copy(alpha = 0.5f), 1.8f, dash = true)
        val bx = px + len * sin(th).toFloat(); val by = py + len * cos(th).toFloat()
        line(px, py, bx, by, w = 3f)
        dot(px, py, 4f)
        // angle at the pivot
        val thDeg = Math.toDegrees(th).toFloat()
        arc(px, py, 46f, min(90f, 90f - thDeg), abs(thDeg), CD, 2.4f)
        text(lab("θ", if (d("theta0") != null) abs(Math.toDegrees(th)) else null, "°"), px + sign(thDeg) * 22f + 8f, py + 66f, CD)
        val mx = (px + bx) / 2f; val my = (py + by) / 2f
        text(lab("L", d("L"), "m"), mx - 34f * (if (thDeg >= 0) 1f else -1f) - 4f, my, CD)
        // forces on the bob
        val cs = cos(th).toFloat(); val sn = sin(th).toFloat()
        val sg = if (th >= 0) 1f else -1f
        val rx = sn; val ry = cs                        // outward along the string
        val tx = -sg * cs; val ty = sg * sn              // restoring tangent (toward the centre line)
        val cth0 = cos(th0).toFloat()
        val tension = m * (3f * cs - 2f * cth0)
        arrow(bx, by, bx, by + m, CF, "mg", 3.2f, lx = 18f)
        arrow(bx, by, bx + rx * m * cs, by + ry * m * cs, CF, "mg cosθ", 2.2f, dash = true, lx = 8f, ly = 4f)
        arrow(bx, by, bx + tx * m * abs(sn), by + ty * m * abs(sn), CF, "mg sinθ", 2.4f, dash = true, ly = 8f)
        arrow(bx, by, bx - rx * tension, by - ry * tension, CF, "T (tension)", 3f, lx = -26f)
        val sp = sqrt(max(0.0, (cos(th) - cos(th0)))) / sqrt(max(1e-6, 1 - cos(th0)))
        if (sp > 0.05) {
            val dirV = if (thd >= 0) 1f else -1f
            val vl = (14.0 + 44.0 * sp).toFloat()
            val ox2 = bx - rx * 22f; val oy2 = by - ry * 22f
            arrow(ox2, oy2, ox2 + dirV * cs * vl, oy2 - dirV * sn * vl, CV, "v", 2.8f)
        }
        ball(bx, by, 12f)
        text(lab("T period", d("T"), "s"), 90f, 28f, ink)
        text("Net: mg sinθ restores, T balances mg cosθ", 440f, 288f, CF, 13f)
    }

    // ---------------------------------------------------------------- 5. work, energy, power
    private fun workEnergy(p: Float) {
        val fall = d("h") != null && !(d("F") != null && d("d") != null)
        val q = p * p
        val mgh = d("m")?.let { mm -> d("h")?.let { mm * 9.8 * it } }
        val fd = d("F")?.let { ff -> d("d")?.let { ff * it } }
        val e = if (fall) (d("PE") ?: d("KE") ?: mgh) else (d("W") ?: d("KE") ?: fd)
        if (fall) {
            val gy = 268f; val s = 36f; val top = 50f
            ground(gy)
            val y = top + (gy - s - top) * q
            ds.drawRect(LabColors.Yellow, o(150f, y), Size(s * k, s * k))
            ds.drawRect(ink, o(150f, y), Size(s * k, s * k), style = Stroke(2.6f * k))
            text("m", 168f, y + s / 2f, ink, 15f, pill = false)
            arrow(168f, y + s, 168f, min(gy - 2f, y + s + 44f), CF, "mg", lx = 22f)
            arrow(128f, y + s / 2f, 128f, y + s / 2f + 14f + 40f * p, CV, "v", lx = -16f)
            bracket(96f, top, 96f, gy, lab("h", d("h"), "m"), lx = -10f)
        } else {
            val ty = 232f
            line(30f, ty, 410f, ty, w = 3f)
            val x = 100f + 220f * q
            ds.drawRect(LabColors.Yellow, o(x, ty - 40f), Size(60f * k, 40f * k))
            ds.drawRect(ink, o(x, ty - 40f), Size(60f * k, 40f * k), style = Stroke(2.6f * k))
            arrow(x - 64f, ty - 20f, x - 2f, ty - 20f, CF, lab("F", d("F"), "N"), ly = -22f)
            arrow(x + 30f, ty - 56f, x + 30f + 14f + 50f * p, ty - 56f, CV, "v", ly = -6f)
            bracket(100f, 262f, x, 262f, lab("s", d("d"), "m"))
        }
        // KE / PE gauge
        val keF = q; val peF = if (fall) 1f - q else 0f
        val base = 250f; val hMax = 150f
        for ((bx, f, col, name, v) in listOf(
            Quint(448f, keF, LabColors.Teal, "KE", e?.let { it * keF }),
            Quint(522f, peF, LabColors.Yellow, "PE", e?.let { it * peF }),
        )) {
            ds.drawRect(ink.copy(alpha = 0.35f), o(bx, base - hMax), Size(48f * k, hMax * k), style = Stroke(1.8f * k))
            ds.drawRect(col, o(bx, base - hMax * f), Size(48f * k, hMax * f * k))
            ds.drawRect(ink, o(bx, base - hMax * f), Size(48f * k, hMax * f * k), style = Stroke(2.4f * k))
            text(name, bx + 24f, base + 16f, ink)
            if (numeric && v != null) text("${fmt(v)} J", bx + 24f, base - hMax - 12f, ink, 16f)
        }
        text(lab("E", e, "J"), 500f, 28f, ink)
        val w = d("W") ?: fd
        val pw = d("P") ?: if (w != null && d("t") != null) w / d("t")!! else null
        if (!fall) text(lab("W = F s", w, "J"), 90f, 28f, ink)
        text(lab("P = W/t", pw, "W"), 300f, 28f, ink)
    }

    private data class Quint(val x: Float, val f: Float, val c: Color, val n: String, val v: Double?)

    // ---------------------------------------------------------------- 6. circular motion
    private fun circular(p: Float) {
        val cx = 220f; val cy = 154f; val r = 96f
        val phi = 2.0 * PI * 1.25 * p
        val bx = cx + r * cos(phi).toFloat(); val by = cy - r * sin(phi).toFloat()
        val tx = -sin(phi).toFloat(); val ty = -cos(phi).toFloat()          // tangent (counter-clockwise)
        val ix = -cos(phi).toFloat(); val iy = sin(phi).toFloat()           // inward
        arc(cx, cy, r, 0f, 360f, ink.copy(alpha = 0.5f), 2f, dash = true)
        dot(cx, cy, 4f)
        line(cx, cy, bx, by, CD, 2.6f)
        text(lab("r", d("r"), "m"), cx + (bx - cx) * 0.45f + ty * -16f, cy + (by - cy) * 0.45f + tx * 16f, CD)
        // omega: curved arrow around the centre
        arc(cx, cy, 24f, -20f, 280f, CV, 2.4f)
        arrow(cx + 24f * cos(Math.toRadians(260.0)).toFloat(), cy + 24f * sin(Math.toRadians(260.0)).toFloat(), cx + 24f * cos(Math.toRadians(270.0)).toFloat() + 6f, cy + 24f * sin(Math.toRadians(270.0)).toFloat() - 1f, CV, null, 2.4f)
        text(lab("ω", d("omega"), "rad/s"), cx, cy + 40f, CV)
        // velocity tangent, then the two inward arrows side by side
        arrow(bx, by, bx + tx * 62f, by + ty * 62f, CV, lab("v", d("v"), "m/s"))
        arrow(bx + tx * 8f, by + ty * 8f, bx + tx * 8f + ix * 50f, by + ty * 8f + iy * 50f, CA, lab("a_c", d("ac"), "m/s²"), lx = -8f)
        arrow(bx - tx * 8f, by - ty * 8f, bx - tx * 8f + ix * 74f, by - ty * 8f + iy * 74f, CF, lab("F_c", d("Fc"), "N"), lx = 8f)
        ball(bx, by, 10f)
        text("F_c = mv²/r", 480f, 90f, CF)
        text("a_c = v²/r", 480f, 122f, CA)
        text("v = ωr", 480f, 154f, CV)
        if (d("T") != null || !numeric) text(lab("T", d("T"), "s"), 480f, 186f, ink)
        if (d("m") != null) text(lab("m", d("m"), "kg"), 480f, 218f, ink)
    }

    // ---------------------------------------------------------------- 7 & 8. mirrors and lenses
    private fun optics(p: Float, lens: Boolean) {
        val u0 = d("u"); val f0 = d("f")
        val f = f0 ?: if (lens) 15.0 else -10.0
        val u = (u0 ?: -30.0).let { if (it > 0) -it else it }
        val v = d("v") ?: run {
            val den = if (lens) 1 / f + 1 / u else 1 / f - 1 / u
            if (abs(den) < 1e-9) 1e6 else 1 / den
        }
        val mag = d("m") ?: if (lens) v / u else -v / u
        val axis = 150f
        val pole = if (lens) 300f else 470f
        // scale: farthest left and right extents have to fit
        val leftN = maxOf(abs(u), if (v < 0) abs(v) else 0.0, if (!lens) 2 * abs(f) else abs(f))
        val rightN = maxOf(if (v > 0) v else 0.0, if (lens) abs(f) else 0.0)
        val room = if (lens) 250f else 400f
        val rroom = if (lens) 250f else 80f
        val sc = min(room / leftN, if (rightN > 0) rroom / rightN else Double.MAX_VALUE).toFloat()
        val xo = pole + (u * sc).toFloat()
        val xi = pole + (v * sc).toFloat()
        val ho = 54f
        val hi = (mag * ho).toFloat().coerceIn(-100f, 100f)
        line(24f, axis, 576f, axis, ink, 2f, 0.7f)
        // mirror or lens body
        if (lens) {
            val conv = f > 0
            val path = Path()
            if (conv) {
                path.moveTo(ox + pole * k, oy + 56f * k)
                path.quadraticBezierTo(ox + (pole + 26f) * k, oy + axis * k, ox + pole * k, oy + 244f * k)
                path.quadraticBezierTo(ox + (pole - 26f) * k, oy + axis * k, ox + pole * k, oy + 56f * k)
            } else {
                path.moveTo(ox + (pole - 16f) * k, oy + 56f * k); path.lineTo(ox + (pole + 16f) * k, oy + 56f * k)
                path.quadraticBezierTo(ox + (pole + 2f) * k, oy + axis * k, ox + (pole + 16f) * k, oy + 244f * k)
                path.lineTo(ox + (pole - 16f) * k, oy + 244f * k)
                path.quadraticBezierTo(ox + (pole - 2f) * k, oy + axis * k, ox + (pole - 16f) * k, oy + 56f * k)
            }
            ds.drawPath(path, LabColors.Teal.copy(alpha = 0.35f))
            ds.drawPath(path, ink, style = Stroke(2.8f * k))
        } else {
            val bow = if (f < 0) 16f else -16f   // concave: the pole is the rightmost point of the arc
            val path = Path().apply {
                moveTo(ox + (pole - bow) * k, oy + 56f * k)
                quadraticBezierTo(ox + (pole + bow) * k, oy + axis * k, ox + (pole - bow) * k, oy + 244f * k)
            }
            ds.drawPath(path, ink, style = Stroke(3.6f * k, cap = StrokeCap.Round))
            for (i in 0..8) {
                val yy = 62f + i * 22.5f
                val t = (yy - 56f) / 188f
                val xx = pole - bow + 2f * bow * 2f * t * (1f - t)
                line(xx, yy, xx + 9f, yy + 9f, a = 0.55f, w = 2f)
            }
        }
        // pole, focus, centre ticks
        fun tick(x: Float, name: String) { line(x, axis - 6f, x, axis + 6f, w = 2.4f); text(name, x, axis + 20f, ink, 15f) }
        tick(pole, if (lens) "O" else "P")
        if (lens) { tick(pole + (f * sc).toFloat(), "F₂"); tick(pole - (f * sc).toFloat(), "F₁") }
        else { tick(pole + (f * sc).toFloat(), "F"); tick(pole + (2 * f * sc).toFloat(), "C") }
        // object arrow
        val a1 = seg(p, 0f, 0.15f)
        if (a1 > 0f) arrow(xo, axis, xo, axis - ho * a1, ink, if (a1 > 0.99f) "object" else null, 3.6f, ly = -2f)
        val tipX = xo; val tipY = axis - ho
        val hitY = tipY
        val imgTipY = axis - hi
        val real = if (lens) v > 0 else v < 0
        val s1 = seg(p, 0.15f, 0.45f)    // incident rays
        val s2 = seg(p, 0.45f, 0.80f)    // refracted / reflected rays
        val s3 = seg(p, 0.80f, 1f)       // image arrow
        // ray 1: parallel, then through the focus
        grow(tipX, tipY, pole, hitY, s1, CD, 2.6f)
        // ray 2: through the pole or the lens centre
        grow(tipX, tipY, pole, axis, s1, CD, 2.6f)
        val ix = xi; val iy = imgTipY
        if (real) {
            grow(pole, hitY, ix, iy, s2, CD, 2.6f)
            if (lens) grow(pole, axis, ix, iy, s2, CD, 2.6f) else grow(pole, axis, ix, iy, s2, CD, 2.6f)
        } else {
            // virtual: rays diverge and only their back-extensions meet at the image
            val dir1 = unit(pole - ix, hitY - iy); val dir2 = unit(pole - ix, axis - iy)
            val l = 150f
            grow(pole, hitY, pole + dir1.first * l, hitY + dir1.second * l, s2, CD, 2.6f)
            grow(pole, axis, pole + dir2.first * l, axis + dir2.second * l, s2, CD, 2.6f)
            grow(pole, hitY, ix, iy, s2, CD, 1.8f, dash = true)
            grow(pole, axis, ix, iy, s2, CD, 1.8f, dash = true)
        }
        // image arrow: solid when real, dashed when virtual
        if (s3 > 0f) {
            arrow(xi, axis, xi, axis - hi * s3, ink, if (s3 > 0.99f) (if (real) "image (real)" else "image (virtual)") else null, 3.6f, dash = !real, ly = if (hi < 0) 6f else -2f)
        }
        // dimensions: u, v, f
        bracket(xo, 268f, pole, 268f, lab("u", u0, ""), ly = 0f)
        bracket(pole, 286f, xi, 286f, lab("v", d("v") ?: if (numeric) v else null, ""))
        bracket(pole, 250f, pole + (f * sc).toFloat(), 250f, lab("f", f0, ""), ly = 0f)
        text(lab("m", if (numeric) mag else null), 80f, 28f, ink)
        text(if (real) "real, ${if (mag < 0) "inverted" else "erect"}" else "virtual, erect", 230f, 28f, CD, 16f)
        text(if (lens) "1/v - 1/u = 1/f" else "1/v + 1/u = 1/f", 470f, 28f, CD, 16f)
    }

    private fun unit(x: Float, y: Float): Pair<Float, Float> { val l = max(1e-3f, hypot(x, y)); return x / l to y / l }

    // ---------------------------------------------------------------- 9. vectors
    private fun vectors(p: Float) {
        val a = d("A") ?: 3.0; val b = d("B") ?: 2.0; val ang = d("angle") ?: 60.0
        val c = cos(Math.toRadians(ang)); val s = sin(Math.toRadians(ang))
        val bxv = b * c; val byv = b * s
        val rx = a + bxv; val ry = byv
        val minx = min(0.0, min(bxv, rx)); val maxx = max(a, max(bxv, rx)); val miny = min(0.0, ry); val maxy = max(0.0, max(byv, ry))
        val sc = min(380.0 / max(maxx - minx, 1e-3), 170.0 / max(maxy - miny, 1e-3)).toFloat()
        val ox0 = (60f - minx.toFloat() * sc) + (380f - (maxx - minx).toFloat() * sc) / 2f
        val oy0 = 252f + miny.toFloat() * sc
        fun px(x: Double) = ox0 + x.toFloat() * sc
        fun py(y: Double) = oy0 - y.toFloat() * sc
        // axes
        arrow(30f, oy0, 450f, oy0, ink, "x", 2.2f, ly = -6f)
        arrow(ox0, 276f, ox0, 28f, ink, "y", 2.2f, lx = 12f)
        val sA = seg(p, 0f, 0.3f); val sB = seg(p, 0.3f, 0.6f); val sP = seg(p, 0.6f, 0.8f); val sR = seg(p, 0.8f, 1f)
        if (sA > 0f) arrow(px(0.0), py(0.0), px(a * sA), py(0.0), CV, if (sA > 0.99f) lab("A", d("A")) else null, 3.6f, ly = 12f)
        if (sB > 0f) arrow(px(0.0), py(0.0), px(bxv * sB), py(byv * sB), CV, if (sB > 0.99f) lab("B", d("B")) else null, 3.6f)
        if (sP > 0f) {
            // parallelogram: B from the tip of A, A from the tip of B
            arrow(px(a), py(0.0), px(a + bxv * sP), py(byv * sP), CV, null, 2f, dash = true)
            arrow(px(bxv), py(byv), px(bxv + a * sP), py(byv), CV, null, 2f, dash = true)
        }
        if (sB > 0.99f) {
            arc(px(0.0), py(0.0), 34f, -Math.toDegrees(Math.toRadians(ang)).toFloat(), ang.toFloat(), CD, 2.4f)
            text(lab("θ", d("angle"), "°"), px(0.0) + 54f * cos(Math.toRadians(ang / 2)).toFloat() + 14f, py(0.0) - 54f * sin(Math.toRadians(ang / 2)).toFloat() - 4f, CD)
        }
        if (sR > 0f) {
            val ex = px(rx * sR); val ey = py(ry * sR)
            line(px(0.0), py(0.0), ex, ey, LabColors.Yellow, 9f)
            arrow(px(0.0), py(0.0), ex, ey, ink, if (sR > 0.99f) lab("R", d("R")) else null, 4.6f, lx = 4f, ly = -8f)
            // faint components of R
            line(px(rx * sR), py(0.0), px(rx * sR), py(ry * sR), CD, 1.8f, 0.6f, dash = true)
            line(px(0.0), py(ry * sR), px(rx * sR), py(ry * sR), CD, 1.8f, 0.6f, dash = true)
            if (sR > 0.99f) {
                val alpha = Math.toDegrees(atan2(ry, rx))
                arc(px(0.0), py(0.0), 62f, -alpha.toFloat(), alpha.toFloat(), CD, 2.4f)
                text(lab("α", d("alpha"), "°"), px(0.0) + 92f, py(0.0) - 12f, CD)
                text("R_x", px(rx), py(0.0) + 18f, CD, 16f)
                text("R_y", px(0.0) - 24f, py(ry), CD, 16f)
            }
        }
        text("R² = A² + B² + 2AB cosθ", 480f, 60f, ink, 16f)
        text("tan α = B sinθ / (A + B cosθ)", 480f, 86f, ink, 13f)
    }
}
