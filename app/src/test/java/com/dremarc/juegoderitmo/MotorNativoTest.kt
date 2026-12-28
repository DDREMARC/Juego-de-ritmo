package com.dremarc.juegoderitmo

import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.io.File
import java.util.Random
import java.util.zip.CRC32
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test

object CargaNativaDeTest {
    val ruta: String? = System.getProperty("juego.memoriaRs") ?: System.getenv("JUEGO_MEMORIA_RS")
    val disponible: Boolean by lazy {
        val r = ruta
        r != null && File(r).isFile && MotorNativo.cargarDesde(File(r).absolutePath)
    }
}

internal fun crcAlFinal(cuerpo: ByteArray): ByteArray {
    val crc = CRC32()
    crc.update(cuerpo, 0, cuerpo.size)
    val fin = ByteArrayOutputStream()
    fin.write(cuerpo)
    DataOutputStream(fin).writeInt(crc.value.toInt())
    return fin.toByteArray()
}

internal fun varintViejo(out: DataOutputStream, valor: Int) {
    var v = valor
    while ((v and 0x7F.inv()) != 0) {
        out.writeByte((v and 0x7F) or 0x80)
        v = v ushr 7
    }
    out.writeByte(v)
}

internal fun codificadorViejoV1(c: CancionesPlano): ByteArray {
    val bos = ByteArrayOutputStream()
    val out = DataOutputStream(bos)
    out.writeByte(1)
    out.writeShort(c.n)
    for (i in 0 until c.n) {
        out.writeLong(c.hashes[i])
        out.writeInt(c.duraciones[i])
        out.writeInt(c.ultimos[i].toInt())
        out.writeShort(c.cantidades[i])
        out.writeShort(c.mascaras[i].size)
        out.writeInt(c.notas[i].size)
        out.write(c.mascaras[i])
        out.write(c.notas[i])
    }
    out.flush()
    return crcAlFinal(bos.toByteArray())
}

internal fun codificadorViejoV2(c: CancionesPlano): ByteArray {
    val bos = ByteArrayOutputStream()
    val out = DataOutputStream(bos)
    out.writeByte(2)
    varintViejo(out, c.n)
    for (i in 0 until c.n) {
        out.writeLong(c.hashes[i])
        varintViejo(out, c.duraciones[i])
        out.writeLong(c.ultimos[i])
        varintViejo(out, c.cantidades[i])
        varintViejo(out, c.mascaras[i].size)
        varintViejo(out, c.notas[i].size)
        val conRitmo = c.periodos[i] > 0f
        out.writeByte(if (conRitmo) 1 else 0)
        if (conRitmo) {
            out.writeFloat(c.periodos[i])
            out.writeFloat(c.fases[i])
            out.writeByte(c.confianzas[i])
        }
        varintViejo(out, c.titulos[i].size)
        out.write(c.titulos[i])
        varintViejo(out, c.artistas[i].size)
        out.write(c.artistas[i])
        out.write(c.mascaras[i])
        out.write(c.notas[i])
    }
    out.flush()
    return crcAlFinal(bos.toByteArray())
}

internal fun codificadorViejoV3(c: CancionesPlano): ByteArray {
    val bos = ByteArrayOutputStream()
    val out = DataOutputStream(bos)
    out.writeByte(3)
    varintViejo(out, c.n)
    for (i in 0 until c.n) {
        out.writeLong(c.hashes[i])
        varintViejo(out, c.duraciones[i])
        out.writeLong(c.ultimos[i])
        varintViejo(out, c.cantidades[i])
        varintViejo(out, c.mascaras[i].size)
        varintViejo(out, c.notas[i].size)
        val conRitmo = c.periodos[i] > 0f
        val conVotos = c.votos[i].isNotEmpty()
        out.writeByte((if (conRitmo) 1 else 0) or (if (conVotos) 2 else 0))
        varintViejo(out, c.escuchas[i])
        if (conRitmo) {
            out.writeFloat(c.periodos[i])
            out.writeFloat(c.fases[i])
            out.writeByte(c.confianzas[i])
        }
        varintViejo(out, c.titulos[i].size)
        out.write(c.titulos[i])
        varintViejo(out, c.artistas[i].size)
        out.write(c.artistas[i])
        out.write(c.mascaras[i])
        out.write(c.notas[i])
        if (conVotos) out.write(c.votos[i])
    }
    out.flush()
    return crcAlFinal(bos.toByteArray())
}

