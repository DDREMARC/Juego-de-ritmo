package com.dremarc.juegoderitmo

import java.util.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

private class AlmacenLineal : AlmacenDeBytes {
    var datos: ByteArray? = null
    override fun leer(): ByteArray? = datos
    override fun escribir(datos: ByteArray): Boolean {
        this.datos = datos.copyOf()
        return true
    }
}

class CapturaLinealTest {
    private val duracion = 100_000L
    private val hash = MemoriaDeCanciones.clave("Tema", "Artista")

    private fun ficha(pos: Long, musica: Boolean = true, dur: Long = duracion) =
        FichaDeMusica("Tema", "Artista", "Echo", dur, pos, true, esMusica = musica, appDeMusica = true)

    private fun escuchar(
        m: MemoriaDeLaCancion,
        desdeMs: Long,
        hastaMs: Long,
        pasoMs: Long = 16,
        sinNotasEntre: LongRange = LongRange.EMPTY,
        musica: Boolean = true,
        semilla: Long = 5,
    ) {
        val rnd = Random(semilla)
        val golpes = BooleanArray(RegistroDeNotas.TECLAS)
        var t = desdeMs
        var hora = 1000.0 + desdeMs
        while (t < hastaMs) {
            java.util.Arrays.fill(golpes, false)
            val hay = t !in sinNotasEntre && rnd.nextDouble() < 0.04
            if (hay) golpes[rnd.nextInt(3)] = true
            m.avanzar(ficha(t, musica), t, true, true, 0f, golpes, hay, hora)
            t += pasoMs
            hora += pasoMs
        }
    }

    private fun nueva(almacen: AlmacenLineal): Pair<MemoriaDeLaCancion, MemoriaDeCanciones> {
        val mem = MemoriaDeCanciones(almacen)
        return Pair(MemoriaDeLaCancion({ mem }, { it.run() }), mem)
    }

    private fun porcentajeGuardado(mem: MemoriaDeCanciones): Int {
        val s = mem.instantanea()
        return s.porcentajes[0]
    }

    @Test fun `escuchar dos veces desde el inicio se llena y no se atasca`() {
        val almacen = AlmacenLineal()
        val (m, mem) = nueva(almacen)
        escuchar(m, 0, 37_000)
        m.alPausar()
        assertTrue(porcentajeGuardado(mem) in 30..40)
        escuchar(m, 0, 70_000, semilla = 9)
        m.alPausar()
        val p2 = porcentajeGuardado(mem)
        assertTrue("p2=$p2", p2 >= 68)
        escuchar(m, 0, duracion, semilla = 11)
        m.alPausar()
        assertEquals(100, porcentajeGuardado(mem))
    }

    @Test fun `partes sin golpes tambien se marcan`() {
        val almacen = AlmacenLineal()
        val (m, mem) = nueva(almacen)
        escuchar(m, 0, duracion, sinNotasEntre = 40_000L..70_000L)
        m.alPausar()
        assertEquals(100, porcentajeGuardado(mem))
    }

    @Test fun `una escucha corta sin notas suficientes aun guarda lo oido y se completa despues`() {
        val almacen = AlmacenLineal()
        val (m, mem) = nueva(almacen)
        escuchar(m, 0, 35_000, sinNotasEntre = 0L..35_000L)
        m.alPausar()
        assertEquals(35, porcentajeGuardado(mem))
        escuchar(m, 35_000, duracion)
        m.alPausar()
        assertEquals(100, porcentajeGuardado(mem))
    }

    @Test fun `la segunda escucha sin alinear aun une la mascara`() {
        val almacen = AlmacenLineal()
        val (m, mem) = nueva(almacen)
        escuchar(m, 0, 40_000)
        m.alPausar()
        val antes = porcentajeGuardado(mem)
        escuchar(m, 40_000, duracion, semilla = 77)
        m.alPausar()
        assertTrue(porcentajeGuardado(mem) > antes)
        assertTrue(porcentajeGuardado(mem) >= 95)
    }

    @Test fun `el porcentaje en vivo de una cancion conocida sube mientras suena`() {
        val almacen = AlmacenLineal()
        val (m, mem) = nueva(almacen)
        escuchar(m, 0, 30_000)
        m.alPausar()
        escuchar(m, 0, 5_000, semilla = 3)
        val inicio = m.porcentajeCapturado
        escuchar(m, 5_000, 60_000, semilla = 3)
        assertTrue(m.porcentajeCapturado > inicio)
        assertTrue(m.porcentajeCapturado >= 58)
        m.alPausar()
    }

