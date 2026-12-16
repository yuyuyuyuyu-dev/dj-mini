package dev.yuyuyuyuyu.djmini.nonspec.appfunctions

import android.Manifest
import android.content.ComponentName
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import androidx.appfunctions.AppFunctionData
import androidx.appfunctions.AppFunctionElementNotFoundException
import androidx.appfunctions.AppFunctionInvalidArgumentException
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
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

@RunWith(AndroidJUnit4::class)
class PlayAlbumTest {
    @get:Rule
    val grantPermissionRule: GrantPermissionRule = GrantPermissionRule.grant(Manifest.permission.READ_MEDIA_AUDIO)

    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private val manager = AppFunctionManager.getInstance(context)!!
    private val insertedSongs = mutableListOf<Uri>()

    @After
    fun tearDown() =
        runBlocking {
            withMediaController { it.stop() }
            insertedSongs.forEach { context.contentResolver.delete(it, null, null) }
        }

    @Test
    fun shouldPlayTheAlbumWhoseTitleMatchesIgnoringCase() =
        runBlocking {
            // Arrange
            val album = "DJ Mini Test Album ${UUID.randomUUID()}"
            insertSong(title = "Opening $album", tags = mapOf("ALBUM" to album))
            val request = playAlbumRequest("album" to album.lowercase())

            // Act
            val response = manager.executeAppFunction(request)

            // Assert
            assertEquals(expected = album, actual = response.playedAlbum().title)
        }

    @Test
    fun shouldPlayAnAlbumWhoseTitleContainsTheGivenText() =
        runBlocking {
            // Arrange
            val id = UUID.randomUUID()
            val album = "Greatest Hits $id"
            insertSong(title = "Opening $id", tags = mapOf("ALBUM" to album))
            val request = playAlbumRequest("album" to "Hits $id")

            // Act
            val response = manager.executeAppFunction(request)

            // Assert
            assertEquals(expected = album, actual = response.playedAlbum().title)
        }

    @Test
    fun shouldPlayTheAlbumWhoseTitleIsExactlyTheGivenTitleWhenSeveralAlbumsMatch() =
        runBlocking {
            // Arrange
            val id = UUID.randomUUID()
            val album = "Live $id"
            insertSong(title = "Acoustic Opening $id", tags = mapOf("ALBUM" to "Acoustic $album"))
            insertSong(title = "Opening $id", tags = mapOf("ALBUM" to album))
            val request = playAlbumRequest("album" to album)

            // Act
            val response = manager.executeAppFunction(request)

            // Assert
            assertEquals(expected = album, actual = response.playedAlbum().title)
        }

    @Test
    fun shouldPlayTheFirstMatchInTitleOrderWhenNoAlbumTitleIsExactlyTheGivenTitle() =
        runBlocking {
            // Arrange
            val id = UUID.randomUUID()
            listOf("b Live $id", "A Live $id", "C Live $id").forEach { insertSong(title = "Opening of $it", tags = mapOf("ALBUM" to it)) }
            val request = playAlbumRequest("album" to "Live $id")

            // Act
            val response = manager.executeAppFunction(request)

            // Assert
            assertEquals(expected = "A Live $id", actual = response.playedAlbum().title)
        }

    @Test
    fun shouldPlayTheAlbumByTheGivenArtistWhenAlbumsByOtherArtistsHaveTheSameTitle() =
        runBlocking {
            // Arrange
            val id = UUID.randomUUID()
            val album = "Live $id"
            insertSong(title = "Opening A $id", tags = mapOf("ALBUM" to album, "ALBUMARTIST" to "Artist A $id"))
            insertSong(title = "Opening B $id", tags = mapOf("ALBUM" to album, "ALBUMARTIST" to "Artist B $id"))
            val request = playAlbumRequest("album" to album, "artist" to "artist b $id")

            // Act
            val response = manager.executeAppFunction(request)

            // Assert
            assertEquals(expected = listOf("Opening B $id"), actual = response.playedAlbum().songs.map { it.title })
        }

    @Test
    fun shouldPlayTheAlbumWhenOneOfItsSongsIsByTheGivenArtist() =
        runBlocking {
            // Arrange
            val id = UUID.randomUUID()
            val album = "DJ Mini Test Album $id"
            insertSong(title = "Opening $id", tags = mapOf("ALBUM" to album, "TRACKNUMBER" to "1", "ARTIST" to "Artist A $id"))
            insertSong(title = "Ending $id", tags = mapOf("ALBUM" to album, "TRACKNUMBER" to "2", "ARTIST" to "Artist B $id"))
            val request = playAlbumRequest("album" to album, "artist" to "Artist B $id")

            // Act
            val response = manager.executeAppFunction(request)

            // Assert
            assertEquals(expected = listOf("Opening $id", "Ending $id"), actual = response.playedAlbum().songs.map { it.title })
        }

