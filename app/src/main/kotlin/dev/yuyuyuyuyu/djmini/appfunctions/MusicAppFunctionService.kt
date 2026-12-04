package dev.yuyuyuyuyu.djmini.appfunctions

import android.Manifest
import android.content.pm.PackageManager
import androidx.appfunctions.AppFunctionDeclaration
import androidx.appfunctions.AppFunctionElementNotFoundException
import androidx.appfunctions.AppFunctionInvalidArgumentException
import androidx.appfunctions.AppFunctionPermissionRequiredException
import androidx.appfunctions.AppFunctionSerializable
import androidx.appfunctions.AppFunctionService
import androidx.appfunctions.AppFunctionServiceEntryPoint
import dev.yuyuyuyuyu.djmini.music.Album
import dev.yuyuyuyuyu.djmini.music.Credit
import dev.yuyuyuyuyu.djmini.music.ExcludedTitlePatterns
import dev.yuyuyuyuyu.djmini.music.MusicLibrary
import dev.yuyuyuyuyu.djmini.music.MusicPlayer
import dev.yuyuyuyuyu.djmini.music.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

@AppFunctionServiceEntryPoint(
    serviceName = "MusicAppFunctionService",
    appFunctionXmlFileName = "music_app_function_service",
)
abstract class BaseMusicAppFunctionService : AppFunctionService() {
    /**
     * Plays one song from the music files saved on this device, and then keeps playing songs on this device, each picked at
     * random from the three that sound most like the song before, without playing any song twice.
     *
     * Songs whose titles contain any text the user set in DJ Mini to skip, such as "TV Size", are never picked as next songs.
     * The song asked for still plays first even when its title contains such text.
     *
     * Matching is case-insensitive and accepts partial text. When several songs match, the song whose title is exactly the
     * given title is played; otherwise the first match in title order is played.
     *
     * To play a whole album, use playAlbum instead. To play only songs by one artist, use playArtist instead. To play only
     * songs whose music or lyrics one person wrote, use playSongwriter instead.
     *
     * @param title Text in the title of the song to play, such as "Clair de Lune". Null to match any title.
     * @param artist Text in the name of the artist of the song to play, such as "Debussy". Null to match any artist.
     * @param album Text in the title of the album of the song to play. Null to match any album.
     * @return The song that started playing first.
     */
    @AppFunctionDeclaration(isDescribedByKDoc = true)
    suspend fun playSong(
        title: String? = null,
        artist: String? = null,
        album: String? = null,
    ): PlayedSong {
        val song = findSong(title?.trim()?.ifEmpty { null }, artist?.trim()?.ifEmpty { null }, album?.trim()?.ifEmpty { null })
        MusicPlayer(this).playAndContinueWithSimilarSongs(song)
        return song.toPlayedSong()
    }

    /**
     * Plays only songs by one artist saved on this device. The first song is picked at random from the songs by the artist,
     * and each next song at random from the three songs by the artist that sound most like the song before, without playing
     * any song twice. Playback stops after every song by the artist has played.
     *
     * Songs whose titles contain any text the user set in DJ Mini to skip, such as "TV Size", are not played.
     *
     * Matching is case-insensitive. A song is played when its artist contains the given name as a whole: the name starts and
     * ends at the start or end of the artist, a space, or a punctuation mark. So songs that credit the given artist among
     * others, such as "Artist A, Artist B", are played, but songs by "Artist AB" are not played for "Artist A".
     *
     * @param artist The name of the artist whose songs to play, such as "The Beatles".
     * @return The song that started playing first.
     */
    @AppFunctionDeclaration(isDescribedByKDoc = true)
    suspend fun playArtist(artist: String): PlayedSong = playSongsCredited(Credit(role = Credit.Role.ARTIST, name = artist.trim()))

    /**
     * Plays only songs on this device whose music or lyrics were written by one songwriter, whether as composer, as lyricist,
     * or as both. The first song is picked at random from the songs by the songwriter, and each next song at random from the
     * three songs by the songwriter that sound most like the song before, without playing any song twice. Playback stops after
     * every song by the songwriter has played.
     *
     * Songs whose titles contain any text the user set in DJ Mini to skip, such as "TV Size", are not played.
     *
     * Only the composer and the lyricist of each song are matched, not its artist. To play songs that one artist performs,
     * use playArtist instead.
     *
     * Matching is case-insensitive. A song is played when its composer or its lyricist contains the given name as a whole: the
     * name starts and ends at the start or end of the credit, a space, or a punctuation mark. So songs that credit the given
     * songwriter among others, such as "Writer A, Writer B", are played, but songs by "Writer AB" are not played for
     * "Writer A".
     *
     * @param songwriter The name of the composer or lyricist whose songs to play, such as "Joe Hisaishi" or "Yu Aku".
     * @return The song that started playing first.
     */
    @AppFunctionDeclaration(isDescribedByKDoc = true)
    suspend fun playSongwriter(songwriter: String): PlayedSong =
        playSongsCredited(Credit(role = Credit.Role.SONGWRITER, name = songwriter.trim()))

