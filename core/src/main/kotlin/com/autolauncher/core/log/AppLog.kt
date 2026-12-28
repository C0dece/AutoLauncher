package com.autolauncher.core.log

import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.text.SimpleDateFormat
import java.util.ArrayDeque
import java.util.Date
import java.util.Locale

data class LogEntry(
    val timestamp: String,
    val level: String,
    val tag: String,
    val message: String,
) {
    fun format(): String = "$timestamp [$level/$tag] $message"
}

object AppLog {
    private const val MAX_ENTRIES = 500
    private val lock = Any()
    private val buffer = ArrayDeque<LogEntry>(MAX_ENTRIES)
    private val fmt = SimpleDateFormat("HH:mm:ss.SSS", Locale.US)

    private val _logs = MutableStateFlow<List<LogEntry>>(emptyList())
    val logs: StateFlow<List<LogEntry>> = _logs.asStateFlow()

    fun i(tag: String, message: String) = add("I", tag, message)
    fun w(tag: String, message: String) = add("W", tag, message)
    fun e(tag: String, message: String, throwable: Throwable? = null) {
        val full = if (throwable != null) "$message | ${throwable.javaClass.simpleName}: ${throwable.message}" else message
        add("E", tag, full)
    }

    private fun add(level: String, tag: String, message: String) {
        val entry = LogEntry(
            timestamp = synchronized(lock) { fmt.format(Date()) },
            level = level,
            tag = tag,
            message = redact(message),
        )
        when (level) {
            "E" -> Log.e("AutoLauncher/$tag", entry.message)
            "W" -> Log.w("AutoLauncher/$tag", entry.message)
            else -> Log.i("AutoLauncher/$tag", entry.message)
        }
        synchronized(lock) {
            if (buffer.size >= MAX_ENTRIES) buffer.removeFirst()
            buffer.addLast(entry)
            _logs.value = buffer.toList()
        }
    }

    fun exportText(): String = synchronized(lock) {
        buffer.joinToString(separator = "\n") { it.format() }
    }

    fun clear() {
        synchronized(lock) {
            buffer.clear()
            _logs.value = emptyList()
        }
    }

    /** Маскирует потенциальные GitHub-токены перед сохранением и отправкой в Gist. */
    fun redact(text: String): String = text
        .replace(Regex("gh[pousr]_[A-Za-z0-9_]{16,}"), "[REDACTED_TOKEN]")
        .replace(Regex("github_pat_[A-Za-z0-9_]{20,}"), "[REDACTED_TOKEN]")
}
