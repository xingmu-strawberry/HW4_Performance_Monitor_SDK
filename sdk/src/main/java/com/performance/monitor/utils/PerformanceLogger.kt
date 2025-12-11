package com.performance.monitor.core

import android.util.Log

object PerformanceLogger {

    private const val TAG = "PerformanceMonitor"

    fun v(message: String) {
        if (GlobalConfig.debugMode) {
            Log.v(TAG, message)
        }
    }

    fun d(message: String) {
        if (GlobalConfig.debugMode) {
            Log.d(TAG, message)
        }
    }

    fun i(message: String) {
        Log.i(TAG, message)
    }

    fun w(message: String) {
        Log.w(TAG, message)
    }

    fun e(message: String, throwable: Throwable? = null) {
        Log.e(TAG, message, throwable)
    }
}