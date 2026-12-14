package com.example.aiobjectdetector

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.view.View
import kotlin.math.max
import kotlin.math.min

class BoundingBoxOverlay(context: Context) : View(context) {

    private val boxPaint = Paint().apply {
        style = Paint.Style.STROKE
        strokeWidth = 5f
        color = Color.GREEN
        isAntiAlias = true
    }

    private val labelBackgroundPaint = Paint().apply {
        style = Paint.Style.FILL
        color = Color.GREEN
        isAntiAlias = true
    }

    private val textPaint = Paint().apply {
        style = Paint.Style.FILL
        color = Color.BLACK
        textSize = 36f
        isAntiAlias = true
        isFakeBoldText = true
    }

    private var detections: List<Detection> = emptyList()

    fun setDetections(newDetections: List<Detection>) {
        detections = newDetections
        postInvalidateOnAnimation()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        val viewWidth = width.toFloat()
        val viewHeight = height.toFloat()

        for (detection in detections) {

            val left = detection.left * viewWidth
            val top = detection.top * viewHeight
            val right = detection.right * viewWidth
            val bottom = detection.bottom * viewHeight

            val rect = RectF(
                left,
                top,
                right,
                bottom
            )

            // Caja
            canvas.drawRect(rect, boxPaint)

            // Texto
            val label =
                "${detection.className} ${
                    (detection.confidence * 100).toInt()
                }%"

            val textWidth = textPaint.measureText(label)
            val textHeight = 42f

            val labelLeft = max(0f, left)
            val labelTop = max(0f, top - textHeight)

            val labelRight =
                min(viewWidth, labelLeft + textWidth + 20f)

            val labelBottom =
                min(viewHeight, labelTop + textHeight)

            // Fondo de la etiqueta
            canvas.drawRect(
                labelLeft,
                labelTop,
                labelRight,
                labelBottom,
                labelBackgroundPaint
            )

            // Texto
            canvas.drawText(
                label,
                labelLeft + 10f,
                labelBottom - 9f,
                textPaint
            )
        }
    }
}