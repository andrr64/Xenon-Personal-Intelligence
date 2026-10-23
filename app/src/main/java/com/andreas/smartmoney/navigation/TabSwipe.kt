package com.andreas.smartmoney.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute

/**
 * Geser horizontal di layar tab untuk pindah ke tab sebelah kiri atau kanan, seperti di Instagram. Geseran harus lebih
 * panjang dari [thresholdPx]. Geseran vertikal tetap milik daftar yang sedang di-scroll. [onSwitch] menerima indeks tab
 * tujuan.
 */
internal fun Modifier.tabSwipe(index: Int, thresholdPx: Float, onSwitch: (Int) -> Unit): Modifier =
    pointerInput(index) {
        var total = 0f
        detectHorizontalDragGestures(
            onDragStart = { total = 0f },
            onDragCancel = { total = 0f },
            onDragEnd = {
                when {
                    total <= -thresholdPx && index < tabs.lastIndex -> onSwitch(index + 1)
                    total >= thresholdPx && index > 0 -> onSwitch(index - 1)
                }
            },
            onHorizontalDrag = { change, dragAmount ->
                change.consume()
                total += dragAmount
            },
        )
    }

/** Indeks tab untuk [destination], atau -1 bila bukan tab. */
private fun tabIndexOf(destination: NavDestination?): Int =
    tabs.indexOfFirst { destination?.hasRoute(it.route::class) == true }

/** 1 bila berpindah ke tab kanan, -1 ke tab kiri, 0 bila bukan perpindahan antar tab. */
private fun tabDirection(from: NavDestination?, to: NavDestination?): Int {
    val a = tabIndexOf(from)
    val b = tabIndexOf(to)
    return when {
        a < 0 || b < 0 || a == b -> 0
        b > a -> 1
        else -> -1
    }
}

/** Layar baru masuk dari sisi yang sesuai bila berpindah tab. Selain itu cukup memudar. */
internal fun AnimatedContentTransitionScope<NavBackStackEntry>.tabEnter(): EnterTransition {
    val direction = tabDirection(initialState.destination, targetState.destination)
    return if (direction == 0) {
        fadeIn(tween(120))
    } else {
        slideInHorizontally(tween(220)) { fullWidth -> fullWidth * direction } + fadeIn(tween(220))
    }
}

/** Layar lama keluar ke sisi berlawanan bila berpindah tab. */
internal fun AnimatedContentTransitionScope<NavBackStackEntry>.tabExit(): ExitTransition {
    val direction = tabDirection(initialState.destination, targetState.destination)
    return if (direction == 0) {
        fadeOut(tween(80))
    } else {
        slideOutHorizontally(tween(220)) { fullWidth -> -fullWidth * direction } + fadeOut(tween(160))
    }
}
