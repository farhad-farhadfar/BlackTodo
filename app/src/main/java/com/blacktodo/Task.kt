package com.blacktodo

data class Task(val id: Long, val text: String, val done: Boolean, val remindAt: Long = 0)
