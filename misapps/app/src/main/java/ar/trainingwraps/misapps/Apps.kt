package ar.trainingwraps.misapps

import java.net.HttpURLConnection
import java.net.URL

/**
 * Las apps propias de Gustavo: dónde está cada APK y de dónde se lee
 * la última versión disponible.
 */
data class AppPropia(
    val nombre: String,
    val paquete: String,
    val apk: String,           // enlace directo al APK en Releases de GitHub
    val gradle: String?,       // build.gradle.kts en GitHub (versión escrita a mano)
    val corridas: String? = null // o API de GitHub Actions (versión = número de corrida)
)

private const val GH = "https://github.com/gustavomartingarciarojas-code"
private const val RAW = "https://raw.githubusercontent.com/gustavomartingarciarojas-code"
private const val API = "https://api.github.com/repos/gustavomartingarciarojas-code"

val APPS = listOf(
    AppPropia(
        "Corrector físico", "ar.trainingwraps.corrector",
        "$GH/Corrector-fisico-/releases/download/ultima/corrector-fisico.apk",
        "$RAW/Corrector-fisico-/main/app/build.gradle.kts"
    ),
    AppPropia(
        "Puente", "ar.trainingwraps.puente",
        "$GH/Puente-/releases/download/ultima/puente.apk",
        "$RAW/Puente-/main/app/build.gradle.kts"
    ),
    AppPropia(
        "0 Presupuesto Editor", "ar.gustavo.cerobudget",
        "$GH/O-presupuesto-editor/releases/download/ultima/0-Presupuesto-Editor.apk",
        null,
        "$API/O-presupuesto-editor/actions/runs?branch=main&status=success&per_page=1"
    ),
    AppPropia(
        "Todo a Imagenes", "ar.trainingwraps.imagenes",
        "$GH/Corrector-fisico-/releases/download/imagenes/todo-a-imagenes.apk",
        "$RAW/Corrector-fisico-/app-imagenes/imagenes/app/build.gradle.kts"
    ),
    AppPropia(
        "Amplificador", "ar.trainingwraps.amplificador",
        "$GH/Amplificador-/releases/download/ultima/amplificador.apk",
        "$RAW/Amplificador-/main/app/build.gradle.kts"
    ),
    AppPropia(
        "Mis apps", "ar.trainingwraps.misapps",
        "$GH/Corrector-fisico-/releases/download/misapps/mis-apps.apk",
        "$RAW/Corrector-fisico-/main/misapps/app/build.gradle.kts"
    )
)

data class Version(val codigo: Long, val nombre: String)

object Remoto {

    /** Lee la última versión publicada. Devuelve null si no hay conexión. */
    fun ultimaVersion(app: AppPropia): Version? = try {
        if (app.gradle != null) {
            val texto = leer(app.gradle)
            val codigo = Regex("""versionCode\s*=\s*(\d+)""").find(texto)!!.groupValues[1].toLong()
            val nombre = Regex("""versionName\s*=\s*"([^"]+)"""").find(texto)?.groupValues?.get(1) ?: "$codigo"
            Version(codigo, nombre)
        } else {
            // El editor numera sus versiones con el número de corrida de GitHub Actions.
            val texto = leer(app.corridas!!)
            val n = Regex(""""run_number"\s*:\s*(\d+)""").find(texto)!!.groupValues[1].toLong()
            Version(n, "0.4.$n")
        }
    } catch (_: Exception) {
        null
    }

    fun leer(url: String): String {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 15000
        c.readTimeout = 15000
        c.setRequestProperty("User-Agent", "MisApps")
        c.setRequestProperty("Cache-Control", "no-cache")
        return try {
            c.inputStream.bufferedReader().readText()
        } finally {
            c.disconnect()
        }
    }
}
