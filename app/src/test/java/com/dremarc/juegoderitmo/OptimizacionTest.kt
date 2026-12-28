package com.dremarc.juegoderitmo

import java.util.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class OptimizacionTest {
    @Test fun `el porcentaje del registro coincide con contar la mascara`() {
        val r = Random(11)
        for (dur in longArrayOf(0L, 1L, 999L, 1000L, 1001L, 37_500L, 240_000L, 1_800_000L)) {
            val reg = RegistroDeNotas()
            reg.iniciar(dur)
            assertEquals(esperado(reg, dur), reg.porcentaje())
            for (paso in 0 until 400) {
                reg.alPosicion(r.nextInt(300_000).toLong() - 1000L)
                if (paso % 7 == 0) reg.onHit(r.nextInt(300_000).toLong(), r.nextInt(3))
                assertEquals("dur=$dur paso=$paso", esperado(reg, dur), reg.porcentaje())
            }
            for (s in 0..(dur / 1000L)) reg.alPosicion(s * 1000L)
            assertEquals(esperado(reg, dur), reg.porcentaje())
        }
    }

    private fun esperado(reg: RegistroDeNotas, dur: Long): Int =
        FusionDeNotas.porcentaje(reg.mascaraCopia(), reg.duracionMs.toInt())

    @Test fun `la memoria en grabacion da el mismo porcentaje que la mascara`() {
        val mem = MemoriaDeLaCancion({ null }, { it.run() })
        val ficha = FichaDeMusica("Tema", "Yo", "app", 60_000L, 0L, true)
        val golpes = BooleanArray(3)
        for (p in 0 until 30_000 step 20) {
            mem.avanzar(ficha.copy(posicionMs = p.toLong()), p.toLong(), true, true, 0f, golpes, false, p.toDouble(), null)
        }
        assertEquals(50, mem.porcentajeCapturado)
    }

    @Test fun `el texto de calma se reusa mientras no cambian los datos`() {
        val c = TextoDeCalmaEnCache()
        val a = c.de(Escena.PRIMERA_PERSONA, 40, false)
        assertEquals(textoDeCalma(Escena.PRIMERA_PERSONA, 40, false), a)
        assertSame(a, c.de(Escena.PRIMERA_PERSONA, 40, false))
        assertEquals(textoDeCalma(Escena.PRIMERA_PERSONA, 41, false), c.de(Escena.PRIMERA_PERSONA, 41, false))
        assertEquals(textoDeCalma(Escena.OLA, 41, false), c.de(Escena.OLA, 41, false))
        assertEquals(textoDeCalma(Escena.OLA, 41, true), c.de(Escena.OLA, 41, true))
        assertEquals(textoDeCalma(Escena.ORBE, -1, false), c.de(Escena.ORBE, -1, false))
    }
}
