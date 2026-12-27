package com.dremarc.juegoderitmo

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

data class GolpeReal(val tMs: Double, val tecla: Int)

data class Sostenido(val tecla: Int, val desdeMs: Double, val hastaMs: Double)

class CancionSintetica(
    val nombre: String,
    val audio: DoubleArray,
    val golpes: List<GolpeReal>,
    val sostenidos: List<Sostenido>,
) {
    val duracionMs: Double get() = audio.size * 1000.0 / CorpusSintetico.TASA
}

private class AzarDeCorpus(private var s: Long) {
    fun sig(): Double {
        s = s * 6364136223846793005L + 1442695040888963407L
        return (s ushr 11).toDouble() / (1L shl 53).toDouble() * 2.0 - 1.0
    }

    fun uni(): Double = (sig() + 1.0) / 2.0
}

private class Filtro(tipo: Int, f: Double, q: Double) {
    private val b0: Double
    private val b1: Double
    private val b2: Double
    private val a1: Double
    private val a2: Double
    private var x1 = 0.0
    private var x2 = 0.0
    private var y1 = 0.0
    private var y2 = 0.0

    init {
        val w = 2 * PI * f / CorpusSintetico.TASA
        val c = cos(w)
        val alfa = sin(w) / (2 * q)
        val a0 = 1 + alfa
        when (tipo) {
            0 -> { b0 = (1 - c) / 2 / a0; b1 = (1 - c) / a0; b2 = b0 }
            1 -> { b0 = (1 + c) / 2 / a0; b1 = -(1 + c) / a0; b2 = b0 }
            else -> { b0 = alfa / a0; b1 = 0.0; b2 = -alfa / a0 }
        }
        a1 = -2 * c / a0
        a2 = (1 - alfa) / a0
    }

    fun p(x: Double): Double {
        val y = b0 * x + b1 * x1 + b2 * x2 - a1 * y1 - a2 * y2
        x2 = x1; x1 = x; y2 = y1; y1 = y
        return y
    }

    companion object {
        fun bajo(f: Double, q: Double = 0.707) = Filtro(0, f, q)
        fun alto(f: Double, q: Double = 0.707) = Filtro(1, f, q)
        fun banda(f: Double, q: Double) = Filtro(2, f, q)
    }
}

private class Lienzo(segundos: Int, semilla: Long) {
    val n = CorpusSintetico.TASA * segundos
    val buf = DoubleArray(n)
    val golpes = ArrayList<GolpeReal>()
    val sost = ArrayList<Sostenido>()
    val azar = AzarDeCorpus(semilla)
    val finMs = segundos * 1000.0 - 200.0
    private val fs = CorpusSintetico.TASA.toDouble()

    fun golpe(tMs: Double, tecla: Int) {
        if (tMs < finMs) golpes.add(GolpeReal(tMs, tecla))
    }

    fun sostenido(tecla: Int, desde: Double, hasta: Double) {
        if (desde < finMs) sost.add(Sostenido(tecla, desde, min(hasta, finMs)))
    }

    private fun ini(tMs: Double) = (tMs * fs / 1000.0).toInt()

    fun bombo(tMs: Double, fIni: Double, fFin: Double, caidaTono: Double, tau: Double, amp: Double, chasquido: Double) {
        val s = ini(tMs)
        val largo = (tau * 5 * fs).toInt()
        var fase = 0.0
        for (i in 0 until largo) {
            val j = s + i
            if (j >= n) break
            val t = i / fs
            val f = fFin + (fIni - fFin) * exp(-t / caidaTono)
            fase += 2 * PI * f / fs
            var v = sin(fase) * exp(-t / tau)
            if (t < 0.003) v += chasquido * azar.sig() * exp(-t / 0.001)
            buf[j] += amp * v
        }
    }

    fun ruido(tMs: Double, tau: Double, amp: Double, fAlto: Double, fBajo: Double, q: Double = 0.707) {
        val s = ini(tMs)
        val largo = (tau * 5 * fs).toInt()
        val a = Filtro.alto(fAlto, q)
        val b = if (fBajo > 0) Filtro.bajo(fBajo, q) else null
        for (i in 0 until largo) {
            val j = s + i
            if (j >= n) break
            var v = a.p(azar.sig())
            if (b != null) v = b.p(v)
            buf[j] += amp * v * exp(-i / fs / tau)
        }
    }