internal class AzarDeMotor(semilla: Long) {
    val r = Random(semilla)

    fun notas(cantidad: Int): Pair<ByteArray, Int> {
        val t = IntArray(cantidad)
        val k = ByteArray(cantidad)
        var x = r.nextInt(2000)
        for (i in 0 until cantidad) {
            x += r.nextInt(400)
            t[i] = x
            k[i] = r.nextInt(3).toByte()
        }
        return NotasGuardadas(t, k, cantidad).codificar() to cantidad
    }

    fun texto(max: Int): ByteArray {
        val n = r.nextInt(max + 1)
        val s = StringBuilder()
        for (i in 0 until n) s.append(if (r.nextInt(8) == 0) 'ñ' else ('a' + r.nextInt(26)))
        return s.toString().toByteArray(Charsets.UTF_8)
    }

    fun lista(n: Int, maxNotas: Int, votos: Boolean, ritmo: Boolean, conPlaza: Boolean = true): CancionesPlano {
        val c = CancionesPlano(n)
        for (i in 0 until n) {
            val cant = if (maxNotas == 0) 0 else r.nextInt(maxNotas + 1)
            val (nb, cc) = notas(cant)
            c.hashes[i] = r.nextLong()
            c.duraciones[i] = r.nextInt(RegistroDeNotas.MAX_DURACION_MS.toInt() + 1)
            c.ultimos[i] = r.nextLong() and Long.MAX_VALUE
            c.cantidades[i] = cc
            c.escuchas[i] = r.nextInt(CodecDeCanciones.MAX_ESCUCHAS + 1)
            if (ritmo && r.nextBoolean()) {
                c.periodos[i] = 100f + r.nextFloat() * 900f
                c.fases[i] = r.nextFloat() * 500f
                c.confianzas[i] = r.nextInt(101)
            }
            c.titulos[i] = texto(if (conPlaza) 40 else 5)
            c.artistas[i] = texto(20)
            c.mascaras[i] = ByteArray(r.nextInt(40)).also { r.nextBytes(it) }
            c.notas[i] = nb
            if (votos && r.nextBoolean() && cc > 0) c.votos[i] = ByteArray((cc + 1) / 2).also { r.nextBytes(it) }
            if (votos && r.nextBoolean() && cc > 0) c.duracionesDeNotas[i] = ByteArray(cc).also { r.nextBytes(it) }
        }
        return c
    }
}

internal fun iguales(a: CancionesPlano?, b: CancionesPlano?, etiqueta: String = "") {
    if (a == null || b == null) {
        assertTrue("$etiqueta uno es null y otro no", a == null && b == null)
        return
    }
    assertEquals(etiqueta, a.n, b.n)
    assertEquals(etiqueta, a.migrada, b.migrada)
    assertArrayEquals(a.hashes, b.hashes)
    assertArrayEquals(a.duraciones, b.duraciones)
    assertArrayEquals(a.ultimos, b.ultimos)
    assertArrayEquals(a.cantidades, b.cantidades)
    assertArrayEquals(a.escuchas, b.escuchas)
    assertArrayEquals(a.confianzas, b.confianzas)
    for (i in 0 until a.n) {
        assertEquals(java.lang.Float.floatToIntBits(a.periodos[i]), java.lang.Float.floatToIntBits(b.periodos[i]))
        assertEquals(java.lang.Float.floatToIntBits(a.fases[i]), java.lang.Float.floatToIntBits(b.fases[i]))
        assertArrayEquals(a.titulos[i], b.titulos[i])
        assertArrayEquals(a.artistas[i], b.artistas[i])
        assertArrayEquals(a.mascaras[i], b.mascaras[i])
        assertArrayEquals(a.notas[i], b.notas[i])
        assertArrayEquals(a.votos[i], b.votos[i])
        assertArrayEquals(a.duracionesDeNotas[i], b.duracionesDeNotas[i])
    }
}

