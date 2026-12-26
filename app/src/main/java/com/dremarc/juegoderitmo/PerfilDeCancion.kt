package com.dremarc.juegoderitmo

import kotlin.math.ln
import kotlin.math.sqrt

class PerfilDeCancion {

    var percusion = 0f
        private set
    var brillo = 0f
        private set
    var ruido = 0f
        private set
    var densidadDeGolpes = 0f
        private set
    var dinamica = 0f
        private set
    var golpesPorSegundo = 0f
        private set

    private var iniciado = false
    private var numeradorPercusion = 0f
    private var denominadorPercusion = 0f
    private var mediaNivel = 0f
    private var varianzaNivel = 0f

    fun avanzar(segundos: Float, c: Caracteristicas) {
        if (segundos <= 0f) return
        val flujo = limitar(c.flujo)
        val nivel = limitar(c.nivel)
        val tasaGolpes = c.golpes / segundos
        val objetivoBrillo = if (c.centroideHz > 0f) {
            limitar(ln(c.centroideHz / HZ_MINIMO) / ln(HZ_MAXIMO / HZ_MINIMO))
        } else brillo

        if (!iniciado) {
            iniciado = true
            numeradorPercusion = limitar(c.percusivo) * flujo
            denominadorPercusion = flujo
            percusion = limitar(c.percusivo)
            brillo = objetivoBrillo
            ruido = limitar(c.planitud)
            golpesPorSegundo = tasaGolpes
            densidadDeGolpes = limitar(tasaGolpes / GOLPES_MAXIMOS)
            mediaNivel = nivel
            varianzaNivel = 0f
            dinamica = 0f
            return
        }

        numeradorPercusion += paso(segundos, TAU_PERCUSION) * (limitar(c.percusivo) * flujo - numeradorPercusion)
        denominadorPercusion += paso(segundos, TAU_PERCUSION) * (flujo - denominadorPercusion)
        if (denominadorPercusion > PISO_FLUJO) {
            percusion = limitar(numeradorPercusion / denominadorPercusion)
        }

        brillo += paso(segundos, TAU_BRILLO) * (objetivoBrillo - brillo)
        ruido += paso(segundos, TAU_RUIDO) * (limitar(c.planitud) - ruido)

        golpesPorSegundo += paso(segundos, TAU_GOLPES_RAPIDO) * (tasaGolpes - golpesPorSegundo)
        densidadDeGolpes += paso(segundos, TAU_DENSIDAD) *
            (limitar(golpesPorSegundo / GOLPES_MAXIMOS) - densidadDeGolpes)

        val desvio = nivel - mediaNivel
        mediaNivel += paso(segundos, VENTANA_DINAMICA) * desvio
        varianzaNivel += paso(segundos, VENTANA_DINAMICA) * (desvio * desvio - varianzaNivel)
        val objetivoDinamica = limitar(sqrt(varianzaNivel) / DESVIO_MAXIMO)
        dinamica += paso(segundos, TAU_DINAMICA) * (objetivoDinamica - dinamica)
    }

    fun sensibilidad(): Float {
        val fuerza = limitar(PESO_PERCUSION * percusion + (1f - PESO_PERCUSION) * densidadDeGolpes)
        return SENSIBILIDAD_MINIMA + (SENSIBILIDAD_MAXIMA - SENSIBILIDAD_MINIMA) * fuerza
    }

    fun separacionDeNotasMs(): Float {
        val fuerza = limitar(0.5f * percusion + 0.5f * densidadDeGolpes)
        return SEPARACION_MINIMA_MS + (SEPARACION_MAXIMA_MS - SEPARACION_MINIMA_MS) * fuerza
    }

    fun exigencia(): Float =
        limitar(0.4f * densidadDeGolpes + 0.3f * percusion + 0.3f * limitar(mediaNivel))

    fun reiniciar() {
        iniciado = false
        percusion = 0f
        brillo = 0f
        ruido = 0f
        densidadDeGolpes = 0f
        dinamica = 0f
        golpesPorSegundo = 0f
        numeradorPercusion = 0f
        denominadorPercusion = 0f
        mediaNivel = 0f
        varianzaNivel = 0f
    }

    private fun paso(segundos: Float, tau: Float): Float = segundos / (tau + segundos)

    private fun limitar(v: Float): Float = if (v < 0f) 0f else if (v > 1f) 1f else v

    companion object {
        const val TAU_PERCUSION = 15f
        const val TAU_BRILLO = 10f
        const val TAU_RUIDO = 8f
        const val TAU_DENSIDAD = 12f
        const val TAU_DINAMICA = 8f
        const val TAU_GOLPES_RAPIDO = 2f
        const val VENTANA_DINAMICA = 10f
        const val HZ_MINIMO = 200f
        const val HZ_MAXIMO = 6000f
        const val GOLPES_MAXIMOS = 8f
        const val DESVIO_MAXIMO = 0.25f
        const val PISO_FLUJO = 0.001f
        const val PESO_PERCUSION = 0.7f
        const val SENSIBILIDAD_MINIMA = 0.7f
        const val SENSIBILIDAD_MAXIMA = 1.3f
        const val SEPARACION_MINIMA_MS = 350f
        const val SEPARACION_MAXIMA_MS = 700f
    }
}
