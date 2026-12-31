package dev.shreeman.wifiportalguard

import androidx.wear.protolayout.ColorBuilders
import androidx.wear.protolayout.DimensionBuilders
import androidx.wear.protolayout.LayoutElementBuilders
import androidx.wear.protolayout.ModifiersBuilders
import androidx.wear.protolayout.ResourceBuilders
import androidx.wear.protolayout.TimelineBuilders
import androidx.wear.tiles.RequestBuilders
import androidx.wear.tiles.TileBuilders
import androidx.wear.tiles.TileService
import com.google.common.util.concurrent.ListenableFuture
import java.util.concurrent.ExecutionException
import java.util.concurrent.Executor
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException

/**
 * Wear OS tile: shows the Wi-Fi connection and internet state at a glance.
 * Tapping the tile opens [MainActivity], which re-verifies the internet.
 */
class PortalGuardTileService : TileService() {

    override fun onTileRequest(
        requestParams: RequestBuilders.TileRequest
    ): ListenableFuture<TileBuilders.Tile> {
        val context = applicationContext
        val connected = WifiConnector.isWifiConnected(context)
        val wifiEnabled = WifiConnector.isWifiEnabled(context)
        val ssid = if (connected) WifiConnector.currentSsid(context) else null
        val phase = TileState.phase(
            connected,
            wifiEnabled,
            Fixer.verifyState(context),
            ssid,
            Fixer.verifySsid(context).ifEmpty { null }
        )
        val title = when {
            connected -> ssid ?: context.getString(R.string.unknown_network)
            wifiEnabled -> context.getString(R.string.status_not_connected)
            else -> context.getString(R.string.status_wifi_off)
        }
        val subtitle: String
        val accent: Int
        when (phase) {
            TileState.Phase.INTERNET_OK -> {
                subtitle = context.getString(R.string.tile_internet_ok)
                accent = ACCENT_OK
            }
            TileState.Phase.SIGN_IN -> {
                subtitle = context.getString(R.string.tile_sign_in)
                accent = ACCENT_WARN
            }
            TileState.Phase.NO_INTERNET -> {
                subtitle = context.getString(R.string.tile_no_internet)
                accent = ACCENT_WARN
            }
            TileState.Phase.CONNECTED -> {
                subtitle = context.getString(R.string.tile_tap)
                accent = ACCENT_OK
            }
            else -> {
                subtitle = context.getString(R.string.tile_open)
                accent = COLOR_SECONDARY
            }
        }

        val root = LayoutElementBuilders.Column.Builder()
            .setWidth(DimensionBuilders.expand())
            .setHeight(DimensionBuilders.expand())
            .setModifiers(
                ModifiersBuilders.Modifiers.Builder()
                    .setBackground(
                        ModifiersBuilders.Background.Builder()
                            .setColor(ColorBuilders.argb(COLOR_BG))
                            .build()
                    )
                    .setPadding(
                        ModifiersBuilders.Padding.Builder()
                            .setStart(DimensionBuilders.dp(16f))
                            .setEnd(DimensionBuilders.dp(16f))
                            .setTop(DimensionBuilders.dp(18f))
                            .setBottom(DimensionBuilders.dp(12f))
                            .build()
                    )
                    .build()
            )
            .addContent(
                text(title, 18f, LayoutElementBuilders.FONT_WEIGHT_BOLD, COLOR_PRIMARY)
            )
            .addContent(
                LayoutElementBuilders.Spacer.Builder()
                    .setHeight(DimensionBuilders.dp(4f))
                    .build()
            )
            .addContent(text(subtitle, 13f, LayoutElementBuilders.FONT_WEIGHT_MEDIUM, accent))
            .build()

        val tile = TileBuilders.Tile.Builder()
            .setResourcesVersion(RESOURCES_VERSION)
            .setFreshnessIntervalMillis(60_000L)
            .setTileTimeline(
                TimelineBuilders.Timeline.Builder()
                    .addTimelineEntry(
                        TimelineBuilders.TimelineEntry.Builder()
                            .setLayout(
                                LayoutElementBuilders.Layout.Builder()
                                    .setRoot(root)
                                    .build()
                            )
                            .build()
                    )
                    .build()
            )
            .build()
        return ImmediateFuture(tile)
    }

    override fun onTileResourcesRequest(
        requestParams: RequestBuilders.ResourcesRequest
    ): ListenableFuture<ResourceBuilders.Resources> =
        ImmediateFuture(
            ResourceBuilders.Resources.Builder()
                .setVersion(RESOURCES_VERSION)
                .build()
        )

    private fun text(
        value: String,
        sizeSp: Float,
        weight: Int,
        color: Int
    ): LayoutElementBuilders.Text = LayoutElementBuilders.Text.Builder()
        .setText(value)
        .setMaxLines(1)
        .setFontStyle(
            LayoutElementBuilders.FontStyle.Builder()
                .setSize(DimensionBuilders.sp(sizeSp))
                .setWeight(weight)
                .setColor(ColorBuilders.argb(color))
                .build()
        )
        .build()

    /** Minimal already-completed future; avoids pulling in Guava. */
    private class ImmediateFuture<T>(private val value: T) : ListenableFuture<T> {
        override fun addListener(listener: Runnable, executor: Executor) {
            executor.execute(listener)
        }

        override fun cancel(mayInterruptIfRunning: Boolean): Boolean = false
        override fun isCancelled(): Boolean = false
        override fun isDone(): Boolean = true

        @Throws(ExecutionException::class)
        override fun get(): T = value

        @Throws(InterruptedException::class, ExecutionException::class, TimeoutException::class)
        override fun get(timeout: Long, unit: TimeUnit): T = value
    }

    companion object {
        private const val RESOURCES_VERSION = "1"
        private const val COLOR_BG = 0xFF060908.toInt()
        private const val COLOR_PRIMARY = 0xFFFFFFFF.toInt()
        private const val COLOR_SECONDARY = 0xFF94A39B.toInt()
        private const val ACCENT_OK = 0xFF7CE0A3.toInt()
        private const val ACCENT_WARN = 0xFFFFC46B.toInt()
    }
}
