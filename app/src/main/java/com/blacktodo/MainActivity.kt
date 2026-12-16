package com.blacktodo

import android.Manifest
import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.app.Activity
import android.app.AlertDialog
import android.app.DatePickerDialog
import android.app.Dialog
import android.app.TimePickerDialog
import android.content.ClipData
import android.content.ClipboardManager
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
import android.view.animation.AccelerateInterpolator
import android.view.animation.AnimationUtils
import android.view.animation.LayoutAnimationController
import android.view.animation.LinearInterpolator
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.EditText
import android.widget.HorizontalScrollView
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs

class MainActivity : Activity() {

    private enum class Filter { ALL, ACTIVE, DONE }

    private enum class Sort { CREATED, PRIORITY, REMINDER, ALPHA }

    private data class PendingUndo(val task: Task, val index: Int)

    private lateinit var repository: TaskRepository
    private lateinit var prefs: android.content.SharedPreferences
    private lateinit var adapter: TaskAdapter
    private lateinit var emptyView: TextView
    private lateinit var progressView: TextView
    private lateinit var progressRing: ProgressRingView
    private lateinit var list: ListView
    private lateinit var undoBar: LinearLayout
    private lateinit var undoText: TextView
    private lateinit var undoButton: Button
    private lateinit var undoProgress: View
    private lateinit var fab: ImageButton
    private lateinit var themeToggle: ImageButton
    private lateinit var searchToggle: ImageButton
    private lateinit var searchRow: LinearLayout
    private lateinit var searchInput: EditText
    private lateinit var searchClear: ImageButton
    private lateinit var menuButton: ImageButton
    private lateinit var swipeHint: TextView
    private lateinit var particles: ParticleView
    private lateinit var chips: Map<Filter, TextView>
    private lateinit var categoryScroll: HorizontalScrollView
    private lateinit var categoryRow: LinearLayout

    private var tasks: MutableList<Task> = mutableListOf()
    private var filter: Filter = Filter.ALL
    private var sort: Sort = Sort.CREATED
    private var query: String = ""
    private var selectedCategory: String? = null
    private var categories: List<String> = emptyList()
    private val categoryChips = mutableMapOf<String, TextView>()
    private val undoHandler = Handler(Looper.getMainLooper())
    private var pendingUndo: PendingUndo? = null
    private var undoRunnable: Runnable? = null
    private var editing: Task? = null
    private var wasAllDone = false
    private var undoVisible = false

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
        sort = runCatching {
            Sort.valueOf(prefs.getString(KEY_SORT, Sort.CREATED.name) ?: Sort.CREATED.name)
        }.getOrDefault(Sort.CREATED)

        adapter = TaskAdapter(
            this, mutableListOf(),
            onToggle = ::onToggle, onDelete = ::onDelete, onEdit = ::onEdit
        )
        emptyView = findViewById(R.id.empty_view)
        progressView = findViewById(R.id.progress_view)
        progressRing = findViewById(R.id.progress_ring)
        list = findViewById(R.id.task_list)
        undoBar = findViewById(R.id.undo_bar)
        undoText = findViewById(R.id.undo_text)
        undoButton = findViewById(R.id.undo_button)
        undoButton.setOnClickListener { hideUndo(true) }
        undoProgress = findViewById(R.id.undo_progress)
        fab = findViewById(R.id.fab)
        themeToggle = findViewById(R.id.theme_toggle)
        searchToggle = findViewById(R.id.search_toggle)
        searchRow = findViewById(R.id.search_row)
        searchInput = findViewById(R.id.search_input)
        searchClear = findViewById(R.id.search_clear)
        menuButton = findViewById(R.id.menu_button)
        swipeHint = findViewById(R.id.swipe_hint)
        particles = findViewById(R.id.particles)
        categoryScroll = findViewById(R.id.category_scroll)
        categoryRow = findViewById(R.id.category_row)

        undoProgress.pivotX = 0f

