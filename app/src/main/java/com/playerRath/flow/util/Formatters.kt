package com.playerRath.flow.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.text.format.DateUtils
import android.text.format.Formatter
import androidx.core.content.FileProvider
import com.playerRath.flow.data.model.LocalMediaItem
import com.playerRath.flow.data.model.MediaType
import java.io.File
import java.util.Locale
import kotlin.math.abs

fun formatDurationSeconds(seconds: Int): String {
    val safe = seconds.coerceAtLeast(0)
    val hrs = safe / 3600
    val mins = (safe % 3600) / 60
    val secs = safe % 60
    return if (hrs > 0) {
        String.format(Locale.US, "%d:%02d:%02d", hrs, mins, secs)
    } else {
        String.format(Locale.US, "%02d:%02d", mins, secs)
    }
}

fun formatDurationMs(ms: Long): String = formatDurationSeconds((ms / 1000L).toInt())

fun formatFileSize(context: Context, bytes: Long): String =
    if (bytes > 0L) Formatter.formatShortFileSize(context, bytes) else "0 B"

fun formatRelativeDateSec(epochSec: Long): String {
    if (epochSec <= 0L) return ""
    val nowMs = System.currentTimeMillis()
    val timeMs = epochSec * 1000L
    return DateUtils.getRelativeTimeSpanString(
        timeMs,
        nowMs,
        DateUtils.MINUTE_IN_MILLIS,
        DateUtils.FORMAT_ABBREV_RELATIVE,
    ).toString()
}

fun formatRelativeTimestampMs(epochMs: Long): String {
    if (epochMs <= 0L) return ""
    return DateUtils.getRelativeTimeSpanString(
        epochMs,
        System.currentTimeMillis(),
        DateUtils.MINUTE_IN_MILLIS,
        DateUtils.FORMAT_ABBREV_RELATIVE,
    ).toString()
}

fun folderAvatarColor(folderName: String): Long {
    val palette = listOf(
        0xFFE53935L,
        0xFFD81B60L,
        0xFF8E24AAL,
        0xFF5E35B1L,
        0xFF3949ABL,
        0xFF1E88E5L,
        0xFF00897BL,
        0xFF43A047L,
        0xFFF4511EL,
        0xFF6D4C41L,
    )
    val idx = abs(folderName.hashCode()) % palette.size
    return palette[idx]
}

fun shareLocalMedia(context: Context, item: LocalMediaItem) {
    val mime = item.mimeType.ifBlank {
        if (item.mediaType == MediaType.VIDEO) "video/*" else "audio/*"
    }
    val shareUri: Uri = runCatching {
        val file = item.filePath.takeIf { it.isNotBlank() }?.let(::File)
        if (file != null && file.exists()) {
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        } else {
            Uri.parse(item.contentUri)
        }
    }.getOrElse { Uri.parse(item.contentUri) }

    val intent = Intent(Intent.ACTION_SEND).apply {
        type = mime
        putExtra(Intent.EXTRA_STREAM, shareUri)
        putExtra(Intent.EXTRA_SUBJECT, item.title)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, "Share ${item.title}"))
}
