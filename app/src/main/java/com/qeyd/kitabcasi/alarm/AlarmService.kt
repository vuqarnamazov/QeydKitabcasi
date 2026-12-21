package com.qeyd.kitabcasi.alarm

import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.VibrationEffect
import android.os.Vibrator
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import com.qeyd.kitabcasi.app
import com.qeyd.kitabcasi.data.Reminder

/**
 * Seçilmiş audio faylı çalır. Android 8+ bildiriş kanalının səsini sonradan dəyişməyə
 * icazə vermir, ona görə hər xəbərdarlığın öz səsi yalnız belə mümkündür.
 */
class AlarmService : Service() {
    private data class Ringing(val id: Int, val title: String, val note: String)

    private val handler = Handler(Looper.getMainLooper())
    private var player: MediaPlayer? = null
    private var current: Ringing? = null
    private val vibrator by lazy { @Suppress("DEPRECATION") (getSystemService(Context.VIBRATOR_SERVICE) as Vibrator) }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_RING -> ring(intent)
            ACTION_SNOOZE -> {
                app.scheduler.snooze(intent.getIntExtra(EXTRA_ID, 0), SNOOZE_MS)
                finish(keepNotification = false)
            }
            else -> finish(keepNotification = false)
        }
        return START_NOT_STICKY
    }

    private fun ring(intent: Intent) {
        // Eyni anda ikinci xəbərdarlıq gəlsə, birincisinin bildirişi ekranda qalır
        val previous = current
        val now = Ringing(
            intent.getIntExtra(EXTRA_ID, 0),
            intent.getStringExtra(EXTRA_TITLE).orEmpty(),
            intent.getStringExtra(EXTRA_NOTE).orEmpty(),
        )
        current = now
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
        } else 0
        ServiceCompat.startForeground(this, FOREGROUND_ID, app.notifier.ringing(now.id, now.title, now.note), type)
        if (previous != null && previous.id != now.id) {
            app.notifier.showQuiet(previous.id, previous.title, previous.note)
        }
        NotificationManagerCompat.from(this).cancel(now.id)

        stopSound()
        val sound = intent.getStringExtra(EXTRA_SOUND).orEmpty()
        val custom = sound.isNotBlank() && play(app.files.soundUri(sound))
        if (!custom) RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)?.let(::play)
        vibrate()
        handler.removeCallbacksAndMessages(null)
        handler.postDelayed({ finish(keepNotification = true) }, MAX_RING_MS)
    }

    /** Səsi zəngli saat səviyyəsi ilə, dövri olaraq çalır. Fayl açılmasa false. */
    private fun play(uri: Uri): Boolean {
        val mp = MediaPlayer()
        return try {
            mp.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build(),
            )
            mp.setWakeMode(this, PowerManager.PARTIAL_WAKE_LOCK)
            mp.setDataSource(this, uri)
            mp.isLooping = true
            mp.prepare()
            mp.start()
            player = mp
            true
        } catch (_: Exception) {
            mp.release()
            false
        }
    }

    private fun vibrate() {
        val pattern = longArrayOf(0, 500, 700)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            vibrator.vibrate(VibrationEffect.createWaveform(pattern, 0))
        } else {
            @Suppress("DEPRECATION") vibrator.vibrate(pattern, 0)
        }
    }

    private fun stopSound() {
        player?.release()
        player = null
        vibrator.cancel()
    }

    private fun finish(keepNotification: Boolean) {
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        if (keepNotification) current?.let { app.notifier.showQuiet(it.id, it.title, it.note) }
        current = null
        stopSelf()
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        stopSound()
        super.onDestroy()
    }

    companion object {
        const val ACTION_STOP = "stop"
        const val ACTION_SNOOZE = "snooze"
        private const val ACTION_RING = "ring"
        private const val EXTRA_ID = "id"
        private const val EXTRA_TITLE = "title"
        private const val EXTRA_NOTE = "note"
        private const val EXTRA_SOUND = "sound"
        private const val FOREGROUND_ID = -200
        private const val MAX_RING_MS = 60_000L
        private const val SNOOZE_MS = 10 * 60_000L

        fun ringIntent(context: Context, item: Reminder): Intent =
            Intent(context, AlarmService::class.java).setAction(ACTION_RING)
                .putExtra(EXTRA_ID, item.id)
                .putExtra(EXTRA_TITLE, context.app.notifier.titleOf(item))
                .putExtra(EXTRA_NOTE, item.note)
                .putExtra(EXTRA_SOUND, item.sound)

        fun actionIntent(context: Context, action: String, id: Int): PendingIntent = PendingIntent.getService(
            context, id, Intent(context, AlarmService::class.java).setAction(action).putExtra(EXTRA_ID, id),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}
