package com.mochi.emulator

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import kotlin.math.min

internal class TouchPad(context: Context, private val session: Playback, private val player: Int,
    private val side: Side, var vibrate: Boolean) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; isFakeBoldText = true }
    private var keys = emptyList<PadKey>()
    private var held = 0
    private var dragging: PadKey? = null
    private var ghost: PadKey? = null
    private var offsetX = 0f
    private var offsetY = 0f
    var skin = skins.first()
        set(value) {
            if (value == field) return
            field = value
            invalidate()
        }
    var options = PadOptions()
        set(value) {
            if (value == field) return
            if (value.hidden != field.hidden) update(0)
            field = value
            layoutKeys()
        }
    var editor: PadEditor? = null
        set(value) {
            if (field !== value) {
                ghost = null
                dragging = null
                update(0)
            }
            field = value
            invalidate()
        }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) = layoutKeys()

    private fun layoutKeys() {
        fun generate(layout: Map<String, Placement>) = padKeys(session.game.type, side, width, height,
            options.size, options.swap, options.combo, layout, options.bottomRow, options.hidden)
        keys = resolveKeys(generate(options.layout), width, height) { generate(emptyMap()) }
        invalidate()
    }

    private fun label(canvas: Canvas, text: String, x: Float, y: Float, size: Float, color: Int) {
        paint.color = color
        paint.textSize = size
        canvas.drawText(text, x, y - (paint.ascent() + paint.descent()) / 2, paint)
    }

    override fun onDraw(canvas: Canvas) {
        val moving = ghost
        val visible = if (moving == null) keys else keys.filterNot { it.id == moving.id } + moving
        for (k in visible) {
            val x = k.x
            val y = k.y
            val r = k.ry
            val selected = editor?.selected == k.id
            val down = k.mask != 0 && held and k.mask == k.mask
            paint.color = when {
                k === moving && keys.any { it.id != k.id && k.overlaps(it) } -> 0xffe86775.toInt()
                selected -> 0xffffac94.toInt()
                down -> 0xffcbb7ff.toInt()
                k.mask in 1..2 -> if (options.peach) 0xffb84a40.toInt() else skin.action
                '+' in k.id -> 0xff514579.toInt()
                else -> skin.keys
            }
            val ink = if (down || selected) 0xff161327.toInt() else android.graphics.Color.WHITE
            if (k.id == "D") {
                val arm = r * .38f
                val corner = arm * .45f
                canvas.drawRoundRect(x-arm, y-r, x+arm, y+r, corner, corner, paint)
                canvas.drawRoundRect(x-r, y-arm, x+r, y+arm, corner, corner, paint)
                paint.color = 0x30000000
                canvas.drawCircle(x, y, arm * .5f, paint)
                val d = r * .69f
                fun arrow(s: String, dx: Float, dy: Float, mask: Int) {
                    label(canvas, s, x+dx, y+dy, r * .29f, if (held and mask != 0) 0xffffad95.toInt() else ink)
                }
                arrow("▲", 0f, -d, 64)
                arrow("▼", 0f, d, 128)
                arrow("◀", -d, 0f, 32)
                arrow("▶", d, 0f, 16)
            } else {
                val corner = if (skin.square) r * .34f else r
                val face = paint.color
                val depth = if (down) 0f else r * .105f
                paint.color = 0x580e081c
                canvas.drawRoundRect(x-k.rx, y-r+depth, x+k.rx, y+r+depth, corner, corner, paint)
                paint.color = face
                canvas.drawRoundRect(x-k.rx, y-r, x+k.rx, y+r, corner, corner, paint)
                paint.style = android.graphics.Paint.Style.STROKE
                paint.strokeWidth = r * .045f
                paint.color = 0x38ffffff
                canvas.drawRoundRect(x-k.rx, y-r, x+k.rx, y+r, corner, corner, paint)
                paint.style = android.graphics.Paint.Style.FILL
                val size = if (k.id.length == 1) r * .94f else min(r * .82f, k.rx * 2.45f / k.id.length)
                label(canvas, k.id, x, y, size, ink)
            }
        }
    }

    private fun update(mask: Int) {
        if (held == mask) return
        if (mask and held.inv() != 0 && vibrate && options.feedback != 0) {
            performHapticFeedback(if (options.feedback == 1) HapticFeedbackConstants.CLOCK_TICK else HapticFeedbackConstants.VIRTUAL_KEY)
        }
        held = mask
        session.setPad(player, side, mask)
        invalidate()
    }

    override fun onDetachedFromWindow() { update(0); super.onDetachedFromWindow() }

    private fun drag(event: MotionEvent, edit: PadEditor) {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                val key = keys.lastOrNull { if (it.id == "D") it.contains(event.x, event.y) else it.input(event.x, event.y) != 0 } ?: return
                dragging = key
                offsetX = key.x - event.x
                offsetY = key.y - event.y
                edit.selected = key.id
                edit.resize = { size ->
                    val current = keys.first { it.id == key.id }
                    val p = Placement(current.x / width, current.y / height, size)
                    val proposed = padKeys(session.game.type, side, width, height, options.size, options.swap,
                        options.combo, options.layout + (key.id to p), options.bottomRow, options.hidden).first { it.id == key.id }
                    val fits = keys.none { it.id != key.id && proposed.overlaps(it) }
                    if (fits) edit.place(key.id, proposed.x / width, proposed.y / height, size)
                    fits
                }
                invalidate()
            }
            MotionEvent.ACTION_MOVE -> {
                val key = dragging ?: return
                val moved = key.copy(x = (event.x + offsetX).coerceIn(key.rx, width - key.rx),
                    y = (event.y + offsetY).coerceIn(key.ry, height - key.ry))
                ghost = moved
                invalidate()
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                val moved = ghost
                if (event.actionMasked == MotionEvent.ACTION_UP && moved != null &&
                    keys.none { it.id != moved.id && moved.overlaps(it) }) {
                    edit.place(moved.id, moved.x / width, moved.y / height)
                }
                ghost = null
                dragging = null
                invalidate()
            }
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        editor?.let { drag(event, it); return true }
        var mask = 0
        if (event.actionMasked != MotionEvent.ACTION_CANCEL && event.actionMasked != MotionEvent.ACTION_UP) {
            for (i in 0 until event.pointerCount) {
                if (event.actionMasked == MotionEvent.ACTION_POINTER_UP && event.actionIndex == i) continue
                for (k in keys) mask = mask or k.input(event.getX(i), event.getY(i))
            }
        }
        update(mask)
        return true
    }
}
