package com.dremarc.juegoderitmo

object Triangulacion {
    fun orejas(xs: FloatArray, ys: FloatArray): IntArray {
        val n = xs.size
        if (n < 3) return IntArray(0)
        val orden = IntArray(n) { it }
        if (area(xs, ys) < 0f) orden.reverse()
        var restantes = n
        val salida = IntArray((n - 2) * 3)
        var escritos = 0
        var intentos = 0
        var i = 0
        while (restantes > 3 && intentos < restantes * restantes + 8) {
            val a = orden[(i + restantes - 1) % restantes]
            val b = orden[i % restantes]
            val c = orden[(i + 1) % restantes]
            if (esOreja(xs, ys, orden, restantes, a, b, c)) {
                salida[escritos++] = a
                salida[escritos++] = b
                salida[escritos++] = c
                for (k in i % restantes until restantes - 1) orden[k] = orden[k + 1]
                restantes--
                intentos = 0
            } else {
                i++
                intentos++
            }
        }
        if (restantes == 3) {
            salida[escritos++] = orden[0]
            salida[escritos++] = orden[1]
            salida[escritos++] = orden[2]
        } else {
            for (k in 1 until restantes - 1) {
                if (escritos + 3 > salida.size) break
                salida[escritos++] = orden[0]
                salida[escritos++] = orden[k]
                salida[escritos++] = orden[k + 1]
            }
        }
        return salida.copyOf(escritos)
    }

    fun area(xs: FloatArray, ys: FloatArray): Float {
        var s = 0f
        val n = xs.size
        for (i in 0 until n) {
            val j = (i + 1) % n
            s += xs[i] * ys[j] - xs[j] * ys[i]
        }
        return s / 2f
    }

    fun areaDeTriangulos(xs: FloatArray, ys: FloatArray, t: IntArray): Float {
        var s = 0f
        var i = 0
        while (i + 2 < t.size) {
            s += kotlin.math.abs(cruz(xs, ys, t[i], t[i + 1], t[i + 2])) / 2f
            i += 3
        }
        return s
    }

    private fun cruz(xs: FloatArray, ys: FloatArray, a: Int, b: Int, c: Int): Float =
        (xs[b] - xs[a]) * (ys[c] - ys[a]) - (ys[b] - ys[a]) * (xs[c] - xs[a])

    private fun esOreja(xs: FloatArray, ys: FloatArray, orden: IntArray, restantes: Int, a: Int, b: Int, c: Int): Boolean {
        if (cruz(xs, ys, a, b, c) <= 1e-6f) return false
        for (k in 0 until restantes) {
            val p = orden[k]
            if (p == a || p == b || p == c) continue
            if (dentro(xs, ys, p, a, b, c)) return false
        }
        return true
    }

    private fun dentro(xs: FloatArray, ys: FloatArray, p: Int, a: Int, b: Int, c: Int): Boolean {
        val d1 = lado(xs, ys, p, a, b)
        val d2 = lado(xs, ys, p, b, c)
        val d3 = lado(xs, ys, p, c, a)
        return d1 >= 0f && d2 >= 0f && d3 >= 0f
    }

    private fun lado(xs: FloatArray, ys: FloatArray, p: Int, a: Int, b: Int): Float =
        (xs[b] - xs[a]) * (ys[p] - ys[a]) - (ys[b] - ys[a]) * (xs[p] - xs[a])
}
