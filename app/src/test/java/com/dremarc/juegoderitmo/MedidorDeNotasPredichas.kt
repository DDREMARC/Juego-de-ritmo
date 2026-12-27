package com.dremarc.juegoderitmo

import java.util.Locale

class RegistroDeNota(val tecla: Int, val apareceMs: Double, val predichoMs: Double, val realMs: Double, val estado: Int)

class MedidaDeNotas(
    val nombre: String,
    val cadenciaMs: Double,
    val duracionMs: Double,
    val bpmVerdad: Double,
    val bpmFinal: Double,
    val emitidas: Int,
    val confirmadas: Int,
    val falladas: Int,
    val coincidenConLoReal: Int,
    val verdadDeLider: Int,
    val cubiertas: Int,
    val duracionMedia: Double,
    val duracionMin: Double,
    val duracionMax: Double,
    val coincidenConElOido: Int = 0,
    val coincidenDesplazadas: Int = 0,
) {
    val porcentajeConElOido: Double get() = if (emitidas > 0) 100.0 * coincidenConElOido / emitidas else Double.NaN
    val porcentajeDesplazado: Double get() = if (emitidas > 0) 100.0 * coincidenDesplazadas / emitidas else Double.NaN
    val minutos: Double get() = duracionMs / 60000.0
    val notasPorMinuto: Double get() = emitidas / minutos
    val precisionDetectada: Double get() = if (confirmadas + falladas > 0) confirmadas.toDouble() / (confirmadas + falladas) else Double.NaN
    val precisionReal: Double get() = if (emitidas > 0) coincidenConLoReal.toDouble() / emitidas else Double.NaN
    val recall: Double get() = if (verdadDeLider > 0) cubiertas.toDouble() / verdadDeLider else Double.NaN
    val errorCrudoDeBpm: Double get() = if (bpmVerdad > 0.0 && bpmFinal > 0.0) kotlin.math.abs(bpmFinal - bpmVerdad) / bpmVerdad * 100.0 else Double.NaN
    val errorDeBpm: Double
        get() {
            if (bpmVerdad <= 0.0 || bpmFinal <= 0.0) return Double.NaN
            var m = Double.MAX_VALUE
            for (f in doubleArrayOf(0.5, 1.0, 2.0)) m = minOf(m, kotlin.math.abs(bpmFinal * f - bpmVerdad) / bpmVerdad)
            return m * 100.0
        }
}

object MedidorDeNotasPredichas {
    val BPM_VERDAD = mapOf(
        "a_electronica124" to 124.0, "b_lenta808_70" to 70.0, "c_rock110" to 110.0, "d_guitarra90" to 90.0,
        "e_piano60" to 60.0, "f_voz_pads" to 0.0, "h_bombo_y_nota" to 120.0, "i_sub_sostenido" to 100.0,
        "j_bombo_con_click" to 140.0, "k_bajo_denso" to 150.0,
        "t_rala_100" to 100.0, "u_rala_80" to 80.0, "v_rala_132" to 132.0, "w_rala_hats_90" to 90.0,
    )

    const val DESPLAZAMIENTO_A_MS = 370.0
    const val DESPLAZAMIENTO_B_MS = 830.0

    fun cercaDeUnGolpe(horas: List<Double>, t: Double, margenMs: Double = 100.0): Boolean {
        var lo = 0
        var hi = horas.size
        while (lo < hi) {
            val m = (lo + hi) ushr 1
            if (horas[m] < t) lo = m + 1 else hi = m
        }
        if (lo < horas.size && kotlin.math.abs(horas[lo] - t) <= margenMs) return true
        return lo > 0 && kotlin.math.abs(horas[lo - 1] - t) <= margenMs
    }

