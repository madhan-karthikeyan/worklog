package com.worklog.shared

// Reject DST gaps and repeated clock times instead of silently choosing an offset.
actual fun localTimestamp(date: String, time: String): Long? = try {
    if (!validDate(date) || !Regex("[0-9]{2}:[0-9]{2}(:[0-9]{2})?").matches(time)) null else {
        val value = java.time.LocalDateTime.of(java.time.LocalDate.parse(date), java.time.LocalTime.parse(time))
        val offsets = java.time.ZoneId.systemDefault().rules.getValidOffsets(value)
        if (offsets.size == 1) value.toInstant(offsets.single()).toEpochMilli() else null
    }
} catch (_: Exception) { null }

actual fun localClockLabel(epoch: Long): String = java.time.Instant.ofEpochMilli(epoch).atZone(java.time.ZoneId.systemDefault()).format(java.time.format.DateTimeFormatter.ofPattern("HH:mm:ss"))
