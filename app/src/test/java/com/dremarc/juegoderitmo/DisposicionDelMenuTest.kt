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
        lay.configurar(ancho, alto, d, margen, 0f, margen, ruta.panelIzquierda, ruta.panelAbajo, 0.7f * 46f * d, 0.7f * 24f * d, 0.7f * 16f * d)
        return ruta
    }

    private fun naturales(lay: DisposicionDelMenu, factor: Float, titulo: Float) {
        for (s in 0 until DisposicionDelMenu.CANTIDAD) lay.natural[s] = factor * lay.maximoDeTexto(s)
        lay.natural[DisposicionDelMenu.TITULO] = titulo
    }

    private fun revisar(lay: DisposicionDelMenu, primero: Int, ultimo: Int, ruta: RutaDeToques, etiqueta: String) {
        val eps = 0.6f
        for (s in primero..ultimo) {
            if (!lay.visible[s]) continue
            assertTrue("$etiqueta dentro $s", lay.x0[s] >= -eps && lay.y0[s] >= -eps && lay.x1[s] <= lay.ancho + eps && lay.y1[s] <= lay.alto + eps)
            assertTrue("$etiqueta tamano $s", lay.x1[s] >= lay.x0[s] && lay.y1[s] >= lay.y0[s])
            val w = lay.x1[s] - lay.x0[s]
            val h = lay.y1[s] - lay.y0[s]
            assertTrue("$etiqueta panel $s", !(lay.x1[s] > ruta.panelIzquierda + eps && lay.y1[s] > ruta.panelAbajo + eps && w > 0f))
            if (lay.esElipse(s)) {
                assertTrue("$etiqueta elipse $s", AjusteDeTexto.cabeEnLaElipse(lay.anchoDeTexto[s], lay.capDelTexto[s], w / 2f, h / 2f))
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

    @Test
    fun laPantallaPrincipalNoSeSolapaYQuedaEnUnaColumna() {
        val lay = DisposicionDelMenu()
        for (relacion in relaciones) for (dp in altosEnDp) for (d in densidades) for (margen in floatArrayOf(0f, 40f * d)) {
            val alto = dp * d
            val ancho = alto * relacion
            val ruta = preparar(lay, ancho, alto, d, margen)
            for (viva in booleanArrayOf(false, true)) for (act in booleanArrayOf(false, true)) for (estado in booleanArrayOf(false, true)) for (f in factores) {
                naturales(lay, f, 320f * d * f)
                lay.hayLineaViva = viva
                lay.hayActualizacion = act
                lay.hayEstado = estado
                lay.principal()
                val etiqueta = "r$relacion dp$dp d$d m$margen v$viva a$act e$estado f$f"
                revisar(lay, DisposicionDelMenu.PRIMERO_DE_PRINCIPAL, DisposicionDelMenu.ULTIMO_DE_PRINCIPAL, ruta, etiqueta)
                for (s in intArrayOf(DisposicionDelMenu.TITULO, DisposicionDelMenu.JUGAR, DisposicionDelMenu.CANCIONES, DisposicionDelMenu.AJUSTES)) {
                    assertTrue(etiqueta, lay.visible[s])
                    assertEquals("$etiqueta centro $s", ancho / 2f, (lay.x0[s] + lay.x1[s]) / 2f, 0.6f)
                }
                if (act) assertEquals(ancho / 2f, (lay.x0[DisposicionDelMenu.ACTUALIZACION] + lay.x1[DisposicionDelMenu.ACTUALIZACION]) / 2f, 0.6f)
                assertTrue(etiqueta, !act == !lay.visible[DisposicionDelMenu.ACTUALIZACION])
                assertEquals(etiqueta, lay.x1[DisposicionDelMenu.CANCIONES] - lay.x0[DisposicionDelMenu.CANCIONES], lay.x1[DisposicionDelMenu.AJUSTES] - lay.x0[DisposicionDelMenu.AJUSTES], 0.6f)
                assertTrue(etiqueta, lay.y1[DisposicionDelMenu.JUGAR] > lay.y1[DisposicionDelMenu.CANCIONES] && lay.y1[DisposicionDelMenu.CANCIONES] > lay.y1[DisposicionDelMenu.AJUSTES])
                val h1 = lay.y0[DisposicionDelMenu.CANCIONES] - lay.y1[DisposicionDelMenu.AJUSTES]
                val h0 = lay.y0[DisposicionDelMenu.JUGAR] - lay.y1[DisposicionDelMenu.CANCIONES]
                assertTrue("$etiqueta huecos $h0 $h1", h0 > 0f && h1 > 0f)
            }
        }
    }

    @Test
    fun laPantallaDeAjustesNoSeSolapaYTodoQuedaDentro() {
        val lay = DisposicionDelMenu()
        for (relacion in relaciones) for (dp in altosEnDp) for (d in densidades) for (margen in floatArrayOf(0f, 40f * d)) {
            val alto = dp * d
            val ancho = alto * relacion
            val ruta = preparar(lay, ancho, alto, d, margen)
            for (musica in booleanArrayOf(false, true)) for (accion in booleanArrayOf(false, true)) for (sincro in booleanArrayOf(false, true)) for (f in factores) {
                naturales(lay, f, 100f * d)
                lay.hayMusica = musica
                lay.hayAccionDeBusqueda = accion
                lay.hayEtiquetaDeSincronia = sincro
                lay.ajustes()
                val etiqueta = "r$relacion dp$dp d$d m$margen mus$musica acc$accion sin$sincro f$f"
                revisar(lay, DisposicionDelMenu.PRIMERO_DE_AJUSTES, DisposicionDelMenu.ULTIMO_DE_AJUSTES, ruta, etiqueta)
                assertTrue(etiqueta, lay.visible[DisposicionDelMenu.A_ATRAS] && lay.visible[DisposicionDelMenu.CAP_FILA] && lay.visible[DisposicionDelMenu.SIL_FILA] && lay.visible[DisposicionDelMenu.CAL_FILA] && lay.visible[DisposicionDelMenu.BUS_FILA])
                assertEquals(etiqueta, musica, lay.visible[DisposicionDelMenu.MUS_FILA])
                assertEquals(etiqueta, sincro, lay.visible[DisposicionDelMenu.CAL_MENOS] && lay.visible[DisposicionDelMenu.CAL_MAS])
                assertTrue(etiqueta, lay.y0[DisposicionDelMenu.CAP_FILA] > lay.y1[DisposicionDelMenu.SIL_FILA] - 0.6f)
                assertTrue(etiqueta, lay.y0[DisposicionDelMenu.BUS_FILA] >= lay.y1[DisposicionDelMenu.VERSION] - 0.6f)
                assertEquals(etiqueta, ancho / 2f, (lay.x0[DisposicionDelMenu.CAP_FILA] + lay.x1[DisposicionDelMenu.CAP_FILA]) / 2f, 0.6f)
                assertEquals(etiqueta, lay.x0[DisposicionDelMenu.CAP_FILA], lay.x0[DisposicionDelMenu.BUS_FILA], 0.6f)
                if (sincro) {
                    val izquierda = lay.x1[DisposicionDelMenu.CAL_BOTON]
                    val derecha = lay.x1[DisposicionDelMenu.CAL_FILA]
                    val centroDelGrupo = (lay.x0[DisposicionDelMenu.CAL_MENOS] + lay.x1[DisposicionDelMenu.CAL_MAS]) / 2f
                    assertTrue(etiqueta, lay.x0[DisposicionDelMenu.CAL_MENOS] > izquierda && lay.x1[DisposicionDelMenu.CAL_MAS] < derecha)
                    assertEquals(etiqueta, (izquierda + derecha) / 2f, centroDelGrupo, 14f * d)
                    assertEquals(etiqueta, (lay.y0[DisposicionDelMenu.CAL_MENOS] + lay.y1[DisposicionDelMenu.CAL_MENOS]) / 2f, (lay.y0[DisposicionDelMenu.CAL_BOTON] + lay.y1[DisposicionDelMenu.CAL_BOTON]) / 2f, 0.6f)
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
                assertTrue(AjusteDeTexto.ancho(t, m) <= m + 0.0001f)
                t += 7f
            }
            m += 13f
        }
        assertEquals(0f, AjusteDeTexto.ancho(50f, -3f), 0f)
        assertEquals(20f, AjusteDeTexto.ancho(20f, 90f), 0f)
    }

    @Test
    fun laElipseDimensionadaDesdeElTextoLoContieneYRespetaElMaximo() {
        for (cap in floatArrayOf(11f, 17f, 32f)) for (pad in floatArrayOf(6f, 12f, 18f, 26f)) {
            val ry = cap / 2f + pad
            if (0.62f * cap / ry > 0.8f) continue
            for (rxMax in floatArrayOf(60f, 140f, 300f)) {
                val maximo = AjusteDeTexto.textoMaximo(rxMax, cap, ry, 12f)
                var t = 0f
                while (t < 1000f) {
                    val tw = AjusteDeTexto.ancho(t, maximo)
                    val rx = AjusteDeTexto.radioX(tw, cap, ry, 12f)
                    assertTrue("rx $rx max $rxMax t $t", rx <= rxMax + 0.001f)
                    assertTrue(AjusteDeTexto.cabeEnLaElipse(tw, cap, rx, ry))
                    t += 9f
                }
            }
        }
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
