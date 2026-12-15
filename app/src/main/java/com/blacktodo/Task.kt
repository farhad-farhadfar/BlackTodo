package com.blacktodo

enum class Repeat {
    NONE, DAILY, WEEKLY, MONTHLY;

    companion object {
        fun from(raw: String?): Repeat = values().firstOrNull { it.name.equals(raw, true) } ?: NONE

        fun labelRes(repeat: Repeat): Int = when (repeat) {
            NONE -> R.string.repeat_none
            DAILY -> R.string.repeat_daily
            WEEKLY -> R.string.repeat_weekly
            MONTHLY -> R.string.repeat_monthly
        }
    }
}

enum class Priority {
    NONE, LOW, HIGH;

    companion object {
        fun from(raw: String?): Priority = values().firstOrNull { it.name.equals(raw, true) } ?: NONE

        fun labelRes(p: Priority): Int = when (p) {
            NONE -> R.string.priority_none
            LOW -> R.string.priority_low
            HIGH -> R.string.priority_high
        }

        fun colorRes(p: Priority): Int = when (p) {
            NONE -> R.color.text_secondary
            LOW -> R.color.priority_low
            HIGH -> R.color.priority_high
        }
    }
}

data class Subtask(
    val id: Long,
    val text: String,
    val done: Boolean = false
)

data class Task(
    val id: Long,
    val text: String,
    val done: Boolean,
    val remindAt: Long = 0,
    val repeat: Repeat = Repeat.NONE,
    val notes: String = "",
    val priority: Priority = Priority.NONE,
    val category: String = "",
    val subtasks: List<Subtask> = emptyList(),
    val createdAt: Long = 0,
    val completedAt: Long = 0
) {
    val progress: Float
        get() = if (subtasks.isEmpty()) 0f else subtasks.count { it.done } / subtasks.size.toFloat()
}
