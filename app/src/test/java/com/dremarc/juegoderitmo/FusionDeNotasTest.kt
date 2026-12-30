package com.dremarc.juegoderitmo

import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.util.Random
import java.util.zip.CRC32
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private class AlmacenMem : AlmacenDeBytes {
    var datos: ByteArray? = null
    override fun leer(): ByteArray? = datos
    override fun escribir(datos: ByteArray): Boolean {
        this.datos = datos.copyOf()
        return true
    }
}

private fun mascaraDe(duracionMs: Int, desdeS: Int, hastaS: Int): ByteArray {
    val buckets = (duracionMs + 999) / 1000
    val m = ByteArray((buckets + 7) / 8)
    for (b in desdeS until minOf(hastaS, buckets)) m[b shr 3] = (m[b shr 3].toInt() or (1 shl (b and 7))).toByte()
    return m
}

private fun cancionVerdadera(semilla: Long, duracionMs: Int): NotasGuardadas {
    val rnd = Random(semilla)
    val t = ArrayList<Int>()
    val k = ArrayList<Int>()
    var p = 500
    while (p < duracionMs - 500) {
        t.add(p)
        k.add(rnd.nextInt(3))
        p += 150 + rnd.nextInt(350)
    }
    return NotasGuardadas(t.toIntArray(), ByteArray(k.size) { k[it].toByte() }, t.size)
}

private fun escuchar(
    verdad: NotasGuardadas,
    duracionMs: Int,
    desdeS: Int,
    hastaS: Int,
    rnd: Random,
    desfase: Int = 0,
    jitter: Int = 25,
    perdidas: Double = 0.15,
    espurias: Double = 0.10,
): Pair<NotasGuardadas, ByteArray> {
    val t = ArrayList<Int>()
    val k = ArrayList<Int>()
    var dentro = 0
    for (i in 0 until verdad.cantidad) {
        val ti = verdad.tiempos[i]
        if (ti / 1000 < desdeS || ti / 1000 >= hastaS) continue
        dentro++
        if (rnd.nextDouble() < perdidas) continue
        t.add(ti + desfase + rnd.nextInt(2 * jitter + 1) - jitter)
        k.add(verdad.teclas[i].toInt())
    }
    val ruido = (dentro * espurias).toInt()
    for (e in 0 until ruido) {
        t.add(desdeS * 1000 + desfase + rnd.nextInt(((hastaS - desdeS) * 1000).coerceAtLeast(1)))
        k.add(rnd.nextInt(3))
    }
    val orden = t.indices.sortedBy { t[it] }
    val tt = IntArray(orden.size) { t[orden[it]] }
    val kk = ByteArray(orden.size) { k[orden[it]].toByte() }
    return NotasGuardadas(tt, kk, tt.size) to mascaraDe(duracionMs, desdeS, hastaS)
}

private fun precisionYRecuerdo(guardadas: NotasGuardadas, verdad: NotasGuardadas, tolerancia: Int): Pair<Double, Double> {
    val usada = BooleanArray(verdad.cantidad)
    var aciertos = 0
    for (i in 0 until guardadas.cantidad) {
        var j = verdad.primeroDesde(guardadas.tiempos[i] - tolerancia)
        var mejor = -1
        var mejorD = Int.MAX_VALUE
        while (j < verdad.cantidad && verdad.tiempos[j] <= guardadas.tiempos[i] + tolerancia) {
            if (!usada[j] && verdad.teclas[j] == guardadas.teclas[i]) {
                val d = Math.abs(verdad.tiempos[j] - guardadas.tiempos[i])
                if (d < mejorD) {
                    mejorD = d
                    mejor = j
                }
            }
            j++
        }
        if (mejor >= 0) {
            usada[mejor] = true
            aciertos++
        }
    }
    val p = if (guardadas.cantidad == 0) 1.0 else aciertos.toDouble() / guardadas.cantidad
    return p to aciertos.toDouble() / verdad.cantidad
}

private fun varintT(out: DataOutputStream, valor: Int) {
    var v = valor
    while ((v and 0x7F.inv()) != 0) {
        out.writeByte((v and 0x7F) or 0x80)
        v = v ushr 7
    }
    out.writeByte(v)
}

