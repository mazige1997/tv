package com.github.tvbox.kt.util

import android.content.Context
import android.net.Uri
import android.os.Environment
import android.provider.OpenableColumns
import java.io.File
import java.io.FileOutputStream

object LocalConfigStore {
    fun toApi(context: Context, uri: Uri): String {
        val storageRoot = Environment.getExternalStorageDirectory().absolutePath
        if ("file".equals(uri.scheme, ignoreCase = true)) {
            uri.path?.let { return toClanPath(it, storageRoot) }
        }
        return toClanPath(copy(context, uri), storageRoot)
    }

    private fun copy(context: Context, uri: Uri): String {
        return try {
            val base = context.externalCacheDir
                ?: context.getExternalFilesDir(null)
                ?: context.filesDir
            val dir = File(base, "config")
            if (!dir.exists() && !dir.mkdirs()) return ""
            val sourceName = File(displayName(context, uri)).name.ifBlank { "local_config.json" }
            val safeName = sourceName.replace(Regex("[^A-Za-z0-9._\\-\\u4e00-\\u9fff]"), "_")
                .let { if (it == "." || it == "..") "local_config.json" else it }
            val target = File(dir, "${System.currentTimeMillis()}_$safeName")
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(target).use { output -> input.copyTo(output) }
            } ?: return ""
            target.absolutePath
        } catch (th: Throwable) {
            LOG.i("echo-local-config copy failed: " + th.message)
            ""
        }
    }

    private fun displayName(context: Context, uri: Uri): String {
        var name = "local_config.json"
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (index >= 0) cursor.getString(index)?.takeIf { it.isNotBlank() }?.let { name = it }
            }
        }
        return name
    }

    private fun toClanPath(path: String, storageRoot: String): String {
        if (!path.startsWith("$storageRoot/")) return ""
        return "clan://localhost/" + path.removePrefix(storageRoot).removePrefix("/")
    }
}
