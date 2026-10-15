package com.andreas.smartmoney.core.ui.text

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.andreas.smartmoney.core.result.UserMessageException
import com.andreas.smartmoney.core.result.UserMsg

/**
 * Teks yang siap ditampilkan: ID string dari strings.xml beserta argumen opsional.
 * ViewModel menyimpan UiText (bukan String), sehingga teks tetap berasal dari resource.
 * Layar memanggil asString() untuk menerjemahkannya saat menggambar.
 */
sealed interface UiText {
    data class Res(@StringRes val id: Int, val args: List<Any> = emptyList()) : UiText
}

fun uiText(@StringRes id: Int, vararg args: Any): UiText = UiText.Res(id, args.toList())

@Composable
fun UiText.asString(): String = when (this) {
    is UiText.Res -> if (args.isEmpty()) stringResource(id) else stringResource(id, *args.toTypedArray())
}

/** Versi non-Composable, dipakai untuk snackbar yang dikirim dari coroutine atau LaunchedEffect. */
fun UiText.resolve(context: Context): String = when (this) {
    is UiText.Res -> if (args.isEmpty()) context.getString(id) else context.getString(id, *args.toTypedArray())
}

/** Dipetakan ke resource oleh MsgKey.resId(), yang dibangkitkan dari daftar kunci pesan. */
fun UserMsg.toUiText(): UiText = UiText.Res(key.resId(), args)

fun UserMessageException.toUiText(): UiText = msg.toUiText()
