package dev.yuyuyuyuyu.djmini.music

import android.provider.MediaStore.Audio.Media

data class Credit(
    val role: Role,
    val name: String,
) {
    enum class Role(
        val columns: List<String>,
    ) {
        ARTIST(listOf(Media.ARTIST)),
        SONGWRITER(listOf(Media.COMPOSER, Media.WRITER)),
    }
}
