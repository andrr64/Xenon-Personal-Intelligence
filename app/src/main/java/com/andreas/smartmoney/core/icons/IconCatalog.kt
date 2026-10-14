package com.andreas.smartmoney.core.icons

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Checkroom
import androidx.compose.material.icons.filled.ChildCare
import androidx.compose.material.icons.filled.Commute
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Flight
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LocalCafe
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material.icons.filled.Spa
import androidx.compose.material.icons.filled.Store
import androidx.compose.material.icons.filled.Subscriptions
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.VolunteerActivism
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.Work
import androidx.compose.ui.graphics.vector.ImageVector

/**
 * Katalog ikon bawaan aplikasi (ADR-010). Kunci hanya boleh DITAMBAH, tidak boleh diubah
 * atau dihapus, karena kunci tersimpan di database dan di berkas backup.
 */
object IconCatalog {
    private val icons: LinkedHashMap<String, ImageVector> = linkedMapOf(
        "food" to Icons.Filled.Restaurant,
        "coffee" to Icons.Filled.LocalCafe,
        "groceries" to Icons.Filled.ShoppingCart,
        "transport" to Icons.Filled.DirectionsBus,
        "car" to Icons.Filled.DirectionsCar,
        "fuel" to Icons.Filled.LocalGasStation,
        "shopping" to Icons.Filled.Store,
        "clothes" to Icons.Filled.Checkroom,
        "bills" to Icons.Filled.Receipt,
        "electricity" to Icons.Filled.Bolt,
        "water" to Icons.Filled.WaterDrop,
        "internet" to Icons.Filled.Wifi,
        "phone" to Icons.Filled.Smartphone,
        "home" to Icons.Filled.Home,
        "entertainment" to Icons.Filled.Movie,
        "game" to Icons.Filled.Subscriptions,
        "music" to Icons.Filled.MusicNote,
        "health" to Icons.Filled.LocalHospital,
        "fitness" to Icons.Filled.FitnessCenter,
        "education" to Icons.Filled.School,
        "book" to Icons.Filled.MenuBook,
        "work" to Icons.Filled.Work,
        "salary" to Icons.Filled.Payments,
        "bonus" to Icons.Filled.TrendingUp,
        "gift" to Icons.Filled.CardGiftcard,
        "savings" to Icons.Filled.Savings,
        "investment" to Icons.Filled.TrendingUp,
        "travel" to Icons.Filled.Flight,
        "pet" to Icons.Filled.Pets,
        "baby" to Icons.Filled.ChildCare,
        "family" to Icons.Filled.Groups,
        "charity" to Icons.Filled.VolunteerActivism,
        "insurance" to Icons.Filled.Shield,
        "tax" to Icons.Filled.AccountBalance,
        "repair" to Icons.Filled.Build,
        "beauty" to Icons.Filled.Spa,
        "commute" to Icons.Filled.Commute,
        "wallet" to Icons.Filled.AccountBalanceWallet,
        "favorite" to Icons.Filled.Favorite,
        "other" to Icons.Filled.Category,
    )

    val keys: List<String> = icons.keys.toList()

    /** Kunci tidak dikenal (mis. dari backup versi lebih baru) memakai ikon generik. */
    fun iconFor(key: String?): ImageVector = icons[key] ?: Icons.Filled.Category
}

/** Palet warna kategori yang sudah lolos kontras (dokumen 06 §5). */
object CategoryPalette {
    val hexes: List<String> = listOf(
        "#C62828", "#EF6C00", "#F9A825", "#2E7D32", "#00838F", "#1565C0", "#6A1B9A", "#AD1457",
    )
}
