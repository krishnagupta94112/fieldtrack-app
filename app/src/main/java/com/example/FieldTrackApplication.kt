package com.example

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.decode.SvgDecoder
import com.example.data.local.FieldTrackDatabase
import com.example.data.local.SecureSessionStore
import com.example.data.network.ApiClientFactory
import com.example.data.repository.FieldTrackRepository
import com.example.sync.SyncEngine
import org.osmdroid.config.Configuration
import java.io.File

class AppContainer(context: Context) {
    val sessionStore = SecureSessionStore(context)
    val database = FieldTrackDatabase.getInstance(context)
    val apiFactory = ApiClientFactory(sessionStore)
    val syncEngine = SyncEngine(context, database, sessionStore, apiFactory)
    val repository = FieldTrackRepository(context, database, sessionStore, apiFactory, syncEngine)
}

class FieldTrackApplication : Application(), ImageLoaderFactory {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        createNotificationChannels()
        configureOsmdroid()
    }

    private fun createNotificationChannels() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val trackingChannel = NotificationChannel(
            CHANNEL_TRACKING,
            getString(R.string.tracking_channel_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = getString(R.string.tracking_channel_description)
            setShowBadge(false)
        }
        val alertsChannel = NotificationChannel(
            CHANNEL_ALERTS,
            getString(R.string.alerts_channel_name),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = getString(R.string.alerts_channel_description)
        }
        nm.createNotificationChannel(trackingChannel)
        nm.createNotificationChannel(alertsChannel)
    }

    private fun configureOsmdroid() {
        runCatching {
            val osmConfig = Configuration.getInstance()
            osmConfig.userAgentValue = "$packageName/${BuildConfig.VERSION_NAME}"
            val cacheDir = File(cacheDir, "osmdroid").apply { mkdirs() }
            osmConfig.osmdroidBasePath = cacheDir
            osmConfig.osmdroidTileCache = File(cacheDir, "tiles").apply { mkdirs() }
        }
    }

    override fun newImageLoader(): ImageLoader {
        return ImageLoader.Builder(this)
            .okHttpClient(container.apiFactory.okHttpClient)
            .components {
                // Seeded demo photos may be .svg per MOBILE_API_CONTRACT.md
                add(SvgDecoder.Factory())
            }
            .crossfade(true)
            .build()
    }

    companion object {
        const val CHANNEL_TRACKING = "fieldtrack_tracking_channel"
        const val CHANNEL_ALERTS = "fieldtrack_alerts_channel"
    }
}
