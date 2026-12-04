package com.sys4soft.deldia.models

data class BluetoothDeviceInfo(
    val name: String,
    val address: String,
    val isConnectedNow: Boolean,
    val isSavedPrinter: Boolean
)
