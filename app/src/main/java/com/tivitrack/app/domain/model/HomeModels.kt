package com.tivitrack.app.domain.model

import kotlinx.serialization.Serializable

@Serializable
data class MediaSummary(
    val id: Int,
    val mediaType: MediaType,
    val title: String,
    val posterPath: String?,
    val voteAverage: Double
)

@Serializable
data class HeroMediaItem(
    val id: Int,
    val mediaType: MediaType,
    val title: String,
    val backdropPath: String?,
    val logoPath: String?,
    val voteAverage: Double,
    val releaseYear: String?,
    val runtimeMinutes: Int?,
    val seasonsCount: Int?,
    val genres: List<String>
)

@Serializable
data class FeaturedShowcaseCard(
    val id: Int,
    val mediaType: MediaType,
    val title: String,
    val backdropPath: String,
    val logoPath: String?,
    val voteAverage: Double,
    val releaseYear: String?,
    val primaryGenreName: String?
)

@Serializable
data class HomeFeedData(
    val heroItems: List<HeroMediaItem>,
    val trendingToday: List<MediaSummary>,
    val trendingWeek: List<MediaSummary>,
    val featuredRandomMovie: FeaturedShowcaseCard? = null,
    val popularMovies: List<MediaSummary>,
    val popularTv: List<MediaSummary>,
    val featuredRandomTv: FeaturedShowcaseCard? = null,
    val nowPlayingMovies: List<MediaSummary>,
    val onTheAirTv: List<MediaSummary>,
    val topRatedMustWatchTv: List<MediaSummary>,
    val hiddenGemTv: List<MediaSummary>,
    val criticallyAcclaimedTv: List<MediaSummary>
)
