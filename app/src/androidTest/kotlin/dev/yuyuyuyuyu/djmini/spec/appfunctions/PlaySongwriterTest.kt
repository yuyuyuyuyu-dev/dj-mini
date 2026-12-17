package dev.yuyuyuyuyu.djmini.spec.appfunctions

import android.Manifest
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
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.rule.GrantPermissionRule
import dev.yuyuyuyuyu.djmini.appfunctions.PlayedSong
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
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
class PlaySongwriterTest {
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
    fun shouldPlayEverySongWhoseMusicOrLyricsTheSongwriterThatIsAskedForWroteOnceAndThenStop() =
        runBlocking {
            // Arrange
            val id = UUID.randomUUID()
            val askedFor = "DJ Mini Test Songwriter $id"
            val otherSongwriter = "DJ Mini Other Test Songwriter $id"
            val songsBySongwriter =
                mapOf(
                    "Music $id" to mapOf("COMPOSER" to askedFor, "LYRICIST" to otherSongwriter),
                    "Lyrics $id" to mapOf("COMPOSER" to otherSongwriter, "LYRICIST" to askedFor),
                    "Both $id" to mapOf("COMPOSER" to askedFor, "LYRICIST" to askedFor),
                )
            songsBySongwriter.forEach { (title, credits) -> insertSong(title = title, credits = credits) }
            insertSong(title = "Other Songwriter Song $id", credits = mapOf("COMPOSER" to otherSongwriter, "LYRICIST" to otherSongwriter))
            val manager = AppFunctionManager.getInstance(context)!!
            val playSongwriter = awaitPlaySongwriterRegistered(manager)
            val request =
                ExecuteAppFunctionRequest(
                    targetPackageName = context.packageName,
                    functionIdentifier = playSongwriter.id,
                    functionParameters =
                        AppFunctionData
                            .Builder(playSongwriter.parameters, playSongwriter.components)
                            .setString("songwriter", askedFor)
                            .build(),
                )

            // Act
            val response = manager.executeAppFunction(request)

            // Assert
            val playedSong = response.playedSong()
            withMediaController { controller ->
                withTimeout(5.minutes) {
                    while (controller.mediaItemCount < songsBySongwriter.size || controller.playbackState != Player.STATE_ENDED) {
                        delay(100)
                    }
                }
                delay(5.seconds)
                val playedTitles = List(controller.mediaItemCount) { controller.getMediaItemAt(it).mediaMetadata.title.toString() }
                assertEquals(expected = playedSong.title, actual = playedTitles.first())
                assertEquals(expected = songsBySongwriter.keys.sorted(), actual = playedTitles.sorted())
                assertEquals(expected = Player.STATE_ENDED, actual = controller.playbackState)
            }
        }

    private suspend fun awaitPlaySongwriterRegistered(manager: AppFunctionManager): AppFunctionMetadata =
        withTimeout(1.minutes) {
            var playSongwriter = findPlaySongwriter(manager)
            while (playSongwriter == null) {
                delay(1.seconds)
                playSongwriter = findPlaySongwriter(manager)
            }
            playSongwriter
        }

    private suspend fun findPlaySongwriter(manager: AppFunctionManager): AppFunctionMetadata? =
        manager
            .searchAppFunctions(AppFunctionSearchSpec(packageNames = setOf(context.packageName)))
            .singleOrNull { it.id.endsWith("#playSongwriter") }

    private fun ExecuteAppFunctionResponse.playedSong(): PlayedSong =
        (this as ExecuteAppFunctionResponse.Success)
            .returnValue
            .getAppFunctionData(ExecuteAppFunctionResponse.Success.PROPERTY_RETURN_VALUE)!!
            .deserialize(PlayedSong::class.java)

    private fun insertSong(
        title: String,
        credits: Map<String, String>,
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
        resolver.openOutputStream(uri)!!.use { it.write(silentFlac(tags = mapOf("TITLE" to title) + credits)) }
        resolver.update(uri, ContentValues().apply { put(MediaStore.Audio.Media.IS_PENDING, 0) }, null, null)
    }
}
