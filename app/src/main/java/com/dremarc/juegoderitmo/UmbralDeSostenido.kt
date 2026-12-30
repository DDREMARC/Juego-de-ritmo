package com.dremarc.juegoderitmo

class UmbralDeSostenido {
    private val picos = FloatArray(RegistroDeNotas.TECLAS)

    fun nuevoGolpe(tecla: Int) {
        if (tecla in picos.indices) picos[tecla] = 0f
    }

    fun reiniciar() {
        java.util.Arrays.fill(picos, 0f)
    }

    fun alto(tecla: Int, nivel: Float): Boolean {
        if (tecla !in picos.indices) return false
        if (nivel > picos[tecla]) picos[tecla] = nivel
        return nivel >= umbral(picos[tecla])
    }

    companion object {
        const val TECHO = 0.5f
        const val PISO = 0.25f
        const val FRACCION_DEL_PICO = 0.6f

        fun umbral(pico: Float): Float = minOf(TECHO, maxOf(PISO, FRACCION_DEL_PICO * pico))
    }
}
