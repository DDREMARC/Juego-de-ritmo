package com.dremarc.juegoderitmo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ArbitroDeGestosTest {
    private fun nuevo(): ArbitroDeGestos = ArbitroDeGestos(4).also { it.configurar(2000f, 1000f) }

    private fun mover(a: ArbitroDeGestos, x0: Float, y0: Float, x1: Float, y1: Float, desde: Long, hasta: Long, paso: Long = 16L): Gesto {
        var visto = Gesto.NINGUNO
        var t = desde + paso
        while (t <= hasta) {
            val u = (t - desde).toFloat() / (hasta - desde)
            val g = a.alMover(0, x0 + (x1 - x0) * u, y0 + (y1 - y0) * u, t)
            if (g != Gesto.NINGUNO) visto = g
            t += paso
        }
        return visto
    }

    private fun quieto(a: ArbitroDeGestos, x: Float, y: Float, desde: Long, hasta: Long): Gesto {
        var visto = Gesto.NINGUNO
        var t = desde + 16L
        while (t <= hasta) {
            val g = a.alMover(0, x, y, t)
            if (g != Gesto.NINGUNO) visto = g
            t += 16L
        }
        return visto
    }

    @Test fun `un toque corto en el suelo salta a los pocos milisegundos y no otra vez al soltar`() {
        val a = nuevo()
        a.alTocar(0, 500f, 500f, 0L, true)
        assertEquals(Gesto.NINGUNO, a.alMover(0, 500f, 500f, 16L))
        assertEquals(Gesto.SALTO, quieto(a, 500f, 500f, 16L, 80L))
        assertEquals(Gesto.NINGUNO, a.alSoltar(0, 500f, 500f, 90L))
        assertFalse(a.empujando)
    }

    @Test fun `un toque cortisimo en el suelo salta al soltar`() {
        val a = nuevo()
        a.alTocar(0, 500f, 500f, 0L, true)
        assertEquals(Gesto.SALTO, a.alSoltar(0, 502f, 501f, 30L))
    }

    @Test fun `un toque corto en el aire da el segundo salto solo al soltar`() {
        val a = nuevo()
        a.alTocar(0, 500f, 500f, 0L, false)
        assertEquals(Gesto.NINGUNO, quieto(a, 500f, 500f, 0L, 100L))
        assertFalse(a.empujando)
        assertEquals(Gesto.SALTO, a.alSoltar(0, 500f, 500f, 110L))
    }

    @Test fun `mantener en el aire empuja y al soltar no salta`() {
        val a = nuevo()
        a.alTocar(0, 500f, 500f, 0L, false)
        quieto(a, 500f, 500f, 0L, 149L)
        assertFalse(a.empujando)
        quieto(a, 500f, 500f, 149L, 400L)
        assertTrue(a.empujando)
        assertEquals(Gesto.NINGUNO, a.alSoltar(0, 500f, 500f, 420L))
        assertFalse(a.empujando)
    }

    @Test fun `mantener desde el suelo salta una vez y luego empuja`() {
        val a = nuevo()
        a.alTocar(0, 500f, 500f, 0L, true)
        var saltos = 0
        var t = 16L
        while (t <= 500L) {
            if (a.alMover(0, 500f, 500f, t) == Gesto.SALTO) saltos++
            t += 16L
        }
        assertEquals(1, saltos)
        assertTrue(a.empujando)
        assertEquals(Gesto.NINGUNO, a.alSoltar(0, 500f, 500f, 520L))
    }

    @Test fun `un deslizamiento rapido hacia arriba voltea la gravedad y no empuja`() {
        val a = nuevo()
        a.alTocar(0, 500f, 700f, 0L, false)
        val g = mover(a, 500f, 700f, 500f, 520f, 0L, 200L)
        assertEquals(Gesto.VUELCO_ARRIBA, g)
        quieto(a, 500f, 520f, 200L, 800L)
        assertFalse(a.empujando)
        assertEquals(Gesto.NINGUNO, a.alSoltar(0, 500f, 520f, 820L))
    }

    @Test fun `un deslizamiento rapido hacia abajo pide gravedad normal`() {
        val a = nuevo()
        a.alTocar(0, 500f, 300f, 0L, false)
        assertEquals(Gesto.VUELCO_ABAJO, mover(a, 500f, 300f, 500f, 520f, 0L, 200L))
    }

    @Test fun `una subida lenta no voltea`() {
        val a = nuevo()
        a.alTocar(0, 500f, 700f, 0L, false)
        val g = mover(a, 500f, 700f, 500f, 400f, 0L, 3000L)
        assertEquals(Gesto.NINGUNO, g)
    }

    @Test fun `un deslizamiento diagonal mas horizontal que vertical no voltea`() {
        val a = nuevo()
        a.alTocar(0, 500f, 700f, 0L, false)
        val g = mover(a, 500f, 700f, 900f, 560f, 0L, 200L)
        assertTrue(g != Gesto.VUELCO_ARRIBA)
    }

    @Test fun `empujando cuesta mas voltear`() {
        val a = nuevo()
        a.alTocar(0, 500f, 700f, 0L, false)
        quieto(a, 500f, 700f, 0L, 300L)
        assertTrue(a.empujando)
        assertEquals(Gesto.NINGUNO, mover(a, 500f, 700f, 500f, 560f, 300L, 450L))
        assertTrue(a.empujando)
        a.alSoltar(0, 500f, 560f, 500L)
        a.alTocar(0, 500f, 700f, 1000L, false)
        quieto(a, 500f, 700f, 1000L, 1300L)
        assertEquals(Gesto.VUELCO_ARRIBA, mover(a, 500f, 700f, 500f, 500f, 1300L, 1450L))
        assertFalse(a.empujando)
    }

    @Test fun `un voltear rechazado se puede volver a intentar sin soltar`() {
        val a = nuevo()
        a.alTocar(0, 500f, 700f, 0L, false)
        assertEquals(Gesto.VUELCO_ARRIBA, mover(a, 500f, 700f, 500f, 520f, 0L, 200L))
        a.vuelcoRechazado(0)
        assertEquals(Gesto.VUELCO_ARRIBA, mover(a, 500f, 520f, 500f, 300f, 700L, 900L))
    }

    @Test fun `arrastrar a la derecha y mantener planea y al soltar no embiste`() {
        val a = nuevo()
        a.alTocar(0, 500f, 500f, 0L, false)
        mover(a, 500f, 500f, 700f, 505f, 0L, 200L)
        assertFalse("aun no", a.planeando)
        quieto(a, 700f, 505f, 200L, 500L)
        assertTrue(a.planeando)
        assertFalse(a.empujando)
        assertEquals(Gesto.NINGUNO, a.alSoltar(0, 700f, 505f, 520L))
        assertFalse(a.planeando)
    }

    @Test fun `un deslizamiento rapido a la derecha al soltar es embestida y nunca planea`() {
        val a = nuevo()
        a.alTocar(0, 500f, 500f, 0L, true)
        var planeo = false
        var salto = false
        var t = 16L
        while (t <= 150L) {
            val g = a.alMover(0, 500f + t * 2.4f, 500f + t * 0.05f, t)
            if (g == Gesto.SALTO) salto = true
            if (a.planeando) planeo = true
            t += 16L
        }
        assertFalse(planeo)
        assertFalse("no salta en un deslizamiento", salto)
        assertEquals(Gesto.EMBESTIDA, a.alSoltar(0, 860f, 508f, 160L))
    }

    @Test fun `un deslizamiento corto a la derecha no es embestida`() {
        val a = nuevo()
        a.alTocar(0, 500f, 500f, 0L, false)
        mover(a, 500f, 500f, 630f, 500f, 0L, 100L)
        assertEquals(Gesto.NINGUNO, a.alSoltar(0, 630f, 500f, 110L))
    }

    @Test fun `un deslizamiento a la derecha lento no es embestida sino planeo`() {
        val a = nuevo()
        a.alTocar(0, 500f, 500f, 0L, false)
        mover(a, 500f, 500f, 900f, 500f, 0L, 500L)
        assertTrue(a.planeando)
        assertEquals(Gesto.NINGUNO, a.alSoltar(0, 900f, 500f, 520L))
    }

    @Test fun `empujando cuesta mas planear y un empuje con deriva pequena sigue empujando`() {
        val a = nuevo()
        a.alTocar(0, 500f, 500f, 0L, false)
        quieto(a, 500f, 500f, 0L, 300L)
        mover(a, 500f, 500f, 620f, 520f, 300L, 700L)
        assertTrue(a.empujando)
        assertFalse(a.planeando)
        mover(a, 620f, 520f, 760f, 520f, 700L, 1000L)
        quieto(a, 760f, 520f, 1000L, 1200L)
        assertTrue(a.planeando)
        assertFalse(a.empujando)
    }

    @Test fun `volver a la izquierda tras planear lo detiene sin empujar`() {
        val a = nuevo()
        a.alTocar(0, 500f, 500f, 0L, false)
        mover(a, 500f, 500f, 700f, 500f, 0L, 400L)
        assertTrue(a.planeando)
        mover(a, 700f, 500f, 520f, 500f, 400L, 600L)
        assertFalse(a.planeando)
        quieto(a, 520f, 500f, 600L, 1500L)
        assertFalse(a.empujando)
    }

    @Test fun `un toque que se corre mucho y no es ningun gesto no hace nada`() {
        val a = nuevo()
        a.alTocar(0, 500f, 500f, 0L, false)
        mover(a, 500f, 500f, 340f, 500f, 0L, 160L)
        quieto(a, 340f, 500f, 160L, 500L)
        assertFalse(a.empujando)
        assertFalse(a.planeando)
        assertEquals(Gesto.NINGUNO, a.alSoltar(0, 340f, 500f, 420L))
    }

    @Test fun `dos dedos son independientes`() {
        val a = nuevo()
        a.alTocar(0, 500f, 500f, 0L, false)
        quieto(a, 500f, 500f, 0L, 300L)
        assertTrue(a.empujando)
        a.alTocar(1, 1200f, 500f, 310L, false)
        assertEquals(Gesto.SALTO, a.alSoltar(1, 1200f, 500f, 380L))
        assertTrue(a.empujando)
        a.alSoltar(0, 500f, 500f, 400L)
        assertFalse(a.empujando)
    }

    @Test fun `reiniciar apaga todo`() {
        val a = nuevo()
        a.alTocar(0, 500f, 500f, 0L, false)
        quieto(a, 500f, 500f, 0L, 300L)
        a.reiniciar()
        assertFalse(a.empujando)
        assertEquals(Gesto.NINGUNO, a.alSoltar(0, 500f, 500f, 400L))
    }

    @Test fun `los umbrales no se pisan entre si`() {
        assertTrue(ArbitroDeGestos.TOLERANCIA_QUIETO * 1000f < ArbitroDeGestos.UMBRAL_PLANEO * 2000f)
        assertTrue(ArbitroDeGestos.UMBRAL_PLANEO <= ArbitroDeGestos.DASH_MINIMO)
        assertTrue(ArbitroDeGestos.CONFIRMAR_SALTO_MS < ArbitroDeGestos.MANTENER_MS)
        assertTrue(ArbitroDeGestos.DASH_MAXIMO_MS > ArbitroDeGestos.MANTENER_MS)
    }
}