class MotorNativoTest {
    @Before
    fun hayLibreria() {
        assumeTrue("no hay libmemoria_rs del host (JUEGO_MEMORIA_RS)", CargaNativaDeTest.disponible)
    }

    private fun refDecodificar(d: ByteArray) = CodecDeCanciones.decodificarReferencia(d)
    private fun rsDecodificar(d: ByteArray) = MotorNativo.decodificar(d)

    @Test
    fun versionDelPuenteCoincide() {
        assertEquals(MotorNativo.VERSION_ABI, MotorNativo.nVersion())
        assertTrue(MotorNativo.cargada)
    }

    @Test
    fun codificarEsIdenticoByteAByte() {
        val az = AzarDeMotor(11)
        for (iter in 0 until 3000) {
            val c = az.lista(az.r.nextInt(9), if (iter % 50 == 0) 3000 else 60, votos = true, ritmo = true)
            val esperado = CodecDeCanciones.codificarReferencia(c)
            val obtenido = MotorNativo.codificar(c)
            assertArrayEquals("iter $iter", esperado, obtenido)
        }
    }

    @Test
    fun codificarConDuracionesDeLargoDistintoEsIdentico() {
        val az = AzarDeMotor(13)
        for (iter in 0 until 500) {
            val c = az.lista(1 + az.r.nextInt(4), 30, votos = true, ritmo = true)
            for (i in 0 until c.n) {
                if (az.r.nextBoolean()) c.duracionesDeNotas[i] = ByteArray(az.r.nextInt(40)).also { az.r.nextBytes(it) }
            }
            val esperado = CodecDeCanciones.codificarReferencia(c)
            assertArrayEquals("iter $iter", esperado, MotorNativo.codificar(c))
            val d = refDecodificar(esperado)
            for (i in 0 until d!!.n) assertTrue(d.duracionesDeNotas[i].isEmpty() || d.duracionesDeNotas[i].size == d.cantidades[i])
        }
    }

    @Test
    fun codificarConValoresRarosEsIdentico() {
        val az = AzarDeMotor(12)
        val especiales = floatArrayOf(Float.NaN, Float.POSITIVE_INFINITY, Float.NEGATIVE_INFINITY, -0f, 0f, -1f, 1e-30f, Float.MAX_VALUE)
        for (iter in 0 until 2000) {
            val c = az.lista(1 + az.r.nextInt(4), 20, votos = true, ritmo = false)
            for (i in 0 until c.n) {
                c.periodos[i] = especiales[az.r.nextInt(especiales.size)]
                c.fases[i] = especiales[az.r.nextInt(especiales.size)]
                c.confianzas[i] = az.r.nextInt(300) - 20
                c.escuchas[i] = az.r.nextInt()
                c.duraciones[i] = az.r.nextInt()
                c.cantidades[i] = az.r.nextInt()
                c.ultimos[i] = az.r.nextLong()
            }
            assertArrayEquals("iter $iter", CodecDeCanciones.codificarReferencia(c), MotorNativo.codificar(c))
        }
    }

    @Test
    fun decodificarV3EsIdentico() {
        val az = AzarDeMotor(13)
        for (iter in 0 until 2000) {
            val c = az.lista(az.r.nextInt(9), 80, votos = true, ritmo = true)
            val datos = CodecDeCanciones.codificarReferencia(c)
            val a = refDecodificar(datos)
            assertNotNull(a)
            iguales(a, rsDecodificar(datos), "iter $iter")
            iguales(c.also { it.migrada = false }, rsDecodificar(datos), "orig $iter")
        }
    }

    @Test
    fun decodificarV3ViejoEsIdenticoYSinDuraciones() {
        val az = AzarDeMotor(18)
        for (iter in 0 until 2000) {
            val c = az.lista(az.r.nextInt(9), 80, votos = true, ritmo = true)
            val d3 = codificadorViejoV3(c)
            val a = refDecodificar(d3)
            assertNotNull("v3 iter $iter", a)
            for (i in 0 until a!!.n) assertEquals(0, a.duracionesDeNotas[i].size)
            iguales(a, rsDecodificar(d3), "v3 $iter")
        }
    }

