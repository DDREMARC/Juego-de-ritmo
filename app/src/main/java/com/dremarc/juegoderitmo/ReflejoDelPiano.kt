package com.dremarc.juegoderitmo

class ReflejoDelPiano {
    var cantidad = 0
        private set
    var mejorMs = 0.0
        private set
    var promedioMs = 0.0
        private set
    var puntosExtra = 0
        private set

    private var sumaMs = 0.0

    fun reiniciar() {
        cantidad = 0
        mejorMs = 0.0
        promedioMs = 0.0
        puntosExtra = 0
        sumaMs = 0.0
    }

    fun registrar(reaccionMs: Double): Int {
        if (reaccionMs.isNaN() || reaccionMs < MINIMO_MS || reaccionMs > MAXIMO_MS) return 0
        sumaMs += reaccionMs
        cantidad++
        promedioMs = sumaMs / cantidad
        if (cantidad == 1 || reaccionMs < mejorMs) mejorMs = reaccionMs
        val bono = bonoPara(reaccionMs)
        puntosExtra += bono
        return bono
    }

    companion object {
        const val MINIMO_MS = 90.0
        const val MAXIMO_MS = 1500.0
        const val TOPE_RAPIDO_MS = 160.0
        const val TOPE_BUENO_MS = 250.0
        const val TOPE_NORMAL_MS = 340.0
        const val BONO_RAPIDO = 30
        const val BONO_BUENO = 20
        const val BONO_NORMAL = 10
        const val BONO_MAXIMO = BONO_RAPIDO

        fun escalonDe(bono: Int): Int = when {
            bono >= BONO_RAPIDO -> 3
            bono >= BONO_BUENO -> 2
            bono >= BONO_NORMAL -> 1
            else -> 0
        }

        fun bonoPara(reaccionMs: Double): Int = when {
            reaccionMs.isNaN() || reaccionMs < MINIMO_MS -> 0
            reaccionMs <= TOPE_RAPIDO_MS -> BONO_RAPIDO
            reaccionMs <= TOPE_BUENO_MS -> BONO_BUENO
            reaccionMs <= TOPE_NORMAL_MS -> BONO_NORMAL
            else -> 0
        }
    }
}
