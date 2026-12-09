package com.awesomeskatesession

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.view.MotionEvent
import android.view.View
import kotlin.math.min

/** Lightweight third-person skate-park renderer with touch controls. */
class SkateGameView(context: Context) : View(context) {
    private val input = TouchInputSource()
    private val session = SkateSession()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var lastFrameNanos = 0L
    private val leftPointers = mutableSetOf<Int>()
    private val rightPointers = mutableSetOf<Int>()
    private val olliePointers = mutableSetOf<Int>()
    private var lastOllieHeld = false

    init {
        isFocusable = true
        setLayerType(View.LAYER_TYPE_SOFTWARE, null)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val now = System.nanoTime()
        val dt = if (lastFrameNanos == 0L) 0f else (now - lastFrameNanos) / 1_000_000_000f
        lastFrameNanos = now
        input.setSteering((if (rightPointers.isNotEmpty()) 1f else 0f) - (if (leftPointers.isNotEmpty()) 1f else 0f))
        session.update(dt, input.sample())

        val w = width.toFloat()
        val h = height.toFloat()
        drawPark(canvas, w, h)
        drawSkater(canvas, w, h)
        drawHud(canvas, w, h)
        drawControls(canvas, w, h)
        postInvalidateOnAnimation()
    }

    private fun drawPark(c: Canvas, w: Float, h: Float) {
        c.drawColor(Color.rgb(144, 207, 224))
        paint.color = Color.rgb(232, 202, 143)
        c.drawRect(0f, h * .31f, w, h, paint)
        paint.color = Color.rgb(171, 177, 174)
        val ground = Path().apply {
            moveTo(w * .43f, h * .31f); lineTo(w * .57f, h * .31f)
            lineTo(w * 1.12f, h); lineTo(w * -.12f, h); close()
        }
        c.drawPath(ground, paint)
        // Perspective seams make the flat park read as a third-person skating space.
        paint.color = Color.rgb(191, 197, 190)
        paint.strokeWidth = 2f
        for (i in -5..5) c.drawLine(w * .5f, h * .32f, w * (.5f + i * .15f), h, paint)
        for (t in listOf(.43f, .56f, .73f, .95f)) {
            val y = h * t
            c.drawLine(w * (.5f - (t - .31f) * .28f), y, w * (.5f + (t - .31f) * .28f), y, paint)
        }
        // A low curb and a distant rail are park dressing, not gameplay hazards.
        paint.color = Color.rgb(115, 122, 119)
        c.drawRoundRect(RectF(w * .12f, h * .43f, w * .27f, h * .46f), 5f, 5f, paint)
        paint.color = Color.rgb(242, 145, 65)
        c.drawRect(w * .68f, h * .39f, w * .69f, h * .49f, paint)
        c.drawRect(w * .82f, h * .39f, w * .83f, h * .49f, paint)
        c.drawRect(w * .68f, h * .385f, w * .83f, h * .40f, paint)
    }

    private fun drawSkater(c: Canvas, w: Float, h: Float) {
        val scale = min(w, h) / 420f
        val x = w * (.5f + session.skaterX * .20f)
        val boardY = h * .75f - session.airHeight * h * .14f
        val lean = input.sample().steer * 5f * scale
        paint.color = Color.argb(55, 20, 25, 30)
        c.drawOval(x - 43f * scale, h * .76f, x + 43f * scale, h * .78f, paint)
        c.save(); c.rotate(lean, x, boardY)
        paint.color = Color.rgb(41, 47, 56)
        c.drawRoundRect(x - 43f * scale, boardY, x + 43f * scale, boardY + 8f * scale, 6f, 6f, paint)
        paint.color = Color.rgb(32, 34, 37)
        c.drawCircle(x - 27f * scale, boardY + 11f * scale, 5f * scale, paint)
        c.drawCircle(x + 27f * scale, boardY + 11f * scale, 5f * scale, paint)
        val hipY = boardY - 43f * scale
        paint.color = Color.rgb(30, 42, 59)
        paint.strokeWidth = 12f * scale
        paint.strokeCap = Paint.Cap.ROUND
        c.drawLine(x, hipY, x - 5f * scale, boardY - 5f * scale, paint)
        c.drawLine(x - 4f * scale, hipY + 2f * scale, x - 21f * scale, hipY + 21f * scale, paint)
        c.drawLine(x - 21f * scale, hipY + 21f * scale, x - 31f * scale, boardY - 4f * scale, paint)
        c.drawLine(x + 2f * scale, hipY + 2f * scale, x + 19f * scale, hipY + 19f * scale, paint)
        c.drawLine(x + 19f * scale, hipY + 19f * scale, x + 29f * scale, boardY - 4f * scale, paint)
        paint.color = Color.rgb(224, 172, 126)
        paint.strokeWidth = 7f * scale
        c.drawLine(x, hipY - 1f * scale, x + 3f * scale, hipY - 24f * scale, paint)
        c.drawCircle(x + 5f * scale, hipY - 34f * scale, 11f * scale, paint)
        paint.color = Color.rgb(224, 92, 54)
        c.drawArc(x - 8f * scale, hipY - 47f * scale, x + 17f * scale, hipY - 22f * scale, 180f, 190f, true, paint)
        c.restore()
    }

