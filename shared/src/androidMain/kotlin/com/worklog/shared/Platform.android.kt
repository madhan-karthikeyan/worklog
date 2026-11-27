package com.worklog.shared
import java.time.LocalDate
import java.security.MessageDigest
import java.util.UUID
actual fun newId(): String = UUID.randomUUID().toString()
actual fun wallTime(): Long = System.currentTimeMillis()
actual fun localDate(epoch: Long): String = java.time.Instant.ofEpochMilli(epoch).atZone(java.time.ZoneId.systemDefault()).toLocalDate().toString()
actual fun today(): String = LocalDate.now().toString()
actual fun validDate(value: String): Boolean = try { LocalDate.parse(value).toString() == value } catch (_: Exception) { false }
actual fun shiftDate(value: String, days: Long): String = LocalDate.parse(value).plusDays(days).toString()
actual fun sha256(value: String): String = MessageDigest.getInstance("SHA-256").digest(value.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }
private var worklogContext: android.content.Context? = null
private val unknownBoot = "unknown-boot-${UUID.randomUUID()}"
fun configureAndroid(context: android.content.Context) { worklogContext = context.applicationContext }
actual fun bootIdentity(): String {
    val context = worklogContext ?: return unknownBoot
    val count = android.provider.Settings.Global.getInt(context.contentResolver, android.provider.Settings.Global.BOOT_COUNT, -1)
    return if (count >= 0) "android-boot-$count" else unknownBoot
}
actual fun monotonicTime(): Long = android.os.SystemClock.elapsedRealtime()

actual fun dateWeekday(date: String): Int = LocalDate.parse(date).dayOfWeek.value
actual fun monthDays(date: String): Int = LocalDate.parse(date).lengthOfMonth()
actual fun shiftMonth(date: String, months: Long): String = LocalDate.parse(date).plusMonths(months).toString()
actual fun localTimeLabel(epoch: Long): String = java.time.Instant.ofEpochMilli(epoch).atZone(java.time.ZoneId.systemDefault()).format(java.time.format.DateTimeFormatter.ofPattern("HH:mm"))
actual fun dayBounds(date: String): Pair<Long, Long> {
    val d = LocalDate.parse(date); val zone = java.time.ZoneId.systemDefault()
    return d.atStartOfDay(zone).toInstant().toEpochMilli() to d.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
}

actual fun isoDateFromUtc(epoch: Long): String = java.time.Instant.ofEpochMilli(epoch).atZone(java.time.ZoneOffset.UTC).toLocalDate().toString()
