package com.worklog.shared

// Source quotations must actually mention elapsed time, not merely repeat the activity.
internal fun hasDurationLanguage(text: String): Boolean = Regex("(?i)\\b(?:[0-9]+(?:\\.[0-9]+)?|one|two|three|four|five|six|seven|eight|nine|ten|eleven|twelve|half|quarter|an?|few|several|couple)\\s*(?:of\\s+)?(?:hours?|hrs?|minutes?|mins?|seconds?|secs?|days?|weeks?|h|m|s)\\b|\\b(?:a while|all (?:morning|afternoon|day))\\b").containsMatchIn(text)

// Convert only explicit, unambiguous quantities. The model never supplies authoritative totals.
fun durationMinutes(mention: DurationMention?): Long? {
    if (mention == null || mention.qualifier == "UNCERTAIN") return null
    var text = mention.quote.lowercase().trim()
    if (Regex("\\b(or|between|under|over|less|more|up to|yesterday|today)\\b|[–—-]").containsMatchIn(text)) return null
    val numbers = listOf("zero", "one", "two", "three", "four", "five", "six", "seven", "eight", "nine", "ten", "eleven", "twelve")
    numbers.forEachIndexed { n, word -> text = text.replace(Regex("\\b$word\\b"), n.toString()) }
    val matches = Regex("(?<![\\d.])([0-9]+(?:\\.[0-9]+)?)\\s*(hours?|hrs?|h|minutes?|mins?|m)\\b").findAll(text).toList()
    if (matches.isEmpty() || matches.size > 2) return null
    val units = matches.map { it.groupValues[2].startsWith("h") }
    if (units.distinct().size != matches.size) return null
    val remainder = matches.fold(text) { value, match -> value.replace(match.value, "") }
    if (Regex("[0-9]").containsMatchIn(remainder)) return null
    val total = matches.sumOf { it.groupValues[1].toDouble() * if (it.groupValues[2].startsWith("h")) 60 else 1 }
    return if (total.isFinite() && total > 0 && total <= 1_000_000 && total == total.toLong().toDouble()) total.toLong() else null
}
fun mentionedDate(mention: Mention?, captureDate: String): String? {
    val text = mention?.quote?.trim()?.lowercase() ?: return null
    return when (text) {
        "today" -> captureDate
        "yesterday" -> shiftDate(captureDate, -1)
        "the day before yesterday", "day before yesterday" -> shiftDate(captureDate, -2)
        else -> text.takeIf { validDate(it) }
    }
}