    fun tono(
        tMs: Double, durMs: Double, f: Double, amp: Double, armonicos: Int, pendiente: Double,
        atqMs: Double, tau: Double, tauArm: Double,
    ) {
        val s = ini(tMs)
        val largo = (durMs * fs / 1000.0).toInt()
        val atq = max(1.0, atqMs * fs / 1000.0)
        val fade = min(0.06 * fs, largo / 3.0)
        for (h in 1..armonicos) {
            val fh = f * h
            if (fh > 15000) break
            val a = amp / h.toDouble().pow(pendiente)
            val tauH = tau / (1 + tauArm * (h - 1))
            val w = 2 * PI * fh / fs
            for (i in 0 until largo) {
                val j = s + i
                if (j >= n) break
                var env = min(1.0, i / atq) * exp(-i / fs / tauH)
                if (i > largo - fade) env *= (largo - i) / fade
                buf[j] += a * env * sin(w * i)
            }
        }
    }

    fun sierra(tMs: Double, durMs: Double, notas: DoubleArray, amp: Double, ganancia: Double, atqMs: Double, tau: Double) {
        val s = ini(tMs)
        val largo = (durMs * fs / 1000.0).toInt()
        val atq = max(1.0, atqMs * fs / 1000.0)
        val fade = min(0.05 * fs, largo / 3.0)
        val alto = Filtro.alto(100.0)
        val bajo = Filtro.bajo(1500.0)
        val fases = DoubleArray(notas.size)
        for (i in 0 until largo) {
            val j = s + i
            if (j >= n) break
            var v = 0.0
            for (k in notas.indices) {
                fases[k] += notas[k] / fs
                if (fases[k] >= 1.0) fases[k] -= 1.0
                v += 2 * fases[k] - 1
            }
            v = max(-1.0, min(1.0, v / notas.size * ganancia))
            v = bajo.p(alto.p(v))
            var env = min(1.0, i / atq) * exp(-i / fs / tau)
            if (i > largo - fade) env *= (largo - i) / fade
            buf[j] += amp * v * env
        }
    }

    fun pulso(tMs: Double, f: Double, amp: Double, tau: Double, perdida: Double) {
        val s = ini(tMs)
        val largo = max(2, (fs / f).toInt())
        val linea = DoubleArray(largo) { azar.sig() }
        val duracion = (tau * 4 * fs).toInt()
        var p = 0
        for (i in 0 until duracion) {
            val j = s + i
            if (j >= n) break
            val q = (p + 1) % largo
            val v = linea[p]
            linea[p] = perdida * 0.5 * (linea[p] + linea[q])
            p = q
            buf[j] += amp * v
        }
    }

    fun voz(tMs: Double, durMs: Double, f0: Double, amp: Double, formantes: DoubleArray) {
        val s = ini(tMs)
        val largo = (durMs * fs / 1000.0).toInt()
        val fs3 = Array(formantes.size) { Filtro.banda(formantes[it], 8.0) }
        val pesos = doubleArrayOf(1.0, 0.7, 0.4)
        var fase = 0.0
        val atq = 0.02 * fs
        val fade = min(0.06 * fs, largo / 3.0)
        for (i in 0 until largo) {
            val j = s + i
            if (j >= n) break
            val vib = 1 + 0.01 * sin(2 * PI * 5.5 * i / fs)
            fase += f0 * vib / fs
            if (fase >= 1.0) fase -= 1.0
            val x = 2 * fase - 1
            var v = 0.0
            for (k in fs3.indices) v += pesos[k] * fs3[k].p(x)
            var env = min(1.0, i / atq)
            if (i > largo - fade) env *= (largo - i) / fade
            buf[j] += amp * v * env * 2.0
        }
    }

    fun terminar(nombre: String, pico: Double): CancionSintetica {
        var m = 0.0
        for (v in buf) if (abs(v) > m) m = abs(v)
        val k = if (m > 0) pico / m else 1.0
        for (i in buf.indices) buf[i] *= k
        return CancionSintetica(nombre, buf, golpes.sortedBy { it.tMs }, sost.sortedBy { it.desdeMs })
    }
}

object CorpusSintetico {
    const val TASA = 44100
    const val SEGUNDOS = 30
    const val SEGUNDOS_RALAS = 60
    private const val PICO = 0.5
    private val FACTOR_SILENCIOSA = 10.0.pow(-24.0 / 20.0)

