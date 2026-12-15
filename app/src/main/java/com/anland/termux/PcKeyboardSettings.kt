package com.anland.termux

/** Shared preference keys and key groups for the PC virtual keyboard. */
internal object PcKeyboardSettings {
    const val SIZE = "pc_keyboard_size"
    const val OPACITY = "pc_keyboard_opacity"
    const val HIDDEN_KEYS = "pc_keyboard_hidden_keys"

    const val DEFAULT_SIZE = 47
    const val MIN_SIZE = 25
    const val MAX_SIZE = 70
    const val DEFAULT_OPACITY = 100
    const val MIN_OPACITY = 30
    const val MAX_OPACITY = 100

    val hiddenKeyGroups = mapOf(
        "function" to ((59..68).toSet() + setOf(1, 87, 88)),
        "nav" to setOf(110, 111, 102, 107, 104, 109),
        "arrows" to setOf(103, 105, 108, 106),
    )
}
