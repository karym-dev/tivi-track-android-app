package com.tivitrack.app.data.remote

object TmdbImageUtils {
    private const val BASE_IMAGE_URL = "https://image.tmdb.org/t/p/"

    fun posterUrl(path: String?): String? =
        path?.takeIf { it.isNotBlank() }?.let { "${BASE_IMAGE_URL}w500$it" }

    fun backdropUrl(path: String?): String? =
        path?.takeIf { it.isNotBlank() }?.let { "${BASE_IMAGE_URL}w1280$it" }

    fun logoUrl(path: String?): String? =
        path?.takeIf { it.isNotBlank() }?.let { "${BASE_IMAGE_URL}w500$it" }

    fun stillUrl(path: String?): String? =
        path?.takeIf { it.isNotBlank() }?.let { "${BASE_IMAGE_URL}w500$it" }
}