    @Test
    fun decodificarV1yV2ViejosEsIdentico() {
        val az = AzarDeMotor(14)
        for (iter in 0 until 2000) {
            val c = az.lista(az.r.nextInt(7), 80, votos = false, ritmo = true)
            for (i in 0 until c.n) c.escuchas[i] = 0
            val d1 = codificadorViejoV1(c)
            val a1 = refDecodificar(d1)
            assertNotNull("v1 iter $iter", a1)
            assertTrue(a1!!.migrada)
            iguales(a1, rsDecodificar(d1), "v1 $iter")
            val d2 = codificadorViejoV2(c)
            val a2 = refDecodificar(d2)
            assertNotNull("v2 iter $iter", a2)
            iguales(a2, rsDecodificar(d2), "v2 $iter")
        }
    }

    private fun mutar(az: AzarDeMotor, original: ByteArray): ByteArray {
        val cuerpo = original.copyOf(original.size - 4)
        val m = when (az.r.nextInt(6)) {
            0 -> cuerpo.copyOf(az.r.nextInt(cuerpo.size + 1))
            1 -> cuerpo.copyOf().also { if (it.isNotEmpty()) it[az.r.nextInt(it.size)] = az.r.nextInt(256).toByte() }
            2 -> cuerpo + ByteArray(1 + az.r.nextInt(5)).also { az.r.nextBytes(it) }
            3 -> cuerpo.copyOf().also { for (k in 0 until 1 + az.r.nextInt(4)) if (it.isNotEmpty()) it[az.r.nextInt(it.size)] = az.r.nextInt(256).toByte() }
            4 -> cuerpo.copyOf().also { if (it.isNotEmpty()) it[az.r.nextInt(minOf(it.size, 40))] = (0x80 or az.r.nextInt(128)).toByte() }
            else -> cuerpo.copyOfRange(az.r.nextInt(cuerpo.size / 2 + 1), cuerpo.size)
        }
        return if (az.r.nextInt(5) == 0) m else crcAlFinal(m)
    }

    @Test
    fun archivosTruncadosOCorruptosSeRechazanIgual() {
        val az = AzarDeMotor(15)
        var aceptados = 0
        var rechazados = 0
        for (iter in 0 until 12000) {
            val c = az.lista(1 + az.r.nextInt(4), 40, votos = true, ritmo = true)
            val base = when (iter % 4) {
                0 -> CodecDeCanciones.codificarReferencia(c)
                1 -> codificadorViejoV1(c.also { for (i in 0 until it.n) it.escuchas[i] = 0 })
                2 -> codificadorViejoV3(c)
                else -> codificadorViejoV2(c)
            }
            val mut = mutar(az, base)
            val a = refDecodificar(mut)
            val b = rsDecodificar(mut)
            iguales(a, b, "iter $iter")
            if (a == null) rechazados++ else aceptados++
        }
        assertTrue("rechazados=$rechazados", rechazados > 3000)
        assertTrue("aceptados=$aceptados", aceptados > 100)
    }

    @Test
    fun entradasMinimasYBasura() {
        val az = AzarDeMotor(16)
        for (largo in 0 until 12) assertNull(rsDecodificar(ByteArray(largo)).also { iguales(refDecodificar(ByteArray(largo)), it) })
        for (iter in 0 until 3000) {
            val b = ByteArray(az.r.nextInt(80))
            az.r.nextBytes(b)
            iguales(refDecodificar(b), rsDecodificar(b))
            val v = crcAlFinal(byteArrayOf((1 + az.r.nextInt(4)).toByte()) + b)
            iguales(refDecodificar(v), rsDecodificar(v))
        }
        val vacio = CancionesPlano(0)
        val d = CodecDeCanciones.codificarReferencia(vacio)
        assertArrayEquals(d, MotorNativo.codificar(vacio))
        iguales(refDecodificar(d), rsDecodificar(d))
    }

