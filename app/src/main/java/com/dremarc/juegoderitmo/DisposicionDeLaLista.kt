package com.dremarc.juegoderitmo

import kotlin.math.max
import kotlin.math.min

class DisposicionDeLaLista {
    var ancho = 0f
        private set
    var alto = 0f
        private set
    var densidad = 1f
        private set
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

    val fx0 = FloatArray(FILA_CANTIDAD)
    val fy0 = FloatArray(FILA_CANTIDAD)
    val fx1 = FloatArray(FILA_CANTIDAD)
    val fy1 = FloatArray(FILA_CANTIDAD)

    var filaAlto = 0f
        private set
    var ondasAncho = 0f
        private set
    var lineasQueCaben = 0
        private set
    var pulgarAbajo = 0f
        private set
    var pulgarArriba = 0f
        private set

    var hayAviso = false

    fun configurar(ancho: Float, alto: Float, d: Float, izq: Float, sup: Float, der: Float, panelIzq: Float, panelAbajo: Float, capTitulo: Float, capCuerpo: Float, capPequena: Float) {
        this.ancho = ancho
        this.alto = alto
        densidad = d
        this.izq = izq
        this.sup = sup
        this.der = der
        this.panelIzq = panelIzq
        this.panelAbajo = panelAbajo
        capT = capTitulo
        capC = capCuerpo
        capP = capPequena
    }

    private val d: Float
        get() = densidad

    private fun uv(): Float = alto / 1080f

    private fun sx(): Float = min(alto / 1080f, ancho / 2400f)

    private fun relleno(): Float = RELLENO_DEL_TEXTO_DP * d

    private fun izquierdaDeLaLista(): Float = max(izq, 0f) + 60f * sx()

    private fun derechaDeLaLista(): Float = ancho - max(der, 0f) - 56f * sx()

    fun maximoDeTexto(s: Int): Float = when (s) {
        TITULO -> max(0f, min(2f * (panelIzq - 8f * d - ancho / 2f), ancho - 2f * (izq + 305f * sx())))
        ORDEN_TEXTO -> 0.2f * ancho
        FILTRO_TEXTO -> 0.26f * ancho - 2f * relleno()
        BORRAR -> 0.3f * ancho - 2f * relleno()
        ETIQ_APRENDIDA, ETIQ_RECORD -> 0.3f * ancho
        PIE -> derechaDeLaLista() - izquierdaDeLaLista()
        else -> 0f
    }

    private fun limpiar() {
        for (i in 0 until CANTIDAD) {
            visible[i] = false
            anchoDeTexto[i] = 0f
            x0[i] = 0f
            y0[i] = 0f
            x1[i] = 0f
            y1[i] = 0f
        }
    }

    private fun poner(s: Int, cx: Float, cy: Float, w: Float, h: Float) {
        x0[s] = cx - w / 2f
        x1[s] = cx + w / 2f
        y0[s] = cy - h / 2f
        y1[s] = cy + h / 2f
        visible[s] = true
    }

    private fun ponerRect(s: Int, a: Float, b: Float, c: Float, e: Float) {
        x0[s] = a
        y0[s] = b
        x1[s] = c
        y1[s] = e
        visible[s] = true
    }

    private fun ponerIzquierda(s: Int, izquierda: Float, cy: Float, w: Float, h: Float) = poner(s, izquierda + w / 2f, cy, w, h)

    private fun ponerDerecha(s: Int, derecha: Float, cy: Float, w: Float, h: Float) = poner(s, derecha - w / 2f, cy, w, h)

    private fun texto(s: Int, maximo: Float): Float {
        val tw = AjusteDeTexto.ancho(natural[s], maximo)
        anchoDeTexto[s] = tw
        return tw
    }

