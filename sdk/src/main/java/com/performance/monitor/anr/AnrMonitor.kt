package com.performance.monitor.anr

import android.content.Context
import android.os.Handler
import android.os.Looper
import com.performance.monitor.core.GlobalConfig
import com.performance.monitor.core.PerformanceLogger
import com.performance.monitor.data.DataManager
import com.performance.monitor.data.model.AnrData
import java.io.BufferedReader
import java.io.InputStreamReader
import java.lang.reflect.Method
import java.util.concurrent.atomic.AtomicBoolean

object AnrMonitor {

    private val mainHandler = Handler(Looper.getMainLooper())
    private val isMonitoring = AtomicBoolean(false)
    private var anrRunnable: Runnable? = null
    private var lastHeartbeatTime = System.currentTimeMillis()

    // SIGQUIT监听相关
    private var sigquitMonitor: SigquitMonitor? = null

    fun init(context: Context) {
        if (isMonitoring.get()) return

        if (GlobalConfig.config.useSigquit) {
            // 使用SIGQUIT方案
            initSigquitMonitor()
        } else {
            // 使用WatchDog方案
            initWatchDog()
        }

        isMonitoring.set(true)
        PerformanceLogger.i("ANRMonitor initialized, using ${if (GlobalConfig.config.useSigquit) "SIGQUIT" else "WatchDog"} mode")
    }

    private fun initWatchDog() {
        // WatchDog心跳检测
        anrRunnable = object : Runnable {
            override fun run() {
                val currentTime = System.currentTimeMillis()
                val elapsed = currentTime - lastHeartbeatTime

                if (elapsed > GlobalConfig.config.anrTimeout) {
                    // 检测到ANR
                    reportAnr(elapsed)
                } else {
                    // 发送下一次心跳
                    mainHandler.postDelayed(this, 1000)
                }
            }
        }

        // 启动心跳
        mainHandler.post(anrRunnable!!)

        // 主线程心跳
        mainHandler.post(object : Runnable {
            override fun run() {
                lastHeartbeatTime = System.currentTimeMillis()
                mainHandler.postDelayed(this, 500)
            }
        })
    }

    private fun initSigquitMonitor() {
        try {
            sigquitMonitor = SigquitMonitor()
            sigquitMonitor?.start { duration, stackTrace ->
                reportAnr(duration, stackTrace)
            }
        } catch (e: Exception) {
            PerformanceLogger.e("Failed to init SIGQUIT monitor, fallback to WatchDog", e)
            initWatchDog()
        }
    }

    private fun reportAnr(duration: Long, customStackTrace: String? = null) {
        val stackTrace = customStackTrace ?: getMainThreadStackTrace()
        val mainThreadTasks = getMainThreadTasks()

        val anrData = AnrData(
            duration = duration,
            stackTrace = stackTrace,
            mainThreadTasks = mainThreadTasks,
            processState = getProcessState()
        )

        DataManager.addData(anrData)
        PerformanceLogger.e("ANR detected! Duration: ${duration}ms")

        // 重置心跳时间
        lastHeartbeatTime = System.currentTimeMillis()
    }

    private fun getMainThreadStackTrace(): String {
        val stackTraces = Thread.getAllStackTraces()
        val mainThread = stackTraces.keys.firstOrNull { it.name == "main" }

        return if (mainThread != null) {
            val stackElements = mainThread.stackTrace
            stackElements.joinToString("\n") { "    at $it" }
        } else {
            "Main thread stack trace not available"
        }
    }

    private fun getMainThreadTasks(): String {
        return try {
            val looper = Looper.getMainLooper()
            val queue = looper.queue
            val method: Method = queue.javaClass.getDeclaredMethod("toString")
            method.isAccessible = true
            method.invoke(queue) as String
        } catch (e: Exception) {
            "Unable to get main thread tasks: ${e.message}"
        }
    }

    private fun getProcessState(): String {
        return try {
            val process = android.os.Process.myPid()
            val command = arrayOf("sh", "-c", "cat /proc/$process/status | grep State")
            val process = Runtime.getRuntime().exec(command)
            val reader = BufferedReader(InputStreamReader(process.inputStream))
            reader.readLine() ?: "unknown"
        } catch (e: Exception) {
            "error: ${e.message}"
        }
    }

    fun release() {
        isMonitoring.set(false)
        anrRunnable?.let { mainHandler.removeCallbacks(it) }
        anrRunnable = null
        sigquitMonitor?.stop()
        sigquitMonitor = null
        mainHandler.removeCallbacksAndMessages(null)

        PerformanceLogger.i("ANRMonitor released")
    }
}