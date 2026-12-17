package dev.yuyuyuyuyu.djmini.spec.appfunctions

import android.Manifest
import android.content.ComponentName
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import androidx.appfunctions.AppFunctionData
import androidx.appfunctions.AppFunctionManager
import androidx.appfunctions.AppFunctionSearchSpec
import androidx.appfunctions.ExecuteAppFunctionRequest
import androidx.appfunctions.ExecuteAppFunctionResponse
import androidx.appfunctions.metadata.AppFunctionMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.rule.GrantPermissionRule
import dev.yuyuyuyuyu.djmini.appfunctions.PlayedAlbum
import dev.yuyuyuyuyu.djmini.playback.PlaybackService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.guava.await
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

@RunWith(AndroidJUnit4::class)
class PlayAlbumTest {
    @get:Rule
    val grantPermissionRule: GrantPermissionRule = GrantPermissionRule.grant(Manifest.permission.READ_MEDIA_AUDIO)

    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private val insertedSongs = mutableListOf<Uri>()

    @After
    fun tearDown() =
        runBlocking {
            withMediaController { it.stop() }
            insertedSongs.forEach { context.contentResolver.delete(it, null, null) }
        }

    @Test
    fun shouldPlayEverySongOfTheAlbumThatIsAskedForInTrackOrderAndThenStop() =
        runBlocking {
            // Arrange
            val id = UUID.randomUUID()
            val askedFor = "DJ Mini Test Album $id"
            val trackOrder = listOf("Opening $id", "Interlude $id", "Ending $id")
            insertSong(title = trackOrder[2], album = askedFor, track = 3)
            insertSong(title = trackOrder[0], album = askedFor, track = 1)
            insertSong(title = trackOrder[1], album = askedFor, track = 2)
            insertSong(title = "Other Album Song $id", album = "DJ Mini Other Test Album $id", track = 1)
            val manager = AppFunctionManager.getInstance(context)!!
            val playAlbum = awaitPlayAlbumRegistered(manager)
            val request =
                ExecuteAppFunctionRequest(
                    targetPackageName = context.packageName,
                    functionIdentifier = playAlbum.id,
                    functionParameters =
                        AppFunctionData
                            .Builder(playAlbum.parameters, playAlbum.components)
                            .setString("album", askedFor)
                            .build(),
                )

            // Act
            val response = manager.executeAppFunction(request)

            // Assert
            val playedAlbum = response.playedAlbum()
            assertEquals(expected = askedFor, actual = playedAlbum.title)
            assertEquals(expected = trackOrder, actual = playedAlbum.songs.map { it.title })
            withMediaController { controller ->
                withTimeout(1.minutes) {
                    while (controller.mediaItemCount < trackOrder.size || controller.playbackState != Player.STATE_ENDED) delay(100)
                }
                delay(5.seconds)
                val playedTitles = List(controller.mediaItemCount) { controller.getMediaItemAt(it).mediaMetadata.title.toString() }
                assertEquals(expected = trackOrder, actual = playedTitles)
                assertEquals(expected = Player.STATE_ENDED, actual = controller.playbackState)
            }
        }

    private suspend fun awaitPlayAlbumRegistered(manager: AppFunctionManager): AppFunctionMetadata =
        withTimeout(1.minutes) {
            var playAlbum = findPlayAlbum(manager)
            while (playAlbum == null) {
                delay(1.seconds)
                playAlbum = findPlayAlbum(manager)
            }
            playAlbum
        }

    private suspend fun findPlayAlbum(manager: AppFunctionManager): AppFunctionMetadata? =
        manager
            .searchAppFunctions(AppFunctionSearchSpec(packageNames = setOf(context.packageName)))
            .singleOrNull { it.id.endsWith("#playAlbum") }

    private fun ExecuteAppFunctionResponse.playedAlbum(): PlayedAlbum =
        (this as ExecuteAppFunctionResponse.Success)
            .returnValue
            .getAppFunctionData(ExecuteAppFunctionResponse.Success.PROPERTY_RETURN_VALUE)!!
            .deserialize(PlayedAlbum::class.java)

    private fun insertSong(
        title: String,
        album: String,
        track: Int,
    ) {
        val resolver = context.contentResolver
        val values =
            ContentValues().apply {
                put(MediaStore.Audio.Media.DISPLAY_NAME, "$title.flac")
                put(MediaStore.Audio.Media.MIME_TYPE, "audio/flac")
                put(MediaStore.Audio.Media.RELATIVE_PATH, "Music/DJ Mini Test")
                put(MediaStore.Audio.Media.IS_PENDING, 1)
            }
        val uri = resolver.insert(MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY), values)!!
        insertedSongs += uri
        resolver.openOutputStream(uri)!!.use {
            it.write(silentFlac(tags = mapOf("TITLE" to title, "ALBUM" to album, "TRACKNUMBER" to "$track")))
        }
        resolver.update(uri, ContentValues().apply { put(MediaStore.Audio.Media.IS_PENDING, 0) }, null, null)
    }

    private suspend fun <T> withMediaController(block: suspend (MediaController) -> T): T =
        withContext(Dispatchers.Main) {
            val token = SessionToken(context, ComponentName(context, PlaybackService::class.java))
            val controller = MediaController.Builder(context, token).buildAsync().await()
            try {
                block(controller)
            } finally {
                controller.release()
            }
        }
}
