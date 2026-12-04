package com.qoodle.android

import android.app.Application

class QoodleApp : Application() {
    override fun onCreate() {
        super.onCreate()
        instance = this
    }

    companion object {
        @Volatile
        lateinit var instance: QoodleApp
            private set
    }
}
