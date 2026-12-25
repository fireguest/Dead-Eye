// DeadEye — VisionDetector.kt
package com.deadeye

import android.media.Image
import org.opencv.android.OpenCVLoader
import org.opencv.core.*
import org.opencv.imgproc.Imgproc
import java.nio.ByteBuffer

object VisionDetector {

    // Vermelho puro/saturado (contorno do inimigo), descarta laranja/marrom do mapa.
    private val RED_LO_1 = Scalar(0.0, 180.0, 180.0)
    private val RED_HI_1 = Scalar(8.0, 255.0, 255.0)
    private val RED_LO_2 = Scalar(172.0, 180.0, 180.0)
    private val RED_HI_2 = Scalar(180.0, 255.0, 255.0)

    private const val MIN_AREA = 200.0
    private const val MAX_AREA = 120000.0
    private const val MIN_ASPECT = 0.25
    private const val MAX_ASPECT = 4.0

    // Exige 3 frames seguidos detectando o mesmo alvo antes de confirmar.
    private const val REQUIRED_FRAMES = 3
    private var confirmFrames = 0

    private var initialized = false
    private var frameCount = 0

    @Volatile var lastTargetX: Float = -1f
    @Volatile var lastTargetY: Float = -1f
    @Volatile var hasTarget: Boolean = false

    fun init() {
        if (!initialized) {
            OpenCVLoader.initDebug()
            initialized = true
        }
    }

    fun onFrame(image: Image, width: Int, height: Int) {
        if (!initialized) init()

        frameCount++
        if (frameCount % 2 != 0) return

        val plane = image.planes[0]
        val buffer: ByteBuffer = plane.buffer
        val expected = width * height * 4
        val bytes = ByteArray(minOf(buffer.remaining(), expected))
        buffer.get(bytes)

        val mat = Mat(height, width, CvType.CV_8UC4)
        val rgb = Mat()
        val hsv = Mat()
        val mask1 = Mat()
        val mask2 = Mat()
        val mask = Mat()
        val hierarchy = Mat()
        val contours = ArrayList<MatOfPoint>()

        try {
            mat.put(0, 0, bytes)
            Imgproc.cvtColor(mat, rgb, Imgproc.COLOR_RGBA2RGB)
            Imgproc.cvtColor(rgb, hsv, Imgproc.COLOR_RGB2HSV)

            Core.inRange(hsv, RED_LO_1, RED_HI_1, mask1)
            Core.inRange(hsv, RED_LO_2, RED_HI_2, mask2)
            Core.bitwise_or(mask1, mask2, mask)

            val kernel = Imgproc.getStructuringElement(Imgproc.MORPH_RECT, Size(5.0, 5.0))
            Imgproc.morphologyEx(mask, mask, Imgproc.MORPH_CLOSE, kernel)
            Imgproc.morphologyEx(mask, mask, Imgproc.MORPH_OPEN, kernel)

            Imgproc.findContours(
                mask, contours, hierarchy,
                Imgproc.RETR_EXTERNAL, Imgproc.CHAIN_APPROX_SIMPLE
            )

            var best: MatOfPoint? = null
            var bestArea = 0.0

            for (c in contours) {
                val area = Imgproc.contourArea(c)
                if (area !in MIN_AREA..MAX_AREA) continue

                val rect = Imgproc.boundingRect(c)
                val cy = rect.y + rect.height / 2f
                if (cy < height * 0.15f || cy > height * 0.85f) continue

                val aspect = rect.width.toFloat() / rect.height.toFloat()
                if (aspect !in MIN_ASPECT..MAX_ASPECT) continue

                if (area > bestArea) {
                    bestArea = area
                    best = c
                }
            }

            if (best != null) {
                confirmFrames++
                if (confirmFrames < REQUIRED_FRAMES) {
                    return
                }
                val moments = Imgproc.moments(best)
                lastTargetX = (moments.m10 / moments.m00).toFloat()
                lastTargetY = (moments.m01 / moments.m00).toFloat()
                hasTarget = true

                if (Config.active.espEnabled) {
                    OverlayService.updateBox(best, width, height)
                } else {
                    OverlayService.clearBox()
                }
            } else {
                confirmFrames = 0
                hasTarget = false
                OverlayService.clearBox()
            }
        } finally {
            mat.release()
            rgb.release()
            hsv.release()
            mask1.release()
            mask2.release()
            mask.release()
            hierarchy.release()
            contours.forEach { it.release() }
        }
    }
}
