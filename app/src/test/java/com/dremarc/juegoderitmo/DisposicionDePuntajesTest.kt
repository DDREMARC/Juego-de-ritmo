package com.dremarc.juegoderitmo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DisposicionDePuntajesTest {
    private fun referencia(): DisposicionDePuntajes = DisposicionDePuntajes().also { it.configurar(2400f, 1080f, 2.625f, 0f, 0f) }

    private fun arriba(y: Float): Float = 1080f - y

    @Test
    fun cumpleLasProporcionesDelBoceto() {
        val l = referencia()
        val a = DisposicionDePuntajes.ATRAS
        assertEquals(200f, (l.x0[a] + l.x1[a]) / 2f, 0.6f)
        assertEquals(arriba(115f), (l.y0[a] + l.y1[a]) / 2f, 0.6f)
        val t = DisposicionDePuntajes.TITULO
        assertEquals(1030f, (l.x0[t] + l.x1[t]) / 2f, 0.6f)
        assertEquals(arriba(112f), (l.y0[t] + l.y1[t]) / 2f, 0.6f)
        val u = DisposicionDePuntajes.SUBRAYADO
        assertEquals(770f, l.x0[u], 0.6f)
        assertEquals(1290f, l.x1[u], 0.6f)
        assertEquals(arriba(190f), (l.y0[u] + l.y1[u]) / 2f, 0.6f)
    }

    @Test
    fun losSeisFiltrosEstanEnSuFila() {
        val l = referencia()
        val mitades = floatArrayOf(105f, 95f, 100f, 80f, 95f, 135f)
        var izquierda = 120f
        for (k in 0 until 6) {
            val s = DisposicionDePuntajes.FILTRO0 + k
            assertEquals(izquierda, l.x0[s], 0.6f)
            assertEquals(2f * mitades[k], l.x1[s] - l.x0[s], 0.6f)
            assertEquals(arriba(272f), (l.y0[s] + l.y1[s]) / 2f, 0.6f)
            assertEquals(100f, l.y1[s] - l.y0[s], 0.6f)
            izquierda = l.x1[s] + 24f
        }
    }

    @Test
    fun tocarUnFiltroDevuelveSuIndice() {
        val l = referencia()
        for (k in 0 until 6) {
            val s = DisposicionDePuntajes.FILTRO0 + k
            assertEquals(k, l.filtroEn((l.x0[s] + l.x1[s]) / 2f, (l.y0[s] + l.y1[s]) / 2f))
        }
        assertEquals(-1, l.filtroEn(50f, arriba(272f)))
        assertEquals(-1, l.filtroEn(600f, arriba(500f)))
        assertEquals(-1, l.filtroEn(1700f, arriba(272f)))
    }

    @Test
    fun losFiltrosNoSeSolapanNiEnPantallasAngostas() {
        for (relacion in floatArrayOf(1.5f, 1.78f, 2.0f, 2.22f, 2.4f)) for (alto in floatArrayOf(720f, 1080f, 1440f)) {
            val l = DisposicionDePuntajes()
            l.configurar(alto * relacion, alto, 2.625f, 40f, 40f)
            for (k in 0 until 5) {
                val a = DisposicionDePuntajes.FILTRO0 + k
                assertTrue(l.x1[a] < l.x0[a + 1])
            }
            for (s in 0 until DisposicionDePuntajes.CANTIDAD) {
                assertTrue("s$s r$relacion", l.x0[s] >= 40f - 0.6f && l.x1[s] <= alto * relacion - 40f + 0.6f)
                assertTrue(l.y0[s] >= -0.6f && l.y1[s] <= alto + 0.6f)
                assertTrue(l.x1[s] >= l.x0[s] && l.y1[s] >= l.y0[s])
            }
        }
    }

    @Test
    fun elBotonAtrasSeDetectaPorSuArea() {
        val l = referencia()
        assertTrue(l.atrasEn(200f, arriba(115f)))
        assertFalse(l.atrasEn(400f, arriba(115f)))
        assertFalse(l.atrasEn(200f, arriba(300f)))
    }

    @Test
    fun laListaEmpiezaEnLaPrimeraFilaYTieneElPaso() {
        val l = referencia()
        assertEquals(163f, l.filaAlto, 0.01f)
        val top = l.arribaDeLaFila(0, 0f)
        assertEquals(arriba(412f), l.yDelNombre(top), 0.6f)
        assertEquals(163f, l.arribaDeLaFila(0, 0f) - l.arribaDeLaFila(1, 0f), 0.01f)
        assertEquals(270f, l.xDelNombre(), 0.6f)
        assertEquals(165f, l.xDelNumero(), 0.6f)
        assertEquals(1650f, l.xDelPuntaje(), 0.6f)
        assertEquals(1712f, (l.x0[DisposicionDePuntajes.PISTA] + l.x1[DisposicionDePuntajes.PISTA]) / 2f, 0.6f)
        assertTrue(l.yDelDetalle(top) < l.yDelNombre(top))
        assertTrue(l.yDelDivisor(top) > top - l.filaAlto)
        assertTrue(l.yDelDivisor(top) < l.yDelDetalle(top))
    }

    @Test
    fun elDesplazamientoQuedaEnRango() {
        val l = referencia()
        assertEquals(0f, l.maximoDelDesplazamiento(3), 0f)
        val alturaVisible = l.y1[DisposicionDePuntajes.AREA] - l.y0[DisposicionDePuntajes.AREA]
        assertEquals(400 * 163f - alturaVisible, l.maximoDelDesplazamiento(400), 0.5f)
        assertEquals(0, l.primeraFila(0f))
        assertEquals(2, l.primeraFila(2.5f * 163f))
        val visibles = l.filasVisibles(0f, 400)
        assertTrue(visibles in 4..6)
        assertEquals(3, l.filasVisibles(0f, 3))
        assertEquals(0, l.filasVisibles(0f, 0))
    }

    @Test
    fun elPulgarSigueAlDesplazamiento() {
        val l = referencia()
        l.calcularPulgar(0f, 2)
        assertEquals(l.pulgarArriba, l.pulgarAbajo, 0f)
        l.calcularPulgar(0f, 400)
        assertEquals(l.y1[DisposicionDePuntajes.PISTA], l.pulgarArriba, 0.01f)
        assertTrue(l.pulgarArriba > l.pulgarAbajo)
        l.calcularPulgar(l.maximoDelDesplazamiento(400), 400)
        assertEquals(l.y0[DisposicionDePuntajes.PISTA], l.pulgarAbajo, 0.01f)
    }

    @Test
    fun laZonaDeArrastreEsLaListaYNoLaColumnaDerecha() {
        val l = referencia()
        assertTrue(l.enLaLista(600f, arriba(600f)))
        assertTrue(l.enLaLista(1715f, arriba(600f)))
        assertFalse(l.enLaLista(2050f, arriba(600f)))
        assertFalse(l.enLaLista(600f, arriba(272f)))
        assertFalse(l.enLaLista(600f, arriba(1070f)))
    }

    @Test
    fun laColumnaDeLaDerechaYElHuecoDeMirix() {
        val l = referencia()
        val m = DisposicionDePuntajes.TU_MEJOR
        assertEquals(2050f, (l.x0[m] + l.x1[m]) / 2f, 0.6f)
        assertEquals(arriba(300f), (l.y0[m] + l.y1[m]) / 2f, 0.6f)
        val v = DisposicionDePuntajes.MEJOR
        assertEquals(2050f, (l.x0[v] + l.x1[v]) / 2f, 0.6f)
        assertEquals(arriba(375f), (l.y0[v] + l.y1[v]) / 2f, 0.6f)
        assertEquals(2050f, l.mirixX, 0.6f)
        assertEquals(arriba(622f), l.mirixY, 0.6f)
        assertEquals(1.18f, l.mirixEscala, 0.001f)
        val s = DisposicionDePuntajes.SUELO
        assertEquals(1830f, l.x0[s], 0.6f)
        assertEquals(2270f, l.x1[s], 0.6f)
        assertEquals(arriba(968f), l.y0[s], 0.6f)
        assertEquals(PosesDeMirix.FELIZ_BRAZOS_ARRIBA, DisposicionDePuntajes.MIRIX_POSE)
        assertTrue(l.x0[DisposicionDePuntajes.MEJOR] > l.x1[DisposicionDePuntajes.PISTA])
    }

    @Test
    fun laEscalaSigueAlTamanoDePantalla() {
        val l = DisposicionDePuntajes()
        l.configurar(1200f, 540f, 1.5f, 0f, 0f)
        assertEquals(81.5f, l.filaAlto, 0.01f)
        assertEquals(1025f, l.mirixX, 0.6f)
        assertEquals(0.59f, l.mirixEscala, 0.001f)
    }

    @Test
    fun elAvisoVacioQuedaEnElCentroDeLaLista() {
        val l = referencia()
        val a = DisposicionDePuntajes.AVISO
        assertEquals((l.x0[DisposicionDePuntajes.AREA] + l.x1[DisposicionDePuntajes.AREA]) / 2f, (l.x0[a] + l.x1[a]) / 2f, 0.6f)
        assertTrue(l.y0[a] >= l.y0[DisposicionDePuntajes.AREA] && l.y1[a] <= l.y1[DisposicionDePuntajes.AREA])
    }

    private class Caja : LienzoDeMirix {
        var minX = Float.MAX_VALUE
        var maxX = -Float.MAX_VALUE
        var minY = Float.MAX_VALUE
        var maxY = -Float.MAX_VALUE
        var triangulos = 0

        override fun color(rgb: Int) {}

        override fun triangulo(x1: Float, y1: Float, x2: Float, y2: Float, x3: Float, y3: Float) {
            triangulos++
            for (x in floatArrayOf(x1, x2, x3)) {
                if (x < minX) minX = x
                if (x > maxX) maxX = x
            }
            for (y in floatArrayOf(y1, y2, y3)) {
                if (y < minY) minY = y
                if (y > maxY) maxY = y
            }
        }
    }

    @Test
    fun mirixFelizConLosBrazosArribaCabeEnLaColumnaDeLaDerecha() {
        for ((ancho, alto) in listOf(2400f to 1080f, 1920f to 1080f, 2160f to 1080f, 1280f to 720f, 3200f to 1440f)) {
            val l = DisposicionDePuntajes().also { it.configurar(ancho, alto, 2.625f, 0f, 0f) }
            val pose = PoseDeMirix()
            BaileDeMirix.tablas[BaileDeMirix.ELECTRO].rellenar(pose, 6.62f)
            pose.cara = DibujoDeMirix.FELIZ
            val caja = Caja()
            for (cuadro in 0 until 8) DibujoDeMirix(caja).dibujar(pose, cuadro, l.mirixX, l.mirixY, l.mirixEscala)
            val etiqueta = "${ancho}x$alto"
            assertTrue(etiqueta, caja.triangulos > 100)
            val salto = 16f * l.mirixEscala
            assertTrue("$etiqueta izq ${caja.minX} pista ${l.x1[DisposicionDePuntajes.PISTA]}", caja.minX > l.x1[DisposicionDePuntajes.PISTA])
            assertTrue("$etiqueta der ${caja.maxX}", caja.maxX <= ancho)
            assertTrue("$etiqueta cabeza ${caja.maxY + salto}", caja.maxY + salto <= l.y0[DisposicionDePuntajes.MEJOR] + 0.5f * (l.y1[DisposicionDePuntajes.MEJOR] - l.y0[DisposicionDePuntajes.MEJOR]))
            assertTrue("$etiqueta pies ${caja.minY}", caja.minY >= l.y0[DisposicionDePuntajes.SUELO] - 12f * l.mirixEscala)
        }
    }
}
