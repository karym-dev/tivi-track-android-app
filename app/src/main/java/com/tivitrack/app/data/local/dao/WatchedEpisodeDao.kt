package com.tivitrack.app.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.tivitrack.app.data.local.entity.WatchedEpisodeEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface WatchedEpisodeDao {
    @Query("SELECT * FROM watched_episodes WHERE seriesId = :seriesId ORDER BY seasonNumber ASC, episodeNumber ASC")
    fun observeWatchedEpisodes(seriesId: Int): Flow<List<WatchedEpisodeEntity>>

    @Query("SELECT * FROM watched_episodes WHERE isAired = 1")
    fun observeAiredWatchedEpisodes(): Flow<List<WatchedEpisodeEntity>>

    @Query("SELECT * FROM watched_episodes ORDER BY seriesId ASC, seasonNumber ASC, episodeNumber ASC")
    suspend fun getAllWatchedEpisodesOnce(): List<WatchedEpisodeEntity>

    @Query("SELECT COUNT(*) FROM watched_episodes WHERE seriesId = :seriesId")
    suspend fun countWatchedEpisodes(seriesId: Int): Int

    @Upsert
    suspend fun upsertEpisodes(episodes: List<WatchedEpisodeEntity>)

    @Query(
        "DELETE FROM watched_episodes WHERE seriesId = :seriesId " +
            "AND seasonNumber = :seasonNumber AND episodeNumber = :episodeNumber"
    )
    suspend fun deleteEpisode(seriesId: Int, seasonNumber: Int, episodeNumber: Int)

    @Query("DELETE FROM watched_episodes WHERE seriesId = :seriesId")
    suspend fun deleteEpisodesBySeries(seriesId: Int)

    @Query("DELETE FROM watched_episodes WHERE seriesId = :seriesId AND seasonNumber = :seasonNumber")
    suspend fun deleteEpisodesBySeason(seriesId: Int, seasonNumber: Int)

    @Query("DELETE FROM watched_episodes")
    suspend fun deleteAllEpisodes()
}
