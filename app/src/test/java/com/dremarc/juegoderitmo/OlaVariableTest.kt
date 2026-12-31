package com.dremarc.juegoderitmo

import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

private const val CUADRO_DE_OLA = 1f / 60f

class OlaVariableTest {
    @Test fun `el tamano normal es pequeno y la intensidad ya no lo cambia`() {
        val t = TamanoDeLaOla()
        assertFalse(t.grande)
        assertEquals(Ola.RADIO, t.radio, 1e-6f)
        repeat(600) { t.avanzar(CUADRO_DE_OLA) }
        assertEquals(Ola.RADIO, t.radio, 1e-6f)
    }

    @Test fun `agrandar crece suave hasta el grande y vuelve a pequeno al acabar el tiempo`() {
        val t = TamanoDeLaOla()
        t.agrandar(2f)
        var previo = t.radio
        var salto = 0f
        repeat(60 * 3) {
            t.avanzar(CUADRO_DE_OLA)
            salto = maxOf(salto, abs(t.radio - previo))
            previo = t.radio
            assertTrue(t.radio >= Ola.RADIO - 1e-5f && t.radio <= Ola.RADIO_GRANDE + 1e-5f)
        }
        assertFalse(t.grande)
        assertTrue("salto $salto", salto < 0.002f)
        t.agrandar(5f)
        repeat(60 * 2) { t.avanzar(CUADRO_DE_OLA) }
        assertTrue(t.grande)
        assertEquals(Ola.RADIO_GRANDE, t.radio, 0.001f)
        repeat(60 * 6) { t.avanzar(CUADRO_DE_OLA) }
        assertEquals(Ola.RADIO, t.radio, 0.001f)
        t.agrandar(5f)
        t.reiniciar()
        assertFalse(t.grande)
        assertEquals(Ola.RADIO, t.radio, 1e-6f)
    }

    @Test fun `la ola grande cabe en el pasillo mas estrecho con holgura`() {
        val estrecho = 2f * MundoLateral.MITAD_DEL_TERRENO_DURO
        assertTrue(estrecho >= 2f * Ola.RADIO_GRANDE + 0.15f)
    }

    @Test fun `la velocidad no sube si la cancion no se reconoce`() {
        val r = RitmoDeLaOla()
        repeat(60 * 30) { r.avanzar(CUADRO_DE_OLA, false, 170.0, 1f) }
        assertEquals(1f, r.factor, 1e-5f)
    }

    @Test fun `al reconocer la cancion la velocidad sube con el ritmo hasta un tope`() {
        val lenta = RitmoDeLaOla()
        val rapida = RitmoDeLaOla()
        repeat(60 * 30) {
            lenta.avanzar(CUADRO_DE_OLA, true, 75.0, 0.1f)
            rapida.avanzar(CUADRO_DE_OLA, true, 180.0, 1f)
        }
        assertTrue(lenta.factor > 1f)
        assertTrue(rapida.factor > lenta.factor)
        assertTrue(rapida.factor <= RitmoDeLaOla.MAXIMO + 1e-5f)
        assertEquals(RitmoDeLaOla.MAXIMO, rapida.factor, 0.01f)
    }

    @Test fun `el desplazamiento del pasillo empieza centrado y no se mueve al principio`() {
        val d = DesplazamientoDelPasillo()
        repeat((DesplazamientoDelPasillo.SEGUNDOS_DE_INICIO * 60).toInt() - 2) { d.avanzar(CUADRO_DE_OLA, 0.5f, it % 20 == 0, 0.5f) }
        assertEquals(0f, d.valor, 0f)
    }

