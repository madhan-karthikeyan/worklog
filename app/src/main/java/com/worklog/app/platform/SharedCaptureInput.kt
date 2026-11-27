package com.worklog.app.platform

import android.content.Intent
import android.net.Uri
import android.os.Build

data class SharedCaptureInput(val text: String, val title: String?, val url: String?, val sourceApp: String?, val files: List<Uri>)

/** Only user-granted content URIs are imported. Neither links nor sender hints are trusted or fetched. */
fun parseSharedCapture(intent: Intent, sourceApp: String? = null): SharedCaptureInput {
    require(intent.action in listOf(Intent.ACTION_SEND, Intent.ACTION_SEND_MULTIPLE)) { "Unsupported share action." }
    val clip = intent.clipData
    val text = if (intent.action == Intent.ACTION_SEND_MULTIPLE) {
        intent.getCharSequenceArrayListExtra(Intent.EXTRA_TEXT)?.joinToString("\n") ?: intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString()
    } else intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString()
    val body = text ?: (0 until (clip?.itemCount ?: 0)).mapNotNull { clip?.getItemAt(it)?.text?.toString() }.joinToString("\n")
    require(body.length <= 100_000) { "The shared text is too long. Share up to 100,000 characters at a time." }
    val streams: List<Uri> = if (intent.action == Intent.ACTION_SEND_MULTIPLE) {
        if (Build.VERSION.SDK_INT >= 33) intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM, Uri::class.java).orEmpty()
        else @Suppress("DEPRECATION") (intent.getParcelableArrayListExtra<Uri>(Intent.EXTRA_STREAM).orEmpty())
    } else listOfNotNull(if (Build.VERSION.SDK_INT >= 33) intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java) else @Suppress("DEPRECATION") intent.getParcelableExtra<Uri>(Intent.EXTRA_STREAM))
    val files = (streams + (0 until (clip?.itemCount ?: 0)).mapNotNull { clip?.getItemAt(it)?.uri }).distinct()
    require(files.size <= 10) { "Share up to 10 files at a time." }
    require(files.all { it.scheme == "content" }) { "Select files through a sharing app or the system file picker." }
    require(body.isNotBlank() || files.isNotEmpty()) { "No text or files were supplied by the sharing app." }
    val title = (intent.getCharSequenceExtra(Intent.EXTRA_SUBJECT) ?: intent.getCharSequenceExtra(Intent.EXTRA_TITLE))?.toString()?.take(2_000)?.takeIf { it.isNotBlank() }
    val url = Regex("https?://[^\\s<>]+").find(body)?.value?.takeIf { it.length <= 4_096 }
    return SharedCaptureInput(body, title, url, sourceApp?.take(500), files)
}
