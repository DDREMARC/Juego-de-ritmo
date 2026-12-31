package com.dremarc.juegoderitmo

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

private const val DUR = 120_000L
private val HASH = MemoriaDeCanciones.clave("Cancion", "Artista")

private fun mascaraLlena(): ByteArray = ByteArray(15) { 0xFF.toByte() }

private fun cancion(cantidad: Int = 100, paso: Int = 500, sostenidaCada: Int = 4, sostenidaUnidades: Int = 20): NotasGuardadas {
    val t = IntArray(cantidad) { 1000 + it * paso }
    val k = ByteArray(cantidad)
    val d = ByteArray(cantidad) { if (it % sostenidaCada == 0) sostenidaUnidades.toByte() else 0 }
    return NotasGuardadas(t, k, cantidad, null, 0, d)
}

private fun plano(notas: NotasGuardadas, escuchas: Int = 1): CancionesPlano {
    val c = CancionesPlano(1)
    c.hashes[0] = HASH
    c.duraciones[0] = DUR.toInt()
    c.ultimos[0] = 5L
    c.cantidades[0] = notas.cantidad
    c.escuchas[0] = escuchas
    c.titulos[0] = "Cancion".toByteArray()
    c.artistas[0] = "Artista".toByteArray()
    c.mascaras[0] = mascaraLlena()
    c.notas[0] = notas.codificar()
    return c
}

class DuracionDeNotasTest {
    @Test fun `v4 ida y vuelta conserva las duraciones`() {
        val almacen = AlmacenEnMemoria()
        val m = MemoriaDeCanciones(almacen)
        val notas = cancion()
        assertTrue(m.put(HASH, DUR, notas, mascaraLlena(), true, "Cancion", "Artista"))
        assertTrue(m.save())
        assertEquals(4, almacen.datos!![0].toInt())
        val otra = MemoriaDeCanciones(almacen)
        val leida = otra.get(HASH, DUR)
        assertNotNull(leida)
        assertEquals(notas.cantidad, leida!!.cantidad)
        for (i in 0 until notas.cantidad) {
            assertEquals(notas.tiempo(i), leida.tiempo(i))
            assertEquals(notas.duracionMs(i), leida.duracionMs(i))
        }
        assertEquals(1000, leida.duracionMs(0))
        assertEquals(0, leida.duracionMs(1))
    }

    @Test fun `duraciones de largo distinto a la cantidad no se escriben`() {
        val notas = cancion(30)
        val c = plano(notas)
        c.duracionesDeNotas[0] = ByteArray(12) { 5 }
        val bytes = CodecDeCanciones.codificarReferencia(c)
        assertArrayEquals(CodecDeCanciones.codificarReferencia(plano(notas)), bytes)
        val r = CodecDeCanciones.decodificarReferencia(bytes)!!
        assertEquals(0, r.duracionesDeNotas[0].size)
        assertEquals(notas.cantidad, r.cantidades[0])
    }

    @Test fun `una cancion sin duraciones no lleva la bandera ni bytes de mas`() {
        val sin = NotasGuardadas(IntArray(30) { it * 400 }, ByteArray(30), 30)
        val bytesSin = CodecDeCanciones.codificarReferencia(plano(sin))
        val d = CodecDeCanciones.decodificarReferencia(bytesSin)!!
        assertEquals(0, d.duracionesDeNotas[0].size)
        val notas = cancion(30)
        val con = plano(notas)
        con.duracionesDeNotas[0] = notas.duracionesEmpacadas()
        assertEquals(30, con.duracionesDeNotas[0].size)
        val bytesCon = CodecDeCanciones.codificarReferencia(con)
        val sinDur = plano(notas)
        assertEquals(bytesCon.size - 30, CodecDeCanciones.codificarReferencia(sinDur).size)
        val r = CodecDeCanciones.decodificarReferencia(bytesCon)!!
        assertArrayEquals(notas.duracionesEmpacadas(), r.duracionesDeNotas[0])
    }

