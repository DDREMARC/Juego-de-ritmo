package com.dremarc.juegoderitmo

class MarcadorDeCaptura {
    @Volatile var porcentaje = -1
        private set
    @Volatile var titulo = ""
        private set
    @Volatile private var ultimaMs = Double.NEGATIVE_INFINITY
    @Volatile var claveSonando = 0L
        private set
    @Volatile var duracionSonando = 0
        private set
    @Volatile var aplicacionSonando = ""
        private set
    @Volatile private var ultimaAppMs = Double.NEGATIVE_INFINITY

    fun publicarApp(clave: Long, duracionMs: Int, aplicacion: String, ahoraMs: Double) {
        claveSonando = clave
        duracionSonando = duracionMs
        aplicacionSonando = aplicacion
        ultimaAppMs = ahoraMs
    }

    fun appVigente(ahoraMs: Double): Boolean = aplicacionSonando.isNotEmpty() && ahoraMs - ultimaAppMs <= VIGENCIA_MS

    fun publicar(titulo: String, porcentaje: Int, ahoraMs: Double) {
        this.titulo = titulo
        this.porcentaje = porcentaje
        ultimaMs = ahoraMs
    }

    fun limpiar() {
        porcentaje = -1
        titulo = ""
        ultimaMs = Double.NEGATIVE_INFINITY
        aplicacionSonando = ""
        claveSonando = 0L
        duracionSonando = 0
        ultimaAppMs = Double.NEGATIVE_INFINITY
    }

    fun vigente(ahoraMs: Double): Boolean = porcentaje >= 0 && ahoraMs - ultimaMs <= VIGENCIA_MS

    companion object {
        const val VIGENCIA_MS = 3000.0
        val COMPARTIDO = MarcadorDeCaptura()
    }
}

class LineaDeCaptura {
    var texto = ""
        private set
    var textoDeLaBarra = ""
        private set
    var porcentaje = -1
        private set
    private var ultimoPorcentaje = -2
    private var ultimoTitulo = ""

    fun actualizar(titulo: String, porcentaje: Int): String {
        if (porcentaje == ultimoPorcentaje && (titulo === ultimoTitulo || titulo == ultimoTitulo)) return texto
        if (porcentaje != ultimoPorcentaje) {
            textoDeLaBarra = EstadoDeCaptura.textoDeLaBarra(porcentaje)
            this.porcentaje = porcentaje
        }
        ultimoPorcentaje = porcentaje
        ultimoTitulo = titulo
        val base = EstadoDeCaptura.texto(porcentaje)
        texto = if (base.isEmpty() || titulo.isEmpty()) base else titulo + SEPARADOR + base
        return texto
    }

    fun actualizarDesde(
        juegoEscucha: Boolean,
        tituloDelJuego: String,
        porcentajeDelJuego: Int,
        servicio: MarcadorDeCaptura,
        ahoraMs: Double,
    ): String =
        if (!juegoEscucha && servicio.vigente(ahoraMs)) actualizar(servicio.titulo, servicio.porcentaje)
        else actualizar(tituloDelJuego, porcentajeDelJuego)

    companion object {
        const val SEPARADOR = "  \u00b7  "
    }
}

class AppDeLaFila {
    private var clave = 0L
    private var duracion = 0
    private var aplicacion = ""

    fun actualizarDesde(
        juegoEscucha: Boolean,
        claveDelJuego: Long,
        duracionDelJuego: Int,
        aplicacionDelJuego: String,
        servicio: MarcadorDeCaptura,
        ahoraMs: Double,
    ) {
        if (!juegoEscucha && servicio.appVigente(ahoraMs)) {
            clave = servicio.claveSonando
            duracion = servicio.duracionSonando
            aplicacion = servicio.aplicacionSonando
        } else {
            clave = claveDelJuego
            duracion = duracionDelJuego
            aplicacion = aplicacionDelJuego
        }
    }

    val claveActual: Long get() = clave

    val duracionActual: Int get() = duracion

    val aplicacionActual: String get() = aplicacion

    fun deLaFila(hash: Long, duracionMs: Int): String =
        if (aplicacion.isEmpty() || hash != clave || Math.abs(duracionMs - duracion) > MemoriaDeCanciones.TOLERANCIA_MS) "" else aplicacion
}

class RitmoDeMuestreo(private val periodoSegundos: Float) {
    private var restante = 0f

    fun toca(segundos: Float): Boolean {
        restante -= segundos
        if (restante > 0f) return false
        restante = periodoSegundos
        return true
    }
}

object QuienCaptura {
    enum class Quien { APP, SERVICIO, NADIE }

    fun decidir(oidoDisponible: Boolean, enPrimerPlano: Boolean, modoCapturador: Boolean, hayMusica: Boolean): Quien = when {
        JuegoALaVista.calcular(oidoDisponible, enPrimerPlano) -> Quien.APP
        modoCapturador && hayMusica -> Quien.SERVICIO
        else -> Quien.NADIE
    }
}
