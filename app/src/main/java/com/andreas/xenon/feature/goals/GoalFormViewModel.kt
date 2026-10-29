package com.andreas.xenon.feature.goals

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.andreas.xenon.core.money.Money
import com.andreas.xenon.core.money.MoneyInput
import com.andreas.xenon.core.result.MsgKey
import com.andreas.xenon.core.result.UserMessageException
import com.andreas.xenon.core.result.userMsg
import com.andreas.xenon.core.time.AppClock
import com.andreas.xenon.core.time.Periods
import com.andreas.xenon.core.ui.text.UiText
import com.andreas.xenon.core.ui.text.toUiText
import com.andreas.xenon.domain.model.GoalDraft
import com.andreas.xenon.domain.model.GoalPhotoChange
import com.andreas.xenon.domain.model.GoalPriority
import com.andreas.xenon.domain.model.GoalTarget
import com.andreas.xenon.domain.repository.GoalRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth

/** Jenis target waktu yang dipilih di form. Tanggal atau bulan baru dipakai bila jenisnya sesuai. */
enum class GoalTargetKind { NONE, MONTH, DAY }

data class GoalFormUi(
    val loaded: Boolean = false,
    val editId: Long? = null,
    val title: String = "",
    val description: String = "",
    val priceDigits: String = "",
    val priority: GoalPriority = GoalPriority.SECONDARY,
    val targetKind: GoalTargetKind = GoalTargetKind.NONE,
    val targetMonth: YearMonth,
    val targetDate: LocalDate,
    /** Foto yang tampil sekarang: foto lama, atau foto baru yang sudah dipilih. Null berarti tanpa foto. */
    val photo: ByteArray? = null,
    /** Pengguna sudah mengganti atau menghapus foto, jadi saat disimpan foto ikut diubah. */
    val photoChanged: Boolean = false,
    val busy: Boolean = false,
    val error: UiText? = null,
    val saved: Boolean = false,
    val deleted: Boolean = false,
    val confirmDelete: Boolean = false,
) {
    val isEdit: Boolean get() = editId != null
}

class GoalFormViewModel(
    private val goals: GoalRepository,
    clock: AppClock,
    private val goalId: Long?,
) : ViewModel() {
    private val today = clock.today()

    /** Rentang bulan target yang bisa dipilih: dari bulan ini sampai beberapa tahun ke depan. */
    val firstMonth: YearMonth = YearMonth.from(today)
    val lastMonth: YearMonth = firstMonth.plusMonths(Periods.PICKER_HORIZON_MONTHS)

    private val state = MutableStateFlow(
        GoalFormUi(editId = goalId, targetMonth = firstMonth, targetDate = today),
    )
    val ui: StateFlow<GoalFormUi> = state.asStateFlow()

    init {
        if (goalId == null) {
            state.update { it.copy(loaded = true) }
        } else {
            viewModelScope.launch {
                val existing = goals.get(goalId)
                if (existing == null) {
                    state.update { it.copy(error = userMsg(MsgKey.GOAL_NOT_FOUND).toUiText()) }
                } else {
                    val photo = if (existing.hasPhoto) goals.photo(goalId) else null
                    state.update {
                        it.copy(
                            loaded = true,
                            title = existing.title,
                            description = existing.description,
                            priceDigits = existing.price.minor.toString(),
                            priority = existing.priority,
                            targetKind = existing.target.kind(),
                            targetMonth = (existing.target as? GoalTarget.Month)?.month ?: it.targetMonth,
                            targetDate = (existing.target as? GoalTarget.Day)?.date ?: it.targetDate,
                            photo = photo,
                        )
                    }
                }
            }
        }
    }

    fun onTitle(value: String) = state.update { it.copy(title = value) }
    fun onDescription(value: String) = state.update { it.copy(description = value) }
    fun onPrice(digits: String) = state.update { it.copy(priceDigits = digits) }
    fun onPriority(value: GoalPriority) = state.update { it.copy(priority = value) }
    fun onTargetKind(value: GoalTargetKind) = state.update { it.copy(targetKind = value) }
    fun onTargetMonth(month: YearMonth) = state.update { it.copy(targetMonth = month) }
    fun onTargetDate(date: LocalDate) = state.update { it.copy(targetDate = date) }
    fun askDelete(value: Boolean) = state.update { it.copy(confirmDelete = value) }

    /** [jpeg] null berarti foto tidak bisa dibaca. Foto lama tetap dipakai dan pesan galat ditampilkan. */
    fun onPhotoPicked(jpeg: ByteArray?) {
        if (jpeg == null) {
            state.update { it.copy(error = userMsg(MsgKey.GOAL_PHOTO_INVALID).toUiText()) }
        } else {
            state.update { it.copy(photo = jpeg, photoChanged = true, error = null) }
        }
    }

    fun onPhotoRemoved() = state.update { it.copy(photo = null, photoChanged = true) }

    fun save() {
        val form = state.value
        if (form.busy || form.saved) return
        viewModelScope.launch {
            state.update { it.copy(busy = true, error = null) }
            try {
                goals.save(id = form.editId, draft = form.toDraft())
                state.update { it.copy(saved = true) }
            } catch (e: UserMessageException) {
                state.update { it.copy(error = e.toUiText()) }
            } finally {
                state.update { it.copy(busy = false) }
            }
        }
    }

    fun delete() {
        val form = state.value
        val id = form.editId ?: return
        if (form.busy || form.deleted) return
        viewModelScope.launch {
            state.update { it.copy(busy = true, confirmDelete = false) }
            try {
                goals.delete(id)
                state.update { it.copy(deleted = true) }
            } catch (e: UserMessageException) {
                state.update { it.copy(error = e.toUiText()) }
            } finally {
                state.update { it.copy(busy = false) }
            }
        }
    }

    private fun GoalFormUi.toDraft(): GoalDraft = GoalDraft(
        title = title,
        description = description,
        price = MoneyInput.parse(priceDigits) ?: Money.ZERO,
        priority = priority,
        target = when (targetKind) {
            GoalTargetKind.NONE -> GoalTarget.None
            GoalTargetKind.MONTH -> GoalTarget.Month(targetMonth)
            GoalTargetKind.DAY -> GoalTarget.Day(targetDate)
        },
        photo = when {
            !photoChanged -> GoalPhotoChange.Keep
            photo == null -> GoalPhotoChange.Remove
            else -> GoalPhotoChange.Replace(photo)
        },
    )

    private fun GoalTarget.kind(): GoalTargetKind = when (this) {
        GoalTarget.None -> GoalTargetKind.NONE
        is GoalTarget.Month -> GoalTargetKind.MONTH
        is GoalTarget.Day -> GoalTargetKind.DAY
    }
}
