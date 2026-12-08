package com.tivitrack.app.domain.model

data class SearchResultItem(
    val id: Int,
    val mediaType: MediaType,
    val title: String,
    val backdropPath: String,
    val logoPath: String?,
    val voteAverage: Double,
    val releaseYear: String?,
    val primaryGenreName: String?
)

data class CastMember(
    val id: Int,
    val name: String,
    val character: String,
    val profilePath: String?
)

data class ProductionCompany(
    val id: Int,
    val name: String,
    val logoPath: String?
)

data class SeasonInfo(
    val seasonNumber: Int,
    val name: String,
    val episodeCount: Int
)

data class EpisodeItem(
    val seriesId: Int,
    val seasonNumber: Int,
    val episodeNumber: Int,
    val name: String,
    val overview: String,
    val stillPath: String?,
    val airDate: String?,
    val isAired: Boolean
)

data class MediaDetail(
    val id: Int,
    val mediaType: MediaType,
    val title: String,
    val overview: String,
    val backdropPath: String?,
    val posterPath: String?,
    val logoPath: String?,
    val releaseDate: String?,
    val voteAverage: Double,
    val runtimeMinutes: Int?,
    val seasonsCount: Int?,
    val genres: List<String>,
    val cast: List<CastMember>,
    val productionCompanies: List<ProductionCompany>,
    val seasons: List<SeasonInfo>
)
