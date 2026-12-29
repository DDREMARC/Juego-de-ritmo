package com.dremarc.juegoderitmo

import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.io.File
import java.util.Random
import java.util.zip.CRC32
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private const val DIA = MemoriaDeCanciones.DIA_MS
private const val INICIO = 1_700_000_000_000L

private fun notasDe(semilla: Long, cantidad: Int, duracionMs: Int): NotasGuardadas {
    val rnd = Random(semilla)
    val t = IntArray(cantidad) { rnd.nextInt(duracionMs) }
    t.sort()
    val k = ByteArray(cantidad) { rnd.nextInt(3).toByte() }
    return NotasGuardadas(t, k, cantidad)
}

private fun mascaraLlena(duracionMs: Int): ByteArray {
    val buckets = (duracionMs + 999) / 1000
    return ByteArray((buckets + 7) / 8) { 0xFF.toByte() }
}

private fun codificarFormatoViejo(entradas: List<Triple<Long, Pair<Int, Int>, Pair<NotasGuardadas, ByteArray>>>): ByteArray {
    val bos = ByteArrayOutputStream()
    val out = DataOutputStream(bos)
    out.writeByte(1)
    out.writeShort(entradas.size)
    for ((hash, durYUlt, notasYMascara) in entradas) {
        val (notas, mascara) = notasYMascara
        val nb = notas.codificar()
        out.writeLong(hash)
        out.writeInt(durYUlt.first)
        out.writeInt(durYUlt.second)
        out.writeShort(notas.cantidad)
        out.writeShort(mascara.size)
        out.writeInt(nb.size)
        out.write(mascara)
        out.write(nb)
    }
    out.flush()
    val cuerpo = bos.toByteArray()
    val crc = CRC32()
    crc.update(cuerpo, 0, cuerpo.size)
    val fin = ByteArray(cuerpo.size + 4)
    System.arraycopy(cuerpo, 0, fin, 0, cuerpo.size)
    val c = crc.value
    fin[cuerpo.size] = (c shr 24).toByte()
    fin[cuerpo.size + 1] = (c shr 16).toByte()
    fin[cuerpo.size + 2] = (c shr 8).toByte()
    fin[cuerpo.size + 3] = c.toByte()
    return fin
}

private fun varint(out: DataOutputStream, valor: Int) {
    var v = valor
    while ((v and 0x7F.inv()) != 0) {
        out.writeByte((v and 0x7F) or 0x80)
        v = v ushr 7
    }
    out.writeByte(v)
}

private fun codificarMuchasSoloConRitmo(cantidad: Int): ByteArray {
    val bos = ByteArrayOutputStream()
    val out = DataOutputStream(bos)
    out.writeByte(2)
    varint(out, cantidad)
    for (i in 0 until cantidad) {
        out.writeLong(i.toLong() * 31L + 7L)
        varint(out, 200_000)
        out.writeLong(INICIO + i)
        varint(out, 0)
        varint(out, 0)
        varint(out, 0)
        out.writeByte(1)
        out.writeFloat(500f)
        out.writeFloat(120f)
        out.writeByte(80)
        val titulo = "t$i".toByteArray(Charsets.UTF_8)
        varint(out, titulo.size)
        out.write(titulo)
        varint(out, 0)
    }
    out.flush()
    val cuerpo = bos.toByteArray()
    val crc = CRC32()
    crc.update(cuerpo, 0, cuerpo.size)
    val c = crc.value.toInt()
    val fin = ByteArrayOutputStream()
    fin.write(cuerpo)
    DataOutputStream(fin).writeInt(c)
    return fin.toByteArray()
}

class CancionesCapturadasTest {
    private var ahora = INICIO
    private var caducidad = 0

    private fun memoria(almacen: AlmacenDeBytes): MemoriaDeCanciones =
        MemoriaDeCanciones(almacen, { ahora }, { CaducidadDeCanciones.dias(caducidad) })

