package com.dremarc.juegoderitmo

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioManager
import android.media.AudioPlaybackConfiguration
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.service.notification.NotificationListenerService

class EscuchaDeNotificaciones : NotificationListenerService()

class VigiaDelAudio(contexto: Context) {
    private val gestor = contexto.applicationContext.getSystemService(AudioManager::class.java)
    private var llamada: AudioManager.AudioPlaybackCallback? = null
    @Volatile private var ultimoSonidoAjenoMs = Long.MIN_VALUE / 2

    fun msDesdeSonidoAjeno(ahora: Long): Long = ahora - ultimoSonidoAjenoMs

    @Synchronized
    fun empezar() {
        if (llamada != null) return
        val g = gestor ?: return
        val nueva = object : AudioManager.AudioPlaybackCallback() {
            override fun onPlaybackConfigChanged(configs: MutableList<AudioPlaybackConfiguration>) {
                if (DecisionDeMusica.haySonidoAjeno(convertir(configs))) ultimoSonidoAjenoMs = SystemClock.elapsedRealtime()
            }
        }
        try {
            g.registerAudioPlaybackCallback(nueva, Handler(Looper.getMainLooper()))
            llamada = nueva
        } catch (e: RuntimeException) {
        }
    }

    @Synchronized
    fun parar() {
        val l = llamada ?: return
        llamada = null
        try {
            gestor?.unregisterAudioPlaybackCallback(l)
        } catch (e: RuntimeException) {
        }
    }

    fun leerConfiguraciones(): List<ConfigDeAudio>? {
        val g = gestor ?: return null
        return try {
            convertir(g.activePlaybackConfigurations)
        } catch (e: RuntimeException) {
            null
        }
    }

    private fun convertir(configs: List<AudioPlaybackConfiguration>?): List<ConfigDeAudio> {
        if (configs == null) return emptyList()
        val salida = ArrayList<ConfigDeAudio>(configs.size)
        for (c in configs) {
            val a = c.audioAttributes
            salida.add(ConfigDeAudio.de(a.usage, a.contentType))
        }
        return salida
    }
}

class MusicaSonando(private val contexto: Context) {
    @Volatile private var lectura: LecturaDeMusica? = null
    private var rachaDeExceso = 0
    private val nombres = NombresDeApps { paquete -> etiquetaInstalada(paquete) }
    private val vigia = VigiaDelAudio(contexto)

    fun cerrar() {
        vigia.parar()
    }

    private fun etiquetaInstalada(paquete: String): String? = try {
        val pm = contexto.packageManager
        pm.getApplicationLabel(pm.getApplicationInfo(paquete, 0)).toString()
    } catch (e: PackageManager.NameNotFoundException) {
        null
    } catch (e: RuntimeException) {
        null
    }

    fun hayAcceso(): Boolean {
        val lista = Settings.Secure.getString(contexto.contentResolver, "enabled_notification_listeners")
            ?: return false
        return lista.split(':').any { ComponentName.unflattenFromString(it)?.packageName == contexto.packageName }
    }

