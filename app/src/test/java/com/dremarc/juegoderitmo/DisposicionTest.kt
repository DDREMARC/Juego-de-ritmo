package com.dremarc.juegoderitmo

import org.junit.Assert.assertEquals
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
}
