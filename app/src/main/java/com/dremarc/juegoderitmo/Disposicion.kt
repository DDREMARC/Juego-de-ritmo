package com.dremarc.juegoderitmo

import kotlin.math.max
import kotlin.math.min

object Disposicion {
    const val VIDA_X = 0.017f
    const val VIDA_ANCHO = 0.016f
    const val VIDA_ABAJO = 0.47f
    const val VIDA_ALTO = 0.29f
    const val Y_TITULO = 0.93f
    const val Y_VERSION = 0.814f
    const val Y_BOTON_PRINCIPAL = 0.634f
    const val Y_BOTON_BUSCAR = 0.40f
    const val HUECO_VERTICAL_DP = 5f
    const val SEPARACION_DE_LA_FILA_DP = 8f
    const val MARGEN_DE_TECLA_DP = 2f
    const val Y_REFLEJO_DP = 64f
    const val Y_MEMORIA_DP = 80f
    const val Y_AVISO_DEL_PIANO_DP = 110f
    const val Y_CAL_TITULO = 0.74f
    const val Y_CAL_PUNTOS = 0.56f
    const val Y_CAL_AYUDA = 0.43f
    const val Y_CAL_BOTONES = 0.22f
    const val SEPARACION_DE_LA_LINEA_DP = 14f
    const val PASO_DE_PUNTOS_DP = 22f
    const val RADIO_DE_PUNTO_DP = 7f
    const val MARGEN_SUPERIOR_DE_LA_LISTA_DP = 8f
    const val SEPARACION_DE_LA_LISTA_DP = 8f
    const val FILA_DE_LA_LISTA_DP = 40f
    const val BAJO_LOS_BOTONES_DE_LA_LISTA_DP = 6f
    const val SOBRE_LOS_BOTONES_DE_LA_LISTA_DP = 8f
    const val MARGEN_DEL_BOTON_DE_CANCIONES_DP = 16f
    const val RELLENO_DEL_BOTON_DE_CANCIONES_DP = 20f
    const val HUECO_DEL_BOTON_DE_CANCIONES_DP = 12f
    const val FILAS_MINIMAS_DE_LA_LISTA = 3
    const val HUECO_DE_LA_COLUMNA_DE_CAPTURA_DP = 16f
    const val MARGEN_DERECHO_DE_CAPTURA_DP = 12f
    const val RELLENO_X_DEL_BOTON_DE_CAPTURA_DP = 10f
    const val RELLENO_Y_DEL_BOTON_DE_CAPTURA_DP = 8f

    fun bordeSuperiorDeLaFilaInferior(d: Float, capHeight: Float): Float = 14f * d + capHeight / 2f

    fun inicioDeLaBarraDeProgreso(izquierdo: Float, d: Float, anchoDelTiempo: Float): Float =
        izquierdo + 24f * d + max(anchoDelTiempo, 60f * d) + 14f * d

    fun inicioDelAviso(izquierdo: Float, d: Float, derechaDeLaVida: Float): Float =
        max(izquierdo + 32f * d, derechaDeLaVida + 14f * d)

    fun inicioDelAvisoSobreBotones(inicio: Float, derechaDeLosBotones: Float, visibles: Boolean, d: Float): Float =
        if (visibles) max(inicio, derechaDeLosBotones + 8f * d) else inicio

    fun anchoDelAvisoCentrado(centro: Float, izquierda: Float, derecha: Float, minimo: Float): Float {
        val ancho = 2f * min(centro - izquierda, derecha - centro)
        return if (ancho >= minimo) ancho else derecha - izquierda
    }

    fun inicioDelAvisoCentrado(centro: Float, izquierda: Float, derecha: Float, minimo: Float): Float {
        val ancho = 2f * min(centro - izquierda, derecha - centro)
        return if (ancho >= minimo) centro - ancho / 2f else izquierda
    }

    fun yDeLaFilaDeAjustes(ryDeLaFila: Float, d: Float): Float = ryDeLaFila + SEPARACION_DE_LA_FILA_DP * d

    fun yDelAviso(yDeLaFila: Float, ryDeLaFila: Float, d: Float, capPequena: Float): Float =
        yDeLaFila + ryDeLaFila + HUECO_VERTICAL_DP * d + capPequena

    fun yDelEstado(yDelAviso: Float, d: Float, capCuerpo: Float): Float =
        yDelAviso + HUECO_VERTICAL_DP * d + capCuerpo

