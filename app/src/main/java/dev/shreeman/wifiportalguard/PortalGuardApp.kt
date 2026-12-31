package dev.shreeman.wifiportalguard

import android.app.Application

class PortalGuardApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Fixer.start(this)
    }
}
