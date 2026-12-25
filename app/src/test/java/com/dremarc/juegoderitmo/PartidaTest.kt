package com.dremarc.juegoderitmo

import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

private const val CUADRO = 1f / 60f
private val PLANO = FloatArray(DetectorDeGolpes.PUNTOS_DE_ESPECTRO) { 0.5f }

private class Banco(val bpm: Int = 120, conRitmo: Boolean = true) {
    val mundo = MundoLateral()
    val partida = Partida(mundo)
    val periodo = 60000.0 / bpm
    private val ritmo = conRitmo
    private var proximoPulso = 0.0
    var graves = 1f
    var agudos = 0.05f
    var medios = 0f
    val resueltosPorId = HashMap<Int, Double>()
    val vistos: List<Double> get() = resueltosPorId.values.sorted()

    fun cuadro(activo: Boolean = true, golpeExtra: Boolean = false) {
        var subida = 0f
        var golpe = golpeExtra
        if (activo && ritmo && partida.tiempoMs >= proximoPulso) {
            subida = 1f
            golpe = true
            proximoPulso += periodo
        }
        mundo.avanzar(CUADRO, activo, 40f, graves, agudos, PLANO, golpe, medios)
        partida.avanzar(CUADRO, activo, subida, golpe)
        for (i in 0 until partida.cantidadDeObstaculos) {
            if (partida.resueltoElObstaculo(i)) resueltosPorId.putIfAbsent(partida.idDelObstaculo(i), partida.llegadaDelObstaculo(i))
        }
    }

    fun correr(segundos: Float, alCuadro: (Banco) -> Unit = {}) {
        repeat((segundos * 60).toInt()) {
            cuadro()
            alCuadro(this)
        }
    }

    fun primerPulso() = 0.0
}

private fun Banco.esquivador() = { b: Banco ->
    val p = b.partida
    for (i in 0 until p.cantidadDeObstaculos) {
        if (p.resueltoElObstaculo(i)) continue
        val falta = p.llegadaDelObstaculo(i) - p.tiempoMs
        val hilo = p.hiloDelObstaculo(i)
        val destino = p.destino
        if (falta in 0.0..120.0 && destino == hilo) p.saltar()
    }
}

class PartidaTest {

    @Test fun `empieza en calma y sin obstaculos mientras busca el ritmo`() {
        val b = Banco()
        b.correr(3f)
        assertEquals(FaseDePartida.CALMA, b.partida.fase)
        assertEquals(0, b.partida.cantidadDeObstaculos)
        assertEquals(Partida.VERTICES_INICIALES, b.partida.vertices)
    }

    @Test fun `con ritmo claro sale de la calma y crea obstaculos`() {
        val b = Banco()
        b.correr(10f, b.esquivador())
        assertEquals(FaseDePartida.JUGANDO, b.partida.fase)
        assertTrue(b.vistos.isNotEmpty())
    }

    @Test fun `cada obstaculo llega encima de un golpe del ritmo`() {
        val b = Banco(bpm = 120)
        b.correr(30f, b.esquivador())
        assertTrue(b.vistos.size >= 8)
        for (l in b.vistos) {
            val resto = ((l - 5.0) % b.periodo + b.periodo) % b.periodo
            val distancia = minOf(resto, b.periodo - resto)
            assertTrue("el obstaculo en $l cae a $distancia ms del golpe", distancia < 45.0)
        }
    }

    @Test fun `un obstaculo cada cuatro tiempos al empezar`() {
        val b = Banco(bpm = 120)
        b.correr(30f, b.esquivador())
        val llegadas = b.vistos.sorted()
        for (i in 1 until llegadas.size) {
            val dif = llegadas[i] - llegadas[i - 1]
            assertTrue("dif $dif", abs(dif - 4 * b.periodo) < 60.0)
        }
    }

    @Test fun `nunca hay dos obstaculos pegados ni toques seguidos menores a 300 ms`() {
        for (bpm in listOf(90, 120, 174)) {
            val b = Banco(bpm = bpm)
            b.correr(40f, b.esquivador())
            val llegadas = b.vistos.sorted()
            for (i in 1 until llegadas.size) {
                assertTrue("bpm=$bpm dif ${llegadas[i] - llegadas[i - 1]}", llegadas[i] - llegadas[i - 1] >= 300.0)
                assertTrue(llegadas[i] - llegadas[i - 1] >= b.periodo * 0.99)
            }
        }
    }