    @Test
    fun formatoNuevoIdaYVueltaConNombresYRitmo() {
        val almacen = AlmacenEnMemoria()
        val m = memoria(almacen)
        val notas = notasDe(1, 300, 200_000)
        assertTrue(m.put(11L, 200_000L, notas, mascaraLlena(200_000), true, "Canción ñandú", "Artista Ü"))
        assertTrue(m.ponerRitmo(11L, 200_000L, "Canción ñandú", "Artista Ü", RitmoGuardado(500.0, 123.0, 0.8f)))
        assertTrue(m.save())
        assertEquals(MemoriaDeCanciones.VERSION, almacen.datos!![0].toInt())
        val otra = memoria(almacen)
        val rec = otra.abrir(11L, 200_000L, "Canción ñandú", "Artista Ü")!!
        assertEquals(300, rec.notas!!.cantidad)
        assertEquals(notas.tiempos[17], rec.notas!!.tiempos[17])
        assertEquals(500.0, rec.ritmo!!.periodoMs, 0.01)
        assertEquals(123.0, rec.ritmo!!.faseMs, 0.01)
        assertEquals(0.8f, rec.ritmo!!.confianza, 0.011f)
        val snap = otra.instantanea()
        assertEquals("Canción ñandú", snap.titulos[0])
        assertEquals("Artista Ü", snap.artistas[0])
        val texto = String(almacen.datos!!, Charsets.UTF_8)
        assertTrue(texto.contains("Canción ñandú"))
        assertTrue(texto.contains("Artista Ü"))
    }

    @Test
    fun nombresSeRecortanASesentaYCuatro() {
        val almacen = AlmacenEnMemoria()
        val m = memoria(almacen)
        val largo = "a".repeat(100)
        assertTrue(m.ponerRitmo(1L, 100_000L, largo, largo + "b", RitmoGuardado(600.0, 10.0, 0.9f)))
        m.save()
        val snap = memoria(almacen).instantanea()
        assertEquals(64, snap.titulos[0].length)
        assertEquals(64, snap.artistas[0].length)
    }

    @Test
    fun sinNombreNoSeGuardaNada() {
        val almacen = AlmacenEnMemoria()
        val m = memoria(almacen)
        assertFalse(m.put(1L, 100_000L, notasDe(2, 50, 100_000), mascaraLlena(100_000), true, ""))
        assertFalse(m.put(1L, 100_000L, notasDe(2, 50, 100_000), mascaraLlena(100_000), true, "   "))
        assertFalse(m.ponerRitmo(1L, 100_000L, "", "x", RitmoGuardado(500.0, 1.0, 0.9f)))
        assertTrue(m.save())
        assertEquals(0, almacen.escrituras)
        assertEquals(0, m.tamano)
    }

    @Test
    fun formatoViejoSeLeeYSusFechasSeFijanUnaSolaVez() {
        val almacen = AlmacenEnMemoria()
        val entradas = ArrayList<Triple<Long, Pair<Int, Int>, Pair<NotasGuardadas, ByteArray>>>()
        for (i in 0 until 5) entradas.add(Triple(100L + i, 200_000 to (i + 1) * 3, notasDe(i.toLong(), 100 + i, 200_000) to mascaraLlena(200_000)))
        almacen.datos = codificarFormatoViejo(entradas)
        val m = memoria(almacen)
        assertEquals(5, m.tamano)
        assertEquals(1, almacen.escrituras)
        assertEquals(MemoriaDeCanciones.VERSION, almacen.datos!![0].toInt())
        val rec = m.abrir(103L, 200_000L, "Nombre nuevo", "Quien")
        assertEquals(103, rec!!.notas!!.cantidad)
        assertNull(rec.ritmo)
        ahora += 400 * DIA
        val otra = memoria(almacen)
        val snap = otra.instantanea()
        assertEquals(5, snap.cantidad)
        for (f in snap.fechasMs) assertTrue(f in (INICIO - 10)..(INICIO + 10))
        assertEquals(1, almacen.escrituras)
        assertEquals(5, otra.tamano)
    }

