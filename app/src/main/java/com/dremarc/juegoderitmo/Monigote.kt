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
    var empujando = false
    var combustible = COMBUSTIBLE_MAXIMO
        private set
    var propulsando = false
        private set
    private var agotado = false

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
        empujando = otro.empujando
        combustible = otro.combustible
        propulsando = otro.propulsando
        agotado = otro.agotado
    }

    fun reiniciar() {
        invertido = false
        y = SUELO_Y
        vy = 0f
        saltos = 0
        enSuelo = true
        cayendoAlOtroLado = false
        planeando = false
        empujando = false
        combustible = COMBUSTIBLE_MAXIMO
        propulsando = false
        agotado = false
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
        if (agotado && combustible >= REARME_DEL_COMBUSTIBLE) agotado = false
        propulsando = empujando && !agotado && combustible > 0f && !cayendoAlOtroLado
        val cayendo = if (invertido) vy > 0f else vy < 0f
        val frenado = planeando && cayendo && !cayendoAlOtroLado && !propulsando
        vy += (if (invertido) GRAVEDAD else -GRAVEDAD) * (if (frenado) FACTOR_DE_PLANEO else 1f) * segundos
        if (frenado) vy = if (invertido) minOf(vy, VELOCIDAD_DE_PLANEO) else maxOf(vy, -VELOCIDAD_DE_PLANEO)
        if (propulsando) {
            vy += (if (invertido) -EMPUJE else EMPUJE) * segundos
            vy = if (invertido) maxOf(vy, -VELOCIDAD_MAXIMA_DE_EMPUJE) else minOf(vy, VELOCIDAD_MAXIMA_DE_EMPUJE)
            combustible = maxOf(0f, combustible - CONSUMO_DE_EMPUJE * segundos)
            if (combustible <= 0f) agotado = true
            if (enSuelo) {
                enSuelo = false
                if (saltos == 0) saltos = 1
            }
        } else if (enSuelo) {
            combustible = minOf(COMBUSTIBLE_MAXIMO, combustible + RECARGA_EN_SUELO * segundos)
        } else {
            combustible = minOf(COMBUSTIBLE_MAXIMO, combustible + RECARGA_EN_AIRE * segundos)
        }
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
        const val EMPUJE = 6.2f
        const val VELOCIDAD_MAXIMA_DE_EMPUJE = 0.85f
        const val COMBUSTIBLE_MAXIMO = 1f
        const val CONSUMO_DE_EMPUJE = 0.75f
        const val RECARGA_EN_SUELO = 1.1f
        const val RECARGA_EN_AIRE = 0.1f
        const val REARME_DEL_COMBUSTIBLE = 0.2f
    }
}
