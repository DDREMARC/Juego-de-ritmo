package com.dremarc.juegoderitmo

import kotlin.math.max
import kotlin.math.min

interface MedidorDeTexto {
    fun ancho(texto: String, nivel: Int): Float
}

class DisposicionDelManual {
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
    private var lineaP = 0f
    private var listo = false
    private var indicePreparado = -1
    private var totalPreparado = -1
    private var contadorPreparado = ""

    val x0 = FloatArray(CANTIDAD)
    val y0 = FloatArray(CANTIDAD)
    val x1 = FloatArray(CANTIDAD)
    val y1 = FloatArray(CANTIDAD)
    val visible = BooleanArray(CANTIDAD)
    val anchoDeTexto = FloatArray(CANTIDAD)
    val nivelDeTexto = IntArray(CANTIDAD)
    val textos = Array(ContenidoDelManual.PANELES_MAXIMOS) { "" }
    val lineas = IntArray(ContenidoDelManual.PANELES_MAXIMOS)

    var paneles = 0
        private set
    var total = 0
        private set
    var pasoDeLosPuntos = 0f
        private set
    var lineasDelTexto = 0
        private set
    var recortado = false
        private set

    val indiceDePagina: Int
        get() = indicePreparado

    private val palabras = ArrayList<String>()
    private val renglones = ArrayList<String>()
    private val constructor = StringBuilder()

    fun configurar(ancho: Float, alto: Float, d: Float, izq: Float, sup: Float, der: Float, panelIzq: Float, panelAbajo: Float, capTitulo: Float, capCuerpo: Float, capPequena: Float, altoDeLineaPequena: Float) {
        if (ancho == this.ancho && alto == this.alto && d == densidad && izq == this.izq && sup == this.sup && der == this.der &&
            panelIzq == this.panelIzq && panelAbajo == this.panelAbajo && capTitulo == capT && capCuerpo == capC && capPequena == capP && altoDeLineaPequena == lineaP
        ) return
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
        lineaP = altoDeLineaPequena
        listo = false
    }

    fun invalidar() {
        listo = false
    }

