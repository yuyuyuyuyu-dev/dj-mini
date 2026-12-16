package dev.yuyuyuyuyu.djmini.music

import android.content.ContentUris
import android.os.Bundle
import androidx.core.net.toUri
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata

private const val CONTINUES_WITH_SIMILAR_SONGS = "dev.yuyuyuyuyu.djmini.CONTINUES_WITH_SIMILAR_SONGS"
private const val SIMILAR_SONGS_CREDIT_ROLE = "dev.yuyuyuyuyu.djmini.SIMILAR_SONGS_CREDIT_ROLE"
private const val SIMILAR_SONGS_CREDIT_NAME = "dev.yuyuyuyuyu.djmini.SIMILAR_SONGS_CREDIT_NAME"

fun Song.toMediaItem(): MediaItem = mediaItemBuilder().build()

fun Song.toMediaItemContinuedBySimilarSongs(credit: Credit? = null): MediaItem =
    mediaItemBuilder()
        .setRequestMetadata(
            MediaItem.RequestMetadata
                .Builder()
                .setExtras(
                    Bundle().apply {
                        putBoolean(CONTINUES_WITH_SIMILAR_SONGS, true)
                        putString(SIMILAR_SONGS_CREDIT_ROLE, credit?.role?.name)
                        putString(SIMILAR_SONGS_CREDIT_NAME, credit?.name)
                    },
                )
                .build(),
        )
        .build()

private fun Song.mediaItemBuilder(): MediaItem.Builder =
    MediaItem
        .Builder()
        .setMediaId(uri.toString())
        .setUri(uri)
        .setMediaMetadata(
            MediaMetadata
                .Builder()
                .setTitle(title)
                .setArtist(artist)
                .setAlbumTitle(album)
                .setComposer(composer)
                .setWriter(lyricist)
                .build(),
        )

val MediaItem.songId: Long
    get() = ContentUris.parseId(mediaId.toUri())

val MediaItem.continuesWithSimilarSongs: Boolean
    get() = requestMetadata.extras?.getBoolean(CONTINUES_WITH_SIMILAR_SONGS) == true

val MediaItem.similarSongsCredit: Credit?
    get() {
        val extras = requestMetadata.extras ?: return null
        val role = extras.getString(SIMILAR_SONGS_CREDIT_ROLE) ?: return null
        val name = extras.getString(SIMILAR_SONGS_CREDIT_NAME) ?: return null
        return Credit(role = Credit.Role.valueOf(role), name = name)
    }