    @Test
    fun formatoViejoConservaElOrdenYNoInventaNombres() {
        val almacen = AlmacenEnMemoria()
        val entradas = ArrayList<Triple<Long, Pair<Int, Int>, Pair<NotasGuardadas, ByteArray>>>()
        entradas.add(Triple(1L, 100_000 to 50, notasDe(1, 30, 100_000) to mascaraLlena(100_000)))
        entradas.add(Triple(2L, 100_000 to 10, notasDe(2, 30, 100_000) to mascaraLlena(100_000)))
        entradas.add(Triple(3L, 100_000 to 90, notasDe(3, 30, 100_000) to mascaraLlena(100_000)))
        almacen.datos = codificarFormatoViejo(entradas)
        val m = memoria(almacen)
        val snap = m.instantanea()
        assertEquals(3, snap.cantidad)
        for (i in 0 until 3) assertTrue(snap.sinNombre(i))
        assertTrue(snap.fechasMs[0] > snap.fechasMs[1] && snap.fechasMs[1] > snap.fechasMs[2])
        ahora += 1000
        m.abrir(2L, 100_000L, "Ahora con nombre", "Alguien")
        val despues = m.instantanea()
        assertEquals("Ahora con nombre", despues.titulos[0])
        assertFalse(despues.sinNombre(0))
        assertTrue(despues.sinNombre(1))
    }

    @Test
    fun formatoViejoTruncadoOCorruptoSeIgnora() {
        val almacen = AlmacenEnMemoria()
        val bueno = codificarFormatoViejo(listOf(Triple(1L, 100_000 to 1, notasDe(1, 30, 100_000) to mascaraLlena(100_000))))
        for (c in listOf(bueno.copyOf(bueno.size - 1), bueno.copyOf().also { it[12] = (it[12] + 1).toByte() })) {
            almacen.datos = c
            assertEquals(0, memoria(almacen).tamano)
        }
    }

    @Test
    fun seisMilCancionesNoSeExpulsanYSobrevivenAlArchivo() {
        val almacen = AlmacenEnMemoria()
        val m = memoria(almacen)
        val notas = notasDe(5, 40, 100_000)
        val mascara = mascaraLlena(100_000)
        for (i in 0 until 6000) {
            ahora += 1000
            assertTrue(m.put(i.toLong() * 13L + 1L, 100_000L, notas, mascara, true, "Titulo $i", "A"))
        }
        assertEquals(6000, m.tamano)
        assertTrue(m.save())
        val otra = memoria(almacen)
        assertEquals(6000, otra.tamano)
        assertNotNull(otra.get(0L * 13L + 1L, 100_000L))
        assertNotNull(otra.get(5999L * 13L + 1L, 100_000L))
    }

    @Test
    fun masDeSesentaYCincoMilCancionesCabenEnElFormato() {
        val almacen = AlmacenEnMemoria()
        almacen.datos = codificarMuchasSoloConRitmo(70_000)
        val m = memoria(almacen)
        assertEquals(70_000, m.tamano)
        ahora += 5
        m.ponerRitmo(1L, 200_000L, "nuevo", "", RitmoGuardado(500.0, 1.0, 0.5f))
        assertEquals(70_001, m.tamano)
        assertTrue(m.save())
        assertEquals(70_001, memoria(almacen).tamano)
    }

    @Test
    fun caducidadBorraSoloLoMasViejoQueElPeriodoConRelojFalso() {
        val almacen = AlmacenEnMemoria()
        val m = memoria(almacen)
        val edades = intArrayOf(5, 29, 31, 89, 91, 179, 181, 364, 366, 800)
        val notas = notasDe(3, 30, 100_000)
        val mascara = mascaraLlena(100_000)
        val horaFinal = INICIO + 1000L * DIA
        for ((i, e) in edades.withIndex()) {
            ahora = horaFinal - e * DIA
            assertTrue(m.put(i.toLong() + 1L, 100_000L, notas, mascara, true, "t$i"))
        }
        ahora = horaFinal
        assertEquals(10, m.tamano)
        assertEquals(0, m.contarCaducadas(0))
        assertEquals(8, m.contarCaducadas(30))
        assertEquals(6, m.contarCaducadas(90))
        assertEquals(4, m.contarCaducadas(180))
        assertEquals(2, m.contarCaducadas(365))
        assertEquals(10, m.tamano)
        assertEquals(0, m.purgar(0))
        assertEquals(10, m.tamano)
        assertEquals(2, m.purgar(365))
        assertEquals(8, m.tamano)
        assertEquals(2, m.purgar(180))
        assertEquals(6, m.tamano)
        m.save()
        val titulos = memoria(almacen).instantanea().titulos.toSet()
        assertEquals(setOf("t0", "t1", "t2", "t3", "t4", "t5"), titulos)
    }