    @Test
    fun notasInvalidasDentroDeLaCancionSeRechazan() {
        val az = AzarDeMotor(17)
        for (iter in 0 until 3000) {
            val c = az.lista(1 + az.r.nextInt(3), 30, votos = false, ritmo = false)
            for (i in 0 until c.n) {
                val nb = c.notas[i].copyOf()
                if (nb.isNotEmpty() && az.r.nextBoolean()) nb[az.r.nextInt(nb.size)] = (0x80 or az.r.nextInt(128)).toByte()
                c.notas[i] = if (az.r.nextInt(4) == 0) ByteArray(az.r.nextInt(6)).also { az.r.nextBytes(it) } else nb
            }
            val d = CodecDeCanciones.codificarReferencia(c)
            iguales(refDecodificar(d), rsDecodificar(d), "iter $iter")
        }
    }

    private fun mascaraAzar(az: AzarDeMotor, tam: Int, densidad: Int): ByteArray {
        val m = ByteArray(tam)
        for (i in 0 until tam * 8) if (az.r.nextInt(100) < densidad) m[i shr 3] = (m[i shr 3].toInt() or (1 shl (i and 7))).toByte()
        return m
    }

    private fun comparaFusion(az: AzarDeMotor, iter: Int, estadisticas: IntArray) {
        val dur = if (az.r.nextInt(20) == 0) az.r.nextInt(5000) else 20_000 + az.r.nextInt(240_000)
        val buckets = (dur + 999) / 1000
        val gN = if (az.r.nextInt(10) == 0) az.r.nextInt(5) else az.r.nextInt(1, if (az.r.nextInt(30) == 0) 3000 else 400)
        val gT = IntArray(gN)
        val gK = ByteArray(gN)
        val gV = ByteArray(gN)
        var t = az.r.nextInt(500)
        for (i in 0 until gN) {
            t += az.r.nextInt(if (az.r.nextInt(10) == 0) 3 else 700)
            gT[i] = t
            gK[i] = az.r.nextInt(3).toByte()
            gV[i] = if (az.r.nextInt(30) == 0) (az.r.nextInt(256) - 128).toByte() else az.r.nextInt(0, 16).toByte()
        }
        val parecida = az.r.nextInt(4) != 0
        val nl = ArrayList<IntArray>()
        if (parecida) {
            for (i in 0 until gN) if (az.r.nextInt(10) < 8) nl.add(intArrayOf(gT[i] + az.r.nextInt(-90, 91), if (az.r.nextInt(8) == 0) az.r.nextInt(3) else gK[i].toInt()))
            for (i in 0 until az.r.nextInt(gN / 4 + 2)) nl.add(intArrayOf(az.r.nextInt(maxOf(1, t + 500)), az.r.nextInt(3)))
        } else {
            for (i in 0 until az.r.nextInt(300)) nl.add(intArrayOf(az.r.nextInt(maxOf(1, dur)), az.r.nextInt(3)))
        }
        nl.sortBy { it[0] }
        val nN = nl.size
        val nT = IntArray(nN) { maxOf(0, nl[it][0]) }
        nT.sort()
        val nK = ByteArray(nN) { nl[it][1].toByte() }
        val tam = maxOf(1, (dur + 7999) / 8000)
        val dens = az.r.nextInt(5) * 25
        val mG = mascaraAzar(az, tam + az.r.nextInt(3), if (dens == 0) 100 else dens)
        val mN = mascaraAzar(az, tam + az.r.nextInt(3), if (az.r.nextInt(3) == 0) 100 else 60 + az.r.nextInt(41))
        val conf = if (az.r.nextInt(40) == 0) Float.NaN else if (az.r.nextInt(8) == 0) 0.3f + az.r.nextFloat() * 0.3f else 0.6f + az.r.nextFloat() * 0.4f
        val tope = if (az.r.nextInt(8) == 0) az.r.nextInt(gN + nN + 2) else minOf(gN + nN, 3000)
        val salidaLen = if (az.r.nextInt(8) == 0) az.r.nextInt(gN + nN + 1) else gN + nN
        val mascaraLen = maxOf(mG.size, mN.size) + if (az.r.nextInt(10) == 0) 2 else 0
        val oT1 = IntArray(salidaLen) { Int.MIN_VALUE + it }
        val oK1 = ByteArray(salidaLen) { 55 }
        val oV1 = ByteArray(salidaLen) { 66 }
        val oM1 = ByteArray(mascaraLen) { 77 }
        val oT2 = oT1.copyOf()
        val oK2 = oK1.copyOf()
        val oV2 = oV1.copyOf()
        val oM2 = oM1.copyOf()
        val r1 = FusionDeNotas.fusionarReferencia(gT, gK, gV, gN, nT, nK, nN, mG, mN, dur, conf, tope, oT1, oK1, oV1, oM1)
        val r2 = MotorNativo.nFusionar(gT, gK, gV, gN, nT, nK, nN, mG, mN, dur, conf, tope, oT2, oK2, oV2, oM2)
        assertEquals("iter $iter codigo", r1, r2)
        assertArrayEquals("iter $iter T", oT1, oT2)
        assertArrayEquals("iter $iter K", oK1, oK2)
        assertArrayEquals("iter $iter V", oV1, oV2)
        assertArrayEquals("iter $iter M", oM1, oM2)
        when {
            r1 >= 0 -> estadisticas[0]++
            r1 == FusionDeNotas.RECHAZO_CONFIANZA -> estadisticas[1]++
            r1 == FusionDeNotas.RECHAZO_ALINEACION -> estadisticas[2]++
        }
        if (buckets < 0) estadisticas[3]++
    }

