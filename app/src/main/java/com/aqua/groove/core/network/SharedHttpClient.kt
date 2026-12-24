package com.aqua.groove.core.network

import android.content.Context
import okhttp3.Cache
import okhttp3.ConnectionPool
import okhttp3.OkHttpClient
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * Shared OkHttpClient factory reused across both Netease API requests and Coil image loading.
 * Sharing one connection pool & dispatcher eliminates duplicate thread pools and TLS handshakes
 * while keeping memory usage low on modest hardware.
 */
object SharedHttpClient {

    private const val HTTP_CACHE_SIZE_BYTES = 8L * 1024L * 1024L

    fun create(context: Context? = null): OkHttpClient {
        return OkHttpClient.Builder()
            .connectionPool(ConnectionPool(4, 2, TimeUnit.MINUTES))
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .writeTimeout(12, TimeUnit.SECONDS)
            .apply {
                if (context != null) {
                    cache(Cache(File(context.cacheDir, "http_cache"), HTTP_CACHE_SIZE_BYTES))
                }
            }
            .build()
    }
}
