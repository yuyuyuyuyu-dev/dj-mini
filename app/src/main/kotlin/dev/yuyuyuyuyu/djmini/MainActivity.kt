package dev.yuyuyuyuyu.djmini

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.yuyuyuyuyu.djmini.settings.WallpaperColorsSetting
import dev.yuyuyuyuyu.djmini.ui.theme.DjMiniTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        enableEdgeToEdge()
        val wallpaperColorsSetting = WallpaperColorsSetting(context = this)
        setContent {
            val useWallpaperColors by wallpaperColorsSetting.enabled.collectAsStateWithLifecycle(initialValue = null)
            useWallpaperColors?.let {
                DjMiniTheme(useWallpaperColors = it) {
                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        color = MaterialTheme.colorScheme.background,
                    ) {
                        MainNavigation()
                    }
                }
            }
        }
    }
}
