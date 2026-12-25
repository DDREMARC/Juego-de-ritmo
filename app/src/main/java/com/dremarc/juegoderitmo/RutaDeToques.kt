package com.dremarc.juegoderitmo

enum class Zona { NINGUNA, ARRASTRE, NOTA, MUSICA }

class RutaDeToques(private val maximoDeDedos: Int = 6) {
    private val zonas = Array(maximoDeDedos) { Zona.NINGUNA }
    private val carriles = IntArray(maximoDeDedos) { -1 }
    private val botones = IntArray(maximoDeDedos) { -1 }

    fun reiniciar() {
        for (i in 0 until maximoDeDedos) {
            zonas[i] = Zona.NINGUNA
            carriles[i] = -1
            botones[i] = -1
        }
    }

    fun alTocar(dedo: Int, x: Float, y: Float, ancho: Float, alto: Float, conNotas: Boolean): Zona {
        if (dedo !in 0 until maximoDeDedos) return Zona.NINGUNA
        val boton = botonDeMusica(x, y, ancho, alto)
        val zona = when {
            boton >= 0 -> Zona.MUSICA
            conNotas && carrilDeNota(x, y, ancho, alto) >= 0 -> Zona.NOTA
            else -> Zona.ARRASTRE
        }
        zonas[dedo] = zona
        botones[dedo] = if (zona == Zona.MUSICA) boton else -1
        carriles[dedo] = if (zona == Zona.NOTA) carrilDeNota(x, y, ancho, alto) else -1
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
        const val NOTAS_ABAJO = 0.06f
        const val NOTAS_ARRIBA = 0.94f
        const val MUSICA_DESDE = 0.80f
        const val MUSICA_HASTA = 0.97f
        const val MUSICA_ALTURA = 0.16f

        fun carrilDeNota(x: Float, y: Float, ancho: Float, alto: Float): Int {
            val fx = x / ancho
            val fy = y / alto
            if (fx < NOTAS_DESDE || fx >= NOTAS_HASTA || fy < NOTAS_ABAJO || fy > NOTAS_ARRIBA) return -1
            val i = ((fx - NOTAS_DESDE) / (NOTAS_HASTA - NOTAS_DESDE) * CARRILES).toInt()
            return i.coerceIn(0, CARRILES - 1)
        }

        fun botonDeMusica(x: Float, y: Float, ancho: Float, alto: Float): Int {
            val fx = x / ancho
            val fy = y / alto
            if (fx < MUSICA_DESDE || fx > MUSICA_HASTA || fy > MUSICA_ALTURA) return -1
            val i = ((fx - MUSICA_DESDE) / (MUSICA_HASTA - MUSICA_DESDE) * 3).toInt()
            return i.coerceIn(0, 2)
        }

        fun centroDeBoton(i: Int, ancho: Float, alto: Float, salida: FloatArray) {
            val paso = (MUSICA_HASTA - MUSICA_DESDE) / 3f
            salida[0] = ancho * (MUSICA_DESDE + paso * (i + 0.5f))
            salida[1] = alto * MUSICA_ALTURA * 0.5f
        }

        fun centroDeCarril(i: Int, ancho: Float): Float {
            val paso = (NOTAS_HASTA - NOTAS_DESDE) / CARRILES
            return ancho * (NOTAS_DESDE + paso * (i + 0.5f))
        }
    }
}
