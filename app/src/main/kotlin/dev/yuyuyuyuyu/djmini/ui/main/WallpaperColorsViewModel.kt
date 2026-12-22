package dev.yuyuyuyuyu.djmini.ui.main

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.yuyuyuyuyu.djmini.settings.WallpaperColorsSetting
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class WallpaperColorsViewModel(
    private val wallpaperColorsSetting: WallpaperColorsSetting,
) : ViewModel() {
    val enabled: StateFlow<Boolean> =
        wallpaperColorsSetting.enabled.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    fun set(enabled: Boolean) {
        viewModelScope.launch { wallpaperColorsSetting.set(enabled = enabled) }
    }
}
