package com.dremarc.juegoderitmo

import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

object AjusteDeTexto {
    const val MARGEN_DEL_TRAZO = 1.12f
    const val MITAD_DEL_ALTO = 0.62f
    const val DENOMINADOR_MINIMO = 0.1f

    fun nivel(anchos: FloatArray, cantidad: Int, maximo: Float): Int {
        for (i in 0 until cantidad) if (anchos[i] <= maximo) return i
        return max(0, cantidad - 1)
    }

    fun ancho(natural: Float, maximo: Float): Float = min(natural, max(0f, maximo))

    private fun denominador(cap: Float, ry: Float): Float {
        val h = cap * MITAD_DEL_ALTO / max(1f, ry)
        return max(DENOMINADOR_MINIMO, 1f / (MARGEN_DEL_TRAZO * MARGEN_DEL_TRAZO) - h * h)
    }

    fun radioX(anchoDelTexto: Float, cap: Float, ry: Float, relleno: Float): Float {
        val m = anchoDelTexto / 2f
        return max(m / sqrt(denominador(cap, ry)), m + relleno)
    }

    fun textoMaximo(rxMaximo: Float, cap: Float, ry: Float, relleno: Float): Float =
        max(0f, 2f * min(rxMaximo * sqrt(denominador(cap, ry)), rxMaximo - relleno))

    fun cabeEnLaElipse(anchoDelTexto: Float, cap: Float, rx: Float, ry: Float): Boolean {
        val a = anchoDelTexto / 2f / max(1f, rx)
        val h = cap * MITAD_DEL_ALTO / max(1f, ry)
        return (a * a + h * h) * MARGEN_DEL_TRAZO * MARGEN_DEL_TRAZO <= 1.0001f
    }
}

class DisposicionDelMenu {
    var ancho = 0f
        private set
    var alto = 0f
        private set
    private var d = 1f
    private var izq = 0f
    private var sup = 0f
    private var der = 0f
    private var panelIzq = 0f
    private var panelAbajo = 0f
    private var capT = 0f
    private var capC = 0f
    private var capP = 0f

    val x0 = FloatArray(CANTIDAD)
    val y0 = FloatArray(CANTIDAD)
    val x1 = FloatArray(CANTIDAD)
    val y1 = FloatArray(CANTIDAD)
    val visible = BooleanArray(CANTIDAD)
    val natural = FloatArray(CANTIDAD)
    val anchoDeTexto = FloatArray(CANTIDAD)
    val capDelTexto = FloatArray(CANTIDAD)

    var hayLineaViva = false
    var hayActualizacion = false
    var hayEstado = false
    var hayMusica = false
    var hayAccionDeBusqueda = false
    var hayEtiquetaDeSincronia = false

    fun configurar(ancho: Float, alto: Float, d: Float, izq: Float, sup: Float, der: Float, panelIzq: Float, panelAbajo: Float, capTitulo: Float, capCuerpo: Float, capPequena: Float) {
        this.ancho = ancho
        this.alto = alto
        this.d = d
        this.izq = izq
        this.sup = sup
        this.der = der
        this.panelIzq = panelIzq
        this.panelAbajo = panelAbajo
        capT = capTitulo
        capC = capCuerpo
        capP = capPequena
    }

    private fun columna(): Float = max(1f, ancho - 2f * (max(izq, der) + 12f * d))

    private fun limiteDelPanel(): Float = max(1f, 2f * (panelIzq - ancho / 2f - 8f * d))

    private fun anchoDeFila(): Float = max(1f, min(ancho - 2f * (max(izq, der) + 16f * d), 620f * d))

    fun esElipse(s: Int): Boolean = ELIPSES[s]

