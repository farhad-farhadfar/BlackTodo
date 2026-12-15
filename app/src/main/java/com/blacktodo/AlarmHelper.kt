package com.blacktodo

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import java.util.Calendar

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

    /**
     * First occurrence of a repeating reminder strictly after [after].
     * Anchored to the task's original start time so clamped months never drift.
     * Calendar.add(MONTH, n) clamps the day-of-month to the last day of shorter months.
     */
    fun nextOccurrence(base: Long, repeat: Repeat, after: Long): Long {
        if (repeat == Repeat.NONE || base <= 0) return 0
        val anchor = Calendar.getInstance()
        anchor.timeInMillis = base
        var step = 0
        while (true) {
            step++
            if (step > 10000) return 0
            val candidate = Calendar.getInstance()
            candidate.timeInMillis = base
            when (repeat) {
                Repeat.DAILY -> candidate.add(Calendar.DAY_OF_YEAR, step)
                Repeat.WEEKLY -> candidate.add(Calendar.DAY_OF_YEAR, step * 7)
                Repeat.MONTHLY -> candidate.add(Calendar.MONTH, step)
                else -> return 0
            }
            // The anchor itself carries seconds/ms; compare against `after` on the same scale.
            if (candidate.timeInMillis > after) return candidate.timeInMillis
        }
    }
}
