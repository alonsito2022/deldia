package com.sys4soft.deldia.utils

import android.graphics.Rect
import android.view.View
import android.view.ViewTreeObserver

// Heurística estándar de Android: si el frame visible de la ventana se reduce más de un 15%
// respecto a la altura total, se asume que el teclado está visible (no hay una API directa
// confiable para minSdk bajo sin usar WindowInsets con API 30+).
fun View.addKeyboardVisibilityListener(onVisibilityChanged: (isVisible: Boolean) -> Unit): ViewTreeObserver.OnGlobalLayoutListener {
    var wasVisible = false
    val listener = ViewTreeObserver.OnGlobalLayoutListener {
        val visibleFrame = Rect()
        getWindowVisibleDisplayFrame(visibleFrame)
        val screenHeight = rootView.height
        if (screenHeight > 0) {
            val keyboardHeight = screenHeight - visibleFrame.bottom
            val isVisible = keyboardHeight > screenHeight * 0.15
            if (isVisible != wasVisible) {
                wasVisible = isVisible
                onVisibilityChanged(isVisible)
            }
        }
    }
    viewTreeObserver.addOnGlobalLayoutListener(listener)
    return listener
}
