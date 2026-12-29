package com.dremarc.juegoderitmo

import java.util.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private class AlmacenDeBorrado : AlmacenDeBytes {
    var datos: ByteArray? = null
    override fun leer(): ByteArray? = datos
    override fun escribir(datos: ByteArray): Boolean {
        this.datos = datos.copyOf()
        return true
    }
}

class BorrarCancionTest {
    private fun grabar(duracionMs: Long, semilla: Long): RegistroDeNotas {
        val r = RegistroDeNotas()
        r.iniciar(duracionMs)
        val rnd = Random(semilla)
        var t = 0L
        while (t < duracionMs) {
            r.alPosicion(t)
            if (rnd.nextDouble() < 0.006) r.onHit(t, rnd.nextInt(3))
            t += 1
        }
        return r
    }

    private fun llenar(almacen: AlmacenDeBorrado, n: Int): MemoriaDeCanciones {
        val mem = MemoriaDeCanciones(almacen)
        for (i in 0 until n) mem.put(1000L + i * 7919L, 120_000L + i * 10_000L, grabar(120_000L + i * 10_000L, i + 1L), "Tema $i", "Artista $i")
        assertTrue(mem.save())
        return mem
    }

    @Test fun `borrar una cancion deja las demas intactas y el archivo se lee`() {
        val almacen = AlmacenDeBorrado()
        val mem = llenar(almacen, 5)
        val antes = mem.instantanea()
        val k = (0 until antes.cantidad).first { antes.titulos[it] == "Tema 2" }
        assertTrue(mem.borrar(antes.hashes[k], antes.duraciones[k]))
        assertTrue(mem.save())
        val otra = MemoriaDeCanciones(almacen)
        assertEquals(4, otra.tamano)
        val d = otra.instantanea()
        val titulos = d.titulos.toSet()
        assertEquals(setOf("Tema 0", "Tema 1", "Tema 3", "Tema 4"), titulos)
        assertNull(otra.get(1000L + 2 * 7919L, 140_000L))
        for (i in listOf(0, 1, 3, 4)) assertNotNull("Tema $i", otra.get(1000L + i * 7919L, 120_000L + i * 10_000L))
        assertNotNull(CodecDeCanciones.decodificar(almacen.datos!!))
    }

    @Test fun `el indice sigue consistente tras borrar`() {
        val almacen = AlmacenDeBorrado()
        val mem = llenar(almacen, 6)
        assertTrue(mem.borrar(1000L, 120_000))
        assertTrue(mem.borrar(1000L + 5 * 7919L, 170_000))
        for (i in 1..4) assertNotNull("Tema $i", mem.get(1000L + i * 7919L, 120_000L + i * 10_000L))
        assertNull(mem.get(1000L, 120_000L))
        assertEquals(4, mem.tamano)
    }

    @Test fun `borrar algo que no existe no cambia nada`() {
        val almacen = AlmacenDeBorrado()
        val mem = llenar(almacen, 3)
        assertFalse(mem.borrar(42L, 120_000))
        assertFalse(mem.borrar(1000L, 99_000))
        assertEquals(3, mem.tamano)
    }

    @Test fun `borrar todas deja el archivo valido y vacio`() {
        val almacen = AlmacenDeBorrado()
        val mem = llenar(almacen, 2)
        assertTrue(mem.borrar(1000L, 120_000))
        assertTrue(mem.borrar(1000L + 7919L, 130_000))
        assertTrue(mem.save())
        assertEquals(0, MemoriaDeCanciones(almacen).tamano)
    }

    @Test fun `la instantanea trae identificadores alineados con las filas`() {
        val almacen = AlmacenDeBorrado()
        val mem = llenar(almacen, 4)
        val s = mem.instantanea()
        for (i in 0 until s.cantidad) {
            val n = s.titulos[i].removePrefix("Tema ").toInt()
            assertEquals(1000L + n * 7919L, s.hashes[i])
            assertEquals(120_000 + n * 10_000, s.duraciones[i])
        }
    }

    @Test fun `la caja nace cerrada y confirmar no borra nada`() {
        val c = ConfirmacionDeBorrado()
        assertFalse(c.abierta)
        assertFalse(c.confirmar())
    }

