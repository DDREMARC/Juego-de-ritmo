package com.dremarc.juegoderitmo

import kotlin.math.max

class CapturaSinJuego(
    oido: FuenteDeAudio,
    hayMusica: () -> Boolean,
    volumen: () -> Int,
    private val memoria: MemoriaDeLaCancion,
    hayAcceso: () -> Boolean,
    leerFicha: () -> FichaDeMusica?,
    private val juegoActivo: () -> Boolean,
    private val marcador: MarcadorDeCaptura = MarcadorDeCaptura.COMPARTIDO,
) {
    private val analisis = AnalisisDeAudio(oido, hayMusica, volumen)
    private val seguimiento = SeguimientoDeLaFicha(hayAcceso, leerFicha)
    private val predictor = PredictorDeRitmo()
    private val reloj = RelojDeLaCancion()
    private var tiempoMs = 0.0
    private var pausadoPorElJuego = false
    private var claveDeLaCancion = ""
    private val ritmoDeAviso = RitmoDeMuestreo(PERIODO_DE_AVISO_S)

    val pausada: Boolean get() = pausadoPorElJuego
    val suena: Boolean get() = analisis.suena
    val activa: Boolean get() = !pausadoPorElJuego && analisis.activo

    fun avanzar(segundos: Float, horaMs: Double) {
        if (juegoActivo()) {
            if (!pausadoPorElJuego) {
                pausadoPorElJuego = true
                cerrarLaCancion()
                marcador.limpiar()
            }
            return
        }
        pausadoPorElJuego = false
        analisis.avanzar(segundos, horaMs)
        seguimiento.avanzar(segundos, horaMs)
        val activo = analisis.activo
        val ficha = seguimiento.ficha
        val posicion = seguimiento.posicion(horaMs)
        memoria.avanzar(ficha, posicion, seguimiento.accesoALaMusica, activo, analisis.edadMs.toFloat(), analisis.golpesDeBandaAhora, analisis.procesada, horaMs, analisis.alturasDeBanda)
        analisis.repartoAdaptativo = memoria.repartoAdaptativo
        val clave = if (ficha == null) "" else ficha.titulo + "\u0000" + ficha.artista + "\u0000" + ficha.duracionMs
        if (ritmoDeAviso.toca(segundos)) {
            marcador.publicar(memoria.tituloDeLaCancion, memoria.porcentajeCapturado, horaMs)
            marcador.publicarApp(memoria.claveSonando, memoria.duracionSonando, memoria.aplicacionSonando, horaMs)
        }
        if (clave != claveDeLaCancion) {
            claveDeLaCancion = clave
            analisis.reiniciarReparto()
            reiniciarElRitmo()
        }
        if (activo && ficha != null && ficha.reproduciendo) {
            tiempoMs += segundos * 1000.0
            if (segundos > 0f) predictor.agregar(if (analisis.capturaNueva) analisis.detector.ultimaSubida.toFloat() else 0f, max(0.0, tiempoMs - analisis.edadMs.coerceIn(0.0, 80.0)))
            reloj.avanzar(posicion, tiempoMs)
            if (ficha.esMusica) memoria.muestrearRitmo(predictor.periodoMs, predictor.faseMs, predictor.confianza, reloj.valor, horaMs)
        } else {
            reloj.valor = Double.NaN
        }
    }

    fun terminar() {
        cerrarLaCancion()
        marcador.limpiar()
    }

    private fun cerrarLaCancion() {
        memoria.alPausar()
        claveDeLaCancion = ""
        reiniciarElRitmo()
    }

    private fun reiniciarElRitmo() {
        predictor.reiniciar()
        reloj.valor = Double.NaN
        tiempoMs = 0.0
    }

    private companion object {
        const val PERIODO_DE_AVISO_S = 0.5f
    }
}