    @Test
    fun caducidadPorAjusteSeAplicaAlSonarYNoBorraLaCancionQueSuena() {
        val almacen = AlmacenEnMemoria()
        val m = memoria(almacen)
        val notas = notasDe(3, 30, 100_000)
        val mascara = mascaraLlena(100_000)
        ahora = INICIO
        m.put(1L, 100_000L, notas, mascara, true, "vieja que suena")
        m.put(2L, 100_000L, notas, mascara, true, "vieja")
        ahora = INICIO + 200 * DIA
        m.put(3L, 100_000L, notas, mascara, true, "reciente")
        assertEquals(3, m.tamano)
        caducidad = 0
        assertNotNull(m.abrir(1L, 100_000L, "vieja que suena", ""))
        assertEquals(3, m.tamano)
        ahora += 60 * DIA
        caducidad = 2
        assertNotNull(m.abrir(1L, 100_000L, "vieja que suena", ""))
        assertEquals(2, m.tamano)
        assertNull(m.abrir(2L, 100_000L, "vieja", ""))
    }

    @Test
    fun nuncaNoBorraNada() {
        val almacen = AlmacenEnMemoria()
        val m = memoria(almacen)
        m.put(1L, 100_000L, notasDe(3, 30, 100_000), mascaraLlena(100_000), true, "t")
        ahora += 5000 * DIA
        caducidad = 0
        assertEquals(1, m.instantanea().cantidad)
    }

    @Test
    fun selectorPideConfirmarCuandoSeBorraria() {
        val almacen = AlmacenEnMemoria()
        val m = memoria(almacen)
        val notas = notasDe(3, 30, 100_000)
        val mascara = mascaraLlena(100_000)
        ahora = INICIO
        for (i in 0 until 7) m.put(i.toLong() + 1, 100_000L, notas, mascara, true, "v$i")
        ahora = INICIO + 100 * DIA
        m.put(50L, 100_000L, notas, mascara, true, "nueva")
        val aplicados = ArrayList<Int>()
        val selector = SelectorDeCaducidad(0) { aplicados.add(it) }
        val snap = m.instantanea()
        assertEquals(8, snap.cantidad)
        selector.tocar(snap, ahora)
        assertTrue(aplicados.isEmpty())
        assertEquals("Se borrarán 7 canciones. Toca otra vez para confirmar", selector.aviso)
        assertEquals("Borrar tras: 1 mes", selector.textoDelBoton)
        assertEquals(0, selector.indice)
        selector.tocar(snap, ahora)
        assertEquals(listOf(1), aplicados)
        assertEquals("", selector.aviso)
        assertEquals(1, selector.indice)
        assertEquals(7, m.purgar(30))
        val fresca = m.instantanea()
        assertEquals(1, fresca.cantidad)
        selector.tocar(fresca, ahora)
        assertEquals(listOf(1, 2), aplicados)
        selector.tocar(fresca, ahora)
        selector.tocar(fresca, ahora)
        selector.tocar(fresca, ahora)
        assertEquals(listOf(1, 2, 3, 4, 0), aplicados)
    }

    @Test
    fun selectorUnaSolaCancionYCancelarAlCerrar() {
        val m = memoria(AlmacenEnMemoria())
        ahora = INICIO
        m.put(1L, 100_000L, notasDe(3, 30, 100_000), mascaraLlena(100_000), true, "v")
        ahora = INICIO + 40 * DIA
        val aplicados = ArrayList<Int>()
        val selector = SelectorDeCaducidad(0) { aplicados.add(it) }
        selector.tocar(null, ahora)
        assertEquals(0, selector.indice)
        selector.tocar(m.instantanea(), ahora)
        assertEquals("Se borrará 1 canción. Toca otra vez para confirmar", selector.aviso)
        selector.cerrar()
        assertEquals("", selector.aviso)
        assertTrue(aplicados.isEmpty())
        assertEquals("Borrar tras: Nunca", selector.textoDelBoton)
    }

