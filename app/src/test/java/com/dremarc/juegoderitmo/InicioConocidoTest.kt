package com.dremarc.juegoderitmo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Random

internal class EscenaGuionada(
    val almacen: AlmacenEnMemoria,
    val golpesDeLaCancion: DoubleArray,
    val teclasDeLosGolpes: IntArray,
    val duracionMs: Long = 90_000L,
    val inicioMs: Double = 0.0,
    val desfaseDeGolpes: Double = 0.0,
    val conPartida: Boolean = true,
) {
    val mundo = MundoLateral()
    val partida = Partida(mundo).also {
        it.conPortal = false
        it.modo.empezarEn(Escena.PRIMERA_PERSONA)
    }
    val memoria = MemoriaDeLaCancion({ MemoriaDeCanciones(almacen) }, { it.run() })
    private val golpes = BooleanArray(3)
    var posicion = inicioMs
    private var siguiente = 0
    var tocando = false
    val hora get() = partida.tiempoMs

    init {
        partida.guardadas = memoria
        while (siguiente < golpesDeLaCancion.size && golpesDeLaCancion[siguiente] + desfaseDeGolpes < inicioMs) siguiente++
    }

    fun cuadro() {
        posicion += 1000.0 * DT
        var golpe = false
        golpes.fill(false)
        while (siguiente < golpesDeLaCancion.size && golpesDeLaCancion[siguiente] + desfaseDeGolpes <= posicion) {
            golpes[teclasDeLosGolpes[siguiente]] = true
            golpe = true
            siguiente++
        }
        if (conPartida) {
            mundo.avanzar(DT, true, 40f, ESPECTRO[0], ESPECTRO[ESPECTRO.size - 1] - 0.04f, ESPECTRO, golpe, 0.7f)
            partida.posicionDeLaCancionMs = posicion.toLong()
            partida.avanzar(DT, true, if (golpe) 1f else 0f, golpe, ESPECTRO, 0f, golpe && golpes[0], golpes)
        }
        val ficha = FichaDeMusica("Give Me More", "Aloboi", "App", duracionMs, posicion.toLong(), true)
        memoria.avanzar(ficha, posicion.toLong(), true, true, 0f, golpes, golpe, if (conPartida) hora else posicion)
    }

    fun correr(segundos: Float) {
        repeat((segundos * 60).toInt()) { cuadro() }
    }
}

class InicioConocidoTest {
    private fun cancion(finMs: Int, azar: Random, perdida: Double, jitter: Double): Pair<DoubleArray, IntArray> {
        val t = ArrayList<Double>()
        val k = ArrayList<Int>()
        var x = 500.0
        while (x < finMs) {
            if (azar.nextDouble() >= perdida) {
                t.add(x + azar.nextGaussian() * jitter)
                k.add(0)
            }
            x += 250.0
        }
        var y = 700.0
        while (y < finMs) {
            if (azar.nextDouble() >= perdida) {
                t.add(y + azar.nextGaussian() * jitter)
                k.add(2)
            }
            y += 500.0
        }
        val idx = t.indices.sortedBy { t[it] }
        return Pair(DoubleArray(idx.size) { t[idx[it]] }, IntArray(idx.size) { k[idx[it]] })
    }

    private fun aprender(almacen: AlmacenEnMemoria, escuchas: Int, finMs: Int, perdida: Double, jitter: Double, desfasePorEscucha: Double, semilla: Long) {
        val azar = Random(semilla)
        for (v in 0 until escuchas) {
            val (t, k) = cancion(finMs, azar, perdida, jitter)
            val e = EscenaGuionada(almacen, t, k, desfaseDeGolpes = azar.nextGaussian() * desfasePorEscucha, conPartida = false)
            e.correr(finMs / 1000f + 1f)
            e.memoria.alPausar()
        }
    }

    private fun notasPorSegundo(almacen: AlmacenEnMemoria, dur: Long): IntArray {
        val m = MemoriaDeCanciones(almacen)
        val r = m.abrir(MemoriaDeCanciones.clave("Give Me More", "Aloboi"), dur, "Give Me More", "Aloboi") ?: return IntArray(0)
        val n = r.notas ?: return IntArray(0)
        val out = IntArray(60)
        val ti = IntArray(4000)
        val te = ByteArray(4000)
        val c = n.entre(0, 60_000, 0, ti, te)
        for (i in 0 until c) out[ti[i] / 1000]++
        println("SIM guardadas ${n.cantidad} visibles $c votosMin ${n.votosMinimos} escuchas ${n.escuchas}")
        return out
    }

