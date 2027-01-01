package com.dremarc.juegoderitmo

import kotlin.math.max
import kotlin.math.min

object AjusteDeTexto {
    fun nivel(anchos: FloatArray, cantidad: Int, maximo: Float): Int {
        for (i in 0 until cantidad) if (anchos[i] <= maximo) return i
        return max(0, cantidad - 1)
    }

    fun ancho(natural: Float, maximo: Float): Float = min(natural, max(0f, maximo))

    fun cabeEnElRectangulo(anchoDelTexto: Float, anchoDeLaForma: Float, relleno: Float): Boolean =
        anchoDelTexto <= anchoDeLaForma - 2f * relleno + 0.01f
}

class DisposicionDelMenu {
    var ancho = 0f
        private set
    var alto = 0f
        private set
    var densidad = 1f
        private set
    private val d: Float
        get() = densidad
    private var izq = 0f
    private var sup = 0f
    private var der = 0f
    private var panelIzq = 0f
    private var panelAbajo = 0f
    private var capT = 0f
    private var capC = 0f
    private var capP = 0f
    private var aspecto = 0.58f

    val x0 = FloatArray(CANTIDAD)
    val y0 = FloatArray(CANTIDAD)
    val x1 = FloatArray(CANTIDAD)
    val y1 = FloatArray(CANTIDAD)
    val visible = BooleanArray(CANTIDAD)
    val natural = FloatArray(CANTIDAD)
    val anchoDeTexto = FloatArray(CANTIDAD)

    var hayInfo = false
    var hayActualizacion = false
    var hayMusica = false
    var hayAccionDeBusqueda = false
    var hayEtiquetaDeSincronia = false

    fun configurar(ancho: Float, alto: Float, d: Float, izq: Float, sup: Float, der: Float, panelIzq: Float, panelAbajo: Float, capTitulo: Float, capCuerpo: Float, capPequena: Float, aspectoDelSimbolo: Float) {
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
        aspecto = aspectoDelSimbolo
    }

    private fun vertical(): Float = alto / 1080f

    private fun horizontal(): Float = min(alto / 1080f, ancho / 2400f)

    private fun columna(): Float = max(1f, ancho - 2f * (max(izq, der) + 12f * d))

    private fun limiteDelPanel(): Float = max(1f, 2f * (panelIzq - ancho / 2f - 8f * d))

    private fun anchoDeFila(): Float = max(1f, min(ancho - 2f * (max(izq, der) + 16f * d), 780f * d))

    private fun separacionDeBotones(): Float = max(40f * horizontal(), 8f * d)

    private fun anchoDeBoton(): Float = max(1f, min(320f * horizontal(), (columna() - 2f * separacionDeBotones()) / 3f))

    fun esRectangulo(s: Int): Boolean = RECTANGULOS[s]

