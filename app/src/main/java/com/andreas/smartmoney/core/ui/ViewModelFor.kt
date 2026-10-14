package com.andreas.smartmoney.core.ui

import androidx.compose.runtime.Composable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory

/**
 * ViewModel yang disimpan di pemilik tertentu. Untuk layar di dalam UnlockedScope, pemiliknya
 * adalah scope itu sendiri, sehingga ViewModel ikut mati saat aplikasi dikunci (dokumen 01 §4).
 */
@Composable
inline fun <reified VM : ViewModel> viewModelFor(
    owner: ViewModelStoreOwner? = null,
    key: String? = null,
    noinline create: () -> VM,
): VM {
    val resolved = owner ?: resolveDefaultOwner()
    return viewModel(
        viewModelStoreOwner = resolved,
        key = key,
        factory = viewModelFactory { initializer { create() } },
    )
}

@Composable
fun resolveDefaultOwner(): ViewModelStoreOwner =
    checkNotNull(LocalViewModelStoreOwner.current) { "Tidak ada ViewModelStoreOwner" }
