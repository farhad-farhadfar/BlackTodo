package com.blacktodo

import android.content.Context
import android.content.res.ColorStateList
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.AbsListView
import android.widget.BaseAdapter
import android.widget.ImageButton
import android.widget.ImageView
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
    private val onDelete: (Long) -> Unit,
    private val onEdit: (Long) -> Unit
) : BaseAdapter() {

    /** Row whose checkbox should animate its tick on the next bind (set by row-tap / swipe). */
    var pendingAnimateId: Long = -1L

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
            view.findViewById(R.id.task_row),
            view.findViewById(R.id.task_check),
            view.findViewById(R.id.task_text),
            view.findViewById(R.id.task_notes),
            view.findViewById(R.id.task_reminder),
            view.findViewById(R.id.task_reminder_time),
            view.findViewById(R.id.task_meta),
            view.findViewById(R.id.task_priority),
            view.findViewById(R.id.task_category),
            view.findViewById(R.id.task_subtask_badge),
            view.findViewById(R.id.task_subtask_text),
            view.findViewById(R.id.task_edit),
            view.findViewById(R.id.task_delete)
        ).also { view.tag = it }

        // A recycled row may still carry the collapse/exit animation state of a deleted row.
        val lp = view.layoutParams
        if (lp != null && lp.height != ViewGroup.LayoutParams.WRAP_CONTENT) {
            lp.height = ViewGroup.LayoutParams.WRAP_CONTENT
            view.layoutParams = lp
        }
        view.alpha = 1f
        view.translationX = 0f
        view.setBackgroundResource(0)
        holder.row.translationX = 0f
        holder.row.setBackgroundResource(R.drawable.glass_surface)

        val task = tasks[position]
        val animate = task.id == pendingAnimateId
        pendingAnimateId = -1L

        holder.check.onCheckedChange = null
        holder.check.setChecked(task.done, animate)
        holder.check.onCheckedChange = { onToggle(task.id) }

        holder.text.text = task.text
        holder.text.paint.isStrikeThruText = task.done
        holder.text.setOnClickListener { onEdit(task.id) }

        val notes = task.notes.trim()
        if (notes.isNotEmpty()) {
            holder.notes.text = notes
            holder.notes.visibility = View.VISIBLE
        } else {
            holder.notes.visibility = View.GONE
        }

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

        val category = task.category.trim()
        if (category.isNotEmpty()) {
            holder.category.text = category
            holder.category.visibility = View.VISIBLE
        } else {
            holder.category.visibility = View.GONE
        }

        if (task.priority != Priority.NONE) {
            holder.priority.visibility = View.VISIBLE
            holder.priority.backgroundTintList =
                ColorStateList.valueOf(rowContext.getColor(Priority.colorRes(task.priority)))
        } else {
            holder.priority.visibility = View.GONE
        }

        if (task.subtasks.isNotEmpty()) {
            holder.subtaskBadge.visibility = View.VISIBLE
            holder.subtaskText.text = rowContext.getString(
                R.string.subtask_progress,
                task.subtasks.count { it.done },
                task.subtasks.size
            )
        } else {
            holder.subtaskBadge.visibility = View.GONE
        }

        val hasMeta = task.priority != Priority.NONE || category.isNotEmpty() ||
            task.subtasks.isNotEmpty() || notes.isNotEmpty()
        holder.meta.visibility = if (hasMeta) View.VISIBLE else View.GONE

        holder.edit.setOnClickListener { onEdit(task.id) }
        holder.delete.setOnClickListener { onDelete(task.id) }
        return view
    }

    private class ViewHolder(
        val row: View,
        val check: AnimatedCheckView,
        val text: TextView,
        val notes: TextView,
        val reminder: LinearLayout,
        val reminderTime: TextView,
        val meta: LinearLayout,
        val priority: View,
        val category: TextView,
        val subtaskBadge: LinearLayout,
        val subtaskText: TextView,
        val edit: ImageButton,
        val delete: ImageButton
    )
}
