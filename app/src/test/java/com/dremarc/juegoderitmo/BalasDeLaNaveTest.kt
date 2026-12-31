package com.dremarc.juegoderitmo

import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

private const val CUADRO_NAVE = 1f / 60f
private val ESPECTRO_NAVE = FloatArray(DetectorDeGolpes.PUNTOS_DE_ESPECTRO) { 0.5f }

private class AzarNave(var semilla: Int) {
    fun siguiente(): Float {
        semilla = semilla xor (semilla shl 13)
        semilla = semilla xor (semilla ushr 17)
        semilla = semilla xor (semilla shl 5)
        return (semilla ushr 8) / 16777216f
    }
}

private class SimulacionDeNave(val semilla: Int, val intensidad: Float, val factorDeVelocidad: Float, val periodoMs: Double = 500.0) {
    val mundo = MundoLateral()
    val ola = Ola()
    val balas = BalasDeLaNave(semilla * 7 + 1)
    private val azar = AzarNave(semilla * 31 + 5)
    var tiempoMs = 0.0
    var murosGolpeados = 0
    var balasGolpeadas = 0
    var compuertasEsquivadas = 0
    var invertida = false
    private var planMs = Double.NaN
    private var ultimaMs = Double.NEGATIVE_INFINITY

    init {
        mundo.intensidad = intensidad
        mundo.factorDeVelocidad = factorDeVelocidad
        ola.inercia = true
        ola.y = 0.5f
    }

    val velocidadVertical: Float
        get() = mundo.velocidad * mundo.aspecto

    fun correr(segundos: Float) {
        val cuadros = (segundos * 60).toInt()
        for (c in 0 until cuadros) {
            val golpe = azar.siguiente() < 2f * CUADRO_NAVE
            mundo.avanzar(CUADRO_NAVE, true, 40f, 0.3f + 0.7f * azar.siguiente(), 0.3f + 0.7f * azar.siguiente(), ESPECTRO_NAVE, golpe, 0.7f)
            tiempoMs += CUADRO_NAVE * 1000.0
            ola.tamano.agrandar(1f)
            ola.tamano.avanzar(CUADRO_NAVE)
            if (c > 0 && c % 1500 == 1200) ola.invertida = !ola.invertida
            val xMira = MundoLateral.X_JUGADOR + 0.03f
            val delCentro = (mundo.perfil.sueloEn(xMira) + mundo.perfil.techoEn(xMira)) / 2f
            val delHueco = balas.objetivoY(MundoLateral.X_JUGADOR)
            val bajo = max(mundo.perfil.sueloEn(MundoLateral.X_JUGADOR), mundo.perfil.sueloEn(xMira + 0.03f)) + Ola.RADIO_GRANDE + 0.015f
            val alto = min(mundo.perfil.techoEn(MundoLateral.X_JUGADOR), mundo.perfil.techoEn(xMira + 0.03f)) - Ola.RADIO_GRANDE - 0.015f
            val objetivo = if (delHueco.isNaN() || alto <= bajo) delCentro else delHueco.coerceIn(bajo, alto)
            val proyectada = ola.y + ola.velocidadVertical * 0.12f
            ola.avanzar(CUADRO_NAVE, (proyectada < objetivo) != ola.invertida, velocidadVertical)
            balas.avanzar(mundo.desplazamiento, MundoLateral.X_JUGADOR, ola.y, ola.radio, mundo.aspecto)
            if (c > 300) {
                if (balas.golpeAhora) balasGolpeadas++
                compuertasEsquivadas += balas.esquivadasAhora
                val suelo = mundo.perfil.sueloEn(MundoLateral.X_JUGADOR)
                val techo = mundo.perfil.techoEn(MundoLateral.X_JUGADOR)
                if (ola.y - ola.radio < suelo || ola.y + ola.radio > techo) murosGolpeados++
            }
            colocar()
        }
    }

    private fun colocar() {
        if (mundo.perfil.cantidad < 12 || tiempoMs < 3500.0) return
        val adelanto = (Partida.BALAS_X_DE_NACIMIENTO - MundoLateral.X_JUGADOR) / mundo.velocidad * 1000.0
        if (planMs.isNaN()) {
            val desde = max(tiempoMs + adelanto, ultimaMs + max(BalasDeLaNave.MS_MINIMOS_ENTRE_COMPUERTAS, 2 * periodoMs))
            planMs = ceil(desde / periodoMs) * periodoMs
        }
        if (tiempoMs + adelanto < planMs) return
        val llegada = planMs
        planMs = Double.NaN
        ultimaMs = llegada
        balas.colocar(mundo.perfil, mundo.desplazamiento, mundo.velocidad, MundoLateral.X_JUGADOR, llegada, tiempoMs, ola.y, velocidadVertical, intensidad)
    }
}

