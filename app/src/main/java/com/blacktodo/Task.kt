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

data class Task(
    val id: Long,
    val text: String,
    val done: Boolean,
    val remindAt: Long = 0,
    val repeat: Repeat = Repeat.NONE
)
