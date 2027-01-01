package boolgasoft.funcboard

/**
 * The user's settings of the keyboard. The host fills them from its own preferences and
 * gives them to the view; the bounds and defaults below are the ones its settings screen
 * offers.
 */
data class KeyboardSettings(
    /** Height of the whole keyboard, as a share of the screen height, in %. */
    val heightPercent: Int = DEFAULT_HEIGHT_PERCENT,
    /** Delay before a held key opens its variants (or locks Shift), in ms. */
    val longPressDelayMs: Int = DEFAULT_LONG_PRESS_DELAY_MS,
    /** A short vibration when a key is touched; the host does the vibrating. */
    val vibration: Boolean = DEFAULT_VIBRATION,
    /**
     * A bubble above the keyboard shows each key once sent, or what a long press has just sent; the
     * space bar gets a sign. It also shows the passwords typed: leave the choice to the user.
     */
    val keyPreview: Boolean = DEFAULT_KEY_PREVIEW,
    /**
     * A long press opens the variants with the key's hint lit, right above the finger: the release
     * sends it. To send another one, the finger slides to it without leaving the screen; under the
     * key, nothing is sent. Off: the popup of variants stays once the finger is lifted, to be tapped.
     */
    val slideToVariant: Boolean = DEFAULT_SLIDE_TO_VARIANT,
) {
    companion object {
        const val MIN_HEIGHT_PERCENT = 20
        const val MAX_HEIGHT_PERCENT = 60
        /** Same height as UnexpectedKeyboard in portrait. */
        const val DEFAULT_HEIGHT_PERCENT = 35

        const val MIN_LONG_PRESS_DELAY_MS = 100
        const val MAX_LONG_PRESS_DELAY_MS = 2000
        /** SimpleKeyboard's. */
        const val DEFAULT_LONG_PRESS_DELAY_MS = 300

        const val DEFAULT_VIBRATION = true
        const val DEFAULT_KEY_PREVIEW = false
        const val DEFAULT_SLIDE_TO_VARIANT = false
    }
}
