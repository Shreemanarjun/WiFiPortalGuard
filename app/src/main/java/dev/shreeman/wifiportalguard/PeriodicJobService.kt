package dev.shreeman.wifiportalguard

import android.app.job.JobParameters
import android.app.job.JobService

/** Hourly backup: re-applies the guard, verifies the internet and updates the notification. */
class PeriodicJobService : JobService() {

    override fun onStartJob(params: JobParameters): Boolean {
        Fixer.start(this)
        Thread({
            val app = applicationContext
            if (WifiConnector.isWifiConnected(app)) {
                val ssid = WifiConnector.currentSsid(app)
                val result = ConnectivityVerifier.verify()
                Fixer.storeVerification(app, result.state, ssid)
                Notifier.update(app, result.state, ssid)
            } else {
                Notifier.update(app, -1, null)
            }
            TileRefresh.refresh(app)
            jobFinished(params, false)
        }, "wifi-fix-check").start()
        return true
    }

    override fun onStopJob(params: JobParameters): Boolean = false
}
