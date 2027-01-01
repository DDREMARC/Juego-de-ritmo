package com.dremarc.juegoderitmo

object TextosDeLaLista {
    val MODOS = arrayOf("Orbe", "Piano", "Ola", "Nave", "Monigote")
    val FILTROS_DE_PUNTAJES = Array(MODOS.size + 1) { if (it == 0) "Todos" else MODOS[it - 1] }
    const val TITULO_DE_PUNTAJES = "Puntajes"
    const val BOTON_DE_PUNTAJES = "Puntajes"
    const val TU_MEJOR = "Tu mejor"
    const val CANCION_BORRADA = "Canción borrada"
    const val CANCION_SIN_NOMBRE = "Canción sin nombre aún"
    const val SIN_PUNTAJES = "Todavía no tienes puntajes. ¡Juega una canción!"
    const val SIN_PUNTAJES_EN_EL_MODO = "Todavía no tienes puntajes en este modo."
    const val CARGANDO_PUNTAJES = "Cargando…"
    const val SIN_MEJOR = "—"
    const val SIN_RECORD = "Sin récord"
    const val APRENDIDA = "Aprendida"
    const val RECORD = "Récord"
    const val SONANDO = "Sonando ahora"
    const val CERRAR = "Cerrar"
    const val SIN_CANCIONES_DEL_RITMO = "Ninguna canción con este ritmo."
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

    fun linea(artista: String, fecha: String, grupo: Int = GrupoDeRitmo.SIN_DATOS): String {
        val g = GrupoDeRitmo.nombre(grupo)
        val resto = if (g.isEmpty()) fecha else "$g · $fecha"
        return if (artista.isEmpty()) resto else "$artista · $resto"
    }

    fun linea(artista: String, fecha: String, repartoViejo: Boolean): String = linea(artista, fecha, GrupoDeRitmo.SIN_DATOS, repartoViejo)

    fun linea(artista: String, fecha: String, grupo: Int, repartoViejo: Boolean): String {
        val base = linea(artista, fecha, grupo)
        return if (repartoViejo) "$base · $REPARTO_VIEJO" else base
    }

    fun sonando(aplicacion: String, artista: String, grupo: Int = GrupoDeRitmo.SIN_DATOS): String {
        val a = if (aplicacion.isEmpty()) SONANDO else "$SONANDO · $aplicacion"
        val b = if (artista.isEmpty()) a else "$a · $artista"
        val g = GrupoDeRitmo.nombre(grupo)
        return if (g.isEmpty()) b else "$b · $g"
    }

    fun pie(cantidad: Int): String = (if (cantidad == 1) "1 canción" else "$cantidad canciones") + " · " + PIE_PRIVACIDAD

    fun total(puntos: Int, tiempo: String, canciones: Int): String =
        "Puntos: ${puntos(puntos)}   ·   Tiempo: $tiempo   ·   " + (if (canciones == 1) "1 canción" else "$canciones canciones")

    fun recordEnFila(modo: Int, racha: Int): String = "${nombreDeModo(modo)} · racha $racha"

    fun detalleDePuntaje(artista: String, modo: Int, racha: Int): String {
        val base = recordEnFila(modo, racha)
        return if (artista.isEmpty()) base else "$artista · $base"
    }

    fun detalleDeModo(modo: Int, p: Int, racha: Int): String = "${nombreDeModo(modo)}: ${puntos(p)} puntos · racha $racha"

    fun recordDeLaCaja(p: Int, racha: Int): String = "Récord: ${puntos(p)} puntos · mejor racha $racha"

    fun borrarDe(indice: Int): String = "Borrar: " + CaducidadDeCanciones.ETIQUETAS[CaducidadDeCanciones.valido(indice)].lowercase()
}
