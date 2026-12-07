package az.zengyazici

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioManager
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.IBinder
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import android.telephony.PhoneStateListener
import android.telephony.TelephonyCallback
import android.telephony.TelephonyManager
import android.util.Log
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class CallMonitorService : Service() {

    companion object {
        const val ACTION_STOP = "az.zengyazici.STOP"
        const val PREFS = "prefs"
        const val KEY_SPEAKER = "auto_speaker"
        const val KEY_OUTGOING = "record_outgoing"
        private const val CHANNEL_ID = "zeng_yazici"
        private const val NOTIF_ID = 1
        private const val TAG = "ZengYazici"
    }

    private lateinit var tm: TelephonyManager
    private lateinit var am: AudioManager

    private var recorder: MediaRecorder? = null
    private var pfd: ParcelFileDescriptor? = null
    private var fileUri: Uri? = null
    private var recording = false
    private var wasRinging = false
    private var oldSpeaker = false

    private var legacyListener: PhoneStateListener? = null
    private var newCallback: Any? = null

    override fun onCreate() {
        super.onCreate()
        tm = getSystemService(Context.TELEPHONY_SERVICE) as TelephonyManager
        am = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        createChannel()
        val notif = buildNotification("Zəngləri gözləyir")
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(NOTIF_ID, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
        } else {
            startForeground(NOTIF_ID, notif)
        }
        registerStateListener()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        stopRecording()
        unregisterStateListener()
        super.onDestroy()
    }

    // ---------- Zəng vəziyyəti ----------

    @Suppress("DEPRECATION")
    private fun registerStateListener() {
        try {
            if (Build.VERSION.SDK_INT >= 31) {
                val cb = object : TelephonyCallback(), TelephonyCallback.CallStateListener {
                    override fun onCallStateChanged(state: Int) = handleState(state)
                }
                newCallback = cb
                tm.registerTelephonyCallback(mainExecutor, cb)
            } else {
                val l = object : PhoneStateListener() {
                    @Deprecated("Deprecated in Java")
                    override fun onCallStateChanged(state: Int, phoneNumber: String?) =
                        handleState(state)
                }
                legacyListener = l
                tm.listen(l, PhoneStateListener.LISTEN_CALL_STATE)
            }
        } catch (e: SecurityException) {
            Log.e(TAG, "READ_PHONE_STATE icazəsi yoxdur", e)
            stopSelf()
        }
    }

    @Suppress("DEPRECATION")
    private fun unregisterStateListener() {
        try {
            if (Build.VERSION.SDK_INT >= 31) {
                (newCallback as? TelephonyCallback)?.let { tm.unregisterTelephonyCallback(it) }
            } else {
                legacyListener?.let { tm.listen(it, PhoneStateListener.LISTEN_NONE) }
            }
        } catch (_: Exception) {
        }
    }

    private fun handleState(state: Int) {
        when (state) {
            TelephonyManager.CALL_STATE_RINGING -> wasRinging = true
            TelephonyManager.CALL_STATE_OFFHOOK -> {
                val recordOutgoing = getSharedPreferences(PREFS, MODE_PRIVATE)
                    .getBoolean(KEY_OUTGOING, false)
                if (!recording && (wasRinging || recordOutgoing)) startRecording()
            }
            TelephonyManager.CALL_STATE_IDLE -> {
                stopRecording()
                wasRinging = false
            }
        }
    }

    // ---------- Yazma ----------

    @Suppress("DEPRECATION")
    private fun startRecording() {
        val prefs = getSharedPreferences(PREFS, MODE_PRIVATE)

        if (prefs.getBoolean(KEY_SPEAKER, true)) {
            oldSpeaker = am.isSpeakerphoneOn
            am.isSpeakerphoneOn = true
        }

        val name = "Zeng_" + SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date()) + ".m4a"
        val values = ContentValues().apply {
            put(MediaStore.Audio.Media.DISPLAY_NAME, name)
            put(MediaStore.Audio.Media.MIME_TYPE, "audio/mp4")
            put(
                MediaStore.Audio.Media.RELATIVE_PATH,
                Environment.DIRECTORY_MUSIC + "/ZengYazilari"
            )
            put(MediaStore.Audio.Media.IS_PENDING, 1)
        }
        val uri = contentResolver.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, values)
        if (uri == null) {
            Log.e(TAG, "Fayl yaradıla bilmədi")
            return
        }
        fileUri = uri
        pfd = contentResolver.openFileDescriptor(uri, "w")

        try {
            val r = if (Build.VERSION.SDK_INT >= 31) MediaRecorder(this) else MediaRecorder()
            // Dinamik açıq olanda qarşı tərəfin səsi mikrofona düşür.
            r.setAudioSource(MediaRecorder.AudioSource.MIC)
            r.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            r.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            r.setAudioChannels(1)
            r.setAudioSamplingRate(44100)
            r.setAudioEncodingBitRate(128000)
            r.setOutputFile(pfd!!.fileDescriptor)
            r.prepare()
            r.start()
            recorder = r
            recording = true
            updateNotification("Zəng yazılır…")
        } catch (e: Exception) {
            Log.e(TAG, "Yazma başlamadı", e)
            cleanupFile(delete = true)
        }
    }

    @Suppress("DEPRECATION")
    private fun stopRecording() {
        if (!recording) return
        recording = false
        try {
            recorder?.stop()
        } catch (e: Exception) {
            Log.e(TAG, "stop xətası", e)
        }
        try {
            recorder?.release()
        } catch (_: Exception) {
        }
        recorder = null
        cleanupFile(delete = false)

        if (getSharedPreferences(PREFS, MODE_PRIVATE).getBoolean(KEY_SPEAKER, true)) {
            am.isSpeakerphoneOn = oldSpeaker
        }
        updateNotification("Zəngləri gözləyir")
    }

    private fun cleanupFile(delete: Boolean) {
        try {
            pfd?.close()
        } catch (_: Exception) {
        }
        pfd = null
        val uri = fileUri ?: return
        fileUri = null
        try {
            if (delete) {
                contentResolver.delete(uri, null, null)
            } else {
                val v = ContentValues().apply { put(MediaStore.Audio.Media.IS_PENDING, 0) }
                contentResolver.update(uri, v, null, null)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Fayl yenilənmədi", e)
        }
    }

    // ---------- Bildiriş ----------

    private fun createChannel() {
        val ch = NotificationChannel(CHANNEL_ID, "Zəng yazıcı", NotificationManager.IMPORTANCE_LOW)
        (getSystemService(NOTIFICATION_SERVICE) as NotificationManager).createNotificationChannel(ch)
    }

    private fun buildNotification(text: String): Notification =
        Notification.Builder(this, CHANNEL_ID)
            .setContentTitle("Zəng Yazıcı")
            .setContentText(text)
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setOngoing(true)
            .build()

    private fun updateNotification(text: String) {
        (getSystemService(NOTIFICATION_SERVICE) as NotificationManager)
            .notify(NOTIF_ID, buildNotification(text))
    }
}
