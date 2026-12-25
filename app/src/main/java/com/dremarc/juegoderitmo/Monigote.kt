package com.dremarc.juegoderitmo

class Monigote {
    var y = SUELO_Y
        private set
    var vy = 0f
        private set
    var invertido = false
        private set
    var saltos = 0
        private set
    var enSuelo = true
        private set
    var cayendoAlOtroLado = false
        private set
    var saltoAhora = false
        private set

    val alturaSobreLaSuperficie: Float
        get() = if (invertido) TECHO_Y - y else y - SUELO_Y

    fun reiniciar() {
        invertido = false
        y = SUELO_Y
        vy = 0f
        saltos = 0
        enSuelo = true
        cayendoAlOtroLado = false
        saltoAhora = false
    }

    fun saltar(): Boolean {
        if (saltos >= MAXIMO_DE_SALTOS || cayendoAlOtroLado) return false
        vy = if (invertido) -IMPULSO else IMPULSO
        saltos++
        enSuelo = false
        saltoAhora = true
        return true
    }

    fun invertir() {
        invertido = !invertido
        vy = 0f
        saltos = MAXIMO_DE_SALTOS
        enSuelo = false
        cayendoAlOtroLado = true
    }

    fun avanzar(segundos: Float) {
        saltoAhora = false
        if (segundos <= 0f) return
        vy += (if (invertido) GRAVEDAD else -GRAVEDAD) * segundos
        y += vy * segundos
        if (!invertido) {
            if (y <= SUELO_Y) aterrizar(SUELO_Y)
            if (y >= TECHO_Y) {
                y = TECHO_Y
                if (vy > 0f) vy = 0f
            }
        } else {
            if (y >= TECHO_Y) aterrizar(TECHO_Y)
            if (y <= SUELO_Y) {
                y = SUELO_Y
                if (vy < 0f) vy = 0f
            }
        }
    }

    private fun aterrizar(nivel: Float) {
        y = nivel
        vy = 0f
        saltos = 0
        enSuelo = true
        cayendoAlOtroLado = false
    }

    companion object {
        const val SUELO_Y = 0.2f
        const val TECHO_Y = 0.8f
        const val GRAVEDAD = 3.4f
        const val IMPULSO = 1.4f
        const val RADIO = 0.04f
        const val MAXIMO_DE_SALTOS = 2
    }
}
