package com.dremarc.juegoderitmo

import java.io.File
import java.util.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private class AlmacenFalso : AlmacenDeBytes {
    var datos: ByteArray? = null
    var escrituras = 0
    override fun leer(): ByteArray? = datos
    override fun escribir(datos: ByteArray): Boolean {
        this.datos = datos.copyOf()
        escrituras++
        return true
    }
}

class MemoriaDeCancionesTest {
    private fun grabar(duracionMs: Long, porSegundo: Double, desde: Long = 0L, hasta: Long = duracionMs, semilla: Long = 1L): RegistroDeNotas {
        val r = RegistroDeNotas()
        r.iniciar(duracionMs)
        val rnd = Random(semilla)
        var t = desde
        while (t < hasta) {
            r.alPosicion(t)
            if (rnd.nextDouble() < porSegundo / 1000.0) r.onHit(t, rnd.nextInt(3))
            t += 1
        }
        return r
    }

    @Test
    fun codificacionIdaYVuelta() {
        val r = RegistroDeNotas()
        r.iniciar(60000)
        val esperado = ArrayList<Pair<Int, Int>>()
        var t = 100L
        val rnd = Random(3)
        while (t < 59000) {
            val k = rnd.nextInt(3)
            r.onHit(t, k)
            esperado.add(t.toInt() to k)
            t += 70 + rnd.nextInt(2000)
        }
        val bytes = r.finish()
        val dec = NotasGuardadas.decodificar(bytes, r.cantidad)!!
        assertEquals(esperado.size, dec.cantidad)
        for (i in esperado.indices) {
            assertEquals(esperado[i].first, dec.tiempo(i))
            assertEquals(esperado[i].second, dec.tecla(i))
        }
    }

    @Test
    fun dedupeYOrdenYTope() {
        val r = RegistroDeNotas(50)
        r.iniciar(10000)
        r.onHit(1000, 0)
        r.onHit(1030, 0)
        r.onHit(1030, 1)
        r.onHit(500, 2)
        assertEquals(3, r.cantidad)
        val n = r.aNotas()
        assertEquals(500, n.tiempo(0))
        for (i in 0 until 200) r.onHit(2000L + i * 100, 0)
        assertEquals(50, r.cantidad)
    }

    @Test
    fun medirTamanos() {
        val casos = listOf(
            Triple("2min denso", 120000L, 12.0),
            Triple("2min ralo", 120000L, 2.0),
            Triple("4min denso", 240000L, 12.0),
            Triple("4min ralo", 240000L, 2.0),
        )
        for ((nombre, dur, dens) in casos) {
            val r = grabar(dur, dens)
            val bytes = r.finish().size + r.mascaraCopia().size + 21
            println("TAMANO $nombre: notas=${r.cantidad} bytes=$bytes")
        }
        val almacen = AlmacenFalso()
        val mem = MemoriaDeCanciones(almacen)
        for (i in 0 until 200) {
            val r = grabar(240000L, 14.0, semilla = i.toLong())
            mem.put(i.toLong() * 7919L + 1, 240000L, r, "Titulo $i", "Artista")
        }
        assertTrue(mem.save())
        val tam = almacen.datos!!.size
        println("TAMANO archivo 200 canciones densas 4min (cap 3000 notas): bytes=$tam")
        assertTrue(tam <= 1_500_000)
        assertEquals(200, mem.tamano)
    }

    @Test
    fun guardaYRecargaYToleraDuracion() {
        val almacen = AlmacenFalso()
        val mem = MemoriaDeCanciones(almacen)
        val k = MemoriaDeCanciones.clave("Song  Name!", "The Artist")
        assertEquals(k, MemoriaDeCanciones.clave("song name", "the artist"))
        val r = grabar(180000L, 6.0)
        mem.put(k, 180000L, r, "Song Name", "The Artist")
        mem.save()
        val otra = MemoriaDeCanciones(almacen)
        val n = otra.get(k, 181500L)!!
        assertEquals(r.cantidad, n.cantidad)
        assertNull(otra.get(k, 190000L))
        assertNull(otra.get(k + 1, 180000L))
    }

