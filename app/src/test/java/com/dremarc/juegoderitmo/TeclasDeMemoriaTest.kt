package com.dremarc.juegoderitmo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TeclasDeMemoriaTest {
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

    private class FuenteConRuido(lista: List<Pair<Int, Int>>, private val ruido: Set<Int>) : FuenteDeNotasGuardadas {
        private val base = Fuente(lista)
        override val activa = true
        override val desfaseMs = 0
        override fun entre(desdeMs: Long, horizonteMs: Long, tiempos: IntArray, teclas: ByteArray): Int = base.entre(desdeMs, horizonteMs, tiempos, teclas)
        override fun entreConfirmadas(desdeMs: Long, horizonteMs: Long, tiempos: IntArray, teclas: ByteArray): Int {
            val n = base.entre(desdeMs, horizonteMs, tiempos, teclas)
            var m = 0
            for (j in 0 until n) {
                if (tiempos[j] in ruido) continue
                tiempos[m] = tiempos[j]
                teclas[m] = teclas[j]
                m++
            }
            return m
        }
    }

    private val seg = TeclasDeMemoria.SEGMENTO_MS

    private fun cancion(segundos: Int, porSegmento: IntArray): List<Pair<Int, Int>> {
        val notas = ArrayList<Pair<Int, Int>>()
        for (s in 0 until segundos * 1000 / seg) {
            for (k in 0 until 3) {
                val c = porSegmento[k]
                for (i in 0 until c) notas.add((s * seg + (i * seg) / (c + 1)) + k * 7 to k)
            }
        }
        return notas
    }

    private fun mascaras(f: FuenteDeNotasGuardadas, segundos: Int, t: TeclasDeMemoria = TeclasDeMemoria()): IntArray =
        IntArray(segundos * 1000 / seg) { t.mascaraEn(f, it.toLong() * seg + 10L) }

    @Test fun `una seccion calma usa una sola tecla`() {
        val m = mascaras(Fuente(cancion(60, intArrayOf(2, 2, 2))), 60)
        for (x in m) assertEquals(1, Integer.bitCount(x))
    }

    @Test fun `una seccion media usa dos o tres teclas`() {
        val m = mascaras(Fuente(cancion(60, intArrayOf(5, 4, 3))), 60)
        for (x in m) assertTrue(Integer.bitCount(x) in 2..3)
    }

    @Test fun `un grave constante no tapa a los medios y agudos que tienen notas propias`() {
        val f = Fuente(cancion(60, intArrayOf(12, 4, 5)))
        for (x in mascaras(f, 60)) assertTrue(x == 7 || Integer.bitCount(x) == 2)
        assertEquals(7, mascaras(f, 60)[0])
        val sinAgudos = mascaras(Fuente(cancion(60, intArrayOf(12, 4, 0))), 60)
        for (x in sinAgudos) assertEquals(3, x)
        val sinMedios = mascaras(Fuente(cancion(60, intArrayOf(12, 0, 4))), 60)
        for (x in sinMedios) assertEquals(5, x)
    }

    @Test fun `un tramo con agudos propios entra aunque el grave domine`() {
        val notas = ArrayList<Pair<Int, Int>>(cancion(30, intArrayOf(12, 0, 0)))
        for (s in 3 until 6) for (i in 0 until 4) notas.add(s * seg + i * 700 + 11 to 2)
        val f = Fuente(notas)
        val t = TeclasDeMemoria()
        for (s in 3 until 6) assertEquals(5, t.mascaraEn(f, s.toLong() * seg + 10L))
        assertEquals(1, t.mascaraEn(f, 8L * seg + 10L))
        assertEquals(1, t.mascaraEn(f, 1L * seg + 10L))
    }

    @Test fun `las teclas con notas propias no pasan del tope global ni de tres`() {
        val f = Fuente(cancion(30, intArrayOf(12, 6, 6)))
        for (x in mascaras(f, 30)) assertTrue(Integer.bitCount(x) <= 3)
        val f2 = Fuente(cancion(30, intArrayOf(20, 15, 15)))
        for (x in mascaras(f2, 30)) assertEquals(1, Integer.bitCount(x))
    }

    @Test fun `una seccion intensa con tres teclas propias usa las tres`() {
        val m = mascaras(Fuente(cancion(120, intArrayOf(8, 8, 8))), 120)
        for (i in 0 until 4) assertEquals(7, m[i])
        assertTrue(m.count { it == 7 } > m.size / 2)
    }

    @Test fun `con tres teclas propias descansa a dos teclas tras cuatro segmentos seguidos`() {
        val m = mascaras(Fuente(cancion(120, intArrayOf(8, 8, 8))), 120)
        var racha = 0
        var descansos = 0
        for (x in m) {
            racha = if (Integer.bitCount(x) == 3) racha + 1 else 0
            if (Integer.bitCount(x) == 2) descansos++
            assertTrue(racha <= TeclasDeMemoria.RACHA_MAXIMA_CON_TODAS_PROPIAS)
        }
        assertTrue(descansos >= 1)
    }

    @Test fun `el descanso se queda con las dos teclas mas fuertes`() {
        val m = mascaras(Fuente(cancion(60, intArrayOf(12, 5, 4))), 60)
        val descanso = m.first { Integer.bitCount(it) == 2 }
        assertEquals(1, descanso and 1)
        assertEquals(0, descanso and 4)
    }

    @Test fun `una tecla solo con notas sin confirmar no consigue carril`() {
        val ruido = HashSet<Int>()
        val notas = cancion(60, intArrayOf(6, 4, 4))
        for ((t, k) in notas) if (k == 2) ruido.add(t)
        val f = FuenteConRuido(notas, ruido)
        for (x in mascaras(f, 60)) assertEquals(0, x and 4)
        val sinRuido = mascaras(Fuente(notas), 60)
        assertTrue(sinRuido.any { it and 4 != 0 })
    }

    @Test fun `con tres teclas apenas propias el piano descansa de vez en cuando`() {
        val m = mascaras(Fuente(cancion(120, intArrayOf(5, 5, 2))), 120)
        assertTrue(m.count { Integer.bitCount(it) == 3 } >= 1)
        var racha = 0
        for (x in m) {
            racha = if (Integer.bitCount(x) == 3) racha + 1 else 0
            assertTrue(racha <= TeclasDeMemoria.RACHA_MAXIMA_CON_TODAS)
        }
    }

    @Test fun `nunca se usan mas teclas que el maximo configurado`() {
        val f = Fuente(cancion(60, intArrayOf(8, 8, 8)))
        val dos = mascaras(f, 60, TeclasDeMemoria(maximoDeTeclas = 2))
        assertTrue(dos.all { Integer.bitCount(it) <= 2 })
        val una = mascaras(f, 60, TeclasDeMemoria(maximoDeTeclas = 1))
        assertTrue(una.all { Integer.bitCount(it) == 1 })
    }

    @Test fun `un tope de notas por segundo quita teclas aunque sea intenso`() {
        val f = Fuente(cancion(30, intArrayOf(20, 20, 20)))
        val m = mascaras(f, 30)
        for (x in m) assertEquals(1, Integer.bitCount(x))
        val f2 = Fuente(cancion(30, intArrayOf(10, 10, 10)))
        for (x in mascaras(f2, 30)) assertTrue(Integer.bitCount(x) in 1..2)
    }

    @Test fun `una tecla con una sola nota suelta no se suma a la tecla principal`() {
        val m = mascaras(Fuente(cancion(30, intArrayOf(12, 1, 0))), 30)
        assertTrue(m.all { it == 1 })
    }

    @Test fun `con tres teclas parejas y poca densidad la tecla principal rota`() {
        val f = Fuente(cancion(180, intArrayOf(3, 2, 2)))
        val m = mascaras(f, 180)
        val principal = TeclasDeMemoria().let { t -> IntArray(m.size) { t.principalEn(f, it.toLong() * seg + 10L) } }
        for (k in 0 until 3) assertTrue("tecla $k ${principal.count { it == k }}", principal.count { it == k } >= 1)
    }

    @Test fun `una tecla muy dominante sigue activa pese al cansancio`() {
        val f = Fuente(cancion(120, intArrayOf(1, 0, 20)))
        val m = mascaras(f, 120)
        assertTrue(m.all { (it shr 2) and 1 == 1 })
    }

    @Test fun `un segmento sin notas no activa ninguna tecla`() {
        val f = Fuente(listOf(100 to 0, 200 to 0, 300 to 0))
        val t = TeclasDeMemoria()
        assertEquals(1, t.mascaraEn(f, 50))
        assertEquals(0, t.mascaraEn(f, 3L * seg + 50))
        assertEquals(-1, t.principalEn(f, 3L * seg + 50))
        assertEquals(0, TeclasDeMemoria().mascaraEn(Fuente(emptyList()), 1000))
    }

    @Test fun `todas las notas de un mismo segmento comparten mascara`() {
        val f = Fuente(cancion(60, intArrayOf(5, 5, 5)))
        val t = TeclasDeMemoria()
        for (s in 0 until 20) assertEquals(t.mascaraEn(f, s.toLong() * seg), t.mascaraEn(f, s.toLong() * seg + seg - 1))
    }

    @Test fun `solo se admiten notas de teclas activas`() {
        val f = Fuente(cancion(30, intArrayOf(2, 1, 0)))
        val t = TeclasDeMemoria()
        assertTrue(t.admite(f, 100, 0))
        assertFalse(t.admite(f, 100, 1))
        assertFalse(t.admite(f, 100, 2))
        assertFalse(t.admite(f, 100, 7))
    }

    @Test fun `el tope de notas simultaneas deja pasar solo a las teclas mas fuertes`() {
        val notas = ArrayList<Pair<Int, Int>>()
        for (s in 0 until 10) for (i in 0 until 5) {
            val t = s * seg + i * 600
            notas.add(t to 0)
            notas.add(t to 1)
            notas.add(t to 2)
        }
        val f = Fuente(notas)
        val t = TeclasDeMemoria(maximoDeSimultaneas = 2)
        assertEquals(7, t.mascaraEn(f, 100))
        var pasan = 0
        for (k in 0 until 3) if (t.admite(f, 0, k)) pasan++
        assertEquals(2, pasan)
        val libre = TeclasDeMemoria(maximoDeSimultaneas = 3)
        for (k in 0 until 3) assertTrue(libre.admite(f, 0, k))
    }

    @Test fun `el desfase mueve los segmentos con la cancion`() {
        val notas = cancion(60, intArrayOf(9, 3, 5))
        val a = Fuente(notas)
        val b = Fuente(notas, desfaseMs = 700)
        val la = TeclasDeMemoria()
        val lb = TeclasDeMemoria()
        for (s in 0 until 20) assertEquals(la.mascaraEn(a, s.toLong() * seg + 100), lb.mascaraEn(b, s.toLong() * seg + 100 + 700))
    }

    @Test fun `cuenta todas las notas aunque un segmento pase del buffer`() {
        val notas = ArrayList<Pair<Int, Int>>()
        for (i in 0 until 150) notas.add(i * 6 to 0)
        for (i in 0 until 200) notas.add(i * 14 to 2)
        val t = TeclasDeMemoria()
        assertEquals(4, t.mascaraEn(Fuente(notas), 100) and 4)
        assertEquals(2, t.principalEn(Fuente(notas), 100))
    }

    @Test fun `reiniciar permite cambiar de cancion`() {
        val t = TeclasDeMemoria()
        assertEquals(1, t.mascaraEn(Fuente(listOf(100 to 0, 200 to 0)), 500))
        t.reiniciar()
        assertEquals(4, t.mascaraEn(Fuente(listOf(100 to 2, 200 to 2)), 500))
    }

    @Test fun `antes del inicio y mas alla del final no revienta`() {
        val t = TeclasDeMemoria()
        val f = Fuente(listOf(100 to 1))
        assertEquals(2, t.mascaraEn(f, -5000))
        assertEquals(0, t.mascaraEn(f, 10_000_000_000L))
        assertFalse(t.admite(f, 10_000_000_000L, 1))
    }
}
