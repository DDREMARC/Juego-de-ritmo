package com.dremarc.juegoderitmo

import kotlin.math.abs
import kotlin.math.max
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UbicacionDeBotonesTest {

    private val d = 2.75f
    private val altosEnDp = floatArrayOf(360f, 392f, 411f, 440f)
    private val proporciones = floatArrayOf(1.5f, 1.6f, 1.78f, 1.9f, 2f, 2.1f, 2.2f, 2.3f, 2.4f)

    private class Rect(val izquierda: Float, val derecha: Float, val abajo: Float, val arriba: Float) {
        fun seCruza(o: Rect): Boolean = izquierda < o.derecha && o.izquierda < derecha && abajo < o.arriba && o.abajo < arriba
    }

    private fun colocar(ancho: Float, alto: Float, margenIzquierdo: Float = 0f): Pair<ColocacionDeBotones, FloatArray> {
        val cap = 0.7f * 16f * d
        val ry = cap * 0.5f + UbicacionDeBotones.RELLENO_Y_DEL_BOTON_DP * d
        val relleno = UbicacionDeBotones.RELLENO_X_DEL_BOTON_DP * d
        val volverRx = 85f * d / 2f + relleno
        val cambiarRx = 76f * d / 2f + relleno
        val fijarRx = 62f * d / 2f + UbicacionDeBotones.RELLENO_X_DEL_BOTON_FIJO_DP * d
        val derechaDeLaVida = margenIzquierdo + ancho * Disposicion.VIDA_X + max(8f * d, ancho * Disposicion.VIDA_ANCHO)
        val c = ColocacionDeBotones()
        UbicacionDeBotones.colocar(c, ancho, alto, 0f, d, derechaDeLaVida + UbicacionDeBotones.HUECO_DE_LA_VIDA_DP * d, volverRx, ry, cambiarRx, ry, fijarRx, ry)
        return Pair(c, floatArrayOf(volverRx, cambiarRx, fijarRx, ry, derechaDeLaVida))
    }

    private fun rectangulos(c: ColocacionDeBotones, m: FloatArray, aura: Float = UbicacionDeBotones.AURA_DEL_BOTON_DP * d): Array<Rect> {
        val v = GeometriaDeBotones.MARGEN_VERTICAL
        val ry = m[3] * v + aura
        return arrayOf(
            Rect(c.volverX - m[0] - aura, c.volverX + m[0] + aura, c.volverY - ry, c.volverY + ry),
            Rect(c.cambiarX - m[1] - aura, c.cambiarX + m[1] + aura, c.cambiarY - ry, c.cambiarY + ry),
            Rect(c.fijarX - m[2] - aura, c.fijarX + m[2] + aura, c.fijarY - ry, c.fijarY + ry),
        )
    }

    private fun teclas(ancho: Float, alto: Float): List<Rect> {
        val lista = ArrayList<Rect>()
        for (carriles in 3..4) for (k in 0 until carriles) {
            val ry = RutaDeToques.mediaAltoDeTecla(alto) * RutaDeToques.MARGEN_DE_TECLA
            val cx = RutaDeToques.centroDeCarril(k, ancho, carriles)
            val rx = RutaDeToques.mediaAnchoDeTecla(ancho, carriles) * RutaDeToques.MARGEN_DE_TECLA + abs(RutaDeToques.inclinacionDeTecla(cx, ancho, alto)) * ry
            val cy = RutaDeToques.yCentroDeTecla(alto)
            lista.add(Rect(cx - rx, cx + rx, cy - ry, cy + ry))
        }
        lista.add(Rect(ancho * (0.5f - RutaDeToques.ANCHO_DE_PISTA / 2f), ancho * (0.5f + RutaDeToques.ANCHO_DE_PISTA / 2f), 0f, alto * RutaDeToques.BANDA_DE_NOTAS))
        return lista
    }

    private fun notasDelCarrilIzquierdo(ancho: Float, alto: Float, carriles: Int): List<Rect> {
        val lista = ArrayList<Rect>()
        val rxTecla = RutaDeToques.mediaAnchoDeTecla(ancho, carriles)
        val ryTecla = RutaDeToques.mediaAltoDeTecla(alto)
        val cyTecla = RutaDeToques.yCentroDeTecla(alto)
        val teclaX = RutaDeToques.centroDeCarril(0, ancho, carriles)
        val carril = RutaDeToques.yDeCarril(0, carriles)
        for (i in 0..40) {
            val p = i / 40f
            val prof = 1f - p
            val h = CascadaDelPiano.altura(prof)
            val fs = CascadaDelPiano.escalaDeAltura(h)
            val fx = ancho * (0.5f + (carril - 0.5f) * RutaDeToques.ANCHO_DE_PISTA * fs)
            val fy = alto * (CascadaDelPiano.PISO + (CascadaDelPiano.CIMA - CascadaDelPiano.PISO) * h)
            val ajuste = p * p
            val x = fx + (teclaX - fx) * ajuste
            val y = fy + (cyTecla - fy) * ajuste
            val ry = max(2f * d, alto * PistaRecta.MEDIO_ALTO_NOTA / PistaRecta.ALTO * fs)
            val rx = max(2f * d, ancho * PistaRecta.MEDIO_ANCHO_NOTA / PistaRecta.ANCHO * fs) + abs(RutaDeToques.inclinacionDeTecla(teclaX, ancho, alto)) * ry
            lista.add(Rect(x - rx, x + rx, y - ry, y + ry))
        }
        return lista
    }

    @Test
    fun losBotonesCabenFueraDeLaPistaConTresYCuatroCarriles() {
        for (dp in altosEnDp) for (r in proporciones) {
            val alto = dp * d
            val ancho = alto * r
            val (c, m) = colocar(ancho, alto)
            assertTrue("cabe $dp dp x $r", c.cabe)
            val rects = rectangulos(c, m)
            val prohibidos = ArrayList<Rect>(teclas(ancho, alto))
            prohibidos.addAll(notasDelCarrilIzquierdo(ancho, alto, 3))
            prohibidos.addAll(notasDelCarrilIzquierdo(ancho, alto, 4))
            for (b in rects) for (p in prohibidos) assertFalse("cruce $dp dp x $r", b.seCruza(p))
        }
    }

    @Test
    fun losBotonesNoTapanLaVidaNiLaMusicaNiElMarcador() {
        for (dp in altosEnDp) for (r in proporciones) {
            val alto = dp * d
            val ancho = alto * r
            val (c, m) = colocar(ancho, alto)
            val ruta = RutaDeToques()
            ruta.configurarPanel(ancho, alto, 0f, 0f, d)
            val panel = Rect(ruta.panelIzquierda, ancho, ruta.panelAbajo, alto)
            val vida = Rect(0f, m[4], alto * Disposicion.VIDA_ABAJO - 24f * d, alto * (Disposicion.VIDA_ABAJO + Disposicion.VIDA_ALTO))
            val etiquetaDeVida = Rect(0f, m[4] + 24f * d, alto * Disposicion.VIDA_ABAJO - 24f * d, alto * Disposicion.VIDA_ABAJO)
            val marcador = Rect(0f, ancho * 0.5f, alto - 78f * d, alto)
            for (b in rectangulos(c, m)) {
                assertFalse(b.seCruza(panel))
                assertFalse(b.seCruza(vida))
                assertFalse(b.seCruza(etiquetaDeVida))
                assertFalse(b.seCruza(marcador))
                assertTrue(b.abajo >= alto * RutaDeToques.BANDA_DE_NOTAS)
            }
        }
    }

    @Test
    fun losBotonesNoSeCruzanEntreSi() {
        for (r in proporciones) {
            val alto = 360f * d
            val (c, m) = colocar(alto * r, alto)
            val rects = rectangulos(c, m, 0f)
            for (i in rects.indices) for (j in i + 1 until rects.size) assertFalse(rects[i].seCruza(rects[j]))
        }
    }

    @Test
    fun elBordeDeLaPistaNuncaBajaAlSubir() {
        var anterior = 0f
        for (i in 0..100) {
            val borde = UbicacionDeBotones.bordeIzquierdoDeLaPista(i / 100f, 1000f)
            assertTrue(borde >= anterior - 0.001f)
            anterior = borde
        }
        assertEquals(1000f * (0.5f - PistaRecta.MITAD_DE_LA_PISTA), UbicacionDeBotones.bordeIzquierdoDeLaPista(0.1f, 1000f), 0.001f)
    }

    @Test
    fun laLineaDeCapturaQuedaFueraDeLasTeclasYDelPanel() {
        for (dp in altosEnDp) for (r in proporciones) {
            val alto = dp * d
            val ancho = alto * r
            val ruta = RutaDeToques()
            ruta.configurarPanel(ancho, alto, 0f, 0f, d)
            val cap = 0.7f * 16f * d
            val y = UbicacionDeBotones.yDeLaCapturaEnJuego(alto, 0f, d)
            val izquierda = UbicacionDeBotones.izquierdaDeLaCapturaEnJuego(ancho, 0f, d)
            val derecha = UbicacionDeBotones.derechaDeLaCapturaEnJuego(ruta.panelIzquierda, d)
            val texto = Rect(izquierda, derecha, y - cap * 1.4f, y)
            for (t in teclas(ancho, alto)) assertFalse(texto.seCruza(t))
            assertTrue(derecha <= ruta.panelIzquierda)
            assertTrue(izquierda >= 150f * d)
        }
    }

    @Test
    fun elAvisoSeApartaDeLosBotonesSoloSiSeVen() {
        assertEquals(40f, Disposicion.inicioDelAvisoSobreBotones(40f, 100f, false, 2f), 0.001f)
        assertEquals(116f, Disposicion.inicioDelAvisoSobreBotones(40f, 100f, true, 2f), 0.001f)
        assertEquals(140f, Disposicion.inicioDelAvisoSobreBotones(140f, 100f, true, 2f), 0.001f)
    }

    @Test
    fun laColumnaDeAvisosQuedaFueraDeLasTeclasLasNotasYElPanel() {
        for (dp in altosEnDp) for (r in proporciones) {
            val alto = dp * d
            val ancho = alto * r
            val ruta = RutaDeToques()
            ruta.configurarPanel(ancho, alto, 0f, 0f, d)
            val linea = 0.9f * 16f * d
            val col = ColumnaDeAvisos()
            UbicacionDeBotones.columnaDeAvisos(col, ancho, alto, 0f, ruta.panelAbajo, linea, 5, d)
            assertTrue("ancho $dp x $r", col.ancho >= 60f * d)
            val caja = Rect(col.x, col.x + col.ancho, col.arriba - linea * 5, col.arriba)
            val prohibidos = ArrayList<Rect>(teclas(ancho, alto))
            for (carriles in 3..4) prohibidos.addAll(notasDelCarrilDerecho(ancho, alto, carriles))
            for (p in prohibidos) assertFalse("cruce $dp x $r", caja.seCruza(p))
            assertFalse(caja.seCruza(Rect(ruta.panelIzquierda, ancho, ruta.panelAbajo, alto)))
        }
    }

    private fun notasDelCarrilDerecho(ancho: Float, alto: Float, carriles: Int): List<Rect> {
        val lista = ArrayList<Rect>()
        val rxTecla = RutaDeToques.mediaAnchoDeTecla(ancho, carriles)
        val ryTecla = RutaDeToques.mediaAltoDeTecla(alto)
        val cyTecla = RutaDeToques.yCentroDeTecla(alto)
        val u = carriles - 1
        val teclaX = RutaDeToques.centroDeCarril(u, ancho, carriles)
        val carril = RutaDeToques.yDeCarril(u, carriles)
        for (i in 0..40) {
            val p = i / 40f
            val h = CascadaDelPiano.altura(1f - p)
            val fs = CascadaDelPiano.escalaDeAltura(h)
            val fx = ancho * (0.5f + (carril - 0.5f) * RutaDeToques.ANCHO_DE_PISTA * fs)
            val fy = alto * (CascadaDelPiano.PISO + (CascadaDelPiano.CIMA - CascadaDelPiano.PISO) * h)
            val x = fx + (teclaX - fx) * p * p
            val y = fy + (cyTecla - fy) * p * p
            val ry = max(2f * d, alto * PistaRecta.MEDIO_ALTO_NOTA / PistaRecta.ALTO * fs)
            val rx = max(2f * d, ancho * PistaRecta.MEDIO_ANCHO_NOTA / PistaRecta.ANCHO * fs) + abs(RutaDeToques.inclinacionDeTecla(teclaX, ancho, alto)) * ry
            lista.add(Rect(x - rx, x + rx, y - ry, y + ry))
        }
        return lista
    }
}
