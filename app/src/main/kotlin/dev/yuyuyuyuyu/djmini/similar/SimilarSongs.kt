package dev.yuyuyuyuyu.djmini.similar

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import dev.yuyuyuyuyu.djmini.music.MusicLibrary
import dev.yuyuyuyuyu.djmini.music.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.sqrt

class SimilarSongs(
    private val context: Context,
) {
    suspend fun pickNext(
        songId: Long,
        excludedSongIds: Set<Long>,
        excludedTitlePatterns: Set<String>,
    ): Song? {
        val ranked = rankBySimilarity(songId) { it != songId && it !in excludedSongIds }
        val library = MusicLibrary(context)
        val candidates =
            withContext(Dispatchers.IO) {
                ranked
                    .asSequence()
                    .mapNotNull { library.findSong(it) }
                    .filterNot { it.titleContainsAnyOf(excludedTitlePatterns) }
                    .take(CANDIDATES)
                    .toList()
            }
        return candidates.randomOrNull()
    }

    suspend fun pickNextAmong(
        songId: Long,
        candidates: List<Song>,
    ): Song? {
        val candidatesById = candidates.associateBy { it.id }
        return rankBySimilarity(songId) { it in candidatesById }
            .take(CANDIDATES)
            .randomOrNull()
            ?.let { candidatesById.getValue(it) }
    }

    private suspend fun rankBySimilarity(
        songId: Long,
        isCandidate: (Long) -> Boolean,
    ): List<Long> {
        val vectors = if (hasMusicAccess()) SongIndex(context).allVectors() else emptyMap()
        val vector = vectors[songId] ?: return emptyList()
        return withContext(Dispatchers.Default) {
            vectors
                .filterKeys(isCandidate)
                .map { (id, candidate) -> id to cosineSimilarity(vector, candidate) }
                .sortedByDescending { (_, similarity) -> similarity }
                .map { (id, _) -> id }
        }
    }

    private fun hasMusicAccess(): Boolean =
        context.checkSelfPermission(Manifest.permission.READ_MEDIA_AUDIO) == PackageManager.PERMISSION_GRANTED

    private fun cosineSimilarity(
        a: FloatArray,
        b: FloatArray,
    ): Double {
        var dot = 0.0
        var normA = 0.0
        var normB = 0.0
        for (i in a.indices) {
            dot += a[i] * b[i]
            normA += a[i] * a[i]
            normB += b[i] * b[i]
        }
        return if (normA == 0.0 || normB == 0.0) 0.0 else dot / sqrt(normA * normB)
    }

    private companion object {
        const val CANDIDATES = 3
    }
}
