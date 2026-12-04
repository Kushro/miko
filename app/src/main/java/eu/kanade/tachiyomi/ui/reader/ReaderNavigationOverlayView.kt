package eu.kanade.tachiyomi.ui.reader

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.util.AttributeSet
import android.util.TypedValue
import android.view.MotionEvent
import android.view.View
import android.view.ViewPropertyAnimator
import androidx.core.graphics.withScale
import androidx.core.graphics.withTranslation
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import eu.kanade.tachiyomi.ui.reader.viewer.ViewerNavigation
import eu.kanade.tachiyomi.ui.reader.viewer.navigation.DisabledNavigation
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.i18n.miko.MKMR
import kotlin.math.abs

class ReaderNavigationOverlayView(context: Context, attributeSet: AttributeSet) : View(context, attributeSet) {

    private var viewPropertyAnimator: ViewPropertyAnimator? = null

    private var navigation: ViewerNavigation? = null

    fun setNavigation(navigation: ViewerNavigation, showOnStart: Boolean) {
        val firstLaunch = this.navigation == null
        this.navigation = navigation
        invalidate()

        if (isVisible || (!showOnStart && firstLaunch) || navigation is DisabledNavigation) {
            return
        }

        viewPropertyAnimator = animate()
            .alpha(1f)
            .setDuration(FADE_DURATION)
            .withStartAction {
                isVisible = true
            }
            .withEndAction {
                viewPropertyAnimator = null
            }
        viewPropertyAnimator?.start()
    }

    private val regionPaint = Paint()

    private val textPaint = Paint().apply {
        textAlign = Paint.Align.CENTER
        color = Color.WHITE
        textSize = 64f
    }

    private val textBorderPaint = Paint().apply {
        textAlign = Paint.Align.CENTER
        color = Color.BLACK
        textSize = 64f
        style = Paint.Style.STROKE
        strokeWidth = 8f
    }

    override fun onDraw(canvas: Canvas) {
        if (navigation == null) return

        navigation?.getRegions()?.forEach { region ->
            val rect = region.rectF

            // Scale rect from 1f,1f to screen width and height
            canvas.withScale(width.toFloat(), height.toFloat()) {
                regionPaint.color = region.type.color
                drawRect(rect, regionPaint)
            }

            // Don't want scale anymore because it messes with drawText
            // Translate origin to rect start (left, top)
            canvas.withTranslation(x = (width * rect.left), y = (height * rect.top)) {
                // Calculate center of rect width on screen
                val x = width * (abs(rect.left - rect.right) / 2)

                // Calculate center of rect height on screen
                val y = height * (abs(rect.top - rect.bottom) / 2)

                drawText(context.stringResource(region.type.nameRes), x, y, textBorderPaint)
                drawText(context.stringResource(region.type.nameRes), x, y, textPaint)
            }
        }

        // MIKO --> F-06 (proposal §3.6): one line that says where the menu is
        drawHint(canvas)
        // MIKO <--
    }

    // MIKO --> F-06
    private val density = context.resources.displayMetrics.density

    private val hintPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        color = Color.WHITE
        textSize = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 16f, context.resources.displayMetrics)
    }

    private val hintBackgroundPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(204, 0, 0, 0)
    }

    /** A pill near the bottom with "Tap the centre to see the menu.", above the navigation bar. */
    private fun drawHint(canvas: Canvas) {
        val hint = context.stringResource(MKMR.strings.reader_tap_zones_hint)
        val padH = 16f * density
        val padV = 10f * density
        val textWidth = hintPaint.measureText(hint).coerceAtMost(width - 4 * padH)
        val metrics = hintPaint.fontMetrics
        val textHeight = metrics.descent - metrics.ascent
        val navInsets = ViewCompat.getRootWindowInsets(this)?.getInsets(WindowInsetsCompat.Type.navigationBars())
        val bottomInset = (navInsets?.bottom ?: 0).toFloat()
        val bottom = height - bottomInset - 48f * density
        val top = bottom - textHeight - 2 * padV
        val cx = width / 2f
        canvas.drawRoundRect(
            cx - textWidth / 2f - padH,
            top,
            cx + textWidth / 2f + padH,
            bottom,
            (bottom - top) / 2f,
            (bottom - top) / 2f,
            hintBackgroundPaint,
        )
        canvas.drawText(hint, cx, top + padV - metrics.ascent, hintPaint)
    }

    /** True from the touch that started while the overlay showed until that gesture ends. */
    private var consumingGesture = false
    // MIKO <--

    override fun performClick(): Boolean {
        super.performClick()

        if (viewPropertyAnimator == null && isVisible) {
            viewPropertyAnimator = animate()
                .alpha(0f)
                .setDuration(FADE_DURATION)
                .withEndAction {
                    isVisible = false
                    viewPropertyAnimator = null
                }
            viewPropertyAnimator?.start()
        }

        return true
    }

    override fun onTouchEvent(event: MotionEvent?): Boolean {
        // MIKO --> F-06: the overlay's own tap only dismisses it (acceptance 3.6 (2)): the whole
        // gesture that starts on it is consumed, so it neither opens the menu nor turns a page.
        if (event?.actionMasked == MotionEvent.ACTION_DOWN) consumingGesture = isVisible && alpha > 0f
        if (consumingGesture) {
            if (event?.actionMasked == MotionEvent.ACTION_UP || event?.actionMasked == MotionEvent.ACTION_CANCEL) {
                consumingGesture = false
                performClick()
            }
            return true
        }
        // MIKO <--
        // Hide overlay if user start tapping or swiping
        performClick()
        return super.onTouchEvent(event)
    }
}

private const val FADE_DURATION = 1000L
