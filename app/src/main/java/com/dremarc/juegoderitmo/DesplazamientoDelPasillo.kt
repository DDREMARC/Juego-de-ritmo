package com.dremarc.juegoderitmo

import kotlin.math.abs
import kotlin.math.exp

class DesplazamientoDelPasillo(semilla: Int = 0x2F6E2B1) {
    var valor = 0f
        private set

    private val semillaInicial = if (semilla == 0) 1 else semilla
    private var estado = semillaInicial
    private var objetivo = 0f
    private var segundosActivo = 0f
    private var segundosDesdeCambio = 0f
    private var golpesDesdeCambio = 0
    private var golpesParaCambiar = GOLPES_MINIMOS
    private var referenciaDeIntensidad = 0f

    fun reiniciar() {
        estado = semillaInicial
        valor = 0f
        objetivo = 0f
        segundosActivo = 0f
        segundosDesdeCambio = 0f
        golpesDesdeCambio = 0
        golpesParaCambiar = GOLPES_MINIMOS
        referenciaDeIntensidad = 0f
    }

    fun avanzar(segundos: Float, velocidadVertical: Float, golpe: Boolean, intensidad: Float) {
        if (segundos <= 0f) return
        segundosActivo += segundos
        segundosDesdeCambio += segundos
        if (golpe) golpesDesdeCambio++
        if (segundosActivo >= SEGUNDOS_DE_INICIO) decidir(intensidad)
        val deseado = (objetivo - valor) * (1f - exp(-segundos / SEGUNDOS_DE_SUAVIZADO))
        val tope = MAXIMO_FRACCION_DE_LA_VELOCIDAD * velocidadVertical * segundos
        valor += deseado.coerceIn(-tope, tope)
        valor = valor.coerceIn(-AMPLITUD, AMPLITUD)
    }

    private fun decidir(intensidad: Float) {
        if (segundosDesdeCambio < SEGUNDOS_MINIMOS_ENTRE_CAMBIOS) return
        val seccion = abs(intensidad - referenciaDeIntensidad) >= UMBRAL_DE_SECCION
        val alRitmo = golpesDesdeCambio >= golpesParaCambiar
        if (!seccion && !alRitmo) return
        val paso = PASO_MINIMO + (PASO_MAXIMO - PASO_MINIMO) * (if (seccion) 1f else azar())
        val sube = if (abs(objetivo) > AMPLITUD * 0.6f) objetivo < 0f else azar() < 0.5f
        objetivo = (objetivo + (if (sube) paso else -paso)).coerceIn(-AMPLITUD, AMPLITUD)
        referenciaDeIntensidad = intensidad
        segundosDesdeCambio = 0f
        golpesDesdeCambio = 0
        golpesParaCambiar = GOLPES_MINIMOS + (azar() * (GOLPES_EXTRA + 1)).toInt().coerceAtMost(GOLPES_EXTRA)
    }

    private fun azar(): Float {
        estado = estado xor (estado shl 13)
        estado = estado xor (estado ushr 17)
        estado = estado xor (estado shl 5)
        return (estado ushr 8) / 16777216f
    }

    companion object {
        const val AMPLITUD = 0.12f
        const val PASO_MINIMO = 0.05f
        const val PASO_MAXIMO = 0.11f
        const val MAXIMO_FRACCION_DE_LA_VELOCIDAD = 0.2f
        const val SEGUNDOS_DE_INICIO = 4f
        const val SEGUNDOS_MINIMOS_ENTRE_CAMBIOS = 1.5f
        const val SEGUNDOS_DE_SUAVIZADO = 0.4f
        const val UMBRAL_DE_SECCION = 0.2f
        const val GOLPES_MINIMOS = 2
        const val GOLPES_EXTRA = 2
    }
}
