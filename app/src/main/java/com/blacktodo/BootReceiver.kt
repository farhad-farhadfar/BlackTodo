package com.blacktodo

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** After a reboot, re-schedules every future reminder of an unfinished task. */
class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val now = System.currentTimeMillis()
        for (task in TaskRepository(
            context.getSharedPreferences("blacktodo", Context.MODE_PRIVATE)
        ).load()) {
            if (!task.done && task.remindAt > now) {
                AlarmHelper.schedule(context, task)
            }
        }
    }
}
