package com.dremarc.juegoderitmo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LimitesDePantallaTest {
    private val aspectos = listOf(1.78f, 2.0f, 2.2f, 2.4f)

    @Test fun `un objeto solo sale cuando todo su cuerpo y su margen pasaron el borde izquierdo`() {
        assertFalse(LimitesDePantalla.saliPorLaIzquierda(0.05f, 0.02f, 0.15f))
        assertFalse(LimitesDePantalla.saliPorLaIzquierda(-0.1f, 0.02f, 0.15f))
        assertFalse(LimitesDePantalla.saliPorLaIzquierda(-0.17f, 0.02f, 0.15f))
        assertTrue(LimitesDePantalla.saliPorLaIzquierda(-0.18f, 0.02f, 0.15f))
    }

    @Test fun `el dardo mas lento vive mas que lo que tarda en cruzar la pantalla de cada aspecto`() {
        val rapidezMinima = OrbesAtacantes.RAPIDEZ_DEL_DARDO * ProyectilesDeOrbes.rapidezPorFuerza(1f)
        for (aspecto in aspectos) {
            val cruce = LimitesDePantalla.segundosParaCruzar(aspecto + 2f * OrbesAtacantes.MARGEN_DE_SALIDA, rapidezMinima)
            val vida = LimitesDePantalla.vidaSegura(LimitesDePantalla.recorridoMaximo(aspecto, OrbesAtacantes.MARGEN_DE_SALIDA), rapidezMinima)
            assertTrue("aspecto $aspecto vida $vida cruce $cruce", vida > cruce * 1.4f)
            assertTrue("aspecto $aspecto vida $vida", vida < 30f)
        }
    }

    @Test fun `la vida fija anterior del dardo no alcanzaba para cruzar con la rapidez minima`() {
        val rapidezMinima = OrbesAtacantes.RAPIDEZ_DEL_DARDO * ProyectilesDeOrbes.rapidezPorFuerza(1f)
        assertTrue(LimitesDePantalla.segundosParaCruzar(2.4f * 0.82f + 0.3f, rapidezMinima) > 5f)
    }

    @Test fun `el anillo se retira cuando su banda dejo atras la esquina mas lejana`() {
        for (aspecto in aspectos) for (ox in listOf(0.1f, 0.5f, 0.82f, 1f)) for (oy in listOf(0f, 0.425f, 1f)) {
            val retiro = LimitesDePantalla.radioDeRetiroDelAnillo(ox, oy, aspecto, 0.02f, 0.35f)
            val esquinaX = if (ox > 0.5f) 0f else aspecto
            val esquinaY = if (oy > 0.5f) 0f else 1f
            val distancia = kotlin.math.hypot(ox * aspecto - esquinaX, oy - esquinaY)
            assertTrue("aspecto $aspecto ox $ox oy $oy", retiro > distancia + 0.02f)
        }
    }

    @Test fun `un pincho resuelto sigue en pantalla hasta cruzarla a cualquier velocidad del mundo`() {
        for (factor in listOf(VelocidadDeLaCancion.MINIMO, 1f, VelocidadDeLaCancion.MAXIMO)) {
            val velocidad = MundoLateral.VELOCIDAD * factor
            val ms = Pinchos.msVisibleDespues(velocidad)
            val x = MundoLateral.X_JUGADOR - (ms / 1000.0).toFloat() * velocidad
            assertTrue("factor $factor x $x", x <= -LimitesDePantalla.MARGEN_X + 1e-4f)
            assertTrue(ms <= Pinchos.MS_VISIBLE_MAXIMO)
        }
        assertEquals(Pinchos.MS_VISIBLE_MAXIMO, Pinchos.msVisibleDespues(0f), 0.0)
    }

    @Test fun `un obstaculo resuelto no se retira mientras su centro este dentro de la pantalla`() {
        val retiroAnterior = MundoLateral.X_JUGADOR - 0.15f
        assertTrue(retiroAnterior > 0f)
        assertFalse(LimitesDePantalla.saliPorLaIzquierda(retiroAnterior - 0.01f, 0.05f, LimitesDePantalla.MARGEN_X))
    }

    @Test fun `el seguidor se retira solo con su rastro completo fuera de la pantalla`() {
        val rastro = Seguidor.PUNTOS_DE_RASTRO * Seguidor.SEGUNDOS_ENTRE_PUNTOS * Seguidor.RAPIDEZ_MAXIMA
        assertTrue(Seguidor.MARGEN_DE_RETIRO >= Seguidor.RADIO + rastro)
    }

    @Test fun `la compuerta de la nave se retira pasado su radio y su brillo`() {
        for (aspecto in aspectos) {
            assertTrue(-BalasDeLaNave.X_DE_RETIRO * aspecto > BalasDeLaNave.RADIO_BALA * 2f)
        }
    }
}