    @Test
    fun listaOrdenadaPorFechaRealYVistaEnSegundoPlano() {
        val almacen = AlmacenEnMemoria()
        val m = memoria(almacen)
        val notas = notasDe(3, 30, 100_000)
        val mascara = mascaraLlena(100_000)
        ahora = INICIO
        m.put(1L, 100_000L, notas, mascara, true, "A", "uno")
        ahora += 3 * DIA
        m.put(2L, 100_000L, notas, mascara, true, "B", "dos")
        ahora += 2 * DIA
        m.put(3L, 100_000L, notas, mascara, true, "C", "tres")
        ahora += DIA
        m.abrir(1L, 100_000L, "A", "uno")
        val pendientes = ArrayList<Runnable>()
        val vista = VistaDeCanciones({ m }, { pendientes.add(it) })
        vista.abrir()
        assertNull(vista.instantanea)
        assertTrue(vista.cargando)
        assertEquals(1, pendientes.size)
        pendientes[0].run()
        val s = vista.instantanea!!
        assertFalse(vista.cargando)
        assertEquals(listOf("A", "C", "B"), s.titulos.toList())
        assertEquals(listOf("uno", "tres", "dos"), s.artistas.toList())
        assertEquals("hoy", s.textosDeFecha[0])
        assertEquals("ayer", s.textosDeFecha[1])
        assertEquals("hace 3 días", s.textosDeFecha[2])
        vista.cerrar()
        assertNull(vista.instantanea)
        vista.abrir()
        vista.cerrar()
        pendientes[1].run()
        assertNull(vista.instantanea)
    }

    @Test
    fun textoDeFechaRelativo() {
        val f = INICIO
        assertEquals("hoy", InstantaneaDeCanciones.textoDeFecha(f + 1000, f))
        assertEquals("ayer", InstantaneaDeCanciones.textoDeFecha(f + DIA, f))
        assertEquals("hace 12 días", InstantaneaDeCanciones.textoDeFecha(f + 12 * DIA, f))
        assertEquals("hace 1 mes", InstantaneaDeCanciones.textoDeFecha(f + 45 * DIA, f))
        assertEquals("hace 4 meses", InstantaneaDeCanciones.textoDeFecha(f + 130 * DIA, f))
        assertEquals("hace 1 año", InstantaneaDeCanciones.textoDeFecha(f + 400 * DIA, f))
        assertEquals("hace 3 años", InstantaneaDeCanciones.textoDeFecha(f + 1200 * DIA, f))
    }

    @Test
    fun ajusteInvalidoCaeEnNunca() {
        assertEquals(0, CaducidadDeCanciones.valido(-3))
        assertEquals(0, CaducidadDeCanciones.valido(99))
        assertEquals(0, CaducidadDeCanciones.dias(99))
        assertEquals(365, CaducidadDeCanciones.dias(4))
        assertEquals(0, CaducidadDeCanciones.siguiente(4))
        assertEquals(0, PuenteFalso().caducidadDeCanciones)
    }

    private fun ficha(titulo: String, pos: Long, duracion: Long = 200_000L) =
        FichaDeMusica(titulo, "Artista", "App", duracion, pos, true)

    private fun correrCancion(
        mem: MemoriaDeLaCancion,
        ficha: FichaDeMusica,
        segundos: Int,
        periodo: Double,
        fase: Double,
        confianza: Float,
        acceso: Boolean = true,
        inicioMs: Long = 0L,
    ) {
        val golpes = BooleanArray(3)
        var hora = 10_000.0
        var pos = inicioMs
        val relojDeCancion = 40_000.0
        for (i in 0 until segundos * 60) {
            pos = inicioMs + i * 1000L / 60
            hora += 1000.0 / 60
            mem.avanzar(ficha, pos, acceso, true, 0f, golpes, false, hora)
            mem.muestrearRitmo(periodo, fase, confianza, relojDeCancion, hora)
        }
    }