    /**
     * Plays every song of one album saved on this device in track order, and stops after the last song of the album.
     *
     * Matching is case-insensitive and accepts partial text. When several albums match, the album whose title is exactly the
     * given title is played; otherwise the first match in title order is played.
     *
     * @param album Text in the title of the album to play, such as "Abbey Road".
     * @param artist Text in the name of the artist of the album to play, such as "The Beatles". Null to match any artist.
     * @return The album that started playing.
     */
    @AppFunctionDeclaration(isDescribedByKDoc = true)
    suspend fun playAlbum(
        album: String,
        artist: String? = null,
    ): PlayedAlbum {
        val found = findAlbum(album.trim(), artist?.trim()?.ifEmpty { null })
        MusicPlayer(this).playToTheEnd(found)
        return PlayedAlbum(title = found.title, artist = found.artist, songs = found.songs.map { it.toPlayedSong() })
    }

    private suspend fun findAlbum(
        title: String,
        artist: String?,
    ): Album {
        if (title.isEmpty()) throw AppFunctionInvalidArgumentException("Give the title of the album.")
        requireMusicAccess()
        return withContext(Dispatchers.IO) { MusicLibrary(this@BaseMusicAppFunctionService).findAlbum(title, artist) }
            ?: throw AppFunctionElementNotFoundException("No album on this device matches the given title and artist.")
    }

    private suspend fun playSongsCredited(credit: Credit): PlayedSong {
        val firstSong = withoutExcludedTitles(songs = findSongsCredited(credit), role = credit.role).random()
        MusicPlayer(this).playAndContinueWithSimilarSongsCredited(credit = credit, firstSong = firstSong)
        return firstSong.toPlayedSong()
    }

    private suspend fun findSongsCredited(credit: Credit): List<Song> {
        val role = credit.role.name.lowercase()
        if (credit.name.isEmpty()) throw AppFunctionInvalidArgumentException("Give the name of the $role.")
        requireMusicAccess()
        return withContext(Dispatchers.IO) { MusicLibrary(this@BaseMusicAppFunctionService).songsCredited(credit) }
            .ifEmpty { throw AppFunctionElementNotFoundException("No song on this device is by the given $role.") }
    }

    private suspend fun withoutExcludedTitles(
        songs: List<Song>,
        role: Credit.Role,
    ): List<Song> {
        val excludedTitlePatterns = ExcludedTitlePatterns(this).all.first()
        return songs.filterNot { it.titleContainsAnyOf(excludedTitlePatterns) }.ifEmpty {
            throw AppFunctionElementNotFoundException(
                "Every song on this device by the given ${role.name.lowercase()} has a title that the user set DJ Mini to skip.",
            )
        }
    }

    private suspend fun findSong(
        title: String?,
        artist: String?,
        album: String?,
    ): Song {
        if (title == null && artist == null && album == null) {
            throw AppFunctionInvalidArgumentException("Give at least one of title, artist, or album.")
        }
        requireMusicAccess()
        return withContext(Dispatchers.IO) { MusicLibrary(this@BaseMusicAppFunctionService).findSong(title, artist, album) }
            ?: throw AppFunctionElementNotFoundException("No song on this device matches the given title, artist, and album.")
    }

    private fun requireMusicAccess() {
        if (checkSelfPermission(Manifest.permission.READ_MEDIA_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            throw AppFunctionPermissionRequiredException(
                "DJ Mini is not allowed to read music files. Open DJ Mini and allow access to music.",
            )
        }
    }

    private fun Song.toPlayedSong(): PlayedSong = PlayedSong(title = title, artist = artist, album = album)
}

/** A song that DJ Mini started playing. */
@AppFunctionSerializable(isDescribedByKDoc = true)
data class PlayedSong(
    /** The title of the song. */
    val title: String,
    /** The name of the artist, or null when the music file does not name one. */
    val artist: String?,
    /** The title of the album, or null when the music file does not name one. */
    val album: String?,
)

/** An album that DJ Mini started playing. */
@AppFunctionSerializable(isDescribedByKDoc = true)
data class PlayedAlbum(
    /** The title of the album. */
    val title: String,
    /** The name of the artist of the album, or null when the music files do not name one artist. */
    val artist: String?,
    /** The songs of the album in the order they play. */
    val songs: List<PlayedSong>,
)
