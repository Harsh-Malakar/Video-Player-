package com.playerRath.flow.player

import android.annotation.SuppressLint
import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.util.Log
import `is`.xyz.mpv.Utils
import java.io.File

private const val TAG = "RathUriResolver"

private object StoragePaths {
    const val PRIMARY_PREFIX = "primary:"
    const val RAW_PREFIX = "raw:"
    const val PRIMARY_STORAGE = "/storage/emulated/0"
    const val EXTERNAL_STORAGE = "/storage"
    const val MEDIA_RW = "/mnt/media_rw"
}

/**
 * Resolves any local file:// or content:// URI into a filesystem path or fd:// descriptor
 * readable by libmpv (adapted directly from REX-Player PlayerUtils.kt).
 */
fun Uri.resolveMpvUri(context: Context): String? {
    val uriScheme = scheme
    if (uriScheme == null) {
        val raw = toString()
        return if (raw.startsWith("/")) raw else null
    }
    return when (uriScheme) {
        "file" -> path
        "content" -> openContentFd(context)
        else -> null
    }
}

private fun Uri.openContentFd(context: Context): String? =
    tryFileDescriptorPath(context)
        ?: tryMediaStoreQuery(context)
        ?: tryDocumentUriParsing(context)
        ?: tryFileDescriptorFallback(context)

private fun Uri.tryFileDescriptorPath(context: Context): String? =
    runCatching {
        context.contentResolver.openFileDescriptor(this, "r")?.use { pfd ->
            Utils.findRealPath(pfd.fd)?.takeIf { path ->
                path.isNotBlank() && File(path).exists() && File(path).canRead()
            }
        }
    }.getOrNull()

private fun Uri.tryMediaStoreQuery(context: Context): String? =
    runCatching {
        context.contentResolver
            .query(this, arrayOf(MediaStore.MediaColumns.DATA), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(MediaStore.MediaColumns.DATA)
                    if (idx != -1) {
                        cursor.getString(idx)?.takeIf { path ->
                            path.isNotBlank() && File(path).exists() && File(path).canRead()
                        }
                    } else null
                } else null
            }
    }.getOrNull()

private fun Uri.tryDocumentUriParsing(context: Context): String? {
    if (!DocumentsContract.isDocumentUri(context, this)) return null
    return runCatching {
        val docId = DocumentsContract.getDocumentId(this)
        when {
            docId.startsWith(StoragePaths.PRIMARY_PREFIX) -> {
                val p = "${StoragePaths.PRIMARY_STORAGE}/${docId.substringAfter(StoragePaths.PRIMARY_PREFIX)}"
                p.takeIf { File(it).exists() && File(it).canRead() }
            }
            docId.startsWith(StoragePaths.RAW_PREFIX) -> {
                val p = docId.substringAfter(StoragePaths.RAW_PREFIX)
                p.takeIf { File(it).exists() && File(it).canRead() }
            }
            docId.contains(":") -> {
                val path = docId.substringAfter(":")
                listOf(
                    "${StoragePaths.PRIMARY_STORAGE}/$path",
                    "${StoragePaths.EXTERNAL_STORAGE}/$path",
                    "${StoragePaths.MEDIA_RW}/$path",
                ).firstOrNull { File(it).exists() && File(it).canRead() }
            }
            else -> null
        }
    }.getOrNull()
}

@SuppressLint("Recycle")
private fun Uri.tryFileDescriptorFallback(context: Context): String? =
    runCatching {
        context.contentResolver.openFileDescriptor(this, "r")?.detachFd()?.let { fd ->
            "fd://$fd".also { Log.d(TAG, "Using fd fallback: $it") }
        }
    }.getOrNull()
