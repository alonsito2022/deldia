package com.sys4soft.deldia.utils

import android.widget.TextView
import androidx.core.content.ContextCompat
import com.sys4soft.deldia.R

fun TextView.applyStockBadgeColor(stock: Double) {
    val colorRes = when {
        stock <= 0 -> R.color.danger
        stock <= 5 -> R.color.warning
        else -> R.color.success
    }
    backgroundTintList = ContextCompat.getColorStateList(context, colorRes)
}
