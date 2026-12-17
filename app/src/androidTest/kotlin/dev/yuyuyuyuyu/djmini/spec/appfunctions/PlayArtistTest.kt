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
import dev.yuyuyuyuyu.djmini.appfunctions.PlayedSong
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
class PlayArtistTest {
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
    fun shouldPlayEverySongByTheArtistThatIsAskedForOnceAndThenStop() =
        runBlocking {
            // Arrange
            val id = UUID.randomUUID()
            val askedFor = "DJ Mini Test Artist $id"
            val songsByArtist = listOf("Opening $id", "Interlude $id", "Ending $id")
            songsByArtist.forEach { insertSong(title = it, artist = askedFor) }
            insertSong(title = "Other Artist Song $id", artist = "DJ Mini Other Test Artist $id")
            val manager = AppFunctionManager.getInstance(context)!!
            val playArtist = awaitPlayArtistRegistered(manager)
            val request =
                ExecuteAppFunctionRequest(
                    targetPackageName = context.packageName,
                    functionIdentifier = playArtist.id,
                    functionParameters =
                        AppFunctionData
                            .Builder(playArtist.parameters, playArtist.components)
                            .setString("artist", askedFor)
                            .build(),
                )

            // Act
            val response = manager.executeAppFunction(request)

            // Assert
            val playedSong = response.playedSong()
            assertEquals(expected = askedFor, actual = playedSong.artist)
            withMediaController { controller ->
                withTimeout(5.minutes) {
                    while (controller.mediaItemCount < songsByArtist.size || controller.playbackState != Player.STATE_ENDED) delay(100)
                }
                delay(5.seconds)
                val playedTitles = List(controller.mediaItemCount) { controller.getMediaItemAt(it).mediaMetadata.title.toString() }
                assertEquals(expected = playedSong.title, actual = playedTitles.first())
                assertEquals(expected = songsByArtist.sorted(), actual = playedTitles.sorted())
                assertEquals(expected = Player.STATE_ENDED, actual = controller.playbackState)
            }
        }

    private suspend fun awaitPlayArtistRegistered(manager: AppFunctionManager): AppFunctionMetadata =
        withTimeout(1.minutes) {
            var playArtist = findPlayArtist(manager)
            while (playArtist == null) {
                delay(1.seconds)
                playArtist = findPlayArtist(manager)
            }
            playArtist
        }

    private suspend fun findPlayArtist(manager: AppFunctionManager): AppFunctionMetadata? =
        manager
            .searchAppFunctions(AppFunctionSearchSpec(packageNames = setOf(context.packageName)))
            .singleOrNull { it.id.endsWith("#playArtist") }

    private fun ExecuteAppFunctionResponse.playedSong(): PlayedSong =
        (this as ExecuteAppFunctionResponse.Success)
            .returnValue
            .getAppFunctionData(ExecuteAppFunctionResponse.Success.PROPERTY_RETURN_VALUE)!!
            .deserialize(PlayedSong::class.java)

    private fun insertSong(
        title: String,
        artist: String,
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
        resolver.openOutputStream(uri)!!.use { it.write(silentFlac(tags = mapOf("TITLE" to title, "ARTIST" to artist))) }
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
