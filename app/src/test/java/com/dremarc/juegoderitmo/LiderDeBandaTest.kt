package com.dremarc.juegoderitmo

import org.junit.Assert.assertEquals
import org.junit.Test

class LiderDeBandaTest {
    private val golpes = BooleanArray(3)
    private val niveles = FloatArray(3)

    private fun correr(l: LiderDeBanda, segundos: Float, banda: Int, mediosAbiertos: Boolean = true) {
        var t = 0f
        while (t < segundos) {
            golpes.fill(false)
            golpes[banda] = ((t * 4).toInt() != ((t - 1f / 60f) * 4).toInt())
            niveles.fill(0.1f)
            niveles[banda] = 0.8f
            l.avanzar(1f / 60f, golpes, niveles, mediosAbiertos)
            t += 1f / 60f
        }
    }

    @Test
    fun empiezaEnGraves() {
        assertEquals(0, LiderDeBanda().banda)
    }

    @Test
    fun siguePorQuienGolpea() {
        val l = LiderDeBanda()
        correr(l, 2f, 2)
        assertEquals(2, l.banda)
        correr(l, 3f, 0)
        assertEquals(0, l.banda)
    }

    @Test
    fun mediosBloqueadaNuncaLidera() {
        val l = LiderDeBanda()
        correr(l, 3f, 1, false)
        assertEquals(true, l.banda != 1)
    }

    @Test
    fun siMediosSeCierraDejaDeLiderar() {
        val l = LiderDeBanda()
        correr(l, 3f, 1, true)
        assertEquals(1, l.banda)
        correr(l, 0.1f, 1, false)
        assertEquals(true, l.banda != 1)
    }

    @Test fun `ceder pone otra banda de lider y no vuelve de inmediato`() {
        val l = LiderDeBanda()
        golpes[0] = true
        repeat(30) { l.avanzar(1f / 60f, golpes, niveles, false) }
        golpes[0] = false
        assertEquals(0, l.banda)
        l.ceder(2)
        assertEquals(2, l.banda)
        l.avanzar(1f / 60f, golpes, niveles, false)
        assertEquals(2, l.banda)
    }
}