    @Test
    fun elRitmoSeGuardaSinEsperarAlTreintaPorCiento() {
        val almacen = AlmacenEnMemoria()
        val mem = MemoriaDeLaCancion({ memoria(almacen) }, { it.run() })
        val f = ficha("Cancion", 0L)
        correrCancion(mem, f, 8, 500.0, 123.0, 0.8f)
        assertTrue(mem.ritmoCapturado)
        assertTrue(mem.cobertura() < 0.3f)
        assertEquals(0, almacen.escrituras)
        mem.alPausar()
        assertEquals(1, almacen.escrituras)
        val guardado = memoria(almacen)
        val clave = MemoriaDeCanciones.clave("Cancion", "Artista")
        assertNull(guardado.get(clave, 200_000L)?.takeIf { it.cantidad > 0 })
        val ritmo = guardado.ritmo(clave, 200_000L)!!
        assertEquals(500.0, ritmo.periodoMs, 0.5)
        assertEquals(123.0, ritmo.faseMs, 1.0)
        val snap = guardado.instantanea()
        assertEquals("Cancion", snap.titulos[0])
        assertEquals("Artista", snap.artistas[0])
    }

    @Test
    fun appNoPermitidaOMusicaFalsaNoDejaRastroEnElArchivo() {
        for (variante in 0..1) {
            val almacen = AlmacenEnMemoria()
            val previa = memoria(almacen)
            val r = RegistroDeNotas()
            r.iniciar(100_000L)
            for (t in 0 until 90_000 step 500) {
                r.alPosicion(t.toLong())
                r.onHit(t.toLong(), (t / 500) % 3)
            }
            assertTrue(previa.put(5L, 100_000L, r, "Otra", "X"))
            assertTrue(previa.save())
            val antes = almacen.datos!!.copyOf()
            val escriturasAntes = almacen.escrituras
            val mem = MemoriaDeLaCancion({ memoria(almacen) }, { it.run() })
            val base = ficha("Video", 0L)
            val f = if (variante == 0) base.copy(appDeMusica = false) else base.copy(esMusica = false)
            correrCancion(mem, f, 12, 500.0, 123.0, 0.9f)
            mem.alPausar()
            assertEquals(escriturasAntes, almacen.escrituras)
            assertTrue(antes.contentEquals(almacen.datos!!))
            assertEquals(1, memoria(almacen).tamano)
        }
    }

    private fun MemoriaDeLaCancion.cobertura(): Float = coberturaGrabada

    @Test
    fun ritmoPocoSeguroOInestableNoSeGuarda() {
        val almacen = AlmacenEnMemoria()
        val mem = MemoriaDeLaCancion({ memoria(almacen) }, { it.run() })
        correrCancion(mem, ficha("Cancion", 0L), 8, 500.0, 123.0, 0.3f)
        assertFalse(mem.ritmoCapturado)
        mem.alPausar()
        assertEquals(0, almacen.escrituras)

        val golpes = BooleanArray(3)
        var hora = 10_000.0
        val f = ficha("Otra", 0L)
        for (i in 0 until 8 * 60) {
            hora += 1000.0 / 60
            mem.avanzar(f, i * 1000L / 60, true, true, 0f, golpes, false, hora)
            mem.muestrearRitmo(500.0 + (i % 7) * 40.0, (i % 5) * 90.0, 0.9f, 40_000.0, hora)
        }
        assertFalse(mem.ritmoCapturado)
        mem.alPausar()
        assertEquals(0, almacen.escrituras)
    }