    @Test fun `el desplazamiento nunca pasa de la amplitud ni de la velocidad maxima y cambia de verdad`() {
        for (semilla in listOf(1, 7, 99, 12345)) {
            for (velocidad in listOf(0.35f, 0.48f, 0.7f)) {
                val d = DesplazamientoDelPasillo(semilla)
                var previo = 0f
                var minimo = 0f
                var maximo = 0f
                var cambiosDeSentido = 0
                var sentido = 0
                repeat(60 * 240) { i ->
                    val intensidad = if ((i / 1500) % 2 == 0) 0.2f else 0.8f
                    d.avanzar(CUADRO_DE_OLA, velocidad, i % 30 == 0, intensidad)
                    val dv = d.valor - previo
                    assertTrue("rapido ${abs(dv) / CUADRO_DE_OLA} con $velocidad", abs(dv) <= DesplazamientoDelPasillo.MAXIMO_FRACCION_DE_LA_VELOCIDAD * velocidad * CUADRO_DE_OLA + 1e-6f)
                    assertTrue(abs(d.valor) <= DesplazamientoDelPasillo.AMPLITUD + 1e-6f)
                    if (dv != 0f) {
                        val s = if (dv > 0f) 1 else -1
                        if (sentido != 0 && s != sentido) cambiosDeSentido++
                        sentido = s
                    }
                    minimo = minOf(minimo, d.valor)
                    maximo = maxOf(maximo, d.valor)
                    previo = d.valor
                }
                assertTrue("sube y baja $minimo $maximo", minimo < -0.05f && maximo > 0.05f)
                assertTrue("cambios $cambiosDeSentido", cambiosDeSentido >= 20)
            }
        }
    }

    @Test fun `con la misma semilla el desplazamiento es igual y con otra distinta no`() {
        val a = DesplazamientoDelPasillo(5)
        val b = DesplazamientoDelPasillo(5)
        val c = DesplazamientoDelPasillo(6)
        var iguales = true
        var distintos = false
        repeat(60 * 60) { i ->
            a.avanzar(CUADRO_DE_OLA, 0.5f, i % 30 == 0, 0.4f)
            b.avanzar(CUADRO_DE_OLA, 0.5f, i % 30 == 0, 0.4f)
            c.avanzar(CUADRO_DE_OLA, 0.5f, i % 30 == 0, 0.4f)
            if (a.valor != b.valor) iguales = false
            if (a.valor != c.valor) distintos = true
        }
        assertTrue(iguales)
        assertTrue(distintos)
    }

    @Test fun `el terreno desplazado siempre deja un hueco pasable con tiempo para reaccionar y cabe la ola grande`() {
        for (intensidad in listOf(0f, 0.5f, 1f)) {
            for (semilla in listOf(3, 4)) {
                val mundo = MundoLateral()
                mundo.intensidad = intensidad
                var t = 0f
                var estado = semilla * 7919
                fun azar(): Float {
                    estado = estado xor (estado shl 13)
                    estado = estado xor (estado ushr 17)
                    estado = estado xor (estado shl 5)
                    return (estado ushr 8) / 16777216f
                }
                val plano = FloatArray(DetectorDeGolpes.PUNTOS_DE_ESPECTRO) { 0.5f }
                var maxPendiente = 0f
                var desplazado = false
                repeat(60 * 180) {
                    val golpe = azar() < 2.5f * CUADRO_DE_OLA
                    mundo.avanzar(CUADRO_DE_OLA, true, 40f, azar(), azar(), plano, golpe, 0.7f)
                    t += CUADRO_DE_OLA
                    val p = mundo.perfil
                    val vv = mundo.velocidad * mundo.aspecto
                    for (i in 0 until p.cantidad) {
                        assertTrue(p.techo(i) - p.suelo(i) >= 2f * Ola.RADIO_GRANDE + 0.15f)
                        assertTrue(p.suelo(i) >= 0f && p.techo(i) <= 1f)
                    }
                    for (i in 0 until p.cantidad - 1) {
                        val dt = (p.x(i + 1) - p.x(i)) / mundo.velocidad
                        if (dt < 0.01f) continue
                        val c0 = (p.suelo(i) + p.techo(i)) / 2f
                        val c1 = (p.suelo(i + 1) + p.techo(i + 1)) / 2f
                        maxPendiente = maxOf(maxPendiente, abs(c1 - c0) / dt / vv)
                    }
                    if (abs(mundo.pasillo.valor) > 0.03f) desplazado = true
                }
                assertTrue("pendiente $maxPendiente", maxPendiente < 0.95f)
                assertTrue(desplazado)
            }
        }
    }
}
