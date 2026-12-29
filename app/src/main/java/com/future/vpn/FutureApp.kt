package com.future.vpn

import android.app.Application
import com.future.vpn.data.AppPreferences
import com.future.vpn.data.ProfileRepository

class FutureApp : Application() {
    lateinit var preferences: AppPreferences
        private set
    lateinit var profiles: ProfileRepository
        private set

    override fun onCreate() {
        super.onCreate()
        instance = this
        preferences = AppPreferences(this)
        profiles = ProfileRepository(this)
        preferences.apiSecret
    }

    companion object {
        lateinit var instance: FutureApp
            private set
    }
}