    fun maximoDeTexto(s: Int): Float {
        val w = anchoDeFila()
        return when (s) {
            TITULO -> columna()
            LINEA_VIVA -> 0.7f * ancho
            JUGAR -> AjusteDeTexto.textoMaximo(columna() / 2f, capT, capT / 2f + 26f * d, 28f * d)
            CANCIONES, AJUSTES -> AjusteDeTexto.textoMaximo(columna() / 2f, capC, capC / 2f + 18f * d, 20f * d)
            ACTUALIZACION -> AjusteDeTexto.textoMaximo(columna() / 2f, capP, capP / 2f + 12f * d, 16f * d)
            ESTADO -> columna()
            A_ATRAS -> AjusteDeTexto.textoMaximo(0.25f * w, capC, capC / 2f + 14f * d, 16f * d)
            A_TITULO -> min(columna(), limiteDelPanel())
            CAP_NOMBRE, SIL_NOMBRE -> w - 20f * d - 0.32f * w - 12f * d
            CAP_ESTADO, SIL_ESTADO -> AjusteDeTexto.textoMaximo(0.16f * w, capC, capC / 2f + 7f * d, 10f * d)
            CAP_AYUDA, SIL_AYUDA, AVISO -> w - 20f * d
            CAL_BOTON, MUS_BOTON, BUS_BOTON -> AjusteDeTexto.textoMaximo(0.3f * w, capC, capC / 2f + 18f * d, 20f * d)
            BUS_ACCION -> AjusteDeTexto.textoMaximo(0.2f * w, capC, capC / 2f + 18f * d, 20f * d)
            CAL_MENOS, CAL_MAS -> 40f * d
            CAL_ETIQUETA -> 0.3f * w
            BUS_ESTADO -> 0.5f * w
            VERSION -> w
            else -> 0f
        }
    }

    private fun ryDe(cap: Float, relleno: Float): Float = max(cap / 2f + relleno, 0.78f * cap)

    private fun limpiar() {
        for (i in 0 until CANTIDAD) {
            visible[i] = false
            anchoDeTexto[i] = 0f
            x0[i] = 0f
            y0[i] = 0f
            x1[i] = 0f
            y1[i] = 0f
        }
        capDelTexto[TITULO] = capT
        capDelTexto[A_TITULO] = capT
        capDelTexto[JUGAR] = capT
        for (s in intArrayOf(LINEA_VIVA, ACTUALIZACION, CAP_AYUDA, SIL_AYUDA, CAL_ETIQUETA, BUS_ESTADO, AVISO, VERSION)) capDelTexto[s] = capP
        for (s in intArrayOf(ESTADO, CANCIONES, AJUSTES, A_ATRAS, CAP_NOMBRE, CAP_ESTADO, SIL_NOMBRE, SIL_ESTADO, CAL_BOTON, CAL_MENOS, CAL_MAS, MUS_BOTON, BUS_BOTON, BUS_ACCION)) capDelTexto[s] = capC
    }

    private fun poner(s: Int, cx: Float, cy: Float, w: Float, h: Float) {
        x0[s] = cx - w / 2f
        x1[s] = cx + w / 2f
        y0[s] = cy - h / 2f
        y1[s] = cy + h / 2f
        visible[s] = true
    }

    private fun ponerIzquierda(s: Int, izquierda: Float, cy: Float, w: Float, h: Float) = poner(s, izquierda + w / 2f, cy, w, h)

    private fun radio(s: Int, ry: Float, relleno: Float, rxMaximo: Float, rxMinimo: Float): Float {
        val tw = min(natural[s], AjusteDeTexto.textoMaximo(rxMaximo, capDelTexto[s], ry, relleno))
        anchoDeTexto[s] = tw
        return max(min(rxMinimo, rxMaximo), AjusteDeTexto.radioX(tw, capDelTexto[s], ry, relleno))
    }

    private fun texto(s: Int, cx: Float, cy: Float, h: Float, maximo: Float) {
        val tw = AjusteDeTexto.ancho(natural[s], maximo)
        anchoDeTexto[s] = tw
        poner(s, cx, cy, tw, h)
    }

    private fun textoIzquierda(s: Int, izquierda: Float, cy: Float, h: Float, maximo: Float) {
        val tw = AjusteDeTexto.ancho(natural[s], maximo)
        anchoDeTexto[s] = tw
        ponerIzquierda(s, izquierda, cy, tw, h)
    }

    private fun solucion(disponible: Float, t: Float, pe: Float, pg: Float, salida: FloatArray) {
        val total = pe + pg
        val k = if (total <= 0f) 1f else (disponible - t) / total
        if (k >= 1f) {
            salida[0] = 1f
            salida[1] = if (pg <= 0f) 1f else ((disponible - t - pe) / pg).coerceIn(1f, 1.6f)
        } else {
            val kk = max(0.3f, k)
            salida[0] = kk
            salida[1] = kk
        }
    }