    private fun limpiar() {
        for (i in 0 until CANTIDAD) {
            visible[i] = false
            anchoDeTexto[i] = 0f
            nivelDeTexto[i] = NIVEL_PEQUENO
            x0[i] = 0f
            y0[i] = 0f
            x1[i] = 0f
            y1[i] = 0f
        }
        for (k in 0 until ContenidoDelManual.PANELES_MAXIMOS) {
            textos[k] = ""
            lineas[k] = 0
        }
        paneles = 0
        lineasDelTexto = 0
        recortado = false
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

    private fun alturaDeNivel(nivel: Int): Float = when (nivel) {
        NIVEL_TITULO -> capT * 1.6f
        NIVEL_CUERPO -> capC * 1.4f
        else -> capP * 1.5f
    }

    fun preparar(pagina: PaginaDelManual, indice: Int, cantidadDePaginas: Int, contador: String, medidor: MedidorDeTexto) {
        if (listo && indice == indicePreparado && cantidadDePaginas == totalPreparado && contador == contadorPreparado) return
        limpiar()
        listo = true
        indicePreparado = indice
        totalPreparado = cantidadDePaginas
        contadorPreparado = contador
        total = cantidadDePaginas
        val d = densidad
        val u = alto / 1080f
        val sx = min(alto / 1080f, ancho / 2400f)
        val izquierda = max(izq, 0f)
        val derecha = max(der, 0f)
        val techo = alto - max(sup, 0f) - 6f * d
        val hAtras = 124f * u
        val hBanda = max(hAtras, alturaDeNivel(NIVEL_TITULO))
        val yBanda = techo - hBanda / 2f
        ponerIzquierda(ATRAS, izquierda + 75f * sx, yBanda, 230f * sx, hAtras)

        val limiteDerecho = min(ancho - derecha - 40f * sx, panelIzq - 8f * d)
        val hContador = alturaDeNivel(NIVEL_PEQUENO)
        val libreContador = max(0f, limiteDerecho - (x1[ATRAS] + 8f * d))
        val tc = min(medidor.ancho(contador, NIVEL_PEQUENO), libreContador)
        anchoDeTexto[CONTADOR] = tc
        ponerDerecha(CONTADOR, limiteDerecho, yBanda, tc, hContador)

        val izqLibre = x1[ATRAS] + 8f * d
        val derLibre = x0[CONTADOR] - 8f * d
        val cx = ancho / 2f
        val centrada = max(0f, 2f * min(cx - izqLibre, derLibre - cx))
        val intervalo = max(0f, derLibre - izqLibre)
        var nivel = NIVEL_TITULO
        var wT = 0f
        var centroT = cx
        for (n in NIVEL_TITULO..NIVEL_PEQUENO) {
            nivel = n
            wT = medidor.ancho(pagina.titulo, n)
            if (wT <= centrada) break
        }
        if (wT > centrada) {
            for (n in NIVEL_TITULO..NIVEL_PEQUENO) {
                nivel = n
                wT = medidor.ancho(pagina.titulo, n)
                if (wT <= intervalo) break
            }
            centroT = (izqLibre + derLibre) / 2f
            wT = min(wT, intervalo)
        }
        anchoDeTexto[TITULO] = wT
        nivelDeTexto[TITULO] = nivel
        poner(TITULO, centroT, yBanda, wT, alturaDeNivel(nivel))

        val alturaNav = max(80f * u, 40f * d)
        val yNav = 6f * d + alturaNav / 2f
        pasoDeLosPuntos = max(20f * d, 36f * sx)
        val anchoPuntos = pasoDeLosPuntos * cantidadDePaginas
        poner(PUNTOS, cx, yNav, anchoPuntos, alturaNav)
        val anchoFlecha = max(120f * u, 40f * d)
        ponerDerecha(FLECHA_IZQ, x0[PUNTOS] - 12f * d, yNav, anchoFlecha, alturaNav)
        ponerIzquierda(FLECHA_DER, x1[PUNTOS] + 12f * d, yNav, anchoFlecha, alturaNav)

        val arribaDelCuerpo = min(yBanda - hBanda / 2f - 6f * d, panelAbajo - 4f * d)
        val abajoDelCuerpo = 6f * d + alturaNav + 6f * d
        val altoDelCuerpo = max(0f, arribaDelCuerpo - abajoDelCuerpo)
        val n = min(pagina.paneles.size, ContenidoDelManual.PANELES_MAXIMOS)
        paneles = n
        val margen = max(izquierda, derecha) + max(30f * sx, 12f * d)
        val disponible = max(1f, ancho - 2f * margen)
        val hueco = max(24f * sx, 10f * d)
        val anchoPanel = max(1f, (disponible - 2f * hueco) / ContenidoDelManual.PANELES_MAXIMOS)
        val relleno = max(8f * d, 10f * u)
        val anchoInterior = max(1f, anchoPanel - 2f * relleno)

        var maximo = 0
        for (k in 0 until n) {
            val c = envolver(pagina.paneles[k].texto, anchoInterior, medidor)
            lineas[k] = c
            textos[k] = constructor.toString()
            if (c > maximo) maximo = c
        }
        lineasDelTexto = maximo
        val hTexto = maximo * lineaP
        val hNombre = alturaDeNivel(NIVEL_CUERPO)
        val maxDibujoPorAncho = anchoInterior / ASPECTO_DEL_DIBUJO
        val deseada = relleno + hNombre + relleno + maxDibujoPorAncho + relleno + hTexto + relleno
        val alturaPanel = min(altoDelCuerpo, deseada)
        val techoPanel = abajoDelCuerpo + (altoDelCuerpo + alturaPanel) / 2f
        val sueloPanel = techoPanel - alturaPanel
        val inicio = cx - (n * anchoPanel + (n - 1) * hueco) / 2f
        for (k in 0 until n) {
            val base = PRIMER_PANEL + k * SLOTS_POR_PANEL
            val xa = inicio + k * (anchoPanel + hueco)
            ponerRect(base + PANEL, xa, sueloPanel, xa + anchoPanel, techoPanel)
            val titulo = pagina.paneles[k].titulo
            var nivelN = NIVEL_CUERPO
            var wN = medidor.ancho(titulo, nivelN)
            if (wN > anchoInterior) {
                nivelN = NIVEL_PEQUENO
                wN = medidor.ancho(titulo, nivelN)
            }
            wN = min(wN, anchoInterior)
            anchoDeTexto[base + NOMBRE] = wN
            nivelDeTexto[base + NOMBRE] = nivelN
            val hN = alturaDeNivel(nivelN)
            poner(base + NOMBRE, xa + anchoPanel / 2f, techoPanel - relleno - hNombre / 2f, wN, hN)
            val textoArriba = sueloPanel + relleno + hTexto
            ponerRect(base + TEXTO, xa + relleno, sueloPanel + relleno, xa + anchoPanel - relleno, textoArriba)
            anchoDeTexto[base + TEXTO] = anchoInterior
            nivelDeTexto[base + TEXTO] = NIVEL_PEQUENO
            val dibujoArriba = techoPanel - relleno - hNombre - relleno
            val dibujoAbajo = textoArriba + relleno
            val altoLibre = max(0f, dibujoArriba - dibujoAbajo)
            val w = min(anchoInterior, altoLibre * ASPECTO_DEL_DIBUJO)
            val h = w / ASPECTO_DEL_DIBUJO
            poner(base + DIBUJO, xa + anchoPanel / 2f, (dibujoArriba + dibujoAbajo) / 2f, w, h)
        }
    }

    private fun envolver(texto: String, maximo: Float, medidor: MedidorDeTexto): Int {
        palabras.clear()
        renglones.clear()
        var inicio = 0
        for (i in 0..texto.length) {
            if (i == texto.length || texto[i] == ' ') {
                if (i > inicio) palabras.add(texto.substring(inicio, i))
                inicio = i + 1
            }
        }
        var actual = ""
        for (p in palabras) {
            val candidata = if (actual.isEmpty()) p else "$actual $p"
            if (medidor.ancho(candidata, NIVEL_PEQUENO) <= maximo) {
                actual = candidata
            } else {
                if (actual.isNotEmpty()) renglones.add(actual)
                actual = p
            }
        }
        if (actual.isNotEmpty()) renglones.add(actual)
        if (renglones.size > LINEAS_MAXIMAS) {
            while (renglones.size > LINEAS_MAXIMAS) renglones.removeAt(renglones.size - 1)
            renglones[LINEAS_MAXIMAS - 1] = renglones[LINEAS_MAXIMAS - 1] + "…"
            recortado = true
        }
        for (i in renglones.indices) {
            var r = renglones[i]
            if (medidor.ancho(r, NIVEL_PEQUENO) > maximo) {
                recortado = true
                while (r.length > 1 && medidor.ancho("$r…", NIVEL_PEQUENO) > maximo) r = r.substring(0, r.length - 1)
                r = "$r…"
                renglones[i] = r
            }
        }
        constructor.setLength(0)
        for (i in renglones.indices) {
            if (i > 0) constructor.append('\n')
            constructor.append(renglones[i])
        }
        return renglones.size
    }

    fun contiene(s: Int, x: Float, y: Float): Boolean = visible[s] && x >= x0[s] && x <= x1[s] && y >= y0[s] && y <= y1[s]

    fun puntoEn(x: Float, y: Float): Int {
        if (!contiene(PUNTOS, x, y) || pasoDeLosPuntos <= 0f || total <= 0) return -1
        return ((x - x0[PUNTOS]) / pasoDeLosPuntos).toInt().coerceIn(0, total - 1)
    }

    fun centroDelPunto(i: Int): Float = x0[PUNTOS] + pasoDeLosPuntos * (i + 0.5f)

    companion object {
        const val ATRAS = 0
        const val TITULO = 1
        const val CONTADOR = 2
        const val FLECHA_IZQ = 3
        const val FLECHA_DER = 4
        const val PUNTOS = 5
        const val PRIMER_PANEL = 6
        const val SLOTS_POR_PANEL = 4
        const val PANEL = 0
        const val NOMBRE = 1
        const val DIBUJO = 2
        const val TEXTO = 3
        const val CANTIDAD = PRIMER_PANEL + SLOTS_POR_PANEL * ContenidoDelManual.PANELES_MAXIMOS
        const val NIVEL_TITULO = 0
        const val NIVEL_CUERPO = 1
        const val NIVEL_PEQUENO = 2
        const val LINEAS_MAXIMAS = 5
        const val ASPECTO_DEL_DIBUJO = 1.3f

        fun slot(panel: Int, parte: Int): Int = PRIMER_PANEL + panel * SLOTS_POR_PANEL + parte
    }
}
