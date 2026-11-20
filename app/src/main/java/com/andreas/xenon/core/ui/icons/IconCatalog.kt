package com.andreas.xenon.core.ui.icons

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Checkroom
import androidx.compose.material.icons.rounded.ChildCare
import androidx.compose.material.icons.rounded.Commute
import androidx.compose.material.icons.rounded.DirectionsBus
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Flight
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LocalCafe
import androidx.compose.material.icons.rounded.LocalGasStation
import androidx.compose.material.icons.rounded.LocalHospital
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Pets
import androidx.compose.material.icons.rounded.Receipt
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material.icons.rounded.Store
import androidx.compose.material.icons.rounded.Subscriptions
import androidx.compose.material.icons.rounded.VolunteerActivism
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.Work
import androidx.compose.ui.graphics.vector.ImageVector
import com.andreas.xenon.domain.model.CategoryKind

/**
 * Katalog ikon bawaan aplikasi (ADR-010). Kunci hanya boleh DITAMBAH, tidak boleh diubah
 * atau dihapus, karena kunci tersimpan di database dan di berkas backup.
 */
object IconCatalog {
    private val icons: LinkedHashMap<String, ImageVector> = linkedMapOf(
        "food" to Icons.Rounded.Restaurant,
        "coffee" to Icons.Rounded.LocalCafe,
        "groceries" to Icons.Rounded.ShoppingCart,
        "transport" to Icons.Rounded.DirectionsBus,
        "car" to Icons.Rounded.DirectionsCar,
        "fuel" to Icons.Rounded.LocalGasStation,
        "shopping" to Icons.Rounded.Store,
        "clothes" to Icons.Rounded.Checkroom,
        "bills" to Icons.Rounded.Receipt,
        "electricity" to Icons.Rounded.Bolt,
        "water" to Icons.Rounded.WaterDrop,
        "internet" to Icons.Rounded.Wifi,
        "phone" to Icons.Rounded.Smartphone,
        "home" to Icons.Rounded.Home,
        "entertainment" to Icons.Rounded.Movie,
        "game" to Icons.Rounded.Subscriptions,
        "music" to Icons.Rounded.MusicNote,
        "health" to Icons.Rounded.LocalHospital,
        "fitness" to Icons.Rounded.FitnessCenter,
        "education" to Icons.Rounded.School,
        "book" to Icons.AutoMirrored.Rounded.MenuBook,
        "work" to Icons.Rounded.Work,
        "salary" to Icons.Rounded.Payments,
        "bonus" to Icons.AutoMirrored.Rounded.TrendingUp,
        "gift" to Icons.Rounded.CardGiftcard,
        "savings" to Icons.Rounded.Savings,
        "investment" to Icons.AutoMirrored.Rounded.TrendingUp,
        "travel" to Icons.Rounded.Flight,
        "pet" to Icons.Rounded.Pets,
        "baby" to Icons.Rounded.ChildCare,
        "family" to Icons.Rounded.Groups,
        "charity" to Icons.Rounded.VolunteerActivism,
        "insurance" to Icons.Rounded.Shield,
        "tax" to Icons.Rounded.AccountBalance,
        "repair" to Icons.Rounded.Build,
        "beauty" to Icons.Rounded.Spa,
        "commute" to Icons.Rounded.Commute,
        "wallet" to Icons.Rounded.AccountBalanceWallet,
        "favorite" to Icons.Rounded.Favorite,
        "other" to Icons.Rounded.Category,
    )

    val keys: List<String> = icons.keys.toList()

    /** Kunci tidak dikenal (mis. dari backup versi lebih baru) memakai ikon generik. */
    fun iconFor(key: String?): ImageVector = icons[key] ?: Icons.Rounded.Category
}

/** Palet warna kategori yang sudah lolos kontras (dokumen 06 §5). */
object CategoryPalette {
    val hexes: List<String> = listOf(
        "#C62828", "#EF6C00", "#F9A825", "#2E7D32", "#00838F", "#1565C0", "#6A1B9A", "#AD1457",
    )
    const val EXPENSE_RED = "#C62828"
    const val INCOME_GREEN = "#2E7D32"

    fun defaultColorFor(kind: CategoryKind): String =
        if (kind == CategoryKind.EXPENSE) EXPENSE_RED else INCOME_GREEN
}
