package com.dremarc.juegoderitmo

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.provider.Settings
import android.view.Display
import android.view.KeyEvent
import android.view.WindowManager
import com.badlogic.gdx.backends.android.AndroidApplication
import com.badlogic.gdx.backends.android.AndroidApplicationConfiguration
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledExecutorService
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.launch

class MundoActivity : AndroidApplication(), PuenteConLaApp {

    private val oido = OidoSimple()
    private var juego: JuegoGdx? = null
    private val actualizador by lazy { Actualizador(this) }
    private val alcance = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var trabajo: Job? = null
    private var yaBusco = false
    private var ultimaOferta: Lanzamiento? = null
    private val musica by lazy { MusicaSonando(this) }
    @Volatile private var lecturaDeMusica: LecturaDeMusica? = null
    @Volatile private var accesoCacheado = false
    private var lectorDeMusica: ScheduledExecutorService? = null
    private val preferencias by lazy { getSharedPreferences("ajustes", MODE_PRIVATE) }
    @Volatile private var rutaDeSalida = "cable"
    private val almacenDeMemoria by lazy {
        val ajustes = applicationContext.getSharedPreferences("ajustes", MODE_PRIVATE)
        MemoriaDeLaApp.obtener(
            applicationContext.filesDir,
            { System.currentTimeMillis() },
            { CaducidadDeCanciones.dias(ajustes.getInt(CaducidadDeCanciones.CLAVE, 0)) },
        )
    }
    private val vibrador by lazy { getSystemService(Vibrator::class.java) }
    @Volatile private var alPausarDelJuego: (() -> Unit)? = null
    @Volatile private var latenciaBaseMs = LATENCIA_DEL_CABLE_MS
    private val alCambiarLaSalida = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(agregados: Array<out AudioDeviceInfo>?) = detectarLaSalida()

