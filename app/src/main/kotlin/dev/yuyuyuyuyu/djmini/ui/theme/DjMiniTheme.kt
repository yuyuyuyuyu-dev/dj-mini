package dev.yuyuyuyuyu.djmini.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext

@Composable
fun DjMiniTheme(
    useWallpaperColors: Boolean,
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val colorScheme =
        when {
            useWallpaperColors && darkTheme -> dynamicDarkColorScheme(context)
            useWallpaperColors -> dynamicLightColorScheme(context)
            darkTheme -> DjMiniDarkColors
            else -> DjMiniLightColors
        }
    MaterialTheme(colorScheme = colorScheme, content = content)
}
