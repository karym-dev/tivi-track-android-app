package com.tivitrack.app.data.cache

import android.content.Context
import com.tivitrack.app.data.local.dao.HomeCacheDao
import com.tivitrack.app.data.local.entity.HomeCacheEntity
import com.tivitrack.app.data.remote.TmdbImageUtils
import com.tivitrack.app.domain.model.HomeFeedData
import java.io.File
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request

enum class HomeImageKind(val prefix: String) {
    POSTER("poster"),
    BACKDROP("backdrop"),
    LOGO("logo")
}

data class CachedHomeSnapshot(
    val feed: HomeFeedData,
    val lastDailySyncMillis: Long,
    val lastWeeklySyncMillis: Long
)

class HomeCacheManager(
    context: Context,
    private val homeCacheDao: HomeCacheDao
) {
    private val cacheDir = File(context.applicationContext.filesDir, CACHE_FOLDER_NAME)
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun readSnapshot(): CachedHomeSnapshot? = withContext(Dispatchers.IO) {
        val entity = homeCacheDao.getCacheOnce() ?: return@withContext null
        try {
            val feed = json.decodeFromString<HomeFeedData>(entity.payloadJson)
            CachedHomeSnapshot(
                feed = feed,
                lastDailySyncMillis = entity.lastDailySyncMillis,
                lastWeeklySyncMillis = entity.lastWeeklySyncMillis
            )
        } catch (_: Exception) {
            null
        }
    }

    fun resolveLocalFile(kind: HomeImageKind, tmdbPath: String?): File? {
        if (tmdbPath.isNullOrBlank()) return null
        val file = File(cacheDir, buildFileName(kind, tmdbPath))
        return file.takeIf { it.exists() && it.length() > 0L }
    }

    suspend fun commitSnapshotAtomically(
        feed: HomeFeedData,
        lastDailySyncMillis: Long,
        lastWeeklySyncMillis: Long
    ) = withContext(Dispatchers.IO) {
        if (!cacheDir.exists() && !cacheDir.mkdirs()) {
            throw IOException("No se pudo crear el directorio de caché home_cache.")
        }

        val imageTargets = collectImageTargets(feed)
        val expectedNames = imageTargets.mapTo(HashSet()) { (kind, path) ->
            buildFileName(kind, path)
        }

        val pendingDownloads = imageTargets.filter { (kind, path) ->
            val targetFile = File(cacheDir, buildFileName(kind, path))
            !targetFile.exists() || targetFile.length() == 0L
        }

        val stagedFiles = mutableListOf<Pair<File, File>>()
        try {
            val semaphore = Semaphore(MAX_CONCURRENT_IMAGE_DOWNLOADS)
            coroutineScope {
                pendingDownloads.map { (kind, path) ->
                    async {
                        semaphore.withPermit {
                            val finalFile = File(cacheDir, buildFileName(kind, path))
                            val tempFile = File(cacheDir, "${finalFile.name}.tmp")
                            val url = resolveRemoteUrl(kind, path)
                            runCatching {
                                downloadToFile(url, tempFile)
                            }.onSuccess {
                                synchronized(stagedFiles) {
                                    stagedFiles.add(tempFile to finalFile)
                                }
                            }.onFailure { error ->
                                if (tempFile.exists()) {
                                    tempFile.delete()
                                }
                                if (error is CancellationException) {
                                    throw error
                                }
                            }
                        }
                    }
                }.awaitAll()
            }

            stagedFiles.forEach { (tempFile, finalFile) ->
                if (finalFile.exists()) {
                    finalFile.delete()
                }
                if (!tempFile.renameTo(finalFile) && tempFile.exists()) {
                    tempFile.delete()
                }
            }

            val payloadJson = json.encodeToString(feed)
            homeCacheDao.upsertCache(
                HomeCacheEntity(
                    id = HomeCacheEntity.SINGLETON_ID,
                    payloadJson = payloadJson,
                    lastDailySyncMillis = lastDailySyncMillis,
                    lastWeeklySyncMillis = lastWeeklySyncMillis
                )
            )

            cacheDir.listFiles()?.forEach { file ->
                if (file.isFile && file.name !in expectedNames) {
                    file.delete()
                }
            }
        } catch (e: Exception) {
            cleanupTempFiles(stagedFiles)
            throw e
        }
    }

    private fun collectImageTargets(feed: HomeFeedData): List<Pair<HomeImageKind, String>> {
        val uniqueTargets = LinkedHashSet<Pair<HomeImageKind, String>>()
        feed.heroItems.forEach { hero ->
            hero.backdropPath?.takeIf { it.isNotBlank() }?.let {
                uniqueTargets.add(HomeImageKind.BACKDROP to it)
            }
            hero.logoPath?.takeIf { it.isNotBlank() }?.let {
                uniqueTargets.add(HomeImageKind.LOGO to it)
            }
        }
        listOfNotNull(feed.featuredRandomMovie, feed.featuredRandomTv).forEach { showcase ->
            if (showcase.backdropPath.isNotBlank()) {
                uniqueTargets.add(HomeImageKind.BACKDROP to showcase.backdropPath)
            }
            showcase.logoPath?.takeIf { it.isNotBlank() }?.let {
                uniqueTargets.add(HomeImageKind.LOGO to it)
            }
        }
        val summaryLists = listOf(
            feed.trendingToday,
            feed.trendingWeek,
            feed.popularMovies,
            feed.popularTv,
            feed.nowPlayingMovies,
            feed.onTheAirTv,
            feed.topRatedMustWatchTv,
            feed.hiddenGemTv,
            feed.criticallyAcclaimedTv
        )
        summaryLists.forEach { items ->
            items.forEach { item ->
                item.posterPath?.takeIf { it.isNotBlank() }?.let {
                    uniqueTargets.add(HomeImageKind.POSTER to it)
                }
            }
        }
        return uniqueTargets.toList()
    }

    private fun resolveRemoteUrl(kind: HomeImageKind, path: String): String {
        return when (kind) {
            HomeImageKind.POSTER -> requireNotNull(TmdbImageUtils.posterUrl(path))
            HomeImageKind.BACKDROP -> requireNotNull(TmdbImageUtils.backdropUrl(path))
            HomeImageKind.LOGO -> requireNotNull(TmdbImageUtils.logoUrl(path))
        }
    }

    private fun downloadToFile(url: String, destination: File) {
        val request = Request.Builder().url(url).build()
        sharedHttpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IOException("Error descargando imagen (${response.code})")
            }
            val body = response.body ?: throw IOException("Respuesta vacía al descargar imagen.")
            destination.outputStream().use { output ->
                body.byteStream().copyTo(output)
            }
        }
    }

    private fun cleanupTempFiles(stagedFiles: List<Pair<File, File>>) {
        stagedFiles.forEach { (tempFile, _) ->
            if (tempFile.exists()) {
                tempFile.delete()
            }
        }
    }

    private fun buildFileName(kind: HomeImageKind, tmdbPath: String): String {
        val sanitized = tmdbPath.trimStart('/').replace(INVALID_FILE_CHAR_REGEX, "_")
        return "${kind.prefix}_$sanitized"
    }

    private companion object {
        const val CACHE_FOLDER_NAME = "home_cache"
        const val MAX_CONCURRENT_IMAGE_DOWNLOADS = 6
        val INVALID_FILE_CHAR_REGEX = Regex("[^A-Za-z0-9._-]")
        val sharedHttpClient: OkHttpClient by lazy { OkHttpClient.Builder().build() }
    }
}
