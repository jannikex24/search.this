package com.jannike.searchthis

import android.graphics.drawable.Drawable

data class AppInfo(
    val packageName: String,
    val appName: String,
    val icon: Drawable,
    var isFavorite: Boolean = false
)