    @Test fun `un obstaculo a un tiempo de llegar ya no se mueve`() {
        val b = Banco(bpm = 120)
        val cerca = HashMap<Int, Double>()
        var movidos = 0
        var vigilados = 0
        b.correr(30f) { banco ->
            val p = banco.partida
            for (i in 0 until p.cantidadDeObstaculos) {
                if (p.resueltoElObstaculo(i)) continue
                val falta = p.llegadaDelObstaculo(i) - p.tiempoMs
                if (falta <= banco.periodo) {
                    val antes = cerca.putIfAbsent(p.idDelObstaculo(i), p.llegadaDelObstaculo(i))
                    if (antes == null) vigilados++
                    if (antes != null && abs(antes - p.llegadaDelObstaculo(i)) > 0.001) movidos++
                }
            }
            banco.esquivador()(banco)
        }
        assertTrue("vigilados $vigilados", vigilados >= 8)
        assertEquals(0, movidos)
    }

    @Test fun `si no se hace nada hacen falta tres choques para perder`() {
        val b = Banco()
        var choques = 0
        var terminadaTrasUnChoque = false
        b.correr(60f) {
            if (it.partida.choqueAhora) {
                choques++
                if (choques == 1) terminadaTrasUnChoque = it.partida.fase == FaseDePartida.TERMINADA
            }
        }
        assertFalse(terminadaTrasUnChoque)
        assertEquals(FaseDePartida.TERMINADA, b.partida.fase)
        assertEquals(3, choques)
        assertEquals(2, b.partida.vertices)
        assertTrue(b.partida.esquivadas <= 1)
    }

    @Test fun `esquivar suma esquivadas y racha y un salto cerca del golpe da un vertice`() {
        val b = Banco(bpm = 120)
        var topeVertices = 0
        b.correr(60f) { banco ->
            banco.esquivador()(banco)
            topeVertices = maxOf(topeVertices, banco.partida.vertices)
        }
        val p = b.partida
        assertEquals(FaseDePartida.JUGANDO, p.fase)
        assertTrue("esquivadas ${p.esquivadas}", p.esquivadas >= 8)
        assertEquals(p.esquivadas, p.mejorRacha)
        assertTrue("tope $topeVertices", topeVertices > Partida.VERTICES_INICIALES)
        assertTrue(topeVertices <= Partida.MAXIMO_DE_VERTICES)
    }

    @Test fun `los vertices tienen tope`() {
        val b = Banco(bpm = 174)
        b.correr(150f) { it.esquivador()(it) }
        assertTrue(b.partida.vertices <= Partida.MAXIMO_DE_VERTICES)
    }

    @Test fun `tras un choque hay un momento de invulnerabilidad que se acaba`() {
        val b = Banco(bpm = 120)
        var cuadros = 0
        while (b.partida.vertices < 7 && cuadros < 60 * 400) {
            b.cuadro()
            b.esquivador()(b)
            cuadros++
        }
        assertTrue("vertices ${b.partida.vertices}", b.partida.vertices >= 7)
        var segundosDeInvulnerabilidad = 0f
        var choco = false
        var cuadrosExtra = 0
        while (cuadrosExtra < 60 * 20) {
            b.cuadro()
            cuadrosExtra++
            val p = b.partida
            if (p.choqueAhora) {
                choco = true
                assertTrue(p.invulnerable)
            }
            if (choco) {
                if (!p.invulnerable) break
                segundosDeInvulnerabilidad += CUADRO
            }
        }
        assertTrue(choco)
        assertTrue("invulnerable $segundosDeInvulnerabilidad s", segundosDeInvulnerabilidad in 1.3f..1.7f)
        assertTrue(b.partida.vertices >= 6)
    }

