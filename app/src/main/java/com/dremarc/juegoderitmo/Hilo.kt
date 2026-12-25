package com.dremarc.juegoderitmo

class Hilo(private val capacidad: Int = 256) {
    private val xs = FloatArray(capacidad)
    private val ys = FloatArray(capacidad)
    private var inicio = 0

    var cantidad = 0
        private set

    fun x(i: Int) = xs[(inicio + i) % capacidad]

    fun y(i: Int) = ys[(inicio + i) % capacidad]

    fun alturaEn(x: Float): Float {
        if (cantidad == 0) return 0.5f
        if (x <= x(0)) return y(0)
        for (i in 0 until cantidad - 1) {
            val xb = x(i + 1)
            if (x <= xb) {
                val xa = x(i)
                val t = if (xb > xa) (x - xa) / (xb - xa) else 0f
                return y(i) + (y(i + 1) - y(i)) * t
            }
        }
        return y(cantidad - 1)
    }

    fun alturaSuave(x: Float): Float =
        (alturaEn(x - 0.08f) + alturaEn(x - 0.04f) + alturaEn(x) + alturaEn(x + 0.04f) + alturaEn(x + 0.08f)) / 5f

    fun agregar(x: Float, y: Float) {
        if (cantidad == capacidad) quitarElPrimero()
        val lugar = (inicio + cantidad) % capacidad
        xs[lugar] = x
        ys[lugar] = y
        cantidad++
    }

    fun mover(dx: Float) {
        for (i in 0 until cantidad) xs[(inicio + i) % capacidad] -= dx
        while (cantidad >= 2 && x(1) < -MARGEN) quitarElPrimero()
    }

    private fun quitarElPrimero() {
        inicio = (inicio + 1) % capacidad
        cantidad--
    }

    private companion object {
        const val MARGEN = 0.05f
    }
}
