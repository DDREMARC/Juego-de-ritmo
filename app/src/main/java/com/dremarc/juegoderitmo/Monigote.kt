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

    var planeando = false

    val alturaSobreLaSuperficie: Float
        get() = if (invertido) TECHO_Y - y else y - SUELO_Y

    fun copiarDe(otro: Monigote) {
        y = otro.y
        vy = otro.vy
        invertido = otro.invertido
        saltos = otro.saltos
        enSuelo = otro.enSuelo
        cayendoAlOtroLado = otro.cayendoAlOtroLado
        planeando = otro.planeando
    }

    fun reiniciar() {
        invertido = false
        y = SUELO_Y
        vy = 0f
        saltos = 0
        enSuelo = true
        cayendoAlOtroLado = false
        planeando = false
    }

    fun saltar(): Boolean {
        if (saltos >= MAXIMO_DE_SALTOS || cayendoAlOtroLado) return false
        vy = if (invertido) -IMPULSO else IMPULSO
        saltos++
        enSuelo = false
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
        if (segundos <= 0f) return
        val cayendo = if (invertido) vy > 0f else vy < 0f
        val frenado = planeando && cayendo && !cayendoAlOtroLado
        vy += (if (invertido) GRAVEDAD else -GRAVEDAD) * (if (frenado) FACTOR_DE_PLANEO else 1f) * segundos
        if (frenado) vy = if (invertido) minOf(vy, VELOCIDAD_DE_PLANEO) else maxOf(vy, -VELOCIDAD_DE_PLANEO)
        y += vy * segundos
        if (!invertido) {
            if (y <= SUELO_Y) aterrizar(SUELO_Y)
            if (!cayendoAlOtroLado && y >= TECHO_Y - CABEZA) {
                y = TECHO_Y - CABEZA
                if (vy > 0f) vy = 0f
            }
        } else {
            if (y >= TECHO_Y) aterrizar(TECHO_Y)
            if (!cayendoAlOtroLado && y <= SUELO_Y + CABEZA) {
                y = SUELO_Y + CABEZA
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
        const val CABEZA = 0.06f
        const val MAXIMO_DE_SALTOS = 2
        const val FACTOR_DE_PLANEO = 0.15f
        const val VELOCIDAD_DE_PLANEO = 0.22f
    }
}
