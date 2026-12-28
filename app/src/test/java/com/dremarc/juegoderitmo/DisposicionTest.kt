package com.dremarc.juegoderitmo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DisposicionTest {

    private val altosEnDp = floatArrayOf(330f, 360f, 392f, 411f, 440f, 460f)

    @Test
    fun laTeclaNoLlegaAlTextoInferior() {
        for (dp in altosEnDp) {
            val d = 2.75f
            val alto = dp * d
            val capPequena = 0.75f * 16f * d
            val techoDelTexto = Disposicion.bordeSuperiorDeLaFilaInferior(d, capPequena)
            val bajoDeLaTecla = RutaDeToques.yCentroDeTecla(alto) - RutaDeToques.mediaAltoDeTecla(alto)
            assertTrue("alto $dp dp", bajoDeLaTecla >= techoDelTexto + Disposicion.MARGEN_DE_TECLA_DP * d + 6.2f * d / 2f)
        }
    }

    @Test
    fun laBarraDeProgresoEmpiezaDespuesDelTiempo() {
        val d = 2.75f
        val x = Disposicion.inicioDeLaBarraDeProgreso(0f, d, 130f * d)
        assertTrue(x >= 24f * d + 130f * d)
        assertEquals(24f * d + 60f * d + 14f * d, Disposicion.inicioDeLaBarraDeProgreso(0f, d, 10f), 0.001f)
    }

    @Test
    fun elAvisoNoTocaLaBarraDeVida() {
        val d = 2.75f
        val derecha = 79f
        assertTrue(Disposicion.inicioDelAviso(0f, d, derecha) >= derecha + 14f * d)
        assertEquals(32f * d, Disposicion.inicioDelAviso(0f, d, 0f), 0.001f)
    }

    @Test
    fun laPilaDelMenuNoSeSolapa() {
        for (dp in altosEnDp) {
            for (d in floatArrayOf(1.8f, 2.75f, 3.5f)) {
                val alto = dp * d
                val capCuerpo = 0.7f * 24f * d
                val capPequena = 0.7f * 16f * d
                val ryFila = capCuerpo * 0.5f + 18f * d
                val yFila = Disposicion.yDeLaFilaDeAjustes(ryFila, d)
                val yAviso = Disposicion.yDelAviso(yFila, ryFila, d, capPequena)
                val yEstado = Disposicion.yDelEstado(yAviso, d, capCuerpo)
                assertTrue(yFila - ryFila >= 0f)
                assertTrue(yAviso - capPequena > yFila + ryFila)
                assertTrue(yEstado - capCuerpo > yAviso)
                val capTitulo = 0.7f * 46f * d
                val ryBoton = capCuerpo * 0.5f + 18f * d
                val buscarAbajo = alto * Disposicion.Y_BOTON_BUSCAR - ryBoton
                val buscarArriba = alto * Disposicion.Y_BOTON_BUSCAR + ryBoton
                val principalAbajo = alto * Disposicion.Y_BOTON_PRINCIPAL - (capTitulo * 0.5f + 26f * d)
                assertTrue("estado $dp dp d $d", yEstado < buscarAbajo)
                assertTrue("principal $dp dp d $d", principalAbajo > buscarArriba)
                val principalArriba = alto * Disposicion.Y_BOTON_PRINCIPAL + (capTitulo * 0.5f + 26f * d)
                val versionArriba = alto * Disposicion.Y_VERSION
                val versionAbajo = versionArriba - capPequena
                val tituloAbajo = alto * Disposicion.Y_TITULO - capTitulo
                assertTrue("version $dp dp d $d", principalArriba < versionAbajo)
                assertTrue("titulo $dp dp d $d", versionArriba < tituloAbajo)
            }
        }
    }

    @Test
    fun laNotaDeMemoriaQuedaEntreElReflejoYElAviso() {
        for (d in floatArrayOf(1.8f, 2.75f, 3.5f)) {
            val capPequena = 0.75f * 16f * d
            val abajoDelReflejo = Disposicion.Y_REFLEJO_DP * d + capPequena
            val abajoDeLaMemoria = Disposicion.Y_MEMORIA_DP * d + capPequena
            assertTrue("d $d", Disposicion.Y_MEMORIA_DP * d > abajoDelReflejo)
            assertTrue("d $d", abajoDeLaMemoria < Disposicion.Y_AVISO_DEL_PIANO_DP * d)
        }
    }

    @Test
    fun laPantallaDeCalibrarNoSeSolapa() {
        for (dp in altosEnDp) {
            for (d in floatArrayOf(1.8f, 2.75f, 3.5f)) {
                val alto = dp * d
                val capTitulo = 0.7f * 46f * d
                val capCuerpo = 0.7f * 24f * d
                val capPequena = 0.75f * 16f * d
                val tituloAbajo = alto * Disposicion.Y_CAL_TITULO - capTitulo - Disposicion.SEPARACION_DE_LA_LINEA_DP * d
                val puntosArriba = alto * Disposicion.Y_CAL_PUNTOS + Disposicion.RADIO_DE_PUNTO_DP * d
                val puntosAbajo = alto * Disposicion.Y_CAL_PUNTOS - Disposicion.RADIO_DE_PUNTO_DP * d
                val motivoArriba = alto * Disposicion.Y_CAL_PUNTOS + capCuerpo / 2f
                val ayudaArriba = alto * Disposicion.Y_CAL_AYUDA
                val ayudaAbajo = ayudaArriba - capPequena
                val ryBoton = capCuerpo * 0.5f + 18f * d
                val botonesArriba = alto * Disposicion.Y_CAL_BOTONES + ryBoton * GeometriaDeBotones.MARGEN_VERTICAL
                val botonesAbajo = alto * Disposicion.Y_CAL_BOTONES - ryBoton
                assertTrue("titulo $dp dp d $d", tituloAbajo > puntosArriba)
                assertTrue("titulo y motivo $dp dp d $d", tituloAbajo > motivoArriba)
                assertTrue("puntos y ayuda $dp dp d $d", puntosAbajo > ayudaArriba)
                assertTrue("ayuda y botones $dp dp d $d", ayudaAbajo > botonesArriba)
                assertTrue("botones en pantalla $dp dp d $d", botonesAbajo > 0f)
                assertTrue("titulo en pantalla $dp dp d $d", alto * Disposicion.Y_CAL_TITULO < alto)
            }
        }
    }

    @Test
    fun losDieciseisPuntosCabenEnElAncho() {
        val d = 2f
        val ancho = 640f * d
        val total = 15f * Disposicion.PASO_DE_PUNTOS_DP * d + 2f * Disposicion.RADIO_DE_PUNTO_DP * d
        assertTrue(total < ancho)
        assertTrue(Disposicion.PASO_DE_PUNTOS_DP > 2f * Disposicion.RADIO_DE_PUNTO_DP)
    }

    private val densidades = floatArrayOf(1.8f, 2.75f, 3.5f)

    @Test
    fun laListaDeCancionesNoSeSolapaDesde330Dp() {
        for (dp in altosEnDp) {
            for (d in densidades) {
                for (margenSuperiorDp in floatArrayOf(0f, 24f)) {
                    val alto = dp * d
                    val margenSuperior = margenSuperiorDp * d
                    val capTitulo = 0.7f * 24f * d
                    val capPequena = 0.75f * 16f * d
                    val capCuerpo = 0.7f * 24f * d
                    val ryBoton = capCuerpo * 0.5f + 18f * d
                    val ruta = RutaDeToques()
                    ruta.configurarPanel(900f * d, alto, 0f, margenSuperior, d)
                    val yTitulo = Disposicion.yDelTituloDeLaLista(alto, margenSuperior, d)
                    val yAyuda = Disposicion.yDeLaAyudaDeLaLista(yTitulo, capTitulo, d)
                    val arriba = Disposicion.arribaDeLaLista(yAyuda, capPequena, d, ruta.panelAbajo)
                    val yBotones = Disposicion.yDeLosBotonesDeLaLista(ryBoton, d)
                    val abajo = Disposicion.abajoDeLaLista(yBotones, ryBoton, d)
                    val etiqueta = "alto $dp dp d $d margen $margenSuperiorDp"
                    assertTrue(etiqueta, yTitulo <= alto)
                    assertTrue(etiqueta, yTitulo - capTitulo > yAyuda)
                    assertTrue(etiqueta, yAyuda - capPequena >= arriba)
                    assertTrue(etiqueta, arriba > abajo)
                    assertTrue(etiqueta, abajo >= yBotones + ryBoton * GeometriaDeBotones.MARGEN_VERTICAL)
                    assertTrue(etiqueta, yBotones - ryBoton >= 0f)
                    assertTrue(etiqueta, arriba <= ruta.panelAbajo)
                    val filas = Disposicion.filasVisiblesDeLaLista(arriba, abajo, d)
                    assertTrue("$etiqueta filas $filas", filas >= Disposicion.FILAS_MINIMAS_DE_LA_LISTA || margenSuperiorDp > 0f && filas >= 2)
                }
            }
        }
    }

    @Test
    fun laListaDesplazaHastaLaUltimaFila() {
        val d = 2.75f
        val arriba = 280f * d
        val abajo = 80f * d
        assertEquals(0f, Disposicion.maximoDelDesplazamiento(3, arriba, abajo, d), 0f)
        val fila = Disposicion.FILA_DE_LA_LISTA_DP * d
        assertEquals(100f * fila - (arriba - abajo), Disposicion.maximoDelDesplazamiento(100, arriba, abajo, d), 0.01f)
        assertEquals(5, Disposicion.filasVisiblesDeLaLista(arriba, abajo, d))
    }

    @Test
    fun elBotonDeCancionesCabeAlLadoDelTituloDesdeSetecientosDp() {
        for (d in densidades) {
            val anchoDelTitulo = 14f * 0.5f * 46f * d
            val anchoDelBoton = 9f * 0.45f * 24f * d + 2f * Disposicion.RELLENO_DEL_BOTON_DE_CANCIONES_DP * d
            for (anchoDp in floatArrayOf(700f, 760f, 800f, 900f, 1000f)) {
                assertTrue("ancho $anchoDp d $d", Disposicion.cabeBotonDeCancionesAlLadoDelTitulo(anchoDp * d, anchoDelTitulo, 0f, d, anchoDelBoton))
            }
            assertFalse(Disposicion.cabeBotonDeCancionesAlLadoDelTitulo(480f * d, anchoDelTitulo, 0f, d, anchoDelBoton))
        }
    }

    @Test
    fun elBotonDeCancionesNoTocaLaVersionNiLaBarraDeAjustes() {
        for (dp in altosEnDp) {
            for (d in densidades) {
                val alto = dp * d
                val capTitulo = 0.7f * 46f * d
                val capCuerpo = 0.7f * 24f * d
                val capPequena = 0.75f * 16f * d
                val ry = capCuerpo * 0.5f + 18f * d
                val y = Disposicion.yDelBotonDeCanciones(alto, capTitulo)
                assertTrue("arriba $dp d $d", y + ry <= alto)
                assertTrue("abajo $dp d $d", y - ry > 0f)
                val versionArriba = alto * Disposicion.Y_VERSION
                val principalArriba = alto * Disposicion.Y_BOTON_PRINCIPAL + capTitulo * 0.5f + 26f * d
                assertTrue("sobre el principal $dp d $d", y - ry * GeometriaDeBotones.MARGEN_VERTICAL > principalArriba)
                assertTrue("sobre la version $dp d $d", versionArriba - capPequena > 0f)
            }
        }
    }

    @Test
    fun elBotonDeCancionesEnSuPropiaFilaNoSolapaNadaCuandoNoCabeAlLadoDelTitulo() {
        for (dp in floatArrayOf(392f, 411f, 440f, 460f)) {
            for (d in densidades) {
                val alto = dp * d
                val capTitulo = 0.7f * 46f * d
                val capCuerpo = 0.7f * 24f * d
                val ry = capCuerpo * 0.5f + 18f * d
                val anchoDelTitulo = 14f * 0.5f * 46f * d
                val rx = (9f * 0.45f * 24f * d + 2f * Disposicion.RELLENO_DEL_BOTON_DE_CANCIONES_DP * d) / 2f
                for (anchoDp in floatArrayOf(480f, 520f, 560f, 600f, 640f, 680f, 699f)) {
                    val ancho = anchoDp * d
                    val etiqueta = "alto $dp ancho $anchoDp d $d"
                    if (Disposicion.cabeBotonDeCancionesAlLadoDelTitulo(ancho, anchoDelTitulo, 0f, d, rx * 2f)) continue
                    val x = Disposicion.xDelBotonDeCanciones(0f, d, rx)
                    val y = Disposicion.yDelBotonDeCancionesEnSuFila(alto, capTitulo, d, ry)
                    val centro = ancho / 2f
                    assertTrue(etiqueta, x - rx >= 0f)
                    assertTrue(etiqueta, y + ry * GeometriaDeBotones.MARGEN_VERTICAL <= alto)
                    val rxPrincipal = 5f * 0.45f * 46f * d / 2f + 56f * d
                    val ryPrincipal = capTitulo * 0.5f + 26f * d
                    val yPrincipal = alto * Disposicion.Y_BOTON_PRINCIPAL
                    assertFalse(etiqueta, GeometriaDeBotones.seTocan(x, rx, y, ry, centro, rxPrincipal, yPrincipal, ryPrincipal))
                    val rxBuscar = 20f * 0.45f * 24f * d / 2f + 38f * d
                    val yBuscar = alto * Disposicion.Y_BOTON_BUSCAR
                    assertFalse(etiqueta, GeometriaDeBotones.seTocan(x, rx, y, ry, centro, rxBuscar, yBuscar, ry))
                    val rxSincro = 150f * d
                    assertFalse(etiqueta, GeometriaDeBotones.seTocan(x, rx, y, ry, rxSincro, rxSincro, ry + 8f * d, ry))
                    assertTrue(etiqueta, y - ry * GeometriaDeBotones.MARGEN_VERTICAL > yPrincipal + ryPrincipal)
                }
            }
        }
    }

    @Test
    fun elBotonDelModoCapturadorNoSolapaNadaDesde330DpYDesde640Dp() {
        for (dp in altosEnDp) {
            for (d in densidades) {
                for (anchoDp in floatArrayOf(640f, 700f, 800f, 900f, 1000f)) {
                    val alto = dp * d
                    val ancho = anchoDp * d
                    val capTitulo = 0.7f * 46f * d
                    val capCuerpo = 0.7f * 24f * d
                    val capPequena = 0.7f * 16f * d
                    val etiqueta = "alto $dp ancho $anchoDp d $d"
                    val rxPrincipal = 5f * 0.45f * 46f * d / 2f + 56f * d
                    val ryPrincipal = capTitulo * 0.5f + 26f * d
                    val yPrincipal = alto * Disposicion.Y_BOTON_PRINCIPAL
                    val izquierda = Disposicion.izquierdaDeLaColumnaDeCaptura(ancho, rxPrincipal, d)
                    val derecha = Disposicion.derechaDeLaColumnaDeCaptura(ancho, 0f, d)
                    val columna = Disposicion.anchoDeLaColumnaDeCaptura(izquierda, derecha)
                    assertTrue("$etiqueta columna $columna", columna >= 100f * d)
                    val limite = Disposicion.anchoDelTextoDeCaptura(columna, d)
                    val anchoDeLinea = 16f * 0.45f * 16f * d
                    val anchoDelTexto = Math.min(limite, anchoDeLinea)
                    val lineas = if (anchoDeLinea <= limite) 2 else 3
                    val altoDelTexto = capPequena + (lineas - 1) * capPequena * 1.5f
                    val rx = Disposicion.rxDelBotonDeCaptura(anchoDelTexto, d)
                    val ry = Disposicion.ryDelBotonDeCaptura(altoDelTexto, d)
                    val x = (izquierda + derecha) / 2f
                    val y = Disposicion.yDelBotonDeCaptura(alto)
                    assertTrue(etiqueta, x - rx >= izquierda - 0.01f)
                    assertTrue(etiqueta, x + rx <= ancho)
                    assertFalse(etiqueta, GeometriaDeBotones.seTocan(x, rx, y, ry, ancho / 2f, rxPrincipal, yPrincipal, ryPrincipal))
                    val rxBuscar = 20f * 0.45f * 24f * d / 2f + 38f * d
                    val rxCalibrar = 18f * 0.45f * 24f * d / 2f + 38f * d
                    val ryBoton = capCuerpo * 0.5f + 18f * d
                    val yBuscar = alto * Disposicion.Y_BOTON_BUSCAR
                    val filaDeAbajo = 2f * rxBuscar + 2f * rxCalibrar + 24f * d
                    val xBuscar = ancho / 2f - filaDeAbajo / 2f + rxBuscar
                    val xCalibrar = ancho / 2f + filaDeAbajo / 2f - rxCalibrar
                    assertFalse("$etiqueta buscar", GeometriaDeBotones.seTocan(x, rx, y, ry, xBuscar, rxBuscar, yBuscar, ryBoton))
                    assertFalse("$etiqueta calibrar", GeometriaDeBotones.seTocan(x, rx, y, ry, xCalibrar, rxCalibrar, yBuscar, ryBoton))
                    val tituloAbajo = alto * Disposicion.Y_TITULO - capTitulo
                    assertTrue("$etiqueta titulo", y + ry * GeometriaDeBotones.MARGEN_VERTICAL < tituloAbajo)
                    val versionArriba = alto * Disposicion.Y_VERSION
                    val anchoDeLaVersion = 14f * 0.45f * 16f * d
                    assertTrue("$etiqueta version", x - rx > ancho / 2f + anchoDeLaVersion / 2f || y + ry < versionArriba - capPequena)
                    val ryBotonDeCanciones = capCuerpo * 0.5f + 18f * d
                    val rxBotonDeCanciones = (9f * 0.45f * 24f * d + 2f * Disposicion.RELLENO_DEL_BOTON_DE_CANCIONES_DP * d) / 2f
                    val xCanciones = Disposicion.xDelBotonDeCanciones(0f, d, rxBotonDeCanciones)
                    val yCanciones = Disposicion.yDelBotonDeCancionesEnSuFila(alto, capTitulo, d, ryBotonDeCanciones)
                    assertFalse("$etiqueta canciones", GeometriaDeBotones.seTocan(x, rx, y, ry, xCanciones, rxBotonDeCanciones, yCanciones, ryBotonDeCanciones))
                    assertTrue("$etiqueta abajo", y - ry > 0f)
                }
            }
        }
    }
}
