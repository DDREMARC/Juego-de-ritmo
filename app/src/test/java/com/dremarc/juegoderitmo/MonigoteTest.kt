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

    @Test fun `mantener el empuje sube desde el suelo y despega`() {
        val m = Monigote()
        m.empujando = true
        repeat(20) { m.avanzar(CUADRO) }
        assertTrue(m.propulsando)
        assertFalse(m.enSuelo)
        assertTrue("y ${m.y}", m.y > Monigote.SUELO_Y + 0.05f)
        assertTrue(m.vy > 0f)
        assertEquals("tras despegar queda un salto", 1, m.saltos)
    }

    @Test fun `el empuje esta limitado en velocidad y no sale de la pista`() {
        val m = Monigote()
        m.empujando = true
        var maximo = 0f
        repeat(400) {
            m.avanzar(CUADRO)
            maximo = maxOf(maximo, m.vy)
            assertTrue(m.y <= Monigote.TECHO_Y - Monigote.CABEZA + 1e-4f)
        }
        assertTrue("vy $maximo", maximo <= Monigote.VELOCIDAD_MAXIMA_DE_EMPUJE + 1e-4f)
    }

    @Test fun `el combustible se acaba y el monigote vuelve a caer`() {
        val m = Monigote()
        m.empujando = true
        var cuadros = 0
        while (m.combustible > 0f && cuadros < 600) {
            m.avanzar(CUADRO)
            cuadros++
        }
        val segundos = cuadros * CUADRO
        assertTrue("segundos $segundos", segundos in 1.0f..2.0f)
        m.avanzar(CUADRO)
        assertFalse(m.propulsando)
        repeat(15) {
            m.avanzar(CUADRO)
            assertFalse("sigue apagado aunque se mantenga", m.propulsando)
        }
        m.empujando = false
        repeat(300) { m.avanzar(CUADRO) }
        assertTrue(m.enSuelo)
    }

    @Test fun `el combustible se recarga en el suelo mucho mas rapido que en el aire`() {
        val aire = Monigote()
        aire.saltar()
        aire.empujando = true
        repeat(40) { aire.avanzar(CUADRO) }
        aire.empujando = false
        val antesAire = aire.combustible
        repeat(5) { aire.avanzar(CUADRO) }
        val ganoAire = aire.combustible - antesAire
        val suelo = Monigote()
        suelo.empujando = true
        repeat(40) { suelo.avanzar(CUADRO) }
        suelo.empujando = false
        var cuadros = 0
        while (!suelo.enSuelo && cuadros < 600) { suelo.avanzar(CUADRO); cuadros++ }
        val antesSuelo = suelo.combustible
        repeat(30) { suelo.avanzar(CUADRO) }
        assertTrue("aire $ganoAire", ganoAire < 0.02f)
        assertTrue("suelo ${suelo.combustible - antesSuelo}", suelo.combustible - antesSuelo > 0.4f)
    }

    @Test fun `con la gravedad invertida el empuje va hacia el suelo`() {
        val m = Monigote()
        m.invertir()
        while (m.cayendoAlOtroLado) m.avanzar(CUADRO)
        assertTrue(m.invertido)
        m.empujando = true
        repeat(20) { m.avanzar(CUADRO) }
        assertTrue(m.propulsando)
        assertTrue("vy ${m.vy}", m.vy < 0f)
        assertTrue("y ${m.y}", m.y < Monigote.TECHO_Y - 0.05f)
    }

    @Test fun `el empuje es simetrico entre las dos gravedades`() {
        val normal = Monigote()
        normal.empujando = true
        repeat(30) { normal.avanzar(CUADRO) }
        val invertido = Monigote()
        invertido.invertir()
        while (invertido.cayendoAlOtroLado) invertido.avanzar(CUADRO)
        invertido.empujando = true
        repeat(30) { invertido.avanzar(CUADRO) }
        assertEquals(normal.alturaSobreLaSuperficie, invertido.alturaSobreLaSuperficie, 1e-3f)
    }

    @Test fun `no se empuja mientras cae al otro lado`() {
        val m = Monigote()
        m.empujando = true
        m.avanzar(CUADRO)
        m.invertir()
        m.avanzar(CUADRO)
        assertFalse(m.propulsando)
    }

    @Test fun `empujar y planear a la vez no frena la subida`() {
        val m = Monigote()
        m.saltar()
        repeat(40) { m.avanzar(CUADRO) }
        m.planeando = true
        m.empujando = true
        val antes = m.vy
        m.avanzar(CUADRO)
        assertTrue(m.vy > antes)
    }

    @Test fun `copiarDe copia el estado del empuje`() {
        val a = Monigote()
        a.empujando = true
        repeat(10) { a.avanzar(CUADRO) }
        val b = Monigote()
        b.copiarDe(a)
        assertEquals(a.combustible, b.combustible, 0f)
        assertEquals(a.propulsando, b.propulsando)
        assertEquals(a.empujando, b.empujando)
    }
}