        list.adapter = adapter
        list.divider = null
        list.dividerHeight = 0
        list.setOnItemClickListener { _, _, position, _ -> onToggle(adapter.getItemId(position)) }
        list.setOnItemLongClickListener { _, _, position, _ ->
            onEdit(adapter.getItemId(position))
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
        chips[Filter.ALL]?.isSelected = true

        themeToggle.setOnClickListener {
            themeToggle.animate().rotation(180f).setDuration(200).withEndAction {
                themeToggle.rotation = 0f
                flipTheme()
            }.start()
        }
        themeToggle.setOnLongClickListener { resetTheme(); true }
        refreshThemeIcon()

        menuButton.setOnClickListener { showMenu() }
        searchToggle.setOnClickListener { toggleSearch() }
        searchClear.setOnClickListener { searchInput.setText("") }
        searchInput.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: android.text.Editable?) {
                query = s?.toString() ?: ""
                searchClear.visibility = if (query.isEmpty()) View.GONE else View.VISIBLE
                refresh(false)
            }
        })
        searchInput.setOnEditorActionListener { _, _, _ ->
            hideKeyboard()
            true
        }

        swipeHint.visibility = if (prefs.getBoolean(KEY_SWIPE_HINT, false)) View.GONE else View.VISIBLE
        fab.setOnClickListener { openSheet(null) }

        AlarmHelper.createChannel(this)

        wasAllDone = tasks.isNotEmpty() && tasks.all { it.done }
        refresh(false)
        updateProgress()
    }

    // ---------- data helpers ----------

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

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
        val total = tasks.size
        val allDone = total > 0 && done == total
        progressView.text = if (allDone) {
            getString(R.string.all_done)
        } else {
            getString(R.string.done_of, done, total)
        }
        progressRing.setFraction(if (total == 0) 0f else done.toFloat() / total, true)
        if (allDone && !wasAllDone) particles.celebrate()
        wasAllDone = allDone
    }

    private fun setFilter(f: Filter) {
        filter = f
        for ((sel, chip) in chips) chip.isSelected = sel == f
        refresh(true)
    }

    private fun visibleTasks(): List<Task> {
        val q = query.trim().lowercase(Locale.getDefault())
        val filtered = tasks.filter { t ->
            val byFilter = when (filter) {
                Filter.ALL -> true
                Filter.ACTIVE -> !t.done
                Filter.DONE -> t.done
            }
            val byCategory = selectedCategory == null || t.category.trim() == selectedCategory
            val byQuery = q.isEmpty() ||
                t.text.lowercase(Locale.getDefault()).contains(q) ||
                t.notes.lowercase(Locale.getDefault()).contains(q) ||
                t.category.lowercase(Locale.getDefault()).contains(q) ||
                t.subtasks.any { it.text.lowercase(Locale.getDefault()).contains(q) }
            byFilter && byCategory && byQuery
        }
        return when (sort) {
            Sort.CREATED -> filtered.sortedByDescending { maxOf(it.createdAt, it.id) }
            Sort.PRIORITY -> filtered.sortedWith(
                compareByDescending<Task> { it.priority.ordinal }
                    .thenByDescending { maxOf(it.createdAt, it.id) }
            )
            Sort.REMINDER -> filtered.sortedWith(
                compareBy<Task> { if (it.remindAt > 0) it.remindAt else Long.MAX_VALUE }
                    .thenByDescending { maxOf(it.createdAt, it.id) }
            )
            Sort.ALPHA -> filtered.sortedBy { it.text.lowercase(Locale.getDefault()) }
        }
    }

    private fun refresh(animate: Boolean) {
        rebuildCategories()
        val visible = visibleTasks()
        adapter.replaceList(visible)

        emptyView.text = when {
            query.isNotBlank() || selectedCategory != null -> getString(R.string.empty_search)
            else -> getString(
                when (filter) {
                    Filter.ALL -> R.string.empty
                    Filter.ACTIVE -> R.string.empty_active
                    Filter.DONE -> R.string.empty_done
                }
            )
        }
        if (visible.isEmpty()) {
            if (emptyView.visibility != View.VISIBLE) {
                emptyView.visibility = View.VISIBLE
                emptyView.alpha = 0f
                emptyView.scaleX = 0.96f
                emptyView.scaleY = 0.96f
                emptyView.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(220).start()
            }
        } else {
            emptyView.animate().cancel()
            emptyView.visibility = View.GONE
        }

        if (animate) {
            list.layoutAnimation = LayoutAnimationController(
                AnimationUtils.loadAnimation(this, R.anim.item_rise_in), 0.06f
            )
            list.startLayoutAnimation()
        } else {
            list.layoutAnimation = null
        }
    }

    private fun rebuildCategories() {
        val cats = tasks.map { it.category.trim() }.filter { it.isNotEmpty() }.distinct().sorted()
        if (selectedCategory != null && selectedCategory !in cats) selectedCategory = null
        if (cats != categories) {
            categories = cats
            categoryRow.removeAllViews()
            categoryChips.clear()
            val values = listOf<String?>(null) + cats
            for (cat in values) {
                val key = cat ?: ""
                val chip = makeChip(cat ?: getString(R.string.category_all))
                chip.setOnClickListener {
                    selectedCategory = if (key.isEmpty()) null else key
                    refresh(true)
                }
                categoryRow.addView(chip)
                categoryChips[key] = chip
            }
        }
        categoryScroll.visibility = if (categories.isEmpty()) View.GONE else View.VISIBLE
        for ((key, chip) in categoryChips) {
            val sel = (selectedCategory ?: "") == key
            if (chip.isSelected != sel) chip.isSelected = sel
        }
    }

    private fun makeChip(label: String): TextView {
        val tv = TextView(this)
        tv.text = label
        tv.textSize = 13f
        tv.setTextColor(getColorStateList(R.color.chip_text))
        tv.background = getDrawable(R.drawable.chip_bg)
        tv.setPadding(dp(14), dp(7), dp(14), dp(7))
        val lp = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        )
        lp.setMargins(0, 0, dp(8), 0)
        tv.layoutParams = lp
        return tv
    }

    // ---------- mutations ----------

    private fun onToggle(id: Long) {
        val idx = indexOf(id)
        if (idx < 0) return
        val turningOn = !tasks[idx].done
        var updated = tasks[idx].copy(
            done = turningOn,
            completedAt = if (turningOn) System.currentTimeMillis() else 0
        )
        if (!turningOn) updated = revived(updated)
        tasks[idx] = updated
        repository.save(tasks)
        if (updated.done) AlarmHelper.cancel(this, updated) else AlarmHelper.schedule(this, updated)

        adapter.pendingAnimateId = id
        refresh(false)
        updateProgress()
    }

    private fun onEdit(id: Long) {
        openSheet(id)
    }

    private fun onDelete(id: Long) {
        val filteredPos = adapter.tasks.indexOfFirst { it.id == id }
        if (filteredPos < 0) {
            removeAndUndo(id)
            return
        }
        val row = list.getChildAt(filteredPos - list.firstVisiblePosition)
        if (row == null) {
            removeAndUndo(id)
        } else {
            row.animate().alpha(0f).translationX(-row.width * 0.35f).setDuration(150).withEndAction {
                collapseRow(row, id)
            }.start()
        }
    }

    private fun collapseRow(row: View, id: Long) {
        val startHeight = row.height
        if (startHeight <= 0) {
            removeAndUndo(id)
            return
        }
        val lp = row.layoutParams
        ValueAnimator.ofInt(startHeight, 0).apply {
            duration = 160
            interpolator = AccelerateInterpolator()
            addUpdateListener {
                lp.height = it.animatedValue as Int
                row.layoutParams = lp
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    removeAndUndo(id)
                }
            })
            start()
        }
    }

    private fun removeAndUndo(id: Long) {
        val idx = indexOf(id)
        if (idx < 0) return
        val task = tasks[idx]
        tasks.removeAt(idx)
        AlarmHelper.cancel(this, task)
        repository.save(tasks)
        refresh(false)
        updateProgress()
        showUndo(task, idx)
    }

    private fun showUndo(task: Task, index: Int) {
        undoRunnable?.let(undoHandler::removeCallbacks)
        pendingUndo = PendingUndo(task, index)
        undoVisible = true
        undoText.text = getString(R.string.deleted)
        fab.isEnabled = false
        fab.animate().scaleX(0f).scaleY(0f).alpha(0f).setDuration(140).start()
        undoBar.animate().cancel()
        undoBar.visibility = View.VISIBLE
        undoBar.translationY = (undoBar.height + 40).toFloat()
        undoBar.alpha = 0f
        undoBar.animate().translationY(0f).alpha(1f).setDuration(200).start()
        undoProgress.animate().cancel()
        undoProgress.scaleX = 1f
        undoProgress.animate().scaleX(0f).setDuration(4000).setInterpolator(LinearInterpolator()).start()
        undoRunnable = Runnable { hideUndo(false) }
        undoRunnable?.let { undoHandler.postDelayed(it, 4000) }
    }

    private fun hideUndo(restore: Boolean) {
        undoRunnable?.let(undoHandler::removeCallbacks)
        undoRunnable = null
        undoVisible = false
        undoProgress.animate().cancel()
        undoBar.animate().translationY((undoBar.height + 40).toFloat()).alpha(0f).setDuration(180)
            .withEndAction { if (!undoVisible) undoBar.visibility = View.GONE }.start()
        fab.isEnabled = true
        fab.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(140).start()
        val pending = pendingUndo
        pendingUndo = null
        if (restore && pending != null) {
            val restored = revived(pending.task)
            val at = pending.index.coerceAtMost(tasks.size)
            tasks.add(at, restored)
            if (!restored.done) AlarmHelper.schedule(this, restored)
            repository.save(tasks)
            refresh(false)
            updateProgress()
        }
    }

    // ---------- swipe ----------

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
        swipeInner(row).animate().translationX(0f).setDuration(160).withEndAction {
            row.setBackgroundResource(0)
        }.start()
    }

    private fun markSwipeHintSeen() {
        if (prefs.getBoolean(KEY_SWIPE_HINT, false)) return
        prefs.edit().putBoolean(KEY_SWIPE_HINT, true).apply()
        swipeHint.animate().alpha(0f).setDuration(180).withEndAction {
            swipeHint.visibility = View.GONE
        }.start()
    }

    // ---------- search / menu / stats / backup ----------

    private fun hideKeyboard() {
        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        imm.hideSoftInputFromWindow(searchInput.windowToken, 0)
    }

    private fun toggleSearch() {
        if (searchRow.visibility == View.VISIBLE) {
            hideKeyboard()
            searchRow.animate().alpha(0f).translationY(-dp(8).toFloat()).setDuration(140).withEndAction {
                searchRow.visibility = View.GONE
            }.start()
            if (query.isNotEmpty()) searchInput.setText("")
        } else {
            searchRow.visibility = View.VISIBLE
            searchRow.alpha = 0f
            searchRow.translationY = -dp(12).toFloat()
            searchRow.animate().alpha(1f).translationY(0f).setDuration(200).start()
            searchInput.requestFocus()
            searchInput.postDelayed({
                val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
                imm.showSoftInput(searchInput, InputMethodManager.SHOW_IMPLICIT)
            }, 120)
        }
    }

    private fun showMenu() {
        val items = arrayOf(
            getString(R.string.sort),
            getString(R.string.stats),
            getString(R.string.clear_completed),
            getString(R.string.export),
            getString(R.string.import_backup)
        )
        AlertDialog.Builder(this)
            .setTitle(R.string.menu)
            .setItems(items) { _, which ->
                when (which) {
                    0 -> showSortDialog()
                    1 -> showStats()
                    2 -> confirmClearCompleted()
                    3 -> exportBackup()
                    4 -> showImportDialog()
                }
            }
            .show()
    }

    private fun showSortDialog() {
        val order = Sort.values()
        val labels = order.map { getString(sortLabel(it)) }.toTypedArray()
        AlertDialog.Builder(this)
            .setTitle(R.string.sort)
            .setSingleChoiceItems(labels, sort.ordinal) { d, which ->
                sort = order[which]
                prefs.edit().putString(KEY_SORT, sort.name).apply()
                d.dismiss()
                refresh(true)
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun sortLabel(s: Sort): Int = when (s) {
        Sort.CREATED -> R.string.sort_created
        Sort.PRIORITY -> R.string.sort_priority
        Sort.REMINDER -> R.string.sort_reminder
        Sort.ALPHA -> R.string.sort_alpha
    }

    private fun confirmClearCompleted() {
        val count = tasks.count { it.done }
        if (count == 0) {
            Toast.makeText(this, R.string.nothing_to_clear, Toast.LENGTH_SHORT).show()
            return
        }
        AlertDialog.Builder(this)
            .setTitle(R.string.clear_completed_title)
            .setMessage(getString(R.string.clear_completed_body, count))
            .setPositiveButton(R.string.clear_completed) { _, _ ->
                val removed = tasks.filter { it.done }
                tasks.removeAll { it.done }
                for (t in removed) AlarmHelper.cancel(this, t)
                repository.save(tasks)
                refresh(true)
                updateProgress()
                Toast.makeText(this, R.string.cleared, Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun exportBackup() {
        val json = repository.exportJson(tasks)
        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText(getString(R.string.app_name), json))
        Toast.makeText(this, R.string.exported, Toast.LENGTH_LONG).show()
    }

    private fun showImportDialog() {
        val dialog = Dialog(this, R.style.SheetDialog)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dialog.setContentView(R.layout.dialog_import)
        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
        dialog.window?.setGravity(Gravity.BOTTOM)

        val input = dialog.findViewById<EditText>(R.id.import_input)
        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val clip = cm.primaryClip
        if (clip != null && clip.itemCount > 0) {
            val text = clip.getItemAt(0).coerceToText(this)?.toString().orEmpty().trim()
            if (text.startsWith("[")) input.setText(text)
        }

        dialog.findViewById<Button>(R.id.import_cancel).setOnClickListener { dialog.dismiss() }
        dialog.findViewById<Button>(R.id.import_button).setOnClickListener {
            val imported = repository.importJson(input.text.toString())
            if (imported == null) {
                Toast.makeText(this, R.string.import_invalid, Toast.LENGTH_SHORT).show()
            } else {
                dialog.dismiss()
                confirmImport(imported)
            }
        }

        dialog.show()
        dialog.window?.setLayout(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.WRAP_CONTENT
        )
    }

    private fun confirmImport(imported: List<Task>) {
        AlertDialog.Builder(this)
            .setTitle(getString(R.string.import_title, tasks.size, imported.size))
            .setPositiveButton(R.string.import_button) { _, _ ->
                for (t in tasks) AlarmHelper.cancel(this, t)
                val base = System.currentTimeMillis()
                tasks = imported.mapIndexed { i, t ->
                    t.copy(
                        id = base + i,
                        createdAt = if (t.createdAt > 0) t.createdAt else base + i
                    )
                }.toMutableList()
                repository.save(tasks)
                for (t in tasks) {
                    if (!t.done) AlarmHelper.schedule(this, t)
                }
                if (selectedCategory != null && selectedCategory !in tasks.map { it.category.trim() }) {
                    selectedCategory = null
                }
                refresh(true)
                updateProgress()
                Toast.makeText(this, getString(R.string.import_done, tasks.size), Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun startOfDay(millis: Long): Long {
        val c = Calendar.getInstance()
        c.timeInMillis = millis
        c.set(Calendar.HOUR_OF_DAY, 0)
        c.set(Calendar.MINUTE, 0)
        c.set(Calendar.SECOND, 0)
        c.set(Calendar.MILLISECOND, 0)
        return c.timeInMillis
    }

    private fun streakDays(): Int {
        val days = tasks.filter { it.done && it.completedAt > 0 }
            .map { startOfDay(it.completedAt) }
            .toHashSet()
        if (days.isEmpty()) return 0
        var cursor = startOfDay(System.currentTimeMillis())
        if (!days.contains(cursor)) {
            val y = Calendar.getInstance()
            y.timeInMillis = cursor
            y.add(Calendar.DAY_OF_YEAR, -1)
            cursor = y.timeInMillis
            if (!days.contains(cursor)) return 0
        }
        var streak = 0
        while (days.contains(cursor)) {
            streak++
            val c = Calendar.getInstance()
            c.timeInMillis = cursor
            c.add(Calendar.DAY_OF_YEAR, -1)
            cursor = c.timeInMillis
        }
        return streak
    }

    private fun showStats() {
        val dialog = Dialog(this, R.style.SheetDialog)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dialog.setContentView(R.layout.dialog_stats)
        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
        dialog.window?.setGravity(Gravity.BOTTOM)

        val total = tasks.size
        val done = tasks.count { it.done }
        val now = System.currentTimeMillis()
        val overdue = tasks.count { !it.done && it.remindAt in 1 until now }

        dialog.findViewById<TextView>(R.id.stat_done).text = done.toString()
        dialog.findViewById<TextView>(R.id.stat_active).text = (total - done).toString()
        dialog.findViewById<TextView>(R.id.stat_overdue).text = overdue.toString()

        val streak = streakDays()
        dialog.findViewById<TextView>(R.id.stat_streak).text =
            if (streak > 0) getString(R.string.stats_streak, streak)
            else getString(R.string.stats_streak_none)

        val counts = IntArray(7)
        val labels = Array(7) { "" }
        val dayStart = LongArray(7)
        val dayFmt = SimpleDateFormat("EEE", Locale.getDefault())
        val today = startOfDay(now)
        for (i in 0 until 7) {
            val c = Calendar.getInstance()
            c.timeInMillis = today
            c.add(Calendar.DAY_OF_YEAR, i - 6)
            dayStart[i] = c.timeInMillis
            labels[i] = dayFmt.format(Date(c.timeInMillis))
        }
        for (t in tasks) {
            if (!t.done || t.completedAt <= 0) continue
            for (i in 0 until 7) {
                val end = if (i == 6) Long.MAX_VALUE else dayStart[i + 1]
                if (t.completedAt >= dayStart[i] && t.completedAt < end) counts[i]++
            }
        }
        dialog.findViewById<StatsView>(R.id.stats_chart).setData(counts, labels, true)
        dialog.findViewById<Button>(R.id.stats_close).setOnClickListener { dialog.dismiss() }

        dialog.show()
        dialog.window?.setLayout(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.WRAP_CONTENT
        )
    }

    // ---------- add / edit sheet ----------

    private fun openSheet(editId: Long?) {
        editing = editId?.let { taskById(it) }
        val dialog = Dialog(this, R.style.SheetDialog)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dialog.setContentView(R.layout.sheet_add)
        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
        dialog.window?.setGravity(Gravity.BOTTOM)

        fab.animate().scaleX(0f).scaleY(0f).alpha(0f).rotation(90f).setDuration(140).start()

        val input = dialog.findViewById<EditText>(R.id.task_input)
        val notesInput = dialog.findViewById<EditText>(R.id.notes_input)
        val categoryInput = dialog.findViewById<EditText>(R.id.category_input)
        val save = dialog.findViewById<Button>(R.id.add_button)
        val title = dialog.findViewById<TextView>(R.id.sheet_title)
        val reminderText = dialog.findViewById<TextView>(R.id.reminder_text)
        val reminderClear = dialog.findViewById<ImageButton>(R.id.reminder_clear)
        val repeatRow = dialog.findViewById<LinearLayout>(R.id.repeat_row)
        val repeatText = dialog.findViewById<TextView>(R.id.repeat_text)
        val subtaskList = dialog.findViewById<LinearLayout>(R.id.subtask_list)
        val subtaskInput = dialog.findViewById<EditText>(R.id.subtask_input)
        val subtaskAdd = dialog.findViewById<ImageButton>(R.id.subtask_add)
        val sheetScroll = dialog.findViewById<ScrollView>(R.id.sheet_scroll)
        val moreToggle = dialog.findViewById<LinearLayout>(R.id.more_toggle)
        val moreText = dialog.findViewById<TextView>(R.id.more_text)
        val moreChevron = dialog.findViewById<ImageView>(R.id.more_chevron)
        val moreSection = dialog.findViewById<LinearLayout>(R.id.more_section)
        val prioChips = mapOf(
            Priority.NONE to dialog.findViewById<TextView>(R.id.prio_none),
            Priority.LOW to dialog.findViewById<TextView>(R.id.prio_low),
            Priority.HIGH to dialog.findViewById<TextView>(R.id.prio_high)
        )

        title.text = getString(if (editing == null) R.string.new_task else R.string.edit_task)
        save.text = getString(if (editing == null) R.string.add else R.string.save)
        input.setText(editing?.text ?: "")
        input.setSelection(input.text.length)
        notesInput.setText(editing?.notes ?: "")
        categoryInput.setText(editing?.category ?: "")

        var pendingReminder = editing?.remindAt ?: 0
        var pendingRepeat = editing?.repeat ?: Repeat.NONE
        var pendingPriority = editing?.priority ?: Priority.NONE
        var pendingSubtasks: MutableList<Subtask> = editing?.subtasks?.toMutableList() ?: mutableListOf()
        var nextSubId = (pendingSubtasks.maxOfOrNull { it.id } ?: 0L) + 1

        var moreExpanded = editing?.let { e ->
            e.notes.isNotBlank() || e.priority != Priority.NONE ||
                e.category.isNotBlank() || e.remindAt > 0
        } ?: false

        fun applyMore(animate: Boolean) {
            moreText.text = getString(if (moreExpanded) R.string.fewer_options else R.string.more_options)
            if (!animate) {
                moreSection.visibility = if (moreExpanded) View.VISIBLE else View.GONE
                moreSection.alpha = 1f
                moreSection.translationY = 0f
                moreChevron.rotation = if (moreExpanded) 180f else 0f
                return
            }
            moreChevron.animate().rotation(if (moreExpanded) 180f else 0f).setDuration(200).start()
            if (moreExpanded) {
                moreSection.visibility = View.VISIBLE
                moreSection.alpha = 0f
                moreSection.translationY = -dp(8).toFloat()
                moreSection.animate().alpha(1f).translationY(0f).setDuration(200).start()
            } else {
                moreSection.animate().alpha(0f).translationY(-dp(8).toFloat()).setDuration(150)
                    .withEndAction { if (!moreExpanded) moreSection.visibility = View.GONE }.start()
            }
        }
        applyMore(false)
        moreToggle.setOnClickListener {
            moreExpanded = !moreExpanded
            applyMore(true)
        }

        fun refreshPriority() {
            for ((p, chip) in prioChips) chip.isSelected = p == pendingPriority
        }
        refreshPriority()
        for ((p, chip) in prioChips) {
            chip.setOnClickListener {
                pendingPriority = p
                refreshPriority()
            }
        }

        fun renderSubtasks() {
            subtaskList.removeAllViews()
            subtaskList.visibility = if (pendingSubtasks.isEmpty()) View.GONE else View.VISIBLE
            for (s in pendingSubtasks.toList()) {
                val row = layoutInflater.inflate(R.layout.item_subtask, subtaskList, false)
                val check = row.findViewById<AnimatedCheckView>(R.id.subtask_check)
                val text = row.findViewById<TextView>(R.id.subtask_text)
                val del = row.findViewById<ImageButton>(R.id.subtask_delete)
                check.setChecked(s.done, false)
                text.text = s.text
                text.paint.isStrikeThruText = s.done
                check.onCheckedChange = { checked ->
                    val i = pendingSubtasks.indexOfFirst { it.id == s.id }
                    if (i >= 0) {
                        pendingSubtasks[i] = pendingSubtasks[i].copy(done = checked)
                        text.paint.isStrikeThruText = checked
                    }
                }
                del.setOnClickListener {
                    pendingSubtasks.removeAll { it.id == s.id }
                    renderSubtasks()
                }
                subtaskList.addView(row)
            }
        }
        renderSubtasks()

        fun addSubtask() {
            val t = subtaskInput.text.toString().trim()
            if (t.isEmpty()) return
            pendingSubtasks.add(Subtask(nextSubId++, t))
            subtaskInput.setText("")
            renderSubtasks()
            sheetScroll.post { sheetScroll.smoothScrollTo(0, subtaskList.bottom) }
        }
        subtaskAdd.setOnClickListener { addSubtask() }
        subtaskInput.setOnEditorActionListener { _, _, _ -> addSubtask(); true }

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

        fun presetTime(dayOffset: Int, hour: Int, minute: Int): Long {
            val c = Calendar.getInstance()
            c.add(Calendar.DAY_OF_YEAR, dayOffset)
            c.set(Calendar.HOUR_OF_DAY, hour)
            c.set(Calendar.MINUTE, minute)
            c.set(Calendar.SECOND, 0)
            c.set(Calendar.MILLISECOND, 0)
            if (c.timeInMillis <= System.currentTimeMillis()) c.add(Calendar.DAY_OF_YEAR, 1)
            return c.timeInMillis
        }
        dialog.findViewById<TextView>(R.id.preset_tonight).setOnClickListener {
            pendingReminder = presetTime(0, 18, 0)
            refreshReminder()
            requestNotificationPermissionIfNeeded()
        }
        dialog.findViewById<TextView>(R.id.preset_tomorrow).setOnClickListener {
            pendingReminder = presetTime(1, 9, 0)
            refreshReminder()
            requestNotificationPermissionIfNeeded()
        }
        dialog.findViewById<TextView>(R.id.preset_week).setOnClickListener {
            pendingReminder = presetTime(7, 9, 0)
            refreshReminder()
            requestNotificationPermissionIfNeeded()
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
            val notes = notesInput.text.toString().trim()
            val category = categoryInput.text.toString().trim()
            val subs = pendingSubtasks.toList()
            if (editing != null) {
                val idx = indexOf(editing!!.id)
                if (idx >= 0) {
                    tasks[idx] = editing!!.copy(
                        text = text,
                        notes = notes,
                        priority = pendingPriority,
                        category = category,
                        subtasks = subs,
                        remindAt = pendingReminder,
                        repeat = repeat
                    )
                    if (pendingReminder > 0) maybeExactAlarmHint()
                    AlarmHelper.schedule(this, tasks[idx])
                }
            } else {
                val now = System.currentTimeMillis()
                val task = Task(
                    id = now,
                    text = text,
                    done = false,
                    remindAt = pendingReminder,
                    repeat = repeat,
                    notes = notes,
                    priority = pendingPriority,
                    category = category,
                    subtasks = subs,
                    createdAt = now,
                    completedAt = 0
                )
                tasks.add(0, task)
                if (pendingReminder > 0) maybeExactAlarmHint()
                AlarmHelper.schedule(this, task)
            }
            repository.save(tasks)
            refresh(wasNew)
            updateProgress()
            dialog.dismiss()
        }

        dialog.setOnDismissListener {
            editing = null
            fab.animate().scaleX(1f).scaleY(1f).alpha(1f).rotation(0f).setDuration(160).start()
        }

        input.requestFocus()
        dialog.window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_PAN)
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

    companion object {
        private const val PREFS = "blacktodo"
        private const val KEY_NIGHT = "night_override"
        private const val KEY_EXACT_HINT = "exact_hint_shown"
        private const val KEY_SWIPE_HINT = "swipe_hint_shown"
        private const val KEY_SORT = "sort_mode"
        private const val RC_NOTIF = 101
    }
}