    @Test
    fun shouldPlayTheSongsOfTheAlbumInTrackOrder() =
        runBlocking {
            // Arrange
            val album = "DJ Mini Test Album ${UUID.randomUUID()}"
            insertSong(title = "B Second $album", tags = mapOf("ALBUM" to album, "TRACKNUMBER" to "2"))
            insertSong(title = "A Third $album", tags = mapOf("ALBUM" to album, "TRACKNUMBER" to "3"))
            insertSong(title = "C First $album", tags = mapOf("ALBUM" to album, "TRACKNUMBER" to "1"))
            val request = playAlbumRequest("album" to album)

            // Act
            val response = manager.executeAppFunction(request)

            // Assert
            val trackOrder = listOf("C First $album", "B Second $album", "A Third $album")
            assertEquals(expected = trackOrder, actual = response.playedAlbum().songs.map { it.title })
            withMediaController { controller ->
                awaitMediaItemCount(controller = controller, count = trackOrder.size)
                assertEquals(expected = trackOrder, actual = queuedTitles(controller))
            }
        }

    @Test
    fun shouldStopAfterTheLastSongOfTheAlbumWithoutPlayingOtherSongs() =
        runBlocking {
            // Arrange
            val album = "DJ Mini Test Album ${UUID.randomUUID()}"
            insertSong(title = "First $album", tags = mapOf("ALBUM" to album, "TRACKNUMBER" to "1"))
            insertSong(title = "Last $album", tags = mapOf("ALBUM" to album, "TRACKNUMBER" to "2"))
            insertSong(title = "Not In The Album $album")
            val request = playAlbumRequest("album" to album)

            // Act
            manager.executeAppFunction(request)

            // Assert
            withMediaController { controller ->
                awaitMediaItemCount(controller = controller, count = 2)
                withTimeout(1.minutes) {
                    while (controller.playbackState != Player.STATE_ENDED) delay(100)
                }
                delay(5.seconds)
                assertEquals(expected = Player.STATE_ENDED, actual = controller.playbackState)
                assertEquals(expected = listOf("First $album", "Last $album"), actual = queuedTitles(controller))
                assertEquals(expected = "Last $album", actual = controller.mediaMetadata.title.toString())
            }
        }

    @Test
    fun shouldReturnTheAlbumArtistAsTheArtistOfTheAlbum() =
        runBlocking {
            // Arrange
            val id = UUID.randomUUID()
            val album = "DJ Mini Test Album $id"
            insertSong(title = "Opening $id", tags = mapOf("ALBUM" to album, "ALBUMARTIST" to "Band $id", "ARTIST" to "Singer $id"))
            val request = playAlbumRequest("album" to album)

            // Act
            val response = manager.executeAppFunction(request)

            // Assert
            assertEquals(expected = "Band $id", actual = response.playedAlbum().artist)
        }

    @Test
    fun shouldReturnTheArtistOfEverySongAsTheArtistOfTheAlbumWhenNoAlbumArtistIsNamed() =
        runBlocking {
            // Arrange
            val id = UUID.randomUUID()
            val album = "DJ Mini Test Album $id"
            insertSong(title = "Opening $id", tags = mapOf("ALBUM" to album, "ARTIST" to "Singer $id"))
            insertSong(title = "Ending $id", tags = mapOf("ALBUM" to album, "ARTIST" to "Singer $id"))
            val request = playAlbumRequest("album" to album)

            // Act
            val response = manager.executeAppFunction(request)

            // Assert
            assertEquals(expected = "Singer $id", actual = response.playedAlbum().artist)
        }

    @Test
    fun shouldReturnNoArtistOfTheAlbumWhenItsSongsAreByDifferentArtistsAndNoAlbumArtistIsNamed() =
        runBlocking {
            // Arrange
            val id = UUID.randomUUID()
            val album = "DJ Mini Test Album $id"
            insertSong(title = "Opening $id", tags = mapOf("ALBUM" to album, "ARTIST" to "Singer A $id"))
            insertSong(title = "Ending $id", tags = mapOf("ALBUM" to album, "ARTIST" to "Singer B $id"))
            val request = playAlbumRequest("album" to album)

            // Act
            val response = manager.executeAppFunction(request)

            // Assert
            assertNull(actual = response.playedAlbum().artist)
        }

