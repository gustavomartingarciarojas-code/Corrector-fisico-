package ar.trainingwraps.corrector

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.widget.Toast

/**
 * v1.13 — "Agregar al diccionario" en el menú de texto seleccionado de
 * cualquier app (como el botón derecho en la PC). Guarda la palabra en
 * "Mis palabras" y se cierra sola; no muestra ninguna pantalla.
 */
class AgregarPalabraActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val texto = intent?.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT)?.toString().orEmpty()
        // Saca signos pegados a los bordes ("apk," → "apk").
        val palabra = texto.trim().trim { !it.isLetterOrDigit() }
        val aviso = when {
            palabra.isEmpty() -> "No hay ninguna palabra seleccionada"
            palabra.any { it.isWhitespace() } -> "Seleccioná una sola palabra"
            PalabrasPropias.agregar(this, palabra) -> "\"${palabra.lowercase()}\" agregada al diccionario"
            else -> "\"${palabra.lowercase()}\" ya estaba en el diccionario"
        }
        Toast.makeText(this, aviso, Toast.LENGTH_SHORT).show()
        finish()
    }
}
