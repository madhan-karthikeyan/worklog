package com.worklog.shared

import kotlinx.serialization.Serializable

@Serializable data class TimeBrowseScope(val project: String? = null, val item: String? = null, val range: String = "This week", val from: String = today(), val to: String = today()) {
    fun start() = when (range) { "Today" -> today(); "This week" -> weekStart(today()); "This month" -> today().take(7) + "-01"; "Custom" -> from; else -> "1970-01-01" }
    fun end() = if (range == "Custom") to else today()
    fun valid() = validDate(start()) && validDate(end()) && start() <= end()
}
