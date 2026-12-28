package dev.yuyuyuyuyu.djmini.spec.playback

import android.content.ContentValues
import android.net.Uri
import android.provider.MediaStore
import androidx.test.platform.app.InstrumentationRegistry
import dev.yuyuyuyuyu.djmini.spec.appfunctions.silentFlac
import dev.yuyuyuyuyu.djmini.spec.appfunctions.withMediaController
import kotlinx.coroutines.runBlocking
import org.junit.rules.ExternalResource

class SilentMusic : ExternalResource() {
    private val resolver = InstrumentationRegistry.getInstrumentation().targetContext.contentResolver
    private val songs = mutableListOf<Uri>()

    fun addAlbum(
        title: String,
        songTitles: List<String>,
    ) = songTitles.forEachIndexed { index, songTitle ->
        addSong(title = songTitle, tags = mapOf("ALBUM" to title, "TRACKNUMBER" to "${index + 1}"))
    }

    fun addSong(
        title: String,
        tags: Map<String, String> = emptyMap(),
    ) {
        val values =
            ContentValues().apply {
                put(MediaStore.Audio.Media.DISPLAY_NAME, "$title.flac")
                put(MediaStore.Audio.Media.MIME_TYPE, "audio/flac")
                put(MediaStore.Audio.Media.RELATIVE_PATH, "Music/DJ Mini Test")
                put(MediaStore.Audio.Media.IS_PENDING, 1)
            }
        val uri = resolver.insert(MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY), values)!!
        songs += uri
        resolver.openOutputStream(uri)!!.use { it.write(silentFlac(tags = tags + ("TITLE" to title), seconds = 30)) }
        resolver.update(uri, ContentValues().apply { put(MediaStore.Audio.Media.IS_PENDING, 0) }, null, null)
    }

    override fun after() {
        runBlocking { withMediaController { it.stop() } }
        songs.forEach { resolver.delete(it, null, null) }
    }
}
