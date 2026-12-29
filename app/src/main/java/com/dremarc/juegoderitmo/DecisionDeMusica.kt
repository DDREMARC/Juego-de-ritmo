package com.dremarc.juegoderitmo

enum class UsoDeAudio { MEDIOS, JUEGO, NOTIFICACION, ASISTENTE, LLAMADA, ALARMA, OTRO, DESCONOCIDO }

enum class TipoDeContenido { MUSICA, VOZ, PELICULA, SONIDO, DESCONOCIDO }

class ConfigDeAudio(val uso: UsoDeAudio, val contenido: TipoDeContenido) {
    fun pareceMusica(): Boolean =
        (uso == UsoDeAudio.MEDIOS || uso == UsoDeAudio.DESCONOCIDO) &&
            (contenido == TipoDeContenido.MUSICA || contenido == TipoDeContenido.DESCONOCIDO)

    companion object {
        fun usoDe(codigo: Int): UsoDeAudio = when (codigo) {
            0 -> UsoDeAudio.DESCONOCIDO
            1 -> UsoDeAudio.MEDIOS
            14 -> UsoDeAudio.JUEGO
            5, 6, 7, 8, 9, 10 -> UsoDeAudio.NOTIFICACION
            11, 12, 13, 16 -> UsoDeAudio.ASISTENTE
            2, 3 -> UsoDeAudio.LLAMADA
            4 -> UsoDeAudio.ALARMA
            else -> UsoDeAudio.OTRO
        }

        fun contenidoDe(codigo: Int): TipoDeContenido = when (codigo) {
            2 -> TipoDeContenido.MUSICA
            1 -> TipoDeContenido.VOZ
            3 -> TipoDeContenido.PELICULA
            4 -> TipoDeContenido.SONIDO
            else -> TipoDeContenido.DESCONOCIDO
        }

        fun de(usage: Int, contentType: Int): ConfigDeAudio = ConfigDeAudio(usoDe(usage), contenidoDe(contentType))
    }
}

class VeredictoDeMusica(val esMusica: Boolean, val motivo: Motivo, val ficha: FichaDeMusica?) {
    enum class Motivo { MUSICA, SIN_SESION, OTRO_SONIDO, SONIDO_SIN_SESION, SESION_SIN_DATOS, OTRAS_CANCIONES, DESFASADAS, APP_NO_MUSICAL }
}

object DecisionDeMusica {
    const val MS_MAXIMOS_FUERA_DE_COMPAS = 1500L
    const val SEPARADOR_DE_APPS = " + "
    const val MS_DE_RETENCION_DE_SONIDO_AJENO = 2500L
    const val EVALUACIONES_PARA_EXCESO = 2

    fun tieneDatos(f: FichaDeMusica): Boolean = f.titulo.isNotBlank() && f.duracionMs > 0L

    fun haySonidoAjeno(configs: List<ConfigDeAudio>): Boolean = configs.any { !it.pareceMusica() }

    fun hayExceso(configs: List<ConfigDeAudio>?, sonando: List<FichaDeMusica>): Boolean {
        if (configs == null || configs.isEmpty()) return false
        val validas = sonando.count { tieneDatos(it) }
        return configs.count { it.pareceMusica() } > validas
    }

    fun evaluar(
        configs: List<ConfigDeAudio>?,
        sonando: List<FichaDeMusica>,
        msDesdeSonidoAjeno: Long = Long.MAX_VALUE,
        rachaDeExceso: Int = EVALUACIONES_PARA_EXCESO,
    ): VeredictoDeMusica {
        val primera = sonando.firstOrNull() ?: return VeredictoDeMusica(true, VeredictoDeMusica.Motivo.SIN_SESION, null)
        for (f in sonando) if (!f.appDeMusica) return VeredictoDeMusica(false, VeredictoDeMusica.Motivo.APP_NO_MUSICAL, primera.copy(esMusica = false))
        val validas = sonando.filter { tieneDatos(it) }
        if (validas.isEmpty()) return VeredictoDeMusica(false, VeredictoDeMusica.Motivo.SESION_SIN_DATOS, primera.copy(esMusica = false))
        val base = validas[0]
        if (validas.size < sonando.size) return no(base, VeredictoDeMusica.Motivo.SESION_SIN_DATOS)
        if (msDesdeSonidoAjeno < MS_DE_RETENCION_DE_SONIDO_AJENO) return no(base, VeredictoDeMusica.Motivo.OTRO_SONIDO)
        if (configs != null && configs.isNotEmpty()) {
            var musicales = 0
            for (c in configs) {
                if (c.pareceMusica()) musicales++ else return no(base, VeredictoDeMusica.Motivo.OTRO_SONIDO)
            }
            if (musicales > validas.size && rachaDeExceso >= EVALUACIONES_PARA_EXCESO) return no(base, VeredictoDeMusica.Motivo.SONIDO_SIN_SESION)
        }
        if (validas.size == 1) return VeredictoDeMusica(true, VeredictoDeMusica.Motivo.MUSICA, base.copy(esMusica = true))
        for (i in 1 until validas.size) {
            val o = validas[i]
            if (!mismaCancion(base, o)) return no(base, VeredictoDeMusica.Motivo.OTRAS_CANCIONES)
            if (Math.abs(base.posicionMs - o.posicionMs) > MS_MAXIMOS_FUERA_DE_COMPAS) return no(base, VeredictoDeMusica.Motivo.DESFASADAS)
        }
        val apps = LinkedHashSet<String>()
        for (f in validas) if (f.aplicacion.isNotBlank()) apps.add(f.aplicacion.trim())
        val nombre = if (apps.isEmpty()) base.aplicacion else apps.joinToString(SEPARADOR_DE_APPS)
        return VeredictoDeMusica(true, VeredictoDeMusica.Motivo.MUSICA, base.copy(aplicacion = nombre, esMusica = true))
    }

    private fun no(base: FichaDeMusica, motivo: VeredictoDeMusica.Motivo) = VeredictoDeMusica(false, motivo, base.copy(esMusica = false))

    fun mismaCancion(a: FichaDeMusica, b: FichaDeMusica): Boolean =
        a.titulo.trim().equals(b.titulo.trim(), ignoreCase = true) &&
            Math.abs(a.duracionMs - b.duracionMs) <= MemoriaDeCanciones.TOLERANCIA_MS
}
