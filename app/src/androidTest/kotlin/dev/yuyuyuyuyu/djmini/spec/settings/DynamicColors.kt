package dev.yuyuyuyuyu.djmini.spec.settings

import android.content.Context
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.ui.graphics.toArgb

fun dynamicColors(context: Context): Set<Int> {
    val colorScheme =
        if (context.resources.configuration.isNightModeActive) {
            dynamicDarkColorScheme(context)
        } else {
            dynamicLightColorScheme(context)
        }
    return setOf(colorScheme.background.toArgb(), colorScheme.surfaceContainer.toArgb(), colorScheme.primary.toArgb())
}
