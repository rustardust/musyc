package dev.musyc.app.play

import android.app.PendingIntent
import android.content.Intent
import androidx.media3.datasource.DataSourceBitmapLoader
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import dev.musyc.app.MainActivity
import dev.musyc.app.R

class PlaybackService : MediaSessionService() {
    private var session: MediaSession? = null

    override fun onCreate() {
        super.onCreate()
        PlaybackManager.init(this)
        val openApp = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        session = MediaSession.Builder(this, PlaybackManager.player)
            .setSessionActivity(openApp)
            .setBitmapLoader(DataSourceBitmapLoader(this))
            .build()
        // 使用 Media3 自带媒体通知：通知栏 / 锁屏 / 媒体中心由系统媒体卡片统一管理。
        setMediaNotificationProvider(
            DefaultMediaNotificationProvider.Builder(this)
                .setNotificationId(NOTIFICATION_ID)
                .setChannelId(CHANNEL_ID)
                .setChannelName(R.string.playback_channel)
                .build()
                .apply { setSmallIcon(R.drawable.ic_stat_music) },
        )
        session?.let { addSession(it) }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = session

    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = session?.player
        if (player == null || !player.playWhenReady || player.mediaItemCount == 0) {
            PlaybackManager.flush()
            stopSelf()
        }
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        PlaybackManager.flush()
        session?.let {
            removeSession(it)
            it.player.pause()
            it.release()
        }
        session = null
        super.onDestroy()
    }

    private companion object {
        const val CHANNEL_ID = "musyc-playback"
        const val NOTIFICATION_ID = 1
    }
}