class BalasDeLaNaveTest {
    @Test fun `el hueco de una compuerta cabe en el pasillo mas estrecho con la nave grande`() {
        val estrecho = 2f * MundoLateral.MITAD_DEL_TERRENO_DURO
        assertTrue(BalasDeLaNave.BANDA_MINIMA + 2f * Ola.RADIO_GRANDE + 2f * BalasDeLaNave.MARGEN_DE_PARED <= estrecho)
        assertTrue(BalasDeLaNave.BANDA_MINIMA >= 0.1f)
        assertTrue(BalasDeLaNave.SEPARACION_DEL_HUECO - BalasDeLaNave.EXCLUSION >= BalasDeLaNave.HOLGURA_DE_PASO - 1e-6f)
    }

    @Test fun `la nave que sigue el hueco no toca ni balas ni muros con ninguna intensidad ni velocidad`() {
        for (intensidad in listOf(0f, 0.5f, 1f)) {
            for (factor in listOf(1f, 1.25f, 1.5f)) {
                for (semilla in listOf(1, 2, 3, 4)) {
                    val s = SimulacionDeNave(semilla, intensidad, factor)
                    s.correr(150f)
                    val clave = "intensidad $intensidad factor $factor semilla $semilla"
                    assertEquals("balas $clave", 0, s.balasGolpeadas)
                    assertEquals("muros $clave", 0, s.murosGolpeados)
                    assertTrue("compuertas ${s.compuertasEsquivadas} $clave", s.compuertasEsquivadas >= 15)
                }
            }
        }
    }

    @Test fun `cada compuerta deja un hueco dentro del pasillo y alcanzable desde la anterior`() {
        for (semilla in listOf(1, 2, 3)) {
            val s = SimulacionDeNave(semilla, 0.8f, 1f)
            var anterior = -1
            var bandaAnteriorBaja = 0f
            var bandaAnteriorAlta = 0f
            var llegadaAnterior = 0.0
            var revisadas = 0
            var encadenadas = 0
            repeat(150 * 60) {
                s.correr(CUADRO_NAVE)
                val b = s.balas
                for (i in 0 until b.cantidad) {
                    if (b.id(i) <= anterior) continue
                    val x = b.x(i)
                    val suelo = s.mundo.perfil.sueloEn(x)
                    val techo = s.mundo.perfil.techoEn(x)
                    assertTrue(b.bandaBaja(i) >= suelo + Ola.RADIO_GRANDE - 1e-4f)
                    assertTrue(b.bandaAlta(i) <= techo - Ola.RADIO_GRANDE + 1e-4f)
                    assertTrue(b.bandaAlta(i) - b.bandaBaja(i) >= BalasDeLaNave.BANDA_MINIMA - 1e-5f)
                    if (b.hayBajaEn(i)) assertTrue(b.yBaja(i) <= b.bandaBaja(i) - BalasDeLaNave.EXCLUSION + 1e-4f || b.yBaja(i) >= b.bandaAlta(i) + BalasDeLaNave.EXCLUSION - 1e-4f)
                    if (b.hayAltaEn(i)) assertTrue(b.yAlta(i) <= b.bandaBaja(i) - BalasDeLaNave.EXCLUSION + 1e-4f || b.yAlta(i) >= b.bandaAlta(i) + BalasDeLaNave.EXCLUSION - 1e-4f)
                    if (anterior >= 0 && llegadaAnterior > s.tiempoMs) {
                        val segundos = ((b.llegada(i) - llegadaAnterior) / 1000.0).toFloat()
                        assertTrue(b.llegada(i) - llegadaAnterior >= BalasDeLaNave.MS_MINIMOS_ENTRE_COMPUERTAS - 1e-6)
                        val alcance = BalasDeLaNave.FRACCION_DE_ALCANCE * s.velocidadVertical * (segundos - BalasDeLaNave.SEGUNDOS_DE_REACCION)
                        val distanciaBaja = max(0f, max(b.bandaBaja(i) - bandaAnteriorBaja, bandaAnteriorBaja - b.bandaAlta(i)))
                        val distanciaAlta = max(0f, max(b.bandaBaja(i) - bandaAnteriorAlta, bandaAnteriorAlta - b.bandaAlta(i)))
                        assertTrue("alcance $alcance $distanciaBaja $distanciaAlta", max(distanciaBaja, distanciaAlta) <= alcance + 1e-4f)
                        encadenadas++
                    }
                    anterior = b.id(i)
                    bandaAnteriorBaja = b.bandaBaja(i)
                    bandaAnteriorAlta = b.bandaAlta(i)
                    llegadaAnterior = b.llegada(i)
                    revisadas++
                }
            }
            assertTrue("revisadas $revisadas", revisadas >= 10)
            assertTrue("encadenadas $encadenadas", encadenadas >= 3)
        }
    }

