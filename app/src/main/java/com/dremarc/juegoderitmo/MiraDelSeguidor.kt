package com.dremarc.juegoderitmo

import kotlin.math.max
import kotlin.math.min

object MiraDelSeguidor {
    const val SEGUNDOS_DE_ENTRADA = 0.12f
    const val SEGUNDOS_DEL_CIERRE = 0.3f
    const val SEGUNDOS_DE_APAGADO_DE_LA_LINEA = 0.1f
    const val SEGUNDOS_DE_CRECIDA_DE_LA_LINEA = 0.2f
    const val ESCALA_ABIERTA = 2f
    const val ESCALA_CERRADA = 1.15f
    const val SOBREESCALA_AL_ENTRAR = 1.25f
    const val LARGO_EN_RADIOS = 3.2f
    const val MARGEN_DE_LA_MIRA = 1.3f
    const val SEGUNDOS_DEL_IMPULSO = 0.45f
    const val SEGUNDOS_DEL_ARRANQUE = 0.08f
    const val ENCOGIMIENTO_PREVIO = 0.12f
    const val ESTIRAMIENTO_DEL_LANZAMIENTO = 0.3f

    fun visible(fase: FaseDelSeguidor, segundos: Float): Boolean =
        fase == FaseDelSeguidor.AVISO || (fase == FaseDelSeguidor.FIJO && segundos < SEGUNDOS_DEL_CIERRE)

    fun escala(fase: FaseDelSeguidor, segundos: Float): Float = when (fase) {
        FaseDelSeguidor.AVISO -> ESCALA_ABIERTA * (1f + (SOBREESCALA_AL_ENTRAR - 1f) * (1f - SuavizadoDeOrbes.salida(segundos / SEGUNDOS_DE_ENTRADA)))
        FaseDelSeguidor.FIJO -> ESCALA_ABIERTA + (ESCALA_CERRADA - ESCALA_ABIERTA) * SuavizadoDeOrbes.suave(segundos / SEGUNDOS_DEL_CIERRE)
        else -> ESCALA_CERRADA
    }

    fun alfa(fase: FaseDelSeguidor, segundos: Float): Float = when (fase) {
        FaseDelSeguidor.AVISO -> SuavizadoDeOrbes.salida(segundos / SEGUNDOS_DE_ENTRADA)
        FaseDelSeguidor.FIJO -> 1f - SuavizadoDeOrbes.suave(segundos / SEGUNDOS_DEL_CIERRE)
        else -> 0f
    }

    fun alfaDeLaLinea(fase: FaseDelSeguidor, segundos: Float): Float {
        if (fase != FaseDelSeguidor.AVISO) return 0f
        val entrada = SuavizadoDeOrbes.salida(segundos / SEGUNDOS_DE_ENTRADA)
        val salida = ((Seguidor.SEGUNDOS_DE_AVISO - segundos) / SEGUNDOS_DE_APAGADO_DE_LA_LINEA).coerceIn(0f, 1f)
        return min(entrada, salida)
    }

    fun largoDeLaLinea(distanciaAlJugador: Float, radioDelJugador: Float, segundos: Float): Float {
        val tope = distanciaAlJugador - radioDelJugador * ESCALA_ABIERTA * SOBREESCALA_AL_ENTRAR * MARGEN_DE_LA_MIRA
        val crecida = SuavizadoDeOrbes.salida(segundos / SEGUNDOS_DE_CRECIDA_DE_LA_LINEA)
        return max(0f, min(tope, radioDelJugador * LARGO_EN_RADIOS * crecida))
    }

    fun factorDeLanzamiento(fase: FaseDelSeguidor, segundos: Float): Float {
        val comprimido = 1f - ENCOGIMIENTO_PREVIO
        return when (fase) {
            FaseDelSeguidor.AVISO -> 1f - ENCOGIMIENTO_PREVIO * SuavizadoDeOrbes.suave(segundos / Seguidor.SEGUNDOS_DE_AVISO)
            FaseDelSeguidor.FIJO -> if (segundos < SEGUNDOS_DEL_ARRANQUE) {
                comprimido + (1f + ESTIRAMIENTO_DEL_LANZAMIENTO - comprimido) * SuavizadoDeOrbes.suave(segundos / SEGUNDOS_DEL_ARRANQUE)
            } else {
                1f + ESTIRAMIENTO_DEL_LANZAMIENTO * (1f - SuavizadoDeOrbes.suave((segundos - SEGUNDOS_DEL_ARRANQUE) / (SEGUNDOS_DEL_IMPULSO - SEGUNDOS_DEL_ARRANQUE)))
            }
            else -> 1f
        }
    }

    fun intensidadDeEstelas(fase: FaseDelSeguidor, segundos: Float): Float =
        if (fase == FaseDelSeguidor.FIJO) (1f - segundos / SEGUNDOS_DEL_IMPULSO).coerceIn(0f, 1f) else 0f
}
