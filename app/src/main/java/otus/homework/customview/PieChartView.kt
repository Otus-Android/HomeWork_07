package otus.homework.customview

import android.animation.Animator
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PointF
import android.graphics.RectF
import android.os.Bundle
import android.os.Parcelable
import android.util.AttributeSet
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.View
import androidx.core.animation.doOnEnd
import androidx.core.os.bundleOf
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt


class PieChartView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    fun interface OnSectorClicked {
        fun onSectorClickedListener(view: PieChartView, sector: Sector)
    }

    open class Sector(val name: String, val value: Int) {
        override fun toString(): String = "PieChartView.Sector: $name - $value"
    }

    private val rect = RectF()

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.BLACK
        textSize = TEXT_SIZE
        textAlign = Paint.Align.CENTER
    }

    private var center = PointF()
    private var radius = 0f

    private var selectedSectorIdx: Int = -1
    private fun setSelectedSectorIdx(newIndex: Int, shouldAnim: Boolean = false) {
        if (selectedSectorIdx == newIndex) return

        val oldIndex = selectedSectorIdx
        selectedSectorIdx = newIndex

        dataSectorInfoList?.forEach { dataSectorInfo ->
            if (dataSectorInfo.index == newIndex) {
                dataSectorInfo.selectSector(shouldAnim)
            }
            if (dataSectorInfo.index == oldIndex) {
                dataSectorInfo.unselectSector(shouldAnim)
            }
        }
    }

    private val gestureDetector =
        GestureDetector(context, object : GestureDetector.SimpleOnGestureListener() {
            override fun onDown(e: MotionEvent): Boolean {
                val touchPoint = PointF(e.x, e.y)
                return isTouchingCircle(touchPoint)
            }

            override fun onSingleTapConfirmed(e: MotionEvent): Boolean {
                val touchPoint = PointF(e.x, e.y)
                if (!isTouchingCircle(touchPoint)) return false
                return getTouchedSectorInfo(touchPoint)?.let {
                    setSelectedSectorIdx(it.index, true)
                    onSectorClickedListener?.onSectorClickedListener(this@PieChartView, it.sector)
                    invalidate()
                    true
                } ?: false
            }
        })

    private var dataSectorInfoList: List<DataSectorInfo>? = null
        set(value) {
            field = value?.let { dataSectorInfoList ->
                if (sortByValuesEnabled) dataSectorInfoList.sortedBy { -it.sector.value } else dataSectorInfoList
            }
        }

    var onSectorClickedListener: OnSectorClicked? = null

    var values: List<Sector>? = null
        set(value) {
            field = value
            dataSectorInfoList = if (value == null) {
                null
            } else {
                val totalSum = value.sumOf { it.value }
                var handledItemsSum = 0
                value.mapIndexed { index, sector ->
                    val sweepAngle = sector.value * 360f / totalSum
                    handledItemsSum += sector.value
                    DataSectorInfo(
                        index = index,
                        sector = sector,
                        sweepAngle = sweepAngle,
                        decorateParams = DecorateParams()
                    )
                }
            }
            requestLayout()
        }

    private lateinit var colors: IntArray
    private var showText: Boolean = false
    private var sortByValuesEnabled: Boolean = false
    private var animationDuration: Long = ANIMATION_DURATION.toLong()

    init {
        extractAttrValues(context, attrs)
        if (isInEditMode) {
            values = listOf(
                Sector("First", 1),
                Sector("Second", 3),
                Sector("Third", 5),
                Sector("Fourth", 4),
            )
        }
    }

    private fun extractAttrValues(context: Context, attrs: AttributeSet?) {
        val attrValues = context.theme.obtainStyledAttributes(
            attrs,
            R.styleable.PieChart,
            0, 0
        )
        colors = context.resources.getIntArray(
            attrValues.getResourceId(
                R.styleable.PieChart_colors,
                R.array.chart_colors
            )
        )
        showText = attrValues.getBoolean(R.styleable.PieChart_showText, false)
        sortByValuesEnabled = attrValues.getBoolean(R.styleable.PieChart_sortByValues, false)
        animationDuration = attrValues.getInteger(
            R.styleable.PieChart_animationDuration,
            ANIMATION_DURATION
        ).toLong()
        attrValues.recycle()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val desiredSize = if (values.isNullOrEmpty()) {
            0
        } else {
            DESIRED_SIZE_PX
        }

        val measuredWidth = resolveViewSize(widthMeasureSpec, desiredSize)
        val measuredHeight = resolveViewSize(heightMeasureSpec, desiredSize)

        setMeasuredDimension(measuredWidth, measuredHeight)
    }

    private fun resolveViewSize(
        measureSpec: Int,
        desiredSize: Int
    ): Int {
        val mode = MeasureSpec.getMode(measureSpec)
        val size = MeasureSpec.getSize(measureSpec)

        return when (mode) {
            MeasureSpec.EXACTLY -> size
            MeasureSpec.AT_MOST -> min(size, desiredSize)
            MeasureSpec.UNSPECIFIED -> desiredSize
            else -> throw IllegalStateException("Unknown mode: $mode")
        }
    }

    override fun onDraw(canvas: Canvas) {
        val dataSectorInfoList = this@PieChartView.dataSectorInfoList ?: return

        center.x = width / 2f
        center.y = height / 2f

        radius = min(width, height) / 2f - SELECTED_SECTOR_RADIUS_DELTA

        var selectedDataSectorInfo: DataSectorInfo? = null
        var selectedSectorAngel = 0f
        var selectedSectorColor = 0
        var startAngle = -90f

        dataSectorInfoList.forEachIndexed { index, dataSectorInfo ->
            val color = colors[index % colors.size]
            if (dataSectorInfo.index == selectedSectorIdx) {
                selectedDataSectorInfo = dataSectorInfo
                selectedSectorColor = color
                selectedSectorAngel = startAngle
            } else {
                drawSector(
                    canvas,
                    dataSectorInfo,
                    color,
                    startAngle
                )
            }
            startAngle += dataSectorInfo.sweepAngle
        }

        if (selectedDataSectorInfo != null) {
            drawSector(
                canvas,
                selectedDataSectorInfo,
                selectedSectorColor,
                selectedSectorAngel,
            )
        }
    }

    private fun drawSector(
        canvas: Canvas,
        dataSectorInfo: DataSectorInfo,
        color: Int,
        startAngle: Float,
    ) {
        fillPaint.color = color
        rect.apply {
            left = center.x - radius - dataSectorInfo.decorateParams.radiusDelta
            top = center.y - radius - dataSectorInfo.decorateParams.radiusDelta
            right = center.x + radius + dataSectorInfo.decorateParams.radiusDelta
            bottom = center.y + radius + dataSectorInfo.decorateParams.radiusDelta
        }

        canvas.drawArc(
            rect,
            startAngle,
            dataSectorInfo.sweepAngle + 2 * dataSectorInfo.decorateParams.angleDelta,
            true,
            fillPaint
        )

        if (dataSectorInfo.decorateParams.shouldDrawText) {
            val thetaMid =
                (startAngle + dataSectorInfo.sweepAngle / 2.0f) * PI / 180

            val textX = center.x + radius / 2f * cos(thetaMid).toFloat()
            val textY = center.y + radius / 2f * sin(thetaMid).toFloat()

            textPaint.alpha = dataSectorInfo.decorateParams.textAlpha
            canvas.drawText(
                NumberFormatter.format(dataSectorInfo.sector.value),
                textX,
                textY,
                textPaint
            )
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        return gestureDetector.onTouchEvent(event)
    }

    private fun isTouchingCircle(touch: PointF): Boolean {
        val distSquare =
            (center.x - touch.x) * (center.x - touch.x) + (center.y - touch.y) * (center.y - touch.y)
        val dist = sqrt(distSquare.toDouble())
        return dist < radius
    }

    private fun getTouchedSectorInfo(touchPoint: PointF): DataSectorInfo? {
        val dataSectorInfoList = dataSectorInfoList ?: return null
        val angle = (-atan2(touchPoint.x - center.x, touchPoint.y - center.y) + PI) / (2 * PI) * 360
        var angleSum = 0f
        return dataSectorInfoList.firstOrNull {
            if (angleSum < angle && angleSum + it.sweepAngle > angle)
                true
            else {
                angleSum += it.sweepAngle
                false
            }
        }
    }

    override fun onSaveInstanceState(): Parcelable? {
        val superState = super.onSaveInstanceState()
        return bundleOf(
            KEY_SUPER_STATE to superState,
            KEY_SELECTED_INDEX to selectedSectorIdx
        )
    }

    override fun onRestoreInstanceState(state: Parcelable?) {
        val bundleState = state as Bundle?
        val superState: Parcelable? = bundleState?.getParcelable(KEY_SUPER_STATE)
        setSelectedSectorIdx(bundleState?.getInt(KEY_SELECTED_INDEX) ?: -1, false)
        super.onRestoreInstanceState(superState)
    }

    private inner class DataSectorInfo(
        val index: Int,
        val sector: Sector,
        val sweepAngle: Float,
        val decorateParams: DecorateParams,
        var animator: Animator? = null
    ) {

        fun selectSector(shouldAnim: Boolean) {
            animator?.cancel()
            if (shouldAnim && animationDuration != 0L) {
                val startValue = decorateParams.radiusDelta / SELECTED_SECTOR_RADIUS_DELTA
                val animator = ValueAnimator.ofFloat(startValue, 1f).apply {
                    duration = animationDuration
                    addUpdateListener { animation ->
                        val value = animation.animatedValue as Float
                        decorateParams.radiusDelta = SELECTED_SECTOR_RADIUS_DELTA * value
                        decorateParams.angleDelta = SELECTED_SECTOR_ANGLE_DELTA * value
                        decorateParams.textAlpha = (value * 255).toInt()
                        decorateParams.shouldDrawText = showText
                        invalidate()
                    }
                    doOnEnd {
                        animator = null
                    }
                }
                this.animator = animator
                animator.start()
            } else {
                decorateParams.radiusDelta = SELECTED_SECTOR_RADIUS_DELTA
                decorateParams.angleDelta = SELECTED_SECTOR_ANGLE_DELTA
                decorateParams.shouldDrawText = showText
                decorateParams.textAlpha = 255
            }
        }

        fun unselectSector(shouldAnim: Boolean) {
            animator?.cancel()
            if (shouldAnim && animationDuration != 0L) {
                val startValue = decorateParams.radiusDelta / SELECTED_SECTOR_RADIUS_DELTA
                val animator = ValueAnimator.ofFloat(startValue, 0f).apply {
                    duration = animationDuration
                    addUpdateListener { animation ->
                        val value = animation.animatedValue as Float
                        decorateParams.radiusDelta = SELECTED_SECTOR_RADIUS_DELTA * value
                        decorateParams.angleDelta = SELECTED_SECTOR_ANGLE_DELTA * value
                        decorateParams.textAlpha = (value * 255).toInt()
                        decorateParams.shouldDrawText = showText
                        invalidate()
                    }
                    doOnEnd {
                        animator = null
                    }
                }
                this.animator = animator
                animator.start()
            } else {
                decorateParams.radiusDelta = 0f
                decorateParams.angleDelta = 0f
                decorateParams.shouldDrawText = false
                decorateParams.textAlpha = 0
            }
        }

    }

    private class DecorateParams {
        var radiusDelta = 0f
        var angleDelta = 0f
        var shouldDrawText = false
        var textAlpha = 0
    }

    companion object {
        private const val KEY_SUPER_STATE = "KEY_SUPER_STATE"
        private const val KEY_SELECTED_INDEX = "KEY_SELECTED_INDEX"

        private const val DESIRED_SIZE_PX = 720
        private const val TEXT_SIZE = 50f

        private const val SELECTED_SECTOR_RADIUS_DELTA = 12f
        private const val SELECTED_SECTOR_ANGLE_DELTA = 1f
        private const val ANIMATION_DURATION = 300
    }
}
