package com.tivitrack.app.data.repository

import com.tivitrack.app.data.remote.ImageItemDto
import com.tivitrack.app.data.remote.MovieDetailDto
import com.tivitrack.app.data.remote.TmdbApiService
import com.tivitrack.app.data.remote.TmdbMediaDto
import com.tivitrack.app.data.remote.TvDetailDto
import com.tivitrack.app.domain.model.CastMember
import com.tivitrack.app.domain.model.EpisodeItem
import com.tivitrack.app.domain.model.FeaturedShowcaseCard
import com.tivitrack.app.domain.model.HeroMediaItem
import com.tivitrack.app.domain.model.HomeFeedData
import com.tivitrack.app.domain.model.MediaDetail
import com.tivitrack.app.domain.model.MediaSummary
import com.tivitrack.app.domain.model.MediaType
import com.tivitrack.app.domain.model.ProductionCompany
import com.tivitrack.app.domain.model.SearchResultItem
import com.tivitrack.app.domain.model.SeasonInfo
import com.tivitrack.app.domain.util.DateUtils
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope

class TmdbRepository(
    private val apiService: TmdbApiService
) {
    @Volatile
    private var movieGenresCache: Map<Int, String>? = null

    @Volatile
    private var tvGenresCache: Map<Int, String>? = null

    private val logoPathCache = ConcurrentHashMap<Pair<Int, MediaType>, String>()

    suspend fun getHomeFeed(
        includeWeeklyTrending: Boolean = true,
        cachedWeeklyTrending: List<MediaSummary> = emptyList()
    ): HomeFeedData = coroutineScope {
        val trendingDayDeferred = async { apiService.getTrendingAllDay().results }
        val trendingWeekDeferred = if (includeWeeklyTrending) {
            async { apiService.getTrendingAllWeek().results.toMediaSummaries() }
        } else {
            null
        }
        val popularMoviesDeferred = async { apiService.getPopularMovies().results }
        val nowPlayingMoviesDeferred = async { apiService.getNowPlayingMovies().results }
        val popularTvDeferred = async { apiService.getPopularTv().results }
        val onTheAirTvDeferred = async { apiService.getOnTheAirTv().results }
        val movieGenresDeferred = async { getMovieGenreMap() }
        val tvGenresDeferred = async { getTvGenreMap() }
        val topRatedMustWatchDeferred = async {
            apiService.discoverTv(
                sortBy = "vote_average.desc",
                voteAverageGte = 7.5,
                voteCountGte = 500
            ).results
        }
        val hiddenGemsDeferred = async {
            apiService.discoverTv(
                sortBy = "vote_average.desc",
                voteAverageGte = 7.5,
                voteCountGte = 50,
                voteCountLte = 300
            ).results
        }
        val criticallyAcclaimedDeferred = async {
            apiService.discoverTv(
                sortBy = "vote_average.desc",
                voteAverageGte = 8.0,
                voteCountGte = 1000
            ).results
        }

        val popularMoviesRaw = popularMoviesDeferred.await()
        val popularTvRaw = popularTvDeferred.await()
        val nowPlayingRaw = nowPlayingMoviesDeferred.await()
        val onTheAirRaw = onTheAirTvDeferred.await()
        val movieGenres = movieGenresDeferred.await()
        val tvGenres = tvGenresDeferred.await()

        val heroMovieCandidates = popularMoviesRaw
            .filter { !it.backdropPath.isNullOrBlank() }
            .take(HERO_PER_TYPE_COUNT)
        val heroTvCandidates = popularTvRaw
            .filter { !it.backdropPath.isNullOrBlank() }
            .take(HERO_PER_TYPE_COUNT)

        val heroMoviesDeferred = heroMovieCandidates.map { dto ->
            async {
                fetchMovieDetailSafe(dto.id)?.toHeroItem(fallback = dto)
                    ?: dto.toFallbackHero(MediaType.MOVIE)
            }
        }

        val heroTvDeferred = heroTvCandidates.map { dto ->
            async {
                fetchTvDetailSafe(dto.id)?.toHeroItem(fallback = dto)
                    ?: dto.toFallbackHero(MediaType.TV)
            }
        }

        val heroMovieIds = heroMovieCandidates.mapTo(HashSet()) { it.id }
        val heroTvIds = heroTvCandidates.mapTo(HashSet()) { it.id }

        val randomMovieDeferred = async {
            pickRandomShowcaseCard(
                candidates = (popularMoviesRaw + nowPlayingRaw).distinctBy { it.id },
                excludedIds = heroMovieIds,
                mediaType = MediaType.MOVIE,
                genreMap = movieGenres
            )
        }
        val randomTvDeferred = async {
            pickRandomShowcaseCard(
                candidates = (popularTvRaw + onTheAirRaw).distinctBy { it.id },
                excludedIds = heroTvIds,
                mediaType = MediaType.TV,
                genreMap = tvGenres
            )
        }

        val heroMovies = heroMoviesDeferred.awaitAll()
        val heroTv = heroTvDeferred.awaitAll()

        HomeFeedData(
            heroItems = interleaveLists(heroMovies, heroTv),
            trendingToday = trendingDayDeferred.await().toMediaSummaries(),
            trendingWeek = trendingWeekDeferred?.await() ?: cachedWeeklyTrending,
            featuredRandomMovie = randomMovieDeferred.await(),
            popularMovies = popularMoviesRaw.toMediaSummaries(MediaType.MOVIE),
            popularTv = popularTvRaw.toMediaSummaries(MediaType.TV),
            featuredRandomTv = randomTvDeferred.await(),
            nowPlayingMovies = nowPlayingRaw.toMediaSummaries(MediaType.MOVIE),
            onTheAirTv = onTheAirRaw.toMediaSummaries(MediaType.TV),
            topRatedMustWatchTv = topRatedMustWatchDeferred.await().toMediaSummaries(MediaType.TV),
            hiddenGemTv = hiddenGemsDeferred.await().toMediaSummaries(MediaType.TV),
            criticallyAcclaimedTv = criticallyAcclaimedDeferred.await().toMediaSummaries(MediaType.TV)
        )
    }

    suspend fun getWeeklyTrending(): List<MediaSummary> =
        apiService.getTrendingAllWeek().results.toMediaSummaries()

    suspend fun searchMedia(query: String): List<SearchResultItem> = coroutineScope {
        val trimmed = query.trim()
        if (trimmed.isBlank()) return@coroutineScope emptyList()

        val searchDeferred = async { apiService.searchMulti(query = trimmed, page = 1).results }
        val movieGenresDeferred = async { getMovieGenreMap() }
        val tvGenresDeferred = async { getTvGenreMap() }

        val rawResults = searchDeferred.await().mapNotNull { dto ->
            val resolvedType = when (dto.mediaType) {
                "movie" -> MediaType.MOVIE
                "tv" -> MediaType.TV
                else -> null
            } ?: return@mapNotNull null

            val title = dto.title ?: dto.name ?: return@mapNotNull null
            val backdrop = dto.backdropPath?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            if (dto.posterPath.isNullOrBlank() || dto.overview.isNullOrBlank()) {
                return@mapNotNull null
            }
            Triple(resolvedType, dto, title to backdrop)
        }

        val movieGenres = movieGenresDeferred.await()
        val tvGenres = tvGenresDeferred.await()

        rawResults.map { (mediaType, dto, titleAndBackdrop) ->
            val (title, backdropPath) = titleAndBackdrop
            async {
                val logoPath = fetchLogoPathCached(dto.id, mediaType)
                val genreMap = if (mediaType == MediaType.MOVIE) movieGenres else tvGenres
                val primaryGenre = dto.genreIds.firstNotNullOfOrNull { genreId -> genreMap[genreId] }
                val rawDate = if (mediaType == MediaType.MOVIE) dto.releaseDate else dto.firstAirDate

                SearchResultItem(
                    id = dto.id,
                    mediaType = mediaType,
                    title = title,
                    backdropPath = backdropPath,
                    logoPath = logoPath,
                    voteAverage = dto.voteAverage,
                    releaseYear = DateUtils.extractYear(rawDate),
                    primaryGenreName = primaryGenre
                )
            }
        }.awaitAll()
    }

    suspend fun getMediaDetail(mediaId: Int, mediaType: MediaType): MediaDetail {
        return when (mediaType) {
            MediaType.MOVIE -> {
                val dto = apiService.getMovieDetail(mediaId)
                val logoPath = selectBestLogoPath(dto.images?.logos.orEmpty())
                if (logoPath != null) {
                    logoPathCache[mediaId to MediaType.MOVIE] = logoPath
                }
                MediaDetail(
                    id = dto.id,
                    mediaType = MediaType.MOVIE,
                    title = dto.title,
                    overview = dto.overview,
                    backdropPath = dto.backdropPath,
                    posterPath = dto.posterPath,
                    logoPath = logoPath,
                    releaseDate = dto.releaseDate,
                    voteAverage = dto.voteAverage,
                    runtimeMinutes = dto.runtime?.takeIf { it > 0 },
                    seasonsCount = null,
                    genres = dto.genres.map { it.name },
                    cast = dto.credits?.cast.orEmpty()
                        .take(MAX_CAST_ITEMS)
                        .map { member ->
                            CastMember(
                                id = member.id,
                                name = member.name,
                                character = member.character.orEmpty(),
                                profilePath = member.profilePath
                            )
                        },
                    productionCompanies = dto.productionCompanies.map { company ->
                        ProductionCompany(
                            id = company.id,
                            name = company.name,
                            logoPath = company.logoPath
                        )
                    },
                    seasons = emptyList()
                )
            }

            MediaType.TV -> {
                val dto = apiService.getTvDetail(mediaId)
                val logoPath = selectBestLogoPath(dto.images?.logos.orEmpty())
                if (logoPath != null) {
                    logoPathCache[mediaId to MediaType.TV] = logoPath
                }
                val validSeasons = dto.seasons
                    .filter { it.episodeCount > 0 }
                    .let { seasons ->
                        val regular = seasons.filter { it.seasonNumber > 0 }
                        regular.ifEmpty { seasons }
                    }
                    .map { season ->
                        SeasonInfo(
                            seasonNumber = season.seasonNumber,
                            name = season.name,
                            episodeCount = season.episodeCount
                        )
                    }

                MediaDetail(
                    id = dto.id,
                    mediaType = MediaType.TV,
                    title = dto.name,
                    overview = dto.overview,
                    backdropPath = dto.backdropPath,
                    posterPath = dto.posterPath,
                    logoPath = logoPath,
                    releaseDate = dto.firstAirDate,
                    voteAverage = dto.voteAverage,
                    runtimeMinutes = null,
                    seasonsCount = dto.numberOfSeasons?.takeIf { it > 0 } ?: validSeasons.size.takeIf { it > 0 },
                    genres = dto.genres.map { it.name },
                    cast = dto.credits?.cast.orEmpty()
                        .take(MAX_CAST_ITEMS)
                        .map { member ->
                            CastMember(
                                id = member.id,
                                name = member.name,
                                character = member.character.orEmpty(),
                                profilePath = member.profilePath
                            )
                        },
                    productionCompanies = dto.productionCompanies.map { company ->
                        ProductionCompany(
                            id = company.id,
                            name = company.name,
                            logoPath = company.logoPath
                        )
                    },
                    seasons = validSeasons
                )
            }
        }
    }

    suspend fun getSeasonEpisodes(seriesId: Int, seasonNumber: Int): List<EpisodeItem> {
        val seasonDto = apiService.getTvSeason(seriesId, seasonNumber)
        return seasonDto.episodes.map { episode ->
            EpisodeItem(
                seriesId = seriesId,
                seasonNumber = episode.seasonNumber,
                episodeNumber = episode.episodeNumber,
                name = episode.name,
                overview = episode.overview,
                stillPath = episode.stillPath,
                airDate = episode.airDate,
                isAired = DateUtils.isEpisodeAired(episode.airDate)
            )
        }
    }

    suspend fun getAllSeasonsEpisodes(
        seriesId: Int,
        seasonNumbers: List<Int>
    ): Map<Int, List<EpisodeItem>> = coroutineScope {
        seasonNumbers.map { seasonNumber ->
            async {
                try {
                    seasonNumber to getSeasonEpisodes(seriesId, seasonNumber)
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    null
                }
            }
        }.awaitAll().filterNotNull().toMap()
    }

    private suspend fun pickRandomShowcaseCard(
        candidates: List<TmdbMediaDto>,
        excludedIds: Set<Int>,
        mediaType: MediaType,
        genreMap: Map<Int, String>
    ): FeaturedShowcaseCard? {
        val validCandidates = candidates.filter { dto ->
            !dto.backdropPath.isNullOrBlank() &&
                !dto.posterPath.isNullOrBlank() &&
                !dto.overview.isNullOrBlank() &&
                !(dto.title ?: dto.name).isNullOrBlank()
        }
        val pool = validCandidates.filterNot { it.id in excludedIds }.ifEmpty { validCandidates }
        val chosen = pool.randomOrNull() ?: return null
        val backdropPath = chosen.backdropPath ?: return null
        val title = chosen.title ?: chosen.name ?: return null
        val logoPath = fetchLogoPathCached(chosen.id, mediaType)
        val rawDate = if (mediaType == MediaType.MOVIE) chosen.releaseDate else chosen.firstAirDate
        val primaryGenre = chosen.genreIds.firstNotNullOfOrNull { genreId -> genreMap[genreId] }

        return FeaturedShowcaseCard(
            id = chosen.id,
            mediaType = mediaType,
            title = title,
            backdropPath = backdropPath,
            logoPath = logoPath,
            voteAverage = chosen.voteAverage,
            releaseYear = DateUtils.extractYear(rawDate),
            primaryGenreName = primaryGenre
        )
    }

    private suspend fun getMovieGenreMap(): Map<Int, String> {
        movieGenresCache?.let { return it }
        return try {
            apiService.getMovieGenres().genres
                .associate { it.id to it.name }
                .also { movieGenresCache = it }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            emptyMap()
        }
    }

    private suspend fun getTvGenreMap(): Map<Int, String> {
        tvGenresCache?.let { return it }
        return try {
            apiService.getTvGenres().genres
                .associate { it.id to it.name }
                .also { tvGenresCache = it }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            emptyMap()
        }
    }

    private suspend fun fetchLogoPathCached(mediaId: Int, mediaType: MediaType): String? {
        val key = mediaId to mediaType
        logoPathCache[key]?.let { cached -> return cached.ifEmpty { null } }

        return try {
            val logos = when (mediaType) {
                MediaType.MOVIE -> apiService.getMovieDetail(mediaId, appendToResponse = "images").images?.logos.orEmpty()
                MediaType.TV -> apiService.getTvDetail(mediaId, appendToResponse = "images").images?.logos.orEmpty()
            }
            val resolved = selectBestLogoPath(logos)
            logoPathCache[key] = resolved.orEmpty()
            resolved
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    private suspend fun fetchMovieDetailSafe(movieId: Int): MovieDetailDto? =
        try {
            apiService.getMovieDetail(movieId)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }

    private suspend fun fetchTvDetailSafe(tvId: Int): TvDetailDto? =
        try {
            apiService.getTvDetail(tvId)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }

    private fun List<TmdbMediaDto>.toMediaSummaries(
        forcedType: MediaType? = null
    ): List<MediaSummary> =
        asSequence()
            .mapNotNull { dto ->
                val resolvedType = forcedType ?: when (dto.mediaType) {
                    "movie" -> MediaType.MOVIE
                    "tv" -> MediaType.TV
                    else -> null
                } ?: return@mapNotNull null

                if (dto.posterPath.isNullOrBlank()) return@mapNotNull null

                MediaSummary(
                    id = dto.id,
                    mediaType = resolvedType,
                    title = dto.title ?: dto.name ?: return@mapNotNull null,
                    posterPath = dto.posterPath,
                    voteAverage = dto.voteAverage
                )
            }
            .take(MAX_CAROUSEL_ITEMS)
            .toList()

    private fun MovieDetailDto.toHeroItem(fallback: TmdbMediaDto): HeroMediaItem =
        HeroMediaItem(
            id = id,
            mediaType = MediaType.MOVIE,
            title = title,
            backdropPath = backdropPath ?: fallback.backdropPath,
            logoPath = selectBestLogoPath(images?.logos.orEmpty()),
            voteAverage = voteAverage,
            releaseYear = DateUtils.extractYear(releaseDate),
            runtimeMinutes = runtime?.takeIf { it > 0 },
            seasonsCount = null,
            genres = genres.map { it.name }
        )

    private fun TvDetailDto.toHeroItem(fallback: TmdbMediaDto): HeroMediaItem =
        HeroMediaItem(
            id = id,
            mediaType = MediaType.TV,
            title = name,
            backdropPath = backdropPath ?: fallback.backdropPath,
            logoPath = selectBestLogoPath(images?.logos.orEmpty()),
            voteAverage = voteAverage,
            releaseYear = DateUtils.extractYear(firstAirDate),
            runtimeMinutes = null,
            seasonsCount = numberOfSeasons?.takeIf { it > 0 },
            genres = genres.map { it.name }
        )

    private fun TmdbMediaDto.toFallbackHero(mediaType: MediaType): HeroMediaItem =
        HeroMediaItem(
            id = id,
            mediaType = mediaType,
            title = title ?: name ?: "Sin título",
            backdropPath = backdropPath,
            logoPath = null,
            voteAverage = voteAverage,
            releaseYear = null,
            runtimeMinutes = null,
            seasonsCount = null,
            genres = emptyList()
        )

    private fun selectBestLogoPath(logos: List<ImageItemDto>): String? {
        val rasterLogos = logos.filterNot { it.filePath.endsWith(".svg", ignoreCase = true) }
        return rasterLogos.firstOrNull { it.iso6391 == "es" }?.filePath
            ?: rasterLogos.firstOrNull { it.iso6391 == "en" }?.filePath
            ?: rasterLogos.firstOrNull { it.iso6391 == null }?.filePath
            ?: rasterLogos.firstOrNull()?.filePath
    }

    private fun <T> interleaveLists(first: List<T>, second: List<T>): List<T> {
        val maxSize = maxOf(first.size, second.size)
        return buildList(first.size + second.size) {
            for (index in 0 until maxSize) {
                if (index < first.size) add(first[index])
                if (index < second.size) add(second[index])
            }
        }
    }

    private companion object {
        const val HERO_PER_TYPE_COUNT = 3
        const val MAX_CAROUSEL_ITEMS = 10
        const val MAX_CAST_ITEMS = 20
    }
}
