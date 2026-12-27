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
    @Test fun `sin musica jugando el mundo sigue moviendose tranquilo sin puntuar ni hacer dano`() {
        val oido = OidoFalso()
        val ciclo = CicloDelMundo(oido, { false }, { 7 })
        ciclo.jugando = true
        repeat(300) { ciclo.avanzar(1f / 60f, it * 16.67) }
        assertTrue(ciclo.mundo.desplazamiento > 0.5f)
        assertEquals(0.0, ciclo.partida.tiempoMs, 0.0)
        assertEquals(Partida.VERTICES_INICIALES, ciclo.partida.vertices)
        assertEquals(FaseDePartida.CALMA, ciclo.partida.fase)
        assertEquals(0, ciclo.totalGolpes)
        assertEquals(Estado.NADA_SUENA, ciclo.estado)
    }

    @Test fun `con volumen en cero lo dice`() {
        val ciclo = CicloDelMundo(OidoFalso(), { true }, { 0 })
        repeat(300) { ciclo.avanzar(1f / 60f, it * 16.67) }
        assertEquals(Estado.VOLUMEN_EN_CERO, ciclo.estado)
    }

    @Test fun `cuando no hay lectura el mundo sigue tranquilo y la partida no avanza`() {
        val oido = OidoFalso().apply { siguiente = null }
        val ciclo = CicloDelMundo(oido, { true }, { 7 })
        ciclo.jugando = true
        repeat(60) { ciclo.avanzar(1f / 60f, it * 16.67) }
        assertTrue(ciclo.mundo.desplazamiento > 0.1f)
        assertEquals(0.0, ciclo.partida.tiempoMs, 0.0)
    }

    @Test fun `en el menu el mundo se mueve tranquilo aunque no haya audio ni musica`() {
        val oido = OidoFalso().apply { siguiente = null }
        val ciclo = CicloDelMundo(oido, { false }, { 7 })
        repeat(60 * 5) { ciclo.avanzar(1f / 60f, it * 16.67) }
        assertTrue(ciclo.mundo.desplazamiento > 0.5f)
        assertTrue(ciclo.mundo.inferior.cantidad > 5)
        assertEquals(0.0, ciclo.partida.tiempoMs, 0.0)
        assertEquals(Partida.VERTICES_INICIALES, ciclo.partida.vertices)
    }

    @Test fun `en el menu nada puntua ni hace dano aunque suene el ritmo`() {
        val oido = OidoFalso()
        val ciclo = CicloDelMundo(oido, { true }, { 7 })
        var hora = 0.0
        var muestra = 0
        repeat(60 * 20) {
            val desdeElGolpe = muestra % 22050
            oido.siguiente = if (desdeElGolpe < 22050 - 1024) bombo(desdeElGolpe) else bombo(0)
            ciclo.avanzar(1f / 60f, hora)
            hora += 1000.0 / 60
            muestra += 735
        }
        assertTrue(ciclo.mundo.desplazamiento > 1f)
        assertEquals(0.0, ciclo.partida.tiempoMs, 0.0)
        assertEquals(0, ciclo.partida.cantidadDeObstaculos)
        assertEquals(0, ciclo.partida.esquivadas)
    }

    @Test fun `al empezar la partida corre desde cero con el mismo mundo`() {
        val oido = OidoFalso()
        val ciclo = CicloDelMundo(oido, { true }, { 7 })
        var hora = 0.0
        var muestra = 0
        fun cuadro() {
            val desdeElGolpe = muestra % 22050
            oido.siguiente = if (desdeElGolpe < 22050 - 1024) bombo(desdeElGolpe) else bombo(0)
            ciclo.avanzar(1f / 60f, hora)
            hora += 1000.0 / 60
            muestra += 735
        }
        repeat(60 * 5) { cuadro() }
        val desplazamiento = ciclo.mundo.desplazamiento
        ciclo.empezarPartida()
        ciclo.jugando = true
        repeat(60 * 3) { cuadro() }
        assertTrue(ciclo.partida.tiempoMs > 2500.0)
        assertTrue(ciclo.mundo.desplazamiento > desplazamiento)
        assertEquals(Partida.VERTICES_INICIALES, ciclo.partida.vertices)
    }

    @Test fun `al volver al menu no quedan obstaculos y se sigue en el mismo modo`() {
        val oido = OidoFalso()
        val ciclo = CicloDelMundo(oido, { true }, { 7 })
        ciclo.jugando = true
        ciclo.partida.modo.forzarCambio()
        repeat(60 * 3) { ciclo.avanzar(1f / 60f, it * 16.67) }
        assertEquals(1f, ciclo.partida.modo.mezcla, 0f)
        ciclo.empezarPartida()
        ciclo.jugando = false
        assertEquals(0, ciclo.partida.cantidadDeObstaculos)
        repeat(60 * 3) { ciclo.avanzar(1f / 60f, 4000.0 + it * 16.67) }
        assertEquals(1f, ciclo.partida.modo.mezcla, 0f)
        assertEquals(0, ciclo.partida.cantidadDeObstaculos)
    }

    @Test fun `si cambia la tasa de muestreo se vuelve a afinar sin romper nada`() {
        val oido = object : FuenteDeAudio {
            override var tasaDeMuestreoHz = 44100
            override fun abrir() = true
            override fun leer(): IntArray? = IntArray(1024) { (50 * sin(it * 0.3)).roundToInt() }
            override fun cerrar() {}
        }
        val ciclo = CicloDelMundo(oido, { true }, { 7 })
        repeat(30) { ciclo.avanzar(1f / 60f, it * 16.67) }
        oido.tasaDeMuestreoHz = 48000
        repeat(30) { ciclo.avanzar(1f / 60f, 600 + it * 16.67) }
        assertTrue(ciclo.mundo.desplazamiento > 0f)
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
