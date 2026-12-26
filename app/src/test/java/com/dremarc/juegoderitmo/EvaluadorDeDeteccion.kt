package com.dremarc.juegoderitmo

import java.util.Locale

data class ResultadoTecla(val verdad: Int, val halladas: Int, val perdidas: Int, val falsas: Int)

data class Resultado(val nombre: String, val duracionMs: Double, val teclas: List<ResultadoTecla>) {
    val verdad: Int get() = teclas.sumOf { it.verdad }
    val halladas: Int get() = teclas.sumOf { it.halladas }
    val perdidas: Int get() = teclas.sumOf { it.perdidas }
    val falsas: Int get() = teclas.sumOf { it.falsas }
    val minutos: Double get() = duracionMs / 60000.0
    fun falsasPorMinuto(tecla: Int) = teclas[tecla].falsas / minutos
    fun perdidasPorMinuto(tecla: Int) = teclas[tecla].perdidas / minutos
    val falsasPorMinutoTotal: Double get() = falsas / minutos
    val perdidasPorMinutoTotal: Double get() = perdidas / minutos
}

data class CostoPorLectura(val mediaMicros: Double, val p99Micros: Double)

object EvaluadorDeDeteccion {
    const val LECTURA = 1024
    const val CUADRO_MS = 1000.0 / 60.0
    const val ANTES_MS = 60.0
    const val DESPUES_MS = 120.0
    const val FALSA_ANTES_MS = 80.0
    const val FALSA_DESPUES_MS = 140.0
    val NOMBRES_TECLA = arrayOf("graves", "medios", "agudos")

    fun lecturas(cancion: CancionSintetica): Pair<DoubleArray, Array<IntArray>> {
        val porMs = CorpusSintetico.TASA / 1000.0
        val horas = ArrayList<Double>()
        var t = LECTURA / porMs
        val fin = cancion.duracionMs
        while (t <= fin) {
            horas.add(t)
            t += CUADRO_MS
        }
        val h = DoubleArray(horas.size) { horas[it] }
        val l = Array(h.size) { k ->
            val fin2 = Math.round(h[k] * porMs).toInt().coerceAtMost(cancion.audio.size)
            val ini = fin2 - LECTURA
            IntArray(LECTURA) { i ->
                val v = Math.round(cancion.audio[ini + i] * 127.0).toInt()
                if (v < -128) -128 else if (v > 127) 127 else v
            }
        }
        return Pair(h, l)
    }

    fun evaluar(cancion: CancionSintetica, detector: (IntArray, Double) -> BooleanArray): Resultado {
        val (horas, ls) = lecturas(cancion)
        val detecciones = Array(3) { ArrayList<Double>() }
        for (k in horas.indices) {
            val r = detector(ls[k], horas[k])
            for (c in 0 until 3) if (c < r.size && r[c]) detecciones[c].add(horas[k])
        }
        val teclas = (0 until 3).map { c ->
            val verdad = cancion.golpes.filter { it.tecla == c }.map { it.tMs }.sorted()
            val det = detecciones[c]
            val usada = BooleanArray(det.size)
            var halladas = 0
            for (t in verdad) {
                for (i in det.indices) {
                    if (usada[i]) continue
                    val d = det[i] - t
                    if (d > DESPUES_MS) break
                    if (d >= -ANTES_MS) {
                        usada[i] = true
                        halladas++
                        break
                    }
                }
            }
            var falsas = 0
            for (d in det) {
                var cerca = false
                for (t in verdad) {
                    val x = d - t
                    if (x >= -FALSA_ANTES_MS && x <= FALSA_DESPUES_MS) {
                        cerca = true
                        break
                    }
                }
                if (!cerca) falsas++
            }
            ResultadoTecla(verdad.size, halladas, verdad.size - halladas, falsas)
        }
        return Resultado(cancion.nombre, cancion.duracionMs, teclas)
    }

    fun costoPorLecturaMicros(detector: (IntArray, Double) -> BooleanArray): CostoPorLectura {
        val (horas, ls) = lecturas(CorpusSintetico.a())
        val calentamiento = 300
        val tiempos = DoubleArray(horas.size - calentamiento)
        for (k in horas.indices) {
            val t0 = System.nanoTime()
            detector(ls[k], horas[k])
            val dt = System.nanoTime() - t0
            if (k >= calentamiento) tiempos[k - calentamiento] = dt / 1000.0
        }
        tiempos.sort()
        return CostoPorLectura(tiempos.average(), tiempos[((tiempos.size - 1) * 0.99).toInt()])
    }

    fun tablaComoTexto(resultados: List<Resultado>): String {
        val sb = StringBuilder()
        val f = { s: String, a: Array<Any> -> String.format(Locale.US, s, *a) }
        sb.append(f("%-26s %-7s %6s %6s %6s %6s %8s %8s\n", arrayOf("cancion", "tecla", "verdad", "hallad", "perdid", "falsas", "falsa/mi", "acierto")))
        for (r in resultados) {
            for (c in 0 until 3) {
                val t = r.teclas[c]
                val ac = if (t.verdad > 0) 100.0 * t.halladas / t.verdad else Double.NaN
                sb.append(f("%-26s %-7s %6d %6d %6d %6d %8.1f %7.0f%%\n", arrayOf(r.nombre, NOMBRES_TECLA[c], t.verdad, t.halladas, t.perdidas, t.falsas, r.falsasPorMinuto(c), ac)))
            }
            val ac = if (r.verdad > 0) 100.0 * r.halladas / r.verdad else Double.NaN
            sb.append(f("%-26s %-7s %6d %6d %6d %6d %8.1f %7.0f%%\n", arrayOf(r.nombre, "TOTAL", r.verdad, r.halladas, r.perdidas, r.falsas, r.falsasPorMinutoTotal, ac)))
        }
        return sb.toString()
    }
}

fun evaluar(cancion: CancionSintetica, detector: (IntArray, Double) -> BooleanArray): Resultado =
    EvaluadorDeDeteccion.evaluar(cancion, detector)

fun tablaComoTexto(resultados: List<Resultado>): String = EvaluadorDeDeteccion.tablaComoTexto(resultados)

fun costoPorLecturaMicros(detector: (IntArray, Double) -> BooleanArray): CostoPorLectura =
    EvaluadorDeDeteccion.costoPorLecturaMicros(detector)
