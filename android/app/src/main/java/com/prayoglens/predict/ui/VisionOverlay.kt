package com.prayoglens.predict.ui

import androidx.compose.foundation.Canvas
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.runtime.Composable
import com.prayoglens.predict.vision.FrameGeometry
import com.prayoglens.predict.vision.LiveVision
import com.prayoglens.vision.TrackSource

/**
 * Draws what the tracker sees on top of the live preview: the tracked object (solid ring when
 * detected, dashed-looking faint ring when bridged by the Kalman filter) and the pendulum pivot.
 * Coordinates are upright image pixels mapped with the preview's FILL_CENTER scaling.
 */
@Composable
fun VisionOverlay(status: LiveVision.Status, modifier: Modifier = Modifier) {
    val description = when {
        status.point == null -> "Looking for the ${if (status.kind == com.prayoglens.vision.TargetKind.BADGE) "badge" else "ball"}"
        status.pointSource == TrackSource.BRIDGED -> "Following through a blurred frame"
        else -> "Tracking"
    }
    Canvas(modifier.semantics { contentDescription = description }) {
        if (status.imageWidthPx <= 0 || status.imageHeightPx <= 0) return@Canvas
        val map = FrameGeometry.PreviewMapping(size.width, size.height, status.imageWidthPx, status.imageHeightPx)
        val unit = 6f * density
        if (status.mode == LiveVision.Mode.CALIBRATING && status.lock == null) {
            val g = FrameGeometry.guide(size.width, size.height, status.kind == com.prayoglens.vision.TargetKind.BALL)
            val dash = Stroke(width = 2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f * density, 10f * density)))
            val c = Color.White.copy(alpha = 0.85f)
            if (g.circle) drawCircle(c, radius = g.w / 2f, center = Offset(g.cx, g.cy), style = dash)
            else drawRoundRect(c, topLeft = Offset(g.cx - g.w / 2f, g.cy - g.h / 2f), size = Size(g.w, g.h), cornerRadius = androidx.compose.ui.geometry.CornerRadius(8.dp.toPx()), style = dash)
        }
        status.pivot?.let { p ->
            val (x, y) = map.toView(p.x.toDouble(), p.y.toDouble())
            drawLine(LabColors.Prediction, Offset(x - 2 * unit, y), Offset(x + 2 * unit, y), strokeWidth = unit / 3)
            drawLine(LabColors.Prediction, Offset(x, y - 2 * unit), Offset(x, y + 2 * unit), strokeWidth = unit / 3)
        }
        // Low-confidence fallback blobs (status-bar icons, screen edges) must never draw a reticle.
        val confident = status.pointScore >= 0.4f ||
            (status.pointSource == TrackSource.BRIDGED && status.mode != LiveVision.Mode.CALIBRATING)
        status.point?.takeIf { confident }?.let { p ->
            val (x, y) = map.toView(p.x.toDouble(), p.y.toDouble())
            if (x < size.width * 0.06f || x > size.width * 0.94f || y < size.height * 0.06f || y > size.height * 0.94f) return@let
            val bridged = status.pointSource == TrackSource.BRIDGED
            val color = if (bridged) LabColors.Measured.copy(alpha = 0.45f) else LabColors.Measured
            drawCircle(color, radius = 3 * unit, center = Offset(x, y), style = Stroke(width = unit / 2))
            drawCircle(color, radius = unit / 2, center = Offset(x, y))
            status.pivot?.let { pv ->
                val (px, py) = map.toView(pv.x.toDouble(), pv.y.toDouble())
                drawLine(LabColors.Prediction.copy(alpha = 0.6f), Offset(px, py), Offset(x, y), strokeWidth = unit / 4)
            }
        }
    }
}