    fun maximoDeTexto(s: Int): Float {
        val w = anchoDeFila()
        val relleno = RELLENO_DEL_TEXTO_DP * d
        return when (s) {
            TITULO -> max(0f, columna() - 345f * horizontal() - 30f * horizontal())
            JUGAR_TEXTO -> columna()
            CANCIONES, PUNTAJES, AJUSTES -> max(0f, anchoDeBoton() - 2f * relleno)
            ACTUALIZACION -> 0.45f * ancho - 2f * relleno
            INFO -> 0.8f * ancho
            VERSION -> 0.3f * ancho
            A_TITULO -> min(columna(), limiteDelPanel())
            AVISO -> w
            else -> {
                val k = (s - PRIMERA_FILA) % TAMANO_DE_FILA
                when (k) {
                    1, 2 -> 0.55f * w
                    3 -> 0.3f * w - 2f * relleno
                    4 -> if (s == FILA_SINCRONIA + 4) 30f * d else 0.25f * w - 2f * relleno
                    5 -> 0.2f * w
                    6 -> 30f * d
                    else -> 0f
                }
            }
        }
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

    private fun ponerIzquierda(s: Int, izquierda: Float, cy: Float, w: Float, h: Float) = poner(s, izquierda + w / 2f, cy, w, h)

    private fun ponerDerecha(s: Int, derecha: Float, cy: Float, w: Float, h: Float) = poner(s, derecha - w / 2f, cy, w, h)

    private fun texto(s: Int, cx: Float, cy: Float, h: Float, maximo: Float) {
        val tw = AjusteDeTexto.ancho(natural[s], maximo)
        anchoDeTexto[s] = tw
        poner(s, cx, cy, tw, h)
    }

    private fun caja(s: Int, minimo: Float, maximo: Float): Float {
        val relleno = RELLENO_DEL_TEXTO_DP * d
        val tw = AjusteDeTexto.ancho(natural[s], max(0f, maximo - 2f * relleno))
        anchoDeTexto[s] = tw
        return min(maximo, max(minimo, tw + 2f * relleno))
    }

    private fun altoDeCaja(ke: Float): Float = capC * 1.4f + 2f * 7f * d * ke

    private fun alturaDeRectangulo(cap: Float, ke: Float): Float = cap * 1.4f + 2f * 9f * d * ke

    private val ks = FloatArray(2)

    private fun solucion(disponible: Float, t: Float, pe: Float, pg: Float) {
        val total = pe + pg
        val k = if (total <= 0f) 1f else (disponible - t) / total
        if (k >= 1f) {
            ks[0] = 1f
            ks[1] = if (pg <= 0f) 1f else ((disponible - t - pe) / pg).coerceIn(1f, 1.6f)
        } else {
            val kk = max(0.05f, k)
            ks[0] = kk
            ks[1] = kk
        }
    }

    fun principal() {
        limpiar()
        val cx = ancho / 2f
        val uv = vertical()
        val sx = horizontal()
        val col = columna()
        val relleno = RELLENO_DEL_TEXTO_DP * d

        val simboloAncho = 345f * sx
        val simboloAlto = simboloAncho * aspecto
        val hueco = 30f * sx
        val yTitulo = alto - 225f * uv
        val hPalabra = capT * 1.6f
        val topeDeLaFila = yTitulo + max(simboloAlto, hPalabra) / 2f
        var palabra = AjusteDeTexto.ancho(natural[TITULO], max(0f, col - simboloAncho - hueco))
        var grupo = simboloAncho + hueco + palabra
        var izquierda = cx - grupo / 2f
        val derechaMaxima = panelIzq - 8f * d
        if (topeDeLaFila > panelAbajo && izquierda + grupo > derechaMaxima) {
            izquierda = max(izq + 8f * d, derechaMaxima - grupo)
            if (izquierda + grupo > derechaMaxima) {
                palabra = max(0f, derechaMaxima - izquierda - simboloAncho - hueco)
                grupo = simboloAncho + hueco + palabra
            }
        }
        anchoDeTexto[TITULO] = palabra
        ponerIzquierda(SIMBOLO, izquierda, yTitulo, simboloAncho, simboloAlto)
        poner(TITULO, izquierda + simboloAncho + hueco + palabra / 2f, yTitulo, palabra, hPalabra)

        poner(SUBRAYADO, cx, alto - 345f * uv, min(1030f * sx, col), max(6f * d, 24f * uv))

        val flechasAncho = min(364f * sx, col)
        val flechasAlto = 210f * uv
        val yFlechas = alto - 515f * uv
        poner(FLECHAS, cx, yFlechas, flechasAncho, flechasAlto)
        val hJugar = capC * 1.4f
        val yJugar = alto - 690f * uv
        texto(JUGAR_TEXTO, cx, yJugar, hJugar, col)
        val aTexto = max(flechasAncho, anchoDeTexto[JUGAR_TEXTO])
        val arriba = y1[FLECHAS]
        val abajo = y0[JUGAR_TEXTO]
        poner(JUGAR, cx, (arriba + abajo) / 2f, aTexto, arriba - abajo)

        val hRect = max(112f * uv, alturaDeRectangulo(capC, 1f))
        val yRect = alto - 865f * uv
        val wR = anchoDeBoton()
        val paso = wR + separacionDeBotones()
        val centroDeBotones = cx + 6f * sx
        val anchoDelRelleno = wR - 2f * relleno
        anchoDeTexto[CANCIONES] = AjusteDeTexto.ancho(natural[CANCIONES], anchoDelRelleno)
        anchoDeTexto[PUNTAJES] = AjusteDeTexto.ancho(natural[PUNTAJES], anchoDelRelleno)
        anchoDeTexto[AJUSTES] = AjusteDeTexto.ancho(natural[AJUSTES], anchoDelRelleno)
        poner(CANCIONES, centroDeBotones - paso, yRect, wR, hRect)
        poner(PUNTAJES, centroDeBotones, yRect, wR, hRect)
        poner(AJUSTES, centroDeBotones + paso, yRect, wR, hRect)

        if (hayInfo) texto(INFO, cx, alto - 952f * uv, capP * 1.5f, 0.8f * ancho)
        val hVersion = capP * 1.5f
        val yVersion = alto - 1018f * uv
        texto(VERSION, cx, yVersion, hVersion, maximoDeTexto(VERSION))
        if (hayActualizacion) {
            val hAct = capP * 1.5f + 2f * 5f * d
            val aVersion = anchoDeTexto[VERSION]
            val libre = max(0f, (col - aVersion) / 2f - 24f * d)
            val wAct = min(libre, min(natural[ACTUALIZACION], 0.45f * ancho) + 2f * relleno)
            anchoDeTexto[ACTUALIZACION] = max(0f, wAct - 2f * relleno)
            val grupoV = aVersion + 24f * d + wAct
            val inicio = cx - grupoV / 2f
            poner(VERSION, inicio + aVersion / 2f, yVersion, aVersion, hVersion)
            ponerIzquierda(ACTUALIZACION, inicio + aVersion + 24f * d, yVersion, wAct, hAct)
        }
    }

    private fun fila(base: Int, arriba: Float, h: Float, l: Float, r: Float, px: Float, relleno: Float, w: Float, conAyuda: Boolean) {
        poner(base, (l + r) / 2f, arriba - h / 2f, w, h)
        val nombreH = capC * 1.4f
        val ayudaH = capP * 1.5f
        val derechaDeControles = if (visible[base + 3]) x0[base + 3] else r - px
        var izquierdaDeControles = derechaDeControles
        for (k in 4..6) if (visible[base + k]) izquierdaDeControles = min(izquierdaDeControles, x0[base + k])
        val maximo = max(0f, izquierdaDeControles - 12f * d - (l + px))
        val yNombre = arriba - relleno - nombreH / 2f
        val yAyuda = arriba - h + relleno + ayudaH / 2f
        val tn = AjusteDeTexto.ancho(natural[base + 1], maximo)
        anchoDeTexto[base + 1] = tn
        ponerIzquierda(base + 1, l + px, yNombre, tn, nombreH)
        if (!conAyuda) return
        val ta = AjusteDeTexto.ancho(natural[base + 2], maximo)
        anchoDeTexto[base + 2] = ta
        ponerIzquierda(base + 2, l + px, yAyuda, ta, ayudaH)
    }

    fun ajustes() {
        limpiar()
        val cx = ancho / 2f
        val w = anchoDeFila()
        val l = cx - w / 2f
        val r = cx + w / 2f
        val px = 12f * d
        val techo = alto - sup - 6f * d
        val fondo = 6f * d
        val hT = capT * 1.6f
        val hPie = capP * 1.5f
        val filas = if (hayMusica) 7 else 6
        val bajoPanel = r > panelIzq - 4f * d
        val bandaMinima = max(hT, alturaDeRectangulo(capC, 0.3f))
        val perdida = if (bajoPanel) max(0f, techo - bandaMinima - (panelAbajo - 4f * d)) else 0f
        val pe = filas * 2f * 7f * d + 2f * 9f * d
        val pg = 6f * d * (filas + 1) + 4f * d
        val tConAyudas = max(hT, capC * 1.4f) + filas * (capC * 1.4f + capP * 1.5f) - capP * 1.5f + hPie + perdida
        val apretado = techo - fondo - tConAyudas - MINIMO_DE_RELLENO * (pe + pg) < 0f
        val t = if (apretado) tConAyudas - (filas - 1) * capP * 1.5f else tConAyudas
        solucion(techo - fondo, t, pe, pg)
        val ke = ks[0]
        val kg = ks[1]

        val hVolver = min(124f * vertical(), max(alturaDeRectangulo(capC, ke), 60f * d))
        val wVolver = 230f * horizontal()
        val yBanda = techo - max(hT, hVolver) / 2f
        ponerIzquierda(A_VOLVER, max(izq, 0f) + 75f * horizontal(), yBanda, wVolver, hVolver)
        val libre = 2f * (cx - x1[A_VOLVER] - 8f * d)
        texto(A_TITULO, cx, yBanda, hT, min(min(columna(), limiteDelPanel()), max(0f, libre)))
        var cursor = techo - max(hT, hVolver)
        if (bajoPanel) cursor = min(cursor, panelAbajo - 4f * d)

        val relleno = 7f * d * ke
        val hFila = capC * 1.4f + capP * 1.5f + 2f * relleno
        val hFilaZen = capC * 1.4f + 2f * relleno
        val hCtrl = altoDeCaja(ke)
        val minimoDeCaja = 96f * d
        var base = PRIMERA_FILA
        for (n in 0 until 7) {
            val b = PRIMERA_FILA + n * TAMANO_DE_FILA
            if (n == 4 && !hayMusica) continue
            cursor -= 6f * d * kg
            val hActual = if (b == FILA_ZEN || apretado) hFilaZen else hFila
            val yc = cursor - hActual / 2f
            when (b) {
                FILA_SINCRONIA -> {
                    val wCal = caja(b + 3, minimoDeCaja, 0.25f * w)
                    ponerDerecha(b + 3, r - px, yc, wCal, hCtrl)
                    if (hayEtiquetaDeSincronia) {
                        val cuadrado = max(hCtrl, 36f * d)
                        caja(b + 4, cuadrado, cuadrado)
                        caja(b + 6, cuadrado, cuadrado)
                        ponerDerecha(b + 6, x0[b + 3] - 14f * d, yc, cuadrado, hCtrl)
                        val usado = wCal + 14f * d + 2f * cuadrado + 16f * d
                        val maximoEtiqueta = max(0f, min(0.2f * w, 0.7f * w - usado))
                        val te = AjusteDeTexto.ancho(natural[b + 5], maximoEtiqueta)
                        anchoDeTexto[b + 5] = te
                        ponerDerecha(b + 5, x0[b + 6] - 8f * d, yc, te, capP * 1.5f)
                        ponerDerecha(b + 4, x0[b + 5] - 8f * d, yc, cuadrado, hCtrl)
                    }
                }
                FILA_ACTUALIZACION -> {
                    val wBus = caja(b + 3, minimoDeCaja, 0.2f * w)
                    ponerDerecha(b + 3, r - px, yc, wBus, hCtrl)
                    if (hayAccionDeBusqueda) {
                        val wAcc = caja(b + 4, minimoDeCaja, 0.2f * w)
                        ponerDerecha(b + 4, x0[b + 3] - 10f * d, yc, wAcc, hCtrl)
                    }
                }
                else -> {
                    val wCtrl = caja(b + 3, minimoDeCaja, 0.3f * w)
                    ponerDerecha(b + 3, r - px, yc, wCtrl, hCtrl)
                }
            }
            fila(b, cursor, hActual, l, r, px, relleno, w, !apretado && b != FILA_ZEN)
            cursor -= hActual
            base = b
        }
        texto(AVISO, cx, fondo + hPie / 2f, hPie, w)
    }

    companion object {
        const val SIMBOLO = 0
        const val TITULO = 1
        const val SUBRAYADO = 2
        const val JUGAR = 3
        const val FLECHAS = 4
        const val JUGAR_TEXTO = 5
        const val CANCIONES = 6
        const val AJUSTES = 7
        const val ACTUALIZACION = 8
        const val INFO = 9
        const val VERSION = 10
        const val PUNTAJES = 11
        const val A_VOLVER = 12
        const val A_TITULO = 13
        const val TAMANO_DE_FILA = 7
        const val PRIMERA_FILA = 14
        const val FILA_MANUAL = 14
        const val FILA_SILENCIO = 21
        const val FILA_CAPTURADOR = 28
        const val FILA_SINCRONIA = 35
        const val FILA_MUSICA = 42
        const val FILA_ACTUALIZACION = 49
        const val FILA_ZEN = 56
        const val AVISO = 63
        const val CANTIDAD = 64
        const val PRIMERO_DE_PRINCIPAL = SIMBOLO
        const val ULTIMO_DE_PRINCIPAL = PUNTAJES
        const val PRIMERO_DE_AJUSTES = A_VOLVER
        const val ULTIMO_DE_AJUSTES = AVISO
        const val RELLENO_DEL_TEXTO_DP = 8f
        private const val MINIMO_DE_RELLENO = 0.05f

        val PADRE = IntArray(CANTIDAD) { -1 }.also {
            it[FLECHAS] = JUGAR
            it[JUGAR_TEXTO] = JUGAR
            for (b in intArrayOf(FILA_MANUAL, FILA_SILENCIO, FILA_CAPTURADOR, FILA_SINCRONIA, FILA_MUSICA, FILA_ACTUALIZACION, FILA_ZEN)) for (k in 1..6) it[b + k] = b
        }

        val RECTANGULOS = BooleanArray(CANTIDAD).also {
            for (s in intArrayOf(CANCIONES, PUNTAJES, AJUSTES, ACTUALIZACION)) it[s] = true
            for (b in intArrayOf(FILA_MANUAL, FILA_SILENCIO, FILA_CAPTURADOR, FILA_MUSICA, FILA_ZEN)) it[b + 3] = true
            it[FILA_SINCRONIA + 3] = true
            it[FILA_SINCRONIA + 4] = true
            it[FILA_SINCRONIA + 6] = true
            it[FILA_ACTUALIZACION + 3] = true
            it[FILA_ACTUALIZACION + 4] = true
        }
    }
}
