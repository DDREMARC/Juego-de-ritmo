package com.dremarc.juegoderitmo

import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private const val CUADRO = 1f / 60f
private val PLANO = FloatArray(DetectorDeGolpes.PUNTOS_DE_ESPECTRO) { 0.5f }

private class Azar(var semilla: Int = 12345) {
    fun siguiente(): Float {
        semilla = semilla xor (semilla shl 13)
        semilla = semilla xor (semilla ushr 17)
        semilla = semilla xor (semilla shl 5)
        return (semilla ushr 8) / 16777216f
    }
}

private fun correrTerreno(
    mundo: MundoLateral,
    segundos: Float,
    graves: (Float) -> Float,
    agudos: (Float) -> Float,
    golpesPorSegundo: Float = 2f,
    alCuadro: (MundoLateral) -> Unit = {},
) {
    val azar = Azar(99)
    var t = 0f
    repeat((segundos * 60).toInt()) {
        val golpe = azar.siguiente() < golpesPorSegundo * CUADRO
        mundo.avanzar(CUADRO, true, 40f, graves(t), agudos(t), PLANO, golpe, 0.7f)
        alCuadro(mundo)
        t += CUADRO
    }
}

class TerrenoDeOlaTest {
    @Test fun `el terreno nace junto a los hilos y con el mismo ritmo`() {
        val mundo = MundoLateral()
        correrTerreno(mundo, 20f, { 1f }, { 0.5f })
        assertTrue(mundo.perfil.cantidad > 20)
        assertEquals(mundo.inferior.cantidad, mundo.perfil.cantidad)
        for (i in 0 until mundo.perfil.cantidad) assertEquals(mundo.inferior.x(i), mundo.perfil.x(i), 1e-5f)
    }

    @Test fun `siempre hay un pasillo ancho entre el suelo y el techo y dentro de la pantalla`() {
        for (intensidad in listOf(0f, 0.5f, 1f)) {
            val mundo = MundoLateral()
            mundo.intensidad = intensidad
            val azar = Azar(7)
            correrTerreno(mundo, 60f, { azar.siguiente() }, { azar.siguiente() }, 3f) { m ->
                for (i in 0 until m.perfil.cantidad) {
                    val hueco = m.perfil.techo(i) - m.perfil.suelo(i)
                    assertTrue("hueco $hueco con intensidad $intensidad", hueco >= 0.21f)
                    assertTrue(m.perfil.suelo(i) >= 0f && m.perfil.techo(i) <= 1f)
                }
            }
        }
    }

    @Test fun `los agudos empujan el terreno arriba y los graves lo bajan`() {
        fun centroFinal(graves: Float, agudos: Float): Float {
            val mundo = MundoLateral()
            correrTerreno(mundo, 5f, { t -> if (t < 0.3f) 1f else graves }, { t -> if (t < 0.3f) 1f else agudos }, 0f)
            val i = mundo.perfil.cantidad - 1
            return (mundo.perfil.suelo(i) + mundo.perfil.techo(i)) / 2f
        }
        val arriba = centroFinal(0.05f, 1f)
        val abajo = centroFinal(1f, 0.05f)
        assertTrue("$arriba vs $abajo", arriba > abajo + 0.2f)
    }

    @Test fun `el terreno nunca sube mas rapido de lo que puede seguir la ola`() {
        val mundo = MundoLateral()
        val azar = Azar(5)
        var vistos = 0
        correrTerreno(mundo, 90f, { if (azar.siguiente() > 0.5f) 1f else 0.05f }, { if (azar.siguiente() > 0.5f) 1f else 0.05f }, 0f) { m ->
            for (i in 1 until m.perfil.cantidad) {
                val dt = (m.perfil.x(i) - m.perfil.x(i - 1)) / MundoLateral.VELOCIDAD
                if (dt <= 1e-4f) continue
                val c1 = (m.perfil.suelo(i) + m.perfil.techo(i)) / 2f
                val c0 = (m.perfil.suelo(i - 1) + m.perfil.techo(i - 1)) / 2f
                val pendiente = abs(c1 - c0) / dt
                assertTrue("pendiente $pendiente", pendiente <= MundoLateral.PENDIENTE_DEL_TERRENO * MundoLateral.VELOCIDAD * 2.2f * 1.05f)
                vistos++
            }
        }
        assertTrue(vistos > 1000)
    }

    @Test fun `el terreno no tiene espinas aunque haya muchos golpes`() {
        val mundo = MundoLateral()
        correrTerreno(mundo, 20f, { 1f }, { 1f }, 6f)
        for (i in 0 until mundo.perfil.cantidad) {
            assertTrue(!mundo.perfil.espinaDeSuelo(i) && !mundo.perfil.espinaDeTecho(i))
        }
    }

