package com.digitalboy69.callsim

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.drawable.Drawable
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.animation.LinearInterpolator
import android.view.animation.OvershootInterpolator
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/** Draws and handles the whole incoming-call lower area: red target, swipe ring, green target, Reminder, SMS. */
class SwipeCall(
    c: Context,
    private val onAccept: () -> Unit,
    private val onDecline: () -> Unit,
    private val onSide: () -> Unit
) : View(c) {
    private val RED = 0xFFE0383E.toInt()
    private val GREEN = 0xFF19D447.toInt()
    private val GRAY = 0xFF8E8E93.toInt()
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = GRAY; textSize = c.dp(13).toFloat(); textAlign = Paint.Align.CENTER }
    private val icRed: Drawable = c.getDrawable(R.drawable.ic_call_end)!!.mutate()
    private val icGreen: Drawable = c.getDrawable(R.drawable.ic_call)!!.mutate()
    private val icAlarm: Drawable = c.getDrawable(R.drawable.ic_alarm)!!.mutate()
    private val icSms: Drawable = c.getDrawable(R.drawable.ic_sms)!!.mutate()

    private var t = 0f
    private var dy = 0f
    private var sx = 0f
    private var sy = 0f
    private var dragging = false
    private var done = false
    private var passed = false
    private var spring: ValueAnimator? = null
    private val loop = ValueAnimator.ofFloat(0f, 1f).apply {
        duration = 1800; repeatCount = ValueAnimator.INFINITE; interpolator = LinearInterpolator()
        addUpdateListener { t = it.animatedFraction; invalidate() }
    }

    private fun d(v: Float) = context.resources.displayMetrics.density * v
    private fun d(v: Int) = d(v.toFloat())

    override fun onAttachedToWindow() { super.onAttachedToWindow(); loop.start() }
    override fun onDetachedFromWindow() { loop.cancel(); spring?.cancel(); super.onDetachedFromWindow() }

    private fun ic(cv: Canvas, dr: Drawable, cx: Float, cy: Float, size: Float, color: Int, a: Int = 255) {
        dr.setTint(color); dr.alpha = a
        val h = (size / 2f).toInt()
        dr.setBounds((cx - h).toInt(), (cy - h).toInt(), (cx + h).toInt(), (cy + h).toInt())
        dr.draw(cv)
    }

    private fun target(cv: Canvas, dr: Drawable, x: Float, cy: Float, prog: Float, color: Int, hint: Float) {
        if (prog > 0f) {
            p.style = Paint.Style.FILL; p.color = color; p.alpha = (prog * 110).toInt()
            cv.drawCircle(x, cy, d(30) * (0.8f + 0.5f * prog), p)
        }
        val lit = prog > 0.75f
        if (lit) { p.style = Paint.Style.FILL; p.color = color; p.alpha = 255; cv.drawCircle(x, cy, d(27), p) }
        ic(cv, dr, x, cy, d(36) * (1f + 0.35f * prog + hint), if (lit) Color.WHITE else color)
    }

    override fun onDraw(cv: Canvas) {
        val x = width / 2f
        val ry = height * 0.44f; val hy = height * 0.627f; val gy = height * 0.817f
        val up = if (dy < 0) min(1f, -dy / (hy - ry)) else 0f
        val dn = if (dy > 0) min(1f, dy / (gy - hy)) else 0f
        val drag = max(up, dn)
        val idle = 1f - drag
        val wave = sin(t * 6.2831855f)

        // Reminder / SMS fade away while dragging
        val sa = (idle * 255).toInt()
        ic(cv, icAlarm, width * 0.225f, gy - d(8), d(26), GRAY, sa)
        ic(cv, icSms, width * 0.80f, gy - d(8), d(26), GRAY, sa)
        tp.alpha = sa
        cv.drawText("Reminder", width * 0.225f, gy + d(18), tp)
        cv.drawText("SMS", width * 0.80f, gy + d(18), tp)

        // Targets
        target(cv, icRed, x, ry, up, RED, 0f)
        target(cv, icGreen, x, gy, dn, GREEN, 0.07f * wave * idle)

        // Flowing dots toward both targets
        for (i in 0..2) {
            val a = (0.18f + 0.65f * max(0f, 1f - abs(t - (i + 0.5f) / 3f) * 3f)) * idle
            p.style = Paint.Style.FILL; p.color = Color.WHITE; p.alpha = (a * 255).toInt().coerceIn(0, 255)
            val f = 0.35f + 0.17f * i
            cv.drawCircle(x, hy - (hy - ry) * f, d(2.5f), p)
            cv.drawCircle(x, hy + (gy - hy) * f, d(2.5f), p)
        }

        // Handle: ripples + ring + core
        val cy = hy + dy
        for (k in 0..1) {
            val ph = (t + k * 0.5f) % 1f
            p.style = Paint.Style.STROKE; p.strokeWidth = d(1.5f); p.color = Color.WHITE
            p.alpha = (0.4f * (1f - ph) * idle * 255).toInt().coerceIn(0, 255)
            cv.drawCircle(x, cy, d(32) * (1f + 0.9f * ph), p)
        }
        val breath = 1f + 0.04f * wave
        p.style = Paint.Style.FILL; p.color = 0x14FFFFFF
        cv.drawCircle(x, cy, d(32) * breath, p)
        p.style = Paint.Style.STROKE; p.strokeWidth = d(1); p.color = 0x33FFFFFF
        cv.drawCircle(x, cy, d(32) * breath, p)
        p.style = Paint.Style.FILL; p.color = 0xFF0D0D0F.toInt()
        cv.drawCircle(x, cy, d(19), p)
        p.style = Paint.Style.STROKE; p.strokeWidth = d(4); p.color = Color.WHITE
        cv.drawCircle(x, cy, d(17), p)
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (done) return true
        val x = width / 2f
        val ry = height * 0.44f; val hy = height * 0.627f; val gy = height * 0.817f
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                sx = e.x; sy = e.y; spring?.cancel()
                dragging = abs(e.x - x) < d(60) && abs(e.y - (hy + dy)) < d(60)
                if (dragging) { sy = e.y - dy; parent?.requestDisallowInterceptTouchEvent(true) }
            }
            MotionEvent.ACTION_MOVE -> if (dragging) {
                dy = (e.y - sy).coerceIn(-(hy - ry), gy - hy)
                val pr = abs(dy) / (if (dy < 0) hy - ry else gy - hy)
                if (pr > 0.75f && !passed) { passed = true; performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY) }
                else if (pr < 0.6f) passed = false
                invalidate()
            }
            MotionEvent.ACTION_UP -> {
                if (dragging) {
                    dragging = false
                    val pr = abs(dy) / (if (dy < 0) hy - ry else gy - hy)
                    if (pr > 0.75f) complete(dy > 0, if (dy > 0) gy - hy else -(hy - ry)) else back()
                } else if (abs(e.x - sx) < d(12) && abs(e.y - sy) < d(12)) {
                    tap(e.x, e.y, x, ry, gy, hy)
                }
            }
            MotionEvent.ACTION_CANCEL -> if (dragging) { dragging = false; back() }
        }
        return true
    }

    private fun tap(px: Float, py: Float, x: Float, ry: Float, gy: Float, hy: Float) {
        when {
            abs(px - x) < d(44) && abs(py - gy) < d(44) -> complete(true, gy - hy)
            abs(px - x) < d(44) && abs(py - ry) < d(44) -> complete(false, -(hy - ry))
            abs(py - (gy - d(8))) < d(44) && (abs(px - width * 0.225f) < d(44) || abs(px - width * 0.80f) < d(44)) -> { done = true; onSide() }
        }
    }

    private fun back() {
        spring = ValueAnimator.ofFloat(dy, 0f).apply {
            duration = 420; interpolator = OvershootInterpolator(2.2f)
            addUpdateListener { dy = it.animatedValue as Float; invalidate() }
            start()
        }
    }

    private fun complete(accept: Boolean, target: Float) {
        done = true
        performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
        ValueAnimator.ofFloat(dy, target).apply {
            duration = 150
            addUpdateListener { dy = it.animatedValue as Float; invalidate() }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(a: Animator) { if (accept) onAccept() else onDecline() }
            })
            start()
        }
    }
}
