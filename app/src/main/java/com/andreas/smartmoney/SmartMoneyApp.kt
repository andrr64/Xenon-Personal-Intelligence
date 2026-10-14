package com.andreas.smartmoney

import android.app.Application
import com.andreas.smartmoney.di.AppContainer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import com.andreas.smartmoney.core.ui.components.prewarmGuilloche

class SmartMoneyApp : Application() {
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this, appScope)
        // Hitung pola kartu uang di latar belakang agar frame pertama tidak tersendat.
        appScope.launch(Dispatchers.Default) { prewarmGuilloche() }
    }
}
