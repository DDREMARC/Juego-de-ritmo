package com.dremarc.juegoderitmo

import kotlin.math.max
import kotlin.math.min

class ColumnaDeAvisos {
    var x = 0f
    var arriba = 0f
    var ancho = 0f
}

class ColocacionDeBotones {
    var volverX = 0f
    var volverY = 0f
    var cambiarX = 0f
    var cambiarY = 0f
    var fijarX = 0f
    var fijarY = 0f
    var derecha = 0f
    var arriba = 0f
    var cabe = true
}

object UbicacionDeBotones {
    const val HUECO_ENTRE_BOTONES_DP = 3f
    const val AURA_DEL_BOTON_DP = 4f
    const val HOLGURA_DE_LA_PISTA_DP = 3f
    const val BAJO_DEL_TEXTO_SUPERIOR_DP = 82f
    const val PASO_DE_BUSQUEDA_DP = 3f
    const val PENDIENTE_DE_LA_RAMPA = 0.8f
    const val SOBRE_LA_BANDA_DE_NOTAS = 0.015f
    const val RELLENO_X_DEL_BOTON_DP = 8f
    const val RELLENO_X_DEL_BOTON_FIJO_DP = 20f
    const val RELLENO_Y_DEL_BOTON_DP = 5f
    const val HUECO_DE_LA_VIDA_DP = 4f

    fun bordeIzquierdoDeLaPista(yFraccion: Float, ancho: Float): Float {
        val borde = 0.5f - RutaDeToques.ANCHO_DE_PISTA / 2f
        if (yFraccion <= RutaDeToques.BANDA_DE_NOTAS) return ancho * borde
        val h = ((yFraccion - CascadaDelPiano.PISO) / (CascadaDelPiano.CIMA - CascadaDelPiano.PISO)).coerceIn(0f, 1f)
        val trapecio = 0.5f - 0.5f * RutaDeToques.ANCHO_DE_PISTA * CascadaDelPiano.escalaDeAltura(h)
        val rampa = borde + (yFraccion - RutaDeToques.BANDA_DE_NOTAS) * PENDIENTE_DE_LA_RAMPA
        return ancho * min(trapecio, rampa)
    }

    fun yDeLaCapturaEnJuego(alto: Float, margenSuperior: Float, d: Float): Float = alto - margenSuperior - 12f * d

    fun izquierdaDeLaCapturaEnJuego(ancho: Float, margenIzquierdo: Float, d: Float): Float =
        max(ancho * 0.5f - RutaDeToques.ANCHO_DE_PISTA * ancho * 0.2f, margenIzquierdo + 150f * d)

    fun derechaDeLaCapturaEnJuego(panelIzquierda: Float, d: Float): Float = panelIzquierda - 16f * d

    const val ALTO_DE_LA_BARRA_DE_CAPTURA_DP = 8f
    const val HUECO_DE_LA_BARRA_DE_CAPTURA_DP = 5f
    const val ANCHO_DE_LA_BARRA_DE_CAPTURA = 0.18f

    fun anchoDeLaBarraDeCaptura(ancho: Float, margenIzquierdo: Float, panelIzquierda: Float, d: Float): Float {
        val centro = ancho * 0.5f
        val izquierda = izquierdaDeLaCapturaEnJuego(ancho, margenIzquierdo, d)
        val derecha = derechaDeLaCapturaEnJuego(panelIzquierda, d)
        return max(0f, min(ANCHO_DE_LA_BARRA_DE_CAPTURA * ancho, 2f * min(centro - izquierda, derecha - centro)))
    }

    fun columnaDeAvisos(c: ColumnaDeAvisos, ancho: Float, alto: Float, margenDerecho: Float, panelAbajo: Float, alturaDeLinea: Float, lineas: Int, d: Float) {
        val arriba = panelAbajo - 6f * d
        val abajo = arriba - alturaDeLinea * lineas
        val borde = bordeIzquierdoDeLaPista((abajo / alto).coerceAtLeast(RutaDeToques.BANDA_DE_NOTAS), ancho)
        val derecha = ancho - margenDerecho - 12f * d
        val izquierda = ancho - borde + HOLGURA_DE_LA_PISTA_DP * d
        c.arriba = arriba
        c.x = izquierda
        c.ancho = max(0f, derecha - izquierda)
    }

    fun colocar(
        c: ColocacionDeBotones, ancho: Float, alto: Float, margenSuperior: Float, d: Float, xMinimo: Float,
        volverRx: Float, volverRy: Float, cambiarRx: Float, cambiarRy: Float, fijarRx: Float, fijarRy: Float,
    ) {
        val hueco = HUECO_ENTRE_BOTONES_DP * d
        val aura = AURA_DEL_BOTON_DP * d
        val holgura = HOLGURA_DE_LA_PISTA_DP * d
        val vertical = GeometriaDeBotones.MARGEN_VERTICAL
        val total = 2f * (volverRy + fijarRy + cambiarRy) + 2f * hueco
        val minimo = max(alto * (RutaDeToques.BANDA_DE_NOTAS + SOBRE_LA_BANDA_DE_NOTAS), alto * Disposicion.VIDA_ABAJO) + aura + (vertical - 1f) * volverRy
        val tope = alto - margenSuperior - BAJO_DEL_TEXTO_SUPERIOR_DP * d
        val maximo = max(minimo, tope - total - (vertical - 1f) * cambiarRy - aura)
        val paso = PASO_DE_BUSQUEDA_DP * d
        var base = minimo
        var cabe = false
        while (true) {
            val yVolver = base + volverRy
            val yFijar = yVolver + volverRy + hueco + fijarRy
            val yCambiar = yFijar + fijarRy + hueco + cambiarRy
            cabe = cabeEnLaPista(ancho, alto, xMinimo, aura, holgura, yVolver, volverRy * vertical, volverRx) &&
                cabeEnLaPista(ancho, alto, xMinimo, aura, holgura, yFijar, fijarRy * vertical, fijarRx) &&
                cabeEnLaPista(ancho, alto, xMinimo, aura, holgura, yCambiar, cambiarRy * vertical, cambiarRx)
            if (cabe || base >= maximo) {
                c.volverY = yVolver
                c.fijarY = yFijar
                c.cambiarY = yCambiar
                c.arriba = yCambiar + cambiarRy * vertical + aura
                break
            }
            base = min(maximo, base + paso)
        }
        c.cabe = cabe
        c.volverX = xMinimo + aura + volverRx
        c.fijarX = xMinimo + aura + fijarRx
        c.cambiarX = xMinimo + aura + cambiarRx
        c.derecha = xMinimo + 2f * aura + 2f * max(volverRx, max(fijarRx, cambiarRx))
    }

    private fun cabeEnLaPista(ancho: Float, alto: Float, xMinimo: Float, aura: Float, holgura: Float, y: Float, ry: Float, rx: Float): Boolean {
        val abajo = (y - ry - aura) / alto
        val derecha = xMinimo + 2f * aura + 2f * rx
        return derecha + holgura <= bordeIzquierdoDeLaPista(abajo, ancho)
    }
}
