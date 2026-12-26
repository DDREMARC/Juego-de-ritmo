package com.dremarc.juegoderitmo

import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import org.junit.Assert.assertTrue
import org.junit.Test

private const val TASA_P = 44100
private const val CUADRO_P_MS = 1000.0 / 60.0

private fun dbAAmplitud(db: Double) = 10.0.pow(db / 20.0)

private fun cancionFalsa(segundos: Int, cadaMs: Int, dbPlatillo: Double, conPad: Boolean, dbPad: Double = -12.0): DoubleArray {
    val salida = DoubleArray(TASA_P * segundos)
    var ruido = 777
    if (conPad) {
        val a = dbAAmplitud(dbPad)
        for (i in salida.indices) {
            val t = i / TASA_P.toDouble()
            salida[i] += a * (sin(2 * PI * 110 * t) + 0.6 * sin(2 * PI * 165 * t) + 0.4 * sin(2 * PI * 220.5 * t)) / 2.0
        }
    }
    val a = dbAAmplitud(dbPlatillo)
    var inicio = TASA_P / 2
    while (inicio < salida.size) {
        var previo = 0.0
        for (i in 0 until 4000) {
            if (inicio + i >= salida.size) break
            ruido = ruido * 1103515245 + 12345
            val r = (ruido shr 16 and 0x7FFF) / 16384.0 - 1.0
            val alto = r - previo
            previo = r
            salida[inicio + i] += a * alto * 0.5 * exp(-(i / TASA_P.toDouble()) / 0.04)
        }
        inicio += TASA_P * cadaMs / 1000
    }
    return salida
}

private fun contarBandas(audio: DoubleArray): IntArray {
    val detector = DetectorDeGolpes(TASA_P)
    val cuenta = IntArray(3)
    val ventana = IntArray(1024)
    var hora = 1024.0 / TASA_P * 1000
    while (hora < audio.size * 1000.0 / TASA_P) {
        val fin = (hora * TASA_P / 1000).toInt()
        for (i in 0 until 1024) ventana[i] = (audio[fin - 1024 + i] * 127).roundToInt().coerceIn(-128, 127)
        detector.procesar(ventana, hora)
        if (hora > 2000.0) for (k in 0 until 3) if (detector.golpeDeBanda[k]) cuenta[k]++
        hora += CUADRO_P_MS
    }
    return cuenta
}

class PianoDeOidoTest {
    @Test fun `los platillos suaves de una cancion lenta disparan los agudos`() {
        for (db in listOf(-30.0, -35.0)) for (cada in listOf(500, 1000)) for (pad in listOf(false, true)) {
            val c = contarBandas(cancionFalsa(30, cada, db, pad))
            val esperados = 28000 / cada
            assertTrue("db=$db cada=$cada pad=$pad agudos=${c[2]} de $esperados", c[2] >= esperados * 0.6 && c[2] <= esperados + 2)
        }
    }

    @Test fun `un pad grave que late no dispara los graves`() {
        val c = contarBandas(cancionFalsa(30, 100000, -60.0, true))
        assertTrue("graves ${c[0]}", c[0] <= 2)
    }

    @Test fun `ruido y tono parejos casi no disparan agudos ni medios`() {
        val ruidoSolo = DoubleArray(TASA_P * 30)
        var r = 99
        for (i in ruidoSolo.indices) {
            r = r * 1103515245 + 12345
            ruidoSolo[i] = 0.03 * ((r shr 16 and 0x7FFF) / 16384.0 - 1.0) + 0.2 * sin(2 * PI * 110 * i / TASA_P)
        }
        val c = contarBandas(ruidoSolo)
        assertTrue("graves=${c[0]} medios=${c[1]} agudos=${c[2]}", c[0] == 0 && c[1] <= 1 && c[2] <= 3)
    }

    @Test fun `el ruido de captura sin tono no da golpes de medios`() {
        for (amplitud in listOf(0.004, 0.01, 0.05)) {
            val ruido = DoubleArray(TASA_P * 20)
            var r = 4321
            for (i in ruido.indices) {
                r = r * 1103515245 + 12345
                ruido[i] = amplitud * ((r shr 16 and 0x7FFF) / 16384.0 - 1.0)
            }
            val c = contarBandas(ruido)
            assertTrue("amplitud=$amplitud medios=${c[1]} agudos=${c[2]}", c[1] <= 3)
        }
    }

    @Test fun `una nota suave de medios sobre ruido de captura sigue dando golpe de medios`() {
        val audio = DoubleArray(TASA_P * 20)
        var r = 4321
        for (i in audio.indices) {
            r = r * 1103515245 + 12345
            audio[i] = 0.004 * ((r shr 16 and 0x7FFF) / 16384.0 - 1.0)
        }
        var inicio = TASA_P / 2
        while (inicio < audio.size) {
            for (i in 0 until 6000) {
                if (inicio + i >= audio.size) break
                val t = i / TASA_P.toDouble()
                audio[inicio + i] += 0.12 * sin(2 * PI * 800 * t) * exp(-t / 0.08)
            }
            inicio += TASA_P
        }
        val c = contarBandas(audio)
        assertTrue("medios=${c[1]} de 17", c[1] >= 12)
    }
}