    private val ks = FloatArray(2)

    fun principal() {
        limpiar()
        val cx = ancho / 2f
        val col = columna()
        val limite = limiteDelPanel()
        val bajoPanel = natural[TITULO] > limite
        val techo = if (bajoPanel) min(alto - sup - 6f * d, panelAbajo - 4f * d) else alto - sup - 6f * d
        val disponible = techo - 8f * d
        val hT = capT * 1.6f
        val hViva = capP * 1.5f
        val hEstado = capC * 1.3f
        var t = hT + capT + 2f * capC
        var pe = 52f * d + 2f * 36f * d
        var pg = 12f * d + 2f * 10f * d
        if (hayLineaViva) {
            t += hViva
            pg += 4f * d
        }
        if (hayActualizacion) {
            t += capP
            pe += 24f * d
            pg += 10f * d
        }
        if (hayEstado) {
            t += hEstado
            pg += 6f * d
        }
        solucion(disponible, t, pe, pg, ks)
        val ke = ks[0]
        val kg = ks[1]
        var cursor = techo
        texto(TITULO, cx, cursor - hT / 2f, hT, col)
        cursor -= hT
        if (hayLineaViva) {
            cursor -= 4f * d * kg
            texto(LINEA_VIVA, cx, cursor - hViva / 2f, hViva, if (cursor > panelAbajo) min(0.7f * ancho, limite) else 0.7f * ancho)
            cursor -= hViva
        }
        cursor -= 12f * d * kg
        val ryJ = ryDe(capT, 26f * d * ke)
        val ryB = ryDe(capC, 18f * d * ke)
        val topeJ = (if (cursor > panelAbajo) min(col, limite) else col) / 2f
        val rxJ = radio(JUGAR, ryJ, 28f * d, topeJ, 90f * d)
        cursor -= ryJ
        val cyJ = cursor
        cursor -= ryJ + 10f * d * kg
        val topeB = (if (cursor > panelAbajo) min(col, limite) else col) / 2f
        val rxC = radio(CANCIONES, ryB, 20f * d, topeB, 70f * d)
        val rxA = radio(AJUSTES, ryB, 20f * d, topeB, 70f * d)
        val rxB = max(rxC, rxA)
        val rxM = min(max(rxB, rxJ * 0.8f), topeB)
        val rxJJ = min(max(rxJ, rxM), topeJ)
        poner(JUGAR, cx, cyJ, rxJJ * 2f, ryJ * 2f)
        cursor -= ryB
        poner(CANCIONES, cx, cursor, rxM * 2f, ryB * 2f)
        cursor -= ryB + 10f * d * kg
        cursor -= ryB
        poner(AJUSTES, cx, cursor, rxM * 2f, ryB * 2f)
        cursor -= ryB
        if (hayActualizacion) {
            cursor -= 10f * d * kg
            val ryU = ryDe(capP, 12f * d * ke)
            val rxU = radio(ACTUALIZACION, ryU, 16f * d, col / 2f, 60f * d)
            cursor -= ryU
            poner(ACTUALIZACION, cx, cursor, rxU * 2f, ryU * 2f)
            cursor -= ryU
        }
        if (hayEstado) {
            cursor -= 6f * d * kg
            texto(ESTADO, cx, cursor - hEstado / 2f, hEstado, col)
            cursor -= hEstado
        }
    }

