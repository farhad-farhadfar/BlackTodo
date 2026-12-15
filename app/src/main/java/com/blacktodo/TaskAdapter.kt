package com.blacktodo

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.CheckBox
import android.widget.ImageButton
import android.widget.TextView

class TaskAdapter(
    context: android.content.Context,
    val tasks: MutableList<Task>,
    private val onToggle: (Int) -> Unit,
    private val onDelete: (Int) -> Unit
) : BaseAdapter() {

    private val inflater = LayoutInflater.from(context)

    override fun getCount(): Int = tasks.size
    override fun getItem(position: Int): Task = tasks[position]
    override fun getItemId(position: Int): Long = tasks[position].id

    override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
        val view = convertView ?: inflater.inflate(R.layout.item_task, parent, false)
        val holder = view.tag as? ViewHolder ?: ViewHolder(
            view.findViewById(R.id.task_check),
            view.findViewById(R.id.task_text),
            view.findViewById(R.id.task_delete)
        ).also { view.tag = it }

        val task = tasks[position]

        holder.check.setOnCheckedChangeListener(null)
        holder.check.isChecked = task.done
        holder.check.setOnCheckedChangeListener { _, _ -> onToggle(position) }

        holder.text.text = task.text
        holder.text.paint.isStrikeThruText = task.done

        holder.delete.setOnClickListener { onDelete(position) }
        return view
    }

    private class ViewHolder(
        val check: CheckBox,
        val text: TextView,
        val delete: ImageButton
    )
}