    @Test
    fun fusionarEsIdenticoEnMilesDeCasos() {
        val az = AzarDeMotor(21)
        val est = IntArray(4)
        for (iter in 0 until 8000) comparaFusion(az, iter, est)
        println("FUSION fusionadas=${est[0]} rechazoConfianza=${est[1]} rechazoAlineacion=${est[2]}")
        assertTrue("fusionadas=${est[0]}", est[0] > 2000)
        assertTrue("alineacion=${est[2]}", est[2] > 50)
        assertTrue("confianza=${est[1]}", est[1] > 100)
    }

    @Test
    fun fusionarConDuracionesExtremasCaeAlMismoResultado() {
        val az = AzarDeMotor(22)
        for (dur in intArrayOf(0, 1, 999, 1000, 1001, -1, -999, -1000, -5000, 1_800_000, Int.MAX_VALUE - 998, Int.MAX_VALUE)) {
            val gT = intArrayOf(1000, 2000, 3000, 4000, 5000, 6000, 7000, 8000, 9000)
            val gK = ByteArray(9)
            val gV = ByteArray(9) { 1 }
            val n = gT.size
            val m = ByteArray(300) { -1 }
            val a = Array(4) { arrayOf(IntArray(18), ByteArray(18), ByteArray(18), ByteArray(300)) }
            val r1 = try {
                FusionDeNotas.fusionarReferencia(gT, gK, gV, n, gT, gK, n, m, m, dur, 0.9f, 3000, a[0][0] as IntArray, a[0][1] as ByteArray, a[0][2] as ByteArray, a[0][3] as ByteArray)
            } catch (e: RuntimeException) {
                Int.MIN_VALUE
            }
            if (r1 != Int.MIN_VALUE) {
                val r2 = FusionDeNotas.fusionar(gT, gK, gV, n, gT, gK, n, m, m, dur, 0.9f, 3000, a[1][0] as IntArray, a[1][1] as ByteArray, a[1][2] as ByteArray, a[1][3] as ByteArray)
                val r3 = MotorNativo.nFusionar(gT, gK, gV, n, gT, gK, n, m, m, dur, 0.9f, 3000, a[2][0] as IntArray, a[2][1] as ByteArray, a[2][2] as ByteArray, a[2][3] as ByteArray)
                assertEquals("dur $dur", r1, r3)
                assertArrayEquals(a[0][0] as IntArray, a[2][0] as IntArray)
                assertArrayEquals(a[0][2] as ByteArray, a[2][2] as ByteArray)
                assertEquals(r1, r2)
            } else {
                val r3 = MotorNativo.nFusionar(gT, gK, gV, n, gT, gK, n, m, m, dur, 0.9f, 3000, a[2][0] as IntArray, a[2][1] as ByteArray, a[2][2] as ByteArray, a[2][3] as ByteArray)
                assertEquals("dur $dur", MotorNativo.ERROR_NATIVO, r3)
            }
        }
        assertNotNull(az)
    }

