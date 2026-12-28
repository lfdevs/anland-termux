package com.anland.termux

/** Shared preference keys and key groups for the PC virtual keyboard. */
internal object PcKeyboardSettings {
    const val SIZE = "pc_keyboard_size"
    const val OPACITY = "pc_keyboard_opacity"
    const val HIDDEN_KEYS = "pc_keyboard_hidden_keys"
    const val VIBRATION_ENABLED = "pc_keyboard_vibration_enabled"
    const val SPLIT_ENABLED = "pc_keyboard_split_enabled"
    const val SPLIT_GAP = "pc_keyboard_split_gap"

    const val DEFAULT_SIZE = 47
    const val MIN_SIZE = 25
    const val MAX_SIZE = 70
    const val DEFAULT_OPACITY = 100
    const val MIN_OPACITY = 30
    const val MAX_OPACITY = 100
    const val DEFAULT_VIBRATION_ENABLED = false
    const val DEFAULT_SPLIT_ENABLED = false
    const val DEFAULT_SPLIT_GAP = 45
    const val MIN_SPLIT_GAP = 10
    const val MAX_SPLIT_GAP = 50

    val hiddenKeyGroups = mapOf(
        "function" to ((59..68).toSet() + setOf(1, 87, 88)),
        "nav" to setOf(110, 111, 102, 107, 104, 109),
        "arrows" to setOf(103, 105, 108, 106),
    )
}
