package ar.trainingwraps.misapps

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import java.io.File
import java.io.FileNotFoundException

/**
 * Entrega el APK de Mis apps a Quick Share (o a cualquier app con la que se
 * comparta), para pasarla a otro equipo sin bajarla con Chrome. Solo lectura.
 */
class ApkProvider : ContentProvider() {

    override fun onCreate(): Boolean = true

    private fun archivo(): File? {
        val f = File(context!!.cacheDir, "compartir/$NOMBRE")
        return if (f.isFile) f else null
    }

    override fun getType(uri: Uri): String = MIME

    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
        val f = archivo() ?: throw FileNotFoundException(uri.toString())
        return ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY)
    }

    override fun query(
        uri: Uri,
        projection: Array<String>?,
        selection: String?,
        selectionArgs: Array<String>?,
        sortOrder: String?
    ): Cursor? {
        val f = archivo() ?: return null
        val columnas = projection ?: arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE)
        val cursor = MatrixCursor(columnas)
        cursor.addRow(columnas.map {
            when (it) {
                OpenableColumns.DISPLAY_NAME -> f.name
                OpenableColumns.SIZE -> f.length()
                else -> null
            }
        })
        return cursor
    }

    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<String>?): Int = 0
    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<String>?): Int = 0

    companion object {
        const val AUTORIDAD = "ar.trainingwraps.misapps.apk"
        const val MIME = "application/vnd.android.package-archive"
        private const val NOMBRE = "mis-apps.apk"

        /** Copia el APK instalado de Mis apps a un lugar que se puede compartir. */
        fun preparar(context: Context): Uri {
            val dir = File(context.cacheDir, "compartir").apply { mkdirs() }
            val destino = File(dir, NOMBRE)
            File(context.applicationInfo.sourceDir).copyTo(destino, overwrite = true)
            return Uri.Builder().scheme("content").authority(AUTORIDAD).appendPath(NOMBRE).build()
        }
    }
}
