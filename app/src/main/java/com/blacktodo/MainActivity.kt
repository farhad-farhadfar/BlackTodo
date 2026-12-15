package com.blacktodo

import android.app.Activity
import android.app.Dialog
import android.os.Bundle
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.Window
import android.view.WindowManager
import android.widget.Button
import android.widget.EditText
import android.widget.ImageButton
import android.widget.ListView
import android.widget.TextView

class MainActivity : Activity() {

    private lateinit var repository: TaskRepository
    private lateinit var adapter: TaskAdapter
    private lateinit var emptyView: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        repository = TaskRepository(getSharedPreferences("blacktodo", MODE_PRIVATE))
        adapter = TaskAdapter(
            this,
            repository.load(),
            onToggle = { position ->
                val tasks = adapter.tasks
                tasks[position] = tasks[position].copy(done = !tasks[position].done)
                repository.save(tasks)
                adapter.notifyDataSetChanged()
            },
            onDelete = { position ->
                adapter.tasks.removeAt(position)
                repository.save(adapter.tasks)
                adapter.notifyDataSetChanged()
                updateEmpty()
            }
        )

        val list = findViewById<ListView>(R.id.task_list)
        list.adapter = adapter
        list.divider = null
        list.dividerHeight = 0
        list.setOnItemClickListener { _, _, position, _ ->
            val tasks = adapter.tasks
            tasks[position] = tasks[position].copy(done = !tasks[position].done)
            repository.save(tasks)
            adapter.notifyDataSetChanged()
        }

        emptyView = findViewById(R.id.empty_view)
        updateEmpty()

        findViewById<ImageButton>(R.id.fab).setOnClickListener { showAddSheet() }
    }

    private fun updateEmpty() {
        emptyView.visibility = if (adapter.count == 0) View.VISIBLE else View.GONE
    }

    private fun showAddSheet() {
        val dialog = Dialog(this)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dialog.setContentView(R.layout.sheet_add)
        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
        dialog.window?.setGravity(Gravity.BOTTOM)

        val input = dialog.findViewById<EditText>(R.id.task_input)
        val add = dialog.findViewById<Button>(R.id.add_button)
        add.isEnabled = false

        input.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: android.text.Editable?) {
                add.isEnabled = !s.toString().trim().isEmpty()
            }
        })
        input.setOnEditorActionListener { _, _, _ ->
            if (add.isEnabled) {
                add.performClick()
                true
            } else {
                false
            }
        }

        add.setOnClickListener {
            val text = input.text.toString().trim()
            if (text.isNotEmpty()) {
                adapter.tasks.add(0, Task(System.currentTimeMillis(), text, false))
                repository.save(adapter.tasks)
                adapter.notifyDataSetChanged()
                updateEmpty()
                dialog.dismiss()
            }
        }

        input.requestFocus()
        dialog.show()
        dialog.window?.setLayout(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.WRAP_CONTENT
        )
    }
}
