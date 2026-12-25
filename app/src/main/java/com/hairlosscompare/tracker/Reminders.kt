package com.hairlosscompare.tracker

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/** Reminders made by the phone itself. None of them names a medicine or says "hair", so nobody reads it on a lock screen. */
object Reminders {
    private const val CHANNEL = "reminders"

    fun createChannel(context: Context) =
        NotificationManagerCompat.from(context).createNotificationChannel(NotificationChannel(CHANNEL, "Reminders", NotificationManager.IMPORTANCE_DEFAULT))

    /** Whether the phone lets this app show one. */
    fun allowed(context: Context) = NotificationManagerCompat.from(context).areNotificationsEnabled() &&
        (Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED)

    fun nextDaily(minutes: Int, now: LocalDateTime): LocalDateTime =
        now.toLocalDate().atTime(LocalTime.of(minutes / 60, minutes % 60)).let { if (it.isAfter(now)) it else it.plusDays(1) }

    fun nextPhoto(day: Int, now: LocalDateTime): LocalDateTime =
        now.toLocalDate().withDayOfMonth(day).atTime(10, 0).let { if (it.isAfter(now)) it else it.plusMonths(1) }

    fun set(context: Context, times: ReminderTimes) {
        val now = LocalDateTime.now()
        plan(context, "daily", times.daily?.let { nextDaily(it, now) })
        plan(context, "photo", times.photo?.let { nextPhoto(it, now) })
    }

    private fun plan(context: Context, kind: String, at: LocalDateTime?) {
        val alarms = context.getSystemService(AlarmManager::class.java)
        val ring = PendingIntent.getBroadcast(context, kind.hashCode(), Intent(context, ReminderReceiver::class.java).setAction(kind), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        if (at == null) alarms.cancel(ring)
        else alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(), ring)
    }

    fun show(context: Context, kind: String) {
        if (!allowed(context)) return
        val open = PendingIntent.getActivity(context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val daily = kind == "daily"
        val note = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_reminder)
            .setColor(context.getColor(R.color.brand))
            .setContentTitle(if (daily) "Time for your daily routine" else "Time for your monthly photo")
            .setContentText(if (daily) "Tick it off when it's done." else "Same place, same light. It takes a minute.")
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        context.getSystemService(NotificationManager::class.java).notify(kind.hashCode(), note)
    }
}

/** A reminder rings: it is shown, and the next one is set. */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val diary = (context.applicationContext as App).diary
        val kind = intent.action ?: return
        val wanted = if (kind == "daily") diary.reminders.daily != null && !diary.isDone(Day.today) else diary.reminders.photo != null
        if (wanted) Reminders.show(context, kind)
        Reminders.set(context, diary.reminders)
    }
}

/** The phone was off, or its clock was changed: the reminders are set again. */
class RestartReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) = Reminders.set(context, (context.applicationContext as App).diary.reminders)
}
