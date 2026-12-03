package dev.yuyuyuyuyu.djmini.music

import android.net.Uri

data class Song(
    val id: Long,
    val uri: Uri,
    val title: String,
    val artist: String?,
    val album: String?,
    val composer: String?,
    val lyricist: String?,
) {
    fun namesCreditedAs(role: Credit.Role): List<String> =
        when (role) {
            Credit.Role.ARTIST -> listOfNotNull(artist)
            Credit.Role.SONGWRITER -> listOfNotNull(composer, lyricist)
        }

    fun titleContainsAnyOf(patterns: Set<String>): Boolean = patterns.any { title.contains(it, ignoreCase = true) }
}
