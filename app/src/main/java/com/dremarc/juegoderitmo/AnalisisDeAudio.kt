package com.dremarc.juegoderitmo

import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min

class AnalisisDeAudio(
    private val oido: FuenteDeAudio,
    private val hayMusica: () -> Boolean,
    private val volumen: () -> Int,
) {
    private var tasaUsada = oido.tasaDeMuestreoHz
    var detector = DetectorDeGolpes(tasaUsada)
        private set
    private val silencio = DetectorDeSilencio()
    private var capturaAnterior = -1L
    private var volumenActual = 0
    private var segundosSinPreguntar = SEGUNDOS_ENTRE_PREGUNTAS

    var muestras: IntArray? = null
        private set
    var capturaNueva = false
        private set
    var procesada = false
        private set
    var edadMs = 0.0
        private set
    var golpeAhora = false
        private set
    var golpeDeGravesAhora = false
        private set
    var repartoAdaptativo = false
    val pocoGrave: Float
        get() = detector.pocoGrave
    val golpesDeBandaAhora = BooleanArray(3)
    val alturasDeBanda = FloatArray(DetectorDeGolpes.TECLAS)
    private val maximosDeBanda = FloatArray(DetectorDeGolpes.TECLAS) { NIVEL_MINIMO }
    var suena = false
        private set
    var estado = Estado.OYENDO
        private set

    val activo: Boolean
        get() = estado == Estado.OYENDO && suena && muestras != null

    fun avanzar(segundos: Float, horaMs: Double) {
        if (oido.tasaDeMuestreoHz != tasaUsada) {
            tasaUsada = oido.tasaDeMuestreoHz
            detector = DetectorDeGolpes(tasaUsada)
        }
        detector.repartoAdaptativo = repartoAdaptativo
        val lectura = oido.leer()
        muestras = lectura
        val capturaActual = oido.capturas
        capturaNueva = capturaActual == 0L || capturaActual != capturaAnterior
        capturaAnterior = capturaActual
        edadMs = oido.edadDelAudioMs().toDouble()
        procesada = lectura != null && capturaNueva
        golpeAhora = procesada && detector.procesar(lectura!!, horaMs - edadMs)
        golpeDeGravesAhora = procesada && detector.golpeDeGraves
        for (k in golpesDeBandaAhora.indices) golpesDeBandaAhora[k] = procesada && detector.golpeDeBanda[k]
        segundosSinPreguntar += segundos
        if (segundosSinPreguntar >= SEGUNDOS_ENTRE_PREGUNTAS) {
            suena = hayMusica()
            volumenActual = volumen()
            segundosSinPreguntar = 0f
        }
        estado = silencio.revisar(lectura, segundos, suena, volumenActual)
        if (activo && segundos > 0f) actualizarAlturas(segundos)
    }

    fun reiniciarReparto() {
        detector.reiniciarReparto()
    }

    private fun actualizarAlturas(segundos: Float) {
        val olvido = exp(-segundos / SEGUNDOS_DE_MEMORIA)
        for (k in alturasDeBanda.indices) {
            val nivel = detector.niveles[k]
            maximosDeBanda[k] = max(max(NIVEL_MINIMO, maximosDeBanda[k] * olvido), nivel)
            alturasDeBanda[k] = min(1f, nivel / maximosDeBanda[k])
        }
    }

    private companion object {
        const val SEGUNDOS_ENTRE_PREGUNTAS = 0.25f
        const val SEGUNDOS_DE_MEMORIA = 6f
        const val NIVEL_MINIMO = 0.05f
    }
}
