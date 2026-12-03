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
    fun namesCreditedAs(role: Credit.Role): String? =
        when (role) {
            Credit.Role.ARTIST -> artist
            Credit.Role.COMPOSER -> composer
            Credit.Role.LYRICIST -> lyricist
        }
}