private fun conCrc(cuerpo: ByteArray): ByteArray {
    val crc = CRC32()
    crc.update(cuerpo, 0, cuerpo.size)
    val fin = ByteArrayOutputStream()
    fin.write(cuerpo)
    DataOutputStream(fin).writeInt(crc.value.toInt())
    return fin.toByteArray()
}

private fun codificadorV1(hash: Long, dur: Int, ult: Int, notas: NotasGuardadas, mascara: ByteArray): ByteArray {
    val bos = ByteArrayOutputStream()
    val out = DataOutputStream(bos)
    out.writeByte(1)
    out.writeShort(1)
    val nb = notas.codificar()
    out.writeLong(hash)
    out.writeInt(dur)
    out.writeInt(ult)
    out.writeShort(notas.cantidad)
    out.writeShort(mascara.size)
    out.writeInt(nb.size)
    out.write(mascara)
    out.write(nb)
    out.flush()
    return conCrc(bos.toByteArray())
}

private fun codificadorV2(hash: Long, dur: Int, ult: Long, notas: NotasGuardadas, mascara: ByteArray, titulo: String, artista: String): ByteArray {
    val bos = ByteArrayOutputStream()
    val out = DataOutputStream(bos)
    out.writeByte(2)
    varintT(out, 1)
    val nb = notas.codificar()
    out.writeLong(hash)
    varintT(out, dur)
    out.writeLong(ult)
    varintT(out, notas.cantidad)
    varintT(out, mascara.size)
    varintT(out, nb.size)
    out.writeByte(1)
    out.writeFloat(500f)
    out.writeFloat(120f)
    out.writeByte(80)
    val tb = titulo.toByteArray(Charsets.UTF_8)
    varintT(out, tb.size)
    out.write(tb)
    val ab = artista.toByteArray(Charsets.UTF_8)
    varintT(out, ab.size)
    out.write(ab)
    out.write(mascara)
    out.write(nb)
    out.flush()
    return conCrc(bos.toByteArray())
}

class FusionDeNotasTest {
    private val dur = 120_000

    private fun notas(vararg tk: Pair<Int, Int>): NotasGuardadas =
        NotasGuardadas(IntArray(tk.size) { tk[it].first }, ByteArray(tk.size) { tk[it].second.toByte() }, tk.size)

    private fun votosDe(m: MemoriaDeCanciones, hash: Long): ByteArray {
        val n = m.get(hash, dur.toLong())!!
        return n.votos ?: ByteArray(n.cantidad) { 1 }
    }

    private fun tren(desdeMs: Int, hastaMs: Int, paso: Int = 250): NotasGuardadas {
        val t = ArrayList<Int>()
        var p = desdeMs
        while (p < hastaMs) {
            t.add(p)
            p += paso
        }
        return NotasGuardadas(t.toIntArray(), ByteArray(t.size) { (it % 3).toByte() }, t.size)
    }

    @Test
    fun notaConfirmadaSumaVotoYPromediaElTiempo() {
        val m = MemoriaDeCanciones(AlmacenMem())
        val base = tren(1000, 21000)
        val mascara = mascaraDe(dur, 0, 25)
        assertTrue(m.put(1L, dur.toLong(), base, mascara, true, "t"))
        val desplazada = NotasGuardadas(IntArray(base.cantidad) { base.tiempos[it] + 20 }, base.teclas, base.cantidad)
        assertTrue(m.put(1L, dur.toLong(), desplazada, mascara, true, "t", "", 0.9f))
        val n = m.get(1L, dur.toLong())!!
        val v = votosDe(m, 1L)
        assertEquals(base.cantidad, n.cantidad)
        for (i in 0 until n.cantidad) {
            assertEquals(2, v[i].toInt())
            assertEquals(base.tiempos[i] + 10, n.tiempos[i])
        }
        assertTrue(m.put(1L, dur.toLong(), base, mascara, true, "t", "", 0.9f))
        val n3 = m.get(1L, dur.toLong())!!
        assertEquals(3, m.escuchas(1L, dur.toLong()))
        assertEquals(base.tiempos[0] + 7, n3.tiempos[0])
        assertEquals(3, votosDe(m, 1L)[0].toInt())
    }

