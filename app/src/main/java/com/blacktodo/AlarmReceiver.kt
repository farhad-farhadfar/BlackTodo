package com.blacktodo

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Fires the reminder notification at the scheduled time. */
class AlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getLongExtra("id", -1)
        val scheduledAt = intent.getLongExtra("at", 0)
        if (id < 0) return

        // Skip when the task changed since scheduling: done, edited, or deleted.
        val task = TaskRepository(context.getSharedPreferences("blacktodo", Context.MODE_PRIVATE))
            .load()
            .firstOrNull { it.id == id }
        if (task == null || task.done || task.remindAt != scheduledAt) return

        AlarmHelper.createChannel(context)

        val tap = PendingIntent.getActivity(
            context, 0,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = Notification.Builder(context, AlarmHelper.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_bell)
            .setContentTitle(context.getString(R.string.notif_title))
            .setContentText(task.text)
            .setContentIntent(tap)
            .setAutoCancel(true)
            .setColor(context.getColor(R.color.accent))
            .build()

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(AlarmHelper.requestCode(task.id), notification)
    }
}
