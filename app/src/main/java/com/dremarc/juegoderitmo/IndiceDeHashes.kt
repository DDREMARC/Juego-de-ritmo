package com.dremarc.juegoderitmo

class IndiceDeHashes(capacidad: Int = 64) {
    private var hashes = LongArray(capacidad.coerceAtLeast(4))
    private var duraciones = IntArray(hashes.size)
    private var tabla = IntArray(Integer.highestOneBit(hashes.size * 4 - 1).coerceAtLeast(16))
    var cantidad = 0
        private set

    fun limpiar() {
        java.util.Arrays.fill(tabla, 0)
        cantidad = 0
    }

    fun agregar(hash: Long, duracionMs: Int): Int {
        if (cantidad == hashes.size) {
            hashes = hashes.copyOf(cantidad * 2)
            duraciones = duraciones.copyOf(cantidad * 2)
        }
        if ((cantidad + 1) * 2 > tabla.size) {
            tabla = IntArray(tabla.size * 2)
            for (p in 0 until cantidad) insertar(p)
        }
        val pos = cantidad++
        hashes[pos] = hash
        duraciones[pos] = duracionMs
        insertar(pos)
        return pos
    }

    fun ponerDuracion(pos: Int, duracionMs: Int) {
        duraciones[pos] = duracionMs
    }

    private fun ranura(hash: Long): Int {
        val h = hash * -0x61c8864680b583ebL
        return (h ushr 32).toInt() xor h.toInt()
    }

    private fun insertar(pos: Int) {
        val mascara = tabla.size - 1
        var r = ranura(hashes[pos]) and mascara
        while (tabla[r] != 0) r = (r + 1) and mascara
        tabla[r] = pos + 1
    }

    fun buscar(hash: Long, duracionMs: Long, toleranciaMs: Long): Int {
        val mascara = tabla.size - 1
        var r = ranura(hash) and mascara
        var mejor = -1
        var mejorD = Long.MAX_VALUE
        while (true) {
            val v = tabla[r]
            if (v == 0) return mejor
            val p = v - 1
            if (hashes[p] == hash) {
                val d = Math.abs(duraciones[p].toLong() - duracionMs)
                if (d <= toleranciaMs && d < mejorD) {
                    mejor = p
                    mejorD = d
                }
            }
            r = (r + 1) and mascara
        }
    }
}
