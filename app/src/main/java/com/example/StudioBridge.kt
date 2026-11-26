package com.example

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.util.Base64
import android.webkit.JavascriptInterface
import android.widget.Toast
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream

class StudioBridge(
    private val context: Context,
    private val onSwitchPanel: (String) -> Unit,
    private val onThemeUpdate: (Boolean) -> Unit,
) {
    private val mainHandler = Handler(Looper.getMainLooper())

    @JavascriptInterface
    fun isAndroidHost(): Boolean = true

    @JavascriptInterface
    fun openPanel(panel: String) {
        mainHandler.post {
            onSwitchPanel(panel)
        }
    }

    @JavascriptInterface
    fun onThemeChanged(isDark: Boolean) {
        mainHandler.post {
            onThemeUpdate(isDark)
        }
    }

    @JavascriptInterface
    fun saveBase64File(fileName: String, mimeType: String, base64Data: String): Boolean {
        return try {
            val cleanBase64 = base64Data.substringAfter("base64,", base64Data)
            val bytes = Base64.decode(cleanBase64, Base64.DEFAULT)
            val safeName = fileName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
                .ifBlank { "creator_studio_export_${System.currentTimeMillis()}" }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, safeName)
                    put(MediaStore.Downloads.MIME_TYPE, mimeType.ifBlank { "application/octet-stream" })
                    put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/CreatorStudio")
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    ?: return false
                resolver.openOutputStream(uri)?.use { it.write(bytes) }
                values.clear()
                values.put(MediaStore.Downloads.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            } else {
                val downloadsDir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
                    ?: context.filesDir
                val targetDir = File(downloadsDir, "CreatorStudio").apply { mkdirs() }
                val outFile = File(targetDir, safeName)
                FileOutputStream(outFile).use { it.write(bytes) }
            }

            mainHandler.post {
                Toast.makeText(
                    context,
                    context.getString(R.string.toast_saved_downloads, safeName),
                    Toast.LENGTH_SHORT
                ).show()
            }
            true
        } catch (e: Exception) {
            mainHandler.post {
                Toast.makeText(
                    context,
                    context.getString(R.string.toast_save_failed, e.localizedMessage ?: "Error"),
                    Toast.LENGTH_LONG
                ).show()
            }
            false
        }
    }

    @JavascriptInterface
    fun shareBase64File(
        fileName: String,
        mimeType: String,
        base64Data: String,
        caption: String,
    ): Boolean {
        return try {
            val cleanBase64 = base64Data.substringAfter("base64,", base64Data)
            val bytes = Base64.decode(cleanBase64, Base64.DEFAULT)
            val safeName = fileName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
                .ifBlank { "creator_studio_share_${System.currentTimeMillis()}" }

            val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val outFile = File(exportDir, safeName)
            FileOutputStream(outFile).use { it.write(bytes) }

            val contentUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                outFile
            )

            mainHandler.post {
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = mimeType.ifBlank { "*/*" }
                    putExtra(Intent.EXTRA_STREAM, contentUri)
                    if (caption.isNotBlank()) {
                        putExtra(Intent.EXTRA_TEXT, caption)
                    }
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                val chooser = Intent.createChooser(
                    shareIntent,
                    context.getString(R.string.share_chooser_title)
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(chooser)
            }
            true
        } catch (_: Exception) {
            mainHandler.post {
                Toast.makeText(
                    context,
                    context.getString(R.string.toast_share_failed),
                    Toast.LENGTH_SHORT
                ).show()
            }
            false
        }
    }
}
