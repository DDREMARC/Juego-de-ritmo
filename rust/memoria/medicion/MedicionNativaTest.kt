package com.dremarc.juegoderitmo

import java.lang.management.ManagementFactory
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test

class MedicionNativaTest {
    @Before
    fun hayLibreriaYSePidioMedir() {
        assumeTrue("medicion apagada (JUEGO_MEDIR=1)", System.getProperty("juego.medir") == "1")
        assumeTrue("no hay libmemoria_rs del host", CargaNativaDeTest.disponible)
    }

    private val hilo = ManagementFactory.getThreadMXBean() as com.sun.management.ThreadMXBean

    private fun asignado(): Long = hilo.getThreadAllocatedBytes(Thread.currentThread().id)

    private fun mediana(repeticiones: Int, calentar: Int, f: () -> Unit): Double {
        repeat(calentar) { f() }
        val t = DoubleArray(repeticiones)
        for (i in 0 until repeticiones) {
            val ini = System.nanoTime()
            f()
            t[i] = (System.nanoTime() - ini) / 1e6
        }
        t.sort()
        return t[repeticiones / 2]
    }

    private fun bytesAsignados(f: () -> Unit): Long {
        System.gc()
        val a = asignado()
        f()
        return asignado() - a
    }

    private fun lista(az: AzarDeMotor, n: Int): CancionesPlano {
        val c = CancionesPlano(n)
        for (i in 0 until n) {
            val (nb, cc) = az.notas(1600 + az.r.nextInt(900))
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
            c.votos[i] = ByteArray((cc + 1) / 2).also { v -> for (k in v.indices) v[k] = az.r.nextInt(16).toByte() }
        }
        return c
    }

    @Test
    fun medirCodec() {
        for (n in intArrayOf(1000, 5000)) {
            val c = lista(AzarDeMotor(100L + n), n)
            val datos = CodecDeCanciones.codificarReferencia(c)
            val reps = if (n == 1000) 31 else 21
            val kDec = mediana(reps, 6) { CodecDeCanciones.decodificarReferencia(datos) }
            val rDec = mediana(reps, 6) { MotorNativo.decodificar(datos) }
            val kDecMb = bytesAsignados { CodecDeCanciones.decodificarReferencia(datos) } / 1048576.0
            val rDecMb = bytesAsignados { MotorNativo.decodificar(datos) } / 1048576.0
            val kEnc = mediana(reps, 6) { CodecDeCanciones.codificarReferencia(c) }
            val rEnc = mediana(reps, 6) { MotorNativo.codificar(c) }
            val kEncMb = bytesAsignados { CodecDeCanciones.codificarReferencia(c) } / 1048576.0
            val rEncMb = bytesAsignados { MotorNativo.codificar(c) } / 1048576.0
            println(
                "MEDIDA codec canciones=$n archivoMB=${"%.1f".format(datos.size / 1048576.0)} " +
                    "decodKotlinMs=${"%.1f".format(kDec)} decodRustMs=${"%.1f".format(rDec)} " +
                    "decodKotlinHeapMB=${"%.1f".format(kDecMb)} decodRustHeapMB=${"%.1f".format(rDecMb)} " +
                    "encKotlinMs=${"%.1f".format(kEnc)} encRustMs=${"%.1f".format(rEnc)} " +
                    "encKotlinHeapMB=${"%.1f".format(kEncMb)} encRustHeapMB=${"%.1f".format(rEncMb)}",
            )
            val soloNativoDec = mediana(reps, 6) { MotorNativo.nDecodificar(datos) }
            val buf = ByteArray(datos.size)
            val soloNativoEnc = mediana(reps, 6) {
                MotorNativo.codificar(c)
            }
            println("MEDIDA codec-detalle canciones=$n soloJniDecodificarMs=${"%.1f".format(soloNativoDec)} codificarCompletoMs=${"%.1f".format(soloNativoEnc)} ${buf.size}")
        }
    }

    private class CasoFusion(val n: Int) {
        val r = java.util.Random(n.toLong())
        val gT = IntArray(n)
        val gK = ByteArray(n)
        val gV = ByteArray(n) { 3 }
        val nT: IntArray
        val nK: ByteArray
        val dur = n * 700 + 5000
        val mascara = ByteArray((dur / 1000 + 8) / 8) { -1 }
        val tope = minOf(n * 2, 3000)
        val oT = IntArray(n * 2)
        val oK = ByteArray(n * 2)
        val oV = ByteArray(n * 2)
        val oM = ByteArray(mascara.size)

        init {
            var t = 500
            for (i in 0 until n) {
                t += 300 + r.nextInt(400)
                gT[i] = t
                gK[i] = r.nextInt(3).toByte()
            }
            val l = ArrayList<IntArray>()
            for (i in 0 until n) if (r.nextInt(10) < 9) l.add(intArrayOf(gT[i] + r.nextInt(-40, 41), gK[i].toInt()))
            for (i in 0 until n / 10) l.add(intArrayOf(r.nextInt(t), r.nextInt(3)))
            l.sortBy { it[0] }
            nT = IntArray(l.size) { maxOf(0, l[it][0]) }
            nK = ByteArray(l.size) { l[it][1].toByte() }
        }
    }