    fun lista() {
        limpiar()
        val u = uv()
        val sxx = sx()
        val relleno = relleno()
        val l = izquierdaDeLaLista()
        val r = derechaDeLaLista()

        val atrasAncho = 230f * sxx
        val atrasAlto = 124f * u
        ponerIzquierda(ATRAS, max(izq, 0f) + 75f * sxx, alto - 115f * u, atrasAncho, atrasAlto)

        val hT = capT * 1.6f
        val yTitulo = alto - 112f * u
        val maxTitulo = maximoDeTexto(TITULO)
        val tw = texto(TITULO, maxTitulo)
        var cxTitulo = 1030f * sxx
        val izqLibre = x1[ATRAS] + 8f * d
        val derLibre = panelIzq - 8f * d
        if (cxTitulo - tw / 2f < izqLibre || cxTitulo + tw / 2f > derLibre) cxTitulo = (izqLibre + derLibre) / 2f
        poner(TITULO, cxTitulo, yTitulo, tw, hT)
        val anchoSub = min(560f * sxx, max(tw, 120f * sxx))
        val hSub = max(6f * d, 20f * u)
        poner(SUBRAYADO, cxTitulo, min(alto - 192f * u, y0[TITULO] - 2f * d - hSub / 2f), anchoSub, hSub)

        val hControl = max(80f * u, capC * 1.4f + 2f * 8f * d)
        val yControl = min(alto - 275f * u, panelAbajo - 4f * d - hControl / 2f)
        val derechaDeControles = r
        val twB = texto(BORRAR, maximoDeTexto(BORRAR))
        val wBorrar = min(0.3f * ancho, max(240f * sxx, twB + 2f * relleno))
        anchoDeTexto[BORRAR] = AjusteDeTexto.ancho(natural[BORRAR], wBorrar - 2f * relleno)
        ponerDerecha(BORRAR, derechaDeControles, yControl, wBorrar, hControl)
        val twO = texto(ORDEN_TEXTO, maximoDeTexto(ORDEN_TEXTO))
        val simbolo = hControl * 0.8f
        val wOrden = max(260f * sxx, 3f * relleno + simbolo + twO)
        anchoDeTexto[ORDEN_TEXTO] = AjusteDeTexto.ancho(natural[ORDEN_TEXTO], wOrden - 3f * relleno - simbolo)
        ponerDerecha(ORDEN, x0[BORRAR] - 24f * d, yControl, wOrden, hControl)
        ponerIzquierda(ORDEN_SIMBOLO, x0[ORDEN] + relleno, yControl, simbolo, simbolo)
        val xTexto = x0[ORDEN_SIMBOLO] + simbolo + relleno
        ponerRect(ORDEN_TEXTO, xTexto, yControl - capP * 0.75f, x1[ORDEN] - relleno, yControl + capP * 0.75f)
        val libreParaElFiltro = x0[ORDEN] - 24f * d - l
        val twF = texto(FILTRO_TEXTO, min(maximoDeTexto(FILTRO_TEXTO), max(0f, libreParaElFiltro - 2f * relleno)))
        val wFiltro = min(libreParaElFiltro, max(300f * sxx, twF + 2f * relleno))
        if (wFiltro >= MINIMO_DEL_FILTRO_SX * sxx) {
            anchoDeTexto[FILTRO_TEXTO] = AjusteDeTexto.ancho(natural[FILTRO_TEXTO], wFiltro - 2f * relleno)
            ponerDerecha(FILTRO, x0[ORDEN] - 24f * d, yControl, wFiltro, hControl)
            ponerRect(FILTRO_TEXTO, x0[FILTRO] + relleno, yControl - capP * 0.75f, x1[FILTRO] - relleno, yControl + capP * 0.75f)
        } else {
            anchoDeTexto[FILTRO_TEXTO] = 0f
        }
        val izquierdaDeControles = if (visible[FILTRO]) x0[FILTRO] else x0[ORDEN]
        if (hayAviso) {
            val maximo = max(0f, izquierdaDeControles - 24f * d - l)
            val ta = AjusteDeTexto.ancho(natural[AVISO], maximo)
            anchoDeTexto[AVISO] = ta
            ponerIzquierda(AVISO, l, yControl, ta, capP * 1.5f)
        }

        val hEtiqueta = capP * 1.5f
        val yEtiqueta = min(alto - 337f * u, yControl - hControl / 2f - 4f * d - hEtiqueta / 2f)
        val ta = texto(ETIQ_APRENDIDA, maximoDeTexto(ETIQ_APRENDIDA))
        ponerIzquierda(ETIQ_APRENDIDA, l, yEtiqueta, ta, hEtiqueta)
        val tr = texto(ETIQ_RECORD, maximoDeTexto(ETIQ_RECORD))
        ponerDerecha(ETIQ_RECORD, r, yEtiqueta, tr, hEtiqueta)

        val hPie = capP * 1.5f
        val tp = texto(PIE, maximoDeTexto(PIE))
        poner(PIE, (l + r) / 2f, alto - 1042f * u, tp, hPie)
        val arriba = min(alto - 362f * u, yEtiqueta - hEtiqueta / 2f - 4f * d)
        val abajo = max(y1[PIE] + 6f * d, 0f)
        val pista = max(4f * d, 8f * sxx)
        val pistaX1 = ancho - max(der, 0f) - 12f * min(sxx, d)
        ponerRect(PISTA, pistaX1 - pista, abajo, pistaX1, max(abajo, arriba))
        ponerRect(AREA, max(l - 20f * sxx, 0f), abajo, min(r + 20f * sxx, x0[PISTA] - 2f), max(abajo, arriba))
        calcularFila(l, r)
    }

