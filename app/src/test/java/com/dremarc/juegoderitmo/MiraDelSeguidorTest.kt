package com.dremarc.juegoderitmo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MiraDelSeguidorTest {
    private val aviso = FaseDelSeguidor.AVISO
    private val fijo = FaseDelSeguidor.FIJO

    @Test
    fun laMiraSoloVivePorElAvisoYElCierre() {
        assertFalse(MiraDelSeguidor.visible(FaseDelSeguidor.SIGUIENDO, 0.2f))
        assertFalse(MiraDelSeguidor.visible(FaseDelSeguidor.SALIENDO, 0.2f))
        assertTrue(MiraDelSeguidor.visible(aviso, 0f))
        assertTrue(MiraDelSeguidor.visible(aviso, Seguidor.SEGUNDOS_DE_AVISO - 0.01f))
        assertTrue(MiraDelSeguidor.visible(fijo, 0.1f))
        assertFalse(MiraDelSeguidor.visible(fijo, MiraDelSeguidor.SEGUNDOS_DEL_CIERRE))
    }

    @Test
    fun laLineaDesapareceAntesDeLanzar() {
        assertEquals(0f, MiraDelSeguidor.alfaDeLaLinea(aviso, 0f), 1e-6f)
        assertEquals(1f, MiraDelSeguidor.alfaDeLaLinea(aviso, 0.2f), 1e-6f)
        assertEquals(0f, MiraDelSeguidor.alfaDeLaLinea(aviso, Seguidor.SEGUNDOS_DE_AVISO), 1e-6f)
        assertEquals(0f, MiraDelSeguidor.alfaDeLaLinea(fijo, 0f), 0f)
        assertEquals(0f, MiraDelSeguidor.alfaDeLaLinea(FaseDelSeguidor.SIGUIENDO, 0.2f), 0f)
    }

    @Test
    fun laLineaCortaNuncaLlegaAlJugador() {
        val radio = 40f
        var distancia = 1f
        while (distancia < 3000f) {
            var t = 0f
            while (t <= Seguidor.SEGUNDOS_DE_AVISO) {
                val largo = MiraDelSeguidor.largoDeLaLinea(distancia, radio, t)
                assertTrue("d=$distancia t=$t largo=$largo", largo >= 0f && largo < distancia)
                assertTrue(largo <= radio * MiraDelSeguidor.LARGO_EN_RADIOS + 1e-3f)
                if (distancia > radio * 12f) assertTrue(largo + radio * MiraDelSeguidor.ESCALA_ABIERTA < distancia)
                t += 0.02f
            }
            distancia += 7f
        }
    }

    @Test
    fun laLineaCrece() {
        val a = MiraDelSeguidor.largoDeLaLinea(2000f, 40f, 0f)
        val b = MiraDelSeguidor.largoDeLaLinea(2000f, 40f, 0.1f)
        val c = MiraDelSeguidor.largoDeLaLinea(2000f, 40f, 0.3f)
        assertEquals(0f, a, 1e-4f)
        assertTrue(b > a && c > b)
    }

    @Test
    fun laMiraSeCierraYSeDesvanece() {
        val entrada = MiraDelSeguidor.escala(aviso, Seguidor.SEGUNDOS_DE_AVISO)
        assertEquals(MiraDelSeguidor.ESCALA_ABIERTA, entrada, 1e-4f)
        assertEquals(MiraDelSeguidor.ESCALA_ABIERTA, MiraDelSeguidor.escala(fijo, 0f), 1e-4f)
        assertEquals(MiraDelSeguidor.ESCALA_CERRADA, MiraDelSeguidor.escala(fijo, MiraDelSeguidor.SEGUNDOS_DEL_CIERRE), 1e-4f)
        var anterior = MiraDelSeguidor.escala(fijo, 0f)
        var alfaAnterior = MiraDelSeguidor.alfa(fijo, 0f)
        assertEquals(1f, alfaAnterior, 1e-4f)
        var t = 0.01f
        while (t <= MiraDelSeguidor.SEGUNDOS_DEL_CIERRE) {
            val e = MiraDelSeguidor.escala(fijo, t)
            val a = MiraDelSeguidor.alfa(fijo, t)
            assertTrue(e <= anterior + 1e-5f)
            assertTrue(a <= alfaAnterior + 1e-5f)
            anterior = e
            alfaAnterior = a
            t += 0.01f
        }
        assertEquals(0f, MiraDelSeguidor.alfa(fijo, MiraDelSeguidor.SEGUNDOS_DEL_CIERRE), 1e-4f)
        assertEquals(0f, MiraDelSeguidor.alfa(FaseDelSeguidor.SIGUIENDO, 0.1f), 0f)
    }

    @Test
    fun laMiraEntraSinSaltoAlPasarDeAvisoAFijo() {
        val finAviso = MiraDelSeguidor.escala(aviso, Seguidor.SEGUNDOS_DE_AVISO)
        val inicioFijo = MiraDelSeguidor.escala(fijo, 0f)
        assertEquals(finAviso, inicioFijo, 1e-4f)
        assertEquals(MiraDelSeguidor.factorDeLanzamiento(aviso, Seguidor.SEGUNDOS_DE_AVISO), MiraDelSeguidor.factorDeLanzamiento(fijo, 0f), 1e-4f)
    }

    @Test
    fun elLanzamientoTieneRetrocesoImpulsoYVuelveAlCuerpo() {
        val quieto = MiraDelSeguidor.factorDeLanzamiento(aviso, 0f)
        val comprimido = MiraDelSeguidor.factorDeLanzamiento(aviso, Seguidor.SEGUNDOS_DE_AVISO)
        val pico = MiraDelSeguidor.factorDeLanzamiento(fijo, MiraDelSeguidor.SEGUNDOS_DEL_ARRANQUE)
        val final = MiraDelSeguidor.factorDeLanzamiento(fijo, MiraDelSeguidor.SEGUNDOS_DEL_IMPULSO)
        assertEquals(1f, quieto, 1e-4f)
        assertTrue(comprimido < 1f)
        assertEquals(1f + MiraDelSeguidor.ESTIRAMIENTO_DEL_LANZAMIENTO, pico, 1e-4f)
        assertEquals(1f, final, 1e-4f)
        assertEquals(1f, MiraDelSeguidor.factorDeLanzamiento(fijo, 2f), 0f)
    }

    @Test
    fun lasEstelasSoloAparecenAlLanzarYSeApagan() {
        assertEquals(0f, MiraDelSeguidor.intensidadDeEstelas(aviso, 0.2f), 0f)
        assertEquals(1f, MiraDelSeguidor.intensidadDeEstelas(fijo, 0f), 1e-4f)
        assertEquals(0f, MiraDelSeguidor.intensidadDeEstelas(fijo, MiraDelSeguidor.SEGUNDOS_DEL_IMPULSO), 1e-4f)
        assertTrue(MiraDelSeguidor.intensidadDeEstelas(fijo, 0.1f) > MiraDelSeguidor.intensidadDeEstelas(fijo, 0.3f))
    }

    @Test
    fun elAvisoDuraLoQueLaMiraEsperaYLuegoVaRecto() {
        val s = Seguidor()
        s.reiniciar(0f)
        var angulo = Float.NaN
        var segundosDeAviso = 0f
        var vioFijo = false
        var n = 0
        while (n < 600 && !vioFijo) {
            s.avanzar(1f / 60f, 1.78f, MundoLateral.X_JUGADOR, 0.5f, 0.3f, false, true)
            if (s.fase == FaseDelSeguidor.AVISO) {
                segundosDeAviso = s.segundosEnLaFase
                if (angulo.isNaN()) angulo = s.angulo
                assertEquals(angulo, s.angulo, 1e-5f)
                assertTrue(MiraDelSeguidor.visible(s.fase, s.segundosEnLaFase))
            }
            if (s.fase == FaseDelSeguidor.FIJO) {
                vioFijo = true
                assertEquals(angulo, s.angulo, 1e-5f)
            }
            n++
        }
        assertTrue(vioFijo)
        assertEquals(Seguidor.SEGUNDOS_DE_AVISO, segundosDeAviso, 1f / 60f + 1e-3f)
    }
}
