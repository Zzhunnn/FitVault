package com.group2.fitvault

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.view.View
import java.util.Locale
import kotlin.math.max

class WeightChartView(context: Context) : View(context) {
    private var titleName: String = ""
    private var dataPoints: List<Float> = emptyList()
    private var isDark: Boolean = false
    private var unitStr: String = "kg"

    private val paintLine = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#FF9800")
        strokeWidth = 6f
        style = Paint.Style.STROKE
    }
    private val paintPoint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#FF9800")
        style = Paint.Style.FILL
    }
    private val paintText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = 28f
        textAlign = Paint.Align.CENTER
    }
    private val paintGrid = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        strokeWidth = 2f
    }

    fun setChartData(name: String, values: List<Float>, darkMode: Boolean, unit: String = "kg") {
        this.titleName = name
        this.dataPoints = values
        this.isDark = darkMode
        this.unitStr = unit
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        paintText.color = if (isDark) Color.parseColor("#CCCCCC") else Color.parseColor("#555555")
        paintGrid.color = if (isDark) Color.parseColor("#333333") else Color.parseColor("#E0E0E0")

        val w = width.toFloat()
        val h = height.toFloat()
        val padding = 64f

        canvas.drawLine(padding, padding, w - padding, padding, paintGrid)
        canvas.drawLine(padding, h - padding, w - padding, h - padding, paintGrid)

        if (dataPoints.isEmpty()) {
            val emptyMsg = if (titleName.isEmpty() || titleName == "尚無訓練紀錄") {
                "尚無訓練紀錄，新增訓練後將自動繪製曲線"
            } else {
                "尚無「$titleName」的數據"
            }
            canvas.drawText(emptyMsg, w / 2f, h / 2f, paintText)
            return
        }

        val maxVal = max(dataPoints.maxOrNull() ?: 100f, 1f)
        val minVal = (dataPoints.minOrNull() ?: 0f) * 0.9f
        val range = max(maxVal - minVal, 5f)

        val chartW = w - padding * 2
        val chartH = h - padding * 2

        val path = Path()
        val stepX = if (dataPoints.size > 1) chartW / (dataPoints.size - 1) else 0f

        dataPoints.forEachIndexed { index, value ->
            val cx = if (dataPoints.size == 1) w / 2f else padding + index * stepX
            val cy = h - padding - ((value - minVal) / range) * chartH

            if (index == 0) path.moveTo(cx, cy) else path.lineTo(cx, cy)
        }

        if (dataPoints.size > 1) {
            canvas.drawPath(path, paintLine)
        }

        dataPoints.forEachIndexed { index, value ->
            val cx = if (dataPoints.size == 1) w / 2f else padding + index * stepX
            val cy = h - padding - ((value - minVal) / range) * chartH

            canvas.drawCircle(cx, cy, 10f, paintPoint)
            val formattedVal = String.format(Locale.US, "%.1f%s", value, unitStr)
            canvas.drawText(formattedVal, cx, cy - 20f, paintText)
        }
    }
}