package com.sys4soft.deldia.models

import com.google.gson.Gson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppVersionTest {
    private val version = Gson().fromJson(
        """{"latestVersionCode": 7, "latestVersionName": "1.4.0", "minVersionCode": 6, "downloadUrl": ""}""",
        AppVersion::class.java
    )

    @Test
    fun leeLaRespuestaDelBackend() {
        assertEquals(7, version.latestVersionCode)
        assertEquals("1.4.0", version.latestVersionName)
        assertEquals(6, version.minVersionCode)
    }

    @Test
    fun menorQueLaMinimaEsObligatoria() = assertTrue(version.isUpdateRequired(5))

    @Test
    fun entreMinimaYUltimaEsOpcional() {
        assertFalse(version.isUpdateRequired(6))
        assertTrue(version.isUpdateAvailable(6))
    }

    @Test
    fun laUltimaNoAvisa() {
        assertFalse(version.isUpdateRequired(7))
        assertFalse(version.isUpdateAvailable(7))
    }

    @Test
    fun respuestaVaciaNoBloquea() {
        assertFalse(AppVersion().isUpdateRequired(1))
        assertFalse(AppVersion().isUpdateAvailable(1))
    }
}
