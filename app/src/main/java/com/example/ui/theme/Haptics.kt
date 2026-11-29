package com.example.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback

/**
 * Centralized Compose haptic feedback controller backed by [LocalHapticFeedback]
 * (Compose's HapticFeedback manager).
 *
 * Uses crisp micro-ticks ([HapticFeedbackType.TextHandleMove]) for frequent controls
 * (buttons, tabs, chips, switches, sliders, list taps) and firm tactile feedback
 * ([HapticFeedbackType.LongPress]) for primary actions, copy confirmations, swipe
 * triggers, long-presses, and destructive prompts.
 */
@Immutable
class ComposeHapticController(
    private val haptic: HapticFeedback
) {
    fun tap() {
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }

    fun confirm() {
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
    }

    fun heavy() {
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
    }
}

@Composable
fun rememberHapticController(): ComposeHapticController {
    val haptic = LocalHapticFeedback.current
    return remember(haptic) { ComposeHapticController(haptic) }
}
