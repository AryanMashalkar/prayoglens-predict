package com.prayoglens.predict.vision

/**
 * Coordinate helpers between the three spaces a live run touches:
 * - buffer: the camera frame as delivered (sensor orientation);
 * - upright: the frame rotated by CameraX `rotationDegrees` so +y is the screen's down;
 * - view: the full-screen preview, which shows the upright frame scaled with FILL_CENTER.
 */
object FrameGeometry {

    /** Size of the upright frame. */
    fun uprightSize(bufW: Int, bufH: Int, rotationDegrees: Int): Pair<Int, Int> =
        if (normalize(rotationDegrees) % 180 == 90) bufH to bufW else bufW to bufH

    /** Maps a buffer point to upright coordinates (continuous pixels, rotation clockwise). */
    fun toUpright(x: Double, y: Double, bufW: Int, bufH: Int, rotationDegrees: Int): Pair<Double, Double> =
        when (normalize(rotationDegrees)) {
            0 -> x to y
            90 -> (bufH - y) to x
            180 -> (bufW - x) to (bufH - y)
            270 -> y to (bufW - x)
            else -> throw IllegalArgumentException("rotation must be a multiple of 90, was $rotationDegrees")
        }

    private fun normalize(r: Int): Int = ((r % 360) + 360) % 360

    /** FILL_CENTER mapping between an upright image and the view that shows it. */
    class PreviewMapping(val viewW: Float, val viewH: Float, val imageW: Int, val imageH: Int) {
        val scale: Float = maxOf(viewW / imageW, viewH / imageH)
        private val offX = (viewW - imageW * scale) / 2f
        private val offY = (viewH - imageH * scale) / 2f

        fun toView(x: Double, y: Double): Pair<Float, Float> = (x.toFloat() * scale + offX) to (y.toFloat() * scale + offY)

        fun toImage(vx: Float, vy: Float): Pair<Double, Double> =
            ((vx - offX) / scale).toDouble() to ((vy - offY) / scale).toDouble()
    }

    /** Centre and size (view px) of the on-screen target guide: ID badge 85.6:54, or a circle for the 40 mm ball. */
    class Guide(val cx: Float, val cy: Float, val w: Float, val h: Float, val circle: Boolean) {
        /** Image pixels per metre if the real object fills the guide exactly. */
        fun pxPerMeter(viewScale: Float): Double =
            (w / viewScale).toDouble() / (if (circle) BALL_M else BADGE_LONG_M)
    }

    fun guide(viewW: Float, viewH: Float, ball: Boolean): Guide {
        val cx = viewW / 2f
        val cy = viewH * 0.38f // clear of the header above and the card below
        return if (ball) (viewW * 0.30f).let { Guide(cx, cy, it, it, true) }
        else (viewW * 0.60f).let { Guide(cx, cy, it, it * 54f / 85.6f, false) }
    }

    private const val BALL_M = 0.040
    private const val BADGE_LONG_M = 0.0856
}
