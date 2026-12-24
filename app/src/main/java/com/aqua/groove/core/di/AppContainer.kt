package com.aqua.groove.core.di

import android.app.Application
import com.aqua.groove.core.network.SharedHttpClient
import com.aqua.groove.data.local.AppDatabase
import com.aqua.groove.data.local.LocalMusicRepository
import com.aqua.groove.data.local.MediaStoreScanner
import com.aqua.groove.data.preferences.AppPreferences
import com.aqua.groove.data.remote.NeteaseApiService
import com.aqua.groove.data.remote.OnlineMusicRepository
import com.aqua.groove.playback.PlaybackController
import okhttp3.OkHttpClient

/**
 * Lazy manual dependency injection container.
 * - Zero reflection/annotation-processor overhead.
 * - Defers Room DB, OkHttp, and MediaController creation until first access so Application.onCreate()
 *   stays near-instantaneous on low-end devices.
 * - Shares a single [okHttpClient] across both Netease API calls and Coil artwork loading.
 */
class AppContainer(private val application: Application) {

    val preferences: AppPreferences by lazy {
        AppPreferences(application)
    }

    val okHttpClient: OkHttpClient by lazy {
        SharedHttpClient.create(application)
    }

    val database: AppDatabase by lazy {
        AppDatabase.create(application)
    }

    val mediaStoreScanner: MediaStoreScanner by lazy {
        MediaStoreScanner(application)
    }

    val localRepository: LocalMusicRepository by lazy {
        LocalMusicRepository(database.localMusicDao(), mediaStoreScanner)
    }

    val neteaseApi: NeteaseApiService by lazy {
        NeteaseApiService(okHttpClient)
    }

    val onlineRepository: OnlineMusicRepository by lazy {
        OnlineMusicRepository(neteaseApi, preferences)
    }

    val playbackController: PlaybackController by lazy {
        PlaybackController(
            context = application,
            localRepository = localRepository,
            onlineRepository = onlineRepository,
            preferences = preferences
        )
    }
}
