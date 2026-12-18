package com.fitpulse.planner.rest

import android.Manifest
import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.fitpulse.planner.MainActivity
import com.fitpulse.planner.R

data class RestTimerSnapshot(
    val active: Boolean = false,
    val totalSeconds: Int = 0,
    val remainingSeconds: Int = 0,
    val running: Boolean = false,
    val endAtMillis: Long = 0L,
    val exerciseName: String = "",
    val exerciseId: String = "",
    val date: String = "",
)

class RestTimerStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun read(): RestTimerSnapshot? {
        if (!prefs.getBoolean(KEY_ACTIVE, false)) return null
        return RestTimerSnapshot(
            active = true,
            totalSeconds = prefs.getInt(KEY_TOTAL, 0),
            remainingSeconds = prefs.getInt(KEY_REMAINING, 0),
            running = prefs.getBoolean(KEY_RUNNING, false),
            endAtMillis = prefs.getLong(KEY_END_AT, 0L),
            exerciseName = prefs.getString(KEY_NAME, "").orEmpty(),
            exerciseId = prefs.getString(KEY_EXERCISE_ID, "").orEmpty(),
            date = prefs.getString(KEY_DATE, "").orEmpty(),
        )
    }

    fun save(snapshot: RestTimerSnapshot) {
        prefs.edit()
            .putBoolean(KEY_ACTIVE, snapshot.active)
            .putInt(KEY_TOTAL, snapshot.totalSeconds)
            .putInt(KEY_REMAINING, snapshot.remainingSeconds)
            .putBoolean(KEY_RUNNING, snapshot.running)
            .putLong(KEY_END_AT, snapshot.endAtMillis)
            .putString(KEY_NAME, snapshot.exerciseName)
            .putString(KEY_EXERCISE_ID, snapshot.exerciseId)
            .putString(KEY_DATE, snapshot.date)
            .apply()
    }

    fun clear() {
        prefs.edit().clear().apply()
    }

    private companion object {
        const val PREFS_NAME = "fitpulse_rest_timer"
        const val KEY_ACTIVE = "active"
        const val KEY_TOTAL = "total"
        const val KEY_REMAINING = "remaining"
        const val KEY_RUNNING = "running"
        const val KEY_END_AT = "end_at"
        const val KEY_NAME = "exercise_name"
        const val KEY_EXERCISE_ID = "exercise_id"
        const val KEY_DATE = "date"
    }
}

object RestTimerScheduler {
    const val ACTION_REST_DONE = "com.fitpulse.planner.action.REST_DONE"
    private const val REQUEST_CODE = 4101

    fun schedule(context: Context, endAtMillis: Long) {
        val appContext = context.applicationContext
        val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pendingIntent = donePendingIntent(appContext)
        alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, endAtMillis, pendingIntent)
    }

    fun cancel(context: Context) {
        val appContext = context.applicationContext
        val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        alarmManager.cancel(donePendingIntent(appContext))
    }

    private fun donePendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, RestTimerReceiver::class.java).setAction(ACTION_REST_DONE)
        return PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}

class RestTimerReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val appContext = context.applicationContext
        val store = RestTimerStore(appContext)
        val saved = store.read() ?: return
        val now = System.currentTimeMillis()
        if (saved.active && saved.running && saved.endAtMillis <= now + 1_000L) {
            store.save(saved.copy(running = false, remainingSeconds = 0))
            RestTimerNotifications.showFinished(appContext, saved)
            vibrate(appContext)
        } else if (saved.active && saved.running) {
            // 个别系统可能提前唤醒，重新登记一次以确保最终提醒不会丢失。
            RestTimerScheduler.schedule(appContext, saved.endAtMillis)
        }
    }

    @Suppress("DEPRECATION")
    private fun vibrate(context: Context) {
        val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as android.os.VibratorManager
            manager.defaultVibrator
        } else {
            context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        }
        if (vibrator.hasVibrator()) {
            vibrator.vibrate(VibrationEffect.createWaveform(longArrayOf(0L, 350L, 150L, 350L), -1))
        }
    }
}

object RestTimerNotifications {
    private const val CHANNEL_RUNNING = "fitpulse_rest_running"
    private const val CHANNEL_DONE = "fitpulse_rest_done"
    private const val RUNNING_ID = 4101
    private const val DONE_ID = 4102

    fun ensureChannels(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val running = NotificationChannel(
            CHANNEL_RUNNING,
            "组间休息倒计时",
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = "锁屏和通知栏显示组间休息剩余时间"
            setShowBadge(false)
        }
        val done = NotificationChannel(
            CHANNEL_DONE,
            "休息结束提醒",
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = "组间休息结束时响铃并震动"
            enableVibration(true)
            vibrationPattern = longArrayOf(0L, 350L, 150L, 350L)
        }
        manager.createNotificationChannel(running)
        manager.createNotificationChannel(done)
    }

    fun showOngoing(context: Context, snapshot: RestTimerSnapshot) {
        ensureChannels(context)
        NotificationManagerCompat.from(context).cancel(DONE_ID)
        val builder = NotificationCompat.Builder(context, CHANNEL_RUNNING)
            .setSmallIcon(R.drawable.ic_notification_timer)
            .setContentTitle("组间休息 · ${snapshot.exerciseName.ifBlank { "训练计时" }}")
            .setContentText(if (snapshot.running) "倒计时进行中，点按返回训练" else "计时已暂停，点按返回训练")
            .setContentIntent(openAppIntent(context))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_STOPWATCH)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
        if (snapshot.running && snapshot.endAtMillis > System.currentTimeMillis()) {
            builder.setWhen(snapshot.endAtMillis)
                .setUsesChronometer(true)
                .setChronometerCountDown(true)
        }
        notifySafely(context, RUNNING_ID, builder.build())
    }

    fun showFinished(context: Context, snapshot: RestTimerSnapshot) {
        ensureChannels(context)
        NotificationManagerCompat.from(context).cancel(RUNNING_ID)
        val text = if (snapshot.exerciseName.isBlank()) "可以开始下一组了" else "${snapshot.exerciseName} · 可以开始下一组了"
        val builder = NotificationCompat.Builder(context, CHANNEL_DONE)
            .setSmallIcon(R.drawable.ic_notification_timer)
            .setContentTitle("休息结束")
            .setContentText(text)
            .setContentIntent(openAppIntent(context))
            .setAutoCancel(true)
            .setTimeoutAfter(90_000L)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
        notifySafely(context, DONE_ID, builder.build())
    }

    fun cancelOngoing(context: Context) {
        NotificationManagerCompat.from(context).cancel(RUNNING_ID)
    }

    fun cancelAll(context: Context) {
        NotificationManagerCompat.from(context).cancel(RUNNING_ID)
        NotificationManagerCompat.from(context).cancel(DONE_ID)
    }

    private fun openAppIntent(context: Context): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            context,
            4100,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    // 先校验系统通知开关与 Android 13+ 的 POST_NOTIFICATIONS 权限，再捕获可能的 SecurityException。
    @SuppressLint("MissingPermission")
    private fun notifySafely(context: Context, id: Int, notification: android.app.Notification) {
        val manager = NotificationManagerCompat.from(context)
        if (!manager.areNotificationsEnabled()) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        runCatching { manager.notify(id, notification) }
    }
}