package com.henrisusanto.creativeislandhub.ui.player

import android.view.MotionEvent
import kotlin.math.abs

/**
 * Translates touch events on the player surface into tap/swipe commands.
 *
 * The handler consumes every event it sees so the embedded player never gets a
 * chance to toggle playback itself. A vertical swipe larger than [swipeThreshold]
 * goes to the previous (up) or next (down) video; anything that stays within
 * [touchSlop] is a tap.
 */
internal class PlayerTouchHandler(
    private var onTap: () -> Unit,
    private var onSwipeUp: () -> Unit,
    private var onSwipeDown: () -> Unit,
    private val touchSlop: Float,
    private val swipeThreshold: Float,
) {
    private var lastX = 0f
    private var lastY = 0f
    private var totalX = 0f
    private var totalY = 0f
    private var swipeDirection = 0 // -1 up, 1 down, 0 none

    fun updateCallbacks(
        onTap: () -> Unit,
        onSwipeUp: () -> Unit,
        onSwipeDown: () -> Unit,
    ) {
        this.onTap = onTap
        this.onSwipeUp = onSwipeUp
        this.onSwipeDown = onSwipeDown
    }

    fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                lastX = event.x
                lastY = event.y
                totalX = 0f
                totalY = 0f
                swipeDirection = 0
            }

            MotionEvent.ACTION_MOVE -> {
                totalX += event.x - lastX
                totalY += event.y - lastY
                lastX = event.x
                lastY = event.y
                if (swipeDirection == 0 &&
                    abs(totalY) > swipeThreshold &&
                    abs(totalY) > abs(totalX)
                ) {
                    swipeDirection = if (totalY < 0f) -1 else 1
                }
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (event.actionMasked == MotionEvent.ACTION_UP) {
                    when (swipeDirection) {
                        -1 -> onSwipeUp()
                        1 -> onSwipeDown()
                        else -> if (abs(totalX) <= touchSlop && abs(totalY) <= touchSlop) {
                            onTap()
                        }
                    }
                }
                totalX = 0f
                totalY = 0f
                swipeDirection = 0
            }
        }
        return true
    }
}