    @Test
    fun notaEspuriaDeUnVotoDesapareceSiNoSeRepite() {
        val m = MemoriaDeCanciones(AlmacenMem())
        val base = tren(1000, 21000)
        val conRuido = NotasGuardadas(
            IntArray(base.cantidad + 1) { if (it < base.cantidad) base.tiempos[it] else 0 }.also { it[base.cantidad] = 10_130 },
            ByteArray(base.cantidad + 1) { if (it < base.cantidad) base.teclas[it] else 1 },
            base.cantidad + 1,
        )
        val orden = (0 until conRuido.cantidad).sortedBy { conRuido.tiempos[it] }
        val ordenada = NotasGuardadas(IntArray(orden.size) { conRuido.tiempos[orden[it]] }, ByteArray(orden.size) { conRuido.teclas[orden[it]] }, orden.size)
        val mascara = mascaraDe(dur, 0, 25)
        m.put(1L, dur.toLong(), ordenada, mascara, true, "t")
        assertEquals(base.cantidad + 1, m.get(1L, dur.toLong())!!.cantidad)
        m.put(1L, dur.toLong(), base, mascara, true, "t", "", 0.9f)
        assertEquals(base.cantidad, m.get(1L, dur.toLong())!!.cantidad)
    }

    @Test
    fun notaConfirmadaNoCaeConUnaEscuchaQueLaOmite() {
        val m = MemoriaDeCanciones(AlmacenMem())
        val base = tren(1000, 21000)
        val mascara = mascaraDe(dur, 0, 25)
        for (i in 0 until 4) m.put(1L, dur.toLong(), base, mascara, true, "t", "", 0.9f)
        val v0 = votosDe(m, 1L)
        assertEquals(4, v0[10].toInt())
        val sinUna = NotasGuardadas(
            IntArray(base.cantidad - 1) { if (it < 10) base.tiempos[it] else base.tiempos[it + 1] },
            ByteArray(base.cantidad - 1) { if (it < 10) base.teclas[it] else base.teclas[it + 1] },
            base.cantidad - 1,
        )
        m.put(1L, dur.toLong(), sinUna, mascara, true, "t", "", 0.9f)
        assertEquals(base.cantidad, m.get(1L, dur.toLong())!!.cantidad)
    }

    @Test
    fun escuchaMalaNoCambiaNada() {
        val m = MemoriaDeCanciones(AlmacenMem())
        val base = tren(1000, 61000)
        val mascara = mascaraDe(dur, 0, 70)
        for (i in 0 until 3) m.put(1L, dur.toLong(), base, mascara, true, "t", "", 0.9f)
        val antes = m.get(1L, dur.toLong())!!
        val escuchasAntes = m.escuchas(1L, dur.toLong())
        val corrida = NotasGuardadas(IntArray(base.cantidad) { base.tiempos[it] + 400 }, base.teclas, base.cantidad)
        assertFalse(m.put(1L, dur.toLong(), corrida, mascara, true, "t", "", 0.2f))
        assertFalse(m.put(1L, dur.toLong(), corrida, mascara, false, "t", "", 0.9f))
        assertFalse(m.put(1L, dur.toLong(), corrida, mascara, true, "t", "", 0.9f))
        val despues = m.get(1L, dur.toLong())!!
        assertEquals(antes.cantidad, despues.cantidad)
        assertArrayEquals(antes.tiempos, despues.tiempos)
        assertEquals(escuchasAntes, m.escuchas(1L, dur.toLong()))
    }

