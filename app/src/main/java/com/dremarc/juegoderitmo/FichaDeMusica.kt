package com.dremarc.juegoderitmo

data class FichaDeMusica(
    val titulo: String,
    val artista: String,
    val aplicacion: String,
    val duracionMs: Long,
    val posicionMs: Long,
    val reproduciendo: Boolean,
    val esMusica: Boolean = true,
    val appDeMusica: Boolean = true,
) {
    fun progreso(): Float {
        if (duracionMs <= 0L) return 0f
        return (posicionMs.toFloat() / duracionMs.toFloat()).coerceIn(0f, 1f)
    }

    fun lineaDeTitulo(): String =
        listOf(titulo, artista).map { it.trim() }.filter { it.isNotEmpty() }.joinToString(" · ")

    companion object {
        private val APLICACIONES = mapOf(
            "com.spotify.music" to "Spotify",
            "com.google.android.apps.youtube.music" to "YouTube Music",
            "com.google.android.youtube" to "YouTube",
            "deezer.android.app" to "Deezer",
            "com.amazon.mp3" to "Amazon Music",
            "com.apple.android.music" to "Apple Music",
            "com.soundcloud.android" to "SoundCloud",
            "com.aspiro.tidal" to "TIDAL",
            "org.videolan.vlc" to "VLC",
        )

        fun tiempoComoTexto(ms: Long): String {
            val total = if (ms < 0L) 0L else ms / 1000L
            val horas = total / 3600L
            val minutos = (total % 3600L) / 60L
            val segundos = total % 60L
            val ss = segundos.toString().padStart(2, '0')
            return if (horas > 0L) {
                "$horas:${minutos.toString().padStart(2, '0')}:$ss"
            } else {
                "$minutos:$ss"
            }
        }

        fun nombreDeLaApp(paquete: String, etiqueta: ((String) -> String?)? = null): String {
            val real = etiqueta?.invoke(paquete)?.trim()
            if (!real.isNullOrEmpty()) return real
            APLICACIONES[paquete]?.let { return it }
            val ultimo = paquete.substringAfterLast('.').trim()
            if (ultimo.isEmpty()) return paquete
            return ultimo.replaceFirstChar { it.uppercaseChar() }
        }
    }
}

class LecturaDeMusica(val ficha: FichaDeMusica?, val leidoEn: Long) {
    fun fichaEn(ahora: Long): FichaDeMusica? {
        val f = ficha ?: return null
        if (!f.reproduciendo) return f
        val pos = f.posicionMs + (ahora - leidoEn).coerceAtLeast(0L)
        return f.copy(posicionMs = if (f.duracionMs > 0L) pos.coerceAtMost(f.duracionMs) else pos)
    }
}

class NombresDeApps(private val etiqueta: (String) -> String?) {
    private val guardados = HashMap<String, String>()

    fun de(paquete: String): String {
        guardados[paquete]?.let { return it }
        val nombre = FichaDeMusica.nombreDeLaApp(paquete, etiqueta)
        guardados[paquete] = nombre
        return nombre
    }
}
