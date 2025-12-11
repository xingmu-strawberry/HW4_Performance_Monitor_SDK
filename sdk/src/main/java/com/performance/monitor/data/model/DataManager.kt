package com.performance.monitor.data

import android.content.Context
import android.os.Handler
import android.os.HandlerThread
import com.performance.monitor.core.GlobalConfig
import com.performance.monitor.core.PerformanceLogger
import com.performance.monitor.data.model.PerformanceData
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.atomic.AtomicBoolean

object DataManager {

    private lateinit var context: Context
    private val dataQueue = ConcurrentLinkedQueue<PerformanceData>()
    private val uploadHandlerThread = HandlerThread("PerformanceUploader")
    private lateinit var uploadHandler: Handler
    private val isInitialized = AtomicBoolean(false)

    private var customUploader: ((PerformanceData) -> Unit)? = null

    fun init(context: Context, uploader: ((PerformanceData) -> Unit)? = null) {
        if (isInitialized.get()) return

        this.context = context.applicationContext
        this.customUploader = uploader

        uploadHandlerThread.start()
        uploadHandler = Handler(uploadHandlerThread.looper)

        // 启动定期上传
        if (GlobalConfig.config.uploadEnabled) {
            startPeriodicUpload()
        }

        isInitialized.set(true)
        PerformanceLogger.i("DataManager initialized")
    }

    fun addData(data: PerformanceData) {
        if (!isInitialized.get()) return

        dataQueue.offer(data)

        // 如果队列超过阈值，立即上传
        if (dataQueue.size >= GlobalConfig.config.cacheSize) {
            uploadHandler.post { uploadData() }
        }

        // 本地存储（简化实现，实际应该用数据库）
        saveToLocal(data)
    }

    private fun saveToLocal(data: PerformanceData) {
        // 简化实现，实际应该用Room或SQLite
        uploadHandler.post {
            PerformanceLogger.d("Data saved locally: ${data.type}")
            // 这里可以添加数据库存储逻辑
        }
    }

    private fun startPeriodicUpload() {
        uploadHandler.postDelayed(periodicUploadTask, GlobalConfig.config.uploadInterval)
    }

    private val periodicUploadTask = object : Runnable {
        override fun run() {
            if (isInitialized.get()) {
                uploadData()
                uploadHandler.postDelayed(this, GlobalConfig.config.uploadInterval)
            }
        }
    }

    private fun uploadData() {
        if (dataQueue.isEmpty()) return

        val batch = mutableListOf<PerformanceData>()
        while (dataQueue.isNotEmpty() && batch.size < 50) {
            dataQueue.poll()?.let { batch.add(it) }
        }

        if (batch.isNotEmpty()) {
            uploadBatch(batch)
        }
    }

    private fun uploadBatch(batch: List<PerformanceData>) {
        uploadHandler.post {
            try {
                if (customUploader != null) {
                    batch.forEach { customUploader!!.invoke(it) }
                } else {
                    // 默认上传逻辑
                    batch.forEach { data ->
                        // 这里实现网络上传
                        PerformanceLogger.d("Uploading data: ${data.toJson().toString()}")
                    }
                }
                PerformanceLogger.i("Uploaded ${batch.size} performance records")
            } catch (e: Exception) {
                PerformanceLogger.e("Upload failed", e)
                // 上传失败，重新加入队列
                batch.forEach { dataQueue.offer(it) }
            }
        }
    }

    fun getCachedData(): List<PerformanceData> {
        return dataQueue.toList()
    }

    fun clearCache() {
        dataQueue.clear()
    }

    fun release() {
        isInitialized.set(false)
        uploadHandler.removeCallbacksAndMessages(null)
        uploadHandlerThread.quitSafely()
        dataQueue.clear()
        customUploader = null

        PerformanceLogger.i("DataManager released")
    }
}