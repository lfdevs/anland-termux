package com.anland.termux

import android.content.Context
import android.content.SharedPreferences
import android.content.res.Configuration
import android.view.HapticFeedbackConstants
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.AbstractComposeView
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private data class PcKey(
    val label: String,
    val code: Int,
    val weight: Float = 1f,
    val shifted: String? = null,
)

// Layout adapted from DroidDeck (GPL-3.0), input/PcKeys.kt. Codes are Linux evdev codes.
private val pcKeyRows = listOf(
    listOf(
        PcKey("ESC", 1), PcKey("F1", 59), PcKey("F2", 60), PcKey("F3", 61),
        PcKey("F4", 62), PcKey("F5", 63), PcKey("F6", 64), PcKey("F7", 65),
        PcKey("F8", 66), PcKey("F9", 67), PcKey("F10", 68), PcKey("F11", 87),
        PcKey("F12", 88), PcKey("INS", 110), PcKey("DEL", 111), PcKey("HOME", 102),
        PcKey("END", 107), PcKey("PGUP", 104), PcKey("PGDN", 109),
    ),
    listOf(
        PcKey("`", 41, shifted = "~"), PcKey("1", 2, shifted = "!"),
        PcKey("2", 3, shifted = "@"), PcKey("3", 4, shifted = "#"),
        PcKey("4", 5, shifted = "$"), PcKey("5", 6, shifted = "%"),
        PcKey("6", 7, shifted = "^"), PcKey("7", 8, shifted = "&"),
        PcKey("8", 9, shifted = "*"), PcKey("9", 10, shifted = "("),
        PcKey("0", 11, shifted = ")"), PcKey("-", 12, shifted = "_"),
        PcKey("=", 13, shifted = "+"), PcKey("⌫", 14, 2f),
    ),
    listOf(
        PcKey("Tab", 15, 1.5f), PcKey("q", 16), PcKey("w", 17), PcKey("e", 18),
        PcKey("r", 19), PcKey("t", 20), PcKey("y", 21), PcKey("u", 22),
        PcKey("i", 23), PcKey("o", 24), PcKey("p", 25), PcKey("[", 26, shifted = "{"),
        PcKey("]", 27, shifted = "}"), PcKey("\\", 43, 1.5f, "|"),
    ),
    listOf(
        PcKey("Caps", 58, 1.75f), PcKey("a", 30), PcKey("s", 31), PcKey("d", 32),
        PcKey("f", 33), PcKey("g", 34), PcKey("h", 35), PcKey("j", 36),
        PcKey("k", 37), PcKey("l", 38), PcKey(";", 39, shifted = ":"),
        PcKey("'", 40, shifted = "\""), PcKey("Enter", 28, 2.25f),
    ),
    listOf(
        PcKey("Shift", 42, 2.25f), PcKey("z", 44), PcKey("x", 45), PcKey("c", 46),
        PcKey("v", 47), PcKey("b", 48), PcKey("n", 49), PcKey("m", 50),
        PcKey(",", 51, shifted = "<"), PcKey(".", 52, shifted = ">"),
        PcKey("/", 53, shifted = "?"), PcKey("Shift", 54, 1.75f), PcKey("↑", 103),
    ),
    listOf(
        PcKey("Ctrl", 29, 1.5f), PcKey("Super", 125, 1.25f), PcKey("Alt", 56, 1.25f),
        PcKey("Space", SPACE_KEY_CODE, 6.25f), PcKey("AltGr", 100, 1.25f), PcKey("Ctrl", 97, 1.25f),
        PcKey("←", 105), PcKey("↓", 108), PcKey("→", 106),
    ),
)

private const val SPACE_KEY_CODE = 57
private val pcModifiers = setOf(42, 54, 29, 97, 56, 100, 125)
private enum class ModifierState { ONCE, LOCKED }

