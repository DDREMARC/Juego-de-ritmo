package com.dremarc.juegoderitmo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private const val CUADRO = 1f / 60f
private val PLANO = FloatArray(DetectorDeGolpes.PUNTOS_DE_ESPECTRO) { 0.5f }

private fun MundoLateral.cuadros(
    cuantos: Int,
    activo: Boolean = true,
    fuerza: Float = 40f,
    graves: Float = 1f,
    agudos: Float = 1f,
    espectro: FloatArray = PLANO,
    golpeAlPrincipio: Boolean = false,
    medios: Float = 1f,
) {
    repeat(cuantos) {
        avanzar(CUADRO, activo, fuerza, graves, agudos, espectro, golpeAlPrincipio && it == 0, medios)
    }
}

class MundoLateralTest {
    @Test fun `si no suena nada el mundo se queda quieto`() {
        val mundo = MundoLateral()
        mundo.cuadros(120)
        val antes = mundo.desplazamiento
        val vertices = mundo.inferior.cantidad
        val ultimoX = mundo.inferior.x(vertices - 1)
        mundo.cuadros(120, activo = false)
        assertEquals(antes, mundo.desplazamiento, 0f)
        assertEquals(vertices, mundo.inferior.cantidad)
        assertEquals(ultimoX, mundo.inferior.x(vertices - 1), 0f)
    }

    @Test fun `al sonar el mundo avanza y nacen vertices a la derecha`() {
        val mundo = MundoLateral()
        mundo.cuadros(60)
        assertTrue(mundo.desplazamiento > 0f)
        assertTrue(mundo.inferior.cantidad > 5)
        assertTrue(mundo.superior.cantidad > 5)
        assertTrue(mundo.inferior.x(0) < mundo.inferior.x(mundo.inferior.cantidad - 1))
    }

    @Test fun `los vertices que salen de la pantalla se botan`() {
        val mundo = MundoLateral()
        mundo.cuadros(60 * 120)
        assertTrue("fueron ${mundo.inferior.cantidad}", mundo.inferior.cantidad < 80)
        assertTrue(mundo.inferior.x(0) > -0.5f)
    }

    @Test fun `un golpe agrega un vertice y hace pulsar`() {
        val mundo = MundoLateral()
        mundo.cuadros(10)
        val antes = mundo.inferior.cantidad
        mundo.cuadros(1, golpeAlPrincipio = true)
        assertEquals(antes + 1, mundo.inferior.cantidad)
        assertEquals(1f, mundo.pulso, 0f)
        mundo.cuadros(60)
        assertTrue("fue ${mundo.pulso}", mundo.pulso < 0.01f)
    }

    @Test fun `el golpe levanta el hilo mas que un vertice normal`() {
        val normal = MundoLateral().apply { cuadros(30) }
        val conGolpe = MundoLateral().apply { cuadros(29); cuadros(1, golpeAlPrincipio = true) }
        val ultimoNormal = normal.inferior.y(normal.inferior.cantidad - 1)
        val ultimoGolpe = conGolpe.inferior.y(conGolpe.inferior.cantidad - 1)
        assertTrue("$ultimoGolpe vs $ultimoNormal", ultimoGolpe > ultimoNormal + 0.05f)
    }

    @Test fun `los graves mueven el hilo de abajo y los agudos el de arriba`() {
        val base = MundoLateral().apply { cuadros(120, graves = 1f, agudos = 1f) }
        val mundo = MundoLateral().apply {
            cuadros(120, graves = 1f, agudos = 1f)
            cuadros(10, graves = 0.1f, agudos = 1f)
        }
        val i = mundo.inferior.cantidad - 1
        val s = mundo.superior.cantidad - 1
        assertTrue(mundo.inferior.y(i) < base.inferior.y(base.inferior.cantidad - 1) - 0.1f)
        assertEquals(base.superior.y(base.superior.cantidad - 1), mundo.superior.y(s), 0.05f)
    }

