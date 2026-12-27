package com.a36hdr.ui

import android.content.Context
import android.util.Log
import com.a36hdr.Config
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** The app's own actions, kept in a file so the log screen has them even without root or logcat. */
object AppLog {
    private const val MAX_BYTES = 200_000L

    private fun file(context: Context) = File(context.filesDir, "app.log")

    @Synchronized
    fun add(context: Context, message: String) {
        Log.i(Config.TAG, message)
        runCatching {
            val log = file(context)
            if (log.length() > MAX_BYTES) log.writeText(log.readText().takeLast((MAX_BYTES / 2).toInt()))
            val time = SimpleDateFormat("MM-dd HH:mm:ss", Locale.US).format(Date())
            log.appendText("$time app: ${message.trim()}\n")
        }.onFailure { Log.e(Config.TAG, "cannot write app log", it) }
    }

    fun result(context: Context, action: String, result: RootResult) =
        add(context, "$action: ${if (result.ok) "ok" else "FAILED"} ${result.output.trim().takeLast(1500)}")

    fun read(context: Context): String = runCatching { file(context).readText() }.getOrDefault("")

    fun clear(context: Context) {
        file(context).delete()
    }
}
