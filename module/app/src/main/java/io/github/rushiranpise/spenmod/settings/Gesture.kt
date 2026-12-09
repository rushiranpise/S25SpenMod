package io.github.rushiranpise.spenmod.settings

/**
 * Every gesture this module can act on.
 *
 * SINGLE, DOUBLE_PRESS, TRIPLE and QUAD are button presses counted by the module. The stock
 * framework only forwards a press when at least 400 ms have passed since the previous start, so
 * these are deliberate presses rather than a rapid click sequence.
 *
 * DOUBLE is Samsung's stock gesture: hold the pen button and double-tap the screen. It is not a
 * double-click of the button.
 */
enum class Gesture(
    val keyPrefix: String,
    val title: String,
    val subtitle: String,
    val pressCount: Int? = null,
    val supportsStock: Boolean = true,
) {
    SINGLE(
        keyPrefix = "single",
        title = "Single press",
        subtitle = "Hover the pen over the screen and press the button once.",
        pressCount = 1,
    ),
    DOUBLE(
        keyPrefix = "double",
        title = "Hold + double-tap",
        subtitle = "Hold the pen button and double-tap the screen. This is Samsung's stock " +
            "double-tap gesture.",
    ),
    DOUBLE_PRESS(
        keyPrefix = "double_press",
        title = "Double press",
        subtitle = "Press the pen button twice, pausing between presses.",
        pressCount = 2,
        supportsStock = false,
    ),
    TRIPLE(
        keyPrefix = "triple",
        title = "Triple press",
        subtitle = "Press the pen button three times, pausing between presses.",
        pressCount = 3,
        supportsStock = false,
    ),
    QUAD(
        keyPrefix = "quad",
        title = "Quad press",
        subtitle = "Press the pen button four times, pausing between presses.",
        pressCount = 4,
        supportsStock = false,
    ),
    ;

    val defaultAction: SpenAction
        get() = if (supportsStock) SpenAction.STOCK else SpenAction.NONE

    companion object {
        fun forPressCount(count: Int): Gesture = when {
            count <= 1 -> SINGLE
            count == 2 -> DOUBLE_PRESS
            count == 3 -> TRIPLE
            else -> QUAD
        }

        /** Gestures that only exist as module-side button-press counting. */
        val pressCountGestures: List<Gesture>
            get() = entries.filter { it.pressCount != null }
    }
}
