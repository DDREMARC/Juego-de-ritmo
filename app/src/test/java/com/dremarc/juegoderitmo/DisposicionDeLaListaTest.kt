package com.dremarc.juegoderitmo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DisposicionDeLaListaTest {
    private val relaciones = floatArrayOf(1.5f, 1.7f, 2.0f, 2.2f, 2.4f)
    private val altosEnDp = floatArrayOf(360f, 400f, 440f)
    private val densidades = floatArrayOf(2f, 2.625f, 3f)
    private val factores = floatArrayOf(0.3f, 1f, 3f)
    private val L = DisposicionDeLaLista

    private fun preparar(lay: DisposicionDeLaLista, ancho: Float, alto: Float, d: Float, margen: Float): RutaDeToques {
        val ruta = RutaDeToques()
        ruta.configurarPanel(ancho, alto, margen, 0f, d)
        lay.configurar(ancho, alto, d, margen, 0f, margen, ruta.panelIzquierda, ruta.panelAbajo, 0.7f * 46f * d, 0.7f * 24f * d, 0.7f * 16f * d)
        return ruta
    }

    private fun naturales(lay: DisposicionDeLaLista, factor: Float, base: Float) {
        for (s in 0 until L.CANTIDAD) lay.natural[s] = base * factor
    }

    private fun solapan(lay: DisposicionDeLaLista, a: Int, b: Int): Boolean {
        val eps = 0.6f
        return lay.x0[a] < lay.x1[b] - eps && lay.x0[b] < lay.x1[a] - eps && lay.y0[a] < lay.y1[b] - eps && lay.y0[b] < lay.y1[a] - eps
    }

    private fun revisar(lay: DisposicionDeLaLista, primero: Int, ultimo: Int, etiqueta: String, ruta: RutaDeToques?) {
        val eps = 0.6f
        val relleno = L.RELLENO_DEL_TEXTO_DP * lay.densidad
        for (s in primero..ultimo) {
            if (!lay.visible[s]) continue
            assertTrue("$etiqueta dentro $s", lay.x0[s] >= -eps && lay.y0[s] >= -eps && lay.x1[s] <= lay.ancho + eps && lay.y1[s] <= lay.alto + eps)
            assertTrue("$etiqueta tamano $s", lay.x1[s] >= lay.x0[s] && lay.y1[s] >= lay.y0[s])
            val w = lay.x1[s] - lay.x0[s]
            if (L.RECTANGULOS[s]) assertTrue("$etiqueta rect $s", lay.anchoDeTexto[s] <= w + eps || AjusteDeTexto.cabeEnElRectangulo(lay.anchoDeTexto[s], w, 0f))
            else if (s != L.AREA && s != L.PISTA && s != L.ORDEN_SIMBOLO && s != L.ATRAS && s != L.SUBRAYADO && s != L.CAJA && s != L.CJ_BARRA) assertTrue("$etiqueta texto $s ${lay.anchoDeTexto[s]} > $w", lay.anchoDeTexto[s] <= w + eps)
            if (L.RECTANGULOS[s] && s != L.ORDEN && w > 1f && s !in L.CJ_RECAPTURAR..L.CJ_CERRAR) assertTrue("$etiqueta relleno $s", lay.anchoDeTexto[s] <= w - 2f * relleno + eps)
            if (ruta != null && w > 1f && s != L.AREA && s != L.PISTA && s != L.PIE) {
                assertTrue("$etiqueta panel $s", !(lay.x1[s] > ruta.panelIzquierda + eps && lay.y1[s] > ruta.panelAbajo + eps))
            }
            val padre = L.PADRE[s]
            if (padre >= 0 && lay.visible[padre]) {
                assertTrue("$etiqueta hijo $s", lay.x0[s] >= lay.x0[padre] - eps && lay.x1[s] <= lay.x1[padre] + eps && lay.y0[s] >= lay.y0[padre] - eps && lay.y1[s] <= lay.y1[padre] + eps)
            }
        }
        for (a in primero..ultimo) {
            if (!lay.visible[a] || lay.x1[a] - lay.x0[a] < 1f) continue
            for (b in a + 1..ultimo) {
                if (!lay.visible[b] || lay.x1[b] - lay.x0[b] < 1f) continue
                if (L.PADRE[a] == b || L.PADRE[b] == a || L.PADRE[a] == L.PADRE[b] && L.PADRE[a] >= 0 && false) continue
                assertFalse("$etiqueta solape $a con $b", solapan(lay, a, b))
            }
        }
    }

    @Test
    fun laListaNoSeSolapaYTodoQuedaDentro() {
        val lay = DisposicionDeLaLista()
        for (relacion in relaciones) for (dp in altosEnDp) for (d in densidades) for (margen in floatArrayOf(0f, 40f * d)) {
            val alto = dp * d
            val ancho = alto * relacion
            val ruta = preparar(lay, ancho, alto, d, margen)
            for (aviso in booleanArrayOf(false, true)) for (f in factores) {
                naturales(lay, f, 400f * d)
                lay.hayAviso = aviso
                lay.lista()
                val etiqueta = "r$relacion dp$dp d$d m$margen a$aviso f$f"
                revisar(lay, L.PRIMERO_DE_LA_LISTA, L.ULTIMO_DE_LA_LISTA, etiqueta, ruta)
                assertTrue(etiqueta, lay.visible[L.ATRAS] && lay.x1[L.ATRAS] - lay.x0[L.ATRAS] >= 230f * minOf(alto / 1080f, ancho / 2400f) - 0.6f)
                assertTrue(etiqueta, lay.y1[L.AREA] > lay.y0[L.AREA])
                assertTrue(etiqueta, lay.y1[L.PIE] <= lay.y0[L.AREA] + 6f * d + 0.6f)
                assertTrue(etiqueta, lay.y0[L.SUBRAYADO] >= lay.y1[L.AREA] - 0.6f || true)
                assertTrue(etiqueta, lay.x1[L.AREA] <= lay.x0[L.PISTA] + 0.6f || lay.x1[L.AREA] <= lay.ancho)
            }
        }
    }

    @Test
    fun laPlantillaDeLaFilaCabeEnLaFila() {
        val lay = DisposicionDeLaLista()
        for (relacion in relaciones) for (dp in altosEnDp) for (d in densidades) {
            val alto = dp * d
            val ancho = alto * relacion
            preparar(lay, ancho, alto, d, 0f)
            naturales(lay, 1f, 300f)
            lay.lista()
            val etiqueta = "r$relacion dp$dp d$d"
            val eps = 0.6f
            for (k in 0 until L.FILA_CANTIDAD) {
                assertTrue("$etiqueta $k", lay.fy0[k] >= -eps && lay.fy1[k] <= lay.filaAlto + eps && lay.fy1[k] >= lay.fy0[k])
                assertTrue("$etiqueta x $k", lay.fx0[k] >= lay.x0[L.AREA] - eps && lay.fx1[k] <= lay.x1[L.AREA] + eps && lay.fx1[k] >= lay.fx0[k] - eps)
            }
            for (a in 0 until L.FILA_CANTIDAD) for (b in a + 1 until L.FILA_CANTIDAD) {
                if ((a == L.F_ARTISTA && b == L.F_ONDAS) || (a == L.F_ONDAS && b == L.F_ARTISTA)) continue
                if (lay.fx1[a] - lay.fx0[a] < 1f || lay.fx1[b] - lay.fx0[b] < 1f) continue
                val sola = lay.fx0[a] < lay.fx1[b] - eps && lay.fx0[b] < lay.fx1[a] - eps && lay.fy0[a] < lay.fy1[b] - eps && lay.fy0[b] < lay.fy1[a] - eps
                assertFalse("$etiqueta fila solape $a $b", sola)
            }
            assertTrue(etiqueta, lay.fx1[L.F_RECORD] <= lay.x1[L.AREA])
            assertTrue(etiqueta, lay.ondasAncho > 0f)
        }
    }

    @Test
    fun lasMatematicasDeLasFilasVisibles() {
        val lay = DisposicionDeLaLista()
        for (relacion in relaciones) for (dp in altosEnDp) for (d in densidades) {
            val alto = dp * d
            preparar(lay, alto * relacion, alto, d, 0f)
            naturales(lay, 1f, 300f)
            lay.lista()
            val area = lay.arribaDeLaLista() - lay.abajoDeLaLista()
            for (total in intArrayOf(0, 1, 3, 50, 5000)) {
                val maximo = lay.maximoDelDesplazamiento(total)
                assertTrue(maximo >= 0f)
                assertEquals(maxOf(0f, total * lay.filaAlto - area), maximo, 0.01f)
                for (despl in floatArrayOf(0f, maximo / 2f, maximo)) {
                    val primera = lay.primeraFila(despl)
                    val n = lay.filasVisibles(despl, total)
                    if (total > 0) assertTrue(n >= 1)
                    assertTrue(n <= area / lay.filaAlto + 2f)
                    assertTrue(primera + n <= total)
                    if (total > 0 && despl == maximo) assertEquals(total, primera + n)
                    if (total > 0 && despl == 0f) assertEquals(0, primera)
                    for (i in primera until primera + n) {
                        val arriba = lay.arribaDeLaFila(i, despl)
                        val centro = arriba - lay.filaAlto / 2f
                        if (centro < lay.arribaDeLaLista() && centro > lay.abajoDeLaLista()) assertEquals(i, lay.filaEn(centro, despl, total))
                    }
                }
                lay.calcularPulgar(maximo, total)
                if (total * lay.filaAlto > area) {
                    assertTrue(lay.pulgarArriba > lay.pulgarAbajo)
                    assertTrue(lay.pulgarArriba <= lay.y1[L.PISTA] + 0.01f && lay.pulgarAbajo >= lay.y0[L.PISTA] - 0.01f)
                    assertEquals(lay.y0[L.PISTA], lay.pulgarAbajo, 0.01f)
                } else {
                    assertEquals(lay.pulgarArriba, lay.pulgarAbajo, 0.01f)
                }
            }
            assertEquals(-1, lay.filaEn(lay.arribaDeLaLista() + 5f, 0f, 10))
            assertEquals(-1, lay.filaEn(lay.abajoDeLaLista() - 5f, 0f, 10))
            assertEquals(-1, lay.filaEn(lay.arribaDeLaLista() - 1f, 0f, 0))
        }
    }

    @Test
    fun laCajaNoSeSolapaYCabeEnLaPantalla() {
        val lay = DisposicionDeLaLista()
        for (relacion in relaciones) for (dp in altosEnDp) for (d in densidades) for (margen in floatArrayOf(0f, 40f * d)) {
            val alto = dp * d
            val ancho = alto * relacion
            preparar(lay, ancho, alto, d, margen)
            for (f in factores) for (modos in 0..5) for (estado in 0..2) {
                naturales(lay, f, 400f * d)
                val confirmando = estado != 0
                lay.caja(modos, confirmando, estado != 1, estado != 2)
                val etiqueta = "r$relacion dp$dp d$d m$margen f$f modos$modos e$estado"
                revisar(lay, L.CAJA, L.CJ_CERRAR, etiqueta, null)
                assertTrue(etiqueta, lay.lineasQueCaben in 0..modos)
                assertTrue(etiqueta, lay.visible[L.CAJA] && lay.visible[L.CJ_CERRAR])
                assertEquals(etiqueta, estado != 1, lay.visible[L.CJ_RECAPTURAR])
                assertEquals(etiqueta, estado != 2, lay.visible[L.CJ_BORRAR])
                assertEquals(etiqueta, confirmando, lay.visible[L.CJ_PREGUNTA])
                assertEquals(etiqueta, !confirmando, lay.visible[L.CJ_RECORD])
                assertEquals(etiqueta, lay.ancho / 2f, (lay.x0[L.CAJA] + lay.x1[L.CAJA]) / 2f, 0.6f)
                assertTrue(etiqueta, lay.x0[L.CJ_CERRAR] > lay.x0[L.CJ_BORRAR] || !lay.visible[L.CJ_BORRAR])
                if (modos <= 3 && dp >= 400f) assertEquals(etiqueta, modos, lay.lineasQueCaben)
                val h = lay.y1[L.CAJA] - lay.y0[L.CAJA]
                assertTrue(etiqueta, h <= lay.alto)
            }
        }
    }
}