    private fun calcularFila(l: Float, r: Float) {
        val u = uv()
        val sxx = sx()
        val pad = max(12f * u, 6f * d)
        val hN = capC * 1.4f
        val hA = capP * 1.5f
        val hB = capP * 1.5f
        filaAlto = max(175f * u, 2f * pad + hN + hA + hB + 4f * d)
        val extra = (filaAlto - (2f * pad + hN + hA + hB)) / 3f
        val ancho0 = r - l
        val recW = max(260f * sxx, 0.22f * ancho0)
        val izqW = max(1f, ancho0 - recW - 30f * sxx)
        val yN = pad
        val yA = yN + hN + extra
        val yB = yA + hA + extra
        fijar(F_NOMBRE, l, yN, l + izqW, yN + hN)
        fijar(F_ARTISTA, l, yA, l + izqW, yA + hA)
        ondasAncho = min(izqW * 0.2f, max(capP * 1.6f, 36f * sxx))
        fijar(F_ONDAS, l, yA, l + ondasAncho, yA + hA)
        val barraAncho = min(0.45f * izqW, 700f * sxx)
        val altoBarra = hB * 0.6f
        val yCentroB = yB + hB / 2f
        fijar(F_BARRA, l, yCentroB - altoBarra / 2f, l + barraAncho, yCentroB + altoBarra / 2f)
        val pctAncho = min(capP * 4.5f, max(0f, izqW - barraAncho - 12f * d))
        fijar(F_PCT, l + barraAncho + 12f * d, yB, l + barraAncho + 12f * d + pctAncho, yB + hB)
        val xv = l + barraAncho + 24f * d + pctAncho
        fijar(F_VECES, min(xv, l + izqW), yB, l + izqW, yB + hB)
        fijar(F_RECORD, r - recW, yN, r, yN + hN)
        fijar(F_MODO, r - recW, yA, r, yA + hA)
    }

    private fun fijar(k: Int, a: Float, b: Float, c: Float, e: Float) {
        fx0[k] = a
        fy0[k] = b
        fx1[k] = c
        fy1[k] = e
    }

    fun arribaDeLaLista(): Float = y1[AREA]

    fun abajoDeLaLista(): Float = y0[AREA]

    fun maximoDelDesplazamiento(total: Int): Float = max(0f, total * filaAlto - (y1[AREA] - y0[AREA]))

    fun primeraFila(desplazamiento: Float): Int = max(0, (desplazamiento / filaAlto).toInt())

    fun arribaDeLaFila(fila: Int, desplazamiento: Float): Float = y1[AREA] + desplazamiento - fila * filaAlto

    fun filaEn(y: Float, desplazamiento: Float, total: Int): Int {
        if (y > y1[AREA] || y < y0[AREA]) return -1
        val i = ((desplazamiento + (y1[AREA] - y)) / filaAlto).toInt()
        return if (i < 0 || i >= total) -1 else i
    }

    fun filasVisibles(desplazamiento: Float, total: Int): Int {
        if (total <= 0) return 0
        val a = primeraFila(desplazamiento)
        var n = 0
        var i = a
        while (i < total && arribaDeLaFila(i, desplazamiento) > y0[AREA]) {
            n++
            i++
        }
        return n
    }