    @Test
    fun noEscribeSiNoHayCambios() {
        val almacen = AlmacenFalso()
        val mem = MemoriaDeCanciones(almacen)
        mem.put(1L, 100000L, grabar(100000L, 4.0), "t")
        mem.save()
        mem.save()
        assertEquals(1, almacen.escrituras)
    }

    @Test
    fun archivoCorruptoOTruncadoSeIgnora() {
        val almacen = AlmacenFalso()
        val mem = MemoriaDeCanciones(almacen)
        mem.put(1L, 100000L, grabar(100000L, 4.0), "t")
        mem.save()
        val bueno = almacen.datos!!
        val casos = ArrayList<ByteArray>()
        casos.add(bueno.copyOf(bueno.size / 2))
        casos.add(bueno.copyOf(3))
        casos.add(ByteArray(0))
        casos.add(bueno.copyOf().also { it[10] = (it[10] + 1).toByte() })
        casos.add(ByteArray(500) { 0x7F })
        val rnd = Random(5)
        casos.add(ByteArray(2000).also { rnd.nextBytes(it) })
        for (c in casos) {
            val a = AlmacenFalso()
            a.datos = c
            val m = MemoriaDeCanciones(a)
            assertEquals(0, m.tamano)
            assertNull(m.get(1L, 100000L))
            assertTrue(m.put(2L, 100000L, grabar(100000L, 4.0), "t"))
            assertTrue(m.save())
        }
    }

    @Test
    fun archivoRealEscribeAtomico() {
        val dir = File(System.getProperty("java.io.tmpdir"), "memoria_test_" + System.nanoTime())
        dir.mkdirs()
        val f = File(dir, "canciones.bin")
        val mem = MemoriaDeCanciones(AlmacenEnArchivo(f))
        mem.put(1L, 100000L, grabar(100000L, 4.0), "t")
        assertTrue(mem.save())
        assertTrue(f.isFile)
        assertFalse(File(dir, "canciones.bin.tmp").exists())
        assertNotNull(MemoriaDeCanciones(AlmacenEnArchivo(f)).get(1L, 100000L))
        dir.deleteRecursively()
    }

    @Test
    fun mezclaPorCobertura() {
        val almacen = AlmacenFalso()
        val mem = MemoriaDeCanciones(almacen)
        val dur = 100000L
        val rnd = Random(11)
        val reales = ArrayList<Pair<Long, Int>>()
        var t = 200L
        while (t < dur - 1000) {
            reales.add(t to rnd.nextInt(3))
            t += 150 + rnd.nextInt(400)
        }
        fun grabarReal(desde: Long, hasta: Long): RegistroDeNotas {
            val r = RegistroDeNotas()
            r.iniciar(dur)
            var p = desde
            while (p < hasta) {
                r.alPosicion(p)
                p += 100
            }
            for ((tt, k) in reales) if (tt in desde until hasta) r.onHit(tt, k)
            return r
        }
        val a = grabarReal(50000, dur)
        mem.put(1L, dur, a, "t")
        val covA = mem.cobertura(1L, dur)
        assertTrue(covA in 0.45f..0.55f)
        val b = grabarReal(0, 50000)
        assertTrue(mem.put(1L, dur, b, "t"))
        val total = mem.get(1L, dur)!!
        assertEquals(reales.size, total.cantidad)
        assertTrue(mem.cobertura(1L, dur) > 0.95f)
        val peor = grabarReal(80000, dur)
        assertFalse(mem.put(1L, dur, peor, "t"))
        assertEquals(reales.size, mem.get(1L, dur)!!.cantidad)
    }

    private fun cancionDeReferencia(): NotasGuardadas {
        val r = RegistroDeNotas()
        r.iniciar(200000)
        val rnd = Random(21)
        var t = 500L
        while (t < 190000) {
            r.onHit(t, rnd.nextInt(3))
            t += 120 + rnd.nextInt(380)
        }
        return r.aNotas()
    }