    @Test fun `los medios mueven la linea de fondo y nacen sus vertices`() {
        val tranquilo = MundoLateral().apply { cuadros(120, medios = 1f); cuadros(30, medios = 0.05f) }
        val fuerte = MundoLateral().apply { cuadros(120, medios = 1f) }
        assertTrue(fuerte.medio.cantidad > 5)
        val yTranquilo = tranquilo.medio.y(tranquilo.medio.cantidad - 1)
        val yFuerte = fuerte.medio.y(fuerte.medio.cantidad - 1)
        assertTrue("$yFuerte vs $yTranquilo", yFuerte > yTranquilo + 0.05f)
        assertTrue(fuerte.alturaMedios in 0f..1f)
    }

    @Test fun `un tono medio bajo tambien se mueve contra su propio nivel`() {
        val mundo = MundoLateral()
        mundo.cuadros(300, medios = 0.1f)
        assertTrue(mundo.alturaMedios > 0.9f)
    }

    @Test fun `la linea de fondo se queda entre los dos hilos`() {
        val mundo = MundoLateral()
        mundo.cuadros(300, medios = 1f, graves = 1f, agudos = 1f)
        for (i in 0 until mundo.medio.cantidad) assertTrue(mundo.medio.y(i) in 0.35f..0.6f)
    }

    @Test fun `cuando la musica sube el mundo sube y cuando baja el mundo baja`() {
        val sube = MundoLateral().apply { cuadros(180, fuerza = 80f) }
        val baja = MundoLateral().apply { cuadros(60, fuerza = 80f); cuadros(120, fuerza = 4f) }
        assertTrue("${sube.elevacion} vs ${baja.elevacion}", sube.elevacion > baja.elevacion + 0.5f)
        val ySube = sube.inferior.y(sube.inferior.cantidad - 1)
        val yBaja = baja.inferior.y(baja.inferior.cantidad - 1)
        assertTrue("$ySube vs $yBaja", ySube > yBaja + 0.05f)
    }

    @Test fun `el poligono estira cada vertice con su banda`() {
        val mundo = MundoLateral()
        val espectro = FloatArray(DetectorDeGolpes.PUNTOS_DE_ESPECTRO) { if (it == 3) 1f else 0.05f }
        mundo.cuadros(60, espectro = espectro)
        assertTrue(mundo.radio(3) > mundo.radio(0) + 0.3f)
        assertTrue(mundo.radio(3) <= 1.31f)
    }

    @Test fun `el poligono late con el golpe`() {
        val mundo = MundoLateral()
        mundo.cuadros(60)
        val reposo = mundo.radio(0)
        mundo.cuadros(1, golpeAlPrincipio = true)
        assertTrue(mundo.radio(0) > reposo * 1.2f)
    }

    @Test fun `las alturas se quedan dentro de la pantalla`() {
        val mundo = MundoLateral()
        mundo.cuadros(600, fuerza = 500f, graves = 50f, agudos = 50f, golpeAlPrincipio = true)
        for (i in 0 until mundo.inferior.cantidad) assertTrue(mundo.inferior.y(i) in 0f..1f)
        for (i in 0 until mundo.superior.cantidad) assertTrue(mundo.superior.y(i) in 0f..1f)
    }

    @Test fun `el hilo no se pasa de su capacidad`() {
        val hilo = Hilo(capacidad = 8)
        repeat(50) { hilo.agregar(1f, 0.5f) }
        assertEquals(8, hilo.cantidad)
    }
}

class HiloAlturaTest {
    @Test fun `interpola entre vertices y se queda en los extremos`() {
        val hilo = Hilo()
        hilo.agregar(0f, 0.2f)
        hilo.agregar(1f, 0.6f)
        assertEquals(0.4f, hilo.alturaEn(0.5f), 1e-6f)
        assertEquals(0.2f, hilo.alturaEn(-3f), 0f)
        assertEquals(0.6f, hilo.alturaEn(5f), 0f)
        assertEquals(0.5f, Hilo().alturaEn(0.3f), 0f)
    }

    @Test fun `la altura suave promedia los alrededores`() {
        val hilo = Hilo()
        hilo.agregar(0.0f, 0f)
        hilo.agregar(0.2f, 1f)
        hilo.agregar(0.4f, 0f)
        assertTrue(hilo.alturaSuave(0.2f) < 1f)
        assertTrue(hilo.alturaSuave(0.2f) > 0.5f)
    }
}