    private fun visiblesPorSegundo(almacen: AlmacenEnMemoria, t: DoubleArray, k: IntArray, inicioMs: Double, segundos: Int): IntArray {
        val e = EscenaGuionada(almacen, t, k, inicioMs = inicioMs)
        val vistas = Array(segundos) { HashSet<Long>() }
        repeat(60 * segundos) { f ->
            e.cuadro()
            val p = e.partida
            for (i in 0 until p.cantidadDeNotasCayendo) {
                vistas[f / 60].add(p.teclaDeNotaCayendo(i) * 10_000_000L + (p.objetivoDeNotaCayendoMs(i) / 50).toLong())
            }
        }
        return IntArray(segundos) { vistas[it].size }
    }

    @Test fun `cancion conocida con golpes consistentes da notas desde el inicio`() {
        for (inicio in doubleArrayOf(0.0, 3000.0)) {
            val almacen = AlmacenEnMemoria()
            aprender(almacen, 4, 60_000, 0.0, 0.0, 0.0, 1L)
            val azar = Random(99)
            val (t, k) = cancion(60_000, azar, 0.0, 0.0)
            val v = visiblesPorSegundo(almacen, t, k, inicio, 12)
            println("SIM consistentes inicio $inicio ${v.toList()}")
            val desde = if (inicio == 0.0) 3 else 3
            for (s in desde until 12) assertTrue("inicio $inicio seg $s ${v.toList()}", v[s] >= 3)
        }
    }

    @Test fun `cancion conocida con golpes ruidosos entre escuchas`() {
        for (semilla in longArrayOf(1L, 2L, 3L)) {
            val almacen = AlmacenEnMemoria()
            aprender(almacen, 5, 60_000, 0.3, 25.0, 30.0, semilla)
            val porSegundo = notasPorSegundo(almacen, 90_000L)
            println("SIM ruidosas semilla $semilla guardadas por seg ${porSegundo.toList()}")
            val azar = Random(99)
            val (t, k) = cancion(60_000, azar, 0.3, 25.0)
            val v = visiblesPorSegundo(almacen, t, k, 3000.0, 30)
            println("SIM ruidosas semilla $semilla visibles ${v.toList()}")
        }
    }

    private fun aprenderPorPartes(almacen: AlmacenEnMemoria, t: DoubleArray, k: IntArray) {
        val tramos = arrayOf(doubleArrayOf(0.0, 40.0), doubleArrayOf(36.0, 70.0), doubleArrayOf(32.0, 70.0), doubleArrayOf(31.0, 70.0))
        for (tr in tramos) {
            val e = EscenaGuionada(almacen, t, k, inicioMs = tr[0] * 1000.0, conPartida = false)
            e.correr((tr[1] - tr[0]).toFloat())
            println("SIM tramo ${tr.toList()} conf ${e.memoria.confianza} estado ${e.memoria.estado} conocida ${e.memoria.cancionConocida}")
            e.memoria.alPausar()
            notasPorSegundo(almacen, 90_000L)
        }
    }

    @Test fun `una cancion aprendida por partes ensena el inicio aunque solo se oyera una vez`() {
        val almacen = AlmacenEnMemoria()
        val (t, k) = cancion(90_000, Random(5), 0.0, 0.0)
        aprenderPorPartes(almacen, t, k)
        val porSegundo = notasPorSegundo(almacen, 90_000L)
        println("SIM partes guardadas visibles por seg ${porSegundo.toList()}")
        for (s in 1 until 30) assertTrue("seg $s ${porSegundo.toList()}", porSegundo[s] >= 3)
        for (inicio in doubleArrayOf(0.0, 3000.0)) {
            val v = visiblesPorSegundo(almacen, t, k, inicio, 30)
            println("SIM partes inicio $inicio ${v.toList()}")
            for (s in 3 until 30) assertTrue("inicio $inicio seg $s ${v.toList()}", v[s] >= 3)
        }
    }

    @Test fun `el filtro de un voto sigue quitando el ruido donde hay notas confirmadas`() {
        val t = IntArray(12)
        val k = ByteArray(12)
        val v = ByteArray(12)
        for (i in 0 until 8) {
            t[i] = 10_000 + i * 250
            k[i] = 0
            v[i] = 3
        }
        t[8] = 10_100; k[8] = 0; v[8] = 1
        t[9] = 10_600; k[9] = 0; v[9] = 1
        t[10] = 40_000; k[10] = 0; v[10] = 1
        t[11] = 40_250; k[11] = 0; v[11] = 1
        val idx = (0 until 12).sortedBy { t[it] }
        val tt = IntArray(12) { t[idx[it]] }
        val kk = ByteArray(12) { k[idx[it]] }
        val vv = ByteArray(12) { v[idx[it]] }
        val n = NotasGuardadas(tt, kk, 12, vv, 2, null, 5)
        val ot = IntArray(50)
        val ok = ByteArray(50)
        val c = n.entre(0, 60_000, 0, ot, ok)
        assertEquals(10, c)
        for (i in 0 until c) assertTrue(ot[i] != 10_100 && ot[i] != 10_600)
    }
}
