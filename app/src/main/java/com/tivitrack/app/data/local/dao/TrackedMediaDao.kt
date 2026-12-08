package com.tivitrack.app.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.tivitrack.app.data.local.entity.TrackedMediaEntity
import com.tivitrack.app.domain.model.MediaType
import kotlinx.coroutines.flow.Flow

@Dao
interface TrackedMediaDao {
    @Query("SELECT * FROM tracked_media ORDER BY updatedAtMillis DESC")
    fun observeLibrary(): Flow<List<TrackedMediaEntity>>

    @Query("SELECT * FROM tracked_media ORDER BY updatedAtMillis DESC")
    suspend fun getAllTrackedMediaOnce(): List<TrackedMediaEntity>

    @Query("SELECT * FROM tracked_media WHERE mediaId = :mediaId AND mediaType = :mediaType LIMIT 1")
    fun observeMedia(mediaId: Int, mediaType: MediaType): Flow<TrackedMediaEntity?>

    @Query("SELECT * FROM tracked_media WHERE mediaId = :mediaId AND mediaType = :mediaType LIMIT 1")
    suspend fun getMediaOnce(mediaId: Int, mediaType: MediaType): TrackedMediaEntity?

    @Upsert
    suspend fun upsertMedia(media: TrackedMediaEntity)

    @Upsert
    suspend fun upsertAllMedia(items: List<TrackedMediaEntity>)

    @Query("DELETE FROM tracked_media WHERE mediaId = :mediaId AND mediaType = :mediaType")
    suspend fun deleteMedia(mediaId: Int, mediaType: MediaType)

    @Query("DELETE FROM tracked_media")
    suspend fun deleteAllMedia()
}
