package com.hyun.aurajelly

import android.app.Application
import com.hyun.aurajelly.data.JellyConfigRepository

class AuraJellyApp : Application() {
    lateinit var configRepository: JellyConfigRepository
        private set

    override fun onCreate() {
        super.onCreate()
        configRepository = JellyConfigRepository.create(this)
    }
}