    private fun conViejo(version: Int): Pair<AlmacenEnMemoria, NotasGuardadas> {
        val notas = NotasGuardadas(IntArray(60) { 800 + it * 450 }, ByteArray(60) { (it % 3).toByte() }, 60)
        val c = CancionesPlano(1)
        c.hashes[0] = HASH
        c.duraciones[0] = DUR.toInt()
        c.ultimos[0] = 1_700_000_000_000L
        c.cantidades[0] = 60
        c.escuchas[0] = 4
        c.periodos[0] = 450f
        c.fases[0] = 20f
        c.confianzas[0] = 70
        c.titulos[0] = "Cancion".toByteArray()
        c.artistas[0] = "Artista".toByteArray()
        c.mascaras[0] = mascaraLlena()
        c.notas[0] = notas.codificar()
        val almacen = AlmacenEnMemoria()
        almacen.datos = when (version) {
            1 -> codificadorViejoV1(c)
            2 -> codificadorViejoV2(c)
            else -> codificadorViejoV3(c)
        }
        return almacen to notas
    }

    @Test fun `los archivos v1 v2 y v3 se leen con duracion cero y no pierden notas`() {
        for (v in 1..3) {
            val (almacen, esperadas) = conViejo(v)
            val m = MemoriaDeCanciones(almacen, { 1_800_000_000_000L })
            val leida = m.get(HASH, DUR)
            assertNotNull("v$v", leida)
            assertEquals(esperadas.cantidad, leida!!.cantidad)
            for (i in 0 until esperadas.cantidad) {
                assertEquals(esperadas.tiempo(i), leida.tiempo(i))
                assertEquals(esperadas.tecla(i), leida.tecla(i))
                assertEquals(0, leida.duracionMs(i))
            }
            assertTrue(m.save())
            val reescrito = almacen.datos!!
            assertEquals(4, reescrito[0].toInt())
            val otra = MemoriaDeCanciones(almacen).get(HASH, DUR)!!
            assertEquals(esperadas.cantidad, otra.cantidad)
            assertEquals(0, otra.duracionMs(3))
        }
    }

    @Test fun `un lector v3 viejo no puede leer v4`() {
        val c = plano(cancion(10))
        val bytes = CodecDeCanciones.codificarReferencia(c)
        assertEquals(4, bytes[0].toInt())
    }

    @Test fun `la fusion promedia la duracion como el tiempo`() {
        val almacen = AlmacenEnMemoria()
        val m = MemoriaDeCanciones(almacen)
        val primera = cancion(100, 500, 1, 0).let {
            NotasGuardadas(it.tiempos, it.teclas, it.cantidad, null, 0, ByteArray(100) { 10 })
        }
        assertTrue(m.put(HASH, DUR, primera, mascaraLlena(), true, "Cancion", "Artista"))
        val segunda = NotasGuardadas(primera.tiempos.copyOf(), primera.teclas.copyOf(), 100, null, 0, ByteArray(100) { 20 })
        assertTrue(m.put(HASH, DUR, segunda, mascaraLlena(), true, "Cancion", "Artista"))
        val r = m.get(HASH, DUR)!!
        assertEquals(100, r.cantidad)
        for (i in 0 until 100) {
            val u = r.duracionMs(i) / NotasGuardadas.UNIDAD_DE_DURACION_MS
            assertTrue("i=$i u=$u", u in 14..16)
        }
        val tercera = NotasGuardadas(primera.tiempos.copyOf(), primera.teclas.copyOf(), 100, null, 0, ByteArray(100) { 20 })
        assertTrue(m.put(HASH, DUR, tercera, mascaraLlena(), true, "Cancion", "Artista"))
        val r3 = m.get(HASH, DUR)!!
        val u3 = r3.duracionMs(5) / NotasGuardadas.UNIDAD_DE_DURACION_MS
        assertTrue("u3=$u3", u3 in 16..18)
    }

    @Test fun `si lo guardado no tenia duracion la primera que llega se queda`() {
        val almacen = AlmacenEnMemoria()
        val m = MemoriaDeCanciones(almacen)
        val vieja = NotasGuardadas(IntArray(100) { 1000 + it * 500 }, ByteArray(100), 100)
        assertTrue(m.put(HASH, DUR, vieja, mascaraLlena(), true, "Cancion", "Artista"))
        val nueva = NotasGuardadas(vieja.tiempos.copyOf(), vieja.teclas.copyOf(), 100, null, 0, ByteArray(100) { 12 })
        assertTrue(m.put(HASH, DUR, nueva, mascaraLlena(), true, "Cancion", "Artista"))
        val r = m.get(HASH, DUR)!!
        assertEquals(600, r.duracionMs(7))
    }

