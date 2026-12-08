package com.tivitrack.app.data.repository

import androidx.room.withTransaction
import com.tivitrack.app.data.local.TiviTrackDatabase
import com.tivitrack.app.data.local.entity.TrackedMediaEntity
import com.tivitrack.app.data.local.entity.UserProfileEntity
import com.tivitrack.app.data.local.entity.WatchedEpisodeEntity
import com.tivitrack.app.domain.model.EpisodeItem
import com.tivitrack.app.domain.model.LibraryMediaItem
import com.tivitrack.app.domain.model.MediaDetail
import com.tivitrack.app.domain.model.MediaType
import com.tivitrack.app.domain.model.UserProfile
import com.tivitrack.app.domain.model.WatchStatus
import com.tivitrack.app.domain.util.DateUtils
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

class LocalTrackingRepository(
    private val database: TiviTrackDatabase
) {
    private val userProfileDao = database.userProfileDao()
    private val trackedMediaDao = database.trackedMediaDao()
    private val watchedEpisodeDao = database.watchedEpisodeDao()

    val userProfile: Flow<UserProfile> = userProfileDao.observeProfile().map { entity ->
        entity.toDomainOrDefault()
    }

    suspend fun getProfileOnce(): UserProfile =
        userProfileDao.getProfileOnce().toDomainOrDefault()

    suspend fun saveUserProfile(profile: UserProfile) {
        userProfileDao.upsertProfile(
            UserProfileEntity(
                id = UserProfileEntity.SINGLETON_ID,
                name = profile.name,
                onboardingCompleted = profile.onboardingCompleted
            )
        )
    }

    suspend fun getAllTrackedMediaOnce(): List<TrackedMediaEntity> =
        trackedMediaDao.getAllTrackedMediaOnce()

    suspend fun getAllWatchedEpisodesOnce(): List<WatchedEpisodeEntity> =
        watchedEpisodeDao.getAllWatchedEpisodesOnce()

    fun observeLibrary(): Flow<List<TrackedMediaEntity>> =
        trackedMediaDao.observeLibrary()

    fun observeTrackedMedia(mediaId: Int, mediaType: MediaType): Flow<TrackedMediaEntity?> =
        trackedMediaDao.observeMedia(mediaId, mediaType)

    fun observeWatchedEpisodes(seriesId: Int): Flow<List<WatchedEpisodeEntity>> =
        watchedEpisodeDao.observeWatchedEpisodes(seriesId)

    fun observeLibraryWithProgress(): Flow<List<LibraryMediaItem>> {
        return combine(
            observeLibrary(),
            watchedEpisodeDao.observeAiredWatchedEpisodes()
        ) { mediaList, watchedAiredList ->
            val watchedCountBySeries = watchedAiredList.groupingBy { it.seriesId }.eachCount()
            mediaList.map { entity ->
                val rawWatched = if (entity.mediaType == MediaType.TV) {
                    watchedCountBySeries[entity.mediaId] ?: 0
                } else {
                    0
                }
                val clampedWatched = if (entity.airedEpisodesCount > 0) {
                    rawWatched.coerceAtMost(entity.airedEpisodesCount)
                } else {
                    rawWatched
                }

                LibraryMediaItem(
                    mediaId = entity.mediaId,
                    mediaType = entity.mediaType,
                    title = entity.title,
                    logoPath = entity.logoPath,
                    posterPath = entity.posterPath,
                    backdropPath = entity.backdropPath,
                    releaseYear = DateUtils.extractYear(entity.releaseDate),
                    voteAverage = entity.voteAverage,
                    primaryGenreName = entity.primaryGenreName,
                    status = entity.status,
                    watchedAiredCount = clampedWatched,
                    airedEpisodesCount = entity.airedEpisodesCount
                )
            }
        }
    }

    suspend fun saveMediaStatus(
        detail: MediaDetail,
        status: WatchStatus,
        airedEpisodesCount: Int?,
        finishedAtMillis: Long?
    ) {
        database.withTransaction {
            val existingMedia = trackedMediaDao.getMediaOnce(detail.id, detail.mediaType)
            upsertMediaStatusInTransaction(
                detail = detail,
                status = status,
                airedEpisodesCount = resolveAiredCount(
                    mediaType = detail.mediaType,
                    providedCount = airedEpisodesCount,
                    existingMedia = existingMedia
                ),
                finishedAtMillis = finishedAtMillis
            )
        }
    }

    suspend fun removeTrackedMedia(mediaId: Int, mediaType: MediaType) {
        trackedMediaDao.deleteMedia(mediaId, mediaType)
    }

    suspend fun deselectPendingSeries(
        detail: MediaDetail,
        airedEpisodesCount: Int?
    ) {
        database.withTransaction {
            val watchedCount = watchedEpisodeDao.countWatchedEpisodes(detail.id)
            if (watchedCount > 0) {
                val existingMedia = trackedMediaDao.getMediaOnce(detail.id, MediaType.TV)
                upsertMediaStatusInTransaction(
                    detail = detail,
                    status = WatchStatus.WATCHING,
                    airedEpisodesCount = resolveAiredCount(
                        mediaType = MediaType.TV,
                        providedCount = airedEpisodesCount,
                        existingMedia = existingMedia
                    ),
                    finishedAtMillis = null
                )
            } else {
                trackedMediaDao.deleteMedia(detail.id, MediaType.TV)
            }
        }
    }

    suspend fun clearCompletedSeries(seriesId: Int) {
        database.withTransaction {
            watchedEpisodeDao.deleteEpisodesBySeries(seriesId)
            trackedMediaDao.deleteMedia(seriesId, MediaType.TV)
        }
    }

    suspend fun markEpisodeWatched(
        detail: MediaDetail,
        episode: EpisodeItem,
        watchedAtMillis: Long,
        airedEpisodesCount: Int?,
        isSeriesFullyCompleted: Boolean
    ) {
        database.withTransaction {
            val existingMedia = trackedMediaDao.getMediaOnce(detail.id, MediaType.TV)
            val currentMediaStatus = existingMedia?.status
            val resolvedAiredCount = resolveAiredCount(
                mediaType = MediaType.TV,
                providedCount = airedEpisodesCount,
                existingMedia = existingMedia
            )
            watchedEpisodeDao.upsertEpisodes(
                listOf(
                    WatchedEpisodeEntity(
                        seriesId = episode.seriesId,
                        seasonNumber = episode.seasonNumber,
                        episodeNumber = episode.episodeNumber,
                        isAired = episode.isAired,
                        watchedAtMillis = watchedAtMillis
                    )
                )
            )
            when {
                isSeriesFullyCompleted -> {
                    upsertMediaStatusInTransaction(
                        detail = detail,
                        status = WatchStatus.COMPLETED,
                        airedEpisodesCount = resolvedAiredCount,
                        finishedAtMillis = watchedAtMillis
                    )
                }

                currentMediaStatus == null ||
                    currentMediaStatus == WatchStatus.PENDING ||
                    currentMediaStatus == WatchStatus.WATCHING -> {
                    upsertMediaStatusInTransaction(
                        detail = detail,
                        status = WatchStatus.WATCHING,
                        airedEpisodesCount = resolvedAiredCount,
                        finishedAtMillis = null
                    )
                }

                else -> Unit
            }
        }
    }

    suspend fun unmarkEpisodeWatched(
        detail: MediaDetail,
        episode: EpisodeItem,
        airedEpisodesCount: Int?
    ) {
        database.withTransaction {
            val existingMedia = trackedMediaDao.getMediaOnce(detail.id, MediaType.TV)
            val currentMediaStatus = existingMedia?.status
            watchedEpisodeDao.deleteEpisode(
                seriesId = episode.seriesId,
                seasonNumber = episode.seasonNumber,
                episodeNumber = episode.episodeNumber
            )
            val remainingWatched = watchedEpisodeDao.countWatchedEpisodes(detail.id)
            if (remainingWatched == 0) {
                if (currentMediaStatus == WatchStatus.WATCHING ||
                    currentMediaStatus == WatchStatus.COMPLETED
                ) {
                    trackedMediaDao.deleteMedia(detail.id, MediaType.TV)
                }
            } else if (currentMediaStatus == WatchStatus.COMPLETED) {
                upsertMediaStatusInTransaction(
                    detail = detail,
                    status = WatchStatus.WATCHING,
                    airedEpisodesCount = resolveAiredCount(
                        mediaType = MediaType.TV,
                        providedCount = airedEpisodesCount,
                        existingMedia = existingMedia
                    ),
                    finishedAtMillis = null
                )
            }
        }
    }

    suspend fun markSeasonWatched(
        detail: MediaDetail,
        seasonEpisodes: List<EpisodeItem>,
        watchedAtMillis: Long,
        airedEpisodesCount: Int?,
        isSeriesFullyCompleted: Boolean
    ) {
        val airedEpisodes = seasonEpisodes.filter { it.isAired }
        if (airedEpisodes.isEmpty()) return

        database.withTransaction {
            val existingMedia = trackedMediaDao.getMediaOnce(detail.id, MediaType.TV)
            val currentMediaStatus = existingMedia?.status
            val resolvedAiredCount = resolveAiredCount(
                mediaType = MediaType.TV,
                providedCount = airedEpisodesCount,
                existingMedia = existingMedia
            )
            watchedEpisodeDao.upsertEpisodes(
                airedEpisodes.map { episode ->
                    WatchedEpisodeEntity(
                        seriesId = episode.seriesId,
                        seasonNumber = episode.seasonNumber,
                        episodeNumber = episode.episodeNumber,
                        isAired = true,
                        watchedAtMillis = watchedAtMillis
                    )
                }
            )
            when {
                isSeriesFullyCompleted -> {
                    upsertMediaStatusInTransaction(
                        detail = detail,
                        status = WatchStatus.COMPLETED,
                        airedEpisodesCount = resolvedAiredCount,
                        finishedAtMillis = watchedAtMillis
                    )
                }

                currentMediaStatus == null ||
                    currentMediaStatus == WatchStatus.PENDING ||
                    currentMediaStatus == WatchStatus.WATCHING -> {
                    upsertMediaStatusInTransaction(
                        detail = detail,
                        status = WatchStatus.WATCHING,
                        airedEpisodesCount = resolvedAiredCount,
                        finishedAtMillis = null
                    )
                }

                else -> Unit
            }
        }
    }

    suspend fun unmarkSeasonWatched(
        detail: MediaDetail,
        seasonNumber: Int,
        airedEpisodesCount: Int?
    ) {
        database.withTransaction {
            val existingMedia = trackedMediaDao.getMediaOnce(detail.id, MediaType.TV)
            val currentMediaStatus = existingMedia?.status
            watchedEpisodeDao.deleteEpisodesBySeason(
                seriesId = detail.id,
                seasonNumber = seasonNumber
            )
            val remainingWatched = watchedEpisodeDao.countWatchedEpisodes(detail.id)
            if (remainingWatched == 0) {
                if (currentMediaStatus == WatchStatus.WATCHING ||
                    currentMediaStatus == WatchStatus.COMPLETED
                ) {
                    trackedMediaDao.deleteMedia(detail.id, MediaType.TV)
                }
            } else if (currentMediaStatus == WatchStatus.COMPLETED) {
                upsertMediaStatusInTransaction(
                    detail = detail,
                    status = WatchStatus.WATCHING,
                    airedEpisodesCount = resolveAiredCount(
                        mediaType = MediaType.TV,
                        providedCount = airedEpisodesCount,
                        existingMedia = existingMedia
                    ),
                    finishedAtMillis = null
                )
            }
        }
    }

    suspend fun markSeriesCompleted(
        detail: MediaDetail,
        allEpisodes: List<EpisodeItem>,
        watchedAtMillis: Long
    ) {
        val airedEpisodes = allEpisodes.filter { it.isAired }
        if (airedEpisodes.isEmpty()) return

        database.withTransaction {
            watchedEpisodeDao.upsertEpisodes(
                airedEpisodes.map { episode ->
                    WatchedEpisodeEntity(
                        seriesId = episode.seriesId,
                        seasonNumber = episode.seasonNumber,
                        episodeNumber = episode.episodeNumber,
                        isAired = true,
                        watchedAtMillis = watchedAtMillis
                    )
                }
            )
            upsertMediaStatusInTransaction(
                detail = detail,
                status = WatchStatus.COMPLETED,
                airedEpisodesCount = airedEpisodes.size,
                finishedAtMillis = watchedAtMillis
            )
        }
    }

    private suspend fun upsertMediaStatusInTransaction(
        detail: MediaDetail,
        status: WatchStatus,
        airedEpisodesCount: Int,
        finishedAtMillis: Long?
    ) {
        trackedMediaDao.upsertMedia(
            TrackedMediaEntity(
                mediaId = detail.id,
                mediaType = detail.mediaType,
                title = detail.title,
                logoPath = detail.logoPath,
                posterPath = detail.posterPath,
                backdropPath = detail.backdropPath,
                releaseDate = detail.releaseDate,
                voteAverage = detail.voteAverage,
                primaryGenreName = detail.genres.firstOrNull(),
                status = status,
                airedEpisodesCount = airedEpisodesCount,
                finishedAtMillis = finishedAtMillis,
                updatedAtMillis = System.currentTimeMillis()
            )
        )
    }

    private fun resolveAiredCount(
        mediaType: MediaType,
        providedCount: Int?,
        existingMedia: TrackedMediaEntity?
    ): Int {
        if (mediaType == MediaType.MOVIE) return 0
        return providedCount ?: existingMedia?.airedEpisodesCount ?: 0
    }

    suspend fun replaceAllData(
        profile: UserProfile,
        trackedMedia: List<TrackedMediaEntity>,
        watchedEpisodes: List<WatchedEpisodeEntity>
    ) {
        database.withTransaction {
            watchedEpisodeDao.deleteAllEpisodes()
            trackedMediaDao.deleteAllMedia()
            userProfileDao.upsertProfile(
                UserProfileEntity(
                    id = UserProfileEntity.SINGLETON_ID,
                    name = profile.name,
                    onboardingCompleted = true
                )
            )
            if (trackedMedia.isNotEmpty()) {
                trackedMediaDao.upsertAllMedia(trackedMedia)
            }
            if (watchedEpisodes.isNotEmpty()) {
                watchedEpisodeDao.upsertEpisodes(watchedEpisodes)
            }
        }
    }

    suspend fun clearLibrary() {
        database.withTransaction {
            watchedEpisodeDao.deleteAllEpisodes()
            trackedMediaDao.deleteAllMedia()
        }
    }

    private fun UserProfileEntity?.toDomainOrDefault(): UserProfile {
        return if (this != null) {
            UserProfile(
                name = name,
                onboardingCompleted = onboardingCompleted
            )
        } else {
            UserProfile(
                name = "",
                onboardingCompleted = false
            )
        }
    }
}
