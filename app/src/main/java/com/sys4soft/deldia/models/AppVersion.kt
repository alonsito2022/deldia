package com.sys4soft.deldia.models

class AppVersion {
    var latestVersionCode: Int = 0
    var latestVersionName: String = ""
    var minVersionCode: Int = 0
    var downloadUrl: String = ""

    /** La versión instalada ya no puede usarse. */
    fun isUpdateRequired(installedCode: Int) = installedCode < minVersionCode

    /** Hay una versión más nueva, pero la instalada todavía sirve. */
    fun isUpdateAvailable(installedCode: Int) = installedCode < latestVersionCode
}
