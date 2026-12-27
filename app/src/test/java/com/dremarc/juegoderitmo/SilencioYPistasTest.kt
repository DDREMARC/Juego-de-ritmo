package com.dremarc.juegoderitmo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SilencioYPistasTest {
    private val espectro = FloatArray(DetectorDeGolpes.PUNTOS_DE_ESPECTRO) { 0.5f }
    private val cuadro = 1f / 60f

    private fun avanzar(p: Partida, activo: Boolean, cuadros: Int, golpeCada: Int = 0) {
        repeat(cuadros) {
            val golpe = golpeCada > 0 && it % golpeCada == 0
            p.avanzar(cuadro, activo, if (golpe) 1f else 0f, golpe, espectro)
        }
    }

    @Test fun `sin musica el orbe sigue al dedo y no pasa nada mas`() {
        val p = Partida(MundoLateral())
        avanzar(p, true, 60)
        val tiempo = p.tiempoMs
        val vertices = p.vertices
        p.mover(0.9f)
        avanzar(p, false, 120)
        assertEquals(0.9f, p.jugadorY, 0.02f)
        assertEquals(tiempo, p.tiempoMs, 0.0)
        assertEquals(vertices, p.vertices)
        assertFalse(p.choqueAhora)
        assertEquals(FaseDePartida.CALMA, p.fase)
    }

    @Test fun `sin musica en pleno juego nada nace ni se pierde vida y se puede mover`() {
        val p = Partida(MundoLateral())
        p.conPortal = false
        var cuadros = 0
        while (p.cantidadDeObstaculos == 0 && cuadros < 60 * 40) {
            p.avanzar(cuadro, true, if (cuadros % 30 == 0) 1f else 0f, cuadros % 30 == 0, espectro)
            cuadros++
        }
        assertEquals(FaseDePartida.JUGANDO, p.fase)
        assertTrue(p.cantidadDeObstaculos > 0)
        val tiempo = p.tiempoMs
        val vertices = p.vertices
        val obstaculos = p.cantidadDeObstaculos
        val puntos = p.puntos
        p.mover(0.1f)
        avanzar(p, false, 60 * 20)
        assertEquals(0.1f, p.jugadorY, 0.02f)
        p.mover(0.8f)
        avanzar(p, false, 60 * 5)
        assertEquals(0.8f, p.jugadorY, 0.02f)
        assertEquals(tiempo, p.tiempoMs, 0.0)
        assertEquals(vertices, p.vertices)
        assertEquals(obstaculos, p.cantidadDeObstaculos)
        assertEquals(puntos, p.puntos)
        assertFalse(p.choqueAhora)
        assertEquals(FaseDePartida.JUGANDO, p.fase)
    }

    @Test fun `sin musica la ola se mueve con el dedo sin dano`() {
        val p = Partida(MundoLateral())
        p.modo.empezarEn(Escena.OLA)
        val vertices = p.vertices
        p.sostenido = true
        avanzar(p, false, 30)
        assertTrue(p.ola.y > 0.55f)
        p.sostenido = false
        avanzar(p, false, 300)
        assertEquals(0f, p.ola.y, 0.01f)
        assertEquals(vertices, p.vertices)
        assertFalse(p.choqueAhora)
        assertEquals(FaseDePartida.CALMA, p.fase)
    }

    @Test fun `sin musica el monigote salta y cae sin dano`() {
        val p = Partida(MundoLateral())
        p.modo.empezarEn(Escena.MONIGOTE)
        avanzar(p, false, 5)
        assertTrue(p.saltar())
        avanzar(p, false, 10)
        assertTrue(p.monigote.y > Monigote.SUELO_Y)
        avanzar(p, false, 120)
        assertEquals(Monigote.SUELO_Y, p.monigote.y, 0.001f)
        assertEquals(Partida.VERTICES_INICIALES, p.vertices)
    }

    @Test fun `al empezar la partida la ola y el monigote se mueven sin enemigos`() {
        val ola = Partida(MundoLateral())
        ola.modo.empezarEn(Escena.OLA)
        ola.reiniciar()
        ola.sostenido = true
        avanzar(ola, true, 30)
        assertEquals(FaseDePartida.CALMA, ola.fase)
        assertTrue(ola.ola.y > 0.55f)
        assertEquals(0, ola.cantidadDeObstaculos)

        val mono = Partida(MundoLateral())
        mono.modo.empezarEn(Escena.MONIGOTE)
        mono.reiniciar()
        assertTrue(mono.saltar())
        avanzar(mono, true, 10)
        assertEquals(FaseDePartida.CALMA, mono.fase)
        assertTrue(mono.monigote.y > Monigote.SUELO_Y)
        assertEquals(0, mono.pinchos.cantidad)
    }

    @Test fun `el texto del arranque dice preparando el ritmo`() {
        assertTrue(TEXTO_PREPARANDO.startsWith("Preparando el ritmo"))
        assertFalse(TEXTO_PREPARANDO.contains("Buscando"))
    }

    @Test fun `cada pista se muestra solo la primera vez y no se repite`() {
        val puente = PuenteFalso()
        val pistas = PistasDeModo(puente)
        assertTrue(pistas.mostrar(ClavesDePista.OLA))
        assertTrue(pistas.mostrar(ClavesDePista.OLA))
        assertTrue(ClavesDePista.OLA in puente.pistasVistas)
        assertFalse(pistas.mostrar(null))
        assertFalse(pistas.mostrar(ClavesDePista.OLA))
        assertTrue(pistas.mostrar(ClavesDePista.NAVE))
        assertFalse(pistas.mostrar(null))
        assertFalse(pistas.mostrar(ClavesDePista.NAVE))
    }

    @Test fun `una pista ya guardada de antes no vuelve a salir tras reabrir la app`() {
        val puente = PuenteFalso()
        puente.pistasVistas.add(ClavesDePista.PIANO)
        val pistas = PistasDeModo(puente)
        assertFalse(pistas.mostrar(ClavesDePista.PIANO))
        assertFalse(pistas.mostrar(ClavesDePista.PIANO))
        assertTrue(pistas.mostrar(ClavesDePista.MONIGOTE))
        val reabierta = PistasDeModo(puente)
        assertFalse(reabierta.mostrar(ClavesDePista.MONIGOTE))
        assertEquals(setOf(ClavesDePista.PIANO, ClavesDePista.MONIGOTE), puente.pistasVistas)
    }

    @Test fun `el aviso se centra en la pantalla sin pisar la vida ni el panel`() {
        val centro = 500f
        assertEquals(100f, Disposicion.inicioDelAvisoCentrado(centro, 100f, 900f, 120f), 0.001f)
        assertEquals(800f, Disposicion.anchoDelAvisoCentrado(centro, 100f, 900f, 120f), 0.001f)
        assertEquals(300f, Disposicion.inicioDelAvisoCentrado(centro, 100f, 700f, 120f), 0.001f)
        assertEquals(400f, Disposicion.anchoDelAvisoCentrado(centro, 100f, 700f, 120f), 0.001f)
        assertEquals(440f, Disposicion.inicioDelAvisoCentrado(centro, 400f, 560f, 120f), 0.001f)
        assertEquals(120f, Disposicion.anchoDelAvisoCentrado(centro, 400f, 560f, 120f), 0.001f)
        assertEquals(400f, Disposicion.inicioDelAvisoCentrado(centro, 400f, 540f, 120f), 0.001f)
        assertEquals(140f, Disposicion.anchoDelAvisoCentrado(centro, 400f, 540f, 120f), 0.001f)
    }
}