    @Test
    fun pasajeConDensidadAnormalSeIgnoraPeroElRestoSeFusiona() {
        val m = MemoriaDeCanciones(AlmacenMem())
        val base = tren(1000, 41000)
        val mascara = mascaraDe(dur, 0, 45)
        for (i in 0 until 3) m.put(1L, dur.toLong(), base, mascara, true, "t", "", 0.9f)
        val t = ArrayList<Int>()
        val k = ArrayList<Int>()
        for (i in 0 until base.cantidad) {
            val ti = base.tiempos[i]
            if (ti in 10_000 until 20_000) continue
            t.add(ti)
            k.add(base.teclas[i].toInt())
        }
        val nueva = NotasGuardadas(t.toIntArray(), ByteArray(k.size) { k[it].toByte() }, t.size)
        assertTrue(m.put(1L, dur.toLong(), nueva, mascara, true, "t", "", 0.9f))
        val n = m.get(1L, dur.toLong())!!
        assertEquals(base.cantidad, n.cantidad)
        val v = votosDe(m, 1L)
        var i10 = 0
        while (n.tiempos[i10] < 10_000) i10++
        assertEquals(3, v[i10].toInt())
        assertEquals(4, v[0].toInt())
    }

    @Test
    fun coberturaNuevaAgregaNotasConUnVoto() {
        val m = MemoriaDeCanciones(AlmacenMem())
        val a = tren(1000, 31000)
        m.put(1L, dur.toLong(), a, mascaraDe(dur, 0, 32), true, "t")
        val b = tren(40000, 61000)
        assertTrue(m.put(1L, dur.toLong(), b, mascaraDe(dur, 38, 62), true, "t", "", 0.9f))
        val n = m.get(1L, dur.toLong())!!
        assertEquals(a.cantidad + b.cantidad, n.cantidad)
        assertEquals(1, votosDe(m, 1L)[n.cantidad - 1].toInt())
        assertEquals(1, votosDe(m, 1L)[0].toInt())
        val porcentaje = FusionDeNotas.porcentaje(mascaraDe(dur, 0, 32).also { FusionDeNotas.unirMascaras(it, mascaraDe(dur, 38, 62), it) }, dur)
        assertEquals(0, FusionDeNotas.porcentaje(ByteArray(2), dur))
        assertTrue(porcentaje in 40..70)
    }

    @Test
    fun unionDeMascarasConservaBitSiCualquieraLoCubre() {
        val a = mascaraDe(dur, 0, 30)
        val b = mascaraDe(dur, 20, 60)
        val s = ByteArray(a.size)
        FusionDeNotas.unirMascaras(a, b, s)
        for (i in 0 until 120) assertEquals(i < 60, FusionDeNotas.bit(s, i))
        assertEquals(50, FusionDeNotas.porcentaje(s, dur))
        assertEquals(-1, FusionDeNotas.porcentaje(ByteArray(0), dur))
        assertEquals(100, FusionDeNotas.porcentaje(mascaraDe(dur, 0, 120), dur))
        assertEquals(1, FusionDeNotas.porcentaje(mascaraDe(dur, 0, 1), dur))
    }

    @Test
    fun laUnionDeMascarasLlegaALaMemoriaYAlaLista() {
        val m = MemoriaDeCanciones(AlmacenMem())
        val a = tren(1000, 31000)
        m.put(1L, dur.toLong(), a, mascaraDe(dur, 0, 32), true, "t")
        val b = tren(25000, 61000)
        m.put(1L, dur.toLong(), b, mascaraDe(dur, 24, 62), true, "t", "", 0.9f)
        val s = m.instantanea()
        assertEquals(1, s.cantidad)
        assertEquals(62 * 100 / 120, s.porcentajes[0])
        assertEquals(2, s.escuchas[0])
        assertEquals("51 % · 2 veces", s.textosDeEstado[0])
    }

    @Test
    fun refinaElRitmoPromediandoConConfianza() {
        val s = DoubleArray(3)
        assertEquals(FusionDeNotas.RITMO_FUSIONADO, FusionDeNotas.refinarRitmo(500.0, 100.0, 80, 2, 504.0, 110.0, 80, 0, s))
        assertTrue(s[0] > 500.0 && s[0] < 504.0)
        assertTrue(s[1] > 100.0 && s[1] < 110.0)
        assertEquals(FusionDeNotas.RITMO_FUSIONADO, FusionDeNotas.refinarRitmo(500.0, 495.0, 80, 1, 500.0, 5.0, 80, 0, s))
        assertTrue("fase=${s[1]}", s[1] > 495.0 || s[1] < 5.0)
        assertEquals(FusionDeNotas.RITMO_FUSIONADO, FusionDeNotas.refinarRitmo(500.0, 100.0, 80, 1, 500.0, 220.0, 80, 120, s))
        assertEquals(100.0, s[1], 0.01)
    }

