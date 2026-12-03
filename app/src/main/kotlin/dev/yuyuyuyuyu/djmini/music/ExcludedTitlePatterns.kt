package dev.yuyuyuyuyu.djmini.music

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.excludedTitlePatternStore by preferencesDataStore(name = "excluded_title_patterns")

class ExcludedTitlePatterns(
    context: Context,
) {
    private val store = context.applicationContext.excludedTitlePatternStore

    val all: Flow<Set<String>> = store.data.map { it[PATTERNS].orEmpty() }

    suspend fun add(pattern: String) {
        val trimmed = pattern.trim()
        if (trimmed.isEmpty()) return
        store.edit { it[PATTERNS] = it[PATTERNS].orEmpty() + trimmed }
    }

    suspend fun remove(pattern: String) {
        store.edit { it[PATTERNS] = it[PATTERNS].orEmpty() - pattern }
    }

    private companion object {
        val PATTERNS = stringSetPreferencesKey("patterns")
    }
}
