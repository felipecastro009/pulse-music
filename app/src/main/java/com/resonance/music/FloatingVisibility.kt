package com.resonance.music

/**
 * The catalog owns the floating controls. Immersive destinations have no
 * catalog owner even if they were opened from a catalog entry.
 */
internal data class FloatingVisibilityRequest(
    val catalogTab: Int?,
    val mediaLoaded: Boolean,
    val keyboardVisible: Boolean,
    val playerProgress: Float
) {
    fun resolve(): FloatingVisibility {
        val available = catalogTab != null && !keyboardVisible
        val progress = playerProgress.coerceIn(0f, 1f)
        return FloatingVisibility(
            tab = catalogTab.takeIf { available },
            miniPlayer = available && mediaLoaded,
            navigationOpacity = if (available) 1f - progress else 0f,
            controlsInteractive = available && progress == 0f
        )
    }
}

internal data class FloatingVisibility(
    val tab: Int?,
    val miniPlayer: Boolean,
    val navigationOpacity: Float,
    val controlsInteractive: Boolean
) {
    val hasFooter get() = tab != null || miniPlayer
}
