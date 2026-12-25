package com.dremarc.juegoderitmo

class Perfil(private val capacidad: Int = 256) {
    private val xs = FloatArray(capacidad)
    private val suelos = FloatArray(capacidad)
    private val techos = FloatArray(capacidad)
    private val espinasDeSuelo = BooleanArray(capacidad)
    private val espinasDeTecho = BooleanArray(capacidad)
    private var inicio = 0

    var cantidad = 0
        private set

    fun x(i: Int) = xs[(inicio + i) % capacidad]

    fun suelo(i: Int) = suelos[(inicio + i) % capacidad]

    fun techo(i: Int) = techos[(inicio + i) % capacidad]

    fun espinaDeSuelo(i: Int) = espinasDeSuelo[(inicio + i) % capacidad]

    fun espinaDeTecho(i: Int) = espinasDeTecho[(inicio + i) % capacidad]

    fun reiniciar() {
        inicio = 0
        cantidad = 0
    }

    fun agregar(x: Float, suelo: Float, techo: Float, espinaSuelo: Boolean, espinaTecho: Boolean) {
        if (cantidad == capacidad) quitarElPrimero()
        val lugar = (inicio + cantidad) % capacidad
        xs[lugar] = x
        suelos[lugar] = suelo
        techos[lugar] = techo
        espinasDeSuelo[lugar] = espinaSuelo
        espinasDeTecho[lugar] = espinaTecho
        cantidad++
    }

    fun mover(dx: Float) {
        for (i in 0 until cantidad) xs[(inicio + i) % capacidad] -= dx
        while (cantidad >= 2 && x(1) < -MARGEN) quitarElPrimero()
    }

    fun sueloEn(x: Float): Float = interpolar(x, true)

    fun techoEn(x: Float): Float = interpolar(x, false)

    private fun interpolar(x: Float, abajo: Boolean): Float {
        if (cantidad == 0) return if (abajo) 0.04f else 0.96f
        if (x <= x(0)) return valor(0, abajo)
        for (i in 0 until cantidad - 1) {
            val xb = x(i + 1)
            if (x <= xb) {
                val xa = x(i)
                val t = if (xb > xa) (x - xa) / (xb - xa) else 0f
                return valor(i, abajo) + (valor(i + 1, abajo) - valor(i, abajo)) * t
            }
        }
        return valor(cantidad - 1, abajo)
    }

    private fun valor(i: Int, abajo: Boolean) = if (abajo) suelo(i) else techo(i)

    private fun quitarElPrimero() {
        inicio = (inicio + 1) % capacidad
        cantidad--
    }

    private companion object {
        const val MARGEN = 0.05f
    }
}