    @Test fun `un salto adelante no marca lo saltado`() {
        val almacen = AlmacenLineal()
        val (m, mem) = nueva(almacen)
        escuchar(m, 0, 20_000)
        escuchar(m, 60_000, 80_000)
        m.alPausar()
        val p = porcentajeGuardado(mem)
        assertTrue("p=$p", p in 38..42)
    }

    @Test fun `un hueco de lecturas corto se rellena`() {
        val almacen = AlmacenLineal()
        val (m, mem) = nueva(almacen)
        escuchar(m, 0, 40_000, pasoMs = 1500)
        m.alPausar()
        assertTrue(porcentajeGuardado(mem) in 38..40)
    }

    @Test fun `sin musica no se marca nada`() {
        val almacen = AlmacenLineal()
        val (m, mem) = nueva(almacen)
        escuchar(m, 0, 50_000, musica = false)
        m.alPausar()
        assertEquals(0, mem.tamano)
    }

    @Test fun `registro marca sin limite de notas`() {
        val r = RegistroDeNotas(maxNotas = 5)
        r.iniciar(60_000)
        for (i in 0 until 20) r.onHit(i * 100L, 0)
        var t = 0L
        while (t < 60_000) {
            r.alPosicion(t)
            t += 16
        }
        assertEquals(100, r.porcentaje())
    }

    @Test fun `recapturar deja la entrada vacia y las demas intactas`() {
        val almacen = AlmacenLineal()
        val (m, mem) = nueva(almacen)
        escuchar(m, 0, duracion)
        m.alPausar()
        mem.put(99L, 90_000L, RegistroDeNotas().also { r ->
            r.iniciar(90_000)
            for (i in 0 until 40) { r.alPosicion(i * 2000L); r.onHit(i * 2000L, i % 3) }
        }, "Otra", "X")
        assertTrue(mem.save())
        val antes = mem.instantanea()
        val k = (0 until antes.cantidad).first { antes.titulos[it] == "Tema" }
        val o = (0 until antes.cantidad).first { antes.titulos[it] == "Otra" }
        val pOtra = antes.porcentajes[o]
        assertTrue(mem.reiniciarCancion(antes.hashes[k], antes.duraciones[k]))
        assertTrue(mem.save())
        val otra = MemoriaDeCanciones(almacen)
        val d = otra.instantanea()
        assertEquals(2, d.cantidad)
        val k2 = (0 until d.cantidad).first { d.titulos[it] == "Tema" }
        val o2 = (0 until d.cantidad).first { d.titulos[it] == "Otra" }
        assertEquals("Artista", d.artistas[k2])
        assertEquals(0, d.escuchas[k2])
        assertEquals(-1, d.porcentajes[k2])
        assertEquals(pOtra, d.porcentajes[o2])
        assertEquals(0, otra.get(hash, duracion)!!.cantidad)
        assertEquals(null, otra.ritmo(hash, duracion))
    }

    @Test fun `recapturar con la cancion abierta la aprende desde cero`() {
        val almacen = AlmacenLineal()
        val (m, mem) = nueva(almacen)
        escuchar(m, 0, duracion)
        m.alPausar()
        escuchar(m, 0, 10_000)
        assertTrue(m.porcentajeCapturado >= 99)
        m.olvidarLoAprendido(hash, duracion.toInt())
        mem.reiniciarCancion(hash, duracion.toInt())
        assertEquals(0, m.porcentajeCapturado.coerceAtLeast(0))
        escuchar(m, 10_000, 50_000, semilla = 21)
        m.alPausar()
        val p = porcentajeGuardado(mem)
        assertTrue("p=$p", p in 38..42)
        assertFalse(m.grabando)
    }

    @Test fun `recapturar una cancion que no existe no hace nada`() {
        val mem = MemoriaDeCanciones(AlmacenLineal())
        assertFalse(mem.reiniciarCancion(5L, 1000))
    }

    @Test fun `confirmacion de recaptura pide dos pasos`() {
        val c = ConfirmacionDeBorrado()
        c.preguntar(1L, 1000, "T", "A")
        assertFalse(c.recapturando)
        c.pedirRecaptura()
        assertTrue(c.recapturando)
        assertTrue(c.abierta)
        c.cancelar()
        assertFalse(c.recapturando)
        c.preguntar(1L, 1000, "T", "A")
        assertFalse(c.recapturando)
        assertEquals("Se borra lo aprendido y se vuelve a capturar desde cero.", ConfirmacionDeBorrado.TEXTO_AVISO_RECAPTURA)
    }
}
