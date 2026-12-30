package com.example.di

import android.content.Context
import com.example.data.db.StatusKuDatabase
import com.example.data.media.MediaProcessor
import com.example.data.media.MediaStoreHelper
import com.example.data.network.SocialMediaExtractor
import com.example.data.prefs.AppPreferences
import com.example.data.repository.StatusKuRepository

class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    private val database = StatusKuDatabase.getInstance(appContext)
    private val preferences = AppPreferences(appContext)
    val mediaStoreHelper = MediaStoreHelper(appContext)
    private val mediaProcessor = MediaProcessor(appContext, mediaStoreHelper)
    private val extractor = SocialMediaExtractor(mediaStoreHelper)
    val repository = StatusKuRepository(
        dao = database.statusKuDao(),
        prefs = preferences,
        mediaStoreHelper = mediaStoreHelper,
        mediaProcessor = mediaProcessor,
        extractor = extractor
    )
}