    @Test
    fun ritmoMalOMenosSeguroNoEmpeoraElGuardado() {
        val s = DoubleArray(3)
        assertEquals(FusionDeNotas.RITMO_IGUAL, FusionDeNotas.refinarRitmo(500.0, 100.0, 80, 4, 250.0, 100.0, 90, 0, s))
        assertEquals(500.0, s[0], 0.0)
        assertEquals(FusionDeNotas.RITMO_IGUAL, FusionDeNotas.refinarRitmo(500.0, 100.0, 80, 4, 500.0, 350.0, 60, 0, s))
        assertEquals(100.0, s[1], 0.0)
        assertEquals(FusionDeNotas.RITMO_REEMPLAZADO, FusionDeNotas.refinarRitmo(0.0, 0.0, 0, 0, 480.0, 30.0, 70, 0, s))
        assertEquals(FusionDeNotas.RITMO_REEMPLAZADO, FusionDeNotas.refinarRitmo(500.0, 100.0, 40, 1, 250.0, 100.0, 90, 0, s))
        assertEquals(250.0, s[0], 0.0)
    }

    @Test
    fun ritmoSeRefinaEnLaMemoria() {
        val m = MemoriaDeCanciones(AlmacenMem())
        m.ponerRitmo(1L, dur.toLong(), "t", "", RitmoGuardado(500.0, 100.0, 0.8f))
        m.ponerRitmo(1L, dur.toLong(), "t", "", RitmoGuardado(504.0, 108.0, 0.8f))
        val r = m.ritmo(1L, dur.toLong())!!
        assertTrue(r.periodoMs > 500.0 && r.periodoMs < 504.0)
        assertTrue(r.faseMs > 100.0 && r.faseMs < 108.0)
    }

    @Test
    fun formatoTresIdaYVueltaConVotosYEscuchas() {
        val almacen = AlmacenMem()
        val m = MemoriaDeCanciones(almacen)
        val base = tren(1000, 21000)
        val mascara = mascaraDe(dur, 0, 25)
        for (i in 0 until 3) m.put(7L, dur.toLong(), base, mascara, true, "Nombre", "Artista", 0.9f)
        assertTrue(m.save())
        assertEquals(4, almacen.datos!![0].toInt())
        val otra = MemoriaDeCanciones(almacen)
        assertEquals(3, otra.escuchas(7L, dur.toLong()))
        val n = otra.get(7L, dur.toLong())!!
        assertEquals(base.cantidad, n.cantidad)
        assertEquals(3, n.votos!![5].toInt())
        assertEquals(2, n.votosMinimos)
        assertArrayEquals(votosDe(m, 7L), n.votos)
    }

    @Test
    fun formatoUnoYDosSiguenLeyendose() {
        val base = tren(1000, 21000)
        val mascara = mascaraDe(dur, 0, 25)
        val a1 = AlmacenMem()
        a1.datos = codificadorV1(5L, dur, 100, base, mascara)
        val m1 = MemoriaDeCanciones(a1, { 1_700_000_000_000L })
        assertEquals(1, m1.tamano)
        val n1 = m1.get(5L, dur.toLong())!!
        assertEquals(base.cantidad, n1.cantidad)
        assertEquals(1, m1.escuchas(5L, dur.toLong()))
        assertEquals(4, a1.datos!![0].toInt())
        val a2 = AlmacenMem()
        a2.datos = codificadorV2(6L, dur, 1_700_000_000_000L, base, mascara, "Viejo", "Autor")
        val m2 = MemoriaDeCanciones(a2)
        val rec = m2.abrir(6L, dur.toLong(), "Viejo", "Autor")!!
        assertEquals(base.cantidad, rec.notas!!.cantidad)
        assertEquals(500.0, rec.ritmo!!.periodoMs, 0.01)
        assertEquals(0, rec.notas!!.votosMinimos)
        val s = m2.instantanea()
        assertEquals("Viejo", s.titulos[0])
        assertEquals(1, s.escuchas[0])
        assertTrue(m2.put(6L, dur.toLong(), base, mascara, true, "Viejo", "Autor", 0.9f))
        assertTrue(m2.save())
        assertEquals(4, a2.datos!![0].toInt())
        assertEquals(2, MemoriaDeCanciones(a2).escuchas(6L, dur.toLong()))
        assertNotNull(CodecDeCanciones.decodificar(a2.datos!!))
        assertNull(CodecDeCanciones.decodificar(a2.datos!!.copyOf().also { it[12] = (it[12] + 1).toByte() }))
    }

