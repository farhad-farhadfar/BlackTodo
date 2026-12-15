package com.blacktodo

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.app.DatePickerDialog
import android.app.Dialog
import android.app.TimePickerDialog
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.TextWatcher
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.view.WindowManager
import android.view.animation.AnimationUtils
import android.view.animation.LayoutAnimationController
import android.widget.Button
import android.widget.EditText
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.TextView
import android.widget.Toast
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs

class MainActivity : Activity() {

    private enum class Filter { ALL, ACTIVE, DONE }

    private data class PendingUndo(val task: Task, val index: Int)

    private lateinit var repository: TaskRepository
    private lateinit var prefs: android.content.SharedPreferences
    private lateinit var adapter: TaskAdapter
    private lateinit var emptyView: TextView
    private lateinit var progressView: TextView
    private lateinit var list: ListView
    private lateinit var undoBar: LinearLayout
    private lateinit var undoText: TextView
    private lateinit var fab: ImageButton
    private lateinit var themeToggle: ImageButton
    private lateinit var swipeHint: TextView
    private lateinit var particles: com.blacktodo.ParticleView
    private lateinit var chips: Map<Filter, TextView>

    private var tasks: MutableList<Task> = mutableListOf()
    private var filter: Filter = Filter.ALL
    private val undoHandler = Handler(Looper.getMainLooper())
    private var pendingUndo: PendingUndo? = null
    private var undoRunnable: Runnable? = null
    private var editing: Task? = null
    private var wasAllDone = false

    // swipe gesture state (INV-6: vertical scroll always wins)
    private var swipeDownX = 0f
    private var swipeDownY = 0f
    private var swipeRow: View? = null
    private var swipeTaskId = -1L
    private var swipeActive = false
    private var swipeBlocked = false
    private var swipeSide = 0

