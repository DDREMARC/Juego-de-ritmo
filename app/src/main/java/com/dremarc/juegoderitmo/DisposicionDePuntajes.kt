package com.dremarc.juegoderitmo

import kotlin.math.max
import kotlin.math.min

object PosesDeMirix {
    const val FELIZ_BRAZOS_ARRIBA = 0
}

class DisposicionDePuntajes {
    var ancho = 0f
        private set
    var alto = 0f
        private set
    var densidad = 1f
        private set
    private var izq = 0f
    private var der = 0f
    private var sx = 1f
    private var uv = 1f
    private var ox = 0f

    val x0 = FloatArray(CANTIDAD)
    val y0 = FloatArray(CANTIDAD)
    val x1 = FloatArray(CANTIDAD)
    val y1 = FloatArray(CANTIDAD)

    var filaAlto = 0f
        private set
    var pulgarAbajo = 0f
        private set
    var pulgarArriba = 0f
        private set
    var mirixX = 0f
        private set
    var mirixY = 0f
        private set
    var mirixEscala = 0f
        private set
    var escalaHorizontal = 1f
        private set
    var escalaVertical = 1f
        private set

    fun configurar(ancho: Float, alto: Float, d: Float, izq: Float, der: Float) {
        this.ancho = ancho
        this.alto = alto
        densidad = d
        this.izq = max(izq, 0f)
        this.der = max(der, 0f)
        uv = alto / 1080f
        val util = max(1f, ancho - this.izq - this.der)
        sx = min(alto / 1080f, util / 2400f)
        ox = this.izq + (util - 2400f * sx) / 2f
        escalaHorizontal = sx
        escalaVertical = uv
        filaAlto = FILA_ALTO * uv
        calcular()
    }

    fun x(diseno: Float): Float = ox + diseno * sx

    fun y(diseno: Float): Float = alto - diseno * uv

    private fun poner(s: Int, cx: Float, cy: Float, w: Float, h: Float) {
        x0[s] = cx - w / 2f
        x1[s] = cx + w / 2f
        y0[s] = cy - h / 2f
        y1[s] = cy + h / 2f
    }

    private fun ponerRect(s: Int, a: Float, b: Float, c: Float, e: Float) {
        x0[s] = a
        y0[s] = b
        x1[s] = c
        y1[s] = e
    }

    private fun calcular() {
        poner(ATRAS, x(200f), y(115f), 230f * sx, 124f * uv)
        poner(TITULO, x(1030f), y(112f), 520f * sx, 130f * uv)
        poner(SUBRAYADO, x(1030f), y(190f), 520f * sx, max(6f * densidad, 20f * uv))
        var izquierda = 120f
        for (k in 0 until FILTROS) {
            val ancho2 = MITADES_DE_FILTRO[k]
            ponerRect(FILTRO0 + k, x(izquierda), y(272f + 50f), x(izquierda + 2f * ancho2), y(272f - 50f))
            izquierda += 2f * ancho2 + 24f
        }
        ponerRect(AREA, x(120f), y(1050f), x(1690f), y(362f))
        val pista = max(4f * densidad, 8f * sx)
        ponerRect(PISTA, x(1712f) - pista / 2f, y0[AREA], x(1712f) + pista / 2f, y1[AREA])
        poner(TU_MEJOR, x(2050f), y(300f), 440f * sx, 56f * uv)
        poner(MEJOR, x(2050f), y(375f), 440f * sx, 110f * uv)
        ponerRect(SUELO, x(1830f), y(968f), x(2270f), y(968f))
        mirixX = x(2050f)
        mirixY = y(622f)
        mirixEscala = 1.18f * sx
        poner(AVISO, (x0[AREA] + x1[AREA]) / 2f, (y0[AREA] + y1[AREA]) / 2f, x1[AREA] - x0[AREA], 120f * uv)
    }

    fun contiene(s: Int, x: Float, y: Float): Boolean = x >= x0[s] && x <= x1[s] && y >= y0[s] && y <= y1[s]

    fun atrasEn(x: Float, y: Float): Boolean = contiene(ATRAS, x, y)

    fun filtroEn(x: Float, y: Float): Int {
        val holgura = 8f * sx
        for (k in 0 until FILTROS) {
            val s = FILTRO0 + k
            if (x >= x0[s] - holgura && x <= x1[s] + holgura && y >= y0[s] && y <= y1[s]) return k
        }
        return -1
    }

    fun enLaLista(x: Float, y: Float): Boolean = x >= x0[AREA] && x <= x1[PISTA] + 24f * sx && y >= y0[AREA] && y <= y1[AREA]

    fun xDelNumero(): Float = x(165f)

    fun xDelNombre(): Float = x(270f)

    fun xDelPuntaje(): Float = x(1650f)

    fun anchoDelNumero(): Float = 150f * sx

    fun anchoDelTexto(): Float = 1000f * sx

    fun anchoDelPuntaje(): Float = 380f * sx

    fun yDelNombre(arriba: Float): Float = arriba - 50f * uv

    fun yDelDetalle(arriba: Float): Float = arriba - 114f * uv

    fun yDelCentro(arriba: Float): Float = arriba - 82f * uv

    fun yDelDivisor(arriba: Float): Float = arriba - 157f * uv

    fun tamano(diseno: Float): Float = diseno * uv

    fun maximoDelDesplazamiento(total: Int): Float = max(0f, total * filaAlto - (y1[AREA] - y0[AREA]))

    fun primeraFila(desplazamiento: Float): Int = max(0, (desplazamiento / filaAlto).toInt())

    fun arribaDeLaFila(fila: Int, desplazamiento: Float): Float = y1[AREA] + desplazamiento - fila * filaAlto

    fun filasVisibles(desplazamiento: Float, total: Int): Int {
        if (total <= 0) return 0
        var n = 0
        var i = primeraFila(desplazamiento)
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
        val largo = max(min(alturaPista, 30f * densidad), alturaPista * visibleAlto / contenido)
        val maximo = contenido - visibleAlto
        val t = (desplazamiento / maximo).coerceIn(0f, 1f)
        pulgarArriba = y1[PISTA] - t * (alturaPista - largo)
        pulgarAbajo = pulgarArriba - largo
    }

    companion object {
        const val ATRAS = 0
        const val TITULO = 1
        const val SUBRAYADO = 2
        const val AREA = 3
        const val PISTA = 4
        const val TU_MEJOR = 5
        const val MEJOR = 6
        const val SUELO = 7
        const val AVISO = 8
        const val FILTRO0 = 9
        const val FILTROS = 6
        const val CANTIDAD = FILTRO0 + FILTROS
        const val FILA_ALTO = 163f
        const val MIRIX_POSE = PosesDeMirix.FELIZ_BRAZOS_ARRIBA
        val MITADES_DE_FILTRO = floatArrayOf(105f, 95f, 100f, 80f, 95f, 135f)
    }
}
