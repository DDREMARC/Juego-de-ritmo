package com.dremarc.juegoderitmo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NotasDelMonigoteTest {
    private val cuadro = 1f / 60f

    private fun cuantosPinchos(vararg llegadas: Pair<Double, Boolean>): Pinchos {
        val p = Pinchos()
        for ((l, techo) in llegadas) p.agregar(l, techo)
        return p
    }

    private fun llegadaAlCruzar(desdeY: Float, haciaArriba: Boolean, nivelY: Float): Double {
        val n = NotasDelMonigote()
        n.soltar(0.0, desdeY, haciaArriba, 0)
        repeat(600) {
            n.avanzar(cuadro)
            val llego = if (haciaArriba) n.y(0) >= nivelY else n.y(0) <= nivelY
            if (llego) return n.llegada(0)
        }
        throw AssertionError("no cruza")
    }

    private fun correr(n: NotasDelMonigote, segundos: Float) {
        var t = 0f
        while (t < segundos) {
            n.avanzar(cuadro)
            t += cuadro
        }
    }

    @Test fun `gotea una nota cada tanto solo mientras se propulsa`() {
        val n = NotasDelMonigote()
        var soltadas = 0
        var t = 0f
        var tiempoMs = 0.0
        while (t < 1f) {
            if (n.alimentar(cuadro, true, tiempoMs, 0.5f, false, 0)) soltadas++
            tiempoMs += cuadro * 1000.0
            t += cuadro
        }
        val esperadas = 1f / NotasDelMonigote.SEGUNDOS_ENTRE_NOTAS
        assertTrue("soltadas $soltadas", soltadas.toFloat() in esperadas - 1.5f..esperadas + 1.5f)
        val otra = NotasDelMonigote()
        repeat(120) { assertFalse(otra.alimentar(cuadro, false, 0.0, 0.5f, false, 0)) }
        assertEquals(0, otra.cantidadViva())
    }

    @Test fun `la primera nota sale al instante al empezar a propulsar`() {
        val n = NotasDelMonigote()
        assertTrue(n.alimentar(cuadro, true, 0.0, 0.5f, false, 3))
        assertEquals(3, n.indice(0))
    }

    @Test fun `una nota cae hasta el suelo y estalla sin hacer nada`() {
        val n = NotasDelMonigote()
        n.soltar(0.0, 0.6f, false, 2)
        correr(n, 3f)
        assertEquals(0, n.cantidadViva())
        for (i in 0 until NotasDelMonigote.CAPACIDAD) assertEquals(NotasDelMonigote.LIBRE, n.estado(i))
    }

    @Test fun `con gravedad invertida las notas suben`() {
        val n = NotasDelMonigote()
        n.soltar(0.0, 0.5f, true, 0)
        n.avanzar(0.2f)
        assertTrue(n.y(0) > 0.5f)
    }

    @Test fun `las notas avanzan hacia adelante mas rapido que el mundo`() {
        val n = NotasDelMonigote()
        n.soltar(0.0, 0.6f, false, 0)
        n.avanzar(0.5f)
        assertTrue(n.llegada(0) > 500.0 * 1.5)
    }

    @Test fun `una nota rompe un pincho del suelo que le llega debajo`() {
        val n = NotasDelMonigote()
        val pinchos = cuantosPinchos(llegadaAlCruzar(0.5f, false, 0.28f) to false)
        n.soltar(0.0, 0.5f, false, 0)
        var rotos = 0
        repeat(120) {
            n.avanzar(cuadro)
            rotos += n.romperPinchos(pinchos)
        }
        assertEquals(1, rotos)
        assertTrue(pinchos.roto(0))
        assertTrue(pinchos.resuelto(0))
        assertEquals(1, n.rotas)
    }

    @Test fun `una nota que cae no rompe un pincho del techo`() {
        val n = NotasDelMonigote()
        val pinchos = cuantosPinchos(llegadaAlCruzar(0.5f, false, 0.28f) to true)
        n.soltar(0.0, 0.5f, false, 0)
        repeat(120) {
            n.avanzar(cuadro)
            n.romperPinchos(pinchos)
        }
        assertFalse(pinchos.roto(0))
        assertFalse(pinchos.resuelto(0))
    }

    @Test fun `con gravedad invertida las notas rompen los del techo y no los del suelo`() {
        val n = NotasDelMonigote()
        val l = llegadaAlCruzar(0.6f, true, 0.72f)
        val pinchos = cuantosPinchos(l to true, l + 10.0 to false)
        n.soltar(0.0, 0.6f, true, 0)
        repeat(120) {
            n.avanzar(cuadro)
            n.romperPinchos(pinchos)
        }
        assertTrue(pinchos.roto(0))
        assertFalse(pinchos.roto(1))
    }

    @Test fun `no rompe un pincho lejano en el tiempo`() {
        val n = NotasDelMonigote()
        val pinchos = cuantosPinchos(2000.0 to false)
        n.soltar(0.0, 0.5f, false, 0)
        repeat(120) {
            n.avanzar(cuadro)
            n.romperPinchos(pinchos)
        }
        assertFalse(pinchos.roto(0))
    }

    @Test fun `lo que se rompe se puede apagar por configuracion`() {
        val n = NotasDelMonigote(rompePinchos = false, rompeSeguidores = false, rompePares = false)
        val pinchos = cuantosPinchos(llegadaAlCruzar(0.5f, false, 0.28f) to false)
        n.soltar(0.0, 0.5f, false, 0)
        repeat(120) {
            n.avanzar(cuadro)
            assertEquals(0, n.romperPinchos(pinchos))
        }
        assertFalse(pinchos.roto(0))
    }

    @Test fun `por defecto los pares de circulos no se rompen y con la opcion si`() {
        val extension = 0.2f
        val centro = 0.5f
        fun intentar(rompe: Boolean): Boolean {
            val n = NotasDelMonigote(rompePares = rompe)
            val pinchos = Pinchos()
            pinchos.agregarPar(llegadaAlCruzar(0.7f, false, 0.55f), centro, extension)
            n.soltar(0.0, 0.7f, false, 0)
            repeat(120) {
                n.avanzar(cuadro)
                n.romperPinchos(pinchos)
            }
            return pinchos.roto(0)
        }
        assertFalse(NotasDelMonigote.ROMPE_PARES)
        assertFalse(intentar(false))
        assertTrue(intentar(true))
    }

    @Test fun `una nota rompe un seguidor que se cruza en su camino`() {
        val n = NotasDelMonigote()
        val seguidores = Seguidores()
        val s = seguidores.lista[0]
        s.llamar()
        var c = 0
        while (s.fase == FaseDelSeguidor.AUSENTE && c < 600) {
            s.avanzar(cuadro, 2.2f, MundoLateral.X_JUGADOR, 0.5f, 0.5f, false, true)
            c++
        }
        assertTrue(s.fase != FaseDelSeguidor.AUSENTE)
        n.soltar(((s.x - MundoLateral.X_JUGADOR) / 0.22f * 1000.0f).toDouble(), s.y + 0.02f, false, 0)
        val rotos = n.romperSeguidores(seguidores, 0.0, 0.22f, 2.2f, 0.5f)
        assertEquals(1, rotos)
        assertEquals(FaseDelSeguidor.AUSENTE, s.fase)
    }

    @Test fun `un seguidor lejos no se rompe`() {
        val n = NotasDelMonigote()
        val seguidores = Seguidores()
        val s = seguidores.lista[0]
        s.llamar()
        var c = 0
        while (s.fase == FaseDelSeguidor.AUSENTE && c < 600) {
            s.avanzar(cuadro, 2.2f, MundoLateral.X_JUGADOR, 0.5f, 0.5f, false, true)
            c++
        }
        n.soltar(((s.x - MundoLateral.X_JUGADOR) / 0.22f * 1000.0f).toDouble(), s.y + 0.4f, false, 0)
        assertEquals(0, n.romperSeguidores(seguidores, 0.0, 0.22f, 2.2f, 0.5f))
    }

    @Test fun `la reserva de notas es fija y reutiliza los huecos`() {
        val n = NotasDelMonigote()
        var cabidas = 0
        while (n.soltar(0.0, 0.7f, false, 0)) cabidas++
        assertEquals(NotasDelMonigote.CAPACIDAD, cabidas)
        correr(n, 3f)
        assertTrue(n.soltar(0.0, 0.7f, false, 0))
    }

    @Test fun `hay siete tonos con sus nombres`() {
        assertEquals(NotasDelMonigote.CANTIDAD_DE_TONOS, NotasDelMonigote.NOMBRES.size)
        assertEquals("do", NotasDelMonigote.NOMBRES[0])
        assertEquals("si", NotasDelMonigote.NOMBRES[6])
    }
}