    override fun attachBaseContext(newBase: Context) {
        val prefs = newBase.getSharedPreferences(PREFS, MODE_PRIVATE)
        val override = prefs.getInt(KEY_NIGHT, -1)
        var base = newBase
        if (override >= 0) {
            val cfg = Configuration(newBase.resources.configuration)
            val night = if (override == 1) Configuration.UI_MODE_NIGHT_YES else Configuration.UI_MODE_NIGHT_NO
            cfg.uiMode = (cfg.uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or night
            base = newBase.createConfigurationContext(cfg)
        }
        super.attachBaseContext(base)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        prefs = getSharedPreferences(PREFS, MODE_PRIVATE)
        repository = TaskRepository(prefs)
        tasks = repository.load()

        adapter = TaskAdapter(this, mutableListOf(), onToggle = ::onToggle, onDelete = ::onDelete)
        emptyView = findViewById(R.id.empty_view)
        progressView = findViewById(R.id.progress_view)
        list = findViewById(R.id.task_list)
        undoBar = findViewById(R.id.undo_bar)
        undoText = findViewById(R.id.undo_text)
        fab = findViewById(R.id.fab)
        themeToggle = findViewById(R.id.theme_toggle)
        swipeHint = findViewById(R.id.swipe_hint)
        particles = findViewById(R.id.particles)

        list.adapter = adapter
        list.divider = null
        list.dividerHeight = 0
        list.setOnItemClickListener { _, _, position, _ -> onToggle(adapter.getItemId(position)) }
        list.setOnItemLongClickListener { _, _, position, _ ->
            openSheet(adapter.getItemId(position))
            true
        }
        installSwipe()

        chips = mapOf(
            Filter.ALL to findViewById(R.id.chip_all),
            Filter.ACTIVE to findViewById(R.id.chip_active),
            Filter.DONE to findViewById(R.id.chip_done)
        )
        for ((f, chip) in chips) {
            chip.setOnClickListener { setFilter(f) }
        }

        themeToggle.setOnClickListener { flipTheme() }
        themeToggle.setOnLongClickListener { resetTheme(); true }
        refreshThemeIcon()

        swipeHint.visibility = if (prefs.getBoolean(KEY_SWIPE_HINT, false)) View.GONE else View.VISIBLE
        fab.setOnClickListener { openSheet(null) }

        AlarmHelper.createChannel(this)
        setFilter(Filter.ALL, false)
        wasAllDone = tasks.isNotEmpty() && tasks.all { it.done }
        updateProgress()
    }

    // ---------- data helpers ----------

    private fun indexOf(id: Long): Int = tasks.indexOfFirst { it.id == id }

    private fun taskById(id: Long): Task? = tasks.firstOrNull { it.id == id }

    /** For a revived undone task whose reminder time already passed: next occurrence from now. */
    private fun revived(task: Task): Task {
        if (task.done || task.remindAt > System.currentTimeMillis() || task.repeat == Repeat.NONE) return task
        val next = AlarmHelper.nextOccurrence(task.remindAt, task.repeat, System.currentTimeMillis())
        return if (next > 0) task.copy(remindAt = next) else task
    }

    private fun updateProgress() {
        val done = tasks.count { it.done }
        val allDone = tasks.isNotEmpty() && done == tasks.size
        progressView.text = if (allDone) {
            getString(R.string.all_done)
        } else {
            getString(R.string.done_of, done, tasks.size)
        }
        if (allDone && !wasAllDone) particles.celebrate()
        wasAllDone = allDone
    }

    private fun setFilter(f: Filter, animate: Boolean = true) {
        filter = f
        for ((sel, chip) in chips) chip.isSelected = sel == f
        adapter.replaceList(
            when (f) {
                Filter.ALL -> tasks
                Filter.ACTIVE -> tasks.filterNot { it.done }
                Filter.DONE -> tasks.filter { it.done }
            }
        )
        emptyView.text = getString(
            when (f) {
                Filter.ALL -> R.string.empty
                Filter.ACTIVE -> R.string.empty_active
                Filter.DONE -> R.string.empty_done
            }
        )
        emptyView.visibility = if (adapter.count == 0) View.VISIBLE else View.GONE
        if (animate) {
            list.layoutAnimation = LayoutAnimationController(
                AnimationUtils.loadAnimation(this, R.anim.item_fall_in), 0.08f
            )
            list.startLayoutAnimation()
        }
    }

    // ---------- mutations ----------

    private fun onToggle(id: Long) {
        val idx = indexOf(id)
        if (idx < 0) return
        val turningOn = !tasks[idx].done
        tasks[idx] = tasks[idx].copy(done = turningOn)
        if (!turningOn) {
            tasks[idx] = revived(tasks[idx])
        }
        repository.save(tasks)
        if (tasks[idx].done) AlarmHelper.cancel(this, tasks[idx]) else AlarmHelper.schedule(this, tasks[idx])

        val filteredPos = adapter.tasks.indexOfFirst { it.id == id }

        setFilter(filter, false)
        updateProgress()
        if (filteredPos >= 0) popCheckbox(filteredPos)
    }

    private fun onDelete(id: Long) {
        val filteredPos = adapter.tasks.indexOfFirst { it.id == id }
        if (filteredPos < 0) return
        val row = list.getChildAt(filteredPos - list.firstVisiblePosition)
        if (row == null) {
            removeAndUndo(id)
        } else {
            row.animate().alpha(0f).translationX(-row.width * 0.35f).setDuration(180).withEndAction {
                removeAndUndo(id)
            }
        }
    }

    private fun removeAndUndo(id: Long) {
        val idx = indexOf(id)
        if (idx < 0) return
        val task = tasks[idx]
        tasks.removeAt(idx)
        AlarmHelper.cancel(this, task)
        repository.save(tasks)
        setFilter(filter, false)
        updateProgress()
        showUndo(task, idx)
    }

    private fun showUndo(task: Task, index: Int) {
        undoRunnable?.let(undoHandler::removeCallbacks)
        pendingUndo = PendingUndo(task, index)
        undoText.text = getString(R.string.deleted)
        fab.animate().scaleX(0f).scaleY(0f).alpha(0f).setDuration(140).start()
        undoBar.visibility = View.VISIBLE
        undoBar.translationY = (undoBar.height + 40).toFloat()
        undoBar.alpha = 0f
        undoBar.animate().translationY(0f).alpha(1f).setDuration(200).start()
        undoRunnable = Runnable { hideUndo(true) }
        undoRunnable?.let { undoHandler.postDelayed(it, 4000) }
    }

    private fun hideUndo(restore: Boolean) {
        undoRunnable?.let(undoHandler::removeCallbacks)
        undoRunnable = null
        undoBar.animate().translationY((undoBar.height + 40).toFloat()).alpha(0f).setDuration(180)
            .withEndAction { undoBar.visibility = View.GONE }.start()
        fab.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(140).start()
        val pending = pendingUndo
        pendingUndo = null
        if (restore && pending != null) {
            val restored = revived(pending.task)
            val at = pending.index.coerceAtMost(tasks.size)
            tasks.add(at, restored)
            if (!restored.done) AlarmHelper.schedule(this, restored)
            repository.save(tasks)
            setFilter(filter, false)
            updateProgress()
        }
    }

    // ---------- swipe (REQ-B1/B2) ----------

    private fun installSwipe() {
        list.setOnTouchListener { _, ev ->
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    swipeDownX = ev.x
                    swipeDownY = ev.y
                    swipeActive = false
                    swipeBlocked = false
                    swipeRow = null
                    swipeSide = 0
                    val pos = list.pointToPosition(ev.x.toInt(), ev.y.toInt())
                    if (pos != ListView.INVALID_POSITION) {
                        swipeTaskId = adapter.getItemId(pos)
                        swipeRow = list.getChildAt(pos - list.firstVisiblePosition)
                    }
                    false
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = ev.x - swipeDownX
                    val dy = ev.y - swipeDownY
                    val slop = 24f * resources.displayMetrics.density
                    if (!swipeActive && !swipeBlocked) {
                        if (abs(dy) > slop) {
                            swipeBlocked = true // vertical scroll wins
                        } else if (abs(dx) > slop && abs(dx) > abs(dy) * 1.5f) {
                            swipeActive = true
                        }
                    }
                    val row = swipeRow
                    if (swipeActive && row != null) {
                        val side = if (dx < 0) -1 else 1
                        if (side != swipeSide) {
                            swipeSide = side
                            row.setBackgroundResource(
                                if (side < 0) R.drawable.swipe_left_bg else R.drawable.swipe_right_bg
                            )
                        }
                        val clamped = dx.coerceIn(-row.width * 0.75f, row.width * 0.75f)
                        swipeInner(row).translationX = clamped
                        true
                    } else {
                        false
                    }
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    val row = swipeRow
                    if (swipeActive && row != null) {
                        val dx = ev.x - swipeDownX
                        val passed = abs(dx) > row.width * 0.66f
                        val actionId = swipeTaskId
                        val delete = dx < 0
                        springBack(row)
                        swipeActive = false
                        swipeRow = null
                        if (passed && actionId >= 0) {
                            markSwipeHintSeen()
                            if (delete) {
                                onDelete(actionId) // no spring-back: the row melts out from the finger
                            } else {
                                onToggle(actionId)
                            }
                        }
                        true
                    } else {
                        swipeActive = false
                        swipeRow = null
                        false
                    }
                }
                else -> false
            }
        }
    }

    private fun swipeInner(row: View): View =
        (row as? ViewGroup)?.getChildAt(0) ?: row

    private fun springBack(row: View) {
        swipeInner(row).animate().translationX(0f).setDuration(160).start()
        row.postDelayed({ row.setBackgroundResource(0) }, 170)
    }

    private fun markSwipeHintSeen() {
        if (prefs.getBoolean(KEY_SWIPE_HINT, false)) return
        prefs.edit().putBoolean(KEY_SWIPE_HINT, true).apply()
        swipeHint.animate().alpha(0f).setDuration(180).withEndAction {
            swipeHint.visibility = View.GONE
        }.start()
    }

    // ---------- add / edit sheet ----------

    private fun openSheet(editId: Long?) {
        editing = editId?.let { taskById(it) }
        val dialog = Dialog(this, R.style.SheetDialog)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dialog.setContentView(R.layout.sheet_add)
        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
        dialog.window?.setGravity(Gravity.BOTTOM)

        fab.animate().scaleX(0f).scaleY(0f).alpha(0f).setDuration(140).start()

        val input = dialog.findViewById<EditText>(R.id.task_input)
        val save = dialog.findViewById<Button>(R.id.add_button)
        val title = dialog.findViewById<TextView>(R.id.sheet_title)
        val reminderText = dialog.findViewById<TextView>(R.id.reminder_text)
        val reminderClear = dialog.findViewById<ImageButton>(R.id.reminder_clear)
        val repeatRow = dialog.findViewById<LinearLayout>(R.id.repeat_row)
        val repeatText = dialog.findViewById<TextView>(R.id.repeat_text)

        title.text = getString(if (editing == null) R.string.new_task else R.string.edit_task)
        save.text = getString(if (editing == null) R.string.add else R.string.save)
        input.setText(editing?.text ?: "")
        input.setSelection(input.text.length)

        var pendingReminder = editing?.remindAt ?: 0
        var pendingRepeat = editing?.repeat ?: Repeat.NONE

        fun refreshReminder() {
            reminderText.text = if (pendingReminder > 0) {
                val f = SimpleDateFormat("d MMM yyyy, HH:mm", Locale.getDefault())
                f.format(Date(pendingReminder))
            } else getString(R.string.no_reminder)
            reminderClear.visibility = if (pendingReminder > 0) View.VISIBLE else View.GONE
            repeatRow.visibility = if (pendingReminder > 0) View.VISIBLE else View.GONE
            if (pendingReminder <= 0) pendingRepeat = Repeat.NONE
            repeatText.text = getString(Repeat.labelRes(pendingRepeat))
        }
        refreshReminder()

        dialog.findViewById<LinearLayout>(R.id.reminder_row).setOnClickListener {
            val cal = Calendar.getInstance()
            if (pendingReminder > 0) cal.timeInMillis = pendingReminder
            DatePickerDialog(this, { _, y, m, d ->
                TimePickerDialog(this, { _, h, min ->
                    cal.set(Calendar.YEAR, y)
                    cal.set(Calendar.MONTH, m)
                    cal.set(Calendar.DAY_OF_MONTH, d)
                    cal.set(Calendar.HOUR_OF_DAY, h)
                    cal.set(Calendar.MINUTE, min)
                    cal.set(Calendar.SECOND, 0)
                    pendingReminder = cal.timeInMillis
                    refreshReminder()
                    requestNotificationPermissionIfNeeded()
                }, cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE), true).show()
            }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show()
        }
        reminderClear.setOnClickListener { pendingReminder = 0; refreshReminder() }

        repeatRow.setOnClickListener {
            val options = arrayOf(
                getString(R.string.repeat_none),
                getString(R.string.repeat_daily),
                getString(R.string.repeat_weekly),
                getString(R.string.repeat_monthly)
            )
            AlertDialog.Builder(this)
                .setTitle(R.string.repeat)
                .setSingleChoiceItems(options, pendingRepeat.ordinal) { d, which ->
                    pendingRepeat = Repeat.values()[which]
                    repeatText.text = getString(Repeat.labelRes(pendingRepeat))
                    d.dismiss()
                }
                .setNegativeButton(android.R.string.cancel, null)
                .show()
        }

        save.isEnabled = input.text.toString().trim().isNotEmpty()
        input.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: android.text.Editable?) {
                save.isEnabled = !s.toString().trim().isEmpty()
            }
        })
        input.setOnEditorActionListener { _, _, _ ->
            if (save.isEnabled) {
                save.performClick()
                true
            } else {
                false
            }
        }

        save.setOnClickListener {
            val text = input.text.toString().trim()
            if (text.isEmpty()) return@setOnClickListener
            val wasNew = editing == null
            val repeat = if (pendingReminder > 0) pendingRepeat else Repeat.NONE
            if (editing != null) {
                val idx = indexOf(editing!!.id)
                if (idx >= 0) {
                    tasks[idx] = editing!!.copy(text = text, remindAt = pendingReminder, repeat = repeat)
                    if (pendingReminder > 0) maybeExactAlarmHint()
                    AlarmHelper.schedule(this, tasks[idx])
                }
            } else {
                val task = Task(System.currentTimeMillis(), text, false, pendingReminder, repeat)
                tasks.add(0, task)
                if (pendingReminder > 0) maybeExactAlarmHint()
                AlarmHelper.schedule(this, task)
            }
            repository.save(tasks)
            setFilter(filter, wasNew)
            updateProgress()
            dialog.dismiss()
        }

        dialog.setOnDismissListener {
            editing = null
            fab.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(140).start()
        }

        input.requestFocus()
        dialog.window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        dialog.show()
        dialog.window?.setLayout(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.WRAP_CONTENT
        )
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), RC_NOTIF)
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == RC_NOTIF && grantResults.firstOrNull() != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            Toast.makeText(this, R.string.notif_denied, Toast.LENGTH_LONG).show()
        }
    }

    private fun maybeExactAlarmHint() {
        if (Build.VERSION.SDK_INT >= 31) {
            val am = getSystemService(Context.ALARM_SERVICE) as android.app.AlarmManager
            if (!am.canScheduleExactAlarms() && !prefs.getBoolean(KEY_EXACT_HINT, false)) {
                prefs.edit().putBoolean(KEY_EXACT_HINT, true).apply()
                Toast.makeText(this, R.string.exact_alarm_hint, Toast.LENGTH_LONG).show()
            }
        }
    }

    // ---------- theme ----------

    private fun isNightNow(): Boolean =
        (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES

    private fun refreshThemeIcon() {
        themeToggle.setImageResource(if (isNightNow()) R.drawable.ic_sun else R.drawable.ic_moon)
    }

    private fun flipTheme() {
        prefs.edit().putInt(KEY_NIGHT, if (isNightNow()) 0 else 1).apply()
        recreate()
    }

    private fun resetTheme() {
        prefs.edit().putInt(KEY_NIGHT, -1).apply()
        recreate()
    }

    // checkbox pop (INV-5: scale only, short)
    private fun popCheckbox(filteredPos: Int) {
        val child = list.getChildAt(filteredPos - list.firstVisiblePosition) ?: return
        val check = child.findViewById<View>(R.id.task_check)
        check.animate().scaleX(1.3f).scaleY(1.3f).setDuration(90).withEndAction {
            check.animate().scaleX(1f).scaleY(1f).setDuration(90).start()
        }.start()
    }

    companion object {
        private const val PREFS = "blacktodo"
        private const val KEY_NIGHT = "night_override"
        private const val KEY_EXACT_HINT = "exact_hint_shown"
        private const val KEY_SWIPE_HINT = "swipe_hint_shown"
        private const val RC_NOTIF = 101
    }
}
