package com.worklog.app.domain.model

import java.time.LocalDate
import java.time.format.DateTimeParseException

data class EntryErrors(val note: String? = null, val date: String? = null, val duration: String? = null) {
    val hasErrors: Boolean get() = note != null || date != null || duration != null
}

object EntryValidation {
    fun validate(draft: EntryDraft) = EntryErrors(
        note = if (draft.rawNote.isBlank()) "Write a work note before saving." else null,
        date = if (!isIsoDate(draft.workDate)) "Use a valid date: YYYY-MM-DD." else null,
        duration = if (draft.duration.isNotBlank() &&
            (draft.duration.toIntOrNull()?.let { it > 0 } != true)) {
            "Enter a positive whole number of minutes."
        } else null,
    )

    fun requireValid(draft: EntryDraft) {
        val errors = validate(draft)
        require(!errors.hasErrors) { errors.note ?: errors.date ?: errors.duration.orEmpty() }
    }

    fun isIsoDate(value: String): Boolean {
        if (!Regex("\\d{4}-\\d{2}-\\d{2}").matches(value)) return false
        return try {
            LocalDate.parse(value)
            true
        } catch (_: DateTimeParseException) {
            false
        }
    }

    fun dateRangeError(from: String, to: String): String? = when {
        from.isNotBlank() && !isIsoDate(from) -> "Start date must use YYYY-MM-DD."
        to.isNotBlank() && !isIsoDate(to) -> "End date must use YYYY-MM-DD."
        from.isNotBlank() && to.isNotBlank() && from > to -> "Start date must be on or before end date."
        else -> null
    }
}

fun String.optionalText(): String? = trim().takeIf { it.isNotEmpty() }

// Search is literal: percent signs, underscores and backslashes in notes are not wildcards.
fun literalSearchPattern(keyword: String): String = "%" + keyword.trim()
    .replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%"

