package com.tivitrack.app.domain.model

import kotlin.math.roundToInt

data class LibraryMediaItem(
    val mediaId: Int,
    val mediaType: MediaType,
    val title: String,
    val logoPath: String?,
    val posterPath: String?,
    val backdropPath: String?,
    val releaseYear: String?,
    val voteAverage: Double,
    val primaryGenreName: String?,
    val status: WatchStatus,
    val watchedAiredCount: Int,
    val airedEpisodesCount: Int
) {
    val progressFraction: Float
        get() = if (airedEpisodesCount <= 0) {
            0f
        } else {
            (watchedAiredCount.toFloat() / airedEpisodesCount.toFloat()).coerceIn(0f, 1f)
        }

    val progressPercent: Int
        get() = (progressFraction * 100f).roundToInt()
}
