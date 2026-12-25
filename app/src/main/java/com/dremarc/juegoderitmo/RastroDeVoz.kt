package com.dremarc.juegoderitmo

class RastroDeVoz(private val capacidad: Int = 160) {
    private val xs = FloatArray(capacidad)
    private val ys = FloatArray(capacidad)
    private val enlazados = BooleanArray(capacidad)
    private var inicio = 0

    var cantidad = 0
        private set

    fun x(i: Int) = xs[(inicio + i) % capacidad]

    fun y(i: Int) = ys[(inicio + i) % capacidad]

    fun enlazado(i: Int) = enlazados[(inicio + i) % capacidad]

    fun reiniciar() {
        inicio = 0
        cantidad = 0
    }

    fun agregar(x: Float, y: Float, enlazado: Boolean) {
        if (cantidad == capacidad) quitarElPrimero()
        val lugar = (inicio + cantidad) % capacidad
        xs[lugar] = x
        ys[lugar] = y
        enlazados[lugar] = enlazado && cantidad > 0
        cantidad++
    }

    fun mover(dx: Float) {
        for (i in 0 until cantidad) xs[(inicio + i) % capacidad] -= dx
        while (cantidad >= 2 && x(1) < -MARGEN) quitarElPrimero()
    }

    fun yEn(x: Float): Float {
        for (i in 0 until cantidad - 1) {
            if (!enlazado(i + 1)) continue
            val xa = x(i)
            val xb = x(i + 1)
            if (x < xa || x > xb) continue
            val t = if (xb > xa) (x - xa) / (xb - xa) else 0f
            return y(i) + (y(i + 1) - y(i)) * t
        }
        return Float.NaN
    }

    private fun quitarElPrimero() {
        inicio = (inicio + 1) % capacidad
        cantidad--
    }

    private companion object {
        const val MARGEN = 0.05f
    }
}
