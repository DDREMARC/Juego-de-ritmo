package com.dremarc.juegoderitmo

object PistaRecta {
    const val ANCHO = 2400f
    const val ALTO = 1080f
    const val FUGA_X = 1200f
    const val FUGA_Y = 235f
    const val HORIZONTE_Y = 322f
    const val TECLAS_Y = 880f
    const val MEDIO_ANCHO_TECLA = 352f
    const val MEDIO_ANCHO_TECLA_DE_CUATRO = 264f
    const val MEDIO_ALTO_TECLA = 112f
    const val CARRIL_MAS_ANCHO = 12f
    const val CARRIL_MAS_ALTO = 12f
    const val PROPORCION_DE_NOTA = 0.58f
    const val MEDIO_ANCHO_NOTA = MEDIO_ANCHO_TECLA * PROPORCION_DE_NOTA
    const val MEDIO_ALTO_NOTA = MEDIO_ALTO_TECLA * PROPORCION_DE_NOTA
    const val MEDIA_COLA = 16f
    const val SEPARACION_DE_TRES = 732f
    const val SEPARACION_DE_CUATRO = 552f
    const val CENTRO_DEL_SEMICIRCULO_Y = HORIZONTE_Y
    const val Y_LIBRE_BAJO_EL_SEMICIRCULO = CENTRO_DEL_SEMICIRCULO_Y + 16f
    const val RADIO_DEL_ARO_GRIS = 128f
    const val RADIO_DEL_ARO_GRIS_AL_GOLPE = 144f
    const val RADIO_DEL_ARO_VIVO = 102f
    const val PROPORCION_DE_LA_LINEA = 0.6f

    const val MITAD_DE_LA_PISTA = (2028f + MEDIO_ANCHO_TECLA_DE_CUATRO + CARRIL_MAS_ANCHO / 2f - FUGA_X) / ANCHO

    private val CENTROS_DE_TRES = floatArrayOf(468f, 1200f, 1932f)
    private val CENTROS_DE_CUATRO = floatArrayOf(372f, 924f, 1476f, 2028f)

    fun centroDeTecla(ranura: Int, cuatro: Boolean): Float {
        val centros = if (cuatro) CENTROS_DE_CUATRO else CENTROS_DE_TRES
        return centros[ranura.coerceIn(0, centros.size - 1)]
    }

    fun medioAnchoDeTecla(cuatro: Boolean): Float = if (cuatro) MEDIO_ANCHO_TECLA_DE_CUATRO else MEDIO_ANCHO_TECLA

    fun inclinacion(xBase: Float): Float = (FUGA_X - xBase) / (TECLAS_Y - FUGA_Y)

    fun separacion(cuatro: Boolean): Float = if (cuatro) SEPARACION_DE_CUATRO else SEPARACION_DE_TRES

    fun xEnY(xBase: Float, y: Float): Float = FUGA_X + (xBase - FUGA_X) * (y - FUGA_Y) / (TECLAS_Y - FUGA_Y)

    fun escalaEnY(y: Float): Float = (y - FUGA_Y) / (TECLAS_Y - FUGA_Y)

    fun yDeProfundidad(h: Float): Float = TECLAS_Y + (HORIZONTE_Y - TECLAS_Y) * h

    fun esquinasDelCarril(xBase: Float, medioAncho: Float, salida: FloatArray) {
        val mitad = medioAncho + CARRIL_MAS_ANCHO / 2f
        val bajo = MEDIO_ALTO_TECLA + CARRIL_MAS_ALTO / 2f
        val escala = escalaEnY(HORIZONTE_Y)
        val centroArriba = xEnY(xBase, HORIZONTE_Y)
        salida[0] = centroArriba - mitad * escala
        salida[1] = HORIZONTE_Y
        salida[2] = centroArriba + mitad * escala
        salida[3] = HORIZONTE_Y
        salida[4] = xBase + mitad
        salida[5] = TECLAS_Y
        salida[6] = xBase - bajo * inclinacion(xBase)
        salida[7] = TECLAS_Y + bajo
        salida[8] = xBase - mitad
        salida[9] = TECLAS_Y
    }
}