    fun calcularPulgar(desplazamiento: Float, total: Int) {
        val alturaPista = y1[PISTA] - y0[PISTA]
        val contenido = total * filaAlto
        val visibleAlto = y1[AREA] - y0[AREA]
        if (contenido <= visibleAlto || alturaPista <= 0f) {
            pulgarArriba = y1[PISTA]
            pulgarAbajo = y1[PISTA]
            return
        }
        val largo = max(min(alturaPista, 30f * d), alturaPista * visibleAlto / contenido)
        val maximo = contenido - visibleAlto
        val t = (desplazamiento / maximo).coerceIn(0f, 1f)
        pulgarArriba = y1[PISTA] - t * (alturaPista - largo)
        pulgarAbajo = pulgarArriba - largo
    }

    fun caja(modos: Int, confirmando: Boolean, mostrarRecapturar: Boolean, mostrarBorrar: Boolean) {
        for (i in CAJA..CANTIDAD - 1) {
            visible[i] = false
            anchoDeTexto[i] = 0f
        }
        val u = uv()
        val sxx = sx()
        val relleno = relleno()
        val cx = ancho / 2f
        val w = max(1f, min(1300f * sxx, ancho - 2f * (max(izq, der) + 16f * d)))
        val pad = max(18f * u, 8f * d)
        val gap = max(8f * u, 4f * d)
        val hN = capC * 1.4f
        val hA = capP * 1.5f
        val hBarra = capP * 1.5f
        val hR = capC * 1.4f
        val hM = capP * 1.4f
        val hBoton = max(96f * u, capC * 1.4f + 2f * 9f * d)
        val hConfirmacion = hN + hA + gap
        val disponible = alto - sup - 16f * d
        var n = max(0, min(modos, MODOS_DE_LA_CAJA))
        fun total(k: Int): Float = 2f * pad + hN + hA + gap + hBarra + gap + max(hR + k * hM, hConfirmacion) + gap + hBoton
        while (n > 0 && total(n) > disponible) n--
        lineasQueCaben = n
        val h = total(n)
        val cy = (alto - sup) / 2f
        poner(CAJA, cx, cy, w, h)
        val l = x0[CAJA] + pad
        val r = x1[CAJA] - pad
        var cursor = y1[CAJA] - pad
        val tn = AjusteDeTexto.ancho(natural[CJ_NOMBRE], r - l)
        anchoDeTexto[CJ_NOMBRE] = tn
        ponerRect(CJ_NOMBRE, cx - tn / 2f, cursor - hN, cx + tn / 2f, cursor)
        cursor -= hN
        val tar = AjusteDeTexto.ancho(natural[CJ_ARTISTA], r - l)
        anchoDeTexto[CJ_ARTISTA] = tar
        ponerRect(CJ_ARTISTA, cx - tar / 2f, cursor - hA, cx + tar / 2f, cursor)
        cursor -= hA + gap
        val pctAncho = capP * 4.5f
        ponerRect(CJ_BARRA, l, cursor - hBarra * 0.8f - hBarra * 0.1f, r - pctAncho - 12f * d, cursor - hBarra * 0.1f)
        ponerRect(CJ_PCT, r - pctAncho, cursor - hBarra, r, cursor)
        anchoDeTexto[CJ_PCT] = AjusteDeTexto.ancho(natural[CJ_PCT], pctAncho)
        cursor -= hBarra + gap
        val areaAlto = max(hR + n * hM, hConfirmacion)
        if (confirmando) {
            val centro = cursor - areaAlto / 2f
            val tp = AjusteDeTexto.ancho(natural[CJ_PREGUNTA], r - l)
            anchoDeTexto[CJ_PREGUNTA] = tp
            ponerRect(CJ_PREGUNTA, cx - tp / 2f, centro, cx + tp / 2f, centro + hN)
            val tv = AjusteDeTexto.ancho(natural[CJ_AVISO], r - l)
            anchoDeTexto[CJ_AVISO] = tv
            ponerRect(CJ_AVISO, cx - tv / 2f, centro - hA, cx + tv / 2f, centro)
        } else {
            val tr = AjusteDeTexto.ancho(natural[CJ_RECORD], r - l)
            anchoDeTexto[CJ_RECORD] = tr
            ponerRect(CJ_RECORD, l, cursor - hR, l + tr, cursor)
            for (k in 0 until n) {
                val s = CJ_MODO0 + k
                val tm = AjusteDeTexto.ancho(natural[s], r - l)
                anchoDeTexto[s] = tm
                val top = cursor - hR - k * hM
                ponerRect(s, l, top - hM, l + tm, top)
            }
        }
        cursor -= areaAlto + gap
        val maxBoton = (r - l - 2f * gap) / 3f
        var cantidad = 1
        if (mostrarRecapturar) cantidad++
        if (mostrarBorrar) cantidad++
        val anchoBoton = max(1f, min(max(260f * sxx, maxBoton), (r - l - (cantidad - 1) * gap * 2f) / cantidad))
        val totalBotones = cantidad * anchoBoton + (cantidad - 1) * gap * 2f
        var xb = cx - totalBotones / 2f
        val yb = cursor - hBoton / 2f
        if (mostrarRecapturar) {
            boton(CJ_RECAPTURAR, xb, yb, anchoBoton, hBoton, relleno)
            xb += anchoBoton + gap * 2f
        }
        if (mostrarBorrar) {
            boton(CJ_BORRAR, xb, yb, anchoBoton, hBoton, relleno)
            xb += anchoBoton + gap * 2f
        }
        boton(CJ_CERRAR, xb, yb, anchoBoton, hBoton, relleno)
    }

