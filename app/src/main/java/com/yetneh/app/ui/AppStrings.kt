package com.yetneh.app.ui

import com.yetneh.app.model.AppLanguageMode
import com.yetneh.app.model.AppTab

/** Small helper for respecting the in-app EN / አማ / አማርኛ setting in Compose UI. */
object AppStrings {

    fun tab(tab: AppTab, mode: AppLanguageMode): String = when (mode) {
        AppLanguageMode.AMHARIC -> tab.amharic
        AppLanguageMode.ENGLISH, AppLanguageMode.MIX -> tab.label
    }

    fun ghostPill(isGhostMode: Boolean, mode: AppLanguageMode): String = when (mode) {
        AppLanguageMode.AMHARIC -> if (isGhostMode) "ተደብቄያለሁ" else "አለሁ"
        AppLanguageMode.ENGLISH -> if (isGhostMode) "Ghost" else "Visible"
        AppLanguageMode.MIX -> if (isGhostMode) "Ghost · ተደብቄያለሁ" else "አለሁ"
    }
}
