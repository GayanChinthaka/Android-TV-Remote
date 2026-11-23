package com.out.androidtvremote.views

import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.*
import android.util.AttributeSet
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.animation.AccelerateDecelerateInterpolator
import android.view.animation.OvershootInterpolator
import com.google.android.material.color.MaterialColors

/**
 * Modern, sleek, tactile D-Pad for Android TV Remote.
 * Features:
 *  • Smooth matte disc with subtle precision border
 *  • Fluid curved chevrons with rounded caps
 *  • Soft radial glow when pressed
 *  • Tactile center OK button with bounce and perfect font metrics alignment
 *  • Subtle quadrant tick markers
 *  • Full Material You (M3) dynamic theming
 */
class DpadView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    // ── Listener ────────────────────────────────────────────────────────────
    interface DpadListener {
        fun onUp()
        fun onDown()
        fun onLeft()
        fun onRight()
        fun onCenter()
    }

    var listener: DpadListener? = null
    var isHapticEnabled: Boolean = true

    // ── Colors ───────────────────────────────────────────────────────────────
    private var colorSurface = Color.parseColor("#1C1B1F")
    private var colorSurfaceContainer = Color.parseColor("#25232A")
    private var colorSurfaceContainerHigh = Color.parseColor("#2E2B35")
    private var colorOnSurface = Color.parseColor("#E6E1E5")
    private var colorPrimary = Color.parseColor("#D0BCFF")
    private var colorPrimaryContainer = Color.parseColor("#4F378B")
    private var colorOnPrimaryContainer = Color.parseColor("#EADDFF")
    private var colorOutlineVariant = Color.parseColor("#49454F")

    // ── Geometry ─────────────────────────────────────────────────────────────
    private var cx = 0f
    private var cy = 0f
    private var outerR = 0f      // radius of the whole d-pad disc
    private var innerR = 0f      // radius of the center OK button
    private var chevronR = 0f    // distance from center to chevrons

    // ── Paint Set ────────────────────────────────────────────────────────────
    private val diskPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val diskRingPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val tickPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val chevronPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val centerPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val centerRingPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val okTextPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val ripplePaint = Paint(Paint.ANTI_ALIAS_FLAG)

    // ── State ────────────────────────────────────────────────────────────────
    enum class Zone { NONE, UP, DOWN, LEFT, RIGHT, CENTER }

    private var pressedZone = Zone.NONE
    private val sectorAlpha = FloatArray(4) { 0f } // UP, RIGHT, DOWN, LEFT

    // Center bounce scale
    private var centerScale = 1f

    // Ripple
    private var rippleCx = 0f
    private var rippleCy = 0f
    private var rippleRadius = 0f
    private var rippleAlpha = 0f

    // ── Reusable Geometry Objects ────────────────────────────────────────────
    private val oval = RectF()
    private val sectorPaths = Array(4) { Path() }
    private val chevronPath = Path()

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        resolveColors()
        setupPaints()
    }

    private fun resolveColors() {
        colorSurface = MaterialColors.getColor(this, com.google.android.material.R.attr.colorSurface, colorSurface)
        colorSurfaceContainer = MaterialColors.getColor(this, com.google.android.material.R.attr.colorSurfaceContainer, colorSurfaceContainer)
        colorSurfaceContainerHigh = MaterialColors.getColor(this, com.google.android.material.R.attr.colorSurfaceContainerHigh, colorSurfaceContainerHigh)
        colorOnSurface = MaterialColors.getColor(this, com.google.android.material.R.attr.colorOnSurface, colorOnSurface)
        colorPrimary = MaterialColors.getColor(this, androidx.appcompat.R.attr.colorPrimary, colorPrimary)
        colorPrimaryContainer = MaterialColors.getColor(this, com.google.android.material.R.attr.colorPrimaryContainer, colorPrimaryContainer)
        colorOnPrimaryContainer = MaterialColors.getColor(this, com.google.android.material.R.attr.colorOnPrimaryContainer, colorOnPrimaryContainer)
        colorOutlineVariant = MaterialColors.getColor(this, com.google.android.material.R.attr.colorOutlineVariant, colorOutlineVariant)
        setupPaints()
    }

    private fun setupPaints() {
        diskPaint.apply {
            color = colorSurfaceContainerHigh
            style = Paint.Style.FILL
        }
        diskRingPaint.apply {
            color = colorOutlineVariant
            style = Paint.Style.STROKE
            strokeWidth = 1.5f.dp
            alpha = 140
        }
        tickPaint.apply {
            color = colorOutlineVariant
            style = Paint.Style.STROKE
            strokeWidth = 1.5f.dp
            strokeCap = Paint.Cap.ROUND
            alpha = 100
        }
        chevronPaint.apply {
            color = colorOnSurface
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            strokeWidth = 3.5f.dp
        }
        glowPaint.apply {
            style = Paint.Style.FILL
        }
        centerPaint.apply {
            color = colorSurface
            style = Paint.Style.FILL
        }
        centerRingPaint.apply {
            color = colorOutlineVariant
            style = Paint.Style.STROKE
            strokeWidth = 1.5f.dp
        }
        okTextPaint.apply {
            color = colorOnSurface
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            letterSpacing = 0.08f
        }
        ripplePaint.apply {
            color = colorPrimary
            style = Paint.Style.FILL
        }
    }

    override fun onSizeChanged(w: Int, h: Int, oldW: Int, oldH: Int) {
        super.onSizeChanged(w, h, oldW, oldH)
        val size = minOf(w, h).toFloat()
        cx = w / 2f
        cy = h / 2f
        outerR = size / 2f * 0.92f
        innerR = outerR * 0.35f
        chevronR = outerR * 0.68f

        buildPaths()
        okTextPaint.textSize = innerR * 0.44f
    }

    private fun buildPaths() {
        val angles = arrayOf(
            floatArrayOf(-135f, 90f),  // UP
            floatArrayOf(-45f, 90f),   // RIGHT
            floatArrayOf(45f, 90f),    // DOWN
            floatArrayOf(135f, 90f)    // LEFT
        )
        sectorPaths.forEachIndexed { i, path ->
            path.reset()
            oval.set(cx - outerR, cy - outerR, cx + outerR, cy + outerR)
            path.moveTo(cx, cy)
            path.arcTo(oval, angles[i][0], angles[i][1])
            path.close()
            // Cut center hole
            path.addCircle(cx, cy, innerR + 1.dp, Path.Direction.CCW)
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        // 1. Base D-Pad disc
        canvas.drawCircle(cx, cy, outerR, diskPaint)

        // 2. Pressed Directional Glow
        drawDirectionalGlow(canvas)

        // 3. Subtle outer precision ring
        canvas.drawCircle(cx, cy, outerR, diskRingPaint)

        // 4. Subtle diagonal tick markers (precision dial aesthetic)
        drawQuadrantTicks(canvas)

        // 5. Directional Chevrons
        drawChevron(canvas, Zone.UP)
        drawChevron(canvas, Zone.RIGHT)
        drawChevron(canvas, Zone.DOWN)
        drawChevron(canvas, Zone.LEFT)

        // 6. Center OK Button
        drawCenterButton(canvas)

        // 7. Touch Ripple feedback
        if (rippleAlpha > 0f) {
            ripplePaint.alpha = (rippleAlpha * 70).toInt()
            canvas.drawCircle(rippleCx, rippleCy, rippleRadius, ripplePaint)
        }
    }

    private fun drawDirectionalGlow(canvas: Canvas) {
        val zoneToIndex = mapOf(Zone.UP to 0, Zone.RIGHT to 1, Zone.DOWN to 2, Zone.LEFT to 3)
        zoneToIndex.forEach { (zone, i) ->
            val alpha = sectorAlpha[i]
            if (alpha > 0.01f) {
                val (ax, ay) = getDirectionPoint(zone)
                val glowRadius = outerR * 0.55f
                val glowColor = Color.argb(
                    (alpha * 120).toInt(),
                    Color.red(colorPrimaryContainer),
                    Color.green(colorPrimaryContainer),
                    Color.blue(colorPrimaryContainer)
                )
                glowPaint.shader = RadialGradient(
                    ax, ay, glowRadius,
                    glowColor, Color.TRANSPARENT,
                    Shader.TileMode.CLAMP
                )
                canvas.save()
                canvas.clipPath(sectorPaths[i])
                canvas.drawCircle(ax, ay, glowRadius, glowPaint)
                canvas.restore()
                glowPaint.shader = null
            }
        }
    }

    private fun drawQuadrantTicks(canvas: Canvas) {
        // Ticks at 45°, 135°, 225°, 315° near outer edge
        val tickAngles = floatArrayOf(45f, 135f, 225f, 315f)
        val tickLen = 10f.dp
        val startR = outerR - tickLen - 2f.dp
        val endR = outerR - 2f.dp

        tickAngles.forEach { deg ->
            val rad = Math.toRadians(deg.toDouble())
            val cosVal = Math.cos(rad).toFloat()
            val sinVal = Math.sin(rad).toFloat()
            canvas.drawLine(
                cx + startR * cosVal, cy + startR * sinVal,
                cx + endR * cosVal, cy + endR * sinVal,
                tickPaint
            )
        }
    }

    private fun drawChevron(canvas: Canvas, zone: Zone) {
        val idx = zoneIdx(zone) ?: return
        val pressedProgress = sectorAlpha[idx]
        val (ax, ay) = getDirectionPoint(zone)

        // Smooth color transition
        val currentStroke = (3.5f + pressedProgress * 0.8f).dp
        chevronPaint.strokeWidth = currentStroke

        if (pressedProgress > 0.1f) {
            chevronPaint.color = colorPrimary
            chevronPaint.alpha = 255
        } else {
            chevronPaint.color = colorOnSurface
            chevronPaint.alpha = 210
        }

        val arm = outerR * 0.09f
        val depth = arm * 0.7f

        chevronPath.reset()
        when (zone) {
            Zone.UP -> {
                chevronPath.moveTo(ax - arm, ay + depth)
                chevronPath.lineTo(ax, ay - depth)
                chevronPath.lineTo(ax + arm, ay + depth)
            }
            Zone.DOWN -> {
                chevronPath.moveTo(ax - arm, ay - depth)
                chevronPath.lineTo(ax, ay + depth)
                chevronPath.lineTo(ax + arm, ay - depth)
            }
            Zone.LEFT -> {
                chevronPath.moveTo(ax + depth, ay - arm)
                chevronPath.lineTo(ax - depth, ay)
                chevronPath.lineTo(ax + depth, ay + arm)
            }
            Zone.RIGHT -> {
                chevronPath.moveTo(ax - depth, ay - arm)
                chevronPath.lineTo(ax + depth, ay)
                chevronPath.lineTo(ax - depth, ay + arm)
            }
            else -> return
        }
        canvas.drawPath(chevronPath, chevronPaint)
    }

    private fun drawCenterButton(canvas: Canvas) {
        canvas.save()
        canvas.scale(centerScale, centerScale, cx, cy)

        val isCenterPressed = (pressedZone == Zone.CENTER)
        centerPaint.color = if (isCenterPressed) colorPrimaryContainer else colorSurface
        canvas.drawCircle(cx, cy, innerR, centerPaint)

        centerRingPaint.color = if (isCenterPressed) colorPrimary else colorOutlineVariant
        centerRingPaint.strokeWidth = if (isCenterPressed) 2f.dp else 1.5f.dp
        canvas.drawCircle(cx, cy, innerR, centerRingPaint)

        okTextPaint.color = if (isCenterPressed) colorOnPrimaryContainer else colorOnSurface
        // Exact vertical baseline centering via FontMetrics
        val textY = cy - (okTextPaint.descent() + okTextPaint.ascent()) / 2f
        canvas.drawText("OK", cx, textY, okTextPaint)

        canvas.restore()
    }

    private fun getDirectionPoint(zone: Zone): Pair<Float, Float> = when (zone) {
        Zone.UP    -> Pair(cx, cy - chevronR)
        Zone.DOWN  -> Pair(cx, cy + chevronR)
        Zone.LEFT  -> Pair(cx - chevronR, cy)
        Zone.RIGHT -> Pair(cx + chevronR, cy)
        else       -> Pair(cx, cy)
    }

    // ── Touch Handling ────────────────────────────────────────────────────────
    override fun onTouchEvent(event: MotionEvent): Boolean {
        val tx = event.x
        val ty = event.y
        val zone = hitZone(tx, ty)

        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                pressedZone = zone
                animatePress(zone, true)
                if (zone != Zone.NONE && isHapticEnabled) {
                    performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                }
            }
            MotionEvent.ACTION_MOVE -> {
                if (zone != pressedZone) {
                    animatePress(pressedZone, false)
                    pressedZone = zone
                    animatePress(zone, true)
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (event.actionMasked == MotionEvent.ACTION_UP) {
                    fireAction(pressedZone)
                    launchRipple(pressedZone, tx, ty)
                }
                animatePress(pressedZone, false)
                pressedZone = Zone.NONE
            }
        }
        invalidate()
        return true
    }

    private fun hitZone(x: Float, y: Float): Zone {
        val dx = x - cx
        val dy = y - cy
        val dist = Math.hypot(dx.toDouble(), dy.toDouble()).toFloat()
        if (dist > outerR) return Zone.NONE
        if (dist < innerR) return Zone.CENTER

        val angle = Math.toDegrees(Math.atan2(dy.toDouble(), dx.toDouble())).toFloat()
        return when {
            angle in -135f..-45f -> Zone.UP
            angle in -45f..45f   -> Zone.RIGHT
            angle in 45f..135f   -> Zone.DOWN
            else                 -> Zone.LEFT
        }
    }

    private fun fireAction(zone: Zone) {
        when (zone) {
            Zone.UP     -> listener?.onUp()
            Zone.DOWN   -> listener?.onDown()
            Zone.LEFT   -> listener?.onLeft()
            Zone.RIGHT  -> listener?.onRight()
            Zone.CENTER -> listener?.onCenter()
            Zone.NONE   -> {}
        }
    }

    private fun animatePress(zone: Zone, down: Boolean) {
        when (zone) {
            Zone.CENTER -> {
                val target = if (down) 0.92f else 1f
                val interp = if (down) AccelerateDecelerateInterpolator() else OvershootInterpolator(3f)
                ObjectAnimator.ofFloat(this, "centerScale", centerScale, target).apply {
                    duration = if (down) 70 else 250
                    interpolator = interp
                    addUpdateListener { invalidate() }
                    start()
                }
            }
            Zone.UP, Zone.DOWN, Zone.LEFT, Zone.RIGHT -> {
                val idx = zoneIdx(zone) ?: return
                ValueAnimator.ofFloat(sectorAlpha[idx], if (down) 1f else 0f).apply {
                    duration = if (down) 60 else 180
                    addUpdateListener {
                        sectorAlpha[idx] = it.animatedValue as Float
                        invalidate()
                    }
                    start()
                }
            }
            else -> {}
        }
    }

    private fun launchRipple(zone: Zone, tx: Float, ty: Float) {
        if (zone == Zone.NONE) return
        rippleCx = if (zone == Zone.CENTER) cx else tx
        rippleCy = if (zone == Zone.CENTER) cy else ty

        val maxR = outerR * 0.45f
        val alphaAnim = ValueAnimator.ofFloat(1f, 0f).apply {
            duration = 400
            addUpdateListener { rippleAlpha = it.animatedValue as Float; invalidate() }
        }
        val radiusAnim = ValueAnimator.ofFloat(0f, maxR).apply {
            duration = 400
            addUpdateListener { rippleRadius = it.animatedValue as Float }
        }
        AnimatorSet().apply {
            playTogether(alphaAnim, radiusAnim)
            start()
        }
    }

    // Property for ObjectAnimator
    fun setCenterScale(v: Float) { centerScale = v; invalidate() }
    fun getCenterScale() = centerScale

    private fun zoneIdx(zone: Zone) = when (zone) {
        Zone.UP -> 0; Zone.RIGHT -> 1; Zone.DOWN -> 2; Zone.LEFT -> 3; else -> null
    }

    private val Float.dp get() = this * resources.displayMetrics.density
    private val Int.dp get() = this.toFloat() * resources.displayMetrics.density
}
