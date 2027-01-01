package com.dremarc.juegoderitmo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DisposicionDelMenuTest {
    private val relaciones = floatArrayOf(1.5f, 1.7f, 1.9f, 2.0f, 2.2f, 2.4f)
    private val altosEnDp = floatArrayOf(360f, 400f, 440f)
    private val densidades = floatArrayOf(2f, 2.625f, 3f)
    private val factores = floatArrayOf(0.3f, 1f, 2.5f)

    private fun preparar(lay: DisposicionDelMenu, ancho: Float, alto: Float, d: Float, margen: Float): RutaDeToques {
        val ruta = RutaDeToques()
        ruta.configurarPanel(ancho, alto, margen, 0f, d)
        lay.configurar(ancho, alto, d, margen, 0f, margen, ruta.panelIzquierda, ruta.panelAbajo, 0.7f * 46f * d, 0.7f * 24f * d, 0.7f * 16f * d, 224f / 384f)
        return ruta
    }

    private fun naturales(lay: DisposicionDelMenu, factor: Float) {
        for (s in 0 until DisposicionDelMenu.CANTIDAD) lay.natural[s] = factor * lay.maximoDeTexto(s)
    }

    private fun revisar(lay: DisposicionDelMenu, primero: Int, ultimo: Int, ruta: RutaDeToques, etiqueta: String) {
        val eps = 0.6f
        val relleno = DisposicionDelMenu.RELLENO_DEL_TEXTO_DP * lay.densidad
        for (s in primero..ultimo) {
            if (!lay.visible[s]) continue
            assertTrue("$etiqueta dentro $s", lay.x0[s] >= -eps && lay.y0[s] >= -eps && lay.x1[s] <= lay.ancho + eps && lay.y1[s] <= lay.alto + eps)
            assertTrue("$etiqueta tamano $s", lay.x1[s] >= lay.x0[s] && lay.y1[s] >= lay.y0[s])
            val w = lay.x1[s] - lay.x0[s]
            if (w > 1f && s != DisposicionDelMenu.SIMBOLO) {
                assertTrue("$etiqueta panel $s", !(lay.x1[s] > ruta.panelIzquierda + eps && lay.y1[s] > ruta.panelAbajo + eps))
            }
            if (lay.esRectangulo(s)) {
                assertTrue("$etiqueta rect $s ${lay.anchoDeTexto[s]} en $w", AjusteDeTexto.cabeEnElRectangulo(lay.anchoDeTexto[s], w, relleno))
            } else {
                assertTrue("$etiqueta texto $s ${lay.anchoDeTexto[s]} > $w", lay.anchoDeTexto[s] <= w + eps)
            }
            val padre = DisposicionDelMenu.PADRE[s]
            if (padre >= 0 && lay.visible[padre]) {
                assertTrue("$etiqueta hijo $s", lay.x0[s] >= lay.x0[padre] - eps && lay.x1[s] <= lay.x1[padre] + eps && lay.y0[s] >= lay.y0[padre] - eps && lay.y1[s] <= lay.y1[padre] + eps)
            }
        }
        for (a in primero..ultimo) {
            if (!lay.visible[a] || lay.x1[a] - lay.x0[a] < 1f) continue
            for (b in a + 1..ultimo) {
                if (!lay.visible[b] || lay.x1[b] - lay.x0[b] < 1f) continue
                if (DisposicionDelMenu.PADRE[a] == b || DisposicionDelMenu.PADRE[b] == a) continue
                val sola = lay.x0[a] < lay.x1[b] - eps && lay.x0[b] < lay.x1[a] - eps && lay.y0[a] < lay.y1[b] - eps && lay.y0[b] < lay.y1[a] - eps
                assertTrue("$etiqueta solape $a con $b", !sola)
            }
        }
    }

    private fun centro(lay: DisposicionDelMenu, s: Int): Float = (lay.x0[s] + lay.x1[s]) / 2f

    @Test
    fun laPantallaPrincipalNoSeSolapaYQuedaCentrada() {
        val lay = DisposicionDelMenu()
        for (relacion in relaciones) for (dp in altosEnDp) for (d in densidades) for (margen in floatArrayOf(0f, 40f * d)) {
            val alto = dp * d
            val ancho = alto * relacion
            val ruta = preparar(lay, ancho, alto, d, margen)
            for (info in booleanArrayOf(false, true)) for (act in booleanArrayOf(false, true)) for (f in factores) {
                naturales(lay, f)
                lay.hayInfo = info
                lay.hayActualizacion = act
                lay.principal()
                val etiqueta = "r$relacion dp$dp d$d m$margen i$info a$act f$f"
                revisar(lay, DisposicionDelMenu.PRIMERO_DE_PRINCIPAL, DisposicionDelMenu.ULTIMO_DE_PRINCIPAL, ruta, etiqueta)
                for (s in intArrayOf(DisposicionDelMenu.SUBRAYADO, DisposicionDelMenu.JUGAR, DisposicionDelMenu.FLECHAS, DisposicionDelMenu.JUGAR_TEXTO)) {
                    assertTrue(etiqueta, lay.visible[s])
                    assertEquals("$etiqueta centro $s", ancho / 2f, centro(lay, s), 0.6f)
                }
                val c = DisposicionDelMenu.CANCIONES
                val p = DisposicionDelMenu.PUNTAJES
                val a = DisposicionDelMenu.AJUSTES
                assertTrue(etiqueta, lay.visible[c] && lay.visible[p] && lay.visible[a])
                assertEquals(etiqueta, lay.y0[c], lay.y0[a], 0.6f)
                assertEquals(etiqueta, lay.y0[c], lay.y0[p], 0.6f)
                assertEquals(etiqueta, lay.x1[c] - lay.x0[c], lay.x1[a] - lay.x0[a], 0.6f)
                assertEquals(etiqueta, lay.x1[c] - lay.x0[c], lay.x1[p] - lay.x0[p], 0.6f)
                assertEquals(etiqueta, ancho / 2f, (lay.x0[c] + lay.x1[a]) / 2f, 6f * ancho / 2400f + 0.6f)
                assertTrue(etiqueta, lay.x1[c] < lay.x0[p] && lay.x1[p] < lay.x0[a])
                assertEquals(etiqueta, lay.x0[p] - lay.x1[c], lay.x0[a] - lay.x1[p], 0.6f)
                assertTrue(etiqueta, lay.y1[DisposicionDelMenu.JUGAR] > lay.y1[c] && lay.y0[DisposicionDelMenu.TITULO] > lay.y1[DisposicionDelMenu.JUGAR])
                assertTrue(etiqueta, lay.y0[DisposicionDelMenu.SIMBOLO] > lay.y1[DisposicionDelMenu.SUBRAYADO] - 0.6f)
                assertEquals(etiqueta, act, lay.visible[DisposicionDelMenu.ACTUALIZACION])
                assertEquals(etiqueta, info, lay.visible[DisposicionDelMenu.INFO])
                assertTrue(etiqueta, lay.y0[DisposicionDelMenu.TITULO] > lay.y1[DisposicionDelMenu.JUGAR] - 0.6f)
                assertTrue(etiqueta, lay.y0[DisposicionDelMenu.TITULO] >= lay.y0[DisposicionDelMenu.SUBRAYADO])
            }
        }
    }

    @Test
    fun laPantallaPrincipalCumpleLasProporcionesDeReferencia() {
        val lay = DisposicionDelMenu()
        val d = 2.625f
        val alto = 1080f
        val ancho = 2400f
        preparar(lay, ancho, alto, d, 0f)
        naturales(lay, 0.1f)
        lay.natural[DisposicionDelMenu.TITULO] = 700f
        lay.principal()
        assertEquals(345f, lay.x1[DisposicionDelMenu.SIMBOLO] - lay.x0[DisposicionDelMenu.SIMBOLO], 0.6f)
        assertEquals(364f, lay.x1[DisposicionDelMenu.FLECHAS] - lay.x0[DisposicionDelMenu.FLECHAS], 0.6f)
        assertEquals(210f, lay.y1[DisposicionDelMenu.FLECHAS] - lay.y0[DisposicionDelMenu.FLECHAS], 0.6f)
        for (s in intArrayOf(DisposicionDelMenu.CANCIONES, DisposicionDelMenu.PUNTAJES, DisposicionDelMenu.AJUSTES)) {
            assertEquals(320f, lay.x1[s] - lay.x0[s], 0.6f)
            assertEquals(112f, lay.y1[s] - lay.y0[s], 0.6f)
            assertEquals(1080f - 865f, (lay.y0[s] + lay.y1[s]) / 2f, 1f)
        }
        assertEquals(846f, centro(lay, DisposicionDelMenu.CANCIONES), 1f)
        assertEquals(1206f, centro(lay, DisposicionDelMenu.PUNTAJES), 1f)
        assertEquals(1566f, centro(lay, DisposicionDelMenu.AJUSTES), 1f)
    }

    @Test
    fun elBotonDePuntajesEstaEntreCancionesYAjustesYLejosDeMirix() {
        val lay = DisposicionDelMenu()
        preparar(lay, 2400f, 1080f, 2.625f, 0f)
        naturales(lay, 1f)
        lay.principal()
        val c = DisposicionDelMenu.CANCIONES
        val p = DisposicionDelMenu.PUNTAJES
        val a = DisposicionDelMenu.AJUSTES
        assertTrue(lay.x1[c] < lay.x0[p] && lay.x1[p] < lay.x0[a])
        assertTrue(lay.esRectangulo(p))
        assertTrue(lay.x0[c] > 330f + 200f)
        assertEquals(40f, lay.x0[p] - lay.x1[c], 0.6f)
        assertEquals(40f, lay.x0[a] - lay.x1[p], 0.6f)
    }

    @Test
    fun laPantallaDeAjustesNoSeSolapaYTodoQuedaDentro() {
        val lay = DisposicionDelMenu()
        for (relacion in relaciones) for (dp in altosEnDp) for (d in densidades) for (margen in floatArrayOf(0f, 40f * d)) {
            val alto = dp * d
            val ancho = alto * relacion
            val ruta = preparar(lay, ancho, alto, d, margen)
            for (musica in booleanArrayOf(false, true)) for (accion in booleanArrayOf(false, true)) for (sincro in booleanArrayOf(false, true)) for (f in factores) {
                naturales(lay, f)
                lay.hayMusica = musica
                lay.hayAccionDeBusqueda = accion
                lay.hayEtiquetaDeSincronia = sincro
                lay.ajustes()
                val etiqueta = "r$relacion dp$dp d$d m$margen mus$musica acc$accion sin$sincro f$f"
                revisar(lay, DisposicionDelMenu.PRIMERO_DE_AJUSTES, DisposicionDelMenu.ULTIMO_DE_AJUSTES, ruta, etiqueta)
                val bases = intArrayOf(DisposicionDelMenu.FILA_SILENCIO, DisposicionDelMenu.FILA_CAPTURADOR, DisposicionDelMenu.FILA_SINCRONIA, DisposicionDelMenu.FILA_ACTUALIZACION, DisposicionDelMenu.FILA_ZEN)
                for (b in bases) assertTrue("$etiqueta fila $b", lay.visible[b] && lay.visible[b + 3])
                assertEquals(etiqueta, musica, lay.visible[DisposicionDelMenu.FILA_MUSICA])
                assertEquals(etiqueta, sincro, lay.visible[DisposicionDelMenu.FILA_SINCRONIA + 4] && lay.visible[DisposicionDelMenu.FILA_SINCRONIA + 6])
                assertEquals(etiqueta, accion, lay.visible[DisposicionDelMenu.FILA_ACTUALIZACION + 4])
                assertTrue(etiqueta, lay.visible[DisposicionDelMenu.A_VOLVER] && lay.visible[DisposicionDelMenu.A_TITULO])
                for (b in bases) {
                    assertEquals(etiqueta, lay.x1[DisposicionDelMenu.FILA_SILENCIO], lay.x1[b], 0.6f)
                    assertEquals(etiqueta, lay.x1[b] - lay.x0[b + 3] > 0f, true)
                }
                assertEquals(etiqueta, lay.x1[DisposicionDelMenu.FILA_SILENCIO + 3], lay.x1[DisposicionDelMenu.FILA_CAPTURADOR + 3], 0.6f)
                assertEquals(etiqueta, lay.x1[DisposicionDelMenu.FILA_SILENCIO + 3], lay.x1[DisposicionDelMenu.FILA_ACTUALIZACION + 3], 0.6f)
                assertTrue(etiqueta, lay.y0[DisposicionDelMenu.FILA_ACTUALIZACION] >= lay.y1[DisposicionDelMenu.AVISO] - 0.6f)
                if (sincro) {
                    val b = DisposicionDelMenu.FILA_SINCRONIA
                    assertTrue(etiqueta, lay.x1[b + 4] <= lay.x0[b + 5] + 0.6f && lay.x1[b + 5] <= lay.x0[b + 6] + 0.6f && lay.x1[b + 6] <= lay.x0[b + 3] + 0.6f)
                    assertEquals(etiqueta, (lay.y0[b + 4] + lay.y1[b + 4]) / 2f, (lay.y0[b + 3] + lay.y1[b + 3]) / 2f, 0.6f)
                }
            }
        }
    }

    @Test
    fun elAjusteDeTextoNuncaDevuelveMasAnchoQueLaForma() {
        var m = 0f
        while (m < 800f) {
            var t = 0f
            while (t < 1600f) {
                val tw = AjusteDeTexto.ancho(t, m)
                assertTrue(tw <= m + 0.0001f)
                assertTrue(AjusteDeTexto.cabeEnElRectangulo(tw, m + 2f * 8f, 8f))
                t += 7f
            }
            m += 13f
        }
        assertEquals(0f, AjusteDeTexto.ancho(50f, -3f), 0f)
        assertEquals(20f, AjusteDeTexto.ancho(20f, 90f), 0f)
    }

    @Test
    fun elNivelDeFuenteEligeLaPrimeraQueCabeOLaUltima() {
        val anchos = floatArrayOf(300f, 200f, 120f)
        assertEquals(0, AjusteDeTexto.nivel(anchos, 3, 320f))
        assertEquals(1, AjusteDeTexto.nivel(anchos, 3, 250f))
        assertEquals(2, AjusteDeTexto.nivel(anchos, 3, 130f))
        assertEquals(2, AjusteDeTexto.nivel(anchos, 3, 50f))
    }
}
