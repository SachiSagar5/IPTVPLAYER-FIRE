package com.example.data.network

import okhttp3.ConnectionPool
import okhttp3.Dispatcher
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

/**
 * Single shared OkHttpClient instance across Coil image loading, M3U playlist sync,
 * Stalker Portal API calls, and ExoPlayer playback (via newBuilder() to share thread & connection pools).
 */
object AppHttpClient {
    val shared: OkHttpClient by lazy {
        val dispatcher = Dispatcher().apply {
            maxRequests = 64
            maxRequestsPerHost = 12
        }
        OkHttpClient.Builder()
            .dispatcher(dispatcher)
            .connectionPool(ConnectionPool(12, 3, TimeUnit.MINUTES))
            .connectTimeout(18, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .retryOnConnectionFailure(true)
            .build()
    }

    /**
     * Fast-fail artwork client sharing the same thread & connection pool as [shared],
     * so broken IPTV channel logos release slots quickly instead of stalling UI scrolling.
     */
    val imageClient: OkHttpClient by lazy {
        shared.newBuilder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .build()
    }
}