    fun yDelTituloDeLaLista(alto: Float, margenSuperior: Float, d: Float): Float =
        alto - margenSuperior - MARGEN_SUPERIOR_DE_LA_LISTA_DP * d

    fun yDeLaAyudaDeLaLista(yTitulo: Float, capTitulo: Float, d: Float): Float =
        yTitulo - capTitulo - SEPARACION_DE_LA_LISTA_DP * d

    fun arribaDeLaLista(yAyuda: Float, capPequena: Float, d: Float, abajoDelPanel: Float): Float =
        min(yAyuda - capPequena - SEPARACION_DE_LA_LISTA_DP * d, abajoDelPanel - 2f * d)

    fun yDeLosBotonesDeLaLista(ryBoton: Float, d: Float): Float =
        ryBoton + SOBRE_LOS_BOTONES_DE_LA_LISTA_DP * d

    fun abajoDeLaLista(yBotones: Float, ryBoton: Float, d: Float): Float =
        yBotones + ryBoton * GeometriaDeBotones.MARGEN_VERTICAL + BAJO_LOS_BOTONES_DE_LA_LISTA_DP * d

    fun filasVisiblesDeLaLista(arriba: Float, abajo: Float, d: Float): Int =
        max(0, ((arriba - abajo) / (FILA_DE_LA_LISTA_DP * d)).toInt())

    fun maximoDelDesplazamiento(cantidad: Int, arriba: Float, abajo: Float, d: Float): Float =
        max(0f, cantidad * FILA_DE_LA_LISTA_DP * d - (arriba - abajo))

    fun xDelBotonDeCanciones(margenIzquierdo: Float, d: Float, rx: Float): Float =
        margenIzquierdo + MARGEN_DEL_BOTON_DE_CANCIONES_DP * d + rx

    fun yDelBotonDeCanciones(alto: Float, capTitulo: Float): Float = alto * Y_TITULO - capTitulo / 2f

    fun yDelBotonDeCancionesEnSuFila(alto: Float, capTitulo: Float, d: Float, ryBoton: Float): Float =
        alto * Y_BOTON_PRINCIPAL + capTitulo * 0.5f + 26f * d + ryBoton * GeometriaDeBotones.MARGEN_VERTICAL + HUECO_VERTICAL_DP * d

    fun cabeBotonDeCancionesAlLadoDelTitulo(ancho: Float, anchoDelTitulo: Float, margenIzquierdo: Float, d: Float, anchoDelBoton: Float): Boolean =
        margenIzquierdo + MARGEN_DEL_BOTON_DE_CANCIONES_DP * d + anchoDelBoton + HUECO_DEL_BOTON_DE_CANCIONES_DP * d <= (ancho - anchoDelTitulo) / 2f

    fun izquierdaDeLaColumnaDeCaptura(ancho: Float, rxDelPrincipal: Float, d: Float): Float =
        ancho / 2f + rxDelPrincipal + HUECO_DE_LA_COLUMNA_DE_CAPTURA_DP * d

    fun derechaDeLaColumnaDeCaptura(ancho: Float, margenDerecho: Float, d: Float): Float =
        ancho - margenDerecho - MARGEN_DERECHO_DE_CAPTURA_DP * d

    fun izquierdaDeLaColumnaDeSilencio(margenIzquierdo: Float, d: Float): Float =
        margenIzquierdo + MARGEN_DERECHO_DE_CAPTURA_DP * d

    fun derechaDeLaColumnaDeSilencio(ancho: Float, rxDelPrincipal: Float, d: Float): Float =
        ancho / 2f - rxDelPrincipal - HUECO_DE_LA_COLUMNA_DE_CAPTURA_DP * d

    fun anchoDeLaColumnaDeCaptura(izquierda: Float, derecha: Float): Float = max(0f, derecha - izquierda)

    fun anchoDelTextoDeCaptura(anchoDeLaColumna: Float, d: Float): Float =
        max(1f, anchoDeLaColumna - 2f * RELLENO_X_DEL_BOTON_DE_CAPTURA_DP * d)

    fun yDelBotonDeCaptura(alto: Float): Float = alto * Y_BOTON_PRINCIPAL

    fun ryDelBotonDeCaptura(altoDelTexto: Float, d: Float): Float =
        altoDelTexto / 2f + RELLENO_Y_DEL_BOTON_DE_CAPTURA_DP * d

    fun rxDelBotonDeCaptura(anchoDelTexto: Float, d: Float): Float =
        anchoDelTexto / 2f + RELLENO_X_DEL_BOTON_DE_CAPTURA_DP * d
}
