package eu.kanade.tachiyomi.ui.reader

import android.view.MotionEvent

/**
 * Notices presses on the button of a pen, while it touches the screen or is held just above it.
 *
 * The system only tells whether the button is down with each movement of the pen, so a press is where that changes.
 */
class PenButton {

    private var isDown = false

    /** Whether the pen is writing with the button held, in which case it shouldn't also tap or scroll. */
    var isTouchTaken = false
        private set

    /** @return whether the button was pressed just now. */
    fun onHover(event: MotionEvent): Boolean {
        return event.isPen() && update(event.isButtonDown())
    }

    /** @return whether the button was pressed just now. */
    fun onTouch(event: MotionEvent): Boolean {
        if (!event.isPen()) {
            isTouchTaken = false
            return false
        }
        val buttonDown = event.isButtonDown() || event.actionMasked in SAMSUNG_BUTTON_ACTIONS
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN, SAMSUNG_ACTION_DOWN -> isTouchTaken = buttonDown
        }
        return update(buttonDown)
    }

    internal fun update(buttonDown: Boolean): Boolean {
        val isPressed = buttonDown && !isDown
        isDown = buttonDown
        return isPressed
    }

    private fun MotionEvent.isPen() = pointerCount > 0 && getToolType(0) == MotionEvent.TOOL_TYPE_STYLUS

    private fun MotionEvent.isButtonDown() = buttonState and PEN_BUTTONS != 0

    private companion object {
        const val PEN_BUTTONS = MotionEvent.BUTTON_STYLUS_PRIMARY or MotionEvent.BUTTON_SECONDARY

        /** Samsung has its own actions for a pen that touches the screen with the button held. */
        const val SAMSUNG_ACTION_DOWN = 211
        const val SAMSUNG_ACTION_UP = 212
        const val SAMSUNG_ACTION_MOVE = 213
        val SAMSUNG_BUTTON_ACTIONS = setOf(SAMSUNG_ACTION_DOWN, SAMSUNG_ACTION_UP, SAMSUNG_ACTION_MOVE)
    }
}
