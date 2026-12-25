package com.dremarc.juegoderitmo

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.sin
import kotlin.math.sqrt

class DetectorDeGolpes(
    private val tasaHz: Int,
    private val bandas: List<Banda> = BANDAS_NORMALES,
    private val msDeMemoria: Double = 1000.0,
    private val desviacionesSobreElPromedio: Double = 1.5,
    private val msEntreGolpes: Double = 200.0,
    private val subidaMinima: Double = 0.05,
) {
    data class Banda(val desdeHz: Double, val hastaHz: Double, val peso: Double)

    var ultimaSubida = 0.0
        private set

    private val anterior = DoubleArray(bandas.size)

    private val horas = DoubleArray(CAPACIDAD)
    private val subidas = DoubleArray(CAPACIDAD)
    private var primero = 0
    private var cantidad = 0

    private var horaDelUltimoGolpe = Double.NEGATIVE_INFINITY

    private var tamano = 0
    private var ventana = DoubleArray(0)
    private var coseno = DoubleArray(0)
    private var seno = DoubleArray(0)
    private var re = DoubleArray(0)
    private var im = DoubleArray(0)

    fun procesar(muestras: IntArray, hora: Double): Boolean {
        val n = potenciaDeDosHasta(muestras.size)
        if (n < 8) return false
        preparar(n)

        for (i in 0 until n) {
            re[i] = muestras[i] * ventana[i] / 128.0
            im[i] = 0.0
        }
        fft(n)

        var suma = 0.0
        for ((k, banda) in bandas.withIndex()) {
            val ahora = valorDeBanda(banda, n)
            val subida = ahora - anterior[k]
            if (subida > 0) suma += banda.peso * subida
            anterior[k] = ahora
        }
        ultimaSubida = suma

        val golpe = suma > subidaMinima &&
            suma > promedio() + desviacionesSobreElPromedio * desviacion() &&
            hora - horaDelUltimoGolpe >= msEntreGolpes
        if (golpe) horaDelUltimoGolpe = hora
        recordar(hora, suma)
        return golpe
    }

    private fun valorDeBanda(banda: Banda, n: Int): Double {
        val primerBin = maxOf(1, Math.ceil(banda.desdeHz * n / tasaHz).toInt())
        val ultimoBin = minOf(n / 2 - 1, Math.floor(banda.hastaHz * n / tasaHz).toInt())
        if (ultimoBin < primerBin) return 0.0
        var suma = 0.0
        for (b in primerBin..ultimoBin) suma += sqrt(re[b] * re[b] + im[b] * im[b])
        val promedio = suma / (ultimoBin - primerBin + 1) * 4.0 / n
        return ln(1.0 + 10.0 * promedio)
    }

    private fun recordar(hora: Double, valor: Double) {
        while (cantidad > 0 && hora - horas[primero] > msDeMemoria) {
            primero = (primero + 1) % CAPACIDAD
            cantidad--
        }
        if (cantidad == CAPACIDAD) {
            primero = (primero + 1) % CAPACIDAD
            cantidad--
        }
        val lugar = (primero + cantidad) % CAPACIDAD
        horas[lugar] = hora
        subidas[lugar] = valor
        cantidad++
    }

    private fun promedio(): Double {
        if (cantidad == 0) return 0.0
        var suma = 0.0
        for (i in 0 until cantidad) suma += subidas[(primero + i) % CAPACIDAD]
        return suma / cantidad
    }

    private fun desviacion(): Double {
        if (cantidad == 0) return 0.0
        val media = promedio()
        var suma = 0.0
        for (i in 0 until cantidad) {
            val d = subidas[(primero + i) % CAPACIDAD] - media
            suma += d * d
        }
        return sqrt(suma / cantidad)
    }

    private fun preparar(n: Int) {
        if (n == tamano) return
        tamano = n
        ventana = DoubleArray(n) { 0.5 - 0.5 * cos(2 * PI * it / (n - 1)) }
        coseno = DoubleArray(n / 2) { cos(2 * PI * it / n) }
        seno = DoubleArray(n / 2) { -sin(2 * PI * it / n) }
        re = DoubleArray(n)
        im = DoubleArray(n)
    }

    private fun fft(n: Int) {
        var j = 0
        for (i in 1 until n) {
            var bit = n shr 1
            while (j and bit != 0) {
                j = j xor bit
                bit = bit shr 1
            }
            j = j xor bit
            if (i < j) {
                val tr = re[i]; re[i] = re[j]; re[j] = tr
                val ti = im[i]; im[i] = im[j]; im[j] = ti
            }
        }
        var largo = 2
        while (largo <= n) {
            val salto = n / largo
            var inicio = 0
            while (inicio < n) {
                for (k in 0 until largo / 2) {
                    val c = coseno[k * salto]
                    val s = seno[k * salto]
                    val a = inicio + k
                    val b = a + largo / 2
                    val tr = re[b] * c - im[b] * s
                    val ti = re[b] * s + im[b] * c
                    re[b] = re[a] - tr; im[b] = im[a] - ti
                    re[a] += tr; im[a] += ti
                }
                inicio += largo
            }
            largo = largo shl 1
        }
    }

    private fun potenciaDeDosHasta(x: Int): Int {
        var p = 1
        while (p * 2 <= x) p *= 2
        return if (x < 1) 0 else p
    }

    companion object {
        val BANDAS_NORMALES = listOf(
            Banda(40.0, 150.0, 1.5),
            Banda(150.0, 2000.0, 1.0),
            Banda(2000.0, 10000.0, 0.5),
        )

        private const val CAPACIDAD = 512
    }
}