    @Test fun `con silencio el mundo se pausa y no mata`() {
        val b = Banco(bpm = 120)
        b.correr(9f, b.esquivador())
        val tiempo = b.partida.tiempoMs
        val obstaculos = b.partida.cantidadDeObstaculos
        val vertices = b.partida.vertices
        repeat(60 * 20) { b.cuadro(activo = false) }
        assertEquals(tiempo, b.partida.tiempoMs, 0.0)
        assertEquals(obstaculos, b.partida.cantidadDeObstaculos)
        assertEquals(vertices, b.partida.vertices)
        assertFalse(b.partida.choqueAhora)
        assertEquals(FaseDePartida.JUGANDO, b.partida.fase)
    }

    @Test fun `sin ritmo claro sale de la calma y separa los obstaculos usando los golpes`() {
        val b = Banco(conRitmo = false)
        var cuadros = 0
        repeat(60 * 40) {
            cuadros++
            b.cuadro(golpeExtra = cuadros % 45 == 0)
            if (b.partida.fase == FaseDePartida.JUGANDO) b.esquivador()(b)
        }
        assertEquals(FaseDePartida.JUGANDO, b.partida.fase)
        assertTrue(b.vistos.isNotEmpty())
        val llegadas = b.vistos.sorted()
        for (i in 1 until llegadas.size) assertTrue(llegadas[i] - llegadas[i - 1] >= 3500.0)
    }

    @Test fun `el hilo cambia cuando suena distinto`() {
        val b = Banco(bpm = 120)
        val hilos = HashSet<Int>()
        b.correr(60f) { banco ->
            banco.esquivador()(banco)
            val p = banco.partida
            for (i in 0 until p.cantidadDeObstaculos) hilos.add(p.hiloDelObstaculo(i))
        }
        assertEquals(setOf(0, 1), hilos)
    }

    @Test fun `cuando mandan los medios los obstaculos alternan de hilo`() {
        val b = Banco(bpm = 120)
        b.graves = 1f
        b.agudos = 1f
        b.medios = 1f
        b.correr(1f)
        b.graves = 0.05f
        b.agudos = 0.05f
        val hilosPorId = HashMap<Int, Int>()
        b.correr(60f) { banco ->
            banco.esquivador()(banco)
            val p = banco.partida
            for (i in 0 until p.cantidadDeObstaculos) hilosPorId.putIfAbsent(p.idDelObstaculo(i), p.hiloDelObstaculo(i))
        }
        val hilos = hilosPorId.toSortedMap().values.toList()
        assertTrue("obstaculos ${hilos.size}", hilos.size >= 8)
        for (i in 1 until 8) assertTrue("seguidos iguales en $i: $hilos", hilos[i] != hilos[i - 1])
    }

    @Test fun `terminada no avanza y reiniciar la deja como nueva`() {
        val b = Banco()
        b.correr(60f)
        assertEquals(FaseDePartida.TERMINADA, b.partida.fase)
        val tiempo = b.partida.tiempoMs
        b.correr(2f)
        assertEquals(tiempo, b.partida.tiempoMs, 0.0)
        assertTrue(b.partida.segundosDesdeElFinal > 1f)
        b.partida.saltar()
        b.partida.reiniciar()
        assertEquals(FaseDePartida.CALMA, b.partida.fase)
        assertEquals(Partida.VERTICES_INICIALES, b.partida.vertices)
        assertEquals(0, b.partida.esquivadas)
        assertEquals(0, b.partida.cantidadDeObstaculos)
    }

    @Test fun `el salto es rapido pero suave`() {
        val b = Banco()
        b.correr(1f)
        b.partida.saltar()
        val posiciones = ArrayList<Float>()
        repeat(12) { b.cuadro(); posiciones.add(b.partida.jugador) }
        assertTrue(posiciones.first() > 0f && posiciones.first() < 1f)
        assertEquals(1f, posiciones.last(), 0f)
        for (i in 1 until posiciones.size) assertTrue(posiciones[i] >= posiciones[i - 1])
    }

    @Test fun `la altura del jugador sigue al hilo por el que va`() {
        val b = Banco()
        b.graves = 1f
        b.correr(5f)
        val abajo = b.partida.alturaDelJugador()
        b.partida.saltar()
        repeat(30) { b.cuadro() }
        val arriba = b.partida.alturaDelJugador()
        assertTrue("$abajo -> $arriba", arriba > abajo + 0.2f)
    }
}