    @Test fun `quedarse quieto en el medio contra una compuerta apuntada o doble acaba golpeando`() {
        val mundo = MundoLateral()
        val perfil = Perfil()
        for (k in 0 until 40) perfil.agregar(k * 0.03f, 0.25f, 0.75f, false, false)
        val b = BalasDeLaNave(9)
        var puso = false
        var intento = 0
        while (!puso && intento < 40) {
            puso = b.colocar(perfil, 0f, 0.22f, 0.2f, 2500.0, 0.0, 0.5f, 0.5f, 0.9f)
            intento++
        }
        assertTrue(puso)
        var golpeado = false
        var desplazamiento = 0f
        repeat(60 * 6) {
            desplazamiento += 0.22f * CUADRO_NAVE
            b.avanzar(desplazamiento, 0.2f, 0.5f, Ola.RADIO_GRANDE, 2.2f)
            if (b.golpeAhora) golpeado = true
        }
        assertTrue(golpeado || b.objetivoY(0.2f).isNaN())
    }

    @Test fun `no se coloca una compuerta imposible cuando el pasillo es demasiado estrecho o la nave no llega`() {
        val estrecho = Perfil()
        for (k in 0 until 40) estrecho.agregar(k * 0.03f, 0.48f, 0.52f, false, false)
        val b = BalasDeLaNave(3)
        repeat(20) { assertFalse(b.colocar(estrecho, 0f, 0.22f, 0.2f, 3000.0, 0.0, 0.5f, 0.5f, 0.5f)) }
        assertEquals(0, b.cantidad)
        val ancho = Perfil()
        for (k in 0 until 40) ancho.agregar(k * 0.03f, 0.2f, 0.8f, false, false)
        val c = BalasDeLaNave(3)
        repeat(20) { assertFalse(c.colocar(ancho, 0f, 0.22f, 0.2f, 400.0, 0.0, 0.5f, 0.5f, 0.5f)) }
        assertEquals(0, c.cantidad)
    }

    @Test fun `las compuertas se mueven con el mundo y se retiran al pasar`() {
        val perfil = Perfil()
        for (k in 0 until 40) perfil.agregar(k * 0.03f, 0.25f, 0.75f, false, false)
        val b = BalasDeLaNave(5)
        var puso = false
        var intento = 0
        while (!puso && intento < 40) {
            puso = b.colocar(perfil, 1f, 0.22f, 0.2f, 3000.0, 0.0, 0.5f, 0.6f, 0.0f)
            intento++
        }
        assertTrue(puso)
        b.avanzar(1f, 0.2f, 0.5f, Ola.RADIO_GRANDE, 2.2f)
        val x0 = b.x(0)
        b.avanzar(1.1f, 0.2f, 0.5f, Ola.RADIO_GRANDE, 2.2f)
        assertEquals(x0 - 0.1f, b.x(0), 1e-4f)
        b.avanzar(10f, 0.2f, 0.5f, Ola.RADIO_GRANDE, 2.2f)
        assertEquals(0, b.cantidad)
    }

    @Test fun `quitar una compuerta deja las demas en su sitio`() {
        val sim = SimulacionDeNave(3, 0.8f, 1f)
        var guardia = 0
        while (sim.balas.cantidad < 2 && guardia < 600) {
            sim.correr(0.5f)
            guardia++
        }
        assertTrue(sim.balas.cantidad >= 2)
        val n = sim.balas.cantidad
        val idDeLaOtra = sim.balas.id(1)
        sim.balas.quitar(0)
        assertEquals(n - 1, sim.balas.cantidad)
        assertEquals(idDeLaOtra, sim.balas.id(0))
    }
}
