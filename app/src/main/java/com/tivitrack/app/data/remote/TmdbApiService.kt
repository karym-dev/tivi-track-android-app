package com.tivitrack.app.data.remote

import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

interface TmdbApiService {
    @GET("trending/all/day")
    suspend fun getTrendingAllDay(): TmdbPagedResponseDto

    @GET("trending/all/week")
    suspend fun getTrendingAllWeek(): TmdbPagedResponseDto

    @GET("movie/popular")
    suspend fun getPopularMovies(): TmdbPagedResponseDto

    @GET("movie/now_playing")
    suspend fun getNowPlayingMovies(): TmdbPagedResponseDto

    @GET("tv/popular")
    suspend fun getPopularTv(): TmdbPagedResponseDto

    @GET("tv/on_the_air")
    suspend fun getOnTheAirTv(): TmdbPagedResponseDto

    @GET("discover/tv")
    suspend fun discoverTv(
        @Query("sort_by") sortBy: String,
        @Query("vote_average.gte") voteAverageGte: Double,
        @Query("vote_count.gte") voteCountGte: Int,
        @Query("vote_count.lte") voteCountLte: Int? = null
    ): TmdbPagedResponseDto

    @GET("search/multi")
    suspend fun searchMulti(
        @Query("query") query: String,
        @Query("page") page: Int
    ): TmdbPagedResponseDto

    @GET("genre/movie/list")
    suspend fun getMovieGenres(): GenreListResponseDto

    @GET("genre/tv/list")
    suspend fun getTvGenres(): GenreListResponseDto

    @GET("movie/{movie_id}")
    suspend fun getMovieDetail(
        @Path("movie_id") movieId: Int,
        @Query("append_to_response") appendToResponse: String = "images,credits",
        @Query("include_image_language") includeImageLanguage: String = "es,en,null"
    ): MovieDetailDto

    @GET("tv/{tv_id}")
    suspend fun getTvDetail(
        @Path("tv_id") tvId: Int,
        @Query("append_to_response") appendToResponse: String = "images,credits",
        @Query("include_image_language") includeImageLanguage: String = "es,en,null"
    ): TvDetailDto

    @GET("tv/{tv_id}/season/{season_number}")
    suspend fun getTvSeason(
        @Path("tv_id") tvId: Int,
        @Path("season_number") seasonNumber: Int
    ): SeasonDetailDto
}
