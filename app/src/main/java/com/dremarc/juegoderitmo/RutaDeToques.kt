package com.dremarc.juegoderitmo

import kotlin.math.abs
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

    fun alTocar(dedo: Int, x: Float, y: Float, ancho: Float, alto: Float, conNotas: Boolean, carrilesActivos: Int = CARRILES, usarArrastre: Boolean = true): Zona {
        if (dedo !in 0 until maximoDeDedos) return Zona.NINGUNA
        val boton = botonDeMusica(x, y)
        val carril = if (conNotas) carrilDeNota(x, y, ancho, alto, usarArrastre && hayDedoEnArrastre(), carrilesActivos) else -1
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
        const val CARRILES_DEL_PIANO = 3
        const val ANTERIOR = 0
        const val REPRODUCIR = 1
        const val SIGUIENTE = 2
        const val REPETIR = 3
        const val ANCHO_DE_PISTA = 0.9f
        const val TECLA_ALTO = 2f * PistaRecta.MEDIO_ALTO_TECLA / PistaRecta.ALTO
        const val TECLA_ABAJO = 1f - (PistaRecta.TECLAS_Y + PistaRecta.MEDIO_ALTO_TECLA) / PistaRecta.ALTO
        const val MARGEN_DE_TECLA = 1.3f
        const val BANDA_DE_NOTAS = TECLA_ABAJO + TECLA_ALTO + 0.03f
        const val RADIO_DEL_ORBE = 0.075f
        const val RADIO_DEL_BOTON = 0.048f
        private const val MARGEN_DEL_BOTON = 1.25f

        fun carrilDeNota(x: Float, y: Float, ancho: Float, alto: Float, hayArrastre: Boolean, carriles: Int = CARRILES): Int {
            val carril = carrilMasCercano(x / ancho, carriles)
            if (carril < 0) return -1
            if (hayArrastre) return carril
            if (y <= alto * BANDA_DE_NOTAS) return carril
            return if (enTecla(x, y, ancho, alto, carril, carriles, MARGEN_DE_TECLA)) carril else -1
        }

        fun carrilMasCercano(fraccionX: Float, carriles: Int): Int {
            val cuatro = carriles > CARRILES_DEL_PIANO
            val tope = PistaRecta.separacion(cuatro) * 0.5f / PistaRecta.ANCHO
            var mejor = -1
            var distancia = Float.MAX_VALUE
            for (i in 0 until carriles) {
                val dist = abs(fraccionX - PistaRecta.centroDeTecla(i, cuatro) / PistaRecta.ANCHO)
                if (dist < distancia) {
                    distancia = dist
                    mejor = i
                }
            }
            return if (distancia <= tope) mejor else -1
        }

        fun mediaAnchoDeTecla(ancho: Float, carriles: Int = CARRILES_DEL_PIANO): Float =
            ancho * PistaRecta.medioAnchoDeTecla(carriles > CARRILES_DEL_PIANO) / PistaRecta.ANCHO

        fun mediaAltoDeTecla(alto: Float): Float = alto * TECLA_ALTO * 0.5f

        fun yCentroDeTecla(alto: Float): Float = alto * (TECLA_ABAJO + TECLA_ALTO * 0.5f)

        fun inclinacionDeTecla(cx: Float, ancho: Float, alto: Float): Float =
            PistaRecta.inclinacion(cx * PistaRecta.ANCHO / ancho) * (ancho / PistaRecta.ANCHO) / (alto / PistaRecta.ALTO)

        fun enTecla(x: Float, y: Float, ancho: Float, alto: Float, carril: Int, carriles: Int, margen: Float): Boolean {
            val rx = mediaAnchoDeTecla(ancho, carriles) * margen
            val ry = mediaAltoDeTecla(alto) * margen
            val cx = centroDeCarril(carril, ancho, carriles)
            val arriba = y - yCentroDeTecla(alto)
            return abs(x - cx - inclinacionDeTecla(cx, ancho, alto) * arriba) / rx + abs(arriba) / ry <= 1f
        }

        fun centroDeCarril(i: Int, ancho: Float, carriles: Int = CARRILES): Float =
            ancho * PistaRecta.centroDeTecla(i, carriles > CARRILES_DEL_PIANO) / PistaRecta.ANCHO

        fun yDeCarril(i: Int, carriles: Int = CARRILES): Float =
            0.5f + (PistaRecta.centroDeTecla(i, carriles > CARRILES_DEL_PIANO) / PistaRecta.ANCHO - 0.5f) / ANCHO_DE_PISTA

        private fun mediaBanda(carriles: Int): Float =
            PistaRecta.separacion(carriles > CARRILES_DEL_PIANO) * 0.5f / PistaRecta.ANCHO / ANCHO_DE_PISTA

        private fun mezclar(a: Float, b: Float, d: Float): Float = a + (b - a) * d.coerceIn(0f, 1f)

        private fun ranuraDeTres(carril: Int): Int = NivelDeTeclas.ranuraDeCarril(carril, false)

        private fun ranuraDeCuatro(carril: Int): Int = NivelDeTeclas.ranuraDeCarril(carril, true)

        fun centroDeCarrilDividido(carril: Int, ancho: Float, d: Float): Float =
            mezclar(centroDeCarril(ranuraDeTres(carril), ancho, CARRILES_DEL_PIANO), centroDeCarril(ranuraDeCuatro(carril), ancho, CARRILES_DEL_PIANO + 1), d)

        fun mediaAnchoDeTeclaDividida(ancho: Float, d: Float): Float =
            mezclar(mediaAnchoDeTecla(ancho, CARRILES_DEL_PIANO), mediaAnchoDeTecla(ancho, CARRILES_DEL_PIANO + 1), d)

        fun yDeCarrilDividido(carril: Int, d: Float): Float =
            mezclar(yDeCarril(ranuraDeTres(carril), CARRILES_DEL_PIANO), yDeCarril(ranuraDeCuatro(carril), CARRILES_DEL_PIANO + 1), d)

        fun inicioDeBandaDividida(carril: Int, d: Float): Float =
            mezclar(yDeCarril(ranuraDeTres(carril), CARRILES_DEL_PIANO) - mediaBanda(CARRILES_DEL_PIANO), yDeCarril(ranuraDeCuatro(carril), CARRILES_DEL_PIANO + 1) - mediaBanda(CARRILES_DEL_PIANO + 1), d)

        fun finDeBandaDividida(carril: Int, d: Float): Float =
            mezclar(yDeCarril(ranuraDeTres(carril), CARRILES_DEL_PIANO) + mediaBanda(CARRILES_DEL_PIANO), yDeCarril(ranuraDeCuatro(carril), CARRILES_DEL_PIANO + 1) + mediaBanda(CARRILES_DEL_PIANO + 1), d)
    }
}
