package com.dremarc.juegoderitmo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TresTeclasSubenTest {
    private fun anunciado(): NivelDeTeclas {
        val n = NivelDeTeclas()
        n.avanzar(NivelDeTeclas.ENFRIAMIENTO_INICIAL_SEGUNDOS + 0.1f)
        assertTrue(n.anunciar())
        return n
    }

    private fun tresTeclas(n: NivelDeTeclas, ms: Double): Boolean {
        n.registrarToque(0, ms, false)
        n.registrarToque(2, ms + 20.0, false)
        return n.registrarToque(1, ms + 40.0, false)
    }

    @Test fun `durante el anuncio las tres teclas juntas suben el volumen`() {
        val n = anunciado()
        assertTrue(n.pidiendoElGesto)
        assertTrue(tresTeclas(n, 1000.0))
        assertEquals(NivelDeTeclas.Estado.SUBIENDO, n.estado)
        assertFalse(n.anunciando)
        assertFalse(n.manual)
        n.avanzar(NivelDeTeclas.SEGUNDOS_DE_SUBIDA + 0.05f)
        assertEquals(NivelDeTeclas.Estado.CUATRO, n.estado)
        assertEquals(NivelDeTeclas.MULTIPLICADOR_CUATRO, n.multiplicador, 0f)
    }

    @Test fun `con notas cerca las tres teclas no cuentan en el anuncio`() {
        val n = anunciado()
        n.registrarToque(0, 1000.0, true)
        n.registrarToque(2, 1010.0, false)
        assertFalse(n.registrarToque(1, 1020.0, false))
        assertEquals(NivelDeTeclas.Estado.TRES, n.estado)
    }

    @Test fun `dos teclas no bastan en el anuncio`() {
        val n = anunciado()
        n.registrarToque(0, 1000.0, false)
        assertFalse(n.registrarToque(2, 1010.0, false))
        assertTrue(n.anunciando)
    }

    @Test fun `separar dos dedos durante el anuncio tambien sube`() {
        val n = anunciado()
        assertTrue(n.puedeSepararAMano())
        assertTrue(n.empezarManual())
        assertFalse(n.anunciando)
        n.moverManual(1f)
        n.completarManual()
        repeat(60) { n.avanzar(0.016f) }
        assertEquals(NivelDeTeclas.Estado.CUATRO, n.estado)
    }

    @Test fun `sin esperar sube sola pasado el plazo del anuncio`() {
        val n = anunciado()
        n.avanzar(NivelDeTeclas.LEAD_IN_SEGUNDOS + 0.01f)
        assertTrue(n.listaParaSubirSola())
        n.subirSolo()
        assertEquals(NivelDeTeclas.Estado.SUBIENDO, n.estado)
        assertFalse(n.anunciando)
    }

    @Test fun `el plazo del anuncio da tiempo de reaccionar`() {
        assertTrue(NivelDeTeclas.LEAD_IN_SEGUNDOS >= 3f)
        assertTrue(NivelDeTeclas.ESPERA_MAXIMA_SEGUNDOS > NivelDeTeclas.LEAD_IN_SEGUNDOS)
    }

    @Test fun `sin anuncio ni armado las tres teclas no hacen nada`() {
        val n = NivelDeTeclas()
        n.avanzar(NivelDeTeclas.ENFRIAMIENTO_INICIAL_SEGUNDOS + 0.1f)
        assertFalse(n.pidiendoElGesto)
        assertFalse(tresTeclas(n, 1000.0))
        assertEquals(NivelDeTeclas.Estado.TRES, n.estado)
    }
}