    @Test
    fun votosEmpacadosIdaYVuelta() {
        val v = ByteArray(7) { (it * 3 % 16).toByte() }
        val p = FusionDeNotas.empacarVotos(v, 7)
        assertEquals(4, p.size)
        val o = ByteArray(7)
        FusionDeNotas.desempacarVotos(p, 7, o)
        assertArrayEquals(v, o)
        assertEquals(0, FusionDeNotas.empacarVotos(ByteArray(5) { 1 }, 5).size)
    }

    @Test
    fun entreSaltaNotasDeUnVotoCuandoSeEscuchoTresVeces() {
        val base = tren(1000, 5000, 100)
        val votos = ByteArray(base.cantidad) { if (it % 2 == 0) 3 else 1 }
        val ti = IntArray(64)
        val te = ByteArray(64)
        val todas = NotasGuardadas(base.tiempos, base.teclas, base.cantidad, votos, 0)
        val firmes = NotasGuardadas(base.tiempos, base.teclas, base.cantidad, votos, 2)
        assertEquals(base.cantidad, todas.entre(0, 6000, 0, ti, te))
        assertEquals((base.cantidad + 1) / 2, firmes.entre(0, 6000, 0, ti, te))
        for (i in 0 until (base.cantidad + 1) / 2) assertEquals(base.tiempos[i * 2], ti[i])
    }

    @Test
    fun ordenAlternaYMapeaFilas() {
        val s = InstantaneaDeCanciones.crear(
            arrayOf("beta", "", "Alfa", "gamma"),
            arrayOf("", "", "z", ""),
            longArrayOf(4, 3, 2, 1),
            10L,
        )
        val o = OrdenDeLaLista()
        assertFalse(o.porNombre)
        assertEquals("Orden: Recientes", o.textoDelBoton)
        for (i in 0 until 4) assertEquals(i, s.indiceDeFila(i, o.porNombre))
        o.alternar()
        assertEquals("Orden: A-Z", o.textoDelBoton)
        val orden = IntArray(4) { s.indiceDeFila(it, o.porNombre) }
        assertArrayEquals(intArrayOf(2, 0, 3, 1), orden)
        o.alternar()
        assertFalse(o.porNombre)
        assertEquals("— · 1 vez", s.textosDeEstado[0])
    }

    @Test
    fun textosDeEstado() {
        assertEquals("87 % · 5 veces", InstantaneaDeCanciones.textoDeEstado(87, 5))
        assertEquals("— · 1 vez", InstantaneaDeCanciones.textoDeEstado(-1, 1))
        assertEquals("100 %", InstantaneaDeCanciones.textoDeEstado(100, 0))
    }

    @Test
    fun indiceEncuentraPorHashYTolerandoLaDuracion() {
        val ix = IndiceDeHashes(2)
        for (i in 0 until 1000) ix.agregar(i.toLong() * 31L, 100_000 + i)
        ix.agregar(31L, 200_000)
        ix.agregar(31L, 100_500)
        assertEquals(1, ix.buscar(31L, 100_001L, 2000L))
        assertEquals(1000, ix.buscar(31L, 200_900L, 2000L))
        assertEquals(1001, ix.buscar(31L, 100_400L, 2000L))
        assertEquals(-1, ix.buscar(31L, 150_000L, 2000L))
        assertEquals(-1, ix.buscar(99999L, 100_000L, 2000L))
        ix.ponerDuracion(1, 300_000)
        assertEquals(-1, ix.buscar(31L, 100_001L, 400L))
        ix.limpiar()
        assertEquals(-1, ix.buscar(31L, 100_001L, 2000L))
    }

