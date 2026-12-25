// DeadEye — AimService.kt
package com.deadeye

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.os.Handler
import android.os.Looper
import android.view.accessibility.AccessibilityEvent
import kotlin.math.sqrt
import kotlin.random.Random

class AimService : AccessibilityService() {

    private val handler = Handler(Looper.getMainLooper())
    private var lastAimTime = 0L
    private var lastTriggerTime = 0L

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}
    override fun onInterrupt() {}

    override fun onServiceConnected() {
        super.onServiceConnected()
        Config.load(applicationContext)
        handler.post(aimLoop)
    }

    private val aimLoop = object : Runnable {
        override fun run() {
            val p = Config.active

            if (p.aimEnabled && VisionDetector.hasTarget) {
                val cx = VisionDetector.lastTargetX
                val cy = VisionDetector.lastTargetY
                val screenW = resources.displayMetrics.widthPixels.toFloat()
                val screenH = resources.displayMetrics.heightPixels.toFloat()
                val dx = cx - screenW / 2f
                val dy = cy - screenH / 2f
                val dist = sqrt(dx * dx + dy * dy)

                val now = System.currentTimeMillis()

                if (dist <= p.fovRadius && now - lastAimTime >= 60L) {
                    lastAimTime = now
                    dispatchAim(cx, cy, p)
                }

                if (p.triggerEnabled && dist <= p.fovRadius && now - lastTriggerTime >= 300L) {
                    lastTriggerTime = now
                    dispatchTrigger(cx, cy)
                }
            }
            handler.postDelayed(this, 16L)
        }
    }

    private fun dispatchAim(targetX: Float, targetY: Float, p: Profile) {
        val j = p.jitterPx
        val jx = Random.nextFloat() * j * 2f - j
        val jy = Random.nextFloat() * j * 2f - j

        val path = Path().apply {
            moveTo(targetX, targetY)
            lineTo(targetX + jx, targetY + jy)
        }

        val duration = (p.smoothMs * (0.7f + Random.nextFloat() * 0.6f)).toLong().coerceAtLeast(40L)
        val stroke = GestureDescription.StrokeDescription(path, 0, duration)
        dispatchGesture(GestureDescription.Builder().addStroke(stroke).build(), null, null)
    }

    private fun dispatchTrigger(x: Float, y: Float) {
        val path = Path().apply {
            moveTo(x, y)
            lineTo(x + 1f, y + 1f)
        }
        val stroke = GestureDescription.StrokeDescription(path, 0, 45L)
        dispatchGesture(GestureDescription.Builder().addStroke(stroke).build(), null, null)
    }

    override fun onDestroy() {
        handler.removeCallbacks(aimLoop)
        super.onDestroy()
    }
}
