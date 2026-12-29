package com.dremarc.juegoderitmo

import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

class RitmoVisual {
    var factor = 1f
        private set
    var fase = 0f
        private set
    var reloj = 0f
        private set
    var enLatido = false
        private set

    private var omega = OMEGA_LIBRE

    fun reiniciar() {
        factor = 1f
        fase = 0f
        reloj = 0f
        omega = OMEGA_LIBRE
        enLatido = false
    }

    fun avanzar(segundos: Float, bpm: Double, conocido: Boolean, intensidad: Float, sonando: Boolean, fraccionDeLatido: Float = Float.NaN) {
        if (segundos <= 0f) return
        val dt = min(segundos, 0.1f)
        factor += (objetivo(bpm, conocido, intensidad, sonando) - factor) * (1f - exp(-dt / SEGUNDOS_DE_SUAVIZADO))
        reloj += dt * factor
        if (reloj > RELOJ_MAXIMO) reloj -= RELOJ_MAXIMO

        val atado = sonando && conocido && bpm > 0.0
        enLatido = atado
        val destino = if (atado) OMEGA_POR_LATIDO * latidosPorSegundo(bpm) else OMEGA_LIBRE * factor
        omega += (destino - omega) * (1f - exp(-dt / SEGUNDOS_DE_LA_FRECUENCIA))

        var correccion = 0f
        if (atado && !fraccionDeLatido.isNaN()) {
            val deseada = PI.toFloat() * (fraccionDeLatido - floor(fraccionDeLatido))
            var error = (deseada - fase) % PI.toFloat()
            if (error > PI.toFloat() / 2f) error -= PI.toFloat()
            if (error < -PI.toFloat() / 2f) error += PI.toFloat()
            val tope = omega * TOPE_DE_CORRECCION
            correccion = (error * GANANCIA_DE_FASE).coerceIn(-tope, tope)
        }
        fase += (omega + correccion) * dt
        if (fase >= DOS_PI) fase -= DOS_PI
        if (fase < 0f) fase += DOS_PI
    }

    companion object {
        const val FACTOR_MINIMO = 0.5f
        const val FACTOR_MAXIMO = 1.8f
        const val FACTOR_EN_SILENCIO = 0.55f
        const val FACTOR_DESCONOCIDO = 1f
        const val SEGUNDOS_DE_SUAVIZADO = 1.5f
        const val CONFIANZA_MINIMA = 0.35f
        const val SEGUNDOS_DE_SILENCIO = 0.8f
        const val OMEGA_LIBRE = 7f
        const val OMEGA_POR_LATIDO = PI.toFloat()
        const val LATIDOS_MINIMOS_POR_SEGUNDO = 1f
        const val LATIDOS_MAXIMOS_POR_SEGUNDO = 3f
        private const val SEGUNDOS_DE_LA_FRECUENCIA = 0.8f
        private const val GANANCIA_DE_FASE = 1.5f
        private const val TOPE_DE_CORRECCION = 0.5f
        private const val DOS_PI = (2.0 * PI).toFloat()
        private const val RELOJ_MAXIMO = 4096f

        fun objetivo(bpm: Double, conocido: Boolean, intensidad: Float, sonando: Boolean): Float {
            if (!sonando) return FACTOR_EN_SILENCIO
            if (!conocido || bpm <= 0.0) return FACTOR_DESCONOCIDO
            val tempo = ((bpm - 70.0) / 110.0).coerceIn(0.0, 1.0).toFloat()
            val peso = 0.5f + 0.5f * intensidad.coerceIn(0f, 1f)
            return (0.6f + 0.9f * tempo * peso).coerceIn(FACTOR_MINIMO, FACTOR_MAXIMO)
        }

        fun latidosPorSegundo(bpm: Double): Float {
            var l = (bpm / 60.0).toFloat()
            if (l <= 0f) return LATIDOS_MINIMOS_POR_SEGUNDO
            while (l > LATIDOS_MAXIMOS_POR_SEGUNDO) l /= 2f
            while (l < LATIDOS_MINIMOS_POR_SEGUNDO) l *= 2f
            return max(LATIDOS_MINIMOS_POR_SEGUNDO, min(LATIDOS_MAXIMOS_POR_SEGUNDO, l))
        }
    }
}
