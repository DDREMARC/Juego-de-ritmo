package com.dremarc.juegoderitmo

class MultiplicadorDeRacha {
    var activo = true
    var perfectos = 0
        private set

    val nivel: Int
        get() = if (activo && perfectos > 1) min(perfectos, MAXIMO) else 1

    fun perfecto() {
        if (!activo || perfectos >= MAXIMO) return
        perfectos++
    }

    fun bien() {
        if (BIEN_ROMPE_LA_RACHA) perfectos = 0
    }

    fun fallo() {
        perfectos = 0
    }

    fun reiniciar() {
        perfectos = 0
    }

    fun factor(teclas: Float): Float = nivel * teclas

    private fun min(a: Int, b: Int): Int = if (a < b) a else b

    companion object {
        const val MAXIMO = 100
        const val BIEN_ROMPE_LA_RACHA = false
    }
}
