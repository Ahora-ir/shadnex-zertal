package ir.zertal.shadnex

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import androidx.core.app.NotificationCompat
import com.chaquo.python.Python
import com.chaquo.python.android.AndroidPlatform
import org.json.JSONObject
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

class ShadService : Service() {
    private val executor: ExecutorService = Executors.newSingleThreadExecutor()
    private val handler = Handler(Looper.getMainLooper())
    private var lastActivityCount = 0
    private var started = false

    override fun onCreate() {
        super.onCreate()
        createChannels()
        startForeground(NOTIFICATION_ID, ongoingNotification())
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            executor.execute {
                runCatching { backend().callAttr("stop") }
                    .onFailure { updateNotification("قطع اتصال با خطا روبه‌رو شد") }
                stopSelf()
            }
            return START_NOT_STICKY
        }
        if (!started) {
            started = true
            executor.execute {
                try {
                    val session = SessionVault(this).read()
                    if (session == null) {
                        stopSelf()
                        return@execute
                    }
                    val backend = backend()
                    backend.callAttr("initialize", filesDir.resolve("shadnex").absolutePath)
                    val preferences = getSharedPreferences("shadnex", MODE_PRIVATE)
                    val name = preferences.getString("full_name", "") ?: ""
                    val result = JSONObject(
                        backend.callAttr("start_bot", session, name, settingsJson(preferences)).toString(),
                    )
                    if (!result.optBoolean("ok")) {
                        updateNotification(result.optString("error", "اتصال برقرار نشد"))
                    }
                    handler.post(pollStatus)
                } catch (error: Exception) {
                    updateNotification("راه‌اندازی سرویس انجام نشد")
                    stopSelf()
                }
            }
        }
        return START_STICKY
    }

    private val pollStatus = object : Runnable {
        override fun run() {
            executor.execute {
                try {
                    val state = JSONObject(backend().callAttr("status").toString())
                    val count = state.optInt("activity_count")
                    if (
                        count > lastActivityCount &&
                        state.optJSONObject("settings")?.optBoolean("alert", false) == true
                    ) {
                        notifyGroupActivity()
                    }
                    lastActivityCount = count
                    updateNotification(
                        if (state.optBoolean("connected")) "اتصال حساب برقرار است"
                        else "اتصال شاد قطع شده است",
                    )
                    handler.postDelayed(this, POLL_INTERVAL_MS)
                } catch (error: Exception) {
                    updateNotification("دریافت وضعیت اتصال ناموفق بود")
                    handler.postDelayed(this, POLL_INTERVAL_MS)
                }
            }
        }
    }

    private fun backend() = run {
        if (!Python.isStarted()) Python.start(AndroidPlatform(applicationContext))
        Python.getInstance().getModule("shadnex_backend")
    }

    private fun settingsJson(preferences: android.content.SharedPreferences): String =
        JSONObject().apply {
            put("tired", preferences.getBoolean("tired", true))
            put("present", preferences.getBoolean("present", true))
            put("poll", preferences.getBoolean("poll", true))
            put("alert", preferences.getBoolean("alert", false))
        }.toString()

    private fun ongoingNotification(): Notification =
        NotificationCompat.Builder(this, SERVICE_CHANNEL)
            .setSmallIcon(R.drawable.ic_launcher)
            .setContentTitle("SHADNEX")
            .setContentText("در حال راه‌اندازی اتصال شاد")
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(appPendingIntent())
            .build()

    private fun updateNotification(message: String) {
        val notification = NotificationCompat.Builder(this, SERVICE_CHANNEL)
            .setSmallIcon(R.drawable.ic_launcher)
            .setContentTitle("SHADNEX")
            .setContentText(message)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(appPendingIntent())
            .build()
        getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, notification)
    }

    private fun notifyGroupActivity() {
        val notification = NotificationCompat.Builder(this, ALERT_CHANNEL)
            .setSmallIcon(R.drawable.ic_launcher)
            .setContentTitle("فعالیت گروه شاد")
            .setContentText("در یکی از گروه‌های حساب شما فعالیت جدیدی رخ داد.")
            .setAutoCancel(true)
            .setContentIntent(appPendingIntent())
            .build()
        getSystemService(NotificationManager::class.java).notify(ACTIVITY_NOTIFICATION_ID, notification)
    }

    private fun appPendingIntent(): PendingIntent =
        PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    private fun createChannels() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(SERVICE_CHANNEL, "وضعیت سرویس", NotificationManager.IMPORTANCE_LOW),
        )
        manager.createNotificationChannel(
            NotificationChannel(ALERT_CHANNEL, "هشدار فعالیت گروه", NotificationManager.IMPORTANCE_HIGH),
        )
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        executor.shutdown()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val ACTION_STOP = "ir.zertal.shadnex.STOP_SERVICE"
        private const val SERVICE_CHANNEL = "shadnex_service"
        private const val ALERT_CHANNEL = "shadnex_group_alert"
        private const val NOTIFICATION_ID = 1101
        private const val ACTIVITY_NOTIFICATION_ID = 1102
        private const val POLL_INTERVAL_MS = 5_000L

        fun start(context: Context) {
            val intent = Intent(context, ShadService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) context.startForegroundService(intent)
            else context.startService(intent)
        }

        fun stop(context: Context) {
            context.startService(Intent(context, ShadService::class.java).setAction(ACTION_STOP))
        }
    }
}
