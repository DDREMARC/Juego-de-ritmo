package com.dremarc.juegoderitmo

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.media.AudioManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.KeyEvent
import android.view.WindowManager
import com.badlogic.gdx.backends.android.AndroidApplication
import com.badlogic.gdx.backends.android.AndroidApplicationConfiguration
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class MundoActivity : AndroidApplication(), PuenteConLaApp {

    private val oido = OidoSimple()
    private var juego: JuegoGdx? = null
    private val actualizador by lazy { Actualizador(this) }
    private val alcance = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var trabajo: Job? = null
    private var yaBusco = false
    private var ultimaOferta: Lanzamiento? = null

    @Volatile override var oidoDisponible = false
        private set

    @Volatile override var permisoDenegado = false
        private set

    @Volatile override var estadoDeActualizacion: EstadoDeActualizacion = EstadoDeActualizacion.Nada
        private set

    @Volatile override var avisoDeActualizacion = ""
        private set

    override val tienePermiso: Boolean
        get() = checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    override val versionActual: String by lazy { actualizador.versionActual().toString() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        window.attributes = window.attributes.apply {
            layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
        val audio = getSystemService(AudioManager::class.java)!!
        val config = AndroidApplicationConfiguration().apply {
            disableAudio = true
            useAccelerometer = false
            useCompass = false
            useGyroscope = false
            useWakelock = false
            useImmersiveMode = true
            numSamples = 2
        }
        val nuevo = JuegoGdx(
            this,
            oido,
            { audio.isMusicActive },
            { audio.getStreamVolume(AudioManager.STREAM_MUSIC) },
        )
        juego = nuevo
        initialize(nuevo, config)
    }

    override fun onResume() {
        oidoDisponible = tienePermiso && oido.abrir()
        if (tienePermiso) permisoDenegado = false
        super.onResume()
        if (!yaBusco) buscarActualizacion(enSilencio = true)
    }

    override fun onPause() {
        super.onPause()
        oido.cerrar()
        oidoDisponible = false
        cancelarTrabajo()
    }

    override fun onDestroy() {
        alcance.cancel()
        super.onDestroy()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        actualizarMargenes()
    }

    override fun onConfigurationChanged(nueva: Configuration) {
        super.onConfigurationChanged(nueva)
        window.decorView.post { actualizarMargenes() }
    }

    private fun actualizarMargenes() {
        val corte = window.decorView.rootWindowInsets?.displayCutout
        if (corte == null) {
            juego?.margenes(0f, 0f, 0f)
        } else {
            juego?.margenes(corte.safeInsetLeft.toFloat(), corte.safeInsetTop.toFloat(), corte.safeInsetRight.toFloat())
        }
    }

    override fun onRequestPermissionsResult(codigo: Int, permisos: Array<out String>, resultados: IntArray) {
        super.onRequestPermissionsResult(codigo, permisos, resultados)
        if (codigo != PEDIR_AUDIO) return
        if (tienePermiso) {
            permisoDenegado = false
            oidoDisponible = oido.abrir()
        } else {
            permisoDenegado = !shouldShowRequestPermissionRationale(Manifest.permission.RECORD_AUDIO)
        }
    }

    override fun pedirPermiso() {
        runOnUiThread { requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), PEDIR_AUDIO) }
    }

    override fun abrirAjustes() {
        runOnUiThread {
            startActivity(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null)),
            )
        }
    }

    override fun reintentarOido() {
        runOnUiThread { oidoDisponible = tienePermiso && oido.abrir() }
    }

    override fun buscarActualizacion() = buscarActualizacion(enSilencio = false)

    private fun buscarActualizacion(enSilencio: Boolean) {
        runOnUiThread {
            val actual = estadoDeActualizacion
            if (actual is EstadoDeActualizacion.Buscando || actual is EstadoDeActualizacion.Descargando ||
                actual is EstadoDeActualizacion.Disponible || actual is EstadoDeActualizacion.ListoParaInstalar
            ) {
                return@runOnUiThread
            }
            estadoDeActualizacion = EstadoDeActualizacion.Buscando
            avisoDeActualizacion = ""
            trabajo = alcance.launch {
                estadoDeActualizacion = try {
                    val nuevo = actualizador.buscar()
                    yaBusco = true
                    ultimaOferta = nuevo
                    if (nuevo == null) EstadoDeActualizacion.AlDia else EstadoDeActualizacion.Disponible(nuevo)
                } catch (e: ErrorDeActualizacion) {
                    if (enSilencio) EstadoDeActualizacion.Nada else EstadoDeActualizacion.Fallo(e.mensajeParaElUsuario)
                }
            }
        }
    }

    override fun descargar() {
        runOnUiThread {
            val actual = estadoDeActualizacion as? EstadoDeActualizacion.Disponible ?: return@runOnUiThread
            estadoDeActualizacion = EstadoDeActualizacion.Descargando(0)
            avisoDeActualizacion = ""
            val anterior = trabajo
            trabajo = alcance.launch {
                anterior?.cancelAndJoinSeguro()
                estadoDeActualizacion = try {
                    val archivo = actualizador.descargar(actual.lanzamiento) {
                        estadoDeActualizacion = EstadoDeActualizacion.Descargando(it)
                    }
                    EstadoDeActualizacion.ListoParaInstalar(archivo)
                } catch (e: ErrorDeActualizacion) {
                    EstadoDeActualizacion.Fallo(e.mensajeParaElUsuario)
                }
            }
        }
    }

    override fun instalar() {
        runOnUiThread {
            val actual = estadoDeActualizacion as? EstadoDeActualizacion.ListoParaInstalar ?: return@runOnUiThread
            if (actualizador.puedeInstalar()) {
                actualizador.abrirInstalador(actual.archivo)
            } else {
                avisoDeActualizacion = "Activa «instalar apps desconocidas» para esta app y toca Instalar otra vez."
                actualizador.abrirPermisoDeInstalar()
            }
        }
    }

    override fun controlDeMusica(boton: Int) {
        val codigo = when (boton) {
            RutaDeToques.ANTERIOR -> KeyEvent.KEYCODE_MEDIA_PREVIOUS
            RutaDeToques.SIGUIENTE -> KeyEvent.KEYCODE_MEDIA_NEXT
            else -> KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE
        }
        runOnUiThread {
            val audio = getSystemService(AudioManager::class.java) ?: return@runOnUiThread
            audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, codigo))
            audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, codigo))
        }
    }

    override fun alEmpezarAJugar() {
        runOnUiThread { cancelarTrabajo() }
    }

    private fun cancelarTrabajo() {
        trabajo?.cancel()
        trabajo = null
        val actual = estadoDeActualizacion
        val oferta = ultimaOferta
        if (actual is EstadoDeActualizacion.Buscando) {
            estadoDeActualizacion = EstadoDeActualizacion.Nada
        } else if (actual is EstadoDeActualizacion.Descargando) {
            estadoDeActualizacion = if (oferta != null) EstadoDeActualizacion.Disponible(oferta) else EstadoDeActualizacion.Nada
        }
    }

    private suspend fun Job.cancelAndJoinSeguro() {
        cancel()
        join()
    }

    private companion object {
        const val PEDIR_AUDIO = 7
    }
}
