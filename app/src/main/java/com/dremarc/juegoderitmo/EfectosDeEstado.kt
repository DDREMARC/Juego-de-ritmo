package com.dremarc.juegoderitmo

class EfectosDeEstado {
    var segundosCongelado = 0f
        private set
    var segundosQuemando = 0f
        private set
    var segundosRalentizado = 0f
        private set
    private var segundosInmuneAlHielo = 0f
    private var segundosParaQuemar = 0f
    var quemadurasPendientes = 0
        private set

    val congelado: Boolean get() = segundosCongelado > 0f
    val quemando: Boolean get() = segundosQuemando > 0f
    val ralentizado: Boolean get() = segundosRalentizado > 0f
    val alguno: Boolean get() = congelado || quemando || ralentizado

    val factorDeMovimiento: Float
        get() = when {
            congelado -> 0f
            ralentizado -> FACTOR_RALENTIZADO
            else -> 1f
        }

    fun aplicar(elemento: Int) {
        when (elemento) {
            ELEMENTO_FUEGO -> {
                if (!quemando) segundosParaQuemar = SEGUNDOS_ENTRE_QUEMADURAS
                segundosQuemando = SEGUNDOS_DE_QUEMADURA
            }
            ELEMENTO_HIELO -> if (segundosInmuneAlHielo <= 0f && !congelado) segundosCongelado = SEGUNDOS_CONGELADO
            ELEMENTO_MORADO -> segundosRalentizado = SEGUNDOS_RALENTIZADO
        }
    }

    fun avanzar(segundos: Float) {
        if (segundos <= 0f) return
        if (segundosInmuneAlHielo > 0f) segundosInmuneAlHielo = maxOf(0f, segundosInmuneAlHielo - segundos)
        if (segundosCongelado > 0f) {
            segundosCongelado = maxOf(0f, segundosCongelado - segundos)
            if (segundosCongelado == 0f) segundosInmuneAlHielo = SEGUNDOS_INMUNE_TRAS_DESCONGELAR
        }
        if (segundosRalentizado > 0f) segundosRalentizado = maxOf(0f, segundosRalentizado - segundos)
        if (segundosQuemando > 0f) {
            val aplicado = minOf(segundos, segundosQuemando)
            segundosQuemando -= aplicado
            segundosParaQuemar -= aplicado
            while (segundosParaQuemar <= 0f) {
                quemadurasPendientes++
                segundosParaQuemar += SEGUNDOS_ENTRE_QUEMADURAS
            }
            if (segundosQuemando <= 0f) {
                segundosQuemando = 0f
                segundosParaQuemar = 0f
            }
        }
    }

    fun tomarQuemadura(): Boolean {
        if (quemadurasPendientes <= 0) return false
        quemadurasPendientes--
        return true
    }

    fun limpiar() {
        segundosCongelado = 0f
        segundosQuemando = 0f
        segundosRalentizado = 0f
        segundosInmuneAlHielo = 0f
        segundosParaQuemar = 0f
        quemadurasPendientes = 0
    }

    fun alcanceVertical(segundos: Float, velocidad: Float): Float {
        val libre = segundos - segundosCongelado
        if (libre <= 0f) return 0f
        val lentos = (minOf(segundos, segundosRalentizado) - segundosCongelado).coerceIn(0f, libre)
        return velocidad * ((libre - lentos) + lentos * FACTOR_RALENTIZADO)
    }

    companion object {
        const val ELEMENTO_FUEGO = 0
        const val ELEMENTO_HIELO = 1
        const val ELEMENTO_MORADO = 2

        const val SEGUNDOS_CONGELADO = 1f
        const val SEGUNDOS_DE_QUEMADURA = 3f
        const val SEGUNDOS_RALENTIZADO = 3f
        const val SEGUNDOS_ENTRE_QUEMADURAS = 1f
        const val SEGUNDOS_INMUNE_TRAS_DESCONGELAR = 1.5f
        const val FACTOR_RALENTIZADO = 0.3f

        fun elementoDelOrbe(tipo: Int): Int = when (tipo) {
            OrbesAtacantes.TIPO_MEDIO -> ELEMENTO_FUEGO
            OrbesAtacantes.TIPO_AGUDO -> ELEMENTO_HIELO
            else -> ELEMENTO_MORADO
        }
    }
}
