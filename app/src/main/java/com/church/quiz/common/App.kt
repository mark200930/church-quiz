package com.church.quiz.common

import android.app.Application

class App : Application() {
    override fun onCreate() {
        super.onCreate()
        Store.init(this)
        Cloud.init(this)
        FcmToken.init(this)
    }
}