    @Test
    fun medirFusionRitmoEIndice() {
        for (n in intArrayOf(350, 3000)) {
            val c = CasoFusion(n)
            val reps = 20000
            fun ref() = FusionDeNotas.fusionarReferencia(c.gT, c.gK, c.gV, n, c.nT, c.nK, c.nT.size, c.mascara, c.mascara, c.dur, 0.9f, c.tope, c.oT, c.oK, c.oV, c.oM)
            fun rs() = MotorNativo.nFusionar(c.gT, c.gK, c.gV, n, c.nT, c.nK, c.nT.size, c.mascara, c.mascara, c.dur, 0.9f, c.tope, c.oT, c.oK, c.oV, c.oM)
            var x = 0
            repeat(reps) { x += ref(); x += rs() }
            var ini = System.nanoTime()
            repeat(reps) { x += ref() }
            val k = (System.nanoTime() - ini) / 1000.0 / reps
            ini = System.nanoTime()
            repeat(reps) { x += rs() }
            val r = (System.nanoTime() - ini) / 1000.0 / reps
            println("MEDIDA fusion notas=$n kotlinUs=${"%.2f".format(k)} rustUs=${"%.2f".format(r)} (x=$x)")
        }
        val s = DoubleArray(3)
        var x = 0
        val reps = 3_000_000
        repeat(reps) { x += FusionDeNotas.refinarRitmoReferencia(500.0, 100.0, 80, 3, 505.0, 110.0, 90, 0, s); x += MotorNativo.nRefinarRitmo(500.0, 100.0, 80, 3, 505.0, 110.0, 90, 0, s) }
        var ini = System.nanoTime()
        repeat(reps) { x += FusionDeNotas.refinarRitmoReferencia(500.0, 100.0, 80, 3, 505.0, 110.0, 90, 0, s) }
        val kr = (System.nanoTime() - ini) / 1000.0 / reps * 1000
        ini = System.nanoTime()
        repeat(reps) { x += MotorNativo.nRefinarRitmo(500.0, 100.0, 80, 3, 505.0, 110.0, 90, 0, s) }
        val rr = (System.nanoTime() - ini) / 1000.0 / reps * 1000
        println("MEDIDA refinarRitmo kotlinNs=${"%.1f".format(kr)} rustNs=${"%.1f".format(rr)} (x=$x)")

        val kIdx = IndiceDeHashes()
        var rsOk = true
        try {
            MotorNativo.nIndiceLimpiar()
        } catch (e: UnsatisfiedLinkError) {
            rsOk = false
        }
        if (!rsOk) {
            println("MEDIDA indice: la libreria no trae la funcion indice (compilar con --features indice)")
            return
        }
        for (i in 0 until 5000) {
            kIdx.agregar(i.toLong() * 7919L + 1L, 240_000)
            MotorNativo.nIndiceAgregar(i.toLong() * 7919L + 1L, 240_000)
        }
        val rnd = java.util.Random(5)
        val qs = LongArray(1 shl 16) { rnd.nextInt(5000).toLong() * 7919L + 1L }
        val mask = qs.size - 1
        val rep = 4_000_000
        repeat(rep) { x += kIdx.buscar(qs[it and mask], 240_500L, 2000L) }
        repeat(rep) { x += MotorNativo.nIndiceBuscar(qs[it and mask], 240_500L, 2000L) }
        ini = System.nanoTime()
        repeat(rep) { x += kIdx.buscar(qs[it and mask], 240_500L, 2000L) }
        val ki = (System.nanoTime() - ini) / rep.toDouble()
        ini = System.nanoTime()
        repeat(rep) { x += MotorNativo.nIndiceBuscar(qs[it and mask], 240_500L, 2000L) }
        val ri = (System.nanoTime() - ini) / rep.toDouble()
        println("MEDIDA indice canciones=5000 kotlinNs=${"%.1f".format(ki)} rustMasJniNs=${"%.1f".format(ri)} (x=$x)")
    }

    @Test
    fun medirListaYPutIntactos() {
        val almacen = object : AlmacenDeBytes {
            var datos: ByteArray? = null
            override fun leer(): ByteArray? = datos
            override fun escribir(datos: ByteArray): Boolean {
                this.datos = datos.copyOf()
                return true
            }
        }
        val m = MemoriaDeCanciones(almacen, { 1_700_000_000_000L })
        val az = AzarDeMotor(77)
        val (nb, cc) = az.notas(2000)
        val notas = NotasGuardadas(IntArray(cc) { it * 100 }, ByteArray(cc), cc)
        val mascara = ByteArray(30) { -1 }
        for (i in 0 until 5000) m.put(i.toLong() * 7919L + 1L, 240_000L, notas, mascara, true, "Cancion $i", "Artista ${i % 97}")
        val lista = mediana(15, 5) { m.instantanea() }
        val guardar = mediana(5, 1) { m.save() }
        println("MEDIDA lista5000 instantaneaMs=${"%.2f".format(lista)} guardarSiNoHayCambiosMs=${"%.2f".format(guardar)} (${nb.size})")
    }
}
