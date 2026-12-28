package com.dremarc.juegoderitmo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LiderDeMemoriaTest {
    private class Fuente(lista: List<Pair<Int, Int>>, override var desfaseMs: Int = 0) : FuenteDeNotasGuardadas {
        val notas = lista.sortedBy { it.first }
        override val activa = true
        override fun entre(desdeMs: Long, horizonteMs: Long, tiempos: IntArray, teclas: ByteArray): Int {
            var n = 0
            for ((t, k) in notas) {
                val tt = t + desfaseMs
                if (tt < desdeMs || tt >= desdeMs + horizonteMs) continue
                if (n >= tiempos.size || n >= teclas.size) break
                tiempos[n] = tt
                teclas[n] = k.toByte()
                n++
            }
            return n
        }
    }

    private fun cancion(segundos: Int, porSegmento: IntArray): List<Pair<Int, Int>> {
        val notas = ArrayList<Pair<Int, Int>>()
        val seg = LiderDeMemoria.SEGMENTO_MS
        for (s in 0 until segundos * 1000 / seg) {
            for (k in 0 until 3) {
                val c = porSegmento[k]
                for (i in 0 until c) notas.add((s * seg + (i * seg) / (c + 1)) + k * 7 to k)
            }
        }
        return notas
    }

    private fun lideres(f: Fuente, segundos: Int, lider: LiderDeMemoria = LiderDeMemoria()): IntArray {
        val n = segundos * 1000 / LiderDeMemoria.SEGMENTO_MS
        return IntArray(n) { lider.teclaEn(f, it.toLong() * LiderDeMemoria.SEGMENTO_MS + 10L) }
    }

    @Test fun `con notas parejas en las tres teclas el lider rota`() {
        val f = Fuente(cancion(180, intArrayOf(8, 6, 9)))
        val l = lideres(f, 180)
        for (k in 0 until 3) assertTrue("tecla $k lidera ${l.count { it == k }}", l.count { it == k } >= l.size / 6)
        for (k in 0 until 3) assertTrue("tecla $k lidera demasiado ${l.count { it == k }}", l.count { it == k } <= l.size * 2 / 3)
    }

    @Test fun `nunca cambia antes de la permanencia minima`() {
        val f = Fuente(cancion(240, intArrayOf(8, 7, 9)))
        val l = lideres(f, 240)
        var corrida = 1
        for (i in 1 until l.size) {
            if (l[i] == l[i - 1]) {
                corrida++
            } else {
                assertTrue("corrida $corrida en $i", corrida >= LiderDeMemoria.PERMANENCIA_MINIMA)
                corrida = 1
            }
        }
    }

    @Test fun `una tecla muy dominante sigue liderando pese al cansancio`() {
        val f = Fuente(cancion(120, intArrayOf(1, 0, 20)))
        val l = lideres(f, 120)
        assertTrue(l.all { it == 2 })
    }

    @Test fun `un segmento sin notas conserva al lider anterior y sin notas no hay lider`() {
        val seg = LiderDeMemoria.SEGMENTO_MS
        val f = Fuente(listOf(100 to 0, 200 to 0, 300 to 0))
        val l = LiderDeMemoria()
        assertEquals(0, l.teclaEn(f, 50))
        assertEquals(0, l.teclaEn(f, 3L * seg + 50))
        assertEquals(-1, LiderDeMemoria().teclaEn(Fuente(emptyList()), 1000))
    }

    @Test fun `todas las notas de un mismo segmento comparten lider y la nota manda por su hora`() {
        val seg = LiderDeMemoria.SEGMENTO_MS
        val f = Fuente(cancion(60, intArrayOf(5, 5, 5)))
        val l = LiderDeMemoria()
        for (s in 0 until 20) {
            val a = l.teclaEn(f, s.toLong() * seg)
            val b = l.teclaEn(f, s.toLong() * seg + seg - 1)
            assertEquals(a, b)
        }
    }

    @Test fun `el desfase mueve los segmentos con la cancion`() {
        val seg = LiderDeMemoria.SEGMENTO_MS
        val notas = cancion(60, intArrayOf(9, 3, 5))
        val a = Fuente(notas)
        val b = Fuente(notas, desfaseMs = 700)
        val la = LiderDeMemoria()
        val lb = LiderDeMemoria()
        for (s in 0 until 20) assertEquals(la.teclaEn(a, s.toLong() * seg + 100), lb.teclaEn(b, s.toLong() * seg + 100 + 700))
    }

    @Test fun `cuenta todas las notas aunque un segmento pase del buffer`() {
        val notas = ArrayList<Pair<Int, Int>>()
        for (i in 0 until 150) notas.add(i * 6 to 0)
        for (i in 0 until 200) notas.add(i * 14 to 2)
        assertEquals(2, LiderDeMemoria().teclaEn(Fuente(notas), 100))
    }

    @Test fun `reiniciar permite cambiar de cancion`() {
        val l = LiderDeMemoria()
        assertEquals(0, l.teclaEn(Fuente(listOf(100 to 0, 200 to 0)), 500))
        l.reiniciar()
        assertEquals(2, l.teclaEn(Fuente(listOf(100 to 2, 200 to 2)), 500))
    }

    @Test fun `antes del inicio y mas alla del final no revienta`() {
        val l = LiderDeMemoria()
        val f = Fuente(listOf(100 to 1))
        assertEquals(1, l.teclaEn(f, -5000))
        assertEquals(-1, l.teclaEn(f, 10_000_000_000L))
    }
}
