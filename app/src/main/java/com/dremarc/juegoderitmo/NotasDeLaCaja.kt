package com.dremarc.juegoderitmo

class NotasLanzadas {
    private val xs = FloatArray(CAPACIDAD)
    private val ys = FloatArray(CAPACIDAD)
    private val vivas = BooleanArray(CAPACIDAD)
    private var espera = 0f

    var pendientes = 0
        private set
    var lanzadasEnTotal = 0
        private set

    val hayAlguna: Boolean
        get() {
            if (pendientes > 0) return true
            for (i in 0 until CAPACIDAD) if (vivas[i]) return true
            return false
        }

    fun viva(i: Int) = vivas[i]

    fun x(i: Int) = xs[i]

    fun y(i: Int) = ys[i]

    fun reiniciar() {
        pendientes = 0
        espera = 0f
        for (i in 0 until CAPACIDAD) vivas[i] = false
    }

    fun lanzar(cantidad: Int = CANTIDAD) {
        pendientes += cantidad
        espera = 0f
    }

    fun consumir(i: Int) {
        vivas[i] = false
    }

    fun avanzar(segundos: Float, xNave: Float, yNave: Float) {
        for (i in 0 until CAPACIDAD) {
            if (!vivas[i]) continue
            xs[i] += VELOCIDAD * segundos
            if (xs[i] > X_FINAL) vivas[i] = false
        }
        if (pendientes <= 0) return
        espera -= segundos
        if (espera > 0f) return
        for (i in 0 until CAPACIDAD) {
            if (vivas[i]) continue
            vivas[i] = true
            xs[i] = xNave + SALIDA
            ys[i] = yNave
            pendientes--
            lanzadasEnTotal++
            espera = SEGUNDOS_ENTRE_NOTAS
            return
        }
    }

    companion object {
        const val CANTIDAD = 5
        const val CAPACIDAD = 8
        const val VELOCIDAD = 1.1f
        const val SALIDA = 0.04f
        const val X_FINAL = 1.1f
        const val SEGUNDOS_ENTRE_NOTAS = 0.22f
        const val RADIO = 0.03f
    }
}

class NotasExpansivas {
    var segundos = 0f
        private set
    var xOrigen = 0f
        private set
    var yOrigen = 0f
        private set
    var activa = false
        private set
    var limpiarAhora = false
        private set

    fun reiniciar() {
        activa = false
        limpiarAhora = false
        segundos = 0f
    }

    fun iniciar(x: Float, y: Float) {
        xOrigen = x
        yOrigen = y
        segundos = 0f
        activa = true
        limpiarAhora = false
    }

    fun radio(i: Int): Float = max0((segundos - i * SEGUNDOS_ENTRE_NOTAS) * VELOCIDAD)

    fun avanzar(delta: Float) {
        limpiarAhora = false
        if (!activa) return
        segundos += delta
        if (segundos >= DURACION) {
            activa = false
            return
        }
        limpiarAhora = radio(0) >= RADIO_QUE_CUBRE_TODO
    }

    private fun max0(v: Float) = if (v > 0f) v else 0f

    companion object {
        const val CANTIDAD = 5
        const val SEGUNDOS_ENTRE_NOTAS = 0.1f
        const val VELOCIDAD = 3f
        const val RADIO_QUE_CUBRE_TODO = 2.2f
        const val DURACION = RADIO_QUE_CUBRE_TODO / VELOCIDAD + CANTIDAD * SEGUNDOS_ENTRE_NOTAS + 0.2f
    }
}