    private fun hz(midi: Int) = 440.0 * 2.0.pow((midi - 69) / 12.0)

    private fun finaliza(l: Lienzo, nombre: String, silenciosa: Boolean): CancionSintetica {
        val c = l.terminar(nombre, PICO)
        if (silenciosa) for (i in c.audio.indices) c.audio[i] *= FACTOR_SILENCIOSA
        return c
    }

    fun todas(silenciosa: Boolean): List<CancionSintetica> =
        listOf(a(silenciosa), b(silenciosa), c(silenciosa), d(silenciosa), e(silenciosa), f(silenciosa))

    fun graves(silenciosa: Boolean): List<CancionSintetica> =
        listOf(h(silenciosa), i(silenciosa), j(silenciosa), k(silenciosa))

    fun densas(silenciosa: Boolean): List<CancionSintetica> = listOf(q(silenciosa), r(silenciosa), s(silenciosa))

    fun q(silenciosa: Boolean = false): CancionSintetica {
        val l = Lienzo(SEGUNDOS, 601)
        var t = 0.0
        while (t < SEGUNDOS * 1000.0) {
            if (l.azar.uni() < 0.65) {
                val tt = t + l.azar.sig() * 6.0
                l.ruido(max(tt, 0.0), 0.03, 0.22, 7000.0, 0.0)
                l.golpe(max(tt, 0.0), 2)
            }
            t += 125.0
        }
        val beat = 500.0
        var barra = 0
        while (barra * 4 * beat < SEGUNDOS * 1000.0) {
            for (d in doubleArrayOf(0.0, 1.5, 2.0, 3.5)) {
                val tt = barra * 4 * beat + d * beat + l.azar.sig() * 10.0
                l.bombo(max(tt, 0.0), 120.0, 55.0, 0.028, 0.13, 1.0, 0.4)
                l.golpe(max(tt, 0.0), 0)
            }
            barra++
        }
        return finaliza(l, "q_hats125_bombo_sincopado", silenciosa)
    }

    fun r(silenciosa: Boolean = false): CancionSintetica {
        val l = Lienzo(SEGUNDOS, 602)
        var t = 200.0
        while (t < SEGUNDOS * 1000.0) {
            l.ruido(t, 0.03, 0.22, 7000.0, 0.0)
            l.golpe(t, 2)
            t += 60.0 - Math.log(1 - l.azar.uni()) * 90.0
        }
        t = 300.0
        while (t < SEGUNDOS * 1000.0) {
            l.bombo(t, 120.0, 55.0, 0.028, 0.13, 1.0, 0.4)
            l.golpe(t, 0)
            t += 250.0 - Math.log(1 - l.azar.uni()) * 450.0
        }
        return finaliza(l, "r_azar_denso", silenciosa)
    }

    fun s(silenciosa: Boolean = false): CancionSintetica {
        val l = Lienzo(SEGUNDOS, 603)
        val rejilla = doubleArrayOf(125.0, 250.0, 375.0, 500.0)
        var t = 100.0
        while (t < SEGUNDOS * 1000.0) {
            l.ruido(t, 0.03, 0.22, 7000.0, 0.0)
            l.golpe(t, 2)
            t += rejilla[(l.azar.uni() * rejilla.size).toInt().coerceAtMost(3)]
        }
        t = 100.0
        while (t < SEGUNDOS * 1000.0) {
            l.bombo(t, 120.0, 55.0, 0.028, 0.13, 1.0, 0.4)
            l.golpe(t, 0)
            t += rejilla[(l.azar.uni() * rejilla.size).toInt().coerceAtMost(3)] * 2
        }
        return finaliza(l, "s_rejilla_azar", silenciosa)
    }

    fun ruidos(): List<CancionSintetica> = listOf(ruidoBlanco(), ruidoRosa(), silencioConDither())

