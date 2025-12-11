package com.performance.monitor.data.model

import android.os.Build
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

sealed class PerformanceData(
    val type: String,
    val timestamp: Long = System.currentTimeMillis()
) {
    abstract fun toJson(): JSONObject

    protected fun baseJson(): JSONObject = JSONObject().apply {
        put("type", type)
        put("timestamp", timestamp)
        put("time_str", SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.getDefault()).format(Date(timestamp)))
        put("device_model", Build.MODEL)
        put("sdk_version", Build.VERSION.SDK_INT)
    }
}

data class FluencyData(
    val fps: Float,
    val droppedFrames: Int,
    val jankRate: Float, // 卡顿率
    val frameTime: Long, // 平均帧耗时(ms)
    val scene: String = "unknown" // 场景标识
) : PerformanceData("fluency") {

    override fun toJson(): JSONObject = baseJson().apply {
        put("fps", fps)
        put("dropped_frames", droppedFrames)
        put("jank_rate", jankRate)
        put("frame_time", frameTime)
        put("scene", scene)
    }
}

data class AnrData(
    val duration: Long, // ANR持续时间(ms)
    val stackTrace: String,
    val mainThreadTasks: String = "",
    val processState: String = ""
) : PerformanceData("anr") {

    override fun toJson(): JSONObject = baseJson().apply {
        put("duration", duration)
        put("stack_trace", stackTrace)
        put("main_thread_tasks", mainThreadTasks)
        put("process_state", processState)
    }
}

data class LaunchData(
    val cost: Long, // 启动耗时
    val stage: String, // 阶段
    val pageName: String // 页面名
) : PerformanceData("launch") {

    override fun toJson(): JSONObject = baseJson().apply {
        put("cost", cost)
        put("stage", stage)
        put("page_name", pageName)
    }
}