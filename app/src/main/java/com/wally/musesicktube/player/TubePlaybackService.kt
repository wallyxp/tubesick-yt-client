package com.wally.musesicktube.player

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import android.os.Build
import android.os.IBinder
import androidx.annotation.OptIn
import androidx.core.content.ContextCompat
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.PlayerNotificationManager
import coil.imageLoader
import coil.request.ImageRequest
import com.wally.musesicktube.MainActivity
import com.wally.musesicktube.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

@OptIn(UnstableApi::class)
class TubePlaybackService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var notificationManager: PlayerNotificationManager? = null

    override fun onCreate() {
        super.onCreate()
        ensureChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        attachToActivePlayer()
        return START_NOT_STICKY
    }

    private fun attachToActivePlayer() {
        val player = activePlayer
        if (player == null) {
            stopSelf()
            return
        }

        if (notificationManager == null) {
            notificationManager = PlayerNotificationManager.Builder(
                this,
                NOTIFICATION_ID,
                CHANNEL_ID
            )
                .setMediaDescriptionAdapter(object : PlayerNotificationManager.MediaDescriptionAdapter {
                    override fun getCurrentContentTitle(player: Player): CharSequence {
                        return activeTitle.ifBlank { "tubesick" }
                    }

                    override fun createCurrentContentIntent(player: Player): PendingIntent? {
                        val intent = Intent(this@TubePlaybackService, MainActivity::class.java).apply {
                            this.flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                            putExtra(EXTRA_OPEN_WATCH, true)
                        }
                        return PendingIntent.getActivity(
                            this@TubePlaybackService,
                            101,
                            intent,
                            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                        )
                    }

                    override fun getCurrentContentText(player: Player): CharSequence? {
                        return activeChannel.takeIf { it.isNotBlank() }
                    }

                    override fun getCurrentLargeIcon(
                        player: Player,
                        callback: PlayerNotificationManager.BitmapCallback
                    ): Bitmap? {
                        val url = activeThumbUrl
                        if (url.isBlank()) return null
                        if (url == cachedThumbUrl && cachedThumbBitmap != null) {
                            return cachedThumbBitmap
                        }
                        serviceScope.launch(Dispatchers.IO) {
                            val req = ImageRequest.Builder(this@TubePlaybackService)
                                .data(url)
                                .allowHardware(false)
                                .size(256, 256)
                                .build()
                            val res = this@TubePlaybackService.imageLoader.execute(req)
                            val bmp = (res.drawable as? BitmapDrawable)?.bitmap
                            if (bmp != null) {
                                cachedThumbUrl = url
                                cachedThumbBitmap = bmp
                                callback.onBitmap(bmp)
                            }
                        }
                        return cachedThumbBitmap
                    }
                })
                .setNotificationListener(object : PlayerNotificationManager.NotificationListener {
                    override fun onNotificationPosted(
                        notificationId: Int,
                        notification: Notification,
                        ongoing: Boolean
                    ) {
                        if (ongoing) {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                                startForeground(
                                    notificationId,
                                    notification,
                                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
                                )
                            } else {
                                startForeground(notificationId, notification)
                            }
                        } else {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                                stopForeground(STOP_FOREGROUND_DETACH)
                            } else {
                                @Suppress("DEPRECATION")
                                stopForeground(false)
                            }
                        }
                    }

                    override fun onNotificationCancelled(notificationId: Int, dismissedByUser: Boolean) {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                            stopForeground(STOP_FOREGROUND_REMOVE)
                        } else {
                            @Suppress("DEPRECATION")
                            stopForeground(true)
                        }
                        stopSelf()
                    }
                })
                .setSmallIconResourceId(R.mipmap.ic_launcher)
                .build().apply {
                    setUsePlayPauseActions(true)
                    setUseRewindAction(true)
                    setUseFastForwardAction(true)
                    setUseNextAction(false)
                    setUsePreviousAction(false)
                    setPlayer(player)
                }
        } else {
            notificationManager?.setPlayer(player)
            notificationManager?.invalidate()
        }
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val mgr = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (mgr.getNotificationChannel(CHANNEL_ID) == null) {
                val ch = NotificationChannel(
                    CHANNEL_ID,
                    "tubesick playback",
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = "Media controls for playing audio and video"
                    setShowBadge(false)
                }
                mgr.createNotificationChannel(ch)
            }
        }
    }

    override fun onDestroy() {
        notificationManager?.setPlayer(null)
        notificationManager = null
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val CHANNEL_ID = "tubesick_playback_channel"
        const val NOTIFICATION_ID = 4102
        const val EXTRA_OPEN_WATCH = "open_watch"

        @Volatile
        private var activePlayer: Player? = null
        @Volatile
        private var activeTitle: String = ""
        @Volatile
        private var activeChannel: String = ""
        @Volatile
        private var activeThumbUrl: String = ""
        @Volatile
        private var cachedThumbUrl: String = ""
        @Volatile
        private var cachedThumbBitmap: Bitmap? = null

        fun startOrUpdate(
            context: Context,
            player: Player,
            title: String,
            channel: String,
            thumbUrl: String
        ) {
            activePlayer = player
            activeTitle = title
            activeChannel = channel
            activeThumbUrl = thumbUrl
            val appCtx = context.applicationContext
            val intent = Intent(appCtx, TubePlaybackService::class.java)
            runCatching {
                ContextCompat.startForegroundService(appCtx, intent)
            }.onFailure {
                runCatching { appCtx.startService(intent) }
            }
        }

        fun stop(context: Context) {
            activePlayer = null
            activeTitle = ""
            activeChannel = ""
            activeThumbUrl = ""
            runCatching {
                context.applicationContext.stopService(Intent(context.applicationContext, TubePlaybackService::class.java))
            }
        }
    }
}
