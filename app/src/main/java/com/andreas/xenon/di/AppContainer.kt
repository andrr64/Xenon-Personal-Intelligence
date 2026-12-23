package com.andreas.xenon.di

import android.content.Context
import androidx.lifecycle.ProcessLifecycleOwner
import com.andreas.xenon.data.ai.AiRepositoryImpl
import com.andreas.xenon.data.ai.UrlRules
import com.andreas.xenon.data.backup.BackupFileIo
import com.andreas.xenon.data.backup.BackupRepositoryImpl
import com.andreas.xenon.data.fx.ExchangeRateRepositoryImpl
import com.andreas.xenon.data.repository.ForecastOverrideRepositoryImpl
import com.andreas.xenon.data.fx.FrankfurterClient
import com.andreas.xenon.data.update.GitHubReleaseClient
import com.andreas.xenon.domain.repository.UpdateRepository
import com.andreas.xenon.data.crypto.AppLockController
import com.andreas.xenon.data.crypto.KeyVault
import com.andreas.xenon.data.db.DatabaseFactory
import com.andreas.xenon.data.prefs.AppPreferences
import com.andreas.xenon.data.prefs.appDataStore
import com.andreas.xenon.data.repository.CategoryRepositoryImpl
import com.andreas.xenon.data.repository.DebtRepositoryImpl
import com.andreas.xenon.data.repository.ExpensePlanRepositoryImpl
import com.andreas.xenon.data.repository.GoalRepositoryImpl
import com.andreas.xenon.data.repository.IncomePlanRepositoryImpl
import com.andreas.xenon.data.repository.RecurringRepositoryImpl
import com.andreas.xenon.data.repository.SpendLimitRepositoryImpl
import com.andreas.xenon.data.repository.TransactionRepositoryImpl
import com.andreas.xenon.data.repository.WalletRepositoryImpl
import com.andreas.xenon.core.time.AppClock
import com.andreas.xenon.core.time.SystemAppClock
import com.andreas.xenon.domain.model.ThemeMode
import com.andreas.xenon.domain.repository.AppLock
import com.andreas.xenon.domain.repository.BackupFileStore
import com.andreas.xenon.domain.usecase.InitializeApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

/** Objek tingkat aplikasi. Selalu hidup selama proses (dokumen 01 §4). */
class AppContainer(context: Context, private val appScope: CoroutineScope) {
    private val appContext = context.applicationContext
    val clock: AppClock = SystemAppClock
    private val prefs = AppPreferences(appContext.appDataStore)
    val backupFiles: BackupFileStore = BackupFileIo(appContext)
    private val keyVault = KeyVault()
    private val http: OkHttpClient = OkHttpClient.Builder()
        .followSslRedirects(false)
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .callTimeout(45, TimeUnit.SECONDS)
        .build()

    // Client khusus AI: matikan seluruh redirect agar x-api-key / x-goog-api-key tidak terbawa lintas host,
    // serta validasi IP hasil DNS untuk mencegah DNS rebinding / SSRF ke jaringan lokal.
    private val aiHttp: OkHttpClient = http.newBuilder()
        .followRedirects(false)
        .followSslRedirects(false)
        .dns(UrlRules.PublicOnlyDns())
        .build()

    /** Pengecekan pembaruan dari GitHub. Tidak butuh data terbuka, jadi hidup di tingkat aplikasi. */
    val updates: UpdateRepository = GitHubReleaseClient(http)

    private val scopeHolder = MutableStateFlow<UnlockedScope?>(null)
    val scope: StateFlow<UnlockedScope?> = scopeHolder.asStateFlow()

    private val lockController = AppLockController(
        context = appContext,
        prefs = prefs,
        keyVault = keyVault,
        openScope = ::openScope,
        scopeHolder = scopeHolder,
        clock = clock,
        firstRun = { scope, first -> InitializeApp(scope.categories, scope.wallets, ::categorySeedName).invoke(first) },
        appScope = appScope,
    )

    /** Tema pilihan pengguna; null selama belum terbaca (splash menunggu agar tidak berkedip). */
    val themeMode: StateFlow<ThemeMode?> = prefs.themeModeFlow
        .map<ThemeMode, ThemeMode?> { it }
        .stateIn(appScope, SharingStarted.Eagerly, null)

    /** Disimpan di appScope agar tetap tersimpan walau layar pengaturan langsung ditutup. */
    fun setThemeMode(mode: ThemeMode) {
        appScope.launch { prefs.setThemeMode(mode) }
    }

    /** Saldo disembunyikan atau tidak. Disimpan di appScope, sama seperti tema. */
    val balanceHidden: StateFlow<Boolean> = prefs.balanceHiddenFlow
        .stateIn(appScope, SharingStarted.Eagerly, false)

    fun toggleBalanceHidden() {
        appScope.launch { prefs.setBalanceHidden(!balanceHidden.value) }
    }

    /** Izin pengguna agar AI ikut memahami perintah asisten. Mati sampai pengguna menyalakannya (ADR-014). */
    val assistantRemoteAllowed: StateFlow<Boolean> = prefs.assistantRemoteAllowedFlow
        .stateIn(appScope, SharingStarted.Eagerly, false)

    fun setAssistantRemoteAllowed(allowed: Boolean) {
        appScope.launch { prefs.setAssistantRemoteAllowed(allowed) }
    }

    /** Gerbang untuk UI. Tipe antarmuka, bukan implementasi. */
    val lock: AppLock get() = lockController

    init {
        appScope.launch { lockController.start() }
        ProcessLifecycleOwner.get().lifecycle.addObserver(AutoLockObserver(lockController))
    }

    private fun openScope(dek: ByteArray): UnlockedScope {
        val database = DatabaseFactory.open(appContext, dek)
        val transactions = TransactionRepositoryImpl(database, clock)
        val scope = UnlockedScope(
            dek = dek,
            database = database,
            wallets = WalletRepositoryImpl(database, clock),
            categories = CategoryRepositoryImpl(database, clock),
            transactions = transactions,
            ai = AiRepositoryImpl(database, prefs, aiHttp, clock = clock::nowMillis),
            backup = BackupRepositoryImpl(database, prefs, clock = clock),
            debts = DebtRepositoryImpl(database, clock),
            incomePlans = IncomePlanRepositoryImpl(database, clock),
            expensePlans = ExpensePlanRepositoryImpl(database, clock),
            recurring = RecurringRepositoryImpl(database, clock, transactions),
            goals = GoalRepositoryImpl(database, clock),
            spendLimits = SpendLimitRepositoryImpl(database, clock),
            fx = ExchangeRateRepositoryImpl(database, FrankfurterClient(http)),
            forecastOverrides = ForecastOverrideRepositoryImpl(database),
        )
        return scope
    }

    /** Nama kategori bawaan dalam bahasa aplikasi, dari kunci sistemnya. */
    private fun categorySeedName(systemKey: String): String =
        appContext.getString(categorySeedNameRes(systemKey))
}
