package com.dremarc.juegoderitmo

import kotlin.math.hypot

enum class Zona { NINGUNA, ARRASTRE, NOTA, MUSICA, PANEL }

class RutaDeToques(private val maximoDeDedos: Int = 6) {
    private val zonas = Array(maximoDeDedos) { Zona.NINGUNA }
    private val carriles = IntArray(maximoDeDedos) { -1 }
    private val botones = IntArray(maximoDeDedos) { -1 }

    var orbeX = 0f
        private set
    var orbeY = 0f
        private set
    var orbeR = 0f
        private set
    var botonR = 0f
        private set
    var panelIzquierda = 0f
        private set
    var panelAbajo = 0f
        private set
    private val botonX = FloatArray(3)
    private var botonY = 0f

    fun xDelBoton(i: Int) = botonX[i]

    fun yDelBoton() = botonY

    fun configurarPanel(ancho: Float, alto: Float, margenDerecho: Float, margenSuperior: Float, densidad: Float) {
        orbeR = alto * RADIO_DEL_ORBE
        botonR = alto * RADIO_DEL_BOTON
        val borde = 12f * densidad
        orbeX = ancho - margenDerecho - borde - orbeR
        orbeY = alto - margenSuperior - borde - orbeR
        botonY = orbeY
        val paso = botonR * 2f + 10f * densidad
        val primero = orbeX - orbeR - 16f * densidad - botonR
        for (i in 0 until 3) botonX[i] = primero - (2 - i) * paso
        panelIzquierda = botonX[0] - botonR - 8f * densidad
        panelAbajo = orbeY - orbeR - 8f * densidad
    }

    fun reiniciar() {
        for (i in 0 until maximoDeDedos) {
            zonas[i] = Zona.NINGUNA
            carriles[i] = -1
            botones[i] = -1
        }
    }

    fun botonDeMusica(x: Float, y: Float): Int {
        for (i in 0 until 3) {
            if (hypot(x - botonX[i], y - botonY) <= botonR * MARGEN_DEL_BOTON) return i
        }
        return -1
    }

    fun enElPanel(x: Float, y: Float): Boolean = x >= panelIzquierda && y >= panelAbajo

    fun alTocar(dedo: Int, x: Float, y: Float, ancho: Float, alto: Float, conNotas: Boolean): Zona {
        if (dedo !in 0 until maximoDeDedos) return Zona.NINGUNA
        val boton = botonDeMusica(x, y)
        val carril = if (conNotas) carrilDeNota(x, y, ancho, alto) else -1
        val zona = when {
            boton >= 0 -> Zona.MUSICA
            enElPanel(x, y) -> Zona.PANEL
            carril >= 0 -> Zona.NOTA
            else -> Zona.ARRASTRE
        }
        zonas[dedo] = zona
        botones[dedo] = if (zona == Zona.MUSICA) boton else -1
        carriles[dedo] = if (zona == Zona.NOTA) carril else -1
        return zona
    }

    fun alSoltar(dedo: Int) {
        if (dedo !in 0 until maximoDeDedos) return
        zonas[dedo] = Zona.NINGUNA
        carriles[dedo] = -1
        botones[dedo] = -1
    }

    fun zonaDe(dedo: Int): Zona = if (dedo in 0 until maximoDeDedos) zonas[dedo] else Zona.NINGUNA

    fun carrilDe(dedo: Int): Int = if (dedo in 0 until maximoDeDedos) carriles[dedo] else -1

    fun botonDe(dedo: Int): Int = if (dedo in 0 until maximoDeDedos) botones[dedo] else -1

    fun hayDedoEnArrastre(): Boolean {
        for (i in 0 until maximoDeDedos) if (zonas[i] == Zona.ARRASTRE) return true
        return false
    }

    companion object {
        const val CARRILES = 4
        const val ANTERIOR = 0
        const val REPRODUCIR = 1
        const val SIGUIENTE = 2
        const val NOTAS_DESDE = 0.64f
        const val NOTAS_HASTA = 0.97f
        const val NOTAS_ABAJO = 0.12f
        const val NOTAS_ARRIBA = 0.72f
        const val RADIO_DEL_ORBE = 0.075f
        const val RADIO_DEL_BOTON = 0.048f
        private const val MARGEN_DEL_BOTON = 1.25f

        fun carrilDeNota(x: Float, y: Float, ancho: Float, alto: Float): Int {
            val fx = x / ancho
            val fy = y / alto
            if (fx < NOTAS_DESDE || fx >= NOTAS_HASTA || fy < NOTAS_ABAJO || fy > NOTAS_ARRIBA) return -1
            val i = ((fx - NOTAS_DESDE) / (NOTAS_HASTA - NOTAS_DESDE) * CARRILES).toInt()
            return i.coerceIn(0, CARRILES - 1)
        }

        fun centroDeCarril(i: Int, ancho: Float): Float {
            val paso = (NOTAS_HASTA - NOTAS_DESDE) / CARRILES
            return ancho * (NOTAS_DESDE + paso * (i + 0.5f))
        }
    }
}