class VirtualKeyboardView(
    context: Context,
    sendKey: KeySink,
    private val onAndroidKeyboard: Runnable,
    private val onClose: Runnable,
) : AbstractComposeView(context) {
    fun interface KeySink {
        fun send(action: Int, evdevCode: Int)
    }

    private val keyboardVisible = mutableStateOf(false)
    private val preferences = context.getSharedPreferences("anland_settings", Context.MODE_PRIVATE)
    private val keys = PcKeyboardState(sendKey) {
        val vibrationEnabled = preferences.getBoolean(
            PcKeyboardSettings.VIBRATION_ENABLED,
            PcKeyboardSettings.DEFAULT_VIBRATION_ENABLED,
        )
        if (vibrationEnabled) {
            performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        }
    }
    private val keyboardSize = mutableIntStateOf(
        preferences.getInt(PcKeyboardSettings.SIZE, PcKeyboardSettings.DEFAULT_SIZE)
            .coerceIn(PcKeyboardSettings.MIN_SIZE, PcKeyboardSettings.MAX_SIZE)
    )
    private val keyboardOpacity = mutableIntStateOf(
        preferences.getInt(PcKeyboardSettings.OPACITY, PcKeyboardSettings.DEFAULT_OPACITY)
            .coerceIn(PcKeyboardSettings.MIN_OPACITY, PcKeyboardSettings.MAX_OPACITY)
    )
    private val hiddenKeyGroups = mutableStateOf(readHiddenKeyGroups())
    private val splitEnabled = mutableStateOf(readSplitEnabled())
    private val splitGap = mutableIntStateOf(readSplitGap())
    private val preferenceListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        when (key) {
            PcKeyboardSettings.SIZE -> keyboardSize.intValue = preferences
                .getInt(key, PcKeyboardSettings.DEFAULT_SIZE)
                .coerceIn(PcKeyboardSettings.MIN_SIZE, PcKeyboardSettings.MAX_SIZE)
            PcKeyboardSettings.OPACITY -> keyboardOpacity.intValue = preferences
                .getInt(key, PcKeyboardSettings.DEFAULT_OPACITY)
                .coerceIn(PcKeyboardSettings.MIN_OPACITY, PcKeyboardSettings.MAX_OPACITY)
            PcKeyboardSettings.HIDDEN_KEYS -> hiddenKeyGroups.value = readHiddenKeyGroups()
            PcKeyboardSettings.SPLIT_ENABLED -> splitEnabled.value = readSplitEnabled()
            PcKeyboardSettings.SPLIT_GAP -> splitGap.intValue = readSplitGap()
            null -> reloadPreferences()
        }
    }

    private fun readHiddenKeyGroups(): Set<String> = preferences
        .getString(PcKeyboardSettings.HIDDEN_KEYS, "")
        .orEmpty().split(',').filter { it in PcKeyboardSettings.hiddenKeyGroups }.toSet()

    private fun readSplitEnabled(): Boolean = preferences
        .getBoolean(PcKeyboardSettings.SPLIT_ENABLED, PcKeyboardSettings.DEFAULT_SPLIT_ENABLED)

    private fun readSplitGap(): Int = preferences
        .getInt(PcKeyboardSettings.SPLIT_GAP, PcKeyboardSettings.DEFAULT_SPLIT_GAP)
        .coerceIn(PcKeyboardSettings.MIN_SPLIT_GAP, PcKeyboardSettings.MAX_SPLIT_GAP)

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        preferences.registerOnSharedPreferenceChangeListener(preferenceListener)
        reloadPreferences()
    }

    private fun reloadPreferences() {
        keyboardSize.intValue = preferences
            .getInt(PcKeyboardSettings.SIZE, PcKeyboardSettings.DEFAULT_SIZE)
            .coerceIn(PcKeyboardSettings.MIN_SIZE, PcKeyboardSettings.MAX_SIZE)
        keyboardOpacity.intValue = preferences
            .getInt(PcKeyboardSettings.OPACITY, PcKeyboardSettings.DEFAULT_OPACITY)
            .coerceIn(PcKeyboardSettings.MIN_OPACITY, PcKeyboardSettings.MAX_OPACITY)
        hiddenKeyGroups.value = readHiddenKeyGroups()
        splitEnabled.value = readSplitEnabled()
        splitGap.intValue = readSplitGap()
    }

    init {
        visibility = GONE
        setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
    }

    @Composable
    override fun Content() {
        if (keyboardVisible.value) {
            PcKeyboard(
                keys, onAndroidKeyboard::run, onClose::run,
                { preferences.edit().putBoolean(PcKeyboardSettings.SPLIT_ENABLED, !splitEnabled.value).apply() },
                keyboardSize.intValue, keyboardOpacity.intValue, hiddenKeyGroups.value,
                splitEnabled.value, splitGap.intValue,
            )
        }
    }

    override fun setVisibility(visibility: Int) {
        if (visibility != VISIBLE) releaseHeldKeys()
        keyboardVisible.value = visibility == VISIBLE
        super.setVisibility(visibility)
    }

    override fun onWindowFocusChanged(hasWindowFocus: Boolean) {
        super.onWindowFocusChanged(hasWindowFocus)
        if (!hasWindowFocus) releaseHeldKeys()
    }

    override fun onDetachedFromWindow() {
        preferences.unregisterOnSharedPreferenceChangeListener(preferenceListener)
        releaseHeldKeys()
        super.onDetachedFromWindow()
    }

    fun releaseHeldKeys() = keys.releaseAll()
}

