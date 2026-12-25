package com.dremarc.juegoderitmo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private const val CUADRO = 1f / 60f

private val relojes = HashMap<IntensidadDeCancion, Double>()

private fun correr(
    intensidad: IntensidadDeCancion,
    segundos: Float,
    golpesPorSegundo: Double,
    espectro: FloatArray,
    bpm: Double,
) {
    var t = relojes[intensidad] ?: 0.0
    var proximo = t
    repeat((segundos * 60).toInt()) {
        var golpe = false
        if (golpesPorSegundo > 0 && t >= proximo) {
            golpe = true
            proximo += 1000.0 / golpesPorSegundo
        }
        intensidad.avanzar(CUADRO, t, golpe, enLogaritmo(espectro), bpm)
        t += 1000.0 / 60
    }
    relojes[intensidad] = t
}

private val LLENO = FloatArray(8) { 0.5f }
private val RALO = FloatArray(8) { if (it == 6) 0.5f else 0.025f }
private val GRAVE = floatArrayOf(0.5f, 0.5f, 0.5f, 0.45f, 0.2f, 0.15f, 0.1f, 0.05f)

private fun enLogaritmo(lineal: FloatArray) = FloatArray(lineal.size) { kotlin.math.ln(1.0 + 10.0 * lineal[it]).toFloat() }

class IntensidadDeCancionTest {
    @Test fun `una cancion pesada pesa mas que una suave`() {
        val suave = IntensidadDeCancion().also { correr(it, 30f, 1.0, RALO, 75.0) }
        val pesada = IntensidadDeCancion().also { correr(it, 30f, 4.0, LLENO, 170.0) }
        assertTrue("${suave.valor} vs ${pesada.valor}", pesada.valor > suave.valor + 0.4f)
    }

    @Test fun `el volumen no la cambia`() {
        val fuerte = IntensidadDeCancion().also { correr(it, 30f, 3.0, GRAVE, 140.0) }
        val bajito = IntensidadDeCancion().also {
            correr(it, 30f, 3.0, FloatArray(8) { i -> GRAVE[i] * 0.1f }, 140.0)
        }
        assertEquals(fuerte.valor, bajito.valor, 0.03f)
    }

    @Test fun `el volumen no la cambia ni siquiera pasando por el detector real`() {
        fun cancion(volumen: Double): Float {
            val detector = DetectorDeGolpes(44100)
            val intensidad = IntensidadDeCancion()
            val ventana = IntArray(1024)
            var t = 0.0
            var cuadro = 0
            while (t < 30000.0) {
                val inicio = (t * 44.1).toLong()
                for (i in 0 until 1024) {
                    val seg = (inicio + i) / 44100.0
                    val dentroDelGolpe = (seg * 140.0 / 60.0) % 1.0 * 60.0 / 140.0
                    val bombo = kotlin.math.sin(2 * Math.PI * 60 * dentroDelGolpe) * kotlin.math.exp(-dentroDelGolpe / 0.05)
                    val platillo = kotlin.math.sin(2 * Math.PI * 5000 * seg + 3 * kotlin.math.sin(seg * 900)) * kotlin.math.exp(-dentroDelGolpe / 0.03) * 0.35
                    ventana[i] = ((0.8 * bombo + platillo) * volumen * 127).let { Math.round(it).toInt() }.coerceIn(-128, 127)
                }
                val golpe = detector.procesar(ventana, t)
                intensidad.avanzar(CUADRO, t, golpe, detector.espectro, 140.0)
                t += 1000.0 / 60
                cuadro++
            }
            return intensidad.valor
        }
        val fuerte = cancion(1.0)
        val bajito = cancion(0.25)
        assertEquals("$fuerte vs $bajito", fuerte, bajito, 0.12f)
        assertTrue(fuerte > 0.1f)
    }

    @Test fun `sube y baja poco a poco y tiene tope`() {
        val i = IntensidadDeCancion()
        correr(i, 1f, 4.5, LLENO, 180.0)
        assertTrue(i.valor < 0.4f)
        correr(i, 40f, 6.0, LLENO, 200.0)
        assertTrue(i.valor <= 1f)
        assertTrue(i.valor > 0.85f)
        val alta = i.valor
        correr(i, 2f, 0.0, RALO, 70.0)
        assertTrue(i.valor > alta - 0.4f)
        correr(i, 40f, 0.0, RALO, 70.0)
        assertTrue(i.valor < 0.2f)
    }

    @Test fun `un tema grave y lento pesa mas que uno agudo y lento`() {
        val grave = IntensidadDeCancion().also { correr(it, 30f, 1.0, GRAVE, 80.0) }
        val agudo = IntensidadDeCancion().also {
            correr(it, 30f, 1.0, floatArrayOf(0.1f, 0.1f, 0.1f, 0.2f, 0.3f, 1f, 1f, 0.2f), 80.0)
        }
        assertTrue(grave.valor > agudo.valor)
    }

    @Test fun `reiniciar la deja en cero`() {
        val i = IntensidadDeCancion().also { correr(it, 20f, 4.0, LLENO, 170.0) }
        assertTrue(i.valor > 0.3f)
        i.reiniciar()
        assertEquals(0f, i.valor, 0f)
    }
}
