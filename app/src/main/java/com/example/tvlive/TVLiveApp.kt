package com.example.tvlive

import android.app.Application
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter

/**
 * 全局异常兜底：把崩溃堆栈写入 crash.log，下次启动时在界面上显示，避免闪退后无从排查。
 */
class TVLiveApp : Application() {
    override fun onCreate() {
        super.onCreate()
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            val sw = StringWriter()
            throwable.printStackTrace(PrintWriter(sw))
            val text = "Thread: ${thread.name}\n${sw}"
            try {
                File(filesDir, "crash.log").writeText(text)
            } catch (_: Exception) {
                // 忽略存储失败
            }
            previous?.uncaughtException(thread, throwable)
        }
    }
}