    @Test
    fun medirBusquedaYAltaConCincoMilCanciones() {
        val almacen = AlmacenMem()
        val m = MemoriaDeCanciones(almacen, { 1_700_000_000_000L })
        val rnd = Random(4)
        val notas = cancionVerdadera(3, 240_000)
        val mascara = mascaraDe(240_000, 0, 240)
        val ini = System.nanoTime()
        for (i in 0 until 5000) m.put(i.toLong() * 7919L + 1L, 240_000L, notas, mascara, true, "Cancion $i", "Artista ${i % 97}")
        val altaUs = (System.nanoTime() - ini) / 1000.0 / 5000
        val consultas = 20000
        var h = 0L
        for (i in 0 until 2000) h += m.ritmo(rnd.nextInt(5000).toLong() * 7919L + 1L, 240_500L)?.hashCode()?.toLong() ?: 0L
        val ini2 = System.nanoTime()
        for (i in 0 until consultas) m.escuchas(rnd.nextInt(5000).toLong() * 7919L + 1L, 240_500L)
        val busquedaUs = (System.nanoTime() - ini2) / 1000.0 / consultas
        class Ref(val hash: Long, val dur: Int)
        val lista = ArrayList<Ref>()
        for (i in 0 until 5000) lista.add(Ref(i.toLong() * 7919L + 1L, 240_000))
        var hallado = 0
        val iniRef = System.nanoTime()
        for (q in 0 until 2000) {
            val hq = rnd.nextInt(5000).toLong() * 7919L + 1L
            var mejor: Ref? = null
            for (e in lista) if (e.hash == hq && Math.abs(e.dur - 240_500L) <= 2000L) mejor = e
            if (mejor != null) hallado++
        }
        val barridoUs = (System.nanoTime() - iniRef) / 1000.0 / 2000
        val ini3 = System.nanoTime()
        for (i in 0 until 2000) m.get(rnd.nextInt(5000).toLong() * 7919L + 1L, 240_500L)
        val getUs = (System.nanoTime() - ini3) / 1000.0 / 2000
        val ini4 = System.nanoTime()
        val nuevaVuelta = escuchar(notas, 240_000, 0, 240, rnd)
        val reps = 200
        for (i in 0 until reps) m.put(rnd.nextInt(5000).toLong() * 7919L + 1L, 240_000L, nuevaVuelta.first, nuevaVuelta.second, true, "Cancion", "A", 0.9f)
        val fusionUs = (System.nanoTime() - ini4) / 1000.0 / reps
        val ini5 = System.nanoTime()
        val snap = m.instantanea()
        val listaMs = (System.nanoTime() - ini5) / 1e6
        assertEquals(5000, snap.cantidad)
        println("BUSQUEDA canciones=5000 busquedaUs=${"%.3f".format(busquedaUs)} barridoLinealDeReferenciaUs=${"%.1f".format(barridoUs)}($hallado) getConDecodificarUs=${"%.1f".format(getUs)} altaNuevaUs=${"%.1f".format(altaUs)} fusionUs=${"%.1f".format(fusionUs)} listaMs=${"%.1f".format(listaMs)} h=$h")
        assertTrue("busqueda=$busquedaUs", busquedaUs < 200.0)
        assertTrue("alta=$altaUs", altaUs < 5000.0)
        assertTrue("lista=$listaMs", listaMs < 2000.0)
    }

    private fun f1(p: Double, r: Double): Double = if (p + r == 0.0) 0.0 else 2 * p * r / (p + r)

