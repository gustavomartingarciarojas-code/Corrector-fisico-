package ar.trainingwraps.misapps

import android.app.Activity
import android.content.ClipData
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.verify.domain.DomainVerificationManager
import android.content.pm.verify.domain.DomainVerificationUserState
import android.os.Build
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.WindowInsets
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

/**
 * Lista de las apps propias: versión instalada, versión disponible en GitHub
 * y un botón para actualizar sin pasar por Chrome.
 */
class MainActivity : Activity() {

    private lateinit var lista: LinearLayout
    private lateinit var aviso: TextView
    private lateinit var avisoEnlaces: TextView
    private lateinit var botonEnlaces: Button
    private val remotas = mutableMapOf<String, Version?>()
    private val progreso = mutableMapOf<String, String>()
    private var ocupado = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.BLACK
        window.navigationBarColor = Color.BLACK
        window.decorView.setBackgroundColor(FONDO)

        val columna = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 48, 48, 48)
        }
        columna.addView(TextView(this).apply {
            text = "Mis apps"
            textSize = 26f
            setTextColor(TEXTO)
        })
        val version = try { packageManager.getPackageInfo(packageName, 0).versionName } catch (_: Exception) { "?" }
        columna.addView(TextView(this).apply {
            text = "Versión $version · Actualiza tus apps sin pasar por Chrome."
            textSize = 15f
            setTextColor(TEXTO_SUAVE)
            setPadding(0, 4, 0, 24)
        })
        columna.addView(TextView(this).apply {
            text = """
                Cómo se lee cada app:
                • Instalada: la versión que tenés en este equipo.
                • Disponible: la última versión publicada en GitHub.
                • Verde "Al día": las dos son iguales, no hay nada nuevo.
                • Naranja "HAY VERSIÓN NUEVA": tocá ACTUALIZAR y se baja e instala sola, sin Chrome.

                Los botones:
                • ACTUALIZAR: aparece solo cuando hay una versión nueva.
                • REINSTALAR: ya tenés la última; la vuelve a instalar igual.
                • INSTALAR: la app no está en este equipo.
            """.trimIndent()
            textSize = 15f
            setTextColor(TEXTO_SUAVE)
            setPadding(0, 0, 0, 24)
        })
        aviso = TextView(this).apply {
            textSize = 16f
            setTextColor(Color.WHITE)
            setPadding(32, 24, 32, 24)
        }
        columna.addView(aviso)
        avisoEnlaces = TextView(this).apply {
            textSize = 16f
            setTextColor(Color.WHITE)
            setPadding(32, 24, 32, 24)
        }
        columna.addView(avisoEnlaces, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = 16 })
        botonEnlaces = Button(this).apply {
            text = "Activar: enlaces de mis apps se abren en Mis apps"
            setOnClickListener { abrirAjusteEnlaces() }
        }
        columna.addView(botonEnlaces)
        columna.addView(Button(this).apply {
            text = "Buscar versiones nuevas"
            setOnClickListener { buscar() }
        })
        lista = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        columna.addView(lista)

        columna.addView(TextView(this).apply {
            text = "Pasar Mis apps a otro equipo (por ejemplo, al celular) sin Chrome: tocá el botón, elegí Quick Share y el equipo. En el otro equipo aceptá el archivo, abrilo y tocá Instalar."
            textSize = 15f
            setTextColor(TEXTO_SUAVE)
            setPadding(0, 48, 0, 12)
        })
        columna.addView(Button(this).apply {
            text = "Pasar Mis apps al celular (Quick Share)"
            setOnClickListener { pasarAlCelular() }
        })

        val raiz = ScrollView(this).apply {
            setBackgroundColor(FONDO)
            clipToPadding = false
            addView(columna)
            setOnApplyWindowInsetsListener { v, insets ->
                val b = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
                v.setPadding(b.left, b.top, b.right, b.bottom)
                insets
            }
        }
        setContentView(raiz)
        Instalador.alTerminar = { runOnUiThread { ocupado = false; progreso.clear(); dibujar() } }
        buscar()
        atenderEnlace(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        atenderEnlace(intent)
    }

    /** Si se abrió desde un enlace de descarga, instala esa app directo. */
    private fun atenderEnlace(intent: Intent?) {
        val url = intent?.data?.toString() ?: return
        intent.data = null
        val app = APPS.firstOrNull { it.apk.equals(url, ignoreCase = true) }
            ?: APPS.firstOrNull { url.lowercase().endsWith("/" + it.apk.substringAfterLast('/').lowercase()) }
        if (app == null) {
            android.widget.Toast.makeText(this, "Ese enlace no es de ninguna de tus apps", android.widget.Toast.LENGTH_LONG).show()
            return
        }
        if (ocupado) return
        actualizar(app)
    }

    /** true si Android ya abre los enlaces de github.com con Mis apps. */
    private fun enlacesActivados(): Boolean {
        if (Build.VERSION.SDK_INT < 31) return true
        return try {
            val dvm = getSystemService(DomainVerificationManager::class.java)
            val estado = dvm.getDomainVerificationUserState(packageName) ?: return false
            estado.hostToStateMap["github.com"] == DomainVerificationUserState.DOMAIN_STATE_SELECTED
        } catch (_: Exception) {
            false
        }
    }

    private fun abrirAjusteEnlaces() {
        try {
            startActivity(Intent(Settings.ACTION_APP_OPEN_BY_DEFAULT_SETTINGS, Uri.parse("package:$packageName")))
        } catch (_: Exception) {
            startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
        }
    }

    private fun refrescarEnlaces() {
        if (enlacesActivados()) {
            avisoEnlaces.text = "✓ Los enlaces de descarga de tus apps se abren en Mis apps, no en Chrome."
            avisoEnlaces.setBackgroundColor(0xFF1B5E20.toInt())
            botonEnlaces.visibility = View.GONE
        } else {
            avisoEnlaces.text = "⚠ Falta un ajuste (una sola vez) para que los enlaces de tus apps abran Mis apps y no Chrome: tocá el botón de abajo. En la pantalla de Android que se abre, activá la opción de abrir enlaces y agregá github.com. Volvé con la flecha atrás: este cartel se pone verde."
            avisoEnlaces.setBackgroundColor(0xFF8A4B00.toInt())
            botonEnlaces.visibility = View.VISIBLE
        }
    }

    override fun onResume() {
        super.onResume()
        refrescarAviso()
        refrescarEnlaces()
        if (::lista.isInitialized) dibujar()
    }

    override fun onDestroy() {
        Instalador.alTerminar = null
        super.onDestroy()
    }

    private fun refrescarAviso() {
        if (packageManager.canRequestPackageInstalls()) {
            aviso.visibility = View.GONE
        } else {
            aviso.visibility = View.VISIBLE
            aviso.text = "⚠ Falta un permiso (se da una sola vez): tocá cualquier botón de abajo (por ejemplo REINSTALAR en Corrector físico). Se abre la pantalla de Android: activá \"Permitir desde esta fuente\", volvé con la flecha atrás y tocá el botón otra vez."
            aviso.setBackgroundColor(0xFF8A4B00.toInt())
        }
    }

    private fun buscar() {
        if (ocupado) return
        remotas.clear()
        progreso.clear()
        dibujar()
        Thread {
            for (app in APPS) {
                val v = Remoto.ultimaVersion(app)
                runOnUiThread { remotas[app.paquete] = v; dibujar() }
            }
        }.start()
    }

    private fun instalada(paquete: String): Version? = try {
        val info = packageManager.getPackageInfo(paquete, 0)
        Version(info.longVersionCode, info.versionName ?: "?")
    } catch (_: PackageManager.NameNotFoundException) {
        null
    }

    private fun dibujar() {
        lista.removeAllViews()
        for (app in APPS) {
            val local = instalada(app.paquete)
            val consultado = remotas.containsKey(app.paquete)
            val remota = remotas[app.paquete]

            val (estado, color) = when {
                progreso[app.paquete] != null -> progreso[app.paquete]!! to 0xFF1565C0.toInt()
                !consultado -> "Consultando GitHub…" to 0xFF424242.toInt()
                remota == null -> "Sin conexión con GitHub" to 0xFF424242.toInt()
                local == null -> "No instalada en este equipo" to 0xFF424242.toInt()
                remota.codigo > local.codigo -> "HAY VERSIÓN NUEVA" to 0xFFB26A00.toInt()
                else -> "Al día" to 0xFF1B5E20.toInt()
            }

            val tarjeta = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(32, 24, 32, 24)
                setBackgroundColor(TARJETA)
            }
            tarjeta.addView(TextView(this).apply {
                text = app.nombre
                textSize = 20f
                setTextColor(TEXTO)
            })
            tarjeta.addView(TextView(this).apply {
                text = "Instalada: ${local?.nombre ?: "—"}   ·   Disponible: ${remota?.nombre ?: "—"}"
                textSize = 15f
                setTextColor(TEXTO_SUAVE)
                setPadding(0, 6, 0, 10)
            })
            val fila = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            fila.addView(TextView(this).apply {
                text = estado
                textSize = 15f
                setTextColor(Color.WHITE)
                setBackgroundColor(color)
                setPadding(20, 10, 20, 10)
            }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            fila.addView(Button(this).apply {
                text = when {
                    local == null -> "Instalar"
                    remota != null && remota.codigo > local.codigo -> "Actualizar"
                    else -> "Reinstalar"
                }
                isEnabled = !ocupado
                setOnClickListener { actualizar(app) }
            })
            tarjeta.addView(fila)

            lista.addView(tarjeta, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = 24 })
        }
    }

    private fun pasarAlCelular() {
        try {
            val uri = ApkProvider.preparar(this)
            val enviar = Intent(Intent.ACTION_SEND).apply {
                type = ApkProvider.MIME
                putExtra(Intent.EXTRA_STREAM, uri)
                clipData = ClipData.newRawUri("mis-apps.apk", uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            startActivity(Intent.createChooser(enviar, "Pasar Mis apps a…"))
        } catch (e: Exception) {
            android.widget.Toast.makeText(this, "No se pudo preparar: ${e.message}", android.widget.Toast.LENGTH_LONG).show()
        }
    }

    private fun actualizar(app: AppPropia) {
        if (!packageManager.canRequestPackageInstalls()) {
            startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:$packageName")))
            return
        }
        ocupado = true
        progreso[app.paquete] = "Bajando… 0 %"
        dibujar()
        Thread {
            try {
                val apk = Instalador.bajar(this, app) { pct ->
                    runOnUiThread { progreso[app.paquete] = "Bajando… $pct %"; dibujar() }
                }
                runOnUiThread { progreso[app.paquete] = "Instalando…"; dibujar() }
                Instalador.instalar(this, app, apk)
            } catch (e: Exception) {
                runOnUiThread {
                    ocupado = false
                    progreso[app.paquete] = "Error: ${e.message ?: "sin conexión"}"
                    dibujar()
                }
            }
        }.start()
    }

    companion object {
        private const val FONDO = 0xFF121212.toInt()
        private const val TARJETA = 0xFF1E1E1E.toInt()
        private const val TEXTO = 0xFFEDEDED.toInt()
        private const val TEXTO_SUAVE = 0xFFB0B0B0.toInt()
    }
}
