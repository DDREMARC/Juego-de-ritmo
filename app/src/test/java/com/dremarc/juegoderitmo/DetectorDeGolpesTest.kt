package com.dremarc.juegoderitmo

import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.sin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private const val TASA = 44100
private const val CUADRO_MS = 1000.0 / 60.0

/**
 * Hace música falsa: un bombo en cada tiempo (un tono grave que se apaga, con un chasquido)
 * y, si se pide, un tono suave y parejo de fondo.
 */
private fun musicaFalsa(bpm: Int, segundos: Int, conFondo: Boolean): DoubleArray {
    val salida = DoubleArray(TASA * segundos)
    val muestrasPorGolpe = TASA * 60.0 / bpm
    var ruido = 12345
    var golpe = 0
    while (true) {
        val inicio = (golpe * muestrasPorGolpe).toInt()
        if (inicio >= salida.size) break
        for (i in 0 until 4000) {
            if (inicio + i >= salida.size) break
            val t = i / TASA.toDouble()
            var v = 0.7 * sin(2 * PI * 60 * t) * exp(-t / 0.05)
            if (i < 200) { // chasquido corto con ruido
                ruido = ruido * 1103515245 + 12345
                v += 0.3 * ((ruido shr 16 and 0x7FFF) / 16384.0 - 1.0) * (1 - i / 200.0)
            }
            salida[inicio + i] += v
        }
        golpe++
    }
    if (conFondo) for (i in salida.indices) salida[i] += 0.05 * sin(2 * PI * 440 * i / TASA)
    return salida
}

/** Hace lo que hace el teléfono: cada cuadro entrega 1024 muestras de 8 bits (-128 a 127). */
private fun escuchar(audio: DoubleArray, volumen: Double): List<Double> {
    val detector = DetectorDeGolpes(TASA)
    val golpes = mutableListOf<Double>()
    val ventana = IntArray(1024)
    var hora = 1024.0 / TASA * 1000
    while (hora < audio.size * 1000.0 / TASA) {
        val fin = (hora * TASA / 1000).toInt()
        for (i in 0 until 1024) {
            val x = audio[fin - 1024 + i] * volumen * 127
            ventana[i] = x.roundToInt().coerceIn(-128, 127)
        }
        if (detector.procesar(ventana, hora)) golpes.add(hora)
        hora += CUADRO_MS
    }
    return golpes
}

class DetectorDeGolpesTest {

    private fun revisar(bpm: Int, volumen: Double, conFondo: Boolean = false) {
        val audio = musicaFalsa(bpm, 12, conFondo)
        val golpes = escuchar(audio, volumen)
        val cadaMs = 60000.0 / bpm
        val esperados = ((audio.size * 1000.0 / TASA - 100) / cadaMs).toInt()
        // Cada golpe real debe tener una detección pegada (hasta 80 ms después).
        for (n in 1 until esperados) {
            val hora = n * cadaMs
            assertTrue(
                "bpm=$bpm vol=$volumen: falta el golpe $n (a los ${hora.toInt()} ms)",
                golpes.any { it >= hora - 20 && it <= hora + 80 },
            )
        }
        // Y no debe inventar golpes de más.
        assertTrue(
            "bpm=$bpm vol=$volumen: ${golpes.size} detecciones para ~$esperados golpes",
            golpes.size <= esperados + 1,
        )
    }

    @Test fun `sigue 90 BPM a volumen completo`() = revisar(90, 1.0)
    @Test fun `sigue 120 BPM a volumen completo`() = revisar(120, 1.0)
    @Test fun `sigue 174 BPM a volumen completo`() = revisar(174, 1.0)
    @Test fun `sigue 90 BPM al 10 por ciento`() = revisar(90, 0.1)
    @Test fun `sigue 120 BPM al 10 por ciento`() = revisar(120, 0.1)
    @Test fun `sigue 174 BPM al 10 por ciento`() = revisar(174, 0.1)
    @Test fun `sigue el ritmo con un tono de fondo`() {
        revisar(120, 1.0, conFondo = true)
        revisar(174, 0.1, conFondo = true)
    }

    @Test fun `el silencio no tiene golpes`() {
        assertEquals(0, escuchar(DoubleArray(TASA * 5), 1.0).size)
    }

    @Test fun `un tono parejo no tiene golpes`() {
        val tono = DoubleArray(TASA * 5) { 0.5 * sin(2 * PI * 200 * it / TASA) }
        // Al empezar el tono sí hay un «golpe» (algo apareció de la nada); después, ninguno.
        assertEquals(0, escuchar(tono, 1.0).count { it > 500 })
    }

