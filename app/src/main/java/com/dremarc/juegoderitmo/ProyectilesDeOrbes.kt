package com.dremarc.juegoderitmo

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

object ProyectilesDeOrbes {
    const val ESCALA_MINIMA = 0.7f
    const val ESCALA_MAXIMA = 1.25f

    const val RADIO_DE_LA_BOLA = 0.024f
    const val UNIDAD_DE_LA_BOLA = RADIO_DE_LA_BOLA / 34f
    const val MEDIO_ANCHO_DEL_CRISTAL = 0.016f
    const val UNIDAD_DEL_CRISTAL = MEDIO_ANCHO_DEL_CRISTAL / 17f
    const val PUNTA_DEL_CRISTAL = 56f
    const val COLA_DEL_CRISTAL = 42f
    const val UNIDADES_DE_ANILLO_DENTRO = 17f
    const val UNIDADES_DE_ANILLO_FUERA = 15f
    const val UNIDAD_DEL_ANILLO = 0.02f / 16f
    const val ONDAS_DEL_ANILLO = 14
    const val AMPLITUD_DE_LA_ONDA = 4f
    const val DISTANCIA_PARA_FIJAR = 0.32f
    const val IMPULSO_DE_LANZAMIENTO = 0.6f
    const val SEGUNDOS_DEL_IMPULSO = 0.12f
    const val LARGO_DEL_AVISO = 0.12f
    const val FACTOR_DE_SEGURIDAD_DE_ALCANCE = 0.8f
    const val PASO_DE_BUSQUEDA = 0.05f
    const val BUSQUEDA_MAXIMA = 0.45f

    fun escalaPorFuerza(fuerza: Float): Float = ESCALA_MINIMA + (ESCALA_MAXIMA - ESCALA_MINIMA) * fuerza.coerceIn(0f, 1f)

    fun rapidezPorFuerza(fuerza: Float): Float = ESCALA_MINIMA + ESCALA_MAXIMA - escalaPorFuerza(fuerza)

    fun impulsoDeLanzamiento(edad: Float): Float = 1f + IMPULSO_DE_LANZAMIENTO * exp(-max(0f, edad) / SEGUNDOS_DEL_IMPULSO)

    fun sigueGuiando(distancia: Float): Boolean = distancia > DISTANCIA_PARA_FIJAR

    fun abertura(hueco: Float, radio: Float): Float = if (radio <= hueco) PI.toFloat() else min(PI.toFloat(), hueco / radio)

    fun dentroDelHueco(diferenciaDeAngulo: Float, radio: Float, hueco: Float, radioDelJugador: Float): Boolean =
        abs(diferenciaDeAngulo) * radio <= hueco - radioDelJugador

    fun mitadDeLaBandaDelAnillo(escala: Float): Float = (UNIDADES_DE_ANILLO_DENTRO + UNIDADES_DE_ANILLO_FUERA) / 2f * UNIDAD_DEL_ANILLO * escala

    fun desplazamientoDeLaBandaDelAnillo(escala: Float): Float = (UNIDADES_DE_ANILLO_FUERA - UNIDADES_DE_ANILLO_DENTRO) / 2f * UNIDAD_DEL_ANILLO * escala

    fun tocaLaBandaDelAnillo(distancia: Float, radio: Float, escala: Float, radioDelJugador: Float): Boolean =
        abs(distancia - (radio + desplazamientoDeLaBandaDelAnillo(escala))) < mitadDeLaBandaDelAnillo(escala) + radioDelJugador

    fun distanciaAlSegmento(px: Float, py: Float, ax: Float, ay: Float, bx: Float, by: Float): Float {
        val vx = bx - ax
        val vy = by - ay
        val largo2 = vx * vx + vy * vy
        val t = if (largo2 <= 1e-12f) 0f else (((px - ax) * vx + (py - ay) * vy) / largo2).coerceIn(0f, 1f)
        return hypot(px - (ax + vx * t), py - (ay + vy * t))
    }

    fun radioDelCristal(escala: Float): Float = MEDIO_ANCHO_DEL_CRISTAL * escala

    fun extremoDelanteroDelCristal(escala: Float): Float = PUNTA_DEL_CRISTAL * UNIDAD_DEL_CRISTAL * escala

    fun extremoTraseroDelCristal(escala: Float): Float = -COLA_DEL_CRISTAL * UNIDAD_DEL_CRISTAL * escala

    fun tocaElCristal(lx: Float, ly: Float, escala: Float, radioDelJugador: Float): Boolean {
        val u = UNIDAD_DEL_CRISTAL * escala
        val desde = -(COLA_DEL_CRISTAL - 17f) * u
        val hasta = (PUNTA_DEL_CRISTAL - 17f) * u
        val fuera = if (lx < desde) desde - lx else if (lx > hasta) lx - hasta else 0f
        return hypot(fuera, ly) < 17f * u + radioDelJugador
    }

    fun alcanceDeSegundos(segundos: Float, velocidad: Float, efectos: EfectosDeEstado?): Float {
        val s = max(0f, segundos) * FACTOR_DE_SEGURIDAD_DE_ALCANCE
        return efectos?.alcanceVertical(s, velocidad) ?: (velocidad * s)
    }

    fun objetivoDelHueco(jugadorY: Float, deseado: Float, minimo: Float, maximo: Float, alcance: Float): Float {
        val bajo = if (minimo <= maximo) minimo else (minimo + maximo) / 2f
        val alto = if (minimo <= maximo) maximo else bajo
        val centro = jugadorY.coerceIn(bajo, alto)
        val desde = max(bajo, centro - alcance)
        val hasta = min(alto, centro + alcance)
        return deseado.coerceIn(desde, hasta)
    }

    fun hayCarrilLibre(
        apuntadoY: Float,
        cantidad: Int,
        separacion: Float,
        jugadorY: Float,
        minimo: Float,
        maximo: Float,
        alcance: Float,
        holgura: Float,
    ): Boolean {
        val mitad = (cantidad - 1) / 2f
        var seguro = true
        for (k in 0 until cantidad) if (abs(jugadorY - (apuntadoY + (k - mitad) * separacion)) < holgura) seguro = false
        if (seguro && jugadorY >= minimo && jugadorY <= maximo) return true
        for (j in 0..cantidad) {
            val y = apuntadoY + (j - mitad - 0.5f) * separacion
            if (y < minimo || y > maximo) continue
            if (abs(y - jugadorY) <= alcance) return true
        }
        return false
    }

    fun desvioSeguroDelAbanico(
        jugadorY: Float,
        cantidad: Int,
        separacion: Float,
        minimo: Float,
        maximo: Float,
        alcance: Float,
        holgura: Float,
    ): Float {
        if (hayCarrilLibre(jugadorY, cantidad, separacion, jugadorY, minimo, maximo, alcance, holgura)) return 0f
        var k = 1
        while (k * PASO_DE_BUSQUEDA <= BUSQUEDA_MAXIMA) {
            val d = k * PASO_DE_BUSQUEDA
            if (hayCarrilLibre(jugadorY + d, cantidad, separacion, jugadorY, minimo, maximo, alcance, holgura)) return d
            if (hayCarrilLibre(jugadorY - d, cantidad, separacion, jugadorY, minimo, maximo, alcance, holgura)) return -d
            k++
        }
        return Float.NaN
    }
}