    @Test fun `preguntar abre con la seleccion y confirmar la cierra una sola vez`() {
        val c = ConfirmacionDeBorrado()
        c.preguntar(7L, 1000, "Tema", "Artista")
        assertTrue(c.abierta)
        assertEquals(7L, c.hash)
        assertEquals(1000, c.duracion)
        assertEquals("Tema", c.titulo)
        assertEquals("Artista", c.artista)
        assertTrue(c.confirmar())
        assertFalse(c.abierta)
        assertFalse(c.confirmar())
    }

    @Test fun `cancelar cierra y no hay caducidad por tiempo`() {
        val c = ConfirmacionDeBorrado()
        c.preguntar(7L, 1000, "Tema", "")
        Thread.sleep(20)
        assertTrue(c.abierta)
        c.cancelar()
        assertFalse(c.abierta)
        assertFalse(c.confirmar())
    }

    @Test fun `preguntar por otra cancion cambia la seleccion`() {
        val c = ConfirmacionDeBorrado()
        c.preguntar(7L, 1000, "A", "x")
        c.preguntar(8L, 2000, "B", "")
        assertEquals(8L, c.hash)
        assertEquals(2000, c.duracion)
        assertEquals("B", c.titulo)
        assertEquals("", c.artista)
        assertTrue(c.confirmar())
    }

    @Test fun `la vista borra y refresca la lista`() {
        val almacen = AlmacenDeBorrado()
        val mem = llenar(almacen, 3)
        val vista = VistaDeCanciones({ mem }, { it.run() })
        vista.abrir()
        assertEquals(3, vista.instantanea!!.cantidad)
        val s = vista.instantanea!!
        vista.borrar(s.hashes[0], s.duraciones[0])
        assertEquals(2, vista.instantanea!!.cantidad)
        assertEquals(2, MemoriaDeCanciones(almacen).tamano)
    }

    @Test fun `borrar la cancion abierta no se reescribe al terminar`() {
        val almacen = AlmacenDeBorrado()
        val mem = llenar(almacen, 3)
        val h = 1000L + 7919L
        val d = 130_000L
        mem.abrir(h, d, "Tema 1", "Artista 1")
        assertTrue(mem.borrar(h, d.toInt()))
        assertFalse(mem.put(h, d, grabar(d, 9L), "Tema 1", "Artista 1"))
        assertFalse(mem.ponerRitmo(h, d, "Tema 1", "Artista 1", RitmoGuardado(500.0, 100.0, 0.9f)))
        assertTrue(mem.save())
        assertEquals(2, MemoriaDeCanciones(almacen).tamano)
        mem.abrir(h, d, "Tema 1", "Artista 1")
        assertTrue(mem.put(h, d, grabar(d, 9L), "Tema 1", "Artista 1"))
        assertEquals(3, mem.tamano)
    }

    @Test fun `borrar una cancion que no esta abierta no bloquea su siguiente escucha`() {
        val almacen = AlmacenDeBorrado()
        val mem = llenar(almacen, 3)
        val h = 1000L + 7919L
        val d = 130_000L
        mem.abrir(1000L, 120_000L, "Tema 0", "Artista 0")
        assertTrue(mem.borrar(h, d.toInt()))
        mem.abrir(h, d, "Tema 1", "Artista 1")
        assertTrue(mem.put(h, d, grabar(d, 9L), "Tema 1", "Artista 1"))
    }

    @Test fun `si guardar falla tras borrar la vista avisa y reintenta`() {
        val almacen = object : AlmacenDeBytes {
            var datos: ByteArray? = null
            var falla = false
            override fun leer(): ByteArray? = datos
            override fun escribir(datos: ByteArray): Boolean {
                if (falla) return false
                this.datos = datos.copyOf()
                return true
            }
        }
        val mem = MemoriaDeCanciones(almacen)
        for (i in 0 until 3) mem.put(1000L + i * 7919L, 120_000L + i * 10_000L, grabar(120_000L + i * 10_000L, i + 1L), "Tema $i", "A")
        assertTrue(mem.save())
        val vista = VistaDeCanciones({ mem }, { it.run() })
        almacen.falla = true
        vista.borrar(1000L, 120_000)
        assertEquals(VistaDeCanciones.AVISO_DE_BORRADO, vista.aviso)
        almacen.falla = false
        assertTrue(mem.save())
        assertEquals(2, MemoriaDeCanciones(almacen).tamano)
        vista.borrar(1000L + 7919L, 130_000)
        assertEquals("", vista.aviso)
    }
}
