package com.dremarc.juegoderitmo

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Busca los golpes del ritmo en el sonido que sale del teléfono.
 * No usa nada de Android: recibe números y dice si hubo un golpe, así se puede probar en el computador.
 *
 * Cómo funciona, en corto:
 * 1. Saca las frecuencias del pedacito de sonido (FFT).
 * 2. Las junta en tres bandas: graves, medios y agudos.
 * 3. Mide cuánto SUBIÓ cada banda desde la lectura anterior (bajar no cuenta).
 * 4. Hay golpe si esa subida supera el promedio del último segundo por un buen margen.
 */
class DetectorDeGolpes(
    /** Muestras por segundo del sonido. Viene de Visualizer.samplingRate dividido entre 1000. */
    private val tasaHz: Int,
    private val bandas: List<Banda> = BANDAS_NORMALES,
    private val msDeMemoria: Double = 1000.0,
    private val desviacionesSobreElPromedio: Double = 1.5,
    private val msEntreGolpes: Double = 200.0,
    /** Subida mínima para contar como golpe. Evita que el ruido de fondo parezca un golpe. */
    private val subidaMinima: Double = 0.05,
) {
    /** Una zona de frecuencias y cuánto pesa en la suma. */
    data class Banda(val desdeHz: Double, val hastaHz: Double, val peso: Double)

    /** La subida (ya con pesos) de la última lectura. Sirve para mostrar o ajustar. */
    var ultimaSubida = 0.0
        private set

    val golpeDeBanda = BooleanArray(bandas.size)

    val golpeDeGraves: Boolean
        get() = golpeDeBanda[0]

    private val horasPorBanda = Array(bandas.size) { DoubleArray(CAPACIDAD) }
    private val subidasPorBanda = Array(bandas.size) { DoubleArray(CAPACIDAD) }
    private val primeroPorBanda = IntArray(bandas.size)
    private val cantidadPorBanda = IntArray(bandas.size)
    private val horaDelUltimoGolpePorBanda = DoubleArray(bandas.size) { Double.NEGATIVE_INFINITY }
    private val subidaPorBanda = DoubleArray(bandas.size)

    // Lo que valía cada banda en la lectura anterior.
    private val anterior = DoubleArray(bandas.size)

    private val ahoraAntes = DoubleArray(bandas.size)

    val niveles = FloatArray(bandas.size)

    val espectro = FloatArray(PUNTOS_DE_ESPECTRO)
    private val bandasDelEspectro = List(PUNTOS_DE_ESPECTRO) { i ->
        val razon = Math.pow(ESPECTRO_HASTA_HZ / ESPECTRO_DESDE_HZ, 1.0 / PUNTOS_DE_ESPECTRO)
        Banda(ESPECTRO_DESDE_HZ * Math.pow(razon, i.toDouble()), ESPECTRO_DESDE_HZ * Math.pow(razon, i + 1.0), 1.0)
    }

    // Las subidas del último segundo: un anillo con su hora.
    private val horas = DoubleArray(CAPACIDAD)
    private val subidas = DoubleArray(CAPACIDAD)
    private var primero = 0
    private var cantidad = 0

    private var horaDelUltimoGolpe = Double.NEGATIVE_INFINITY

    // Todo esto se prepara una sola vez por tamaño, para no gastar batería en cada lectura.
    private var tamano = 0
    private var ventana = DoubleArray(0)
    private var coseno = DoubleArray(0)
    private var seno = DoubleArray(0)
    private var re = DoubleArray(0)
    private var im = DoubleArray(0)

    /**
     * [muestras]: valores de -128 a 127 (0 es silencio). [hora]: milisegundos, siempre creciendo.
     * Devuelve true si en esta lectura hubo un golpe.
     */
    fun procesar(muestras: IntArray, hora: Double): Boolean {
        for (k in golpeDeBanda.indices) golpeDeBanda[k] = false
        val n = potenciaDeDosHasta(muestras.size)
        if (n < 8) return false
        preparar(n)

        // La ventana de Hann suaviza los bordes del pedazo; sin ella aparecen frecuencias falsas.
        for (i in 0 until n) {
            re[i] = muestras[i] * ventana[i] / 128.0
            im[i] = 0.0
        }
        fft(n)

        var suma = 0.0
        for ((k, banda) in bandas.withIndex()) {
            ahoraAntes[k] = anterior[k]
            val ahora = valorDeBanda(banda, n)
            // «Solo sube»: lo que baja se descarta.
            val subida = ahora - anterior[k]
            if (subida > 0) suma += banda.peso * subida
            subidaPorBanda[k] = if (subida > 0) subida else 0.0
            anterior[k] = ahora
            niveles[k] = ahora.toFloat()
        }
        for (i in 0 until PUNTOS_DE_ESPECTRO) espectro[i] = valorDeBanda(bandasDelEspectro[i], n).toFloat()
        ultimaSubida = suma

        val golpe = suma > subidaMinima &&
            suma > promedio() + desviacionesSobreElPromedio * desviacion() &&
            hora - horaDelUltimoGolpe >= msEntreGolpes
        if (golpe) horaDelUltimoGolpe = hora
        recordar(hora, suma)
        for (k in golpeDeBanda.indices) {
            val minima = if (k == 0) maxOf(SUBIDA_MINIMA_DE_GRAVES, FRACCION_DE_SUBIDA_DE_GRAVES * ahoraAntes[k]) else maxOf(if (k == 1) PISO_DE_SUBIDA_DE_MEDIOS else PISO_DE_SUBIDA_DE_AGUDOS, (if (k == 1) FRACCION_DE_SUBIDA_DE_MEDIOS else FRACCION_DE_SUBIDA_DE_AGUDOS) * ahoraAntes[k])
            golpeDeBanda[k] = subidaPorBanda[k] > minima &&
                subidaPorBanda[k] > promedioDeBanda(k) + desviacionesSobreElPromedio * desviacionDeBanda(k) &&
                hora - horaDelUltimoGolpePorBanda[k] >= MS_ENTRE_GOLPES_DE_BANDA
            if (golpeDeBanda[k]) horaDelUltimoGolpePorBanda[k] = hora
            recordarEnBanda(k, hora, subidaPorBanda[k])
        }
        return golpe
    }

    /** ln(1 + 10 * promedio de magnitudes): el logaritmo hace que un golpe suave también se note. */
    private fun valorDeBanda(banda: Banda, n: Int): Double {
        val primerBin = maxOf(1, Math.ceil(banda.desdeHz * n / tasaHz).toInt())
        val ultimoBin = minOf(n / 2 - 1, Math.floor(banda.hastaHz * n / tasaHz).toInt())
        if (ultimoBin < primerBin) return 0.0 // esta banda no cabe en esta tasa de muestreo
        var suma = 0.0
        for (b in primerBin..ultimoBin) suma += sqrt(re[b] * re[b] + im[b] * im[b])
        // El 4 / n deja la magnitud en «fracción del volumen máximo» (la Hann resta la mitad).
        val promedio = suma / (ultimoBin - primerBin + 1) * 4.0 / n
        return ln(1.0 + 10.0 * promedio)
    }

    private fun recordar(hora: Double, valor: Double) {
        // Tira lo que ya tiene más de un segundo.
        while (cantidad > 0 && hora - horas[primero] > msDeMemoria) {
            primero = (primero + 1) % CAPACIDAD
            cantidad--
        }
        if (cantidad == CAPACIDAD) { // lleno: se va el más viejo
            primero = (primero + 1) % CAPACIDAD
            cantidad--
        }
        val lugar = (primero + cantidad) % CAPACIDAD
        horas[lugar] = hora
        subidas[lugar] = valor
        cantidad++
    }

    private fun recordarEnBanda(k: Int, hora: Double, valor: Double) {
        val horas = horasPorBanda[k]
        val subidas = subidasPorBanda[k]
        while (cantidadPorBanda[k] > 0 && hora - horas[primeroPorBanda[k]] > msDeMemoria) {
            primeroPorBanda[k] = (primeroPorBanda[k] + 1) % CAPACIDAD
            cantidadPorBanda[k]--
        }
        if (cantidadPorBanda[k] == CAPACIDAD) {
            primeroPorBanda[k] = (primeroPorBanda[k] + 1) % CAPACIDAD
            cantidadPorBanda[k]--
        }
        val lugar = (primeroPorBanda[k] + cantidadPorBanda[k]) % CAPACIDAD
        horas[lugar] = hora
        subidas[lugar] = valor
        cantidadPorBanda[k]++
    }

    private fun promedioDeBanda(k: Int): Double {
        if (cantidadPorBanda[k] == 0) return 0.0
        var suma = 0.0
        for (i in 0 until cantidadPorBanda[k]) suma += subidasPorBanda[k][(primeroPorBanda[k] + i) % CAPACIDAD]
        return suma / cantidadPorBanda[k]
    }

    private fun desviacionDeBanda(k: Int): Double {
        if (cantidadPorBanda[k] == 0) return 0.0
        val media = promedioDeBanda(k)
        var suma = 0.0
        for (i in 0 until cantidadPorBanda[k]) {
            val d = subidasPorBanda[k][(primeroPorBanda[k] + i) % CAPACIDAD] - media
            suma += d * d
        }
        return sqrt(suma / cantidadPorBanda[k])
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

    /** FFT clásica «mariposa» (Cooley-Tukey): el resultado queda en re e im. */
    private fun fft(n: Int) {
        // Primero se reordenan las muestras por bits invertidos.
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
        /** Graves (bombo), medios (voz, caja) y agudos (platillos). Los graves pesan más. */
        val BANDAS_NORMALES = listOf(
            Banda(40.0, 150.0, 1.5),
            Banda(150.0, 2000.0, 1.0),
            Banda(2000.0, 10000.0, 0.5),
        )

        // Alcanza de sobra para un segundo de lecturas, incluso a 240 por segundo.
        private const val CAPACIDAD = 512
        const val PUNTOS_DE_ESPECTRO = 8
        private const val SUBIDA_MINIMA_DE_GRAVES = 0.04
        private const val FRACCION_DE_SUBIDA_DE_GRAVES = 0.12
        private const val PISO_DE_SUBIDA_DE_AGUDOS = 0.0008
        private const val PISO_DE_SUBIDA_DE_MEDIOS = 0.01
        private const val FRACCION_DE_SUBIDA_DE_MEDIOS = 0.35
        private const val FRACCION_DE_SUBIDA_DE_AGUDOS = 0.25
        private const val MS_ENTRE_GOLPES_DE_BANDA = 120.0
        private const val ESPECTRO_DESDE_HZ = 40.0
        private const val ESPECTRO_HASTA_HZ = 10000.0
    }
}
