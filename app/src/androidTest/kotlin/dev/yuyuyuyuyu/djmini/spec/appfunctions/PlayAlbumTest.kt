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
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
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

    private fun silentFlac(tags: Map<String, String>): ByteArray {
        val streamInfo =
            ByteBuffer
                .allocate(34)
                .putShort(FLAC_BLOCK_SIZE.toShort())
                .putShort(FLAC_BLOCK_SIZE.toShort())
                .put(ByteArray(6))
                .putLong((SAMPLE_RATE.toLong() shl 44) or (15L shl 36) or FLAC_FRAMES.toLong() * FLAC_BLOCK_SIZE)
                .put(ByteArray(16))
                .array()
        val vendor = "DJ Mini Test".toByteArray()
        val comments = tags.map { (key, value) -> "$key=$value".toByteArray() }
        val vorbisComment =
            ByteBuffer
                .allocate(8 + vendor.size + comments.sumOf { 4 + it.size })
                .order(ByteOrder.LITTLE_ENDIAN)
                .putInt(vendor.size)
                .put(vendor)
                .putInt(comments.size)
                .apply { comments.forEach { putInt(it.size).put(it) } }
                .array()
        return ByteArrayOutputStream()
            .apply {
                write("fLaC".toByteArray())
                write(flacMetadataBlockHeader(type = 0, isLast = false, length = streamInfo.size))
                write(streamInfo)
                write(flacMetadataBlockHeader(type = 4, isLast = true, length = vorbisComment.size))
                write(vorbisComment)
                repeat(FLAC_FRAMES) { write(silentFlacFrame(number = it)) }
            }
            .toByteArray()
    }

    private fun flacMetadataBlockHeader(
        type: Int,
        isLast: Boolean,
        length: Int,
    ): ByteArray =
        byteArrayOf((type or if (isLast) 0x80 else 0).toByte(), (length shr 16).toByte(), (length shr 8).toByte(), length.toByte())

    private fun silentFlacFrame(number: Int): ByteArray {
        val header = byteArrayOf(0xFF.toByte(), 0xF8.toByte(), 0xC5.toByte(), 0x08, number.toByte())
        val verbatimSubframe = byteArrayOf(0x02) + ByteArray(FLAC_BLOCK_SIZE * Short.SIZE_BYTES)
        val frame = header + crc8(header) + verbatimSubframe
        val crc = crc16(frame)
        return frame + byteArrayOf((crc shr 8).toByte(), crc.toByte())
    }

    private fun crc8(bytes: ByteArray): Byte {
        var crc = 0
        bytes.forEach { byte ->
            crc = crc xor (byte.toInt() and 0xFF)
            repeat(8) { crc = if (crc and 0x80 != 0) (crc shl 1) xor 0x07 else crc shl 1 }
            crc = crc and 0xFF
        }
        return crc.toByte()
    }

    private fun crc16(bytes: ByteArray): Int {
        var crc = 0
        bytes.forEach { byte ->
            crc = crc xor ((byte.toInt() and 0xFF) shl 8)
            repeat(8) { crc = if (crc and 0x8000 != 0) (crc shl 1) xor 0x8005 else crc shl 1 }
            crc = crc and 0xFFFF
        }
        return crc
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

    private companion object {
        const val SAMPLE_RATE = 16_000
        const val FLAC_BLOCK_SIZE = 4096
        const val FLAC_FRAMES = 4
    }
}