    fun ajustes() {
        limpiar()
        val cx = ancho / 2f
        val w = anchoDeFila()
        val l = cx - w / 2f
        val r = cx + w / 2f
        val px = 10f * d
        val techo = alto - sup - 6f * d
        val fondo = 6f * d
        val hT = capT * 1.6f
        val hPie = capP * 1.5f
        val filas = if (hayMusica) 3 else 2
        val bajoPanel = r > panelIzq - 4f * d
        val bandaMinima = max(hT, 2f * ryDe(capC, 14f * d * 0.3f))
        val perdida = if (bajoPanel) max(0f, techo - bandaMinima - (panelAbajo - 4f * d)) else 0f
        val t = hT + 2f * (capC + hPie) + capC * filas + 2f * hPie + perdida
        val pe = 2f * 28f * d + 44f * d * filas
        val pg = 6f * d * (filas + 3) + 4f * d + 8f * d
        solucion(techo - fondo, t, pe, pg, ks)
        val ke = ks[0]
        val kg = ks[1]

        val ryAtras = ryDe(capC, 14f * d * ke)
        val rxAtras = radio(A_ATRAS, ryAtras, 16f * d, 0.25f * w, 50f * d)
        val yBanda = techo - max(hT, 2f * ryAtras) / 2f
        poner(A_ATRAS, max(izq, 0f) + 12f * d + rxAtras, yBanda, rxAtras * 2f, ryAtras * 2f)
        val libre = 2f * (cx - x1[A_ATRAS] - 8f * d)
        texto(A_TITULO, cx, yBanda, hT, min(min(columna(), limiteDelPanel()), max(0f, libre)))
        var cursor = techo - max(hT, 2f * ryAtras)
        if (bajoPanel) cursor = min(cursor, panelAbajo - 4f * d)

        val hLinea = max(capC + 14f * d * ke, 2f * ryDe(capC, 7f * d * ke))
        val rySi = hLinea / 2f
        val hToggle = 2f * 6f * d * ke + hLinea + 2f * d * ke + hPie
        cursor -= 6f * d * kg
        fila(CAP_FILA, CAP_NOMBRE, CAP_ESTADO, CAP_AYUDA, cursor, hToggle, l, r, px, rySi, hPie, w, 6f * d * ke)
        cursor -= hToggle + 6f * d * kg
        fila(SIL_FILA, SIL_NOMBRE, SIL_ESTADO, SIL_AYUDA, cursor, hToggle, l, r, px, rySi, hPie, w, 6f * d * ke)
        cursor -= hToggle + 6f * d * kg

        val ryB = ryDe(capC, 18f * d * ke)
        val hBoton = 2f * ryB + 8f * d * ke
        val yCal = cursor - hBoton / 2f
        poner(CAL_FILA, cx, yCal, w, hBoton)
        val rxCal = radio(CAL_BOTON, ryB, 20f * d, 0.3f * w, 70f * d)
        ponerIzquierda(CAL_BOTON, l + px, yCal, rxCal * 2f, ryB * 2f)
        if (hayEtiquetaDeSincronia) {
            val libreCal = (r - px) - (x1[CAL_BOTON] + 12f * d)
            val tope = min(40f * d, max(0f, (libreCal - 16f * d) / 4f))
            val rxMM = radio(CAL_MENOS, ryB, 12f * d, tope, 22f * d)
            radio(CAL_MAS, ryB, 12f * d, tope, 22f * d)
            val etiqueta = AjusteDeTexto.ancho(natural[CAL_ETIQUETA], max(0f, libreCal - 4f * rxMM - 16f * d))
            anchoDeTexto[CAL_ETIQUETA] = etiqueta
            val total = 4f * rxMM + 16f * d + etiqueta
            val inicio = x1[CAL_BOTON] + 12f * d + max(0f, (libreCal - total) / 2f)
            ponerIzquierda(CAL_MENOS, inicio, yCal, rxMM * 2f, ryB * 2f)
            poner(CAL_ETIQUETA, inicio + 2f * rxMM + 8f * d + etiqueta / 2f, yCal, etiqueta, capP * 1.5f)
            ponerIzquierda(CAL_MAS, inicio + 2f * rxMM + 16f * d + etiqueta, yCal, rxMM * 2f, ryB * 2f)
        }
        cursor -= hBoton + 6f * d * kg

        if (hayMusica) {
            val yMus = cursor - hBoton / 2f
            poner(MUS_FILA, cx, yMus, w, hBoton)
            val rxMus = radio(MUS_BOTON, ryB, 20f * d, 0.3f * w, 70f * d)
            ponerIzquierda(MUS_BOTON, l + px, yMus, rxMus * 2f, ryB * 2f)
            cursor -= hBoton + 6f * d * kg
        }

        val yBus = cursor - hBoton / 2f
        poner(BUS_FILA, cx, yBus, w, hBoton)
        val rxBus = radio(BUS_BOTON, ryB, 20f * d, 0.3f * w, 70f * d)
        ponerIzquierda(BUS_BOTON, l + px, yBus, rxBus * 2f, ryB * 2f)
        var derechaDeBotones = x1[BUS_BOTON]
        if (hayAccionDeBusqueda) {
            val rxAcc = radio(BUS_ACCION, ryB, 20f * d, min(0.2f * w, max(0f, (r - px - derechaDeBotones - 10f * d) / 2f)), 60f * d)
            ponerIzquierda(BUS_ACCION, derechaDeBotones + 10f * d, yBus, rxAcc * 2f, ryB * 2f)
            derechaDeBotones = x1[BUS_ACCION]
        }
        val libreBus = (r - px) - (derechaDeBotones + 12f * d)
        if (libreBus >= 40f * d && natural[BUS_ESTADO] > 0f) {
            val tw = AjusteDeTexto.ancho(natural[BUS_ESTADO], libreBus)
            anchoDeTexto[BUS_ESTADO] = tw
            ponerIzquierda(BUS_ESTADO, r - px - tw, yBus, tw, capP * 1.5f)
        }

        texto(VERSION, cx, fondo + hPie / 2f, hPie, w)
        texto(AVISO, cx, fondo + hPie + 4f * d * kg + hPie / 2f, hPie, w - 20f * d)
    }