    private fun boton(s: Int, izquierda: Float, cy: Float, w: Float, h: Float, relleno: Float) {
        ponerIzquierda(s, izquierda, cy, w, h)
        anchoDeTexto[s] = AjusteDeTexto.ancho(natural[s], w - 2f * relleno)
    }

    companion object {
        const val ATRAS = 0
        const val TITULO = 1
        const val SUBRAYADO = 2
        const val AVISO = 3
        const val ORDEN = 4
        const val ORDEN_SIMBOLO = 5
        const val ORDEN_TEXTO = 6
        const val FILTRO = 7
        const val FILTRO_TEXTO = 8
        const val BORRAR = 9
        const val ETIQ_APRENDIDA = 10
        const val ETIQ_RECORD = 11
        const val AREA = 12
        const val PIE = 13
        const val PISTA = 14
        const val CAJA = 15
        const val CJ_NOMBRE = 16
        const val CJ_ARTISTA = 17
        const val CJ_BARRA = 18
        const val CJ_PCT = 19
        const val CJ_RECORD = 20
        const val CJ_MODO0 = 21
        const val CJ_PREGUNTA = 26
        const val CJ_AVISO = 27
        const val CJ_RECAPTURAR = 28
        const val CJ_BORRAR = 29
        const val CJ_CERRAR = 30
        const val CANTIDAD = 31
        const val MODOS_DE_LA_CAJA = 5
        const val MINIMO_DEL_FILTRO_SX = 180f
        const val PRIMERO_DE_LA_LISTA = ATRAS
        const val ULTIMO_DE_LA_LISTA = PISTA
        const val RELLENO_DEL_TEXTO_DP = 8f

        const val F_NOMBRE = 0
        const val F_ARTISTA = 1
        const val F_ONDAS = 2
        const val F_BARRA = 3
        const val F_PCT = 4
        const val F_VECES = 5
        const val F_RECORD = 6
        const val F_MODO = 7
        const val FILA_CANTIDAD = 8

        val PADRE = IntArray(CANTIDAD) { -1 }.also {
            it[ORDEN_SIMBOLO] = ORDEN
            it[ORDEN_TEXTO] = ORDEN
            it[FILTRO_TEXTO] = FILTRO
            for (s in CJ_NOMBRE..CJ_CERRAR) it[s] = CAJA
        }

        val RECTANGULOS = BooleanArray(CANTIDAD).also {
            it[ORDEN] = true
            it[FILTRO] = true
            it[BORRAR] = true
            it[CJ_RECAPTURAR] = true
            it[CJ_BORRAR] = true
            it[CJ_CERRAR] = true
        }
    }
}