    fun medir(cancion: CancionSintetica, detalle: ArrayList<RegistroDeNota>? = null, paso: Int = 1): MedidaDeNotas {
        val (horasTodas, lsTodas) = EvaluadorDeDeteccion.lecturas(cancion)
        val horas = DoubleArray((horasTodas.size + paso - 1) / paso) { horasTodas[it * paso] }
        val ls = Array(horas.size) { lsTodas[it * paso] }
        val det = DetectorDeGolpes(CorpusSintetico.TASA)
        val lider = LiderDeBanda()
        val notas = NotasPredichas()
        val registros = detalle ?: ArrayList()
        notas.alResolver = { n -> registros.add(RegistroDeNota(n.tecla, n.apareceMs, n.predichoMs, n.realMs, n.estado)) }
        val liderPorLectura = IntArray(horas.size)
        val oidos = Array(3) { ArrayList<Double>() }
        val bpms = ArrayList<Double>()
        var sumaDur = 0.0
        var minDur = Double.MAX_VALUE
        var maxDur = 0.0
        var previa = 0.0
        for (k in horas.indices) {
            det.procesar(ls[k], horas[k])
            val seg = if (k == 0) 0f else ((horas[k] - previa) / 1000.0).toFloat()
            previa = horas[k]
            lider.avanzar(seg, det.golpeDeBanda, det.niveles, true)
            for (c in 0 until 3) if (det.golpeDeBanda[c]) oidos[c].add(horas[k])
            notas.avanzar(horas[k], det.golpeDeBanda, det.niveles, lider.banda)
            liderPorLectura[k] = lider.banda
            if (horas[k] > 10000.0 && notas.bpm > 0.0) bpms.add(notas.bpm)
            sumaDur += notas.duracionDeCaidaS
            minDur = minOf(minDur, notas.duracionDeCaidaS)
            maxDur = maxOf(maxDur, notas.duracionDeCaidaS)
        }
        val cerradas = registros.filter { it.estado != NotaPredicha.PENDIENTE }
        val confirmadas = cerradas.count { it.estado == NotaPredicha.CONFIRMADA }
        val falladas = cerradas.count { it.estado == NotaPredicha.FALLIDA }
        var coinciden = 0
        for (r in cerradas) {
            val ok = cancion.golpes.any { it.tecla == r.tecla && r.predichoMs - it.tMs >= -EvaluadorDeDeteccion.ANTES_MS && r.predichoMs - it.tMs <= EvaluadorDeDeteccion.DESPUES_MS }
            if (ok) coinciden++
        }
        var conOido = 0
        var desplazadas = 0
        for (r in cerradas) {
            if (cercaDeUnGolpe(oidos[r.tecla], r.predichoMs)) conOido++
            if (cercaDeUnGolpe(oidos[r.tecla], r.predichoMs + DESPLAZAMIENTO_A_MS) || cercaDeUnGolpe(oidos[r.tecla], r.predichoMs + DESPLAZAMIENTO_B_MS)) desplazadas++
        }
        var verdadLider = 0
        var cubiertas = 0
        for (g in cancion.golpes) {
            if (g.tMs < 6000.0) continue
            var idx = horas.indexOfFirst { it >= g.tMs }
            if (idx < 0) idx = horas.size - 1
            if (liderPorLectura[idx] != g.tecla) continue
            verdadLider++
            val ok = registros.any {
                it.estado == NotaPredicha.CONFIRMADA && it.tecla == g.tecla &&
                    it.realMs - g.tMs >= -EvaluadorDeDeteccion.ANTES_MS && it.realMs - g.tMs <= EvaluadorDeDeteccion.DESPUES_MS
            }
            if (ok) cubiertas++
        }
        bpms.sort()
        val bpmFinal = if (bpms.isEmpty()) 0.0 else bpms[bpms.size / 2]
        return MedidaDeNotas(
            cancion.nombre, EvaluadorDeDeteccion.CUADRO_MS * paso, cancion.duracionMs, BPM_VERDAD[cancion.nombre.removeSuffix("_bajo")] ?: 0.0, bpmFinal,
            cerradas.size, confirmadas, falladas, coinciden, verdadLider, cubiertas,
            sumaDur / horas.size, minDur, maxDur, conOido, desplazadas,
        )
    }

    fun tabla(ms: List<MedidaDeNotas>): String {
        val sb = StringBuilder()
        sb.append(String.format(Locale.US, "%-26s %5s %6s %6s %7s %7s %6s %7s %7s %7s %6s %6s %6s %6s %6s\n",
            "cancion", "cad", "bpmV", "bpmE", "errCrudo", "errOct%", "notas", "nota/mi", "precDet", "precRea", "recall", "falla", "durS", "oido%", "despl%"))
        for (m in ms) {
            sb.append(String.format(Locale.US, "%-26s %5.1f %6.0f %6.1f %7.1f %7.1f %6d %7.1f %6.0f%% %6.0f%% %5.0f%% %6d %6.2f %5.0f%% %5.0f%%\n",
                m.nombre, m.cadenciaMs, m.bpmVerdad, m.bpmFinal, m.errorCrudoDeBpm, m.errorDeBpm, m.emitidas, m.notasPorMinuto,
                m.precisionDetectada * 100, m.precisionReal * 100, m.recall * 100, m.falladas, m.duracionMedia, m.porcentajeConElOido, m.porcentajeDesplazado))
        }
        return sb.toString()
    }
}