    @Test
    fun refinarRitmoEsIdentico() {
        val az = AzarDeMotor(23)
        var tipos = IntArray(3)
        for (iter in 0 until 60000) {
            val pg = if (az.r.nextInt(10) == 0) 0.0 else 300.0 + az.r.nextDouble() * 400.0
            val pn = if (az.r.nextInt(3) == 0) pg * (0.97 + az.r.nextDouble() * 0.06) else 300.0 + az.r.nextDouble() * 400.0
            val fg = az.r.nextDouble() * 700.0
            val fnn = az.r.nextDouble() * 700.0
            val cg = az.r.nextInt(101)
            val cn = az.r.nextInt(101)
            val esc = az.r.nextInt(-1, 12)
            val des = az.r.nextInt(-300, 300)
            val s1 = DoubleArray(3)
            val s2 = DoubleArray(3)
            val r1 = FusionDeNotas.refinarRitmoReferencia(pg, fg, cg, esc, pn, fnn, cn, des, s1)
            val r2 = MotorNativo.nRefinarRitmo(pg, fg, cg, esc, pn, fnn, cn, des, s2)
            assertEquals(r1, r2)
            for (k in 0 until 3) assertEquals("iter $iter k=$k", java.lang.Double.doubleToLongBits(s1[k]), java.lang.Double.doubleToLongBits(s2[k]))
            tipos[r1]++
        }
        for (x in listOf(Double.NaN, 0.0, -1.0, Double.POSITIVE_INFINITY)) {
            val s1 = DoubleArray(3)
            val s2 = DoubleArray(3)
            assertEquals(
                FusionDeNotas.refinarRitmoReferencia(x, 1.0, 5, 2, 500.0, x, 5, 0, s1),
                MotorNativo.nRefinarRitmo(x, 1.0, 5, 2, 500.0, x, 5, 0, s2),
            )
            for (k in 0 until 3) assertEquals(java.lang.Double.doubleToLongBits(s1[k]), java.lang.Double.doubleToLongBits(s2[k]))
        }
        assertTrue(tipos.all { it > 200 })
    }

    @Test
    fun archivoGrandeDeCincoMilCancionesEsIdentico() {
        val az = AzarDeMotor(31)
        val c = CancionesPlano(5000)
        for (i in 0 until 5000) {
            val cant = 1600 + az.r.nextInt(900)
            val (nb, cc) = az.notas(cant)
            c.hashes[i] = az.r.nextLong()
            c.duraciones[i] = 100_000 + az.r.nextInt(300_000)
            c.ultimos[i] = 1_700_000_000_000L + i
            c.cantidades[i] = cc
            c.escuchas[i] = 1 + az.r.nextInt(30)
            c.periodos[i] = 400f + az.r.nextFloat() * 200f
            c.fases[i] = az.r.nextFloat() * 400f
            c.confianzas[i] = az.r.nextInt(101)
            c.titulos[i] = az.texto(30)
            c.artistas[i] = az.texto(20)
            c.mascaras[i] = ByteArray(40).also { az.r.nextBytes(it) }
            c.notas[i] = nb
            c.votos[i] = ByteArray((cc + 1) / 2).also { v -> for (k in v.indices) v[k] = az.r.nextInt(256).toByte() }
        }
        val esperado = CodecDeCanciones.codificarReferencia(c)
        val obtenido = MotorNativo.codificar(c)
        println("GRANDE bytes=${esperado.size}")
        assertTrue(esperado.size > 20_000_000)
        assertArrayEquals(esperado, obtenido)
        iguales(refDecodificar(esperado), rsDecodificar(esperado), "grande")
        for (pos in intArrayOf(10, esperado.size / 2, esperado.size - 1)) {
            val malo = esperado.copyOf()
            malo[pos] = (malo[pos] + 1).toByte()
            assertNull(rsDecodificar(malo))
            assertNull(refDecodificar(malo))
        }
        val corto = esperado.copyOf(esperado.size - 1)
        assertNull(rsDecodificar(corto))
        assertNull(refDecodificar(corto))
    }