    @Test fun `una nota que se oye una sola vez conserva su duracion`() {
        val almacen = AlmacenEnMemoria()
        val m = MemoriaDeCanciones(almacen)
        val base = NotasGuardadas(IntArray(100) { 1000 + it * 500 }, ByteArray(100), 100, null, 0, ByteArray(100) { 8 })
        assertTrue(m.put(HASH, DUR, base, mascaraLlena(), true, "Cancion", "Artista"))
        val otra = NotasGuardadas(IntArray(100) { 1000 + it * 500 }, ByteArray(100), 100, null, 0, ByteArray(100) { 8 })
        otra.tiempos[50] += 200
        assertTrue(m.put(HASH, DUR, otra, mascaraLlena(), true, "Cancion", "Artista"))
        val r = m.get(HASH, DUR)!!
        for (i in 0 until r.cantidad) assertEquals("i=$i", 400, r.duracionMs(i))
    }

    @Test fun `el registro mide cuanto aguanta cada nota`() {
        val r = RegistroDeNotas()
        r.iniciar(60_000)
        r.onHit(1000, 0)
        for (t in 1000..1900 step 20) r.alNivel(t.toLong(), 0, true)
        r.alNivel(2100, 0, false)
        r.alNivel(2300, 0, false)
        r.onHit(3000, 0)
        for (t in 3000..3100 step 20) r.alNivel(t.toLong(), 0, true)
        r.alNivel(3300, 0, false)
        r.onHit(4000, 1)
        r.onHit(5000, 2)
        for (t in 5000..9000 step 20) r.alNivel(t.toLong(), 2, true)
        val n = r.aNotas()
        assertEquals(4, n.cantidad)
        assertEquals(900, n.duracionMs(0))
        assertEquals(0, n.duracionMs(1))
        assertEquals(0, n.duracionMs(2))
        assertEquals(4000, n.duracionMs(3))
    }

    @Test fun `una nota repetida cierra la anterior y la duracion sigue a su nota al ordenar`() {
        val r = RegistroDeNotas()
        r.iniciar(60_000)
        r.onHit(5000, 0)
        for (t in 5000..5800 step 20) r.alNivel(t.toLong(), 0, true)
        r.onHit(1000, 1)
        for (t in 1000..1500 step 20) r.alNivel(t.toLong(), 1, true)
        r.onHit(6000, 0)
        val n = r.aNotas()
        assertEquals(1000, n.tiempo(0))
        assertEquals(500, n.duracionMs(0))
        assertEquals(5000, n.tiempo(1))
        assertEquals(800, n.duracionMs(1))
        assertEquals(0, n.duracionMs(2))
    }

    @Test fun `sin niveles la duracion queda en cero`() {
        val r = RegistroDeNotas()
        r.iniciar(60_000)
        for (i in 0 until 30) r.onHit(1000L + i * 400, i % 3)
        val n = r.aNotas()
        assertEquals(0, n.duracionesEmpacadas().size)
        for (i in 0 until n.cantidad) assertEquals(0, n.duracionMs(i))
    }

    @Test fun `entre devuelve las duraciones junto a cada nota`() {
        val notas = cancion(20, 500, 4, 20)
        val t = IntArray(32)
        val k = ByteArray(32)
        val d = ByteArray(32)
        val n = notas.entre(0, 10_000, 0, t, k, d)
        assertEquals(18, n)
        assertEquals(20, d[0].toInt())
        assertEquals(0, d[1].toInt())
        assertEquals(20, d[4].toInt())
    }

    @Test fun `desplazar conserva las duraciones`() {
        val notas = cancion(10, 500, 2, 6)
        val d = MemoriaDeLaCancion.desplazar(notas, 300)
        assertEquals(700, d.tiempo(0))
        assertEquals(300, d.duracionMs(0))
        assertEquals(0, d.duracionMs(1))
        assertEquals(300, d.duracionMs(2))
    }

