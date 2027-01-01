package com.dremarc.juegoderitmo

import kotlin.math.max
import kotlin.math.min

class SelectorDeModo(inicial: Int = AL_AZAR) {
    var indice = valido(inicial)
        private set

    val nombre: String get() = NOMBRES[indice]

    val modoElegido: Int get() = if (indice == AL_AZAR) Partida.SIN_ELECCION else indice - 1

    fun siguiente() {
        indice = (indice + 1) % OPCIONES
    }

    fun anterior() {
        indice = (indice + OPCIONES - 1) % OPCIONES
    }

    fun ir(nuevo: Int) {
        indice = valido(nuevo)
    }

    companion object {
        const val AL_AZAR = 0
        const val OPCIONES = ColaDeModos.TOTAL + 1
        const val CLAVE = "modo_elegido"
        const val ETIQUETA = "Modo"
        val NOMBRES = Array(OPCIONES) { if (it == AL_AZAR) "Al azar" else TextosDeLaLista.MODOS[it - 1] }

        fun valido(i: Int): Int = if (i in 0 until OPCIONES) i else AL_AZAR
    }
}

class DisposicionDelSelector {
    val x0 = FloatArray(CANTIDAD)
    val y0 = FloatArray(CANTIDAD)
    val x1 = FloatArray(CANTIDAD)
    val y1 = FloatArray(CANTIDAD)

    var visible = false
        private set
    var factor = 1f
        private set
    var escalaHorizontal = 1f
        private set

    private var ox = 0f
    private var sx = 1f
    private var uv = 1f
    private var ancla = 0f
    private var alto = 0f

    fun configurar(ancho: Float, alto: Float, d: Float, izq: Float, der: Float, panelIzq: Float, panelAbajo: Float) {
        this.alto = alto
        uv = alto / 1080f
        val i = max(izq, 0f)
        val util = max(1f, ancho - i - max(der, 0f))
        sx = min(alto / 1080f, util / 2400f)
        escalaHorizontal = sx
        ox = i + (util - 2400f * sx) / 2f
        val derecha = ox + LIMITE_DERECHO * sx
        val abajo = alto - BASE * uv
        val arriba = alto - TOPE * uv
        factor = 1f
        if (derecha > panelIzq) {
            val limite = panelAbajo - 8f * d
            factor = min(1f, (limite - abajo) / max(1f, arriba - abajo))
        }
        visible = factor >= FACTOR_MINIMO
        ancla = abajo
        if (!visible) {
            for (s in 0 until CANTIDAD) {
                x0[s] = 0f
                x1[s] = 0f
                y0[s] = 0f
                y1[s] = 0f
            }
            return
        }
        centro(ETIQUETA, 2010f, 350f, 440f, 56f)
        centro(ICONO, 2010f, 540f, 300f, 300f)
        rectangulo(FLECHA_IZQ, 1740f, 440f, 1850f, 640f)
        rectangulo(FLECHA_DER, 2170f, 440f, 2280f, 640f)
        centro(NOMBRE, 2010f, 725f, 440f, 92f)
        for (k in 0 until PUNTOS) centro(PUNTO0 + k, 1900f + 44f * k, 815f, 22f, 22f)
    }

    private fun xd(x: Float): Float = ox + (2010f + (x - 2010f) * factor) * sx

    private fun yd(y: Float): Float = ancla + (BASE - y) * uv * factor

    private fun rectangulo(s: Int, a: Float, b: Float, c: Float, e: Float) {
        x0[s] = xd(a)
        x1[s] = xd(c)
        y0[s] = yd(e)
        y1[s] = yd(b)
    }

    private fun centro(s: Int, cx: Float, cy: Float, w: Float, h: Float) = rectangulo(s, cx - w / 2f, cy - h / 2f, cx + w / 2f, cy + h / 2f)

    fun centroX(s: Int): Float = (x0[s] + x1[s]) / 2f

    fun centroY(s: Int): Float = (y0[s] + y1[s]) / 2f

    fun tamano(diseno: Float): Float = diseno * uv * factor

    fun flechaEn(x: Float, y: Float): Int {
        if (!visible) return 0
        if (x >= x0[FLECHA_IZQ] && x <= x1[FLECHA_IZQ] && y >= y0[FLECHA_IZQ] && y <= y1[FLECHA_IZQ]) return -1
        if (x >= x0[FLECHA_DER] && x <= x1[FLECHA_DER] && y >= y0[FLECHA_DER] && y <= y1[FLECHA_DER]) return 1
        return 0
    }

    companion object {
        const val ETIQUETA = 0
        const val ICONO = 1
        const val FLECHA_IZQ = 2
        const val FLECHA_DER = 3
        const val NOMBRE = 4
        const val PUNTO0 = 5
        const val PUNTOS = SelectorDeModo.OPCIONES
        const val CANTIDAD = PUNTO0 + PUNTOS
        const val FACTOR_MINIMO = 0.55f
        private const val BASE = 826f
        private const val TOPE = 322f
        private const val LIMITE_DERECHO = 2280f
    }
}
