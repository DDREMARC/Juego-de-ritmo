package com.dremarc.juegoderitmo

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.SystemClock
import android.provider.Settings
import android.service.notification.NotificationListenerService

class EscuchaDeNotificaciones : NotificationListenerService()

class MusicaSonando(private val contexto: Context) {
    private var cache: FichaDeMusica? = null
    @Volatile private var leidoEn = 0L
    private var yaLeyo = false

    fun hayAcceso(): Boolean {
        val lista = Settings.Secure.getString(contexto.contentResolver, "enabled_notification_listeners")
            ?: return false
        return lista.split(':').any { ComponentName.unflattenFromString(it)?.packageName == contexto.packageName }
    }

    fun intentDeAjustes(): Intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)

    @Synchronized
    fun leer(): FichaDeMusica? {
        val ahora = SystemClock.elapsedRealtime()
        if (yaLeyo && ahora - leidoEn < REFRESCO_MS) return cache
        yaLeyo = true
        leidoEn = ahora
        cache = try {
            if (hayAcceso()) leerDeVerdad(ahora) else null
        } catch (e: SecurityException) {
            null
        } catch (e: RuntimeException) {
            null
        }
        return cache
    }

    fun milisDesdeLaLectura(): Long = SystemClock.elapsedRealtime() - leidoEn

    @Synchronized
    fun posicionAhora(): Long {
        val ficha = leer() ?: return 0L
        if (!ficha.reproduciendo) return ficha.posicionMs
        val pasado = SystemClock.elapsedRealtime() - leidoEn
        val pos = ficha.posicionMs + pasado
        return if (ficha.duracionMs > 0L) pos.coerceAtMost(ficha.duracionMs) else pos
    }

    private fun leerDeVerdad(ahora: Long): FichaDeMusica? {
        val gestor = contexto.getSystemService(MediaSessionManager::class.java) ?: return null
        val sesiones = gestor.getActiveSessions(ComponentName(contexto, EscuchaDeNotificaciones::class.java))
        val elegida: MediaController = sesiones.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING }
            ?: sesiones.firstOrNull { it.metadata != null }
            ?: return null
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
            aplicacion = FichaDeMusica.nombreDeLaApp(elegida.packageName),
            duracionMs = duracion,
            posicionMs = posicion,
            reproduciendo = suena,
        )
    }

    private companion object {
        const val REFRESCO_MS = 1000L
    }
}