    @Test
    fun sinNombreNiAccesoNoSeCapturaNiSeGuardaRitmo() {
        val almacen = AlmacenEnMemoria()
        val mem = MemoriaDeLaCancion({ memoria(almacen) }, { it.run() })
        correrCancion(mem, ficha("", 0L), 8, 500.0, 123.0, 0.9f)
        assertFalse(mem.ritmoCapturado)
        mem.alPausar()
        correrCancion(mem, ficha("Con nombre", 0L), 8, 500.0, 123.0, 0.9f, acceso = false)
        assertFalse(mem.ritmoCapturado)
        mem.alPausar()
        assertEquals(0, almacen.escrituras)
        assertNull(almacen.datos)
    }

    @Test
    fun alVolverLaCancionSeSiembraElRitmoGuardado() {
        val almacen = AlmacenEnMemoria()
        val primera = MemoriaDeLaCancion({ memoria(almacen) }, { it.run() })
        correrCancion(primera, ficha("Cancion", 0L), 8, 500.0, 123.0, 0.8f)
        primera.alPausar()

        val segunda = MemoriaDeLaCancion({ memoria(almacen) }, { it.run() })
        assertNull(segunda.ritmoGuardado)
        correrCancion(segunda, ficha("Cancion", 0L), 1, 0.0, 0.0, 0f)
        val guardado = segunda.ritmoGuardado!!
        assertEquals(500.0, guardado.periodoMs, 0.5)

        val partida = Partida(MundoLateral())
        partida.conPortal = false
        assertFalse(partida.sembrarRitmo(guardado.periodoMs, guardado.faseMs))
        val espectro = FloatArray(DetectorDeGolpes.PUNTOS_DE_ESPECTRO)
        partida.posicionDeLaCancionMs = 70_000L
        partida.avanzar(0.016f, true, 0f, false, espectro)
        assertFalse(partida.relojDeLaCancionMs.isNaN())
        assertTrue(partida.sembrarRitmo(guardado.periodoMs, guardado.faseMs))
        assertEquals(500.0, partida.predictor.periodoMs, 0.5)
        assertEquals(Partida.CONFIANZA_DE_RITMO_GUARDADO, partida.predictor.confianza, 0.0001f)
        assertEquals(120.0, partida.caidas.bpm, 0.5)
        var f = (partida.predictor.faseMs + partida.relojDeLaCancionMs) % 500.0
        if (f < 0.0) f += 500.0
        assertEquals(guardado.faseMs, f, 0.5)
        val periodoAntes = partida.predictor.periodoMs
        assertTrue(partida.sembrarRitmo(900.0, 10.0))
        assertEquals(periodoAntes, partida.predictor.periodoMs, 0.0)
    }

    @Test
    fun elPredictorSembradoSeCorrigeSiLaMusicaNoCoincide() {
        val p = PredictorDeRitmo()
        p.sembrar(700.0, 50.0, 0.4f)
        assertEquals(700.0, p.periodoMs, 0.0)
        assertEquals(0.4f, p.confianza, 0f)
        val cuadro = 1000.0 / 60.0
        var t = 0.0
        var proximo = 0.0
        while (t < 20_000.0) {
            var v = 0f
            if (t >= proximo) {
                v = 1f
                proximo += 500.0
            }
            p.agregar(v, t)
            t += cuadro
        }
        assertTrue("periodo ${p.periodoMs}", Math.abs(p.periodoMs - 500.0) < 25.0)
        assertTrue(p.confianza > 0.35f)
    }

    @Test
    fun elPredictorSembradoQueCoincideSeMantiene() {
        val p = PredictorDeRitmo()
        p.sembrar(500.0, 0.0, 0.4f)
        val cuadro = 1000.0 / 60.0
        var t = 0.0
        var proximo = 0.0
        while (t < 12_000.0) {
            var v = 0f
            if (t >= proximo) {
                v = 1f
                proximo += 500.0
            }
            p.agregar(v, t)
            t += cuadro
        }
        assertTrue("periodo ${p.periodoMs}", Math.abs(p.periodoMs - 500.0) < 10.0)
        assertTrue(p.confianza > 0.35f)
    }

