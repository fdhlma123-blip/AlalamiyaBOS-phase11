package com.alalamiya.bos

import android.content.Context
import android.util.Log
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** يحفظ آخر انهيار في ملف داخلي ليمكن عرضه ونسخه من الإعدادات دون الحاجة لأدوات المطورين. */
object Crash {
    private fun file(ctx: Context) = File(ctx.filesDir, "last_crash.txt")

    fun install(ctx: Context) {
        val app = ctx.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { t, e ->
            try {
                val stamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
                file(app).writeText("$stamp\nThread: ${t.name}\n" + Log.getStackTraceString(e).take(20000))
            } catch (_: Throwable) {
            }
            previous?.uncaughtException(t, e)
        }
    }

    fun last(ctx: Context): String? = try {
        file(ctx).takeIf { it.exists() }?.readText()?.takeIf { it.isNotBlank() }
    } catch (_: Exception) { null }

    fun clear(ctx: Context) { try { file(ctx).delete() } catch (_: Exception) {} }
}
