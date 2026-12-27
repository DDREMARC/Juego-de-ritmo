package com.dremarc.juegoderitmo

class CalidadAdaptativa(
    periodoEsperado: Float = PERIODO_MINIMO,
    private val factorDeBajada: Float = 1.35f,
    private val factorDeSubida: Float = 1.08f,
    private val segundosParaBajar: Float = 2f,
    private val segundosParaSubir: Float = 8f,
    private val nivelMaximo: Int = 2,
) {
    var nivel = 0
        private set
    var periodoBase = maxOf(periodoEsperado, PERIODO_MINIMO)
        private set
    val umbralDeBajada: Float get() = periodoBase * factorDeBajada
    val umbralDeSubida: Float get() = periodoBase * factorDeSubida
    var suavizado = umbralDeSubida * 0.9f
        private set

    private var tiempoTotal = 0f
    private var segundosAltos = 0f
    private var segundosBajos = 0f
    private var esperaParaSubir = segundosParaSubir
    private var segundosDesdeSubir = Float.MAX_VALUE

    fun avanzar(segundos: Float): Int {
        if (segundos <= 0f || segundos > PAUSA_LARGA) return nivel
        suavizado += segundos / (TAU_DE_SUAVIZADO + segundos) * (segundos - suavizado)
        tiempoTotal += segundos
        if (segundosDesdeSubir < Float.MAX_VALUE) segundosDesdeSubir += segundos
        if (tiempoTotal < CALENTAMIENTO) return nivel
        if (suavizado > umbralDeBajada) {
            segundosAltos += segundos
            segundosBajos = 0f
        } else if (suavizado < umbralDeSubida) {
            segundosBajos += segundos
            segundosAltos = 0f
        } else {
            segundosAltos = 0f
            segundosBajos = 0f
        }
        if (segundosAltos >= segundosParaBajar && nivel < nivelMaximo) {
            if (segundosDesdeSubir < VENTANA_DE_REBOTE) esperaParaSubir = minOf(esperaParaSubir * 2f, ESPERA_MAXIMA)
            nivel++
            segundosAltos = 0f
            segundosBajos = 0f
        } else if (segundosBajos >= esperaParaSubir && nivel > 0) {
            nivel--
            segundosAltos = 0f
            segundosBajos = 0f
            segundosDesdeSubir = 0f
        }
        return nivel
    }

    fun ajustarPeriodo(periodo: Float) {
        if (periodo.isNaN() || periodo <= 0f) return
        periodoBase = periodo.coerceIn(PERIODO_MINIMO, PERIODO_MAXIMO)
    }

    fun reiniciar() {
        nivel = 0
        suavizado = umbralDeSubida * 0.9f
        tiempoTotal = 0f
        segundosAltos = 0f
        segundosBajos = 0f
        esperaParaSubir = segundosParaSubir
        segundosDesdeSubir = Float.MAX_VALUE
    }

    companion object {
        const val PERIODO_MINIMO = 1f / 60f
        const val PERIODO_MAXIMO = 1f / 24f
        const val TAU_DE_SUAVIZADO = 0.5f
        const val PAUSA_LARGA = 0.25f
        const val CALENTAMIENTO = 1.5f
        const val VENTANA_DE_REBOTE = 20f
        const val ESPERA_MAXIMA = 64f
    }
}
