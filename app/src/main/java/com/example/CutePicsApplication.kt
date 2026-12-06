package com.example

import android.app.Application
import com.bumptech.glide.Glide
import com.example.data.GlideCacheConfig
import com.example.data.remote.NetworkModule

class CutePicsApplication : Application() {

    override fun onCreate() {
        super.onCreate()
        NetworkModule.initialize(this)
        GlideCacheConfig.initialize(this)
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        runCatching { Glide.get(this).trimMemory(level) }
    }

    override fun onLowMemory() {
        super.onLowMemory()
        runCatching { Glide.get(this).clearMemory() }
    }
}
