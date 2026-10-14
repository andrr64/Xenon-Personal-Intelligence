package com.andreas.smartmoney.di

import android.os.SystemClock
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import com.andreas.smartmoney.data.crypto.AppLockController

/**
 * Kunci otomatis saat aplikasi ke latar belakang lebih lama dari batas (dokumen 03 §9).
 * Hanya berlaku bila PIN aktif.
 */
internal class AutoLockObserver(private val controller: AppLockController) : DefaultLifecycleObserver {
    private var stoppedAt: Long? = null

    override fun onStop(owner: LifecycleOwner) {
        stoppedAt = SystemClock.elapsedRealtime()
    }

    override fun onStart(owner: LifecycleOwner) {
        val since = stoppedAt ?: return
        stoppedAt = null
        val minutes = controller.autoLockMinutes.value
        val away = SystemClock.elapsedRealtime() - since
        if (minutes == 0 || away >= minutes * 60_000L) controller.lockNow()
    }
}
