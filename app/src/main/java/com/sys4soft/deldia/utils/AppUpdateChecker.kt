package com.sys4soft.deldia.utils

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.util.Log
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.sys4soft.deldia.BuildConfig
import com.sys4soft.deldia.models.AppVersion
import com.sys4soft.deldia.retrofit.UserApiService
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response

/**
 * Compara la versión instalada con la que publica el backend.
 * Si es obligatoria, el aviso no se puede cerrar; si es opcional, se muestra una vez por apertura.
 * Si la consulta falla, no bloquea: sin señal se tiene que poder seguir trabajando.
 */
class AppUpdateChecker(private val activity: AppCompatActivity) {
    private var dialog: AlertDialog? = null

    companion object {
        private var optionalNoticeShown = false
    }

    fun check() {
        if (activity.isFinishing || dialog?.isShowing == true) return

        UserApiService.create(activity.applicationContext).getAppVersion()
            .enqueue(object : Callback<AppVersion> {
                override fun onResponse(call: Call<AppVersion>, response: Response<AppVersion>) {
                    if (response.isSuccessful) response.body()?.let { showNotice(it) }
                }

                override fun onFailure(call: Call<AppVersion>, t: Throwable) {
                    Log.w("APP", "No se pudo consultar la versión: ${t.message}")
                }
            })
    }

    /** Se llama en onDestroy para no dejar el aviso abierto sobre una pantalla cerrada. */
    fun dismiss() {
        dialog?.dismiss()
        dialog = null
    }

    private fun showNotice(version: AppVersion) {
        if (activity.isFinishing || activity.isDestroyed || dialog?.isShowing == true) return

        val required = version.isUpdateRequired(BuildConfig.VERSION_CODE)
        if (!required) {
            if (optionalNoticeShown || !version.isUpdateAvailable(BuildConfig.VERSION_CODE)) return
            optionalNoticeShown = true
        }

        val hasUrl = version.downloadUrl.isNotEmpty()
        val message = StringBuilder()
            .append("Tienes la versión ${BuildConfig.VERSION_NAME} y ya está disponible la ${version.latestVersionName}.")
        if (required) message.append("\n\nDebes actualizar para seguir usando la aplicación.")
        if (!hasUrl) message.append("\n\nSolicita el instalador al administrador.")

        val builder = AlertDialog.Builder(activity)
            .setTitle(if (required) "Actualización obligatoria" else "Nueva versión disponible")
            .setMessage(message)
            .setCancelable(!required)

        if (hasUrl) builder.setPositiveButton("Actualizar", null)
        if (required) {
            builder.setNegativeButton("Salir") { _, _ -> activity.finishAffinity() }
        } else {
            builder.setNegativeButton("Más tarde", null)
        }

        val notice = builder.create()
        dialog = notice
        notice.show()
        // Se asigna después de show() para que el aviso obligatorio siga abierto al volver de la descarga.
        notice.getButton(AlertDialog.BUTTON_POSITIVE)?.setOnClickListener {
            openDownload(version.downloadUrl)
            if (!required) notice.dismiss()
        }
    }

    private fun openDownload(url: String) {
        try {
            activity.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(activity, "No se pudo abrir el enlace de descarga", Toast.LENGTH_LONG).show()
        }
    }
}
