package com.performance.monitor.core

data class MonitorConfig(
    // 流畅性监控配置
    val fluencyEnabled: Boolean = true,
    val fluencySampleInterval: Long = 1000L, // 采样间隔(ms)
    val reportThreshold: Int = 3, // 丢帧阈值
    val useFrameMetrics: Boolean = true, // 使用FrameMetrics API

    // ANR监控配置
    val anrEnabled: Boolean = true,
    val anrTimeout: Long = 5000L, // ANR阈值(ms)
    val useSigquit: Boolean = true, // 使用SIGQUIT方案

    // 上报配置
    val uploadEnabled: Boolean = true,
    val uploadInterval: Long = 30000L, // 上报间隔
    val cacheSize: Int = 100 // 本地缓存条数
)

object GlobalConfig {
    var config: MonitorConfig = MonitorConfig()
    var debugMode: Boolean = false
}