package dev.yuyuyuyuyu.djmini.music

import android.provider.MediaStore.Audio.Media

data class Credit(
    val role: Role,
    val name: String,
) {
    enum class Role(
        val column: String,
    ) {
        ARTIST(Media.ARTIST),
        COMPOSER(Media.COMPOSER),
        LYRICIST(Media.WRITER),
    }
}