    private fun vivosCon(notas: NotasGuardadas, al: AlineadorDeNotas, desdeIdx: Int, cuantos: Int, desfase: Int) {
        for (i in desdeIdx until minOf(desdeIdx + cuantos, notas.cantidad)) {
            val pos = notas.tiempo(i) + desfase
            al.alPosicion(pos.toLong())
            al.onHit(pos.toLong(), notas.tecla(i), notas)
        }
    }

    @Test
    fun alineacionRecuperaDesfaseInyectado() {
        val notas = cancionDeReferencia()
        for (d in intArrayOf(200, -200, 120, -50, 0)) {
            val al = AlineadorDeNotas()
            vivosCon(notas, al, 100, 20, d)
            assertTrue("d=$d est=${al.desfaseMs}", Math.abs(al.desfaseMs - d) <= 20)
            assertTrue("conf=${al.confianza}", al.confianza > 0.8f)
        }
    }

    @Test
    fun alineacionToleraRuidoYFaltantes() {
        val notas = cancionDeReferencia()
        val rnd = Random(2)
        val al = AlineadorDeNotas()
        for (i in 200 until 260) {
            if (rnd.nextInt(4) == 0) continue
            val pos = notas.tiempo(i) + 180 + rnd.nextInt(21) - 10
            al.alPosicion(pos.toLong())
            al.onHit(pos.toLong(), notas.tecla(i), notas)
            if (rnd.nextInt(5) == 0) al.onHit(pos + 37L, rnd.nextInt(3), notas)
        }
        assertTrue("est=${al.desfaseMs}", Math.abs(al.desfaseMs - 180) <= 25)
        assertTrue("conf=${al.confianza}", al.confianza > 0.5f)
    }

    @Test
    fun alineacionSeReestimaTrasSalto() {
        val notas = cancionDeReferencia()
        val al = AlineadorDeNotas()
        vivosCon(notas, al, 100, 20, 200)
        assertTrue(Math.abs(al.desfaseMs - 200) <= 20)
        vivosCon(notas, al, 400, 20, -150)
        assertTrue("est=${al.desfaseMs}", Math.abs(al.desfaseMs + 150) <= 20)
        assertTrue(al.confianza > 0.8f)
    }

    @Test
    fun consultaSinAsignarYConDesfase() {
        val notas = cancionDeReferencia()
        val tiempos = IntArray(64)
        val teclas = ByteArray(64)
        val n = notas.entre(10000, 2000, 150, tiempos, teclas)
        assertTrue(n > 0)
        for (i in 0 until n) assertTrue(tiempos[i] >= 10000 && tiempos[i] < 12000)
        val chico = IntArray(2)
        assertEquals(2, notas.entre(10000, 2000, 0, chico, ByteArray(2)))
        assertEquals(0, notas.entre(500000, 2000, 0, tiempos, teclas))
    }

    @Test
    fun unSoloRetrocesoSeIgnoraYDosReseteanElAlineador() {
        val notas = cancionDeReferencia()
        val al = AlineadorDeNotas()
        vivosCon(notas, al, 100, 20, 200)
        val conf = al.confianza
        val ultima = (notas.tiempo(119) + 200).toLong()
        al.alPosicion(ultima - 2000L)
        al.alPosicion(ultima + 50L)
        assertEquals(conf, al.confianza, 0f)
        al.alPosicion(ultima - 2000L)
        al.alPosicion(ultima - 2100L)
        assertEquals(0f, al.confianza, 0f)
    }

    @Test
    fun sesionConDesfaseSeResta() {
        val d = 180
        val n = IntArray(40) { 1000 + it * 1500 }
        val base = NotasGuardadas(n, ByteArray(40) { (it % 3).toByte() }, 40)
        val desplazada = MemoriaDeLaCancion.desplazar(NotasGuardadas(IntArray(40) { n[it] + d }, base.teclas, 40), d)
        for (i in 0 until 40) assertEquals(n[i], desplazada.tiempos[i])
        val m = MemoriaDeLaCancion.desplazarMascara(byteArrayOf(0b00001100), 2000)
        assertEquals(0b00000011, m[0].toInt())
    }

