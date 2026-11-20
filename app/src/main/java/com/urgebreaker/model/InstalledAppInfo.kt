package com.urgebreaker.model

import android.graphics.Bitmap
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap

data class InstalledAppInfo(
    val packageName: String,
    val appName: String,
    val category: AppCategory,
    val iconBitmap: ImageBitmap?,
    val isProtected: Boolean = false,
    val isSystemApp: Boolean = false
)
