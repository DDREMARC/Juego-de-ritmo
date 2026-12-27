package com.dremarc.juegoderitmo

import org.junit.Assert.assertTrue
import org.junit.Test

class NotasPredichasMedicionTest {
    private fun renombrar(c: CancionSintetica, sufijo: String) =
        CancionSintetica(c.nombre + sufijo, c.audio, c.golpes, c.sostenidos)

    private fun costoDelPredictor(): Pair<Double, Double> {
        val cancion = CorpusSintetico.a()
        val (horas, ls) = EvaluadorDeDeteccion.lecturas(cancion)
        val det = DetectorDeGolpes(CorpusSintetico.TASA)
        val lider = LiderDeBanda()
        val golpes = Array(horas.size) { BooleanArray(3) }
        val niveles = Array(horas.size) { FloatArray(3) }
        val lideres = IntArray(horas.size)
        for (k in horas.indices) {
            det.procesar(ls[k], horas[k])
            lider.avanzar(0.0167f, det.golpeDeBanda, det.niveles, true)
            for (c in 0 until 3) {
                golpes[k][c] = det.golpeDeBanda[c]
                niveles[k][c] = det.niveles[c]
            }
            lideres[k] = lider.banda
        }
        val notas = NotasPredichas()
        val tiempos = DoubleArray(horas.size * 3)
        var n = 0
        for (vuelta in 0 until 3) {
            notas.reiniciar()
            for (k in horas.indices) {
                val t0 = System.nanoTime()
                notas.avanzar(horas[k], golpes[k], niveles[k], lideres[k])
                val dt = System.nanoTime() - t0
                if (vuelta > 0) tiempos[n++] = dt / 1000.0
            }
        }
        val t = tiempos.copyOf(n)
        t.sort()
        return Pair(t.average(), t[((t.size - 1) * 0.99).toInt()])
    }

    @Test
    fun lasCancionesRitmicasCoincidenMuchoMasQueElDesplazamiento() {
        for (c in listOf(CorpusSintetico.a(), CorpusSintetico.h())) {
            val m = MedidorDeNotasPredichas.medir(c)
            assertTrue("${c.nombre} notas ${m.emitidas}", m.emitidas >= 20)
            assertTrue("${c.nombre} oido ${m.porcentajeConElOido} desplazado ${m.porcentajeDesplazado}", m.porcentajeConElOido >= m.porcentajeDesplazado + 15.0)
            assertTrue("${c.nombre} precDet ${m.precisionDetectada}", m.precisionDetectada >= 0.85)
        }
    }

    @Test
    fun lasCancionesDensasEIrregularesNoEmitenMasQueElAzar() {
        val filas = ArrayList<MedidaDeNotas>()
        for (c in CorpusSintetico.densas(false)) {
            val m = MedidorDeNotasPredichas.medir(c)
            filas.add(m)
            val tope = when (c.nombre) {
                "q_hats125_bombo_sincopado" -> 40.0
                "s_rejilla_azar" -> 60.0
                else -> 10.0
            }
            assertTrue("${c.nombre} notas por minuto ${m.notasPorMinuto}", m.notasPorMinuto <= tope)
            if (m.emitidas >= 10) assertTrue("${c.nombre} oido ${m.porcentajeConElOido} desplazado ${m.porcentajeDesplazado}", m.porcentajeConElOido < m.porcentajeDesplazado + 15.0)
        }
        println(MedidorDeNotasPredichas.tabla(filas))
    }

    @Test
    fun lasCancionesConGolpesRalosPorTeclaEmitenNotasConAciertoPorEncimaDelDesplazamiento() {
        val minimos = mapOf("t_rala_100" to 20, "v_rala_132" to 40, "u_rala_80" to 8)
        for (c in listOf(CorpusSintetico.t(), CorpusSintetico.u(), CorpusSintetico.v())) {
            val m = MedidorDeNotasPredichas.medir(c)
            println("RALA ${c.nombre} notas ${m.emitidas} precDet ${m.precisionDetectada} oido ${m.porcentajeConElOido} desplazado ${m.porcentajeDesplazado}")
            assertTrue("${c.nombre} notas ${m.emitidas}", m.emitidas >= minimos.getValue(c.nombre))
            assertTrue("${c.nombre} precDet ${m.precisionDetectada}", m.precisionDetectada >= 0.65)
            assertTrue("${c.nombre} oido ${m.porcentajeConElOido} desplazado ${m.porcentajeDesplazado}", m.porcentajeConElOido >= m.porcentajeDesplazado + 10.0)
        }
    }

    @Test
    fun medirYMostrar() {
        val r = ArrayList<MedidaDeNotas>()
        for (paso in intArrayOf(1, 2)) {
            for (grupo in listOf({ CorpusSintetico.todas(false) }, { CorpusSintetico.graves(false) }, { CorpusSintetico.realistas(false) }, { CorpusSintetico.ralas(false) }, { CorpusSintetico.densas(false) })) {
                for (c in grupo()) r.add(MedidorDeNotasPredichas.medir(c, null, paso))
            }
            for (grupo in listOf({ CorpusSintetico.todas(true) }, { CorpusSintetico.graves(true) }, { CorpusSintetico.realistas(true) }, { CorpusSintetico.ralas(true) })) {
                for (c in grupo()) r.add(MedidorDeNotasPredichas.medir(renombrar(c, "_bajo"), null, paso))
            }
            for (c in CorpusSintetico.ruidos()) r.add(MedidorDeNotasPredichas.medir(c, null, paso))
        }
        println(MedidorDeNotasPredichas.tabla(r))
        val (media, p99) = costoDelPredictor()
        println(String.format(java.util.Locale.US, "costo de NotasPredichas por lectura: media %.2f us, p99 %.2f us", media, p99))
        assertTrue("media $media us", media < 30.0)
        assertTrue("p99 $p99 us", p99 < 400.0)
    }
}
