package com.performance.monitor.core

import android.app.Application
import android.content.Context
import com.performance.monitor.anr.AnrMonitor
import com.performance.monitor.fluency.FluencyMonitor
import com.performance.monitor.data.DataManager

object SDKInitializer {

    private var isInitialized = false

    fun initialize(
        context: Context,
        config: MonitorConfig = MonitorConfig(),
        uploader: ((PerformanceData) -> Unit)? = null
    ) {
        if (isInitialized) {
            PerformanceLogger.w("SDK already initialized")
            return
        }

        GlobalConfig.config = config
        GlobalConfig.debugMode = BuildConfig.DEBUG

        // 初始化数据管理器
        DataManager.init(context, uploader)

        // 初始化流畅性监控
        if (config.fluencyEnabled) {
            FluencyMonitor.init(context)
        }

        // 初始化ANR监控
        if (config.anrEnabled) {
            AnrMonitor.init(context)
        }

        isInitialized = true
        PerformanceLogger.i("PerformanceMonitor SDK initialized")
    }

    fun release() {
        FluencyMonitor.release()
        AnrMonitor.release()
        DataManager.release()
        isInitialized = false
        PerformanceLogger.i("PerformanceMonitor SDK released")
    }
}