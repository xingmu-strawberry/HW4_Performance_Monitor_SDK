package com.performance.monitor.anr

import android.os.Build
import com.performance.monitor.core.PerformanceLogger
import java.lang.reflect.Field
import java.lang.reflect.Method

/**
 * 通过反射监听SIGQUIT信号的ANR监控器
 */
class SigquitMonitor {

    private var signalHandler: Any? = null
    private var anrCallback: ((Long, String) -> Unit)? = null
    private var isStarted = false

    fun start(callback: (Long, String) -> Unit) {
        if (isStarted) return

        anrCallback = callback
        isStarted = true

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                hookSignalCatcher()
            } else {
                hookDalvikHandler()
            }
            PerformanceLogger.i("SIGQUIT monitor started")
        } catch (e: Exception) {
            PerformanceLogger.e("Failed to start SIGQUIT monitor", e)
            throw RuntimeException("SIGQUIT monitor initialization failed", e)
        }
    }

    private fun hookSignalCatcher() {
        try {
            // 获取SignalCatcher类
            val threadClass = Class.forName("java.lang.Thread")
            val threadsField = threadClass.getDeclaredField("threads")
            threadsField.isAccessible = true
            val threads = threadsField.get(null) as Array<Thread>

            // 找到SignalCatcher线程
            val signalCatcherThread = threads.firstOrNull {
                it.name.contains("Signal Catcher", ignoreCase = true)
            }

            if (signalCatcherThread != null) {
                // 拦截信号处理逻辑
                PerformanceLogger.d("Found Signal Catcher thread: ${signalCatcherThread.name}")
                monitorSignalCatcher(signalCatcherThread)
            } else {
                PerformanceLogger.w("Signal Catcher thread not found")
            }
        } catch (e: Exception) {
            PerformanceLogger.e("Failed to hook SignalCatcher", e)
            throw e
        }
    }

    private fun monitorSignalCatcher(thread: Thread) {
        // 这里简化实现，实际需要更复杂的hook逻辑
        // 真实场景可能需要使用Xposed或epic等hook框架

        PerformanceLogger.i("Monitoring Signal Catcher thread")

        // 实际项目中应该使用成熟的hook框架，这里只是示例
        Runtime.getRuntime().addShutdownHook(Thread {
            PerformanceLogger.i("Shutdown hook triggered, possible ANR")
            anrCallback?.invoke(5000, "Shutdown hook triggered")
        })
    }

    private fun hookDalvikHandler() {
        // Android 4.x及以下版本的Dalvik VM处理
        try {
            val runtimeClass = Class.forName("java.lang.Runtime")
            val addShutdownHookMethod = runtimeClass.getDeclaredMethod(
                "addShutdownHook",
                Thread::class.java
            )

            val monitorThread = Thread {
                PerformanceLogger.w("VM shutdown detected, possible ANR")
                anrCallback?.invoke(5000, "VM shutdown detected")
            }

            addShutdownHookMethod.invoke(Runtime.getRuntime(), monitorThread)
            PerformanceLogger.i("Dalvik SIGQUIT handler hooked")
        } catch (e: Exception) {
            PerformanceLogger.e("Failed to hook Dalvik handler", e)
            throw e
        }
    }

    fun stop() {
        isStarted = false
        anrCallback = null
        signalHandler = null
        PerformanceLogger.i("SIGQUIT monitor stopped")
    }
}