    fun a(silenciosa: Boolean = false): CancionSintetica {
        val l = Lienzo(SEGUNDOS, 11)
        val beat = 60000.0 / 124
        val raices = doubleArrayOf(55.0, 55.0, 65.41, 49.0)
        var i = 0
        while (i * beat < SEGUNDOS * 1000.0) {
            val t = i * beat
            l.bombo(t, 110.0, 60.0, 0.03, 0.12, 1.0, 0.5)
            l.golpe(t, 0)
            val off = t + beat / 2
            l.ruido(off, 0.07, 0.35, 7000.0, 0.0)
            l.golpe(off, 2)
            l.tono(off, beat * 0.45, raices[(i / 4) % 4], 0.6, 2, 2.0, 5.0, 0.3, 0.0)
            l.golpe(off, 0)
            if (i % 4 == 1 || i % 4 == 3) {
                l.ruido(t, 0.09, 0.5, 1000.0, 3000.0, 1.0)
                l.tono(t, 150.0, 200.0, 0.3, 1, 1.0, 1.0, 0.05, 0.0)
                l.golpe(t, 2)
            }
            i++
        }
        return finaliza(l, "a_electronica124", silenciosa)
    }

    fun b(silenciosa: Boolean = false): CancionSintetica {
        val l = Lienzo(SEGUNDOS, 22)
        val beat = 60000.0 / 70
        val acordes = arrayOf(
            doubleArrayOf(220.0, 261.63, 329.63), doubleArrayOf(174.61, 220.0, 261.63),
            doubleArrayOf(261.63, 329.63, 392.0), doubleArrayOf(196.0, 246.94, 293.66),
        )
        var barra = 0
        while (barra * 4 * beat < SEGUNDOS * 1000.0) {
            val t0 = barra * 4 * beat
            for (d in doubleArrayOf(0.0, 2.5)) {
                l.bombo(t0 + d * beat, 120.0, 42.0, 0.04, 0.45, 1.0, 0.2)
                l.golpe(t0 + d * beat, 0)
            }
            for (d in doubleArrayOf(1.0, 3.0)) {
                l.ruido(t0 + d * beat, 0.04, 0.25, 7000.0, 0.0)
                l.golpe(t0 + d * beat, 2)
            }
            for (f in acordes[barra % 4]) l.tono(t0, 4 * beat * 1.4, f, 0.18, 4, 1.5, 300.0, 1.4, 0.3)
            l.sostenido(1, t0 + 300.0, t0 + 4 * beat)
            barra++
        }
        return finaliza(l, "b_lenta808_70", silenciosa)
    }

    fun c(silenciosa: Boolean = false): CancionSintetica {
        val l = Lienzo(SEGUNDOS, 33)
        val beat = 60000.0 / 110
        val raices = doubleArrayOf(82.41, 82.41, 110.0, 123.47)
        var barra = 0
        while (barra * 4 * beat < SEGUNDOS * 1000.0) {
            val t0 = barra * 4 * beat
            val r = raices[barra % 4]
            for (d in doubleArrayOf(0.0, 2.0)) {
                l.bombo(t0 + d * beat, 130.0, 55.0, 0.025, 0.1, 1.0, 0.6)
                l.golpe(t0 + d * beat, 0)
            }
            for (d in doubleArrayOf(1.0, 3.0)) {
                val t = t0 + d * beat
                l.ruido(t, 0.12, 0.6, 1500.0, 9000.0, 0.7)
                l.tono(t, 200.0, 200.0, 0.5, 2, 1.0, 1.0, 0.07, 0.0)
                l.golpe(t, 1)
                l.golpe(t, 2)
            }
            var d = 0.0
            while (d < 4.0) {
                if (d != 1.0 && d != 3.0) {
                    l.ruido(t0 + d * beat, 0.03, 0.22, 7000.0, 0.0)
                    l.golpe(t0 + d * beat, 2)
                }
                d += 0.5
            }
            for (db in doubleArrayOf(0.5, 1.0, 2.5, 3.0)) {
                l.tono(t0 + db * beat, beat * 0.4, r, 0.7, 3, 1.0, 5.0, 0.25, 0.5)
                l.golpe(t0 + db * beat, 0)
            }
            val notas = doubleArrayOf(r * 2, r * 3, r * 4)
            val partes = arrayOf(doubleArrayOf(0.0, 2.0), doubleArrayOf(2.0, 1.0), doubleArrayOf(3.5, 0.5))
            for (p in partes) {
                val t = t0 + p[0] * beat
                l.sierra(t, p[1] * beat, notas, 0.5, 6.0, 3.0, 1.0)
                l.golpe(t, 1)
                if (p[1] * beat > 700) l.sostenido(1, t, t + p[1] * beat)
            }
            barra++
        }
        return finaliza(l, "c_rock110", silenciosa)
    }

