package com.worklog.shared

internal fun reviewProgressText(progress: ExtractionReviewProgress): String = buildString {
    append("${progress.saved} saved · ${progress.skipped} skipped · ${progress.remaining} remaining")
    if (progress.removedSaved > 0) append(" · ${progress.removedSaved} saved entries removed")
}