    @Test
    fun noSeSiembraSiYaHayEstimacionViva() {
        val p = PredictorDeRitmo()
        p.sembrar(500.0, 0.0, 0.4f)
        p.sembrar(900.0, 5.0, 0.9f)
        assertEquals(500.0, p.periodoMs, 0.0)
        p.reiniciar()
        p.sembrar(900.0, 5.0, 0.9f)
        assertEquals(900.0, p.periodoMs, 0.0)
        p.sembrar(-1.0, 0.0, 0.9f)
        assertEquals(900.0, p.periodoMs, 0.0)
    }

    @Test
    fun lasNotasPredichasAceptanTempoGuardadoYLoCorrigenEnVivo() {
        val n = NotasPredichas()
        n.sembrarTempo(60.0)
        assertEquals(60.0, n.bpm, 0.0)
        n.sembrarTempo(200.0)
        assertEquals(60.0, n.bpm, 0.0)
        n.sembrarTempo(0.0)
        n.reiniciar()
        n.sembrarTempo(0.0)
        assertEquals(0.0, n.bpm, 0.0)
    }

    private fun llenar(almacen: AlmacenDeBytes, cuantas: Int): Triple<Double, Double, Long> {
        val m = MemoriaDeCanciones(almacen, { INICIO }, { 0 })
        val rnd = Random(9)
        val t = IntArray(3000)
        var acum = 0
        for (i in t.indices) {
            acum += 20 + rnd.nextInt(60)
            t[i] = acum
        }
        val k = ByteArray(3000) { rnd.nextInt(3).toByte() }
        val mascara = mascaraLlena(240_000)
        for (i in 0 until cuantas) {
            val tt = IntArray(3000) { t[it] + (i % 50) }
            val nombre = "Titulo de la cancion numero $i"
            val artista = "Artista numero ${i % 97}"
            m.put(i.toLong() * 7919L + 1L, 240_000L, NotasGuardadas(tt, k, 3000), mascara, true, nombre, artista)
            m.ponerRitmo(i.toLong() * 7919L + 1L, 240_000L, nombre, artista, RitmoGuardado(500.0, 100.0, 0.8f))
        }
        val inicio = System.nanoTime()
        assertTrue(m.save())
        val guardarMs = (System.nanoTime() - inicio) / 1e6
        m.get(1L, 240_000L)
        val inicioSucio = System.nanoTime()
        assertTrue(m.save())
        val regrabarMs = (System.nanoTime() - inicioSucio) / 1e6
        return Triple(guardarMs, regrabarMs, 0L)
    }

    private fun usado(): Double {
        System.gc()
        System.gc()
        return (Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory()) / 1_000_000.0
    }

    @Test
    fun medirEscalaConMilYCincoMilCanciones() {
        val base = System.getenv("DIR_ESCALA") ?: System.getProperty("java.io.tmpdir")
        for (cuantas in intArrayOf(1000, 5000)) {
            val dir = File(base, "memoria_escala_" + System.nanoTime())
            dir.mkdirs()
            val archivo = File(dir, "canciones.bin")
            val almacen = AlmacenEnArchivo(archivo)
            val (guardarMs, regrabarMs, _) = llenar(almacen, cuantas)
            val bytes = archivo.length()
            val antes = usado()
            val inicioLeer = System.nanoTime()
            val otra = MemoriaDeCanciones(almacen, { INICIO }, { 0 })
            assertEquals(cuantas, otra.tamano)
            val leerMs = (System.nanoTime() - inicioLeer) / 1e6
            val retenido = usado() - antes
            val inicioLista = System.nanoTime()
            val snap = otra.instantanea()
            val listaMs = (System.nanoTime() - inicioLista) / 1e6
            assertEquals(cuantas, snap.cantidad)
            val conLista = usado() - antes
            println("ESCALA canciones=$cuantas archivoMB=${"%.2f".format(bytes / 1e6)} guardarMs=${"%.0f".format(guardarMs)} regrabarMs=${"%.0f".format(regrabarMs)} cargarMs=${"%.0f".format(leerMs)} listaMs=${"%.0f".format(listaMs)} retenidoMB=${"%.1f".format(retenido)} conListaMB=${"%.1f".format(conLista)} base=$base")
            assertEquals(cuantas, otra.tamano)
            dir.deleteRecursively()
        }
    }
}
