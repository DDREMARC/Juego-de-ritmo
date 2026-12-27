package com.dremarc.juegoderitmo

import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NotasPredichasTest {
    private val cuadro = 1000.0 / 60.0

    private class Escena(val notas: NotasPredichas = NotasPredichas()) {
        val golpes = BooleanArray(3)
        val niveles = floatArrayOf(0.5f, 0.5f, 0.5f)
        val resueltas = ArrayList<Triple<Int, Double, Int>>()
        init {
            notas.alResolver = { n -> resueltas.add(Triple(n.tecla, n.realMs, n.estado)) }
        }

        fun paso(t: Double, vararg teclas: Int, lider: Int = 0) {
            golpes.fill(false)
            for (k in teclas) golpes[k] = true
            notas.avanzar(t, golpes, niveles, lider)
        }
    }

    private fun correr(e: Escena, desdeMs: Double, hastaMs: Double, periodoMs: Double, tecla: Int, lider: Int = 0, saltar: (Int) -> Boolean = { false }) {
        var t = desdeMs
        var i = 0
        var proximo = desdeMs
        while (t < hastaMs) {
            val hay = t >= proximo
            if (hay) {
                val omitir = saltar(i)
                i++
                proximo += periodoMs
                if (!omitir) e.paso(t, tecla, lider = lider) else e.paso(t, lider = lider)
            } else e.paso(t, lider = lider)
            t += cuadro
        }
    }

    @Test
    fun elTempoSeEstimaDeUnPulsoParejo() {
        for (bpm in intArrayOf(85, 100, 120, 140)) {
            val e = Escena()
            correr(e, 0.0, 14000.0, 60000.0 / bpm, 0)
            assertTrue("bpm $bpm dio ${e.notas.bpm}", abs(e.notas.bpm - bpm) / bpm < 0.03)
            assertTrue("confianza ${e.notas.confianzaDeTempo}", e.notas.confianzaDeTempo > 0.5f)
        }
    }

    @Test
    fun unPulsoParejoDaNotasQueSeConfirman() {
        val e = Escena()
        correr(e, 0.0, 20000.0, 500.0, 0)
        val n = e.notas
        assertTrue("emitidas ${n.emitidas}", n.emitidas >= 20)
        assertTrue("falladas ${n.falladas}", n.falladas <= 1)
        assertTrue(n.confirmadas >= n.emitidas - 3)
        for ((tecla, real, estado) in e.resueltas) {
            assertEquals(0, tecla)
            assertEquals(NotaPredicha.CONFIRMADA, estado)
            assertTrue(real > 0.0)
        }
    }

    @Test
    fun laNotaAparecePorAnticipadoYSeAlineaConLoReal() {
        val e = Escena()
        correr(e, 0.0, 12000.0, 500.0, 0)
        var vista = 0
        var t = 12000.0
        var proximo = 12000.0
        var maxCaida = 0.0
        var minCaida = Double.MAX_VALUE
        while (t < 18000.0) {
            if (t >= proximo) {
                e.paso(t, 0)
                proximo += 500.0
            } else e.paso(t)
            for (i in 0 until e.notas.cantidadVisible) {
                val n = e.notas.nota(i)
                vista++
                assertTrue(n.objetivoMs > t - 120.0)
                maxCaida = maxOf(maxCaida, n.duracionDeCaidaMs)
                minCaida = minOf(minCaida, n.duracionDeCaidaMs)
            }
            t += cuadro
        }
        assertTrue(vista > 0)
        assertTrue("caida $minCaida..$maxCaida", minCaida >= 600.0 && maxCaida <= 1300.0)
        for ((_, real, estado) in e.resueltas) if (estado == NotaPredicha.CONFIRMADA) assertTrue(!real.isNaN())
    }

    @Test
    fun siElPulsoSeCortaLasNotasFallanYSeDetienen() {
        val e = Escena()
        correr(e, 0.0, 12000.0, 500.0, 0)
        val antes = e.notas.emitidas
        var t = 12000.0
        while (t < 24000.0) {
            e.paso(t)
            t += cuadro
        }
        assertTrue("fallo ${e.notas.falladas}", e.notas.falladas >= 1)
        val despues = e.notas.emitidas
        assertTrue("tras el corte siguieron ${despues - antes}", despues - antes <= 4)
        var tarde = 0
        for (i in 0 until 1) tarde += e.notas.cantidadVisible
        assertEquals(0, tarde)
    }

    @Test
    fun elSilencioYElRuidoNoDanNotas() {
        for (c in CorpusSintetico.ruidos()) {
            val m = MedidorDeNotasPredichas.medir(c)
            assertEquals(c.nombre, 0, m.emitidas)
        }
        val e = Escena()
        var t = 0.0
        while (t < 20000.0) {
            e.paso(t)
            t += cuadro
        }
        assertEquals(0, e.notas.emitidas)
    }

    @Test
    fun golpesAlAzarNoDanNotas() {
        val e = Escena()
        var semilla = 12345L
        var t = 0.0
        while (t < 40000.0) {
            semilla = semilla * 6364136223846793005L + 1442695040888963407L
            val u = ((semilla ushr 33) % 1000).toInt()
            if (u < 25) e.paso(t, ((semilla ushr 20) % 3).toInt()) else e.paso(t)
            t += cuadro
        }
        assertTrue("emitidas ${e.notas.emitidas}", e.notas.emitidas <= 4)
    }

    @Test
    fun soloSeVenNotasDeLaTeclaLider() {
        val e = Escena()
        var t = 0.0
        var proximo = 0.0
        var vistas = 0
        while (t < 24000.0) {
            val lider = if (t < 12000.0) 0 else 2
            if (t >= proximo) {
                e.paso(t, 0, 2, lider = lider)
                proximo += 500.0
            } else e.paso(t, lider = lider)
            for (i in 0 until e.notas.cantidadVisible) {
                assertEquals(lider, e.notas.nota(i).tecla)
                vistas++
            }
            t += cuadro
        }
        assertTrue(vistas > 0)
    }

    @Test
    fun laVelocidadSubeConElTempoYNoSalta() {
        assertTrue(NotasPredichas.duracionParaBpm(70.0) > NotasPredichas.duracionParaBpm(120.0))
        assertTrue(NotasPredichas.duracionParaBpm(120.0) > NotasPredichas.duracionParaBpm(180.0))
        assertEquals(1.2, NotasPredichas.duracionParaBpm(40.0), 1e-9)
        assertEquals(0.8, NotasPredichas.duracionParaBpm(220.0), 1e-9)
        val lenta = Escena()
        correr(lenta, 0.0, 20000.0, 60000.0 / 85, 0)
        val rapida = Escena()
        correr(rapida, 0.0, 20000.0, 60000.0 / 140, 0)
        assertTrue("${lenta.notas.duracionDeCaidaS} vs ${rapida.notas.duracionDeCaidaS}", lenta.notas.duracionDeCaidaS > rapida.notas.duracionDeCaidaS + 0.08)
        assertTrue(rapida.notas.factorDeVelocidad > lenta.notas.factorDeVelocidad)

        val e = Escena()
        correr(e, 0.0, 10000.0, 60000.0 / 85, 0)
        var previa = e.notas.duracionDeCaidaS
        var maxSalto = 0.0
        var t = 10000.0
        var proximo = t
        while (t < 24000.0) {
            if (t >= proximo) {
                e.paso(t, 0)
                proximo += 60000.0 / 140
            } else e.paso(t)
            maxSalto = maxOf(maxSalto, abs(e.notas.duracionDeCaidaS - previa))
            previa = e.notas.duracionDeCaidaS
            t += cuadro
        }
        assertTrue("salto $maxSalto", maxSalto < 0.01)
    }

    @Test
    fun unPatronDeCompasSeRepite() {
        val e = Escena()
        val beat = 500.0
        var t = 0.0
        val patron = doubleArrayOf(0.0, 0.5, 1.0, 2.0, 2.5, 3.0)
        val horas = ArrayList<Double>()
        var barra = 0
        while (barra * 4 * beat < 30000.0) {
            for (p in patron) horas.add(barra * 4 * beat + p * beat)
            barra++
        }
        val kick = ArrayList<Double>()
        for (b in 0 until 60) kick.add(b * beat)
        var i = 0
        var j = 0
        while (t < 30000.0) {
            val a = i < horas.size && t >= horas[i]
            val b = j < kick.size && t >= kick[j]
            if (a) i++
            if (b) j++
            if (a) e.paso(t, 0) else if (b) e.paso(t, 1) else e.paso(t)
            t += cuadro
        }
        assertTrue("emitidas ${e.notas.emitidas}", e.notas.emitidas >= 20)
        assertTrue("confirmadas ${e.notas.confirmadas} falladas ${e.notas.falladas}", e.notas.confirmadas >= 0.9 * (e.notas.confirmadas + e.notas.falladas))
    }

    @Test
    fun reiniciarLimpiaTodo() {
        val e = Escena()
        correr(e, 0.0, 12000.0, 500.0, 0)
        e.notas.reiniciar()
        assertEquals(0, e.notas.emitidas)
        assertEquals(0.0, e.notas.bpm, 0.0)
        assertEquals(0, e.notas.cantidadVisible)
    }

    private fun m(c: CancionSintetica) = MedidorDeNotasPredichas.medir(c)

    private fun sufijo(c: CancionSintetica) = CancionSintetica(c.nombre + "_bajo", c.audio, c.golpes, c.sostenidos)

    @Test
    fun lasCancionesConRitmoFirmeAciertan() {
        val pisos = listOf(
            Triple(CorpusSintetico.a(), 0.9, 0.85),
            Triple(CorpusSintetico.c(), 0.9, 0.85),
            Triple(CorpusSintetico.k(), 0.9, 0.9),
            Triple(sufijo(CorpusSintetico.a(true)), 0.9, 0.9),
            Triple(sufijo(CorpusSintetico.k(true)), 0.9, 0.9),
            Triple(CorpusSintetico.j(), 0.9, 0.4),
            Triple(CorpusSintetico.i(), 0.9, 0.9),
        )
        for ((c, prec, rec) in pisos) {
            val r = m(c)
            assertTrue("${c.nombre}: precision ${r.precisionDetectada}", r.precisionDetectada >= prec)
            assertTrue("${c.nombre}: recall ${r.recall}", r.recall >= rec)
            assertTrue("${c.nombre}: bpm ${r.bpmFinal} vs ${r.bpmVerdad}", r.errorDeBpm < 3.0)
        }
        for (c in listOf(CorpusSintetico.a(), CorpusSintetico.c())) {
            val r = m(c)
            assertTrue("${c.nombre}: bpm crudo ${r.bpmFinal} vs ${r.bpmVerdad}", r.errorCrudoDeBpm < 3.0)
        }
    }

    @Test
    fun lasCancionesRealistasDanNotasSuficientesYCertas() {
        for (paso in intArrayOf(1, 2)) {
            for (c in CorpusSintetico.realistas(false)) {
                val r = MedidorDeNotasPredichas.medir(c, null, paso)
                assertTrue("${c.nombre} paso $paso: ${r.notasPorMinuto} notas por minuto", r.notasPorMinuto >= 40.0)
                assertTrue("${c.nombre} paso $paso: precDet ${r.precisionDetectada}", r.precisionDetectada >= 0.8)
                assertTrue("${c.nombre} paso $paso: precReal ${r.precisionReal}", r.precisionReal >= 0.75)
            }
            for (c in CorpusSintetico.realistas(true)) {
                val r = MedidorDeNotasPredichas.medir(c, null, paso)
                assertTrue("${c.nombre}_bajo paso $paso: ${r.notasPorMinuto} notas por minuto", r.notasPorMinuto >= 30.0)
                assertTrue("${c.nombre}_bajo paso $paso: precDet ${r.precisionDetectada}", r.precisionDetectada >= 0.78)
            }
        }
    }

    @Test
    fun aTreintaCuadrosLasFirmesSiguenAcertando() {
        val pisos = listOf(
            Pair(CorpusSintetico.a(), 0.8), Pair(CorpusSintetico.c(), 0.9),
            Pair(CorpusSintetico.k(), 0.9), Pair(CorpusSintetico.i(), 0.9),
        )
        for ((c, prec) in pisos) {
            val r = MedidorDeNotasPredichas.medir(c, null, 2)
            assertTrue("${c.nombre}: precDet ${r.precisionDetectada}", r.precisionDetectada >= prec)
            assertTrue("${c.nombre}: ${r.notasPorMinuto} notas por minuto", r.notasPorMinuto >= 40.0)
        }
        for (c in CorpusSintetico.ruidos()) assertEquals(c.nombre, 0, MedidorDeNotasPredichas.medir(c, null, 2).emitidas)
    }

    @Test
    fun lasCancionesSinRitmoEmitenPoco() {
        for (c in listOf(CorpusSintetico.e(), CorpusSintetico.f(), CorpusSintetico.e(true), CorpusSintetico.f(true))) {
            val r = m(c)
            assertTrue("${c.nombre}: ${r.notasPorMinuto} notas por minuto", r.notasPorMinuto <= 90.0)
        }
    }

    @Test
    fun laDuracionSiempreEstaEnRango() {
        for (c in listOf(CorpusSintetico.a(), CorpusSintetico.b(), CorpusSintetico.j(), CorpusSintetico.k())) {
            val r = m(c)
            assertTrue("${c.nombre}: ${r.duracionMin}", r.duracionMin >= NotasPredichas.DURACION_MINIMA_S - 1e-9)
            assertTrue("${c.nombre}: ${r.duracionMax}", r.duracionMax <= NotasPredichas.DURACION_MAXIMA_S + 1e-9)
        }
    }
}
