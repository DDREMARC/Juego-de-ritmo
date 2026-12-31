package com.dremarc.juegoderitmo

object TextosDeLaLista {
    val MODOS = arrayOf("Orbe", "Piano", "Ola", "Nave", "Monigote")
    const val SIN_RECORD = "Sin récord"
    const val APRENDIDA = "Aprendida"
    const val RECORD = "Récord"
    const val SONANDO = "Sonando ahora"
    const val CERRAR = "Cerrar"
    const val PIE_PRIVACIDAD = "Se guarda el nombre y el ritmo, nunca el audio"

    fun puntos(n: Int): String {
        val s = n.toString()
        if (s.length <= 3) return s
        val b = StringBuilder(s.length + s.length / 3)
        for (i in s.indices) {
            if (i > 0 && (s.length - i) % 3 == 0) b.append(' ')
            b.append(s[i])
        }
        return b.toString()
    }

    fun nombreDeModo(modo: Int): String = if (modo in MODOS.indices) MODOS[modo] else ""

    fun porcentaje(p: Int): String = if (p < 0) "—" else "$p %"

    fun veces(n: Int): String = when {
        n <= 0 -> ""
        n == 1 -> "1 vez"
        else -> "$n veces"
    }

    const val REPARTO_VIEJO = "Recapturar para mejor reparto"

    fun linea(artista: String, fecha: String): String = when {
        artista.isEmpty() -> fecha
        else -> "$artista · $fecha"
    }

    fun linea(artista: String, fecha: String, repartoViejo: Boolean): String {
        val base = linea(artista, fecha)
        return if (repartoViejo) "$base · $REPARTO_VIEJO" else base
    }

    fun sonando(aplicacion: String, artista: String): String {
        val a = if (aplicacion.isEmpty()) SONANDO else "$SONANDO · $aplicacion"
        return if (artista.isEmpty()) a else "$a · $artista"
    }

    fun pie(cantidad: Int): String = (if (cantidad == 1) "1 canción" else "$cantidad canciones") + " · " + PIE_PRIVACIDAD

    fun recordEnFila(modo: Int, racha: Int): String = "${nombreDeModo(modo)} · racha $racha"

    fun detalleDeModo(modo: Int, p: Int, racha: Int): String = "${nombreDeModo(modo)}: ${puntos(p)} puntos · racha $racha"

    fun recordDeLaCaja(p: Int, racha: Int): String = "Récord: ${puntos(p)} puntos · mejor racha $racha"

    fun borrarDe(indice: Int): String = "Borrar: " + CaducidadDeCanciones.ETIQUETAS[CaducidadDeCanciones.valido(indice)].lowercase()
}