private class PcKeyboardState(
    private val sink: VirtualKeyboardView.KeySink,
    private val onKeyPress: () -> Unit,
) {
    val modifiers = mutableStateMapOf<Int, ModifierState>()
    var capsOn by mutableStateOf(false)
        private set
    private val heldKeys = mutableSetOf<Int>()
    val shifted get() = 42 in modifiers || 54 in modifiers

    private fun down(code: Int) {
        if (heldKeys.add(code)) sink.send(0, code)
    }

    private fun up(code: Int): Boolean {
        if (!heldKeys.remove(code)) return false
        sink.send(1, code)
        return true
    }

    fun press(code: Int) {
        onKeyPress()
        if (code in pcModifiers) {
            when (modifiers[code]) {
                null -> {
                    down(code)
                    modifiers[code] = ModifierState.ONCE
                }
                ModifierState.ONCE -> modifiers[code] = ModifierState.LOCKED
                ModifierState.LOCKED -> {
                    up(code)
                    modifiers.remove(code)
                }
            }
        } else {
            down(code)
            // This is a real Caps Lock event, not a synthetic Shift chord.
            if (code == 58) capsOn = !capsOn
        }
    }

    fun release(code: Int) {
        if (code in pcModifiers || !up(code)) return
        if (heldKeys.any { it !in pcModifiers }) return
        modifiers.filterValues { it == ModifierState.ONCE }.keys.forEach {
            up(it)
            modifiers.remove(it)
        }
    }

    fun releaseAll() {
        // End chords before disengaging their modifiers.
        heldKeys.toList().filterNot { it in pcModifiers }.forEach(::up)
        heldKeys.toList().forEach(::up)
        modifiers.clear()
    }
}

