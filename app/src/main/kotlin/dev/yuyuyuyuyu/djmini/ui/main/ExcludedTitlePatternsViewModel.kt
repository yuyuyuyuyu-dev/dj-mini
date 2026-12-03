package dev.yuyuyuyuyu.djmini.ui.main

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.yuyuyuyuyu.djmini.music.ExcludedTitlePatterns
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ExcludedTitlePatternsViewModel(
    private val excludedTitlePatterns: ExcludedTitlePatterns,
) : ViewModel() {
    val patterns: StateFlow<List<String>> =
        excludedTitlePatterns.all
            .map { it.sortedWith(String.CASE_INSENSITIVE_ORDER) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun add(pattern: String) {
        viewModelScope.launch { excludedTitlePatterns.add(pattern) }
    }

    fun remove(pattern: String) {
        viewModelScope.launch { excludedTitlePatterns.remove(pattern) }
    }
}