    private fun fila(contenedor: Int, nombre: Int, estado: Int, ayuda: Int, arriba: Float, h: Float, l: Float, r: Float, px: Float, rySi: Float, hPie: Float, w: Float, relleno: Float) {
        poner(contenedor, (l + r) / 2f, arriba - h / 2f, w, h)
        val yLinea = arriba - relleno - rySi
        val rxEstado = radio(estado, rySi, 10f * d, 0.16f * w, 40f * d)
        poner(estado, r - px - rxEstado, yLinea, rxEstado * 2f, rySi * 2f)
        textoIzquierda(nombre, l + px, yLinea, capC * 1.4f, max(0f, w - 2f * px - 2f * rxEstado - 12f * d))
        textoIzquierda(ayuda, l + px, arriba - h + relleno + hPie / 2f, hPie, w - 2f * px)
    }

    companion object {
        const val TITULO = 0
        const val LINEA_VIVA = 1
        const val JUGAR = 2
        const val CANCIONES = 3
        const val AJUSTES = 4
        const val ACTUALIZACION = 5
        const val ESTADO = 6
        const val A_ATRAS = 7
        const val A_TITULO = 8
        const val CAP_FILA = 9
        const val CAP_NOMBRE = 10
        const val CAP_ESTADO = 11
        const val CAP_AYUDA = 12
        const val SIL_FILA = 13
        const val SIL_NOMBRE = 14
        const val SIL_ESTADO = 15
        const val SIL_AYUDA = 16
        const val CAL_FILA = 17
        const val CAL_BOTON = 18
        const val CAL_MENOS = 19
        const val CAL_ETIQUETA = 20
        const val CAL_MAS = 21
        const val MUS_FILA = 22
        const val MUS_BOTON = 23
        const val BUS_FILA = 24
        const val BUS_BOTON = 25
        const val BUS_ACCION = 26
        const val BUS_ESTADO = 27
        const val AVISO = 28
        const val VERSION = 29
        const val CANTIDAD = 30
        const val PRIMERO_DE_PRINCIPAL = TITULO
        const val ULTIMO_DE_PRINCIPAL = ESTADO
        const val PRIMERO_DE_AJUSTES = A_ATRAS
        const val ULTIMO_DE_AJUSTES = VERSION

        val PADRE = intArrayOf(
            -1, -1, -1, -1, -1, -1, -1, -1, -1,
            -1, CAP_FILA, CAP_FILA, CAP_FILA,
            -1, SIL_FILA, SIL_FILA, SIL_FILA,
            -1, CAL_FILA, CAL_FILA, CAL_FILA, CAL_FILA,
            -1, MUS_FILA,
            -1, BUS_FILA, BUS_FILA, BUS_FILA,
            -1, -1,
        )

        val ELIPSES = BooleanArray(CANTIDAD).also {
            for (s in intArrayOf(JUGAR, CANCIONES, AJUSTES, ACTUALIZACION, A_ATRAS, CAP_ESTADO, SIL_ESTADO, CAL_BOTON, CAL_MENOS, CAL_MAS, MUS_BOTON, BUS_BOTON, BUS_ACCION)) it[s] = true
        }
    }
}
