package com.dremarc.juegoderitmo

import kotlin.math.min

class PartesDeLaCancion {

    enum class Parte { CALMA, SUBIDA, CLIMAX, SOSTENIDO }

    var parte = Parte.CALMA
        private set
    var segundosEnLaParte = 0f
        private set
    var cambioAhora = false
        private set

    private var iniciado = false
    private var nivelRapido = 0f
    private var nivelLento = 0f
    private var flujoRapido = 0f
    private var flujoLento = 0f
    private var golpesRapido = 0f
    private var golpesLento = 0f
    private var segundosQuieto = 0f
    private var segundosVistos = 0f

    fun avanzar(segundos: Float, c: Caracteristicas) {
        cambioAhora = false
        if (segundos <= 0f) return
        val nivel = c.nivel
        val flujo = c.flujo
        val golpes = c.golpes / segundos

        if (!iniciado) {
            iniciado = true
            nivelRapido = nivel
            nivelLento = nivel
            flujoRapido = flujo
            flujoLento = flujo
            golpesRapido = 0f
            golpesLento = 0f
            segundosVistos = segundos
        } else {
            val pr = segundos / (VENTANA_RAPIDA + segundos)
            val pl = segundos / (VENTANA_LENTA + segundos)
            nivelRapido += pr * (nivel - nivelRapido)
            nivelLento += pl * (nivel - nivelLento)
            flujoRapido += pr * (flujo - flujoRapido)
            flujoLento += pl * (flujo - flujoLento)
            val gr = segundos / (min(VENTANA_RAPIDA, segundosVistos) + segundos)
            val gl = segundos / (min(VENTANA_LENTA, segundosVistos) + segundos)
            golpesRapido += gr * (golpes - golpesRapido)
            golpesLento += gl * (golpes - golpesLento)
            segundosVistos += segundos
        }

        if (flujoRapido < QUIETO_FLUJO && golpesRapido < QUIETO_GOLPES) {
            segundosQuieto += segundos
        } else {
            segundosQuieto = 0f
        }

        segundosEnLaParte += segundos
        if (segundosEnLaParte < MINIMO_SEGUNDOS_POR_PARTE) return
        val nueva = elegir()
        if (nueva != parte) {
            parte = nueva
            segundosEnLaParte = 0f
            cambioAhora = true
        }
    }

    fun reiniciar() {
        parte = Parte.CALMA
        segundosEnLaParte = 0f
        cambioAhora = false
        iniciado = false
        segundosQuieto = 0f
        segundosVistos = 0f
        nivelRapido = 0f
        nivelLento = 0f
        flujoRapido = 0f
        flujoLento = 0f
        golpesRapido = 0f
        golpesLento = 0f
    }

    private fun elegir(): Parte {
        val enClimax = parte == Parte.CLIMAX
        val enSubida = parte == Parte.SUBIDA
        val enSostenido = parte == Parte.SOSTENIDO

        val climax = if (enClimax) {
            nivelRapido >= CLIMAX_NIVEL_SIGUE && golpesRapido >= CLIMAX_GOLPES_SIGUE
        } else {
            nivelRapido >= CLIMAX_NIVEL_ENTRA && golpesRapido >= CLIMAX_GOLPES_ENTRA &&
                (nivelRapido - nivelLento >= CLIMAX_SALTO_NIVEL ||
                    golpesRapido >= golpesLento * CLIMAX_FACTOR_GOLPES + CLIMAX_SALTO_GOLPES)
        }
        if (climax) return Parte.CLIMAX

        val subida = if (enSubida) {
            flujoRapido - flujoLento >= SUBIDA_FLUJO_SIGUE && nivelRapido >= nivelLento
        } else {
            flujoRapido - flujoLento >= SUBIDA_FLUJO_ENTRA &&
                nivelRapido - nivelLento >= SUBIDA_NIVEL_ENTRA
        }
        if (subida) return Parte.SUBIDA

        val minimo = if (enSostenido) SOSTENIDO_NIVEL_SIGUE else SOSTENIDO_NIVEL_ENTRA
        if (nivelRapido >= minimo && segundosQuieto >= SOSTENIDO_SEGUNDOS) return Parte.SOSTENIDO

        return Parte.CALMA
    }

    companion object {
        const val VENTANA_RAPIDA = 2f
        const val VENTANA_LENTA = 12f
        const val MINIMO_SEGUNDOS_POR_PARTE = 2.5f
        const val CLIMAX_NIVEL_ENTRA = 0.5f
        const val CLIMAX_NIVEL_SIGUE = 0.45f
        const val CLIMAX_GOLPES_ENTRA = 1.5f
        const val CLIMAX_GOLPES_SIGUE = 0.8f
        const val CLIMAX_SALTO_NIVEL = 0.15f
        const val CLIMAX_FACTOR_GOLPES = 1.8f
        const val CLIMAX_SALTO_GOLPES = 1f
        const val SUBIDA_FLUJO_ENTRA = 0.12f
        const val SUBIDA_FLUJO_SIGUE = 0.05f
        const val SUBIDA_NIVEL_ENTRA = 0.04f
        const val QUIETO_FLUJO = 0.12f
        const val QUIETO_GOLPES = 0.6f
        const val SOSTENIDO_SEGUNDOS = 3f
        const val SOSTENIDO_NIVEL_ENTRA = 0.35f
        const val SOSTENIDO_NIVEL_SIGUE = 0.3f
    }
}
