package com.blacktodo

import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.CheckBox
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.TextView
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Renders the filtered task list; callbacks carry task ids, not positions. */
class TaskAdapter(
    context: Context,
    var tasks: MutableList<Task>,
    private val onToggle: (Long) -> Unit,
    private val onDelete: (Long) -> Unit
) : BaseAdapter() {

    private val rowContext: Context = context
    private val inflater = LayoutInflater.from(context)
    private val timeFormat = SimpleDateFormat("d MMM, HH:mm", Locale.getDefault())

    fun replaceList(newTasks: List<Task>) {
        tasks = newTasks.toMutableList()
        notifyDataSetChanged()
    }

    fun taskAt(position: Int): Task = tasks[position]

    override fun getCount(): Int = tasks.size
    override fun getItem(position: Int): Task = tasks[position]
    override fun getItemId(position: Int): Long = tasks[position].id

    override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
        val view = convertView ?: inflater.inflate(R.layout.item_task, parent, false)
        val holder = view.tag as? ViewHolder ?: ViewHolder(
            view.findViewById(R.id.task_check),
            view.findViewById(R.id.task_text),
            view.findViewById(R.id.task_reminder),
            view.findViewById(R.id.task_reminder_time),
            view.findViewById(R.id.task_delete)
        ).also { view.tag = it }

        val task = tasks[position]

        holder.check.setOnCheckedChangeListener(null)
        holder.check.isChecked = task.done
        holder.check.setOnCheckedChangeListener { _, _ -> onToggle(task.id) }

        holder.text.text = task.text
        holder.text.paint.isStrikeThruText = task.done

        if (task.remindAt > 0) {
            holder.reminder.visibility = View.VISIBLE
            var label = timeFormat.format(Date(task.remindAt))
            if (task.repeat != Repeat.NONE) {
                label += " · " + rowContext.getString(Repeat.labelRes(task.repeat))
            }
            holder.reminderTime.text = label
            val overdue = !task.done && task.remindAt < System.currentTimeMillis()
            holder.reminderTime.setTextColor(rowContext.getColor(if (overdue) R.color.accent else R.color.text_secondary))
        } else {
            holder.reminder.visibility = View.GONE
        }

        holder.delete.setOnClickListener { onDelete(task.id) }
        return view
    }

    private class ViewHolder(
        val check: CheckBox,
        val text: TextView,
        val reminder: LinearLayout,
        val reminderTime: TextView,
        val delete: ImageButton
    )
}
