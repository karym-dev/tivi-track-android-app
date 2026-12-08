package com.tivitrack.app.data.local.entity

import androidx.room.Entity

@Entity(
    tableName = "watched_episodes",
    primaryKeys = ["seriesId", "seasonNumber", "episodeNumber"]
)
data class WatchedEpisodeEntity(
    val seriesId: Int,
    val seasonNumber: Int,
    val episodeNumber: Int,
    val isAired: Boolean,
    val watchedAtMillis: Long
)
