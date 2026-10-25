package com.andreas.smartmoney.feature.about

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.andreas.smartmoney.domain.model.ReleaseInfo
import com.andreas.smartmoney.domain.repository.UpdateRepository
import com.andreas.smartmoney.domain.usecase.UpdateRules
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.IOException

/** Keadaan pengecekan pembaruan yang ditampilkan di layar Tentang. */
sealed interface UpdateUi {
    data object Idle : UpdateUi
    data object Checking : UpdateUi
    data object UpToDate : UpdateUi
    data object Failed : UpdateUi
    data class Available(val release: ReleaseInfo) : UpdateUi
}

/** Mengecek rilis terbaru hanya saat pengguna menekan tombol, tidak otomatis saat aplikasi dibuka. */
class UpdateViewModel(
    private val updates: UpdateRepository,
    private val installedVersion: String,
) : ViewModel() {
    private val _ui = MutableStateFlow<UpdateUi>(UpdateUi.Idle)
    val ui: StateFlow<UpdateUi> = _ui.asStateFlow()

    fun check() {
        if (_ui.value == UpdateUi.Checking) return
        _ui.value = UpdateUi.Checking
        viewModelScope.launch {
            _ui.value = try {
                val release = updates.latestRelease()
                if (UpdateRules.isNewer(release.version, installedVersion)) {
                    UpdateUi.Available(release)
                } else {
                    UpdateUi.UpToDate
                }
            } catch (e: IOException) {
                UpdateUi.Failed
            }
        }
    }
}
