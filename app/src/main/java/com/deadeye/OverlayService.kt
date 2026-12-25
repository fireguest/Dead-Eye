// DeadEye — OverlayService.kt
package com.deadeye

import android.app.Service
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PixelFormat
import android.view.View
import android.view.WindowManager
import org.opencv.core.MatOfPoint
import org.opencv.imgproc.Imgproc

object OverlayService {
    private var boxView: BoxView? = null

    fun updateBox(contour: MatOfPoint, frameW: Int, frameH: Int) {
        boxView?.setContour(contour, frameW, frameH)
    }

    fun clearBox() {
        boxView?.clear()
    }

    fun attach(service: Service) {
        if (boxView != null) return
        val wm = service.getSystemService(Service.WINDOW_SERVICE) as WindowManager
        val view = BoxView(service)
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        )
        wm.addView(view, params)
        boxView = view
    }

    fun detach(service: Service) {
        boxView?.let {
            val wm = service.getSystemService(Service.WINDOW_SERVICE) as WindowManager
            wm.removeView(it)
        }
        boxView = null
    }
}

class BoxView(context: Context) : View(context) {
    private var rect: android.graphics.RectF? = null

    private val boxPaint = Paint().apply {
        color = Color.parseColor("#D32F2F")
        style = Paint.Style.STROKE
        strokeWidth = 4f
        isAntiAlias = true
    }

    private val glowPaint = Paint().apply {
        color = Color.parseColor("#FF5252")
        style = Paint.Style.STROKE
        strokeWidth = 2f
        alpha = 120
        isAntiAlias = true
    }

    fun setContour(contour: MatOfPoint, frameW: Int, frameH: Int) {
        val r = Imgproc.boundingRect(contour)
        val scaleX = width.toFloat() / frameW
        val scaleY = height.toFloat() / frameH
        rect = android.graphics.RectF(
            r.x * scaleX, r.y * scaleY,
            (r.x + r.width) * scaleX, (r.y + r.height) * scaleY
        )
        invalidate()
    }

    fun clear() {
        rect = null
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        rect?.let {
            canvas.drawRect(it, boxPaint)
            val expanded = android.graphics.RectF(it.left - 4f, it.top - 4f, it.right + 4f, it.bottom + 4f)
            canvas.drawRect(expanded, glowPaint)
        }
    }
}
