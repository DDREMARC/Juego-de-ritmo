package com.dremarc.juegoderitmo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AnimacionDelMenuTest {
    @Test
    fun suavizadoYSalidaSonMonotonos() {
        var a = -1f
        var b = -1f
        for (i in 0..100) {
            val t = i / 100f
            assertTrue(AnimacionDelMenu.suavizado(t) >= a)
            assertTrue(AnimacionDelMenu.salida(t) >= b)
            a = AnimacionDelMenu.suavizado(t)
            b = AnimacionDelMenu.salida(t)
        }
        assertEquals(0f, AnimacionDelMenu.suavizado(-1f), 0f)
        assertEquals(1f, AnimacionDelMenu.salida(5f), 0f)
    }

    @Test
    fun elDibujoCrecePorBajoDeUnSegundoYTermina() {
        var previo = -1f
        for (i in 0..90) {
            val p = AnimacionDelMenu.progresoDeDibujo(i / 100f, false)
            assertTrue(p >= previo)
            previo = p
        }
        assertEquals(0f, AnimacionDelMenu.progresoDeDibujo(0f, false), 0f)
        assertEquals(1f, AnimacionDelMenu.progresoDeDibujo(AnimacionDelMenu.SEGUNDOS_DE_DIBUJO, false), 0f)
        assertTrue(AnimacionDelMenu.SEGUNDOS_DE_DIBUJO <= 1f)
    }

    @Test
    fun elFrenteRevelaDeIzquierdaADerecha() {
        val frente = AnimacionDelMenu.frenteDelDibujo(0.5f)
        assertTrue(AnimacionDelMenu.deformacionDeDibujo(frente, 0.1f) > AnimacionDelMenu.deformacionDeDibujo(frente, 0.5f))
        assertEquals(0f, AnimacionDelMenu.deformacionDeDibujo(frente, 0.9f), 0f)
        val fin = AnimacionDelMenu.frenteDelDibujo(1f)
        assertEquals(1f, AnimacionDelMenu.deformacionDeDibujo(fin, 1f), 0f)
    }

    @Test
    fun laVarianteAlternaSeisVecesPorSegundoConTresVariantes() {
        assertEquals(0, AnimacionDelMenu.varianteDeTrazo(0f, false))
        assertEquals(0, AnimacionDelMenu.varianteDeTrazo(0.1f, false))
        assertEquals(1, AnimacionDelMenu.varianteDeTrazo(0.2f, false))
        assertEquals(2, AnimacionDelMenu.varianteDeTrazo(0.34f, false))
        assertEquals(0, AnimacionDelMenu.varianteDeTrazo(0.51f, false))
        var cambios = 0
        var previa = AnimacionDelMenu.varianteDeTrazo(0f, false)
        for (i in 1..1000) {
            val v = AnimacionDelMenu.varianteDeTrazo(i / 1000f, false)
            assertTrue(v in 0 until AnimacionDelMenu.VARIANTES)
            if (v != previa) cambios++
            previa = v
        }
        assertTrue(cambios in 5..7)
        assertTrue(AnimacionDelMenu.tiempoDeVariante(0) != AnimacionDelMenu.tiempoDeVariante(1))
    }

    @Test
    fun laRespiracionSeQuedaEnElMargen() {
        for (m in 0..10) for (p in 0..10) for (r in 0..80) {
            val x = AnimacionDelMenu.respiracionDe(m / 10f, p / 10f, r * 0.1f)
            assertTrue(x >= 1f - AnimacionDelMenu.RESPIRACION_MAXIMA - 1e-5f)
            assertTrue(x <= 1f + AnimacionDelMenu.RESPIRACION_MAXIMA + 1e-5f)
        }
        assertEquals(1f + AnimacionDelMenu.RESPIRACION_MAXIMA, AnimacionDelMenu.respiracionDe(1f, 1f, 0f), 1e-5f)
        assertEquals(1f - AnimacionDelMenu.RESPIRACION_MAXIMA, AnimacionDelMenu.respiracionDe(1f, 0f, 0f), 1e-5f)
    }

    @Test
    fun sinMusicaLaRespiracionEsLentaDeCuatroSegundos() {
        val a = AnimacionDelMenu.respiracionDe(0f, 1f, 0f)
        val b = AnimacionDelMenu.respiracionDe(0f, 0f, 0f)
        assertEquals(a, b, 1e-6f)
        val c = AnimacionDelMenu.respiracionDe(0f, 0f, AnimacionDelMenu.PERIODO_LENTO)
        assertEquals(a, c, 1e-4f)
        assertTrue(AnimacionDelMenu.respiracionDe(0f, 0f, 1f) > 1f)
        assertTrue(AnimacionDelMenu.respiracionDe(0f, 0f, 3f) < 1f)
    }

    @Test
    fun conReduccionDeMovimientoTodoEstaQuieto() {
        val m = AnimacionDelMenu(true)
        for (i in 0 until 200) m.avanzar(0.016f, if (i % 2 == 0) 1f else 0f, 0.9f)
        assertEquals(1f, m.respiracion, 0f)
        assertEquals(0f, m.ondaIzquierda, 0f)
        assertEquals(0f, m.ondaDerecha, 0f)
        assertEquals(1f, m.progresoDelDibujo(), 0f)
        assertEquals(1f, m.rellenoDeFila(7), 0f)
        for (s in 0..100) assertEquals(0, m.variante(s * 0.37f))
        assertEquals(0f, AnimacionDelMenu.disparoDeFlechas(0.3f, true), 0f)
    }

    @Test
    fun conMovimientoLasOndasSiguenElSonidoSinSalirseDeRango() {
        val m = AnimacionDelMenu(false)
        var maximo = 0f
        for (i in 0 until 300) {
            m.avanzar(0.016f, 0.5f, 0.8f)
            maximo = maxOf(maximo, kotlin.math.abs(m.ondaIzquierda), kotlin.math.abs(m.ondaDerecha))
            assertTrue(m.respiracion in 0.95f..1.05f)
        }
        assertTrue(maximo > 0.3f)
        assertTrue(maximo <= 1f)
        val quieto = AnimacionDelMenu(false)
        var maximoQuieto = 0f
        for (i in 0 until 300) {
            quieto.avanzar(0.016f, 0f, 0f)
            maximoQuieto = maxOf(maximoQuieto, kotlin.math.abs(quieto.ondaIzquierda))
        }
        assertTrue(maximoQuieto <= 0.31f)
    }

    @Test
    fun lasBarrasSeLlenanEscalonadasYSinSaltos() {
        assertEquals(0f, AnimacionDelMenu.relleno(0f, 0, false), 0f)
        assertEquals(1f, AnimacionDelMenu.relleno(0.5f, 0, false), 0f)
        assertTrue(AnimacionDelMenu.relleno(0.3f, 0, false) > AnimacionDelMenu.relleno(0.3f, 3, false))
        assertEquals(0f, AnimacionDelMenu.relleno(0.1f, 20, false), 0f)
        assertEquals(1f, AnimacionDelMenu.relleno(AnimacionDelMenu.RETRASO_MAXIMO_DE_FILA + AnimacionDelMenu.SEGUNDOS_DE_RELLENO, 99, false), 0f)
        assertEquals(AnimacionDelMenu.relleno(0.6f, 6, false), AnimacionDelMenu.relleno(0.6f, 60, false), 0f)
        var previo = -1f
        for (i in 0..100) {
            val r = AnimacionDelMenu.relleno(i / 100f, 4, false)
            assertTrue(r >= previo)
            previo = r
        }
    }

    @Test
    fun alApretarSeEncogeCuatroPorCientoYBrilla() {
        assertEquals(1f, AnimacionDelMenu.escalaAlApretar(0f), 0f)
        assertEquals(0.96f, AnimacionDelMenu.escalaAlApretar(1f), 1e-6f)
        assertTrue(AnimacionDelMenu.brilloAlApretar(1f) > AnimacionDelMenu.brilloAlApretar(0.5f))
        assertEquals(0f, AnimacionDelMenu.brilloAlApretar(0f), 0f)
    }

    @Test
    fun lasFlechasSaltanALaDerechaMientrasElMenuSeVa() {
        assertEquals(0f, AnimacionDelMenu.disparoDeFlechas(1f, false), 0f)
        assertEquals(1f, AnimacionDelMenu.disparoDeFlechas(0f, false), 0f)
        assertTrue(AnimacionDelMenu.disparoDeFlechas(0.4f, false) > AnimacionDelMenu.disparoDeFlechas(0.8f, false))
        assertTrue(AnimacionDelMenu.alfaDeFlechas(0.4f, false) >= AnimacionDelMenu.alfaDeFlechas(0.4f, true))
    }

    @Test
    fun elNivelSubeRapidoYBajaDespacio() {
        val sube = AnimacionDelMenu.suavizarNivel(0f, 1f, 0.016f)
        val baja = 1f - AnimacionDelMenu.suavizarNivel(1f, 0f, 0.016f)
        assertTrue(sube > baja)
        assertTrue(sube < 1f)
    }
}