    @Test fun `el terreno cambia de forma lineal sin picos entre vertices vecinos`() {
        val mundo = MundoLateral()
        val azar = Azar(21)
        var maximo = 0f
        correrTerreno(mundo, 60f, { if (azar.siguiente() > 0.5f) 1f else 0.05f }, { if (azar.siguiente() > 0.5f) 1f else 0.05f }, 4f) { m ->
            for (i in 2 until m.perfil.cantidad) {
                val a = (m.perfil.suelo(i - 2) + m.perfil.techo(i - 2)) / 2f
                val c = (m.perfil.suelo(i - 1) + m.perfil.techo(i - 1)) / 2f
                val d = (m.perfil.suelo(i) + m.perfil.techo(i)) / 2f
                maximo = maxOf(maximo, abs((d - c) - (c - a)))
            }
        }
        assertTrue("curvatura $maximo", maximo < 0.02f)
    }

    @Test fun `la ola sube mientras se sostiene y baja al soltar`() {
        val ola = Ola()
        ola.y = 0.5f
        repeat(30) { ola.avanzar(CUADRO, true, 0.5f) }
        assertEquals(0.75f, ola.y, 0.01f)
        assertTrue(ola.subiendo)
        repeat(30) { ola.avanzar(CUADRO, false, 0.5f) }
        assertEquals(0.5f, ola.y, 0.01f)
    }

    @Test fun `la ola no sale de la pantalla`() {
        val ola = Ola()
        repeat(300) { ola.avanzar(CUADRO, true, 0.5f) }
        assertEquals(1f, ola.y, 0f)
        repeat(600) { ola.avanzar(CUADRO, false, 0.5f) }
        assertEquals(0f, ola.y, 0f)
    }

    @Test fun `un jugador que sigue el centro del pasillo nunca choca en ninguna intensidad`() {
        for (intensidad in listOf(0f, 0.5f, 1f)) {
            for (semilla in listOf(1, 2, 3)) {
                val mundo = MundoLateral()
                mundo.intensidad = intensidad
                val ola = Ola()
                ola.y = 0.5f
                val azar = Azar(semilla * 31)
                val velocidad = MundoLateral.VELOCIDAD * mundo.aspecto
                var choques = 0
                var cuadros = 0
                correrTerreno(mundo, 180f, { if (azar.siguiente() > 0.5f) 1f else 0.05f }, { if (azar.siguiente() > 0.5f) 1f else 0.05f }, 2.5f) { m ->
                    if (m.perfil.cantidad > 3) {
                        val xMira = MundoLateral.X_JUGADOR + 0.03f
                        val objetivo = (m.perfil.sueloEn(xMira) + m.perfil.techoEn(xMira)) / 2f
                        ola.avanzar(CUADRO, ola.y < objetivo, velocidad)
                        val suelo = m.perfil.sueloEn(MundoLateral.X_JUGADOR)
                        val techo = m.perfil.techoEn(MundoLateral.X_JUGADOR)
                        if (cuadros > 120 && (ola.y - Ola.RADIO_GRANDE < suelo || ola.y + Ola.RADIO_GRANDE > techo)) choques++
                    }
                    cuadros++
                }
                assertEquals("intensidad $intensidad semilla $semilla", 0, choques)
            }
        }
    }

    @Test fun `una nave con inercia que sigue el centro del pasillo tampoco choca aunque se invierta la gravedad`() {
        for (intensidad in listOf(0f, 0.5f, 1f)) {
            for (semilla in listOf(1, 2, 3)) {
                val mundo = MundoLateral()
                mundo.intensidad = intensidad
                val ola = Ola()
                ola.inercia = true
                ola.y = 0.5f
                val azar = Azar(semilla * 17)
                val velocidad = MundoLateral.VELOCIDAD * mundo.aspecto
                var choques = 0
                var cuadros = 0
                correrTerreno(mundo, 180f, { if (azar.siguiente() > 0.5f) 1f else 0.05f }, { if (azar.siguiente() > 0.5f) 1f else 0.05f }, 2.5f) { m ->
                    if (m.perfil.cantidad > 3) {
                        if (cuadros % 900 == 600) ola.invertida = !ola.invertida
                        val xMira = MundoLateral.X_JUGADOR + 0.03f
                        val objetivo = (m.perfil.sueloEn(xMira) + m.perfil.techoEn(xMira)) / 2f
                        ola.avanzar(CUADRO, (ola.y < objetivo) != ola.invertida, velocidad)
                        val suelo = m.perfil.sueloEn(MundoLateral.X_JUGADOR)
                        val techo = m.perfil.techoEn(MundoLateral.X_JUGADOR)
                        if (cuadros > 120 && (ola.y - Ola.RADIO_GRANDE < suelo || ola.y + Ola.RADIO_GRANDE > techo)) choques++
                    }
                    cuadros++
                }
                assertEquals("intensidad $intensidad semilla $semilla", 0, choques)
            }
        }
    }

    @Test fun `la gravedad invertida cambia que hace el dedo`() {
        val ola = Ola()
        ola.invertida = true
        ola.y = 0.5f
        repeat(30) { ola.avanzar(CUADRO, true, 0.5f) }
        assertEquals(0.25f, ola.y, 0.01f)
        repeat(30) { ola.avanzar(CUADRO, false, 0.5f) }
        assertEquals(0.5f, ola.y, 0.01f)
    }
}
