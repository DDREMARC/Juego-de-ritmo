package com.dremarc.juegoderitmo

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.drawable.Icon
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import android.os.SystemClock

class ServicioDeCaptura : Service() {
    private val control = ControlDeCaptura()
    private var hilo: HandlerThread? = null
    private var manejador: Handler? = null
    private var oido: OidoSimple? = null
    private var captura: CapturaSinJuego? = null
    private var musica: MusicaSonando? = null
    private var audio: AudioManager? = null
    private var proximaRevisionMs = 0L
    private var ultimoCuadroMs = 0L

    @Volatile private var detenido = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACCION_DETENER) {
            apagarElModo(null)
            return START_NOT_STICKY
        }
        if (!pasarAPrimerPlano(TextosDeCaptura.EN_NOTIFICACION)) return START_NOT_STICKY
        val deseado = getSharedPreferences(PREFERENCIAS, MODE_PRIVATE).getBoolean(CLAVE_DEL_MODO, false)
        if (!deseado) {
            detenido = true
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }
        if (hilo == null) preparar()
        return START_NOT_STICKY
    }

    private fun preparar() {
        val gestor = getSystemService(AudioManager::class.java)
        if (gestor == null) {
            apagarElModo(TextosDeCaptura.SIN_OIDO)
            return
        }
        audio = gestor
        val preferencias = applicationContext.getSharedPreferences(PREFERENCIAS, MODE_PRIVATE)
        val memoriaCompartida = MemoriaDeLaApp.obtener(
            filesDir,
            { System.currentTimeMillis() },
            { CaducidadDeCanciones.dias(preferencias.getInt(CaducidadDeCanciones.CLAVE, 0)) },
        )
        val lector = MusicaSonando(this)
        musica = lector
        val nuevoOido = OidoSimple()
        oido = nuevoOido
        captura = CapturaSinJuego(
            nuevoOido,
            { gestor.isMusicActive },
            { gestor.getStreamVolume(AudioManager.STREAM_MUSIC) },
            MemoriaDeLaCancion({ memoriaCompartida }),
            { lector.hayAcceso() },
            { lector.leer() },
            { JuegoALaVista.activo },
        )
        val nuevoHilo = HandlerThread("captura-sin-juego").also { it.start() }
        hilo = nuevoHilo
        val h = Handler(nuevoHilo.looper)
        manejador = h
        h.post(tick)
    }

    private val tick = object : Runnable {
        override fun run() {
            if (detenido) return
            try {
                val ahora = SystemClock.elapsedRealtime()
                if (JuegoALaVista.activo && control.abierto) {
                    captura?.terminar()
                    oido?.cerrar()
                    control.alFallarLaApertura()
                }
                if (ahora >= proximaRevisionMs) {
                    proximaRevisionMs = ahora + ControlDeCaptura.MS_ENTRE_REVISIONES
                    if (!revisar(ahora)) return
                }
                val c = captura
                if (control.abierto && c != null) {
                    val dt = (ahora - ultimoCuadroMs).coerceIn(1L, 100L) / 1000f
                    ultimoCuadroMs = ahora
                    c.avanzar(dt, ahora.toDouble())
                    manejador?.postDelayed(this, PERIODO_DE_CUADRO_MS)
                } else {
                    manejador?.postDelayed(this, ControlDeCaptura.MS_ENTRE_REVISIONES)
                }
            } catch (e: RuntimeException) {
                captura?.terminar()
                oido?.cerrar()
                apagarElModo(TextosDeCaptura.SIN_OIDO)
            }
        }
    }

    private fun revisar(ahora: Long): Boolean {
        val lector = musica ?: return false
        val gestor = audio ?: return false
        if (!lector.hayAcceso()) {
            apagarElModo(TextosDeCaptura.SIN_ACCESO)
            return false
        }
        when (control.decidir(ahora, gestor.isMusicActive, JuegoALaVista.activo)) {
            ControlDeCaptura.Orden.ABRIR -> {
                if (oido?.abrir() == true) {
                    ultimoCuadroMs = ahora
                } else {
                    control.alFallarLaApertura()
                    apagarElModo(TextosDeCaptura.SIN_OIDO)
                    return false
                }
            }
            ControlDeCaptura.Orden.CERRAR -> {
                captura?.terminar()
                oido?.cerrar()
            }
            ControlDeCaptura.Orden.DETENER -> {
                captura?.terminar()
                oido?.cerrar()
                apagarElModo(TextosDeCaptura.POR_SILENCIO)
                return false
            }
            ControlDeCaptura.Orden.NADA -> {}
        }
        return true
    }

    private fun apagarElModo(aviso: String?) {
        getSharedPreferences(PREFERENCIAS, MODE_PRIVATE).edit().putBoolean(CLAVE_DEL_MODO, false).apply()
        detenido = true
        stopForeground(STOP_FOREGROUND_REMOVE)
        if (aviso != null) avisoFinal(aviso)
        stopSelf()
    }

    private fun avisoFinal(texto: String) {
        val gestor = getSystemService(NotificationManager::class.java) ?: return
        gestor.notify(ID_DEL_AVISO, construir(texto, false))
    }

    private fun pasarAPrimerPlano(texto: String): Boolean {
        val notificacion = construir(texto, true)
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startForeground(ID_DE_LA_NOTIFICACION, notificacion, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
            } else {
                startForeground(ID_DE_LA_NOTIFICACION, notificacion)
            }
            return true
        } catch (e: RuntimeException) {
            getSharedPreferences(PREFERENCIAS, MODE_PRIVATE).edit().putBoolean(CLAVE_DEL_MODO, false).apply()
            stopSelf()
            return false
        }
    }

    private fun construir(texto: String, enCurso: Boolean): Notification {
        val gestor = getSystemService(NotificationManager::class.java)
        gestor?.createNotificationChannel(
            NotificationChannel(CANAL, "Modo capturador", NotificationManager.IMPORTANCE_LOW).apply {
                setShowBadge(false)
            },
        )
        val abrir = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MundoActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val constructor = Notification.Builder(this, CANAL)
            .setSmallIcon(R.drawable.ic_vertices)
            .setContentTitle("Juego de ritmo")
            .setContentText(texto)
            .setContentIntent(abrir)
            .setOngoing(enCurso)
            .setOnlyAlertOnce(true)
            .setAutoCancel(!enCurso)
        if (enCurso) {
            val detener = PendingIntent.getService(
                this,
                1,
                Intent(this, ServicioDeCaptura::class.java).setAction(ACCION_DETENER),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            constructor.addAction(
                Notification.Action.Builder(
                    Icon.createWithResource(this, android.R.drawable.ic_menu_close_clear_cancel),
                    TextosDeCaptura.DETENER,
                    detener,
                ).build(),
            )
        }
        return constructor.build()
    }

    override fun onDestroy() {
        detenido = true
        val h = manejador
        val t = hilo
        h?.removeCallbacksAndMessages(null)
        t?.quitSafely()
        try {
            t?.join(500L)
        } catch (e: InterruptedException) {
        }
        captura?.terminar()
        oido?.cerrar()
        captura = null
        oido = null
        musica?.cerrar()
        musica = null
        manejador = null
        hilo = null
        super.onDestroy()
    }

    companion object {
        const val PREFERENCIAS = "ajustes"
        const val CLAVE_DEL_MODO = "modo_capturador"
        const val ACCION_DETENER = "com.dremarc.juegoderitmo.DETENER_CAPTURA"
        private const val CANAL = "captura"
        private const val ID_DE_LA_NOTIFICACION = 41
        private const val ID_DEL_AVISO = 42
        private const val PERIODO_DE_CUADRO_MS = 20L

        fun arrancar(contexto: Context) {
            contexto.startForegroundService(Intent(contexto, ServicioDeCaptura::class.java))
        }

        fun detener(contexto: Context) {
            contexto.stopService(Intent(contexto, ServicioDeCaptura::class.java))
        }
    }
}
