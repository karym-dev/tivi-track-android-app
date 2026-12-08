package com.tivitrack.app.data.remote

import com.tivitrack.app.BuildConfig
import okhttp3.Interceptor
import okhttp3.Response

class TmdbAuthInterceptor : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val originalRequest = chain.request()
        val updatedUrl = originalRequest.url.newBuilder()
            .addQueryParameter("api_key", BuildConfig.TMDB_API_KEY)
            .addQueryParameter("language", "es-MX")
            .build()

        val updatedRequest = originalRequest.newBuilder()
            .url(updatedUrl)
            .build()

        return chain.proceed(updatedRequest)
    }
}