    @Test
    fun elInterruptorFuerzaKotlin() {
        val c = AzarDeMotor(41).lista(3, 30, votos = true, ritmo = true)
        val d = CodecDeCanciones.codificarReferencia(c)
        MotorNativo.forzarKotlin = true
        try {
            assertFalse(MotorNativo.activo)
            assertArrayEquals(d, CodecDeCanciones.codificar(c))
            iguales(refDecodificar(d), CodecDeCanciones.decodificar(d))
        } finally {
            MotorNativo.forzarKotlin = false
        }
        assertTrue(MotorNativo.activo)
        assertArrayEquals(d, CodecDeCanciones.codificar(c))
        iguales(refDecodificar(d), CodecDeCanciones.decodificar(d))
    }

    private class AlmacenDePrueba : AlmacenDeBytes {
        var datos: ByteArray? = null
        override fun leer(): ByteArray? = datos
        override fun escribir(datos: ByteArray): Boolean {
            this.datos = datos.copyOf()
            return true
        }
    }

    @Test
    fun laMemoriaDeCancionesGuardaYCargaIgualConYSinNativo() {
        val az = AzarDeMotor(51)
        val almacen = AlmacenDePrueba()
        val m = MemoriaDeCanciones(almacen, { 1_700_000_000_000L })
        for (i in 0 until 120) {
            val (_, cc) = az.notas(40 + az.r.nextInt(300))
            val t = IntArray(cc)
            var x = 500
            for (k in 0 until cc) {
                x += 100 + az.r.nextInt(400)
                t[k] = x
            }
            val mascara = ByteArray(40) { -1 }
            m.put(i.toLong() * 31L + 7L, 200_000L, NotasGuardadas(t, ByteArray(cc) { (it % 3).toByte() }, cc), mascara, true, "Cancion $i", "Autor ${i % 7}", 0.9f)
        }
        assertTrue(m.save())
        val enRust = almacen.datos!!
        MotorNativo.forzarKotlin = true
        val enKotlin = try {
            val m2 = MemoriaDeCanciones(AlmacenDePrueba().also { it.datos = enRust }, { 1_700_000_000_000L })
            assertEquals(120, m2.tamano)
            m2.put(1L, 200_000L, NotasGuardadas(IntArray(3) { it * 100 }, ByteArray(3), 3), ByteArray(40) { -1 }, true, "Nueva", "A", 0.9f)
            val a = AlmacenDePrueba().also { it.datos = enRust }
            val m3 = MemoriaDeCanciones(a, { 1_700_000_000_000L })
            m3.put(1L, 200_000L, NotasGuardadas(IntArray(3) { it * 100 }, ByteArray(3), 3), ByteArray(40) { -1 }, true, "Nueva", "A", 0.9f)
            assertTrue(m3.save())
            a.datos!!
        } finally {
            MotorNativo.forzarKotlin = false
        }
        val b = AlmacenDePrueba().also { it.datos = enRust }
        val m4 = MemoriaDeCanciones(b, { 1_700_000_000_000L })
        assertEquals(120, m4.tamano)
        m4.put(1L, 200_000L, NotasGuardadas(IntArray(3) { it * 100 }, ByteArray(3), 3), ByteArray(40) { -1 }, true, "Nueva", "A", 0.9f)
        assertTrue(m4.save())
        assertArrayEquals(enKotlin, b.datos!!)
        assertArrayEquals(enRust, CodecDeCanciones.codificarReferencia(CodecDeCanciones.decodificarReferencia(enRust)!!))
    }
}
