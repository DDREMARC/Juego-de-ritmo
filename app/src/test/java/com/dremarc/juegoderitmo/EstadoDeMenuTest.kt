package com.dremarc.juegoderitmo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

private const val CUADRO = 1f / 60f

class EstadoDeMenuTest {
    @Test fun `empieza en el menu visible y aceptando toques`() {
        val m = EstadoDeMenu()
        assertEquals(Pantalla.MENU, m.pantalla)
        assertEquals(1f, m.visibilidad, 0f)
        assertTrue(m.aceptaToques)
        assertFalse(m.jugando)
    }

    @Test fun `al jugar los botones salen en 0,6 segundos sin cortes`() {
        val m = EstadoDeMenu()
        assertTrue(m.jugar())
        val valores = ArrayList<Float>()
        var cuadros = 0
        while (m.pantalla == Pantalla.SALIENDO && cuadros < 600) {
            m.avanzar(CUADRO, FaseDePartida.CALMA)
            valores.add(m.visibilidad)
            cuadros++
        }
        assertEquals(Pantalla.JUEGO, m.pantalla)
        assertEquals(EstadoDeMenu.SEGUNDOS_DE_SALIDA, cuadros * CUADRO, 0.05f)
        for (i in 1 until valores.size) {
            assertTrue(valores[i] <= valores[i - 1])
            assertTrue(valores[i - 1] - valores[i] < 0.1f)
        }
        assertEquals(0f, m.visibilidad, 0f)
        assertFalse(m.aceptaToques)
        assertTrue(m.jugando)
    }

    @Test fun `mientras salen los botones no se aceptan toques ni otro jugar`() {
        val m = EstadoDeMenu()
        m.jugar()
        m.avanzar(0.2f, FaseDePartida.CALMA)
        assertFalse(m.aceptaToques)
        assertFalse(m.jugar())
    }

    @Test fun `al terminar la partida vuelve el panel y deja otra vez o menu`() {
        val m = EstadoDeMenu()
        m.jugar()
        repeat(60) { m.avanzar(CUADRO, FaseDePartida.JUGANDO) }
        assertEquals(Pantalla.JUEGO, m.pantalla)
        m.avanzar(CUADRO, FaseDePartida.TERMINADA)
        assertEquals(Pantalla.FIN, m.pantalla)
        repeat(60) { m.avanzar(CUADRO, FaseDePartida.TERMINADA) }
        assertEquals(1f, m.visibilidad, 0f)
        assertTrue(m.aceptaToques)
        assertTrue(m.irAlMenu())
        assertEquals(Pantalla.MENU, m.pantalla)
        assertFalse(m.jugando)
    }

    @Test fun `desde el final se puede jugar otra vez`() {
        val m = EstadoDeMenu()
        m.jugar()
        repeat(60) { m.avanzar(CUADRO, FaseDePartida.JUGANDO) }
        repeat(60) { m.avanzar(CUADRO, FaseDePartida.TERMINADA) }
        assertTrue(m.jugar())
        assertEquals(Pantalla.SALIENDO, m.pantalla)
        repeat(60) { m.avanzar(CUADRO, FaseDePartida.CALMA) }
        assertEquals(Pantalla.JUEGO, m.pantalla)
    }

    @Test fun `en juego no se puede ir al menu ni jugar`() {
        val m = EstadoDeMenu()
        m.jugar()
        repeat(60) { m.avanzar(CUADRO, FaseDePartida.JUGANDO) }
        assertFalse(m.irAlMenu())
        assertFalse(m.jugar())
    }
}

class PaginaDelMenuTest {
    @Test fun `empieza en la pagina principal`() {
        val m = EstadoDeMenu()
        assertEquals(PaginaDelMenu.PRINCIPAL, m.pagina)
        assertFalse(m.enAjustes)
    }

    @Test fun `abre y cierra los ajustes`() {
        val m = EstadoDeMenu()
        assertTrue(m.abrirAjustes())
        assertTrue(m.enAjustes)
        assertFalse(m.abrirAjustes())
        assertTrue(m.cerrarAjustes())
        assertFalse(m.enAjustes)
        assertFalse(m.cerrarAjustes())
    }

    @Test fun `jugar vuelve a la pagina principal`() {
        val m = EstadoDeMenu()
        m.abrirAjustes()
        assertTrue(m.jugar())
        assertEquals(PaginaDelMenu.PRINCIPAL, m.pagina)
        assertFalse(m.enAjustes)
    }

    @Test fun `no se abren los ajustes jugando`() {
        val m = EstadoDeMenu()
        m.jugar()
        while (m.pantalla == Pantalla.SALIENDO) m.avanzar(0.1f, FaseDePartida.CALMA)
        assertFalse(m.abrirAjustes())
    }

    @Test fun `el manual se abre desde ajustes y vuelve a ajustes`() {
        val m = EstadoDeMenu()
        assertFalse(m.abrirManual())
        assertTrue(m.abrirAjustes())
        assertTrue(m.abrirManual())
        assertEquals(PaginaDelMenu.MANUAL, m.pagina)
        assertTrue(m.enManual)
        assertFalse(m.enAjustes)
        assertFalse(m.abrirManual())
        assertFalse(m.abrirAjustes())
        assertFalse(m.cerrarAjustes())
        assertTrue(m.cerrarManual())
        assertEquals(PaginaDelMenu.AJUSTES, m.pagina)
        assertTrue(m.enAjustes)
        assertFalse(m.enManual)
        assertFalse(m.cerrarManual())
        assertTrue(m.cerrarAjustes())
        assertEquals(PaginaDelMenu.PRINCIPAL, m.pagina)
    }

    @Test fun `jugar desde el manual no es posible y el menu vuelve al principal`() {
        val m = EstadoDeMenu()
        m.abrirAjustes()
        m.abrirManual()
        assertTrue(m.aceptaToques)
        assertTrue(m.jugar())
        assertEquals(PaginaDelMenu.PRINCIPAL, m.pagina)
        assertFalse(m.enManual)
    }

    @Test fun `los puntajes se abren desde el principal y vuelven`() {
        val m = EstadoDeMenu()
        assertFalse(m.enPuntajes)
        assertFalse(m.cerrarPuntajes())
        assertTrue(m.abrirPuntajes())
        assertEquals(PaginaDelMenu.PUNTAJES, m.pagina)
        assertTrue(m.enPuntajes)
        assertFalse(m.enAjustes)
        assertFalse(m.abrirPuntajes())
        assertFalse(m.abrirAjustes())
        assertTrue(m.cerrarPuntajes())
        assertEquals(PaginaDelMenu.PRINCIPAL, m.pagina)
        assertFalse(m.enPuntajes)
    }

    @Test fun `los puntajes no se abren desde ajustes ni jugando`() {
        val m = EstadoDeMenu()
        m.abrirAjustes()
        assertFalse(m.abrirPuntajes())
        m.cerrarAjustes()
        m.jugar()
        while (m.pantalla == Pantalla.SALIENDO) m.avanzar(0.1f, FaseDePartida.CALMA)
        assertFalse(m.abrirPuntajes())
        assertFalse(m.enPuntajes)
    }
}
