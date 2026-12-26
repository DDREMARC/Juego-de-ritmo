package com.dremarc.juegoderitmo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MedicionDeDeteccionTest {
    private fun detector(): (IntArray, Double) -> BooleanArray {
        val d = DetectorDeGolpes(CorpusSintetico.TASA)
        return { m, h ->
            d.procesar(m, h)
            d.golpeDeBanda
        }
    }

    private fun renombrar(c: CancionSintetica, sufijo: String) =
        CancionSintetica(c.nombre + sufijo, c.audio, c.golpes, c.sostenidos)

    private fun ceros() =
        CancionSintetica("g_silencio_cero", DoubleArray(CorpusSintetico.TASA * CorpusSintetico.SEGUNDOS), emptyList(), emptyList())

    private fun todo(): List<Resultado> {
        val r = ArrayList<Resultado>()
        for (c in CorpusSintetico.todas(false)) r.add(evaluar(c, detector()))
        for (c in CorpusSintetico.todas(true)) r.add(evaluar(renombrar(c, "_bajo"), detector()))
        for (c in CorpusSintetico.graves(false)) r.add(evaluar(c, detector()))
        for (c in CorpusSintetico.graves(true)) r.add(evaluar(renombrar(c, "_bajo"), detector()))
        for (c in CorpusSintetico.ruidos()) r.add(evaluar(c, detector()))
        r.add(evaluar(ceros(), detector()))
        return r
    }

    private fun porNombre(r: List<Resultado>, nombre: String) = r.first { it.nombre == nombre }

    @Test
    fun medirYGuardar() {
        val ini = System.nanoTime()
        val resultados = todo()
        val costo = costoPorLecturaMicros(detector())
        val texto = tablaComoTexto(resultados) +
            String.format(java.util.Locale.US, "costo por lectura: media %.1f us, p99 %.1f us\n", costo.mediaMicros, costo.p99Micros)
        println(texto)
        assertTrue((System.nanoTime() - ini) / 1e9 < 90.0)
        assertTrue("media ${costo.mediaMicros} us", costo.mediaMicros < 150.0)
    }

    @Test
    fun elSilencioNoDaGolpes() {
        assertEquals(0, evaluar(ceros(), detector()).falsas)
        assertTrue(evaluar(CorpusSintetico.silencioConDither(), detector()).falsas <= 2)
    }

    @Test
    fun elRuidoParejoDaPocasFalsas() {
        for (c in listOf(CorpusSintetico.ruidoBlanco(), CorpusSintetico.ruidoRosa())) {
            val r = evaluar(c, detector())
            assertTrue("${c.nombre}: ${r.falsasPorMinutoTotal} falsas por minuto", r.falsasPorMinutoTotal <= 30.0)
        }
    }

    @Test
    fun laMusicaFuerteSeEncuentra() {
        val minimos = mapOf(
            "a_electronica124" to 0.85, "b_lenta808_70" to 0.85, "c_rock110" to 0.8,
            "d_guitarra90" to 0.75, "e_piano60" to 0.8, "f_voz_pads" to 0.85,
        )
        for (c in CorpusSintetico.todas(false)) {
            val r = evaluar(c, detector())
            val acierto = r.halladas.toDouble() / r.verdad
            assertTrue("${c.nombre}: acierto $acierto", acierto >= minimos[c.nombre]!!)
        }
    }

    @Test
    fun laMusicaBajitaNoPierdeMuchoRespectoALaFuerte() {
        val fuertes = CorpusSintetico.todas(false)
        val bajitas = CorpusSintetico.todas(true)
        val minimos = mapOf("a_electronica124" to 0.8, "b_lenta808_70" to 0.8, "c_rock110" to 0.4, "d_guitarra90" to 0.35)
        for (i in fuertes.indices) {
            val minimo = minimos[fuertes[i].nombre] ?: continue
            val fuerte = evaluar(fuertes[i], detector())
            val bajita = evaluar(bajitas[i], detector())
            assertTrue(
                "${fuertes[i].nombre}: bajita ${bajita.halladas} fuerte ${fuerte.halladas}",
                bajita.halladas >= minimo * fuerte.halladas,
            )
        }
    }

    @Test
    fun laMusicaBajitaNoInventaGolpes() {
        for (c in CorpusSintetico.todas(true)) {
            val r = evaluar(c, detector())
            val limite = if (c.nombre.startsWith("d_")) 200.0 else 80.0
            assertTrue("${c.nombre}: ${r.falsasPorMinutoTotal} falsas por minuto", r.falsasPorMinutoTotal <= limite)
        }
    }

    @Test
    fun noInventaGolpesEnLasTeclasSinVerdadEnPiano() {
        val r = evaluar(CorpusSintetico.e(false), detector())
        assertTrue("graves ${r.teclas[0].falsas} agudos ${r.teclas[2].falsas}", r.teclas[0].falsas + r.teclas[2].falsas <= 30)
    }

    @Test
    fun elBajoFuerteDespuesDeUnBomboNoSePierde() {
        val minimos = mapOf("h_bombo_y_nota" to 0.85, "i_sub_sostenido" to 0.9, "j_bombo_con_click" to 0.9, "k_bajo_denso" to 0.95)
        for (c in CorpusSintetico.graves(false)) {
            val g = evaluar(c, detector()).teclas[0]
            val acierto = g.halladas.toDouble() / g.verdad
            assertTrue("${c.nombre}: acierto de graves $acierto", acierto >= minimos[c.nombre]!!)
            assertTrue("${c.nombre}: ${g.falsas} falsas de graves", g.falsas <= 6)
        }
    }

    @Test
    fun elBajoSilenciosoNoEmpeora() {
        val minimos = mapOf("h_bombo_y_nota" to 0.55, "i_sub_sostenido" to 0.35, "j_bombo_con_click" to 0.45, "k_bajo_denso" to 0.85)
        for (c in CorpusSintetico.graves(true)) {
            val g = evaluar(c, detector()).teclas[0]
            val acierto = g.halladas.toDouble() / g.verdad
            assertTrue("${c.nombre}: acierto de graves $acierto", acierto >= minimos[c.nombre]!!)
            assertTrue("${c.nombre}: ${g.falsas} falsas de graves", g.falsas <= 6)
        }
    }

    @Test
    fun elBajoNuevoNoInventaGolpesEnGuitarraPianoYVoz() {
        val limites = mapOf("d_guitarra90" to 100, "e_piano60" to 25, "f_voz_pads" to 45)
        for (c in CorpusSintetico.todas(false)) {
            val limite = limites[c.nombre] ?: continue
            val r = evaluar(c, detector())
            assertTrue("${c.nombre}: ${r.falsas} falsas", r.falsas <= limite)
        }
    }
}