    fun d(silenciosa: Boolean = false): CancionSintetica {
        val l = Lienzo(SEGUNDOS, 44)
        val corchea = 60000.0 / 90 / 2
        val acordes = arrayOf(
            intArrayOf(40, 47, 52, 55, 59, 64), intArrayOf(48, 55, 60, 64, 67, 72),
            intArrayOf(43, 50, 55, 59, 62, 67), intArrayOf(40, 47, 55, 59, 64, 76),
        )
        val patron = intArrayOf(0, 3, 2, 4, 1, 5, 2, 4)
        var i = 0
        while (i * corchea < SEGUNDOS * 1000.0) {
            val acorde = acordes[(i / 8) % 4]
            val t = i * corchea
            l.pulso(t, hz(acorde[patron[i % 8]]), 0.5, 0.5, 0.997)
            l.golpe(t, 1)
            i++
        }
        return finaliza(l, "d_guitarra90", silenciosa)
    }

    fun e(silenciosa: Boolean = false): CancionSintetica {
        val l = Lienzo(SEGUNDOS, 55)
        val beat = 1000.0
        val acordes = arrayOf(
            intArrayOf(48, 52, 55, 60), intArrayOf(45, 52, 57, 60), intArrayOf(41, 48, 53, 57), intArrayOf(43, 50, 55, 59),
        )
        val escala = intArrayOf(60, 62, 64, 65, 67, 69, 71, 72, 74, 76)
        var i = 0
        while (i * beat < SEGUNDOS * 1000.0) {
            val t = i * beat
            val ac = acordes[(i / 4) % 4]
            for (m in ac) l.tono(t, 1800.0, hz(m), 0.3, 6, 1.2, 4.0, 1.5, 0.6)
            l.golpe(t, 1)
            l.sostenido(1, t, t + 1000.0)
            if (i % 2 == 0 || l.azar.uni() < 0.5) {
                val m = escala[(l.azar.uni() * escala.size).toInt().coerceAtMost(escala.size - 1)]
                l.tono(t + beat / 2, 1400.0, hz(m), 0.35, 6, 1.2, 3.0, 1.0, 0.7)
                l.golpe(t + beat / 2, 1)
            }
            i++
        }
        return finaliza(l, "e_piano60", silenciosa)
    }

    fun f(silenciosa: Boolean = false): CancionSintetica {
        val l = Lienzo(SEGUNDOS, 66)
        val vocales = arrayOf(
            doubleArrayOf(800.0, 1150.0, 2900.0), doubleArrayOf(400.0, 1700.0, 2600.0),
            doubleArrayOf(270.0, 2150.0, 3000.0), doubleArrayOf(450.0, 800.0, 2830.0), doubleArrayOf(325.0, 700.0, 2530.0),
        )
        val acordes = arrayOf(
            doubleArrayOf(220.0, 261.63, 329.63), doubleArrayOf(174.61, 220.0, 261.63),
            doubleArrayOf(261.63, 329.63, 392.0), doubleArrayOf(196.0, 246.94, 293.66),
        )
        var t = 0.0
        var k = 0
        while (t < SEGUNDOS * 1000.0) {
            val dur = 250 + l.azar.uni() * 200
            val f0 = 110 + l.azar.uni() * 110
            val v = vocales[(l.azar.uni() * vocales.size).toInt().coerceAtMost(vocales.size - 1)]
            l.voz(t, dur, f0, 0.5, v)
            l.golpe(t, 1)
            t += dur + 100 + l.azar.uni() * 250
            k++
        }
        var p = 0
        while (p * 4000.0 < SEGUNDOS * 1000.0) {
            val t0 = p * 4000.0
            for (fr in acordes[p % 4]) l.tono(t0, 4600.0, fr, 0.2, 4, 1.5, 500.0, 3.0, 0.3)
            l.sostenido(1, t0 + 500.0, t0 + 4000.0)
            p++
        }
        return finaliza(l, "f_voz_pads", silenciosa)
    }