    fun intentDeAjustes(): Intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)

    @Synchronized
    fun leerLectura(): LecturaDeMusica {
        val ahora = SystemClock.elapsedRealtime()
        val previa = lectura
        if (previa != null && ahora - previa.leidoEn < REFRESCO_MS) return previa
        vigia.empezar()
        val ficha = try {
            if (hayAcceso()) leerDeVerdad(ahora) else null
        } catch (e: SecurityException) {
            null
        } catch (e: RuntimeException) {
            null
        }
        val nueva = LecturaDeMusica(ficha, ahora)
        lectura = nueva
        return nueva
    }

    fun leer(): FichaDeMusica? = leerLectura().ficha

    fun posicionAhora(): Long {
        val ficha = leerLectura().fichaEn(SystemClock.elapsedRealtime()) ?: return 0L
        return ficha.posicionMs
    }

    fun repetirDesdeElPrincipio(): Boolean {
        if (!hayAcceso()) return false
        return try {
            val gestor = contexto.getSystemService(MediaSessionManager::class.java) ?: return false
            val titulo = leer()?.titulo ?: ""
            var elegida: MediaController? = null
            for (c in gestor.getActiveSessions(ComponentName(contexto, EscuchaDeNotificaciones::class.java))) {
                if (c.playbackState?.state != PlaybackState.STATE_PLAYING) continue
                if (elegida == null) elegida = c
                if (titulo.isNotEmpty() && c.metadata?.getString(MediaMetadata.METADATA_KEY_TITLE) == titulo) {
                    elegida = c
                    break
                }
            }
            val destino = elegida ?: return false
            destino.transportControls.seekTo(0L)
            true
        } catch (e: SecurityException) {
            false
        } catch (e: RuntimeException) {
            false
        }
    }

    private fun leerDeVerdad(ahora: Long): FichaDeMusica? {
        val gestor = contexto.getSystemService(MediaSessionManager::class.java) ?: return null
        val sesiones = gestor.getActiveSessions(ComponentName(contexto, EscuchaDeNotificaciones::class.java))
        val sonando = sesiones.filter { it.playbackState?.state == PlaybackState.STATE_PLAYING }
        if (sonando.isEmpty()) {
            rachaDeExceso = 0
            val elegida = sesiones.firstOrNull { it.metadata != null } ?: return null
            val pausada = fichaDe(elegida, ahora) ?: return null
            return if (pausada.appDeMusica) pausada else pausada.copy(esMusica = false)
        }
        if (sonando.size == 1 && sonando[0].metadata == null) return null
        val fichas = ArrayList<FichaDeMusica>(sonando.size)
        for (c in sonando) {
            fichas.add(fichaDe(c, ahora) ?: sinDatos(c))
        }
        val configs = vigia.leerConfiguraciones()
        rachaDeExceso = if (DecisionDeMusica.hayExceso(configs, fichas)) rachaDeExceso + 1 else 0
        return DecisionDeMusica.evaluar(configs, fichas, vigia.msDesdeSonidoAjeno(ahora), rachaDeExceso).ficha
    }

    private fun appPermitida(c: MediaController): Boolean {
        val paquete: String? = c.packageName
        if (paquete.isNullOrBlank()) return false
        return ListaDeAppsDeMusica.permitida(paquete, nombres.de(paquete))
    }

    private fun sinDatos(c: MediaController): FichaDeMusica {
        val paquete: String? = c.packageName
        val nombre = if (paquete.isNullOrBlank()) "" else nombres.de(paquete)
        return FichaDeMusica("", "", nombre, 0L, 0L, true, appDeMusica = appPermitida(c))
    }

    private fun fichaDe(elegida: MediaController, ahora: Long): FichaDeMusica? {
        val meta = elegida.metadata ?: return null
        val estado = elegida.playbackState
        val suena = estado?.state == PlaybackState.STATE_PLAYING
        val duracion = meta.getLong(MediaMetadata.METADATA_KEY_DURATION).coerceAtLeast(0L)
        var posicion = estado?.position ?: 0L
        if (estado != null && suena) {
            val avance = (ahora - estado.lastPositionUpdateTime) * estado.playbackSpeed
            posicion += avance.toLong()
        }
        posicion = posicion.coerceAtLeast(0L)
        if (duracion > 0L) posicion = posicion.coerceAtMost(duracion)
        val artista = meta.getString(MediaMetadata.METADATA_KEY_ARTIST)
            ?: meta.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
            ?: ""
        return FichaDeMusica(
            titulo = meta.getString(MediaMetadata.METADATA_KEY_TITLE) ?: "",
            artista = artista,
            aplicacion = nombres.de(elegida.packageName),
            duracionMs = duracion,
            posicionMs = posicion,
            reproduciendo = suena,
            appDeMusica = appPermitida(elegida),
        )
    }

    private companion object {
        const val REFRESCO_MS = 1000L
    }
}
