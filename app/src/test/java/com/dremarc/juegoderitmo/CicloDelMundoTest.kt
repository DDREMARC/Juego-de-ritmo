package com.dremarc.juegoderitmo

import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.sin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private class OidoFalso(override val tasaDeMuestreoHz: Int = 44100) : FuenteDeAudio {
    var siguiente: IntArray? = IntArray(1024)
    override fun abrir() = true
    override fun leer() = siguiente
    override fun cerrar() {}
}

private fun bombo(desdeMuestra: Int): IntArray = IntArray(1024) {
    val t = (desdeMuestra + it) / 44100.0
    (120 * sin(2 * PI * 60 * t) * exp(-t / 0.05)).roundToInt()
}

class CicloDelMundoTest {
    @Test fun `sin musica el mundo no se mueve`() {
        val oido = OidoFalso()
        val ciclo = CicloDelMundo(oido, { false }, { 7 })
        repeat(300) { ciclo.avanzar(1f / 60f, it * 16.67) }
        assertEquals(0f, ciclo.mundo.desplazamiento, 0f)
        assertEquals(0, ciclo.totalGolpes)
        assertEquals(Estado.NADA_SUENA, ciclo.estado)
    }

    @Test fun `con volumen en cero lo dice`() {
        val ciclo = CicloDelMundo(OidoFalso(), { true }, { 0 })
        repeat(300) { ciclo.avanzar(1f / 60f, it * 16.67) }
        assertEquals(Estado.VOLUMEN_EN_CERO, ciclo.estado)
    }

    @Test fun `cuando no hay lectura el mundo se queda quieto`() {
        val oido = OidoFalso().apply { siguiente = null }
        val ciclo = CicloDelMundo(oido, { true }, { 7 })
        repeat(60) { ciclo.avanzar(1f / 60f, it * 16.67) }
        assertEquals(0f, ciclo.mundo.desplazamiento, 0f)
    }

    @Test fun `con un bombo cada medio segundo cuenta golpes y mueve el mundo`() {
        val oido = OidoFalso()
        val ciclo = CicloDelMundo(oido, { true }, { 7 })
        var hora = 0.0
        var muestra = 0
        repeat(60 * 6) { cuadro ->
            val desdeElGolpe = (muestra % 22050)
            oido.siguiente = if (desdeElGolpe < 22050 - 1024) bombo(desdeElGolpe) else bombo(0)
            ciclo.avanzar(1f / 60f, hora)
            hora += 1000.0 / 60
            muestra += 735
        }
        assertTrue("golpes ${ciclo.totalGolpes}", ciclo.totalGolpes in 10..13)
        assertTrue(ciclo.mundo.desplazamiento > 1f)
        assertTrue(ciclo.datos.contains("golpes"))
        assertEquals(Estado.OYENDO, ciclo.estado)
    }
}
