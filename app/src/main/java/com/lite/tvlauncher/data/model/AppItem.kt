package com.lite.tvlauncher.data.model

import android.graphics.drawable.Drawable

data class AppItem(
    val packageName: String,
    val label: String,
    val category: String = "Aplikasi",
    val icon: Drawable? = null,
    val banner: Drawable? = null,
    val isFavorite: Boolean = false,
    val isHidden: Boolean = false,
    val isLeanback: Boolean = true
)