    @Test fun `decision de memoria una cancion conocida arranca sin esperar a oir`() {
        assertFalse(DecisionDeMemoria.activa(true, false, 0f, 0))
        assertTrue(DecisionDeMemoria.activa(true, true, 0f, 0))
        assertTrue(DecisionDeMemoria.activa(true, true, 0f, AlineadorDeNotas.MIN_GOLPES - 1))
        assertFalse(DecisionDeMemoria.activa(true, true, 0.1f, 16))
        assertTrue(DecisionDeMemoria.activa(true, true, 0.3f, 16))
        assertFalse(DecisionDeMemoria.activa(true, false, 0.3f, 16))
        assertTrue(DecisionDeMemoria.activa(true, false, 0.45f, 16))
        assertFalse(DecisionDeMemoria.activa(false, true, 1f, 16))
    }

    @Test fun `decision de memoria una cancion alineada que cae no vuelve hasta recuperar la confianza`() {
        assertFalse(DecisionDeMemoria.activa(true, true, 0.1f, 16, true))
        assertFalse(DecisionDeMemoria.activa(true, true, 0f, 0, true))
        assertFalse(DecisionDeMemoria.activa(true, true, 0.3f, 16, true))
        assertTrue(DecisionDeMemoria.activa(true, true, 0.45f, 16, true))
    }

    @Test fun `una cancion conocida alineada que se pierde se apaga y no se enciende con el silencio`() {
        val almacen = almacenConocido()
        val mem = MemoriaDeLaCancion({ MemoriaDeCanciones(almacen) }, { it.run() })
        val f = FichaDeMusica("Cancion", "Artista", "app", DUR, 0L, true)
        val golpes = BooleanArray(RegistroDeNotas.TECLAS)
        var hora = 0.0
        fun golpe(pos: Long, tecla: Int) {
            java.util.Arrays.fill(golpes, false)
            golpes[tecla] = true
            hora += 50.0
            mem.avanzar(f, pos, true, true, 0f, golpes, true, hora)
        }
        mem.avanzar(f, 0L, true, true, 0f, golpes, false, hora)
        assertTrue(mem.activa)
        for (i in 0 until 10) golpe(1000L + i * 500L, 0)
        assertTrue(mem.confianza >= DecisionDeMemoria.UMBRAL_NUEVA)
        assertTrue(mem.activa)
        for (i in 0 until 20) golpe(6000L + i * 500L, 1)
        assertTrue(mem.confianza < DecisionDeMemoria.UMBRAL_CONOCIDA)
        assertFalse(mem.activa)
        golpe(30_000L, 1)
        assertFalse(mem.activa)
        assertEquals(MemoriaDeLaCancion.ALINEANDO, mem.estado)
        for (i in 0 until 3) golpe(31_000L + i * 500L, 0)
        assertFalse(mem.activa)
        for (i in 3 until 14) golpe(31_000L + i * 500L, 0)
        assertTrue(mem.confianza >= DecisionDeMemoria.UMBRAL_NUEVA)
        assertTrue(mem.activa)
    }

    @Test fun `cuantizar separa toque de sostenida`() {
        assertEquals(0, NotasGuardadas.cuantizar(0))
        assertEquals(0, NotasGuardadas.cuantizar(249))
        assertEquals(5, NotasGuardadas.cuantizar(250))
        assertEquals(20, NotasGuardadas.cuantizar(1000))
        assertEquals(255, NotasGuardadas.cuantizar(60_000))
        assertTrue(NotasGuardadas.esSostenida(250))
        assertFalse(NotasGuardadas.esSostenida(200))
    }

    private fun almacenConocido(): AlmacenEnMemoria {
        val almacen = AlmacenEnMemoria()
        val m = MemoriaDeCanciones(almacen)
        val notas = cancion(100, 500, 4, 20)
        repeat(3) { assertTrue(m.put(HASH, DUR, notas, mascaraLlena(), true, "Cancion", "Artista")) }
        assertEquals(3, m.escuchas(HASH, DUR))
        assertTrue(m.save())
        return almacen
    }