// Presentation adapted from DroidDeck (GPL-3.0), ui/PcKeyboard.kt. The overlay
// has no launcher preferences, XR integration or automatic hardware focus.
@Composable
private fun PcKeyboard(
    keys: PcKeyboardState,
    onAndroidKeyboard: () -> Unit,
    onClose: () -> Unit,
    onToggleSplitKeyboard: () -> Unit,
    sizePercent: Int,
    opacityPercent: Int,
    hiddenGroups: Set<String>,
    splitEnabled: Boolean,
    splitGapPercent: Int,
) {
    val panelShape = RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp)
    val hiddenCodes = hiddenGroups.flatMap { PcKeyboardSettings.hiddenKeyGroups[it].orEmpty() }.toSet()
    val visibleRows = pcKeyRows.map { row -> row.filter { it.code !in hiddenCodes } }
        .filter { it.isNotEmpty() }
    val configuration = LocalConfiguration.current
    val screenHeight = configuration.screenHeightDp.dp
    val splitFraction = if (splitEnabled && configuration.orientation == Configuration.ORIENTATION_LANDSCAPE) {
        splitGapPercent / 100f
    } else {
        0f
    }
    val horizontalPadding = 8.dp
    val keySpacing = Arrangement.spacedBy(3.dp)
    BoxWithConstraints(
        modifier = Modifier.fillMaxWidth().heightIn(max = screenHeight),
    ) {
        val rowHeight = ((maxHeight * (sizePercent / 100f) - 52.dp) / visibleRows.size)
            .coerceIn(20.dp, 56.dp)
        val rowWidth = (maxWidth - horizontalPadding * 2).coerceAtLeast(0.dp)
        val gapWidth = rowWidth * splitFraction
        Column(
            modifier = Modifier.fillMaxWidth()
                .graphicsLayer { alpha = opacityPercent / 100f }
                .background(Color(0xE6101418), panelShape)
                .border(1.dp, Color(0x44FFFFFF), panelShape)
                .padding(horizontal = horizontalPadding, vertical = 5.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().height(24.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.pc_keyboard_title),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFFCCD3DA),
                )
                Spacer(Modifier.weight(1f))
                if (configuration.orientation == Configuration.ORIENTATION_LANDSCAPE) {
                    KeyboardHeaderButton(
                        stringResource(R.string.pc_keyboard_split),
                        onToggleSplitKeyboard,
                        selected = splitEnabled,
                    )
                    Spacer(Modifier.width(8.dp))
                }
                KeyboardHeaderButton(stringResource(R.string.pc_keyboard_android), onAndroidKeyboard)
                Spacer(Modifier.width(8.dp))
                KeyboardHeaderButton(stringResource(R.string.pc_keyboard_hide), onClose)
            }
            visibleRows.forEach { row ->
                val rowModifier = Modifier.fillMaxWidth().height(rowHeight)
                val hasSpace = row.any { it.code == SPACE_KEY_CODE }
                if (splitFraction > 0f && !hasSpace && row.size > 1) {
                    val splitIndex = pcKeyRowSplitIndex(row, rowWidth)
                    Row(rowModifier) {
                        Row(Modifier.weight(1f).fillMaxHeight(), horizontalArrangement = keySpacing) {
                            KeyboardRowKeys(row.take(splitIndex), keys)
                        }
                        Spacer(Modifier.width(gapWidth))
                        Row(Modifier.weight(1f).fillMaxHeight(), horizontalArrangement = keySpacing) {
                            KeyboardRowKeys(row.drop(splitIndex), keys)
                        }
                    }
                } else if (hasSpace && splitFraction > 0f) {
                    val spaceIndex = row.indexOfFirst { it.code == SPACE_KEY_CODE }
                    val sideKeys = row.filterIndexed { index, _ -> index != spaceIndex }
                    val leftKeys = row.take(spaceIndex)
                    val rightKeys = row.drop(spaceIndex + 1)
                    val spaceKeyWeight = 2f * (splitFraction + 0.15f) / (1f - splitFraction - 0.15f)
                    Row(rowModifier, horizontalArrangement = keySpacing) {
                        Row(Modifier.weight(1f).fillMaxHeight(), horizontalArrangement = keySpacing) {
                            KeyboardRowKeys(leftKeys, keys)
                        }
                        KeyboardRowKeys(listOf(row[spaceIndex]), keys, spaceKeyWeight)
                        Row(Modifier.weight(1f).fillMaxHeight(), horizontalArrangement = keySpacing) {
                            KeyboardRowKeys(rightKeys, keys)
                        }
                    }
                } else {
                    Row(rowModifier, horizontalArrangement = keySpacing) {
                        KeyboardRowKeys(row, keys)
                    }
                }
            }
        }
    }
}

