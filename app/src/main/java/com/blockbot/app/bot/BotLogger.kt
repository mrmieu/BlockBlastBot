package com.blockbot.app.bot

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import com.blockbot.solver.Bitboard
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Offline diagnostic logger that persists logs and mismatch screenshots in app-private storage.
 */
object BotLogger {
    private const val TAG = "BlockBot"
    private val fileDateFmt = SimpleDateFormat("yyyyMMdd_HHmmss_SSS", Locale.US)

    fun info(tag: String, message: String) {
        Log.i("$TAG/$tag", message)
        BotStateHolder.appendLog(LogEntry(System.currentTimeMillis(), LogEntry.Level.INFO, tag, message))
    }

    fun warn(tag: String, message: String) {
        Log.w("$TAG/$tag", message)
        BotStateHolder.appendLog(LogEntry(System.currentTimeMillis(), LogEntry.Level.WARN, tag, message))
    }

    fun error(tag: String, message: String, screenshotPath: String? = null) {
        Log.e("$TAG/$tag", message)
        BotStateHolder.appendLog(LogEntry(System.currentTimeMillis(), LogEntry.Level.ERROR, tag, message, screenshotPath))
    }

    /**
     * Saves a mismatch screenshot and text report under `getExternalFilesDir("mismatches")`
     * (requires zero storage permissions on Android 11+).
     */
    fun saveMismatchDump(
        context: Context,
        bitmap: Bitmap?,
        expected: ULong,
        actual: ULong,
        reason: String
    ): String? {
        return try {
            val dir = File(context.getExternalFilesDir("mismatches") ?: context.filesDir, "logs")
            if (!dir.exists()) dir.mkdirs()
            val stamp = fileDateFmt.format(Date())

            var pngPath: String? = null
            if (bitmap != null) {
                val pngFile = File(dir, "mismatch_$stamp.png")
                val sw = if (bitmap.config == Bitmap.Config.HARDWARE) {
                    bitmap.copy(Bitmap.Config.ARGB_8888, false)
                } else {
                    bitmap
                }
                FileOutputStream(pngFile).use { out ->
                    sw.compress(Bitmap.CompressFormat.PNG, 92, out)
                }
                if (sw !== bitmap) sw.recycle()
                pngPath = pngFile.absolutePath
            }

            val logFile = File(dir, "mismatch_$stamp.txt")
            logFile.writeText(
                buildString {
                    appendLine("Timestamp: $stamp")
                    appendLine("Reason: $reason")
                    appendLine("\n--- EXPECTED BOARD ---")
                    appendLine(Bitboard.toPrettyString(expected))
                    appendLine("\n--- ACTUAL BOARD ---")
                    appendLine(Bitboard.toPrettyString(actual))
                }
            )
            pngPath ?: logFile.absolutePath
        } catch (t: Throwable) {
            Log.e(TAG, "Failed to save mismatch dump", t)
            null
        }
    }
}
