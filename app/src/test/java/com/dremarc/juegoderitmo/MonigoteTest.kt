package com.dremarc.juegoderitmo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

private const val CUADRO = 1f / 60f

class MonigoteTest {
    @Test fun `empieza en el suelo y un salto lo sube y lo vuelve a bajar`() {
        val m = Monigote()
        assertTrue(m.enSuelo)
        assertTrue(m.saltar())
        var maximo = 0f
        var cuadros = 0
        while (!m.enSuelo && cuadros < 600) {
            m.avanzar(CUADRO)
            maximo = maxOf(maximo, m.alturaSobreLaSuperficie)
            cuadros++
        }
        assertTrue(m.enSuelo)
        assertTrue("maximo $maximo", maximo > 0.2f)
        assertEquals(0f, m.alturaSobreLaSuperficie, 1e-4f)
    }

    @Test fun `el doble salto va mas alto y no hay un tercero`() {
        val solo = Monigote()
        solo.saltar()
        var maximoSolo = 0f
        repeat(120) { solo.avanzar(CUADRO); maximoSolo = maxOf(maximoSolo, solo.alturaSobreLaSuperficie) }
        val doble = Monigote()
        doble.saltar()
        repeat(25) { doble.avanzar(CUADRO) }
        assertTrue(doble.saltar())
        assertFalse(doble.saltar())
        var maximoDoble = 0f
        repeat(120) { doble.avanzar(CUADRO); maximoDoble = maxOf(maximoDoble, doble.alturaSobreLaSuperficie) }
        assertTrue("$maximoDoble vs $maximoSolo", maximoDoble > maximoSolo + 0.05f)
    }

    @Test fun `al invertir la gravedad cae al techo y los saltos van hacia abajo`() {
        val m = Monigote()
        m.invertir()
        assertFalse(m.saltar())
        var cuadros = 0
        while (m.cayendoAlOtroLado && cuadros < 600) {
            m.avanzar(CUADRO)
            cuadros++
        }
        assertTrue(m.enSuelo)
        assertTrue(m.invertido)
        assertEquals(Monigote.TECHO_Y, m.y, 1e-4f)
        m.saltar()
        repeat(10) { m.avanzar(CUADRO) }
        assertTrue(m.y < Monigote.TECHO_Y)
        assertTrue(m.alturaSobreLaSuperficie > 0f)
    }

    @Test fun `nunca sale de la pista`() {
        val m = Monigote()
        repeat(2000) {
            if (it % 7 == 0) m.saltar()
            if (it % 400 == 399) m.invertir()
            m.avanzar(CUADRO)
            assertTrue(m.y >= Monigote.SUELO_Y - 1e-4f && m.y <= Monigote.TECHO_Y + 1e-4f)
        }
    }

    @Test fun `planear baja mucho mas despacio que caer`() {
        fun tiempoDeCaida(planeando: Boolean): Float {
            val m = Monigote()
            m.saltar()
            repeat(30) { m.avanzar(CUADRO) }
            m.planeando = planeando
            var cuadros = 0
            while (!m.enSuelo && cuadros < 60 * 20) {
                m.avanzar(CUADRO)
                cuadros++
            }
            return cuadros * CUADRO
        }
        val libre = tiempoDeCaida(false)
        val planeo = tiempoDeCaida(true)
        assertTrue("libre $libre planeo $planeo", planeo > libre * 1.6f)
    }

    @Test fun `planear tambien funciona boca abajo y no frena una subida`() {
        val m = Monigote()
        m.invertir()
        while (m.cayendoAlOtroLado) m.avanzar(CUADRO)
        m.saltar()
        m.planeando = true
        val antes = m.vy
        m.avanzar(CUADRO)
        assertTrue(m.vy > antes)
        assertTrue(m.vy < 0f)
    }
}