    @Test
    fun shouldFailWhenNoAlbumMatches() =
        runBlocking<Unit> {
            // Arrange
            val request = playAlbumRequest("album" to "DJ Mini Missing Album ${UUID.randomUUID()}")

            // Act
            val response = manager.executeAppFunction(request)

            // Assert
            assertIs<AppFunctionElementNotFoundException>(value = (response as ExecuteAppFunctionResponse.Error).error)
        }

    @Test
    fun shouldFailWhenTheAlbumWithTheTitleIsNotByTheGivenArtist() =
        runBlocking<Unit> {
            // Arrange
            val id = UUID.randomUUID()
            val album = "DJ Mini Test Album $id"
            insertSong(title = "Opening $id", tags = mapOf("ALBUM" to album, "ALBUMARTIST" to "Artist A $id", "ARTIST" to "Artist A $id"))
            val request = playAlbumRequest("album" to album, "artist" to "Artist B $id")

            // Act
            val response = manager.executeAppFunction(request)

            // Assert
            assertIs<AppFunctionElementNotFoundException>(value = (response as ExecuteAppFunctionResponse.Error).error)
        }

    @Test
    fun shouldFailWhenNoAlbumTitleIsGiven() =
        runBlocking<Unit> {
            // Arrange
            val request = playAlbumRequest("album" to " ")

            // Act
            val response = manager.executeAppFunction(request)

            // Assert
            assertIs<AppFunctionInvalidArgumentException>(value = (response as ExecuteAppFunctionResponse.Error).error)
        }

    private suspend fun playAlbumRequest(vararg parameters: Pair<String, String>): ExecuteAppFunctionRequest {
        val playAlbum = awaitPlayAlbumRegistered()
        return ExecuteAppFunctionRequest(
            targetPackageName = context.packageName,
            functionIdentifier = playAlbum.id,
            functionParameters =
                AppFunctionData
                    .Builder(playAlbum.parameters, playAlbum.components)
                    .apply { parameters.forEach { (name, value) -> setString(name, value) } }
                    .build(),
        )
    }

    private suspend fun awaitPlayAlbumRegistered(): AppFunctionMetadata =
        withTimeout(1.minutes) {
            var playAlbum = findPlayAlbum()
            while (playAlbum == null) {
                delay(1.seconds)
                playAlbum = findPlayAlbum()
            }
            playAlbum
        }

    private suspend fun findPlayAlbum(): AppFunctionMetadata? =
        manager
            .searchAppFunctions(AppFunctionSearchSpec(packageNames = setOf(context.packageName)))
            .singleOrNull { it.id.endsWith("#playAlbum") }

    private fun ExecuteAppFunctionResponse.playedAlbum(): PlayedAlbum =
        (this as ExecuteAppFunctionResponse.Success)
            .returnValue
            .getAppFunctionData(ExecuteAppFunctionResponse.Success.PROPERTY_RETURN_VALUE)!!
            .deserialize(PlayedAlbum::class.java)

    private fun queuedTitles(controller: MediaController): List<String> =
        List(controller.mediaItemCount) {
            controller
                .getMediaItemAt(it)
                .mediaMetadata
                .title
                .toString()
        }

    private suspend fun awaitMediaItemCount(
        controller: MediaController,
        count: Int,
    ) {
        withTimeout(1.minutes) {
            while (controller.mediaItemCount < count) delay(100)
        }
    }

    private fun insertSong(
        title: String,
        tags: Map<String, String> = emptyMap(),
    ) {
        val resolver = context.contentResolver
        val values =
            ContentValues().apply {
                put(MediaStore.Audio.Media.DISPLAY_NAME, "$title ${UUID.randomUUID()}.flac")
                put(MediaStore.Audio.Media.MIME_TYPE, "audio/flac")
                put(MediaStore.Audio.Media.RELATIVE_PATH, "Music/DJ Mini Test")
                put(MediaStore.Audio.Media.IS_PENDING, 1)
            }
        val uri = resolver.insert(MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY), values)!!
        insertedSongs += uri
        resolver.openOutputStream(uri)!!.use { it.write(silentFlac(tags = mapOf("TITLE" to title) + tags)) }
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
