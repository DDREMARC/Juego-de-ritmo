package com.dremarc.juegoderitmo

object PistaRecta {
    const val ANCHO = 2400f
    const val ALTO = 1080f
    const val FUGA_X = 1200f
    const val FUGA_Y = 60f
    const val HORIZONTE_Y = 235f
    const val TECLAS_Y = 890f
    const val MEDIO_ANCHO_TECLA = 215f
    const val MEDIO_ALTO_TECLA = 90f
    const val CARRIL_MAS_ANCHO = 34f
    const val CARRIL_MAS_ALTO = 16f
    const val MEDIO_ANCHO_NOTA = 150f
    const val MEDIO_ALTO_NOTA = 62f
    const val SEPARACION_DE_TRES = 720f
    const val SEPARACION_DE_CUATRO = 570f

    const val MITAD_DE_LA_PISTA = (2055f + MEDIO_ANCHO_TECLA + CARRIL_MAS_ANCHO / 2f - FUGA_X) / ANCHO

    private val CENTROS_DE_TRES = floatArrayOf(480f, 1200f, 1920f)
    private val CENTROS_DE_CUATRO = floatArrayOf(345f, 915f, 1485f, 2055f)

    fun centroDeTecla(ranura: Int, cuatro: Boolean): Float {
        val centros = if (cuatro) CENTROS_DE_CUATRO else CENTROS_DE_TRES
        return centros[ranura.coerceIn(0, centros.size - 1)]
    }

    fun separacion(cuatro: Boolean): Float = if (cuatro) SEPARACION_DE_CUATRO else SEPARACION_DE_TRES

    fun xEnY(xBase: Float, y: Float): Float = FUGA_X + (xBase - FUGA_X) * (y - FUGA_Y) / (TECLAS_Y - FUGA_Y)

    fun escalaEnY(y: Float): Float = (y - FUGA_Y) / (TECLAS_Y - FUGA_Y)

    fun yDeProfundidad(h: Float): Float = TECLAS_Y + (HORIZONTE_Y - TECLAS_Y) * h

    fun esquinasDelCarril(xBase: Float, salida: FloatArray) {
        val mitad = MEDIO_ANCHO_TECLA + CARRIL_MAS_ANCHO / 2f
        val bajo = MEDIO_ALTO_TECLA + CARRIL_MAS_ALTO / 2f
        salida[0] = xEnY(xBase, HORIZONTE_Y)
        salida[1] = HORIZONTE_Y
        salida[2] = xBase - mitad
        salida[3] = TECLAS_Y
        salida[4] = xBase
        salida[5] = TECLAS_Y + bajo
        salida[6] = xBase + mitad
        salida[7] = TECLAS_Y
    }
}
