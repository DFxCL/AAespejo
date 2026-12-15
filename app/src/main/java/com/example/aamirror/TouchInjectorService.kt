package com.example.aamirror

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Intent
import android.graphics.Path
import android.graphics.PointF
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.DisplayMetrics
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent

/**
 * Reproduce en el teléfono los toques que se hacen en la pantalla del auto.
 * Solo inyecta gestos y acciones globales (atrás/inicio/recientes); no lee el contenido de la pantalla.
 */
class TouchInjectorService : AccessibilityService() {

    companion object {
        @Volatile var instance: TouchInjectorService? = null
    }

    override fun onServiceConnected() {
        instance = this
    }

    override fun onUnbind(intent: Intent?): Boolean {
        instance = null
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        instance = null
        super.onDestroy()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}
    override fun onInterrupt() {}

    private fun phoneSize(): Pair<Float, Float> {
        val wm = getSystemService(WindowManager::class.java)
        return if (Build.VERSION.SDK_INT >= 30) {
            val b = wm.currentWindowMetrics.bounds
            b.width().toFloat() to b.height().toFloat()
        } else {
            val m = DisplayMetrics()
            @Suppress("DEPRECATION")
            wm.defaultDisplay.getRealMetrics(m)
            m.widthPixels.toFloat() to m.heightPixels.toFloat()
        }
    }

    /**
     * El teléfono se dibuja en la superficie del auto "ajustado" (con barras negras si la proporción
     * no coincide). Aquí se deshace ese escalado para convertir coordenadas del auto a las del teléfono.
     */
    fun carToPhone(cx: Float, cy: Float): PointF? {
        val sw = CaptureService.surfaceWidth.toFloat()
        val sh = CaptureService.surfaceHeight.toFloat()
        if (sw <= 0f || sh <= 0f) return null
        val (pw, ph) = phoneSize()
        val scale = minOf(sw / pw, sh / ph)
        val offX = (sw - pw * scale) / 2f
        val offY = (sh - ph * scale) / 2f
        val x = ((cx - offX) / scale).coerceIn(0f, pw - 1f)
        val y = ((cy - offY) / scale).coerceIn(0f, ph - 1f)
        return PointF(x, y)
    }

    fun gesture(from: PointF, to: PointF, durationMs: Long) {
        val path = Path().apply {
            moveTo(from.x, from.y)
            if (from.x != to.x || from.y != to.y) lineTo(to.x, to.y)
        }
        val g = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0, durationMs.coerceAtLeast(1)))
            .build()
        dispatchGesture(g, null, null)
    }

    fun back() = performGlobalAction(GLOBAL_ACTION_BACK)
    fun home() = performGlobalAction(GLOBAL_ACTION_HOME)
    fun recents() = performGlobalAction(GLOBAL_ACTION_RECENTS)
}

/** Traduce los eventos de la superficie del auto (toque, arrastre, flick) a gestos en el teléfono. */
object CarInput {
    private val handler = Handler(Looper.getMainLooper())
    private var lastX = -1f
    private var lastY = -1f
    private var anchorX = 0f
    private var anchorY = 0f
    private var accX = 0f
    private var accY = 0f
    private var scrolling = false
    private val flush = Runnable { flushScroll(220) }

    fun tap(x: Float, y: Float) {
        lastX = x
        lastY = y
        val s = TouchInjectorService.instance ?: return
        val p = s.carToPhone(x, y) ?: return
        s.gesture(p, p, 50)
    }

    // Convención de GestureDetector: distance = anterior - actual, así que el dedo se movió -distance.
    // Si en tu auto el sentido sale invertido, cambia los dos "-=" por "+=".
    fun scroll(distanceX: Float, distanceY: Float) {
        beginIfNeeded()
        accX -= distanceX
        accY -= distanceY
        handler.removeCallbacks(flush)
        handler.postDelayed(flush, 150)
    }

    fun fling(velocityX: Float, velocityY: Float) {
        handler.removeCallbacks(flush)
        if (!scrolling) {
            beginIfNeeded()
            accX = velocityX * 0.2f
            accY = velocityY * 0.2f
        }
        flushScroll(120)
    }

    private fun beginIfNeeded() {
        if (scrolling) return
        scrolling = true
        anchorX = if (lastX >= 0f) lastX else CaptureService.surfaceWidth / 2f
        anchorY = if (lastY >= 0f) lastY else CaptureService.surfaceHeight / 2f
        accX = 0f
        accY = 0f
    }

    private fun flushScroll(durationMs: Long) {
        if (!scrolling) return
        scrolling = false
        val s = TouchInjectorService.instance
        if (s != null) {
            val from = s.carToPhone(anchorX, anchorY)
            val to = s.carToPhone(anchorX + accX, anchorY + accY)
            if (from != null && to != null) s.gesture(from, to, durationMs)
        }
        lastX = anchorX + accX
        lastY = anchorY + accY
        accX = 0f
        accY = 0f
    }
}