    fun h(silenciosa: Boolean = false): CancionSintetica {
        val l = Lienzo(SEGUNDOS, 111)
        val beat = 60000.0 / 120
        val raices = doubleArrayOf(41.2, 49.0, 55.0, 43.65)
        var i = 0
        while (i * beat < SEGUNDOS * 1000.0) {
            val t = i * beat
            l.bombo(t, 120.0, 52.0, 0.03, 0.16, 1.0, 0.3)
            l.golpe(t, 0)
            val nota = t + 150.0 + 50.0 * (i % 3)
            l.tono(nota, 220.0, raices[(i / 4) % 4], 0.8, 2, 2.0, 4.0, 0.2, 0.0)
            l.golpe(nota, 0)
            l.ruido(t + beat / 2, 0.05, 0.2, 7000.0, 0.0)
            i++
        }
        return finaliza(l, "h_bombo_y_nota", silenciosa)
    }

    fun i(silenciosa: Boolean = false): CancionSintetica {
        val l = Lienzo(SEGUNDOS, 222)
        val beat = 60000.0 / 100
        var i = 0
        while (i * beat < SEGUNDOS * 1000.0) {
            val t = i * beat
            l.bombo(t, 100.0, 48.0, 0.035, 0.2, 1.0, 0.2)
            l.golpe(t, 0)
            if (i % 2 == 1) {
                val nota = t + beat * 0.5
                l.tono(nota, 250.0, 58.0, 0.8, 2, 2.0, 4.0, 0.25, 0.0)
                l.golpe(nota, 0)
            }
            i++
        }
        l.tono(0.0, SEGUNDOS * 1000.0 + 500.0, 38.0, 0.35, 1, 1.0, 50.0, 1000.0, 0.0)
        l.sostenido(0, 0.0, SEGUNDOS * 1000.0)
        return finaliza(l, "i_sub_sostenido", silenciosa)
    }

    fun j(silenciosa: Boolean = false): CancionSintetica {
        val l = Lienzo(SEGUNDOS, 333)
        val beat = 60000.0 / 140
        var i = 0
        while (i * beat < SEGUNDOS * 1000.0) {
            val t = i * beat
            l.bombo(t, 140.0, 50.0, 0.02, 0.09, 1.0, 0.4)
            l.ruido(t, 0.012, 0.9, 1500.0, 5000.0, 0.8)
            l.golpe(t, 0)
            if (i % 2 == 1) {
                l.ruido(t, 0.1, 0.5, 1000.0, 3500.0, 1.0)
                l.tono(t, 140.0, 200.0, 0.3, 1, 1.0, 1.0, 0.05, 0.0)
            }
            val nota = t + beat * 0.75
            l.tono(nota, 160.0, 55.0, 0.8, 2, 2.0, 4.0, 0.12, 0.0)
            l.golpe(nota, 0)
            i++
        }
        return finaliza(l, "j_bombo_con_click", silenciosa)
    }

    fun k(silenciosa: Boolean = false): CancionSintetica {
        val l = Lienzo(SEGUNDOS, 444)
        val paso = 60000.0 / 150 / 2
        val raices = doubleArrayOf(36.7, 36.7, 43.65, 41.2)
        var i = 0
        while (i * paso < SEGUNDOS * 1000.0) {
            val t = i * paso
            if (i % 2 == 0) {
                l.bombo(t, 110.0, 55.0, 0.03, 0.14, 1.0, 0.3)
                l.golpe(t, 0)
            } else if (i % 4 != 3 || i % 8 == 3) {
                l.tono(t, 190.0, raices[(i / 16) % 4] * 2, 0.9, 2, 1.5, 3.0, 0.2, 0.0)
                l.golpe(t, 0)
            }
            if (i % 4 == 2) l.ruido(t, 0.08, 0.4, 2000.0, 8000.0, 0.8)
            i++
        }
        return finaliza(l, "k_bajo_denso", silenciosa)
    }

    fun realistas(silenciosa: Boolean): List<CancionSintetica> =
        listOf(l(silenciosa), m(silenciosa), n(silenciosa), o(silenciosa), p(silenciosa))

    fun l(silenciosa: Boolean = false) = realista("l_pop_jitter", 501, 100.0, 22.0, 0.10, 0.0, 0.0, false, silenciosa)

    fun m(silenciosa: Boolean = false) = realista("m_swing", 502, 95.0, 20.0, 0.15, 0.62, 0.0, false, silenciosa)

    fun n(silenciosa: Boolean = false) = realista("n_dropout25", 503, 120.0, 25.0, 0.25, 0.0, 0.0, true, silenciosa)

    fun o(silenciosa: Boolean = false) = realista("o_deriva3", 504, 110.0, 20.0, 0.10, 0.0, 0.03, false, silenciosa)