    @Test fun `con una cancion conocida las notas salen de la memoria sin oir nada`() {
        val almacen = almacenConocido()
        val e = Escena2(almacen = almacen)
        e.conMemoria = true
        e.golpesActivos = false
        e.tocando = false
        e.hastaJugando()
        var desdeMemoria = 0
        var sostenidas = 0
        var toques = 0
        repeat(60 * 25) {
            e.cuadro()
            val p = e.partida
            if (p.fuenteDeLasCaidas == Partida.FUENTE_GUARDADAS) {
                for (i in 0 until p.cantidadDeNotasCayendo) {
                    desdeMemoria++
                    if (p.esSostenidaLaNotaCayendo(i)) {
                        sostenidas++
                        val recortada = NotasGuardadas.duracionRecortada(1000.0, 500.0)
                        val d = p.duracionDeNotaCayendoMs(i)
                        assertTrue("duracion $d", abs(d - recortada) < 0.001 || abs(d - 1000.0) < 0.001)
                        assertTrue(p.largoDeNotaCayendo(i) > 0f)
                    } else {
                        toques++
                        assertEquals(0f, p.largoDeNotaCayendo(i), 0f)
                    }
                }
            }
        }
        assertEquals(MemoriaDeLaCancion.USANDO, e.memoria.estado)
        assertTrue("desdeMemoria $desdeMemoria", desdeMemoria > 30)
        assertTrue("sostenidas $sostenidas", sostenidas > 0)
        assertTrue("toques $toques", toques > 0)
    }

    @Test fun `una cancion desconocida sigue usando las predichas`() {
        val e = Escena2()
        e.conMemoria = true
        e.golpesActivos = true
        e.tocando = false
        e.hastaJugando()
        e.correr(20f)
        assertEquals(Partida.FUENTE_PREDICHAS, e.partida.fuenteDeLasCaidas)
        for (i in 0 until e.partida.cantidadDeNotasCayendo) assertFalse(e.partida.esSostenidaLaNotaCayendo(i))
    }

    @Test fun `una cancion vista una sola vez no se da por conocida sin oir`() {
        val almacen = AlmacenEnMemoria()
        val m = MemoriaDeCanciones(almacen)
        assertTrue(m.put(HASH, DUR, cancion(100, 500, 4, 20), mascaraLlena(), true, "Cancion", "Artista"))
        assertTrue(m.save())
        val e = Escena2(almacen = almacen)
        e.conMemoria = true
        e.golpesActivos = false
        e.tocando = false
        e.hastaJugando()
        e.correr(10f)
        assertTrue(e.memoria.estado != MemoriaDeLaCancion.USANDO)
    }

    @Test fun `mantener la tecla en una sostenida guardada da puntos y en un toque no`() {
        fun jugar(cuadrosSosteniendo: Int): Int {
            val almacen = AlmacenEnMemoria()
            val m = MemoriaDeCanciones(almacen)
            val u = 20
            val base = cancion(100, 2000, 1, u)
            val notas = NotasGuardadas(IntArray(100) { 3000 + it * 2000 }, base.teclas, 100, null, 0, base.duraciones)
            repeat(3) { m.put(HASH, DUR, notas, mascaraLlena(), true, "Cancion", "Artista") }
            m.save()
            val e = Escena2(almacen = almacen)
            e.conMemoria = true
            e.golpesActivos = false
            e.tocando = false
            e.hastaJugando()
            var antes = -1
            var sosteniendo = 0
            repeat(60 * 40) {
                e.cuadro()
                val p = e.partida
                for (i in 0 until p.cantidadDeNotasCayendo) {
                    if (p.fuenteDeLasCaidas != Partida.FUENTE_GUARDADAS || p.estadoDeNotaCayendo(i) == NotaPredicha.FALLIDA) continue
                    if (p.progresoDeNotaCayendo(i) >= 0.995f && sosteniendo == 0) {
                        if (antes < 0) antes = p.puntos
                        p.teclaAbajo(p.teclaDeNotaCayendo(i), true)
                        p.tocarNota(p.teclaDeNotaCayendo(i))
                        sosteniendo = cuadrosSosteniendo
                    }
                }
                if (sosteniendo > 0) {
                    sosteniendo--
                    if (sosteniendo == 0) for (k in 0 until 3) p.teclaAbajo(k, false)
                }
            }
            return e.partida.puntos - maxOf(antes, 0)
        }
        val conSostenida = jugar(80)
        val soloToques = jugar(2)
        assertTrue("sostenida $conSostenida toques $soloToques", conSostenida > soloToques)
    }
}
