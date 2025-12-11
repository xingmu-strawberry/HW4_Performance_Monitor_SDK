package com.performance.monitor.fluency

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.Choreographer
import android.view.FrameMetrics
import android.view.Window
import com.performance.monitor.core.GlobalConfig
import com.performance.monitor.core.PerformanceLogger
import com.performance.monitor.data.DataManager
import com.performance.monitor.data.model.FluencyData
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong

object FluencyMonitor {

    private lateinit var choreographer: Choreographer
    private var frameCallback: Choreographer.FrameCallback? = null
    private val mainHandler = Handler(Looper.getMainLooper())

    // 帧统计相关
    private val frameCount = AtomicInteger(0)
    private val droppedFrameCount = AtomicInteger(0)
    private val totalFrameTime = AtomicLong(0)
    private var lastFrameTimeNanos = 0L

    // FrameMetrics API支持
    private val frameMetricsListeners = ConcurrentHashMap<Window, Window.OnFrameMetricsAvailableListener>()

    private var isRunning = false
    private var currentScene = "default"

    fun init(context: Context) {
        if (isRunning) return

        choreographer = Choreographer.getInstance()
        startMonitoring()
        isRunning = true

        PerformanceLogger.i("FluencyMonitor initialized")
    }

    private fun startMonitoring() {
        frameCallback = object : Choreographer.FrameCallback {
            override fun doFrame(frameTimeNanos: Long) {
                if (lastFrameTimeNanos > 0) {
                    val frameInterval = frameTimeNanos - lastFrameTimeNanos
                    val frameTimeMs = frameInterval / 1_000_000

                    frameCount.incrementAndGet()
                    totalFrameTime.addAndGet(frameTimeMs)

                    // 判断是否丢帧（>16.67ms）
                    if (frameTimeMs > 16.67) {
                        val droppedFrames = (frameTimeMs / 16.67).toInt() - 1
                        if (droppedFrames > 0) {
                            droppedFrameCount.addAndGet(droppedFrames)
                            PerformanceLogger.d("Frame dropped: $droppedFrames frames, cost: ${frameTimeMs}ms")
                        }
                    }
                }
                lastFrameTimeNanos = frameTimeNanos

                // 继续监听下一帧
                choreographer.postFrameCallback(this)
            }
        }

        choreographer.postFrameCallback(frameCallback!!)

        // 启动定时上报
        startPeriodicReport()
    }

    @SuppressLint("ObsoleteSdkInt")
    fun addWindowMetrics(activity: Activity) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && GlobalConfig.config.useFrameMetrics) {
            val listener = Window.OnFrameMetricsAvailableListener { _, frameMetrics, _ ->
                val totalDuration = frameMetrics.getMetric(FrameMetrics.TOTAL_DURATION)
                if (totalDuration > 16_666_667) { // 超过16.67ms
                    PerformanceLogger.d("FrameMetrics detected jank: ${totalDuration / 1_000_000}ms")
                }
            }
            activity.window.addOnFrameMetricsAvailableListener(listener, mainHandler)
            frameMetricsListeners[activity.window] = listener
        }
    }

    fun removeWindowMetrics(activity: Activity) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            val listener = frameMetricsListeners.remove(activity.window)
            listener?.let { activity.window.removeOnFrameMetricsAvailableListener(it) }
        }
    }

    private fun startPeriodicReport() {
        mainHandler.postDelayed(periodicReportTask, GlobalConfig.config.fluencySampleInterval)
    }

    private val periodicReportTask = object : Runnable {
        override fun run() {
            if (isRunning) {
                reportCurrentMetrics()
                mainHandler.postDelayed(this, GlobalConfig.config.fluencySampleInterval)
            }
        }
    }

    private fun reportCurrentMetrics() {
        val frames = frameCount.getAndSet(0)
        val droppedFrames = droppedFrameCount.getAndSet(0)
        val totalTime = totalFrameTime.getAndSet(0)

        if (frames > 0) {
            val fps = (frames / (GlobalConfig.config.fluencySampleInterval / 1000.0)).toFloat()
            val avgFrameTime = if (frames > 0) totalTime / frames else 0L
            val jankRate = if (frames > 0) droppedFrames.toFloat() / frames else 0f

            val data = FluencyData(
                fps = fps,
                droppedFrames = droppedFrames,
                jankRate = jankRate,
                frameTime = avgFrameTime,
                scene = currentScene
            )

            DataManager.addData(data)

            PerformanceLogger.d("FPS: ${"%.1f".format(fps)}, Dropped: $droppedFrames, JankRate: ${"%.2f".format(jankRate)}")
        }
    }

    fun setCurrentScene(scene: String) {
        currentScene = scene
    }

    fun release() {
        isRunning = false
        frameCallback?.let { choreographer.removeFrameCallback(it) }
        frameCallback = null
        mainHandler.removeCallbacksAndMessages(null)
        frameMetricsListeners.clear()

        PerformanceLogger.i("FluencyMonitor released")
    }
}