    fun p(silenciosa: Boolean = false) = realista("p_rock_relleno", 505, 130.0, 20.0, 0.20, 0.0, 0.0, true, silenciosa)

    private fun realista(
        nombre: String, semilla: Long, bpm: Double, jitterMs: Double, perdida: Double, swing: Double,
        deriva: Double, relleno: Boolean, silenciosa: Boolean,
    ): CancionSintetica {
        val l = Lienzo(SEGUNDOS, semilla)
        val raices = doubleArrayOf(82.41, 82.41, 110.0, 98.0)
        val patronBombo = doubleArrayOf(0.0, 2.0, 2.5, 3.5)
        var tNominal = 0.0
        var paso = 0
        val tPaso = ArrayList<Double>()
        while (tNominal < SEGUNDOS * 1000.0) {
            val fase = 1.0 + deriva * sin(2 * PI * tNominal / 17000.0)
            val beat = 60000.0 / (bpm * fase)
            val retraso = if (paso % 2 == 1) (swing - 0.5) * beat else 0.0
            tPaso.add(tNominal + retraso)
            tNominal += beat / 2
            paso++
        }
        for (i in tPaso.indices) {
            val t0 = tPaso[i]
            val posicion = (i % 8) / 2.0
            val barra = i / 8
            fun j() = max(l.azar.sig() * jitterMs, -t0)
            fun suena() = l.azar.uni() >= perdida
            var bombo = patronBombo.any { it == posicion }
            if (posicion == 2.5 && barra % 2 == 0) bombo = false
            if (bombo && suena()) {
                val t = t0 + j()
                l.bombo(t, 120.0, 55.0, 0.028, 0.13, 1.0, 0.4)
                l.golpe(t, 0)
                val r = raices[barra % 4]
                l.tono(t + 20.0, 180.0, r, 0.6, 2, 2.0, 4.0, 0.15, 0.0)
            }
            if ((posicion == 1.0 || posicion == 3.0) && suena()) {
                val t = t0 + j()
                l.ruido(t, 0.11, 0.55, 1500.0, 9000.0, 0.7)
                l.tono(t, 180.0, 200.0, 0.45, 2, 1.0, 1.0, 0.07, 0.0)
                l.golpe(t, 0)
                l.golpe(t, 1)
                l.golpe(t, 2)
            }
            if (i % 2 == 0 || swing > 0.0 || relleno) {
                if (suena()) {
                    val t = t0 + j()
                    l.ruido(t, 0.03, 0.22, 7000.0, 0.0)
                    l.golpe(t, 2)
                }
            }
            if (relleno && barra % 8 == 7 && i % 8 >= 4) {
                val t = t0 + j() * 0.5
                l.ruido(t, 0.08, 0.5, 1200.0, 6000.0, 0.9)
                l.tono(t, 140.0, 190.0 + 15.0 * (i % 4), 0.4, 1, 1.0, 1.0, 0.05, 0.0)
                l.golpe(t, 1)
            }
        }
        return finaliza(l, nombre, silenciosa)
    }

    fun ralas(silenciosa: Boolean): List<CancionSintetica> = listOf(t(silenciosa), u(silenciosa), v(silenciosa), w(silenciosa))

    fun t(silenciosa: Boolean = false) = rala("t_rala_100", 701, 100.0, 20.0, 0.9, 0.6, 0.3, 0.7, 0.12, 0.0, silenciosa)

    fun u(silenciosa: Boolean = false) = rala("u_rala_80", 702, 80.0, 25.0, 0.85, 0.5, 0.35, 0.65, 0.15, 0.0, silenciosa)

    fun v(silenciosa: Boolean = false) = rala("v_rala_132", 703, 132.0, 20.0, 0.9, 0.55, 0.3, 0.7, 0.1, 0.0, silenciosa)

    fun w(silenciosa: Boolean = false) = rala("w_rala_hats_90", 704, 90.0, 20.0, 0.8, 0.3, 0.1, 0.5, 0.08, 0.65, silenciosa)