/** Assigns a key crossed by the midline to the side containing most of its width. */
private fun pcKeyRowSplitIndex(keys: List<PcKey>, rowWidth: Dp): Int {
    val spacing = 3.dp
    val totalWeight = keys.sumOf { it.weight.toDouble() }.toFloat()
    val weightedWidth = (rowWidth - spacing * (keys.size - 1)).coerceAtLeast(0.dp)
    val midpoint = rowWidth / 2
    var position = 0.dp

    keys.forEachIndexed { index, key ->
        val keyWidth = weightedWidth * (key.weight / totalWeight)
        // An exact tie goes left, keeping the key intact on one side.
        if (position + keyWidth / 2 > midpoint) return index
        position += keyWidth + spacing
    }
    return keys.size
}

@Composable
private fun RowScope.KeyboardRowKeys(
    row: List<PcKey>,
    keys: PcKeyboardState,
    spaceWeight: Float? = null,
) {
    val shifted = keys.shifted
    val capsOn = keys.capsOn
    row.forEach { pcKey ->
        key(pcKey.code) {
            val modifierState = keys.modifiers[pcKey.code]
            val label = when {
                shifted && pcKey.shifted != null -> pcKey.shifted
                pcKey.label.length == 1 && pcKey.label[0].isLetter() && (shifted xor capsOn) -> pcKey.label.uppercase()
                else -> pcKey.label
            }
            KeyboardKey(
                label = label,
                weight = if (pcKey.code == SPACE_KEY_CODE) spaceWeight ?: pcKey.weight else pcKey.weight,
                lit = modifierState != null || (pcKey.code == 58 && capsOn),
                locked = modifierState == ModifierState.LOCKED,
                onDown = { keys.press(pcKey.code) },
                onUp = { keys.release(pcKey.code) },
            )
        }
    }
}

@Composable
private fun RowScope.KeyboardKey(
    label: String,
    weight: Float,
    lit: Boolean,
    locked: Boolean,
    onDown: () -> Unit,
    onUp: () -> Unit,
) {
    var pressed by remember { mutableStateOf(false) }
    val currentDown by rememberUpdatedState(onDown)
    val currentUp by rememberUpdatedState(onUp)
    val shape = RoundedCornerShape(7.dp)
    val fill by animateColorAsState(
        when {
            pressed -> Color(0xFF536575)
            lit && locked -> Color(0xFF405466)
            lit -> Color(0xFF354654)
            else -> Color(0xFF28323B)
        },
        animationSpec = tween(if (pressed) 40 else 160),
        label = "key fill",
    )
    Box(
        modifier = Modifier.weight(weight).fillMaxHeight()
            .background(fill, shape)
            .border(
                1.dp,
                if (lit) Color(0xCC90CAF9) else Color(0x44FFFFFF),
                shape,
            )
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown().consume()
                    pressed = true
                    currentDown()
                    try {
                        waitForUpOrCancellation()?.consume()
                    } finally {
                        pressed = false
                        currentUp()
                    }
                }
            }
            .semantics(mergeDescendants = true) {
                role = Role.Button
                onClick {
                    currentDown()
                    currentUp()
                    true
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            fontSize = if (label.length > 3) 9.sp else if (label.length > 1) 11.sp else 15.sp,
            fontWeight = FontWeight.SemiBold,
            color = Color.White,
            textAlign = TextAlign.Center,
            maxLines = 1,
        )
    }
}

@Composable
private fun KeyboardHeaderButton(label: String, onClick: () -> Unit, selected: Boolean? = null) {
    Box(
        modifier = Modifier.fillMaxHeight()
            .background(
                if (selected == true) Color(0x446FA8FF) else Color(0x1FFFFFFF),
                RoundedCornerShape(7.dp),
            )
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { selected?.let { this.selected = it } }
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
    }
}
