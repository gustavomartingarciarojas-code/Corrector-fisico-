package ar.trainingwraps.misapps

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import android.widget.Toast
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * Baja el APK directo de GitHub (sin pasar por Chrome) y lo instala con el
 * instalador de Android. También recibe el resultado de la instalación.
 */
class Instalador : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val estado = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
        val nombre = intent.getStringExtra(EXTRA_NOMBRE) ?: "La app"
        when (estado) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                // Android pide la confirmación ("¿Querés actualizar esta app?").
                val confirmar: Intent? = if (Build.VERSION.SDK_INT >= 33) {
                    intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(Intent.EXTRA_INTENT)
                }
                confirmar?.let {
                    it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    context.startActivity(it)
                }
            }
            PackageInstaller.STATUS_SUCCESS -> {
                Toast.makeText(context, "$nombre: instalada", Toast.LENGTH_LONG).show()
                alTerminar?.invoke()
            }
            PackageInstaller.STATUS_FAILURE_ABORTED -> {
                Toast.makeText(context, "$nombre: instalación cancelada", Toast.LENGTH_LONG).show()
                alTerminar?.invoke()
            }
            else -> {
                val msj = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE).orEmpty()
                Toast.makeText(context, "$nombre: no se pudo instalar. $msj", Toast.LENGTH_LONG).show()
                alTerminar?.invoke()
            }
        }
    }

    companion object {
        private const val EXTRA_NOMBRE = "nombre"

        /** La pantalla se anota acá para refrescarse cuando termina una instalación. */
        @Volatile var alTerminar: (() -> Unit)? = null

        /** Baja el APK a la memoria interna de la app. Corre fuera del hilo de la pantalla. */
        fun bajar(context: Context, app: AppPropia, progreso: (Int) -> Unit): File {
            val destino = File(context.cacheDir, app.paquete + ".apk")
            destino.delete()
            var url = app.apk
            var c: HttpURLConnection
            var saltos = 0
            while (true) {
                c = URL(url).openConnection() as HttpURLConnection
                c.instanceFollowRedirects = false
                c.connectTimeout = 20000
                c.readTimeout = 60000
                c.setRequestProperty("User-Agent", "MisApps")
                val codigo = c.responseCode
                if (codigo in 300..399 && saltos < 5) {
                    url = c.getHeaderField("Location") ?: break
                    c.disconnect()
                    saltos++
                    continue
                }
                if (codigo != 200) {
                    c.disconnect()
                    throw IllegalStateException("GitHub respondió $codigo")
                }
                break
            }
            val total = c.contentLengthLong
            try {
                c.inputStream.use { entrada ->
                    destino.outputStream().use { salida ->
                        val buf = ByteArray(64 * 1024)
                        var leidos = 0L
                        var ultimo = -1
                        while (true) {
                            val n = entrada.read(buf)
                            if (n < 0) break
                            salida.write(buf, 0, n)
                            leidos += n
                            if (total > 0) {
                                val pct = (leidos * 100 / total).toInt()
                                if (pct != ultimo) { ultimo = pct; progreso(pct) }
                            }
                        }
                    }
                }
            } finally {
                c.disconnect()
            }
            // Si la descarga quedó cortada, no se le pasa a Android un archivo roto.
            if (total > 0 && destino.length() != total) {
                destino.delete()
                throw IllegalStateException("la descarga quedó incompleta, probá de nuevo")
            }
            return destino
        }

        /** Le pasa el APK al instalador de Android. */
        fun instalar(context: Context, app: AppPropia, apk: File) {
            val instalador = context.packageManager.packageInstaller
            val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
            params.setAppPackageName(app.paquete)
            if (Build.VERSION.SDK_INT >= 31) {
                // Si "Mis apps" ya instaló esta app antes, Android puede actualizarla sin preguntar.
                params.setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
            }
            val id = instalador.createSession(params)
            instalador.openSession(id).use { sesion ->
                apk.inputStream().use { entrada ->
                    sesion.openWrite("apk", 0, apk.length()).use { salida ->
                        entrada.copyTo(salida)
                        sesion.fsync(salida)
                    }
                }
                val aviso = Intent(context, Instalador::class.java).putExtra(EXTRA_NOMBRE, app.nombre)
                var flags = PendingIntent.FLAG_UPDATE_CURRENT
                if (Build.VERSION.SDK_INT >= 31) flags = flags or PendingIntent.FLAG_MUTABLE
                val pi = PendingIntent.getBroadcast(context, id, aviso, flags)
                sesion.commit(pi.intentSender)
            }
        }
    }
}