    private fun rala(
        nombre: String, semilla: Long, bpm: Double, jitterMs: Double, pBombo1: Double, pBombo3: Double, pBombo35: Double,
        pCaja: Double, pHats: Double, pHatsFuera: Double, silenciosa: Boolean,
    ): CancionSintetica {
        val l = Lienzo(SEGUNDOS_RALAS, semilla)
        val raices = doubleArrayOf(55.0, 55.0, 65.41, 49.0)
        val acordes = arrayOf(
            doubleArrayOf(220.0, 261.63, 329.63), doubleArrayOf(174.61, 220.0, 261.63),
            doubleArrayOf(261.63, 329.63, 392.0), doubleArrayOf(196.0, 246.94, 293.66),
        )
        val beat = 60000.0 / bpm
        var barra = 0
        while (barra * 4 * beat < SEGUNDOS_RALAS * 1000.0) {
            val t0 = barra * 4 * beat
            fun j() = max(l.azar.sig() * jitterMs, -t0)
            for (f in acordes[barra % 4]) l.tono(t0, 4 * beat * 1.4, f, 0.18, 4, 1.5, 300.0, 1.4, 0.3)
            l.sostenido(1, t0 + 300.0, t0 + 4 * beat)
            for (paso in 0 until 8) {
                val pos = paso / 2.0
                val base = t0 + pos * beat
                val pBombo = when (pos) {
                    0.0 -> pBombo1
                    2.0 -> pBombo3
                    2.5 -> pBombo35
                    else -> 0.0
                }
                if (pBombo > 0.0 && l.azar.uni() < pBombo) {
                    val t = base + j()
                    l.bombo(t, 120.0, 55.0, 0.028, 0.13, 1.0, 0.4)
                    l.tono(t + 20.0, 180.0, raices[barra % 4], 0.5, 2, 2.0, 4.0, 0.15, 0.0)
                    l.golpe(t, 0)
                }
                if (pos == 2.0 && l.azar.uni() < pCaja) {
                    val t = base + j()
                    l.ruido(t, 0.11, 0.55, 1500.0, 9000.0, 0.7)
                    l.tono(t, 180.0, 200.0, 0.45, 2, 1.0, 1.0, 0.07, 0.0)
                    l.golpe(t, 1)
                    l.golpe(t, 2)
                }
                if (l.azar.uni() < (if (paso % 2 == 1) pHats + pHatsFuera else pHats)) {
                    val t = base + j()
                    l.ruido(t, 0.03, 0.22, 7000.0, 0.0)
                    l.golpe(t, 2)
                }
            }
            barra++
        }
        return finaliza(l, nombre, silenciosa)
    }

    fun ruidoBlanco(): CancionSintetica {
        val az = AzarDeCorpus(77)
        val a = DoubleArray(TASA * SEGUNDOS)
        val amp = 10.0.pow(-30.0 / 20.0) * sqrt(3.0)
        for (i in a.indices) a[i] = az.sig() * amp
        return CancionSintetica("g_ruido_blanco", a, emptyList(), emptyList())
    }

    fun ruidoRosa(): CancionSintetica {
        val az = AzarDeCorpus(88)
        val a = DoubleArray(TASA * SEGUNDOS)
        var b0 = 0.0; var b1 = 0.0; var b2 = 0.0; var b3 = 0.0; var b4 = 0.0; var b5 = 0.0; var b6 = 0.0
        var suma = 0.0
        for (i in a.indices) {
            val w = az.sig()
            b0 = 0.99886 * b0 + w * 0.0555179
            b1 = 0.99332 * b1 + w * 0.0750759
            b2 = 0.96900 * b2 + w * 0.1538520
            b3 = 0.86650 * b3 + w * 0.3104856
            b4 = 0.55000 * b4 + w * 0.5329522
            b5 = -0.7616 * b5 - w * 0.0168980
            val v = b0 + b1 + b2 + b3 + b4 + b5 + b6 + w * 0.5362
            b6 = w * 0.115926
            a[i] = v
            suma += v * v
        }
        val k = 10.0.pow(-30.0 / 20.0) / sqrt(suma / a.size)
        for (i in a.indices) a[i] *= k
        return CancionSintetica("g_ruido_rosa", a, emptyList(), emptyList())
    }

    fun silencioConDither(): CancionSintetica {
        val az = AzarDeCorpus(99)
        val a = DoubleArray(TASA * SEGUNDOS)
        for (i in a.indices) a[i] = (az.sig() + az.sig()) * 0.4 / 127.0
        return CancionSintetica("g_silencio_dither", a, emptyList(), emptyList())
    }
}