        override fun onAudioDevicesRemoved(quitados: Array<out AudioDeviceInfo>?) = detectarLaSalida()
    }

    @Volatile override var latenciaDeSalidaMs = LATENCIA_DEL_CABLE_MS
        private set

    @Volatile override var etiquetaDeSincronia = ""
        private set

    @Volatile override var oidoDisponible = false
        private set(valor) {
            field = valor
            JuegoALaVista.activo = JuegoALaVista.calcular(valor, enPrimerPlano)
        }

    @Volatile private var enPrimerPlano = false

    @Volatile override var avisoDeCaptura = ""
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
        pedirLaFrecuenciaMasAlta()
        limpiarInstaladoresViejos()
    }

    private fun limpiarInstaladoresViejos() {
        val limpieza = Executors.newSingleThreadExecutor()
        limpieza.execute {
            try {
                actualizador.limpiarInstaladores()
            } catch (e: RuntimeException) {
            }
        }
        limpieza.shutdown()
    }

    @Suppress("DEPRECATION")
    private fun pedirLaFrecuenciaMasAlta() {
        val pantalla: Display = (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) display else windowManager.defaultDisplay) ?: return
        val actual = pantalla.mode ?: return
        val modos = pantalla.supportedModes ?: return
        var mejor = actual
        for (m in modos) {
            if (m.physicalWidth != actual.physicalWidth || m.physicalHeight != actual.physicalHeight) continue
            if (m.refreshRate > mejor.refreshRate) mejor = m
        }
        window.attributes = window.attributes.apply {
            preferredDisplayModeId = mejor.modeId
            preferredRefreshRate = mejor.refreshRate
        }
    }

    override val historialDeModos: String
        get() = preferencias.getString(CLAVE_DE_MODOS, "") ?: ""

    override fun guardarHistorialDeModos(texto: String) {
        preferencias.edit().putString(CLAVE_DE_MODOS, texto).apply()
    }

    override val textoDeRecords: String
        get() = preferencias.getString(CLAVE_DE_RECORDS, "") ?: ""

    override fun guardarRecords(texto: String) {
        preferencias.edit().putString(CLAVE_DE_RECORDS, texto).apply()
    }

    override fun pistaVista(clave: String): Boolean = preferencias.getBoolean(clave, false)

    override fun marcarPistaVista(clave: String) {
        preferencias.edit().putBoolean(clave, true).apply()
    }

    override fun onResume() {
        detectarLaSalida()
        getSystemService(AudioManager::class.java)?.registerAudioDeviceCallback(alCambiarLaSalida, null)
        enPrimerPlano = true
        oidoDisponible = tienePermiso && oido.abrir()
        if (tienePermiso) permisoDenegado = false
        super.onResume()
        ajustarElTimbre()
        arrancarElLectorDeMusica()
        if (modoCapturador) arrancarLaCaptura()
        if (!yaBusco) buscarActualizacion(enSilencio = true)
    }

    override fun onPause() {
        try {
            alPausarDelJuego?.invoke()
        } catch (e: RuntimeException) {
        }
        super.onPause()
        lectorDeMusica?.shutdownNow()
        lectorDeMusica = null
        musica.cerrar()
        getSystemService(AudioManager::class.java)?.unregisterAudioDeviceCallback(alCambiarLaSalida)
        oido.cerrar()
        enPrimerPlano = false
        oidoDisponible = false
        ajustarElTimbre()
        cancelarTrabajo()
    }

    override fun onStop() {
        ajustarElTimbre()
        super.onStop()
    }

    override fun onDestroy() {
        enPrimerPlano = false
        ajustarElTimbre()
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
        if (codigo == PEDIR_NOTIFICACIONES) {
            if (tieneNotificaciones()) encenderLaCaptura() else avisoDeCaptura = TextosDeCaptura.SIN_NOTIFICACIONES
            return
        }
        if (codigo != PEDIR_AUDIO) return
        if (tienePermiso) {
            permisoDenegado = false
            oidoDisponible = oido.abrir()
        } else {
            permisoDenegado = !shouldShowRequestPermissionRationale(Manifest.permission.RECORD_AUDIO)
        }
    }

    private fun arrancarElLectorDeMusica() {
        if (lectorDeMusica != null) return
        val lector = Executors.newSingleThreadScheduledExecutor()
        lectorDeMusica = lector
        lector.scheduleWithFixedDelay(
            {
                try {
                    accesoCacheado = musica.hayAcceso()
                    lecturaDeMusica = if (accesoCacheado) musica.leerLectura() else null
                } catch (e: RuntimeException) {
                    lecturaDeMusica = null
                }
            },
            0L, 1000L, TimeUnit.MILLISECONDS,
        )
    }

    override val musicaSonando: FichaDeMusica?
        get() = lecturaDeMusica?.fichaEn(SystemClock.elapsedRealtime())

    override val accesoALaMusica: Boolean
        get() = accesoCacheado

    override val memoriaDeCanciones: MemoriaDeCanciones
        get() = almacenDeMemoria

    override val caducidadDeCanciones: Int
        get() = CaducidadDeCanciones.valido(preferencias.getInt(CaducidadDeCanciones.CLAVE, 0))

    override fun fijarCaducidadDeCanciones(indice: Int) {
        preferencias.edit().putInt(CaducidadDeCanciones.CLAVE, CaducidadDeCanciones.valido(indice)).apply()
    }

    override val modoCapturador: Boolean
        get() = preferencias.getBoolean(ServicioDeCaptura.CLAVE_DEL_MODO, false)

    private fun tieneNotificaciones(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    private fun arrancarLaCaptura() {
        val faltaAviso = when {
            !tienePermiso -> TextosDeCaptura.SIN_OIDO
            !tieneNotificaciones() -> TextosDeCaptura.SIN_NOTIFICACIONES
            else -> null
        }
        if (faltaAviso != null) {
            preferencias.edit().putBoolean(ServicioDeCaptura.CLAVE_DEL_MODO, false).apply()
            avisoDeCaptura = faltaAviso
            return
        }
        try {
            ServicioDeCaptura.arrancar(this)
        } catch (e: RuntimeException) {
            preferencias.edit().putBoolean(ServicioDeCaptura.CLAVE_DEL_MODO, false).apply()
            avisoDeCaptura = TextosDeCaptura.SIN_OIDO
        }
    }

    private fun encenderLaCaptura() {
        preferencias.edit().putBoolean(ServicioDeCaptura.CLAVE_DEL_MODO, true).apply()
        arrancarLaCaptura()
        if (!modoCapturador) return
        avisoDeCaptura = ""
    }

    override fun fijarModoCapturador(encendido: Boolean) {
        runOnUiThread {
            avisoDeCaptura = ""
            when {
                !encendido -> {
                    preferencias.edit().putBoolean(ServicioDeCaptura.CLAVE_DEL_MODO, false).apply()
                    ServicioDeCaptura.detener(this)
                }
                !accesoCacheado -> avisoDeCaptura = TextosDeCaptura.SIN_ACCESO
                !tienePermiso -> avisoDeCaptura = TextosDeCaptura.SIN_OIDO
                !tieneNotificaciones() ->
                    requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), PEDIR_NOTIFICACIONES)
                else -> encenderLaCaptura()
            }
        }
    }

    override val sinAnimaciones: Boolean by lazy {
        try {
            Settings.Global.getFloat(contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f ||
                Settings.Global.getFloat(contentResolver, Settings.Global.TRANSITION_ANIMATION_SCALE, 1f) == 0f
        } catch (e: Exception) {
            false
        }
    }

    override val silencioJugando: Boolean
        get() = preferencias.getBoolean(TextosDeSilencio.CLAVE, false)

    override fun fijarSilencioJugando(encendido: Boolean) {
        runOnUiThread {
            preferencias.edit().putBoolean(TextosDeSilencio.CLAVE, encendido).apply()
            avisoDeCaptura = ""
            ajustarElTimbre()
        }
    }

    private fun ajustarElTimbre() {
        val audio = getSystemService(AudioManager::class.java) ?: return
        val previo = preferencias.getInt(TextosDeSilencio.CLAVE_PREVIO, TimbreDeJuego.SIN_MODO)
        val puesto = preferencias.getInt(TextosDeSilencio.CLAVE_PUESTO, TimbreDeJuego.SIN_MODO)
        val accion = TimbreDeJuego.decidir(silencioJugando, enPrimerPlano, previo, puesto, audio.ringerMode)
        when (accion) {
            TimbreDeJuego.Accion.NADA -> {}
            TimbreDeJuego.Accion.SOLTAR -> olvidarElTimbre()
            TimbreDeJuego.Accion.RESTAURAR -> {
                try {
                    audio.ringerMode = previo
                    olvidarElTimbre()
                } catch (e: SecurityException) {
                }
            }
            TimbreDeJuego.Accion.PONER -> {
                val antes = audio.ringerMode
                preferencias.edit()
                    .putInt(TextosDeSilencio.CLAVE_PREVIO, antes)
                    .putInt(TextosDeSilencio.CLAVE_PUESTO, TimbreDeJuego.VIBRAR)
                    .commit()
                try {
                    audio.ringerMode = AudioManager.RINGER_MODE_VIBRATE
                } catch (e: SecurityException) {
                    olvidarElTimbre()
                    preferencias.edit().putBoolean(TextosDeSilencio.CLAVE, false).apply()
                    avisoDeCaptura = TextosDeSilencio.NO_SE_PUDO
                }
            }
        }
    }

    private fun olvidarElTimbre() {
        preferencias.edit()
            .remove(TextosDeSilencio.CLAVE_PREVIO)
            .remove(TextosDeSilencio.CLAVE_PUESTO)
            .commit()
    }

    override fun registrarAlPausar(accion: () -> Unit) {
        alPausarDelJuego = accion
    }

    override fun vibrar(ms: Int) {
        val v = vibrador ?: return
        try {
            v.vibrate(VibrationEffect.createOneShot(ms.coerceIn(1, 200).toLong(), VibrationEffect.DEFAULT_AMPLITUDE))
        } catch (e: RuntimeException) {
        }
    }

    override fun fijarSincronia(ms: Int) {
        val ruta = rutaDeSalida
        val base = latenciaBaseMs
        val total = ms.coerceIn(0, LATENCIA_MAXIMA_MS)
        preferencias.edit().putInt(CLAVE_AJUSTE + ruta, (total - base).coerceIn(-base, LATENCIA_MAXIMA_MS - base)).apply()
        calcularLaLatencia()
    }

    override fun pedirAccesoALaMusica() {
        runOnUiThread {
            try {
                startActivity(musica.intentDeAjustes())
            } catch (e: RuntimeException) {
                abrirAjustes()
            }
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
        if (boton == RutaDeToques.REPETIR) {
            runOnUiThread { musica.repetirDesdeElPrincipio() }
            return
        }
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

    override fun ajustarSincronia(deltaMs: Int) {
        val ruta = rutaDeSalida
        val base = latenciaBaseMs
        val actual = preferencias.getInt(CLAVE_AJUSTE + ruta, 0)
        val tope = LATENCIA_MAXIMA_MS - base
        preferencias.edit().putInt(CLAVE_AJUSTE + ruta, (actual + deltaMs).coerceIn(-base, tope)).apply()
        calcularLaLatencia()
    }

    private fun detectarLaSalida() {
        val audio = getSystemService(AudioManager::class.java) ?: return
        var bluetooth = false
        for (salida in audio.getDevices(AudioManager.GET_DEVICES_OUTPUTS)) {
            when (salida.type) {
                AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, AudioDeviceInfo.TYPE_HEARING_AID, AudioDeviceInfo.TYPE_BLE_HEADSET,
                AudioDeviceInfo.TYPE_BLE_SPEAKER, AudioDeviceInfo.TYPE_BLE_BROADCAST -> bluetooth = true
            }
        }
        rutaDeSalida = if (bluetooth) "bluetooth" else "cable"
        latenciaBaseMs = if (bluetooth) LATENCIA_DEL_BLUETOOTH_MS else LATENCIA_DEL_CABLE_MS
        calcularLaLatencia()
    }

    private fun calcularLaLatencia() {
        val ajuste = preferencias.getInt(CLAVE_AJUSTE + rutaDeSalida, 0)
        val total = (latenciaBaseMs + ajuste).coerceIn(0, LATENCIA_MAXIMA_MS)
        latenciaDeSalidaMs = total
        etiquetaDeSincronia = "Sincronía $total ms (${if (rutaDeSalida == "bluetooth") "Bluetooth" else "cable o altavoz"})"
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
        const val PEDIR_NOTIFICACIONES = 8
        const val LATENCIA_DEL_CABLE_MS = 30
        const val LATENCIA_DEL_BLUETOOTH_MS = 180
        const val LATENCIA_MAXIMA_MS = 600
        const val CLAVE_AJUSTE = "ajuste_"
        const val CLAVE_DE_MODOS = "historial_de_modos"
        const val CLAVE_DE_RECORDS = "records_de_canciones"
    }
}
