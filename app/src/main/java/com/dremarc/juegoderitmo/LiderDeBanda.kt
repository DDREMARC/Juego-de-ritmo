package com.dremarc.juegoderitmo

import kotlin.math.exp
import kotlin.math.max

class LiderDeBanda {
    private val puntaje = FloatArray(3)

    var banda = 0
        private set

    fun reiniciar() {
        puntaje.fill(0f)
        banda = 0
    }

    fun puntajeDe(b: Int): Float = puntaje[b]

    fun ceder(b: Int) {
        if (b == banda || b !in 0..2) return
        puntaje[b] = max(puntaje[b], puntaje[banda])
        banda = b
    }

    fun avanzar(segundos: Float, golpes: BooleanArray, niveles: FloatArray, mediosAbiertos: Boolean) {
        val olvido = if (segundos > 0f) exp(-segundos / SEGUNDOS_DE_VENTANA) else 1f
        for (b in 0 until 3) {
            val nivel = niveles[b].coerceIn(0f, 1f)
            puntaje[b] = puntaje[b] * olvido + (if (golpes[b]) 1f else 0f) + nivel * segundos * PESO_DEL_NIVEL
        }
        var candidata = -1
        for (b in 0 until 3) {
            if (b == 1 && !mediosAbiertos) continue
            if (candidata < 0 || puntaje[b] > puntaje[candidata]) candidata = b
        }
        val actualValida = banda != 1 || mediosAbiertos
        if (!actualValida || (candidata != banda && puntaje[candidata] > puntaje[banda] * RELACION_PARA_CAMBIAR + MARGEN_PARA_CAMBIAR)) banda = candidata
    }

    companion object {
        const val SEGUNDOS_DE_VENTANA = 1.2f
        const val PESO_DEL_NIVEL = 1.5f
        const val RELACION_PARA_CAMBIAR = 1.2f
        const val MARGEN_PARA_CAMBIAR = 0.15f
    }
}