    @Test
    fun simulacionDeEscuchasRepetidas() {
        val puntos = intArrayOf(1, 2, 3, 5, 10)
        val corridas = 150
        val pBruto = DoubleArray(11)
        val rBruto = DoubleArray(11)
        val pFirme = DoubleArray(11)
        val rFirme = DoubleArray(11)
        val pMalas = DoubleArray(11)
        val rMalas = DoubleArray(11)
        val cob = DoubleArray(11)
        val dMs = 150_000
        for (corrida in 0 until corridas) {
            val verdad = cancionVerdadera(1000L + corrida, dMs)
            for (conMalas in 0..1) {
                val rnd = Random(77L * corrida + conMalas)
                val m = MemoriaDeCanciones(AlmacenMem())
                var buenas = 0
                var intento = 0
                while (buenas < 10 && intento < 40) {
                    intento++
                    val mala = conMalas == 1 && buenas >= 1 && rnd.nextInt(4) == 0
                    val largo = 60 + rnd.nextInt(91)
                    val desde = rnd.nextInt(150 - largo + 1)
                    val (n, mk) = if (mala) escuchar(verdad, dMs, desde, desde + largo, rnd, desfase = 400, perdidas = 0.3, espurias = 0.3) else escuchar(verdad, dMs, desde, desde + largo, rnd)
                    val conf = if (mala) (if (rnd.nextBoolean()) 0.2f else 0.9f) else 0.9f
                    val ok = m.put(1L, dMs.toLong(), n, mk, true, "t", "", conf)
                    if (!mala && buenas == 0 && !ok) continue
                    if (ok && !mala) buenas++
                    val punto = buenas
                    if (!mala && ok && punto in puntos) {
                        val todas = m.get(1L, dMs.toLong())!!
                        val (p, r) = precisionYRecuerdo(todas, verdad, 20)
                        val sinVotosMin = NotasGuardadas(todas.tiempos, todas.teclas, todas.cantidad, todas.votos, if (m.escuchas(1L, dMs.toLong()) >= 3) 2 else 0)
                        val ti = IntArray(4000)
                        val te = ByteArray(4000)
                        val c = sinVotosMin.entre(0, dMs.toLong(), 0, ti, te)
                        val firmes = NotasGuardadas(ti.copyOf(c), te.copyOf(c), c)
                        val (pf, rf) = precisionYRecuerdo(firmes, verdad, 20)
                        if (conMalas == 0) {
                            pBruto[punto] += p; rBruto[punto] += r; pFirme[punto] += pf; rFirme[punto] += rf
                            cob[punto] += m.cobertura(1L, dMs.toLong())
                        } else {
                            pMalas[punto] += pf; rMalas[punto] += rf
                        }
                    }
                }
            }
        }
        val sb = StringBuilder("SIMULACION escuchas | precision/recuerdo lista guardada | precision/recuerdo lista que se usa | con escuchas malas (usada) | cobertura\n")
        for (p in puntos) {
            sb.append("  $p | ${"%.3f".format(pBruto[p] / corridas)} / ${"%.3f".format(rBruto[p] / corridas)} | ${"%.3f".format(pFirme[p] / corridas)} / ${"%.3f".format(rFirme[p] / corridas)} | ${"%.3f".format(pMalas[p] / corridas)} / ${"%.3f".format(rMalas[p] / corridas)} | ${"%.2f".format(cob[p] / corridas)}\n")
        }
        println(sb)
        for (i in 1 until puntos.size) {
            val a = puntos[i - 1]
            val b = puntos[i]
            assertTrue("guardada precision $a->$b", pBruto[b] >= pBruto[a])
            assertTrue("guardada recuerdo $a->$b", rBruto[b] >= rBruto[a])
            assertTrue("usada precision $a->$b", pFirme[b] / corridas >= pFirme[a] / corridas - 0.015)
            assertTrue("malas precision $a->$b", pMalas[b] / corridas >= pMalas[a] / corridas - 0.015)
            if (a >= 3) {
                assertTrue("usada recuerdo $a->$b", rFirme[b] / corridas >= rFirme[a] / corridas - 0.005)
                assertTrue("malas recuerdo $a->$b", rMalas[b] / corridas >= rMalas[a] / corridas - 0.005)
            }
            assertTrue("usada F1 $a->$b", f1(pFirme[b], rFirme[b]) >= f1(pFirme[a], rFirme[a]) - 0.005)
        }
        assertTrue(pFirme[10] / corridas > pFirme[1] / corridas + 0.05)
        assertTrue(Math.abs(pMalas[10] - pFirme[10]) / corridas < 0.1)
    }
}
