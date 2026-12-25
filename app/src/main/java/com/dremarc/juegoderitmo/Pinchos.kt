package com.dremarc.juegoderitmo

class Pinchos {
    private val llegadas = DoubleArray(CAPACIDAD)
    private val arriba = BooleanArray(CAPACIDAD)
    private val resueltos = BooleanArray(CAPACIDAD)

    var cantidad = 0
        private set

    fun llegada(i: Int) = llegadas[i]

    fun enElTecho(i: Int) = arriba[i]

    fun resuelto(i: Int) = resueltos[i]

    fun reiniciar() {
        cantidad = 0
    }

    fun agregar(llegadaMs: Double, enElTecho: Boolean): Boolean {
        if (cantidad >= CAPACIDAD) return false
        llegadas[cantidad] = llegadaMs
        arriba[cantidad] = enElTecho
        resueltos[cantidad] = false
        cantidad++
        return true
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

    fun limpiar(tMs: Double) {
        var escritos = 0
        for (i in 0 until cantidad) {
            if (resueltos[i] && tMs - llegadas[i] > MS_VISIBLE_DESPUES) continue
            if (escritos != i) {
                llegadas[escritos] = llegadas[i]
                arriba[escritos] = arriba[i]
                resueltos[escritos] = resueltos[i]
            }
            escritos++
        }
        cantidad = escritos
    }

    companion object {
        const val CAPACIDAD = 12
        const val ALTURA = 0.10f
        const val MEDIO_ANCHO_MS = 110.0
        const val MS_VISIBLE_DESPUES = 500.0
    }
}
