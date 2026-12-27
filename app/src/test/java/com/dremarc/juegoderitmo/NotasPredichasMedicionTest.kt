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
    fun medirYMostrar() {
        val r = ArrayList<MedidaDeNotas>()
        for (paso in intArrayOf(1, 2)) {
            for (c in CorpusSintetico.todas(false) + CorpusSintetico.graves(false) + CorpusSintetico.realistas(false)) r.add(MedidorDeNotasPredichas.medir(c, null, paso))
            for (c in CorpusSintetico.todas(true) + CorpusSintetico.graves(true) + CorpusSintetico.realistas(true)) r.add(MedidorDeNotasPredichas.medir(renombrar(c, "_bajo"), null, paso))
            for (c in CorpusSintetico.ruidos()) r.add(MedidorDeNotasPredichas.medir(c, null, paso))
        }
        println(MedidorDeNotasPredichas.tabla(r))
        val (media, p99) = costoDelPredictor()
        println(String.format(java.util.Locale.US, "costo de NotasPredichas por lectura: media %.2f us, p99 %.2f us", media, p99))
        assertTrue("media $media us", media < 30.0)
        assertTrue("p99 $p99 us", p99 < 400.0)
    }
}
