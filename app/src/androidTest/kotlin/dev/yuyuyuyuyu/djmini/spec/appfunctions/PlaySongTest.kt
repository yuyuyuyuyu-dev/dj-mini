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
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.UUID
import kotlin.math.PI
import kotlin.math.sin
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

@RunWith(AndroidJUnit4::class)
class PlaySongTest {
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
    fun shouldPlayTheSongThatIsAskedForFirstAndThenSimilarSongsUntilNoneAreLeft() =
        runBlocking {
            // Arrange
            val id = UUID.randomUUID()
            val askedFor = "Tone 440 Hz $id"
            val others = listOf("Tone 445 Hz $id", "Tone 450 Hz $id")
            insertSong(title = askedFor, frequency = 440.0)
            insertSong(title = others[0], frequency = 445.0)
            insertSong(title = others[1], frequency = 450.0)
            val manager = AppFunctionManager.getInstance(context)!!
            val playSong = awaitPlaySongRegistered(manager)
            val request =
                ExecuteAppFunctionRequest(
                    targetPackageName = context.packageName,
                    functionIdentifier = playSong.id,
                    functionParameters =
                        AppFunctionData
                            .Builder(playSong.parameters, playSong.components)
                            .setString("title", askedFor)
                            .build(),
                )

            // Act
            val response = manager.executeAppFunction(request)

            // Assert
            assertEquals(expected = askedFor, actual = response.playedSong().title)
            withMediaController { controller ->
                withTimeout(5.minutes) {
                    while (controller.mediaItemCount < 1 + others.size || controller.playbackState != Player.STATE_ENDED) delay(100)
                }
                delay(5.seconds)
                val playedTitles = List(controller.mediaItemCount) { controller.getMediaItemAt(it).mediaMetadata.title.toString() }
                assertEquals(expected = askedFor, actual = playedTitles.first())
                assertEquals(expected = others.sorted(), actual = playedTitles.drop(1).sorted())
                assertEquals(expected = Player.STATE_ENDED, actual = controller.playbackState)
            }
        }

    private suspend fun awaitPlaySongRegistered(manager: AppFunctionManager): AppFunctionMetadata =
        withTimeout(1.minutes) {
            var playSong = findPlaySong(manager)
            while (playSong == null) {
                delay(1.seconds)
                playSong = findPlaySong(manager)
            }
            playSong
        }

    private suspend fun findPlaySong(manager: AppFunctionManager): AppFunctionMetadata? =
        manager
            .searchAppFunctions(AppFunctionSearchSpec(packageNames = setOf(context.packageName)))
            .singleOrNull { it.id.endsWith("#playSong") }

    private fun ExecuteAppFunctionResponse.playedSong(): PlayedSong =
        (this as ExecuteAppFunctionResponse.Success)
            .returnValue
            .getAppFunctionData(ExecuteAppFunctionResponse.Success.PROPERTY_RETURN_VALUE)!!
            .deserialize(PlayedSong::class.java)

    private fun insertSong(
        title: String,
        frequency: Double,
    ) {
        val resolver = context.contentResolver
        val values =
            ContentValues().apply {
                put(MediaStore.Audio.Media.DISPLAY_NAME, "$title.wav")
                put(MediaStore.Audio.Media.MIME_TYPE, "audio/x-wav")
                put(MediaStore.Audio.Media.RELATIVE_PATH, "Music/DJ Mini Test")
                put(MediaStore.Audio.Media.IS_PENDING, 1)
            }
        val uri = resolver.insert(MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY), values)!!
        insertedSongs += uri
        resolver.openOutputStream(uri)!!.use { it.write(toneWav(frequency = frequency, seconds = 3)) }
        resolver.update(uri, ContentValues().apply { put(MediaStore.Audio.Media.IS_PENDING, 0) }, null, null)
    }

    private fun toneWav(
        frequency: Double,
        seconds: Int,
    ): ByteArray {
        val sampleRate = 16_000
        val samples =
            ByteBuffer
                .allocate(sampleRate * seconds * Short.SIZE_BYTES)
                .order(ByteOrder.LITTLE_ENDIAN)
                .apply {
                    repeat(sampleRate * seconds) {
                        putShort((sin(2 * PI * frequency * it / sampleRate) * Short.MAX_VALUE / 2).toInt().toShort())
                    }
                }
                .array()
        val header =
            ByteBuffer
                .allocate(44)
                .order(ByteOrder.LITTLE_ENDIAN)
                .put("RIFF".toByteArray())
                .putInt(36 + samples.size)
                .put("WAVE".toByteArray())
                .put("fmt ".toByteArray())
                .putInt(16)
                .putShort(1)
                .putShort(1)
                .putInt(sampleRate)
                .putInt(sampleRate * Short.SIZE_BYTES)
                .putShort(Short.SIZE_BYTES.toShort())
                .putShort(Short.SIZE_BITS.toShort())
                .put("data".toByteArray())
                .putInt(samples.size)
                .array()
        return header + samples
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
