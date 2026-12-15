package com.sift.assist

import android.app.ActivityManager
import android.content.Context
import java.io.File

fun log(c: Context, t: Throwable) = File(c.filesDir, "log.txt").writeText(t.stackTraceToString().take(4000))

fun installLogger(c: Context) {
    val old = Thread.getDefaultUncaughtExceptionHandler()
    Thread.setDefaultUncaughtExceptionHandler { th, t -> log(c, t); old?.uncaughtException(th, t) }
}

fun report(c: Context): String {
    val exits = if (android.os.Build.VERSION.SDK_INT >= 30)
        c.getSystemService(ActivityManager::class.java).getHistoricalProcessExitReasons(null, 0, 5)
            .joinToString("\n") { "reason=${it.reason} status=${it.status} ${it.description}" } else ""
    val f = File(c.filesDir, "log.txt")
    return exits + "\n" + if (f.exists()) f.readText() else "no java crash"
}
