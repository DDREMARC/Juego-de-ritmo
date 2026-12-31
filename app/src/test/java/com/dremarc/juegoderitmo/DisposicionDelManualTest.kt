package com.dremarc.juegoderitmo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DisposicionDelManualTest {
    private val relaciones = floatArrayOf(1.5f, 1.7f, 2.0f, 2.2f, 2.4f)
    private val altosEnDp = floatArrayOf(360f, 400f, 440f)
    private val densidades = floatArrayOf(2f, 2.625f, 3f)
    private val L = DisposicionDelManual
    private val eps = 0.6f

    private class Falso(val d: Float, val ancho: Float = 0.5f) : MedidorDeTexto {
        override fun ancho(texto: String, nivel: Int): Float {
            val sp = when (nivel) {
                DisposicionDelManual.NIVEL_TITULO -> 46f
                DisposicionDelManual.NIVEL_CUERPO -> 24f
                else -> 16f
            }
            var m = 0f
            var linea = 0f
            for (c in texto) {
                if (c == '\n') {
                    if (linea > m) m = linea
                    linea = 0f
                } else {
                    linea += sp * d * ancho
                }
            }
            return if (linea > m) linea else m
        }
    }

    private fun preparar(lay: DisposicionDelManual, ancho: Float, alto: Float, d: Float, margen: Float): RutaDeToques {
        val ruta = RutaDeToques()
        ruta.configurarPanel(ancho, alto, margen, 0f, d)
        lay.configurar(ancho, alto, d, margen, 0f, margen, ruta.panelIzquierda, ruta.panelAbajo, 0.7f * 46f * d, 0.7f * 24f * d, 0.7f * 16f * d, 0.7f * 16f * d * 1.7f)
        return ruta
    }

    private fun solapan(lay: DisposicionDelManual, a: Int, b: Int): Boolean =
        lay.x0[a] < lay.x1[b] - eps && lay.x0[b] < lay.x1[a] - eps && lay.y0[a] < lay.y1[b] - eps && lay.y0[b] < lay.y1[a] - eps

    private fun cadaCaso(bloque: (DisposicionDelManual, RutaDeToques, Float, Float, Float, Float, PaginaDelManual, Int, String) -> Unit) {
        val lay = DisposicionDelManual()
        for (relacion in relaciones) for (dp in altosEnDp) for (d in densidades) for (margen in floatArrayOf(0f, 40f * d)) {
            val alto = dp * d
            val ancho = alto * relacion
            val ruta = preparar(lay, ancho, alto, d, margen)
            for ((i, p) in ContenidoDelManual.paginas.withIndex()) {
                lay.preparar(p, i, ContenidoDelManual.paginas.size, "${i + 1} de ${ContenidoDelManual.paginas.size}", Falso(d))
                bloque(lay, ruta, ancho, alto, d, margen, p, i, "r$relacion dp$dp d$d m$margen p$i")
            }
        }
    }

    @Test
    fun hayAlMenosSieteYMenosDeTresPanelesPorPagina() {
        assertTrue(ContenidoDelManual.paginas.size >= 7)
        for (p in ContenidoDelManual.paginas) {
            assertTrue(p.paneles.size in 1..3)
            for (q in p.paneles) {
                assertTrue(q.titulo, q.titulo.isNotEmpty() && q.titulo.length <= 24)
                assertTrue(q.texto, q.texto.isNotEmpty() && q.texto.length <= 66)
            }
        }
    }

    @Test
    fun todoQuedaDentroDeLaPantallaYNadaSeSolapa() = cadaCaso { lay, ruta, ancho, alto, d, _, _, _, e ->
        val sueltos = ArrayList<Int>()
        sueltos.add(L.ATRAS)
        sueltos.add(L.TITULO)
        sueltos.add(L.CONTADOR)
        sueltos.add(L.FLECHA_IZQ)
        sueltos.add(L.FLECHA_DER)
        sueltos.add(L.PUNTOS)
        for (k in 0 until lay.paneles) sueltos.add(L.slot(k, L.PANEL))
        for (s in 0 until L.CANTIDAD) {
            if (!lay.visible[s]) continue
            assertTrue("$e dentro $s", lay.x0[s] >= -eps && lay.y0[s] >= -eps && lay.x1[s] <= ancho + eps && lay.y1[s] <= alto + eps)
            assertTrue("$e tamano $s", lay.x1[s] >= lay.x0[s] && lay.y1[s] >= lay.y0[s])
            assertFalse("$e bajo el panel de musica $s", lay.x1[s] > ruta.panelIzquierda + eps && lay.y1[s] > ruta.panelAbajo + eps && lay.x1[s] - lay.x0[s] > 1f)
        }
        for (a in sueltos.indices) for (b in a + 1 until sueltos.size) {
            assertFalse("$e solape ${sueltos[a]} con ${sueltos[b]}", solapan(lay, sueltos[a], sueltos[b]))
        }
    }

    @Test
    fun losTextosYLosDibujosQuedanDentroDeSuPanel() = cadaCaso { lay, _, _, _, d, _, p, _, e ->
        val medidor = Falso(d)
        assertEquals(e, p.paneles.size, lay.paneles)
        assertFalse("$e recortado", lay.recortado)
        for (k in 0 until lay.paneles) {
            val panel = L.slot(k, L.PANEL)
            for (parte in intArrayOf(L.NOMBRE, L.DIBUJO, L.TEXTO)) {
                val s = L.slot(k, parte)
                assertTrue("$e visible $k $parte", lay.visible[s])
                assertTrue("$e hijo $k $parte", lay.x0[s] >= lay.x0[panel] - eps && lay.x1[s] <= lay.x1[panel] + eps && lay.y0[s] >= lay.y0[panel] - eps && lay.y1[s] <= lay.y1[panel] + eps)
            }
            val nombre = L.slot(k, L.NOMBRE)
            assertTrue("$e ancho de nombre", lay.anchoDeTexto[nombre] <= lay.x1[nombre] - lay.x0[nombre] + eps)
            val texto = L.slot(k, L.TEXTO)
            val anchoDeCaja = lay.x1[texto] - lay.x0[texto]
            val renglones = lay.textos[k].split('\n')
            assertEquals("$e lineas", renglones.size, lay.lineas[k])
            assertTrue("$e maximo de lineas", renglones.size <= L.LINEAS_MAXIMAS)
            for (r in renglones) assertTrue("$e renglon '$r'", medidor.ancho(r, L.NIVEL_PEQUENO) <= anchoDeCaja + eps)
            assertTrue("$e alto del texto", renglones.size * 0.7f * 16f * d * 1.7f <= lay.y1[texto] - lay.y0[texto] + eps)
            val dib = L.slot(k, L.DIBUJO)
            val w = lay.x1[dib] - lay.x0[dib]
            val h = lay.y1[dib] - lay.y0[dib]
            assertEquals("$e aspecto", L.ASPECTO_DEL_DIBUJO, w / h, 0.01f)
            assertTrue("$e dibujo pequeno ${w / d}x${h / d}", h >= 70f * d && w >= 90f * d)
            assertTrue("$e dibujo sobre el texto", lay.y0[dib] >= lay.y1[texto] - eps)
            assertTrue("$e dibujo bajo el nombre", lay.y1[dib] <= lay.y0[nombre] + eps)
            assertTrue("$e nombre ${lay.anchoDeTexto[nombre]}", lay.anchoDeTexto[nombre] > 0f)
        }
    }

    @Test
    fun laFlechaDeAtrasTieneAreaSuficienteYLaCabeceraCabe() = cadaCaso { lay, _, ancho, alto, d, _, _, _, e ->
        val sx = minOf(alto / 1080f, ancho / 2400f)
        assertTrue("$e atras ancho", lay.x1[L.ATRAS] - lay.x0[L.ATRAS] >= 230f * sx - eps)
        assertTrue("$e atras alto", lay.y1[L.ATRAS] - lay.y0[L.ATRAS] >= 124f * alto / 1080f - eps)
        assertTrue("$e titulo", lay.visible[L.TITULO] && lay.anchoDeTexto[L.TITULO] > 0f)
        assertTrue("$e titulo tras atras", lay.x0[L.TITULO] >= lay.x1[L.ATRAS] - eps)
        assertTrue("$e contador", lay.visible[L.CONTADOR] && lay.anchoDeTexto[L.CONTADOR] > 0f)
        assertTrue("$e contador a la derecha del titulo", lay.x0[L.CONTADOR] >= lay.x1[L.TITULO] - eps)
        assertTrue("$e flecha izquierda", lay.x1[L.FLECHA_IZQ] - lay.x0[L.FLECHA_IZQ] >= 40f * d - eps && lay.y1[L.FLECHA_IZQ] - lay.y0[L.FLECHA_IZQ] >= 40f * d - eps)
        assertTrue("$e flecha derecha", lay.x1[L.FLECHA_DER] - lay.x0[L.FLECHA_DER] >= 40f * d - eps)
    }

    @Test
    fun elTituloVaCentradoSiCabe() = cadaCaso { lay, _, ancho, alto, _, _, _, i, e ->
        if (i == 0 && ancho / alto >= 2f) assertEquals("$e centrado", ancho / 2f, (lay.x0[L.TITULO] + lay.x1[L.TITULO]) / 2f, 1f)
    }

    @Test
    fun losPuntosSonUnoPorPaginaYSeEncuentran() {
        val lay = DisposicionDelManual()
        val d = 2.625f
        preparar(lay, 2400f, 1080f, d, 0f)
        lay.preparar(ContenidoDelManual.paginas[0], 0, ContenidoDelManual.paginas.size, "1 de ${ContenidoDelManual.paginas.size}", Falso(d))
        assertEquals(ContenidoDelManual.paginas.size, lay.total)
        val y = (lay.y0[L.PUNTOS] + lay.y1[L.PUNTOS]) / 2f
        for (i in 0 until lay.total) {
            assertEquals(i, lay.puntoEn(lay.centroDelPunto(i), y))
            assertTrue(lay.centroDelPunto(i) in lay.x0[L.PUNTOS]..lay.x1[L.PUNTOS])
        }
        assertEquals(-1, lay.puntoEn(lay.x0[L.PUNTOS] - 5f, y))
        assertEquals(-1, lay.puntoEn(lay.x1[L.PUNTOS] + 5f, y))
        assertEquals(-1, lay.puntoEn(lay.centroDelPunto(0), y + 1000f))
        assertTrue(lay.contiene(L.ATRAS, (lay.x0[L.ATRAS] + lay.x1[L.ATRAS]) / 2f, (lay.y0[L.ATRAS] + lay.y1[L.ATRAS]) / 2f))
        assertFalse(lay.contiene(L.ATRAS, lay.x1[L.ATRAS] + 3f, (lay.y0[L.ATRAS] + lay.y1[L.ATRAS]) / 2f))
    }

    @Test
    fun unTextoLargoSeRecortaConPuntosSuspensivosYNoSeSale() {
        val lay = DisposicionDelManual()
        val d = 2.625f
        preparar(lay, 1500f, 1000f, d, 0f)
        val largo = "palabra ".repeat(80).trim()
        val p = PaginaDelManual("Un titulo larguisimo que no cabe en la cabecera de ninguna manera posible", arrayOf(PanelDelManual("Un titulo de panel demasiado largo para caber", largo, Pictograma.COPA)))
        lay.preparar(p, 0, 3, "1 de 3", Falso(d))
        assertTrue(lay.recortado)
        assertTrue(lay.lineas[0] <= L.LINEAS_MAXIMAS)
        assertTrue(lay.textos[0].endsWith("…"))
        val texto = L.slot(0, L.TEXTO)
        for (r in lay.textos[0].split('\n')) assertTrue(Falso(d).ancho(r, L.NIVEL_PEQUENO) <= lay.x1[texto] - lay.x0[texto] + eps)
        assertTrue(lay.x1[L.TITULO] - lay.x0[L.TITULO] <= lay.x0[L.CONTADOR] - lay.x1[L.ATRAS])
        assertTrue(lay.anchoDeTexto[L.slot(0, L.NOMBRE)] <= lay.x1[L.slot(0, L.NOMBRE)] - lay.x0[L.slot(0, L.NOMBRE)] + eps)
    }

    @Test
    fun conUnSoloPanelQuedaCentrado() {
        val lay = DisposicionDelManual()
        val d = 2.625f
        preparar(lay, 2400f, 1080f, d, 0f)
        val p = PaginaDelManual("Una", arrayOf(ContenidoDelManual.paginas[0].paneles[0]))
        lay.preparar(p, 0, 1, "1 de 1", Falso(d))
        assertEquals(1, lay.paneles)
        val panel = L.slot(0, L.PANEL)
        assertEquals(1200f, (lay.x0[panel] + lay.x1[panel]) / 2f, 1f)
        assertFalse(lay.visible[L.slot(1, L.PANEL)])
    }

    @Test
    fun prepararDosVecesIgualNoCambiaNada() {
        val lay = DisposicionDelManual()
        val d = 2.625f
        preparar(lay, 2400f, 1080f, d, 0f)
        val m = Falso(d)
        lay.preparar(ContenidoDelManual.paginas[2], 2, 10, "3 de 10", m)
        val x = lay.x0[L.slot(1, L.PANEL)]
        val t = lay.textos[1]
        lay.preparar(ContenidoDelManual.paginas[2], 2, 10, "3 de 10", m)
        assertEquals(x, lay.x0[L.slot(1, L.PANEL)], 0f)
        assertTrue(t === lay.textos[1])
        assertEquals(2, lay.indiceDePagina)
    }
}
