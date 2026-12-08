package com.tivitrack.app.data.local.entity

import androidx.room.Entity
import com.tivitrack.app.domain.model.MediaType
import com.tivitrack.app.domain.model.WatchStatus

@Entity(
    tableName = "tracked_media",
    primaryKeys = ["mediaId", "mediaType"]
)
data class TrackedMediaEntity(
    val mediaId: Int,
    val mediaType: MediaType,
    val title: String,
    val logoPath: String?,
    val posterPath: String?,
    val backdropPath: String?,
    val releaseDate: String?,
    val voteAverage: Double,
    val primaryGenreName: String?,
    val status: WatchStatus,
    val airedEpisodesCount: Int,
    val finishedAtMillis: Long?,
    val updatedAtMillis: Long
)
