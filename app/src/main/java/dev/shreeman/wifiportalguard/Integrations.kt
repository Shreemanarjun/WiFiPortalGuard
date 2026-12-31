package dev.shreeman.wifiportalguard

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.wear.remote.interactions.RemoteActivityHelper
import androidx.wear.tiles.TileService

/** Opens the captive-portal sign-in page in the paired phone's browser. */
object RemotePortal {
    fun openOnPhone(context: Context, url: String, onDone: ((Boolean) -> Unit)?) {
        try {
            val intent = Intent(Intent.ACTION_VIEW)
                .addCategory(Intent.CATEGORY_BROWSABLE)
                .setData(Uri.parse(url))
            val future = RemoteActivityHelper(context.applicationContext)
                .startRemoteActivity(intent, null)
            future.addListener({
                val ok = try {
                    future.get()
                    true
                } catch (e: Exception) {
                    false
                }
                onDone?.invoke(ok)
            }, context.mainExecutor)
        } catch (e: Exception) {
            onDone?.invoke(false)
        }
    }
}

/** Asks the Wear OS tile host to redraw the Portal Guard tile. */
object TileRefresh {
    fun refresh(context: Context) {
        try {
            TileService.getUpdater(context.applicationContext)
                .requestUpdate(PortalGuardTileService::class.java)
        } catch (e: Exception) {
            // Tile host unavailable on this build
        }
    }
}
