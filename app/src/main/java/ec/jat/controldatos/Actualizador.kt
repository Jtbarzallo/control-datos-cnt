package ec.jat.controldatos

import android.app.Activity
import android.app.AlertDialog
import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.widget.Toast
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/** ⬇ Busca en GitHub la última versión de Control de Datos y la instala encima. Muestra cuánto va la descarga y avisa si algo falla. */
object Actualizador {
    private const val REPO = "Jtbarzallo/control-datos-cnt"
    private const val APK = "ControlDatosCNT.apk"
    private const val NOMBRE = "Control de Datos"
    private val main = Handler(Looper.getMainLooper())
    private var ocupado = false

    fun version(c: Context): String = try { c.packageManager.getPackageInfo(c.packageName, 0).versionName ?: "?" } catch (e: Exception) { "?" }
    private fun numero(v: String) = v.substringAfterLast('.').toLongOrNull() ?: -1L

    fun buscar(a: Activity) {
        if (ocupado) { Toast.makeText(a, "Ya se está buscando o descargando.", Toast.LENGTH_SHORT).show(); return }
        ocupado = true
        Toast.makeText(a, "Buscando versión nueva…", Toast.LENGTH_SHORT).show()
        Thread {
            var nueva = ""; var url: String? = null; var megas = 0L; var falla = false
            try {
                val c = URL("https://api.github.com/repos/$REPO/releases/latest").openConnection() as HttpURLConnection
                c.connectTimeout = 10000; c.readTimeout = 10000
                val j = JSONObject(c.inputStream.bufferedReader().use { it.readText() })
                nueva = j.getString("tag_name").removePrefix("v")
                val l = j.getJSONArray("assets")
                for (i in 0 until l.length()) { val x = l.getJSONObject(i); if (x.getString("name") == APK) { url = x.getString("browser_download_url"); megas = (x.getLong("size") + 524288) / 1048576 } }
            } catch (e: Exception) { falla = true }
            main.post {
                ocupado = false
                if (a.isFinishing) return@post
                val u = url
                when {
                    falla -> aviso(a, "No se pudo buscar", "Revisa el internet y vuelve a intentar.")
                    u == null || numero(nueva) <= numero(version(a)) -> aviso(a, "✅ Ya tienes la última versión", "Versión ${version(a)}")
                    else -> AlertDialog.Builder(a).setTitle("Hay una versión nueva")
                        .setMessage("Tienes la ${version(a)}.\nLa nueva es la $nueva y pesa ${maxOf(1L, megas)} MB.\n\nSe instala encima: no se borra nada de lo que tienes.")
                        .setPositiveButton("Actualizar") { _, _ -> bajar(a, u, nueva) }.setNegativeButton("Ahora no", null).show()
                }
            }
        }.start()
    }

    private fun aviso(a: Activity, t: String, m: String) { if (!a.isFinishing) AlertDialog.Builder(a).setTitle(t).setMessage(m).setPositiveButton("Entendido", null).show() }

    private fun bajar(a: Activity, url: String, v: String) {
        if (Build.VERSION.SDK_INT >= 26 && !a.packageManager.canRequestPackageInstalls()) {
            AlertDialog.Builder(a).setTitle("Un permiso, una sola vez")
                .setMessage("1. Toca «Abrir ajuste».\n2. Prende «Permitir de esta fuente».\n3. Regresa con la flecha de atrás y toca otra vez «Buscar actualización».")
                .setPositiveButton("Abrir ajuste") { _, _ -> try { a.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${a.packageName}"))) } catch (e: Exception) { aviso(a, "No se pudo abrir", "Entra a Ajustes, Aplicaciones, $NOMBRE, y permite instalar aplicaciones.") } }
                .setNegativeButton("Ahora no", null).show()
            return
        }
        try {
            val dm = a.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
            File(a.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), APK).delete()
            val id = dm.enqueue(DownloadManager.Request(Uri.parse(url)).setTitle("$NOMBRE $v").setMimeType("application/vnd.android.package-archive")
                .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                .setDestinationInExternalFilesDir(a, Environment.DIRECTORY_DOWNLOADS, APK))
            ocupado = true
            val d = AlertDialog.Builder(a).setTitle("Descargando la $v").setMessage("Empezando…\n\nDeja esta pantalla abierta.").setCancelable(false)
                .setNegativeButton("Cancelar") { _, _ -> ocupado = false; dm.remove(id) }.show()
            vigilar(a, dm, id, d)
        } catch (e: Exception) { ocupado = false; aviso(a, "No se pudo descargar", e.message ?: "Vuelve a intentar.") }
    }

    private fun vigilar(a: Activity, dm: DownloadManager, id: Long, d: AlertDialog) {
        if (!ocupado) return                       // la canceló
        var estado = -1; var va = 0L; var total = 0L
        try {
            dm.query(DownloadManager.Query().setFilterById(id))?.use { c -> if (c.moveToFirst()) {
                estado = c.getInt(c.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))
                va = c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR)); total = c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES)) } }
        } catch (e: Exception) {}
        val viva = !a.isFinishing && !a.isDestroyed
        when (estado) {
            DownloadManager.STATUS_SUCCESSFUL -> {
                ocupado = false; if (viva) d.dismiss()
                try {
                    a.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(dm.getUriForDownloadedFile(id), "application/vnd.android.package-archive")
                        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK))
                } catch (e: Exception) { aviso(a, "Ya se descargó", "Ábrela desde las notificaciones para instalarla.") }
            }
            DownloadManager.STATUS_FAILED, -1 -> { ocupado = false; if (viva) d.dismiss(); aviso(a, "La descarga falló", "Revisa el internet y el espacio del celular, y vuelve a intentar.") }
            else -> {
                if (viva) d.setMessage((if (estado == DownloadManager.STATUS_PAUSED) "Esperando internet…" else if (total > 0) "Va en ${va * 100 / total}%" else "Empezando…") + "\n\nDeja esta pantalla abierta.")
                main.postDelayed({ vigilar(a, dm, id, d) }, 700)
            }
        }
    }
}
