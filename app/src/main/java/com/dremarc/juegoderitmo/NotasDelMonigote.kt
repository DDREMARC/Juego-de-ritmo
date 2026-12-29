package com.dremarc.juegoderitmo

import kotlin.math.abs
import kotlin.math.hypot

class NotasDelMonigote(
    private val rompePinchos: Boolean = ROMPE_PINCHOS,
    private val rompeSeguidores: Boolean = ROMPE_SEGUIDORES,
    private val rompePares: Boolean = ROMPE_PARES,
) {
    private val estados = IntArray(CAPACIDAD)
    private val llegadas = DoubleArray(CAPACIDAD)
    private val alturas = FloatArray(CAPACIDAD)
    private val velocidades = FloatArray(CAPACIDAD)
    private val indices = IntArray(CAPACIDAD)
    private val haciaArribaDe = BooleanArray(CAPACIDAD)
    private val edades = FloatArray(CAPACIDAD)
    private var segundosParaLaSiguiente = 0f

    var rotas = 0
        private set

    fun estado(i: Int) = estados[i]

    fun llegada(i: Int) = llegadas[i]

    fun y(i: Int) = alturas[i]

    fun indice(i: Int) = indices[i]

    fun haciaArriba(i: Int) = haciaArribaDe[i]

    fun edad(i: Int) = edades[i]

    fun viva(i: Int) = estados[i] == VIVA

    fun cantidadViva(): Int {
        var n = 0
        for (i in 0 until CAPACIDAD) if (estados[i] == VIVA) n++
        return n
    }

    fun reiniciar() {
        estados.fill(LIBRE)
        segundosParaLaSiguiente = 0f
        rotas = 0
    }

    fun soltar(llegadaMs: Double, y: Float, haciaArriba: Boolean, indice: Int): Boolean {
        for (i in 0 until CAPACIDAD) {
            if (estados[i] != LIBRE) continue
            estados[i] = VIVA
            llegadas[i] = llegadaMs
            alturas[i] = y
            velocidades[i] = if (haciaArriba) VELOCIDAD_INICIAL else -VELOCIDAD_INICIAL
            indices[i] = indice
            haciaArribaDe[i] = haciaArriba
            edades[i] = 0f
            return true
        }
        return false
    }

    fun alimentar(segundos: Float, goteando: Boolean, tiempoMs: Double, y: Float, haciaArriba: Boolean, indice: Int): Boolean {
        if (!goteando) {
            segundosParaLaSiguiente = minOf(segundosParaLaSiguiente, 0f)
            return false
        }
        segundosParaLaSiguiente -= segundos
        if (segundosParaLaSiguiente > 0f) return false
        segundosParaLaSiguiente = SEGUNDOS_ENTRE_NOTAS
        return soltar(tiempoMs, y, haciaArriba, indice)
    }

    fun avanzar(segundos: Float) {
        if (segundos <= 0f) return
        for (i in 0 until CAPACIDAD) {
            when (estados[i]) {
                VIVA -> {
                    edades[i] += segundos
                    llegadas[i] += segundos * 1000.0 * FACTOR_DE_AVANCE
                    val sentido = if (haciaArribaDe[i]) 1f else -1f
                    velocidades[i] += sentido * ACELERACION * segundos
                    if (abs(velocidades[i]) > VELOCIDAD_MAXIMA) velocidades[i] = sentido * VELOCIDAD_MAXIMA
                    alturas[i] += velocidades[i] * segundos
                    if (!haciaArribaDe[i] && alturas[i] <= Monigote.SUELO_Y) estallar(i)
                    if (haciaArribaDe[i] && alturas[i] >= Monigote.TECHO_Y) estallar(i)
                }
                ESTALLANDO -> {
                    edades[i] += segundos
                    if (edades[i] >= SEGUNDOS_DE_ESTALLIDO) estados[i] = LIBRE
                }
            }
        }
    }

    fun romperPinchos(pinchos: Pinchos): Int {
        if (!rompePinchos && !rompePares) return 0
        var rompidos = 0
        for (n in 0 until CAPACIDAD) {
            if (estados[n] != VIVA) continue
            for (i in 0 until pinchos.cantidad) {
                if (pinchos.resuelto(i)) continue
                if (abs(pinchos.llegada(i) - llegadas[n]) > Pinchos.MEDIO_ANCHO_MS + MARGEN_EN_MS) continue
                val golpea = if (pinchos.esPar(i)) {
                    rompePares && ParesDeCirculos.tocaUnaNota(pinchos.centro(i), pinchos.extension(i), alturas[n])
                } else {
                    rompePinchos && pinchos.enElTecho(i) == haciaArribaDe[n] &&
                        abs(alturas[n] - (if (haciaArribaDe[n]) Monigote.TECHO_Y else Monigote.SUELO_Y)) <= Pinchos.ALTURA + RADIO
                }
                if (!golpea) continue
                pinchos.romper(i)
                estallar(n)
                rompidos++
                break
            }
        }
        rotas += rompidos
        return rompidos
    }

    fun romperSeguidores(seguidores: Seguidores, tiempoMs: Double, velocidadDelMundo: Float, aspecto: Float, intensidad: Float): Int {
        if (!rompeSeguidores) return 0
        var rompidos = 0
        for (n in 0 until CAPACIDAD) {
            if (estados[n] != VIVA) continue
            val xn = MundoLateral.X_JUGADOR + ((llegadas[n] - tiempoMs) / 1000.0).toFloat() * velocidadDelMundo
            for (s in seguidores.lista) {
                if (s.fase != FaseDelSeguidor.SIGUIENDO && s.fase != FaseDelSeguidor.AVISO && s.fase != FaseDelSeguidor.FIJO) continue
                if (hypot((s.x - xn) * aspecto, s.y - alturas[n]) > RADIO + Seguidor.RADIO) continue
                s.deshacerse(intensidad)
                estallar(n)
                rompidos++
                break
            }
        }
        rotas += rompidos
        return rompidos
    }

    private fun estallar(i: Int) {
        estados[i] = ESTALLANDO
        edades[i] = 0f
    }

    companion object {
        const val ROMPE_PINCHOS = true
        const val ROMPE_SEGUIDORES = true
        const val ROMPE_PARES = false
        const val LIBRE = 0
        const val VIVA = 1
        const val ESTALLANDO = 2
        const val CAPACIDAD = 14
        const val SEGUNDOS_ENTRE_NOTAS = 0.14f
        const val VELOCIDAD_INICIAL = 0.35f
        const val ACELERACION = 1.6f
        const val VELOCIDAD_MAXIMA = 1.1f
        const val FACTOR_DE_AVANCE = 2.6
        const val RADIO = 0.025f
        const val MARGEN_EN_MS = 40.0
        const val SEGUNDOS_DE_ESTALLIDO = 0.2f
        const val CANTIDAD_DE_TONOS = 7
        val NOMBRES = arrayOf("do", "re", "mi", "fa", "sol", "la", "si")
    }
}
