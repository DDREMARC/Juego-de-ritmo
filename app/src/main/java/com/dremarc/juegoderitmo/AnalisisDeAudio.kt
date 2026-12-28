package com.dremarc.juegoderitmo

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
    val golpesDeBandaAhora = BooleanArray(3)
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
    }

    private companion object {
        const val SEGUNDOS_ENTRE_PREGUNTAS = 0.25f
    }
}