    @Test fun `no cuenta dos golpes con menos de 200 ms de diferencia`() {
        val detector = DetectorDeGolpes(TASA)
        val calla = IntArray(1024)
        val golpe = IntArray(1024) { (100 * sin(2 * PI * 60 * it / TASA)).roundToInt() }
        var cuenta = 0
        var hora = 0.0
        repeat(30) { detector.procesar(calla, hora); hora += CUADRO_MS }
        // Dos golpes secos separados por 100 ms.
        if (detector.procesar(golpe, hora)) cuenta++
        hora += CUADRO_MS
        repeat(5) { detector.procesar(calla, hora); hora += CUADRO_MS }
        if (detector.procesar(golpe, hora)) cuenta++
        assertEquals(1, cuenta)
    }

    @Test fun `una tasa de muestreo baja no rompe nada`() {
        val detector = DetectorDeGolpes(8000) // la banda de agudos no cabe: se ignora
        detector.procesar(IntArray(1024) { (50 * sin(it * 0.1)).roundToInt() }, 0.0)
    }

    @Test fun `un tono grave llena la banda de graves y el espectro`() {
        val detector = DetectorDeGolpes(TASA)
        val tono = IntArray(1024) { (100 * sin(2 * PI * 80 * it / TASA)).roundToInt() }
        detector.procesar(tono, 0.0)
        assertTrue(detector.niveles[0] > 5 * detector.niveles[2])
        assertEquals(DetectorDeGolpes.PUNTOS_DE_ESPECTRO, detector.espectro.size)
        assertTrue(detector.espectro[0] > detector.espectro[DetectorDeGolpes.PUNTOS_DE_ESPECTRO - 1])
    }
}

private fun escucharGraves(audio: DoubleArray, volumen: Double): List<Double> {
    val detector = DetectorDeGolpes(TASA)
    val golpes = mutableListOf<Double>()
    val ventana = IntArray(1024)
    var hora = 1024.0 / TASA * 1000
    while (hora < audio.size * 1000.0 / TASA) {
        val fin = (hora * TASA / 1000).toInt()
        for (i in 0 until 1024) ventana[i] = (audio[fin - 1024 + i] * volumen * 127).roundToInt().coerceIn(-128, 127)
        detector.procesar(ventana, hora)
        if (detector.golpeDeGraves) golpes.add(hora)
        hora += CUADRO_MS
    }
    return golpes
}

private fun platillos(segundos: Int, cadaMs: Int): DoubleArray {
    val salida = DoubleArray(TASA * segundos)
    var inicio = 0
    while (inicio < salida.size) {
        for (i in 0 until 600) {
            if (inicio + i >= salida.size) break
            val t = i / TASA.toDouble()
            salida[inicio + i] += 0.6 * sin(2 * PI * 7000 * t) * exp(-t / 0.01)
        }
        inicio += TASA * cadaMs / 1000
    }
    return salida
}

class GolpesDeGravesTest {
    @Test fun `cada bombo separado da un golpe de graves`() {
        val audio = musicaFalsa(60, 20, true)
        val golpes = escucharGraves(audio, 0.8).filter { it > 2000.0 }
        assertTrue("golpes ${golpes.size}", golpes.size in 14..19)
    }

    @Test fun `bombos a mitad de ritmo tambien cuentan uno por uno`() {
        val audio = musicaFalsa(120, 12, false)
        val golpes = escucharGraves(audio, 0.8).filter { it > 1500.0 }
        assertTrue("golpes ${golpes.size}", golpes.size >= 14)
    }

    @Test fun `solo platillos no dan golpes de graves`() {
        val golpes = escucharGraves(platillos(10, 250), 0.8).filter { it > 1500.0 }
        assertEquals(0, golpes.size)
    }

    @Test fun `el golpe de graves dura una sola lectura`() {
        val audio = musicaFalsa(60, 8, true)
        val golpes = escucharGraves(audio, 0.8)
        assertTrue(golpes.size >= 5)
        for (i in 1 until golpes.size) assertTrue(golpes[i] - golpes[i - 1] >= 100.0)
    }

    @Test fun `los platillos dan golpes de la banda aguda y no de la grave`() {
        val detector = DetectorDeGolpes(TASA)
        val audio = platillos(10, 250)
        val ventana = IntArray(1024)
        var agudos = 0
        var graves = 0
        var hora = 1024.0 / TASA * 1000
        while (hora < audio.size * 1000.0 / TASA) {
            val fin = (hora * TASA / 1000).toInt()
            for (i in 0 until 1024) ventana[i] = (audio[fin - 1024 + i] * 0.8 * 127).roundToInt().coerceIn(-128, 127)
            detector.procesar(ventana, hora)
            if (hora > 1500.0) {
                if (detector.golpeDeBanda[2]) agudos++
                if (detector.golpeDeBanda[0]) graves++
            }
            hora += CUADRO_MS
        }
        assertTrue("agudos $agudos", agudos >= 20)
        assertEquals(0, graves)
    }
}
