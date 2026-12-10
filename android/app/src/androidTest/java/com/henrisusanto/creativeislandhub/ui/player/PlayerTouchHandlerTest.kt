package com.henrisusanto.creativeislandhub.ui.player

import android.view.MotionEvent
import org.junit.Assert.assertEquals
import org.junit.Test

class PlayerTouchHandlerTest {

    private fun handler(events: MutableList<String>) = PlayerTouchHandler(
        onTap = { events += "tap" },
        onSwipeUp = { events += "previous" },
        onSwipeDown = { events += "next" },
        touchSlop = 8f,
        swipeThreshold = 100f,
    )

    private fun touch(handler: PlayerTouchHandler, event: MotionEvent) {
        handler.onTouchEvent(event)
        event.recycle()
    }

    private fun down(x: Float, y: Float) =
        MotionEvent.obtain(0L, 0L, MotionEvent.ACTION_DOWN, x, y, 0)

    private fun move(x: Float, y: Float) =
        MotionEvent.obtain(0L, 0L, MotionEvent.ACTION_MOVE, x, y, 0)

    private fun up(x: Float, y: Float) =
        MotionEvent.obtain(0L, 0L, MotionEvent.ACTION_UP, x, y, 0)

    @Test
    fun tapTriggersTap() {
        val events = mutableListOf<String>()
        val handler = handler(events)

        touch(handler, down(100f, 100f))
        touch(handler, up(100f, 100f))

        assertEquals(listOf("tap"), events)
    }

    @Test
    fun swipeUpTriggersPrevious() {
        val events = mutableListOf<String>()
        val handler = handler(events)

        touch(handler, down(100f, 500f))
        touch(handler, move(100f, 300f))
        touch(handler, up(100f, 300f))

        assertEquals(listOf("previous"), events)
    }

    @Test
    fun swipeDownTriggersNext() {
        val events = mutableListOf<String>()
        val handler = handler(events)

        touch(handler, down(100f, 300f))
        touch(handler, move(100f, 500f))
        touch(handler, up(100f, 500f))

        assertEquals(listOf("next"), events)
    }

    @Test
    fun diagonalDragDoesNothing() {
        val events = mutableListOf<String>()
        val handler = handler(events)

        touch(handler, down(100f, 500f))
        touch(handler, move(300f, 450f))
        touch(handler, up(300f, 450f))

        assertEquals(emptyList<String>(), events)
    }

    @Test
    fun smallDragDoesNotTap() {
        val events = mutableListOf<String>()
        val handler = handler(events)

        touch(handler, down(100f, 500f))
        touch(handler, move(200f, 510f))
        touch(handler, up(200f, 510f))

        assertEquals(emptyList<String>(), events)
    }
}