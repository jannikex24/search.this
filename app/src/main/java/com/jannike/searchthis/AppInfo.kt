package com.jannike.searchthis

import android.graphics.drawable.Drawable
import android.content.Intent

data class AppInfo(
    val packageName: String,
    val appName: String,
    val icon: Drawable,
    val launchIntent: Intent?,
    var isFavorite: Boolean = false
)