    private fun drawHud(c: Canvas, w: Float, h: Float) {
        paint.color = Color.argb(205, 18, 30, 43)
        c.drawRoundRect(RectF(20f, 18f, 286f, 91f), 16f, 16f, paint)
        paint.color = Color.WHITE
        paint.textSize = h * .055f
        paint.typeface = android.graphics.Typeface.create("sans-serif-condensed", android.graphics.Typeface.BOLD)
        c.drawText("AWESOME SKATE SESSION", 36f, 48f, paint)
        paint.textSize = h * .044f
        c.drawText("SCORE  ${session.score}", 36f, 76f, paint)
        val time = session.remainingSeconds.toInt()
        paint.textAlign = Paint.Align.RIGHT
        paint.textSize = h * .075f
        paint.color = if (time <= 10) Color.rgb(255, 104, 76) else Color.WHITE
        c.drawText("%02d:%02d".format(time / 60, time % 60), w - 28f, 59f, paint)
        paint.textAlign = Paint.Align.LEFT
        val message = when {
            session.remainingSeconds <= 0f -> "SESSION OVER  •  SCORE ${session.score}"
            session.bailFlash > 0f -> "BAIL!  -200 POINTS"
            else -> session.lastLandedTrick
        }
        if (message.isNotEmpty()) {
            paint.color = if (session.bailFlash > 0f) Color.rgb(255, 91, 67) else Color.WHITE
            paint.textSize = h * .05f
            paint.textAlign = Paint.Align.CENTER
            c.drawText(message, w * .5f, h * .23f, paint)
            paint.textAlign = Paint.Align.LEFT
        }
    }

    private fun drawControls(c: Canvas, w: Float, h: Float) {
        val r = h * .075f
        drawButton(c, w * .12f, h * .84f, r, "◀", leftPointers.isNotEmpty())
        drawButton(c, w * .27f, h * .84f, r, "▶", rightPointers.isNotEmpty())
        drawButton(c, w * .86f, h * .83f, r * 1.22f, "OLLIE", olliePointers.isNotEmpty())
        paint.color = Color.argb(190, 255, 255, 255)
        paint.textSize = h * .025f
        c.drawText("STEER", w * .13f, h * .95f, paint)
        c.drawText("TAP TO POP", w * .81f, h * .95f, paint)
    }

    private fun drawButton(c: Canvas, x: Float, y: Float, radius: Float, label: String, pressed: Boolean) {
        paint.color = if (pressed) Color.argb(220, 247, 126, 62) else Color.argb(155, 20, 31, 45)
        c.drawCircle(x, y, radius, paint)
        paint.color = Color.WHITE
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 3f
        c.drawCircle(x, y, radius, paint)
        paint.style = Paint.Style.FILL
        paint.textAlign = Paint.Align.CENTER
        paint.textSize = if (label == "OLLIE") radius * .36f else radius * .9f
        paint.typeface = android.graphics.Typeface.DEFAULT_BOLD
        c.drawText(label, x, y + paint.textSize * .35f, paint)
        paint.textAlign = Paint.Align.LEFT
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val changedId = event.getPointerId(event.actionIndex.coerceIn(0, event.pointerCount - 1))
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                val i = event.actionIndex
                assignPointer(changedId, event.getX(i), event.getY(i))
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP, MotionEvent.ACTION_CANCEL -> {
                leftPointers.remove(changedId); rightPointers.remove(changedId)
                olliePointers.remove(changedId)
                if (event.actionMasked == MotionEvent.ACTION_CANCEL) {
                    leftPointers.clear(); rightPointers.clear(); olliePointers.clear()
                }
            }
        }
        val held = olliePointers.isNotEmpty()
        if (held && !lastOllieHeld) input.pressOllie()
        lastOllieHeld = held
        invalidate()
        return true
    }

    private fun assignPointer(id: Int, x: Float, y: Float) {
        leftPointers.remove(id); rightPointers.remove(id); olliePointers.remove(id)
        if (y > height * .68f) {
            when {
                x < width * .20f -> leftPointers.add(id)
                x < width * .39f -> rightPointers.add(id)
                x > width * .70f -> olliePointers.add(id)
            }
        }
    }
}
