package com.dremarc.juegoderitmo

class Pinchos {
    private val llegadas = DoubleArray(CAPACIDAD)
    private val arriba = BooleanArray(CAPACIDAD)
    private val resueltos = BooleanArray(CAPACIDAD)
    private val pares = BooleanArray(CAPACIDAD)
    private val rotos = BooleanArray(CAPACIDAD)
    private val centros = FloatArray(CAPACIDAD)
    private val extensiones = FloatArray(CAPACIDAD)

    var cantidad = 0
        private set

    fun llegada(i: Int) = llegadas[i]

    fun enElTecho(i: Int) = arriba[i]

    fun resuelto(i: Int) = resueltos[i]

    fun esPar(i: Int) = pares[i]

    fun roto(i: Int) = rotos[i]

    fun centro(i: Int) = centros[i]

    fun extension(i: Int) = extensiones[i]

    fun reiniciar() {
        cantidad = 0
    }

    fun agregar(llegadaMs: Double, enElTecho: Boolean): Boolean {
        if (cantidad >= CAPACIDAD) return false
        llegadas[cantidad] = llegadaMs
        arriba[cantidad] = enElTecho
        resueltos[cantidad] = false
        pares[cantidad] = false
        rotos[cantidad] = false
        cantidad++
        return true
    }

    fun agregarPar(llegadaMs: Double, centro: Float, extension: Float): Boolean {
        if (cantidad >= CAPACIDAD) return false
        centros[cantidad] = centro
        extensiones[cantidad] = extension
        if (!agregar(llegadaMs, false)) return false
        pares[cantidad - 1] = true
        return true
    }

    fun romper(i: Int) {
        rotos[i] = true
        resueltos[i] = true
    }

    fun marcarResuelto(i: Int) {
        resueltos[i] = true
    }

    fun sinPendientes(): Boolean {
        for (i in 0 until cantidad) if (!resueltos[i]) return false
        return true
    }

    fun ultimaLlegada(): Double {
        var mejor = Double.NaN
        for (i in 0 until cantidad) if (mejor.isNaN() || llegadas[i] > mejor) mejor = llegadas[i]
        return mejor
    }

    fun limpiar(tMs: Double, velocidad: Float = MundoLateral.VELOCIDAD) {
        val msVisible = msVisibleDespues(velocidad)
        var escritos = 0
        for (i in 0 until cantidad) {
            if (resueltos[i] && tMs - llegadas[i] > msVisible) continue
            if (escritos != i) {
                llegadas[escritos] = llegadas[i]
                arriba[escritos] = arriba[i]
                resueltos[escritos] = resueltos[i]
                pares[escritos] = pares[i]
                rotos[escritos] = rotos[i]
                centros[escritos] = centros[i]
                extensiones[escritos] = extensiones[i]
            }
            escritos++
        }
        cantidad = escritos
    }

    companion object {
        const val CAPACIDAD = 16
        const val ALTURA = 0.10f
        const val MEDIO_ANCHO_MS = 110.0
        const val MS_VISIBLE_MINIMO = 500.0
        const val MS_VISIBLE_MAXIMO = 8000.0

        fun msVisibleDespues(velocidad: Float): Double {
            val segundos = LimitesDePantalla.segundosParaSalirPorLaIzquierda(MundoLateral.X_JUGADOR, 0f, LimitesDePantalla.MARGEN_X, velocidad)
            return (segundos * 1000.0).coerceIn(MS_VISIBLE_MINIMO, MS_VISIBLE_MAXIMO)
        }
    }
}
