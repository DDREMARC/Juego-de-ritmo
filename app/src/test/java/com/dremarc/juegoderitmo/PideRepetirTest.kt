package com.dremarc.juegoderitmo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PideRepetirTest {
    private fun visible(p: PideRepetir) {
        repeat(30) { p.avanzar(0.05f, true) }
    }

    @Test
    fun noApareceLejosDelFinal() {
        val p = PideRepetir()
        p.actualizar(1L, 200_000L, 100_000L, true)
        visible(p)
        assertFalse(p.activo)
        assertEquals(0f, p.alfa, 0f)
    }

    @Test
    fun apareceTresSegundosAntesDelFinal() {
        val p = PideRepetir()
        p.actualizar(1L, 200_000L, 196_900L, true)
        visible(p)
        assertFalse(p.activo)
        p.actualizar(1L, 200_000L, 197_000L, true)
        visible(p)
        assertTrue(p.activo)
        assertEquals(1f, p.alfa, 0f)
    }

    @Test
    fun noApareceEnCancionesCortasNiEnPausa() {
        val corta = PideRepetir()
        corta.actualizar(1L, 19_000L, 17_000L, true)
        visible(corta)
        assertFalse(corta.activo)
        val pausa = PideRepetir()
        pausa.actualizar(1L, 200_000L, 198_000L, false)
        visible(pausa)
        assertFalse(pausa.activo)
    }

    @Test
    fun noApareceSiNoSePuedeVer() {
        val p = PideRepetir()
        p.actualizar(1L, 200_000L, 198_000L, true)
        repeat(30) { p.avanzar(0.05f, false) }
        assertFalse(p.activo)
        assertEquals(0f, p.alfa, 0f)
    }

    @Test
    fun desapareceSiCambiaLaCancionOSePausa() {
        val p = PideRepetir()
        p.actualizar(1L, 200_000L, 198_000L, true)
        visible(p)
        assertTrue(p.activo)
        p.actualizar(2L, 180_000L, 500L, true)
        visible(p)
        assertFalse(p.activo)
        p.actualizar(2L, 180_000L, 178_500L, true)
        visible(p)
        assertTrue(p.activo)
        p.actualizar(2L, 180_000L, 178_800L, false)
        visible(p)
        assertFalse(p.activo)
    }

    @Test
    fun laNotaTieneLaPrioridad() {
        val p = PideRepetir()
        p.actualizar(1L, 200_000L, 198_000L, true)
        visible(p)
        assertEquals(PideRepetir.Destino.NORMAL, p.enrutar(true, true))
        assertEquals(PideRepetir.Destino.NORMAL, p.enrutar(false, false))
        assertEquals(PideRepetir.Destino.BOTON, p.enrutar(true, false))
    }

    @Test
    fun sinBotonVisibleNuncaEnruta() {
        val p = PideRepetir()
        assertEquals(PideRepetir.Destino.NORMAL, p.enrutar(true, false))
        p.actualizar(1L, 200_000L, 198_000L, true)
        assertEquals(PideRepetir.Destino.NORMAL, p.enrutar(true, false))
    }

    @Test
    fun tocarloLoOcultaHastaQueLaCancionVuelvaAEmpezar() {
        val p = PideRepetir()
        p.actualizar(1L, 200_000L, 198_000L, true)
        visible(p)
        p.tocado()
        p.actualizar(1L, 200_000L, 198_500L, true)
        visible(p)
        assertFalse(p.activo)
        p.actualizar(1L, 200_000L, 400L, true)
        visible(p)
        assertFalse(p.activo)
        p.actualizar(1L, 200_000L, 197_500L, true)
        visible(p)
        assertTrue(p.activo)
    }

    @Test
    fun siNoSeTocaSigueElSiguienteTema() {
        val p = PideRepetir()
        p.actualizar(1L, 200_000L, 199_000L, true)
        visible(p)
        assertTrue(p.activo)
        p.actualizar(9L, 210_000L, 800L, true)
        visible(p)
        assertFalse(p.activo)
        assertEquals(PideRepetir.Destino.NORMAL, p.enrutar(true, false))
    }

    @Test
    fun giraUnaVueltaEnSeisSegundosEnSentidoAntihorario() {
        val p = PideRepetir()
        p.actualizar(1L, 200_000L, 198_000L, true)
        repeat(20) { p.avanzar(0.05f, true) }
        val antes = p.angulo
        repeat(10) { p.avanzar(0.1f, true) }
        assertEquals(PideRepetir.DOS_PI / 6f, p.angulo - antes, 0.01f)
        assertEquals(PideRepetir.DOS_PI, PideRepetir.GIRO_POR_SEGUNDO * PideRepetir.SEGUNDOS_POR_VUELTA, 0.001f)
    }

    @Test
    fun elCirculoSeMideEnElCentro() {
        assertTrue(PideRepetir.enCirculo(1200f, 555f, 1200f, 555f, PideRepetir.RADIO_DE_TOQUE))
        assertTrue(PideRepetir.enCirculo(1200f + 129f, 555f, 1200f, 555f, PideRepetir.RADIO_DE_TOQUE))
        assertFalse(PideRepetir.enCirculo(1200f + 131f, 555f, 1200f, 555f, PideRepetir.RADIO_DE_TOQUE))
    }

    @Test
    fun laVentanaDeLaNotaCubreElToqueTardio() {
        val j = JuegoDeNotas()
        j.agregar(1, 10_000.0)
        assertTrue(j.hayPendienteCerca(1, 10_300.0, 120.0))
        assertFalse(j.hayPendienteCerca(1, 10_400.0, 120.0))
        assertFalse(j.hayPendienteCerca(0, 10_000.0, 120.0))
    }

    @Test
    fun elBotonNoChocaConElSemicirculoNiConLasTeclas() {
        val arribaDelBoton = PideRepetir.CENTRO_Y - PideRepetir.RADIO_DE_TOQUE
        val abajoDelBoton = PideRepetir.CENTRO_Y + PideRepetir.RADIO_DE_TOQUE
        val abajoDelSemicirculo = PistaRecta.CENTRO_DEL_SEMICIRCULO_Y + 8f
        val arribaDeLasTeclas = PistaRecta.TECLAS_Y - PistaRecta.MEDIO_ALTO_TECLA
        assertTrue(arribaDelBoton > abajoDelSemicirculo)
        assertTrue(PideRepetir.Y_DEL_TEXTO + 40f < arribaDeLasTeclas)
        assertTrue(abajoDelBoton < PideRepetir.Y_DEL_TEXTO)
        assertTrue(PistaRecta.Y_LIBRE_BAJO_EL_SEMICIRCULO > abajoDelSemicirculo)
        assertTrue(PistaRecta.Y_LIBRE_BAJO_EL_SEMICIRCULO < arribaDelBoton)
    }
}