    @Test
    fun sinFusionarSoloReemplazaSiCubreMas() {
        val mem = MemoriaDeCanciones(AlmacenFalso())
        val dur = 100000L
        val a = grabar(dur, 4.0, 0, 50000, 1L)
        mem.put(1L, dur, a, "t")
        val menos = grabar(dur, 4.0, 0, 30000, 2L)
        assertFalse(mem.put(1L, dur, menos.aNotas(), menos.mascaraCopia(), false, "t"))
        assertEquals(a.cantidad, mem.get(1L, dur)!!.cantidad)
        val mas = grabar(dur, 4.0, 0, 90000, 3L)
        assertTrue(mem.put(1L, dur, mas.aNotas(), mas.mascaraCopia(), false, "t"))
        assertEquals(mas.cantidad, mem.get(1L, dur)!!.cantidad)
        assertTrue(mem.cobertura(1L, dur) > 0.85f)
    }

    @Test
    fun registroDejaDeMarcarTrasElTope() {
        val r = RegistroDeNotas(5)
        r.iniciar(100000)
        for (i in 0 until 5) r.onHit(i * 100L, 0)
        val antes = r.cobertura
        r.alPosicion(50000)
        assertEquals(antes, r.cobertura, 0f)
    }

    @Test
    fun cancionConocidaSeGuardaSiempreAlTerminar() {
        val almacen = AlmacenFalso()
        val mem = MemoriaDeCanciones(almacen)
        mem.put(1L, 100000L, grabar(100000L, 4.0), "t")
        mem.save()
        val antes = almacen.escrituras
        mem.get(1L, 100000L)
        mem.save()
        assertEquals(antes + 1, almacen.escrituras)
    }

    @Test
    fun lecturaFijaLaHoraJuntoALaFicha() {
        val f = FichaDeMusica("a", "b", "c", 100000L, 5000L, true)
        val l = LecturaDeMusica(f, 1000L)
        assertEquals(5000L, l.fichaEn(1000L)!!.posicionMs)
        assertEquals(5700L, l.fichaEn(1700L)!!.posicionMs)
        assertEquals(5000L, LecturaDeMusica(f.copy(reproduciendo = false), 0L).fichaEn(9000L)!!.posicionMs)
    }

    private fun muestrearRitmo(c: CapturaDeRitmo, segundos: Int, periodoInicial: Double, crecimientoPorSegundo: Double) {
        var hora = 0.0
        var periodo = periodoInicial
        for (k in 0 until segundos * 20) {
            c.muestrear(periodo, (periodo - hora % periodo) % periodo, 0.9f, hora, hora)
            hora += 50.0
            periodo *= 1.0 + crecimientoPorSegundo / 20.0
        }
    }

    @Test
    fun unaRampaLentaDeTempoNoSeFirma() {
        val c = CapturaDeRitmo()
        muestrearRitmo(c, 20, 500.0, 0.01)
        assertFalse(c.valido)
    }

    @Test
    fun unTempoFirmeSeFirma() {
        val c = CapturaDeRitmo()
        muestrearRitmo(c, 8, 500.0, 0.0)
        assertTrue(c.valido)
    }

    @Test fun `la validacion sin copiar da lo mismo que decodificar`() {
        val azar = Random(9)
        repeat(3000) {
            val largo = azar.nextInt(40)
            val datos = ByteArray(largo) { (if (azar.nextInt(4) == 0) azar.nextInt(256) else azar.nextInt(128)).toByte() }
            val cantidad = azar.nextInt(largo + 3) - 1
            assertEquals(NotasGuardadas.decodificar(datos, cantidad) != null, NotasGuardadas.esValida(datos, cantidad))
        }
    }
}
