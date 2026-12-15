package com.blacktodo

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build

/** Schedules per-task reminders with AlarmManager; exact when the system allows. */
object AlarmHelper {

    const val CHANNEL_ID = "reminders"

    fun createChannel(context: Context) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.notif_channel),
            NotificationManager.IMPORTANCE_HIGH
        )
        channel.description = context.getString(R.string.notif_channel_desc)
        nm.createNotificationChannel(channel)
    }

    fun requestCode(taskId: Long): Int = (taskId % Int.MAX_VALUE).toInt()

    private fun pi(context: Context, task: Task): PendingIntent {
        val intent = Intent(context, AlarmReceiver::class.java)
            .putExtra("id", task.id)
            .putExtra("text", task.text)
            .putExtra("at", task.remindAt)
        return PendingIntent.getBroadcast(
            context,
            requestCode(task.id),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    /** Schedules (or re-schedules) the reminder; cancels when there is nothing future to ring. */
    fun schedule(context: Context, task: Task) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        if (task.done || task.remindAt <= System.currentTimeMillis()) {
            am.cancel(pi(context, task))
            return
        }
        val exactAllowed = Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()
        if (exactAllowed) {
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, task.remindAt, pi(context, task))
        } else {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, task.remindAt, pi(context, task))
        }
    }

    fun cancel(context: Context, task: Task) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        am.cancel(pi(context, task))
    }
}
