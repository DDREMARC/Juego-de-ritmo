package com.dremarc.juegoderitmo

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

object FiguraDelMonigote {
    const val MUESTRAS_DE_MIEMBRO = 9
    const val PUNTOS_DE_LA_CAPA = 48
    const val PUNTOS_DE_LA_CABEZA = 24
    const val ANGULO_DEL_PLANEO = 0.42f
    const val ALTO_TOTAL = 50.5f
    const val CENTRO_Y = -2.25f
    const val SEGUNDOS_DE_APERTURA = 0.18f
    const val SEGUNDOS_DE_CIERRE = 0.3f
    const val PIERNA_A = 0
    const val PIERNA_B = 1
    const val BRAZO_A = 2
    const val BRAZO_B = 3

    private val mochilaBase = floatArrayOf(-5f, -9f, -15f, -9f, -17f, -5f, -17f, 7f, -14f, 10f, -5f, 9f, -3.5f, 4f, -3.5f, -6f)
    private val capaSuperior = floatArrayOf(-1f, -10f, -14f, -15f, -30f, -13f, -46f, -17f)
    private val capaLateral = floatArrayOf(-46f, -17f, -41f, -9f, -47f, -2f, -41f, 5f, -46f, 13f)
    private val capaInferior = floatArrayOf(-46f, 13f, -30f, 9f, -14f, 8f, -2f, 3f)

    private val miembrosEnReposo = arrayOf(
        floatArrayOf(-1f, 9f, 6f, 14f, 4f, 23f),
        floatArrayOf(-1f, 9f, -7f, 16f, -15f, 17f),
        floatArrayOf(0f, -6f, 7f, 0f, 13f, -5f),
        floatArrayOf(0f, -6f, -2f, 1f, 4f, 5f),
    )
    private val miembrosPlaneando = arrayOf(
        floatArrayOf(-1f, 9f, -10f, 13f, -19f, 11f),
        floatArrayOf(-1f, 9f, -9f, 17f, -18f, 19f),
        floatArrayOf(0f, -6f, 10f, -9f, 19f, -13f),
        floatArrayOf(0f, -6f, 10f, -3f, 18f, -5f),
    )

    val cabezaX = FloatArray(PUNTOS_DE_LA_CABEZA) { 1f + 9.5f * cos(it * 2f * PI.toFloat() / PUNTOS_DE_LA_CABEZA) }
    val cabezaY = FloatArray(PUNTOS_DE_LA_CABEZA) { -19f + 8.5f * sin(it * 2f * PI.toFloat() / PUNTOS_DE_LA_CABEZA) }

    val mochilaX = FloatArray(PUNTOS_DE_LA_CAPA)
    val mochilaY = FloatArray(PUNTOS_DE_LA_CAPA)
    val capaX = FloatArray(PUNTOS_DE_LA_CAPA)
    val capaY = FloatArray(PUNTOS_DE_LA_CAPA)

    val reposoX = Array(4) { FloatArray(MUESTRAS_DE_MIEMBRO) }
    val reposoY = Array(4) { FloatArray(MUESTRAS_DE_MIEMBRO) }
    val planeoX = Array(4) { FloatArray(MUESTRAS_DE_MIEMBRO) }
    val planeoY = Array(4) { FloatArray(MUESTRAS_DE_MIEMBRO) }

    val cuerpoReposo = floatArrayOf(0f, -10f, -1f, 9f)
    val solapaX = floatArrayOf(-16.5f, -4f)
    val solapaY = floatArrayOf(-2f, -2f)
    val broche = floatArrayOf(-10f, -2f, -10f, 2f)
    val pliegueAX = floatArrayOf(-5f, -38f)
    val pliegueAY = floatArrayOf(-4f, -6f)
    val pliegueBX = floatArrayOf(-5f, -37f)
    val pliegueBY = floatArrayOf(-4f, 5f)

    init {
        val cerrada = suavizarCerrada(mochilaBase, 6)
        remuestrear(cerrada.first, cerrada.second, true, mochilaX, mochilaY)
        val sx = ArrayList<Float>()
        val sy = ArrayList<Float>()
        for (tramo in arrayOf(capaSuperior, capaLateral, capaInferior)) {
            val par = suavizarAbierta(tramo, 10)
            val desde = if (sx.isEmpty()) 0 else 1
            for (i in desde until par.first.size) {
                sx.add(par.first[i])
                sy.add(par.second[i])
            }
        }
        remuestrear(sx.toFloatArray(), sy.toFloatArray(), true, capaX, capaY)
        for (m in 0 until 4) {
            val a = suavizarAbierta(miembrosEnReposo[m], (MUESTRAS_DE_MIEMBRO - 1) / 2)
            val b = suavizarAbierta(miembrosPlaneando[m], (MUESTRAS_DE_MIEMBRO - 1) / 2)
            for (i in 0 until MUESTRAS_DE_MIEMBRO) {
                reposoX[m][i] = a.first[i]
                reposoY[m][i] = a.second[i]
                planeoX[m][i] = b.first[i]
                planeoY[m][i] = b.second[i]
            }
        }
    }

    fun suavizado(t: Float): Float {
        val u = t.coerceIn(0f, 1f)
        return u * u * (3f - 2f * u)
    }

    fun avanzarApertura(actual: Float, abrir: Boolean, segundos: Float): Float {
        return if (abrir) minOf(1f, actual + segundos / SEGUNDOS_DE_APERTURA) else maxOf(0f, actual - segundos / SEGUNDOS_DE_CIERRE)
    }

    fun mezclar(t: Float, a: FloatArray, b: FloatArray, destino: FloatArray, n: Int) {
        for (i in 0 until n) destino[i] = a[i] + (b[i] - a[i]) * t
    }

    fun mezclarMiembro(t: Float, miembro: Int, balanceo: Float, destinoX: FloatArray, destinoY: FloatArray) {
        for (i in 0 until MUESTRAS_DE_MIEMBRO) {
            val u = i.toFloat() / (MUESTRAS_DE_MIEMBRO - 1)
            val peso = u * u * 5f * (1f - t)
            destinoX[i] = reposoX[miembro][i] + (planeoX[miembro][i] - reposoX[miembro][i]) * t + balanceo * peso
            destinoY[i] = reposoY[miembro][i] + (planeoY[miembro][i] - reposoY[miembro][i]) * t
        }
    }

    private fun puntoDeCatmull(p0: Float, p1: Float, p2: Float, p3: Float, u: Float): Float {
        val u2 = u * u
        val u3 = u2 * u
        return 0.5f * (2f * p1 + (-p0 + p2) * u + (2f * p0 - 5f * p1 + 4f * p2 - p3) * u2 + (-p0 + 3f * p1 - 3f * p2 + p3) * u3)
    }

    fun suavizarAbierta(pts: FloatArray, tramosPorSegmento: Int): Pair<FloatArray, FloatArray> {
        val n = pts.size / 2
        val total = (n - 1) * tramosPorSegmento + 1
        val xs = FloatArray(total)
        val ys = FloatArray(total)
        var k = 0
        for (s in 0 until n - 1) {
            val i0 = maxOf(0, s - 1)
            val i3 = minOf(n - 1, s + 2)
            for (j in 0 until tramosPorSegmento) {
                val u = j.toFloat() / tramosPorSegmento
                xs[k] = puntoDeCatmull(pts[i0 * 2], pts[s * 2], pts[(s + 1) * 2], pts[i3 * 2], u)
                ys[k++] = puntoDeCatmull(pts[i0 * 2 + 1], pts[s * 2 + 1], pts[(s + 1) * 2 + 1], pts[i3 * 2 + 1], u)
            }
        }
        xs[k] = pts[(n - 1) * 2]
        ys[k] = pts[(n - 1) * 2 + 1]
        return Pair(xs, ys)
    }

    fun suavizarCerrada(pts: FloatArray, tramosPorSegmento: Int): Pair<FloatArray, FloatArray> {
        val n = pts.size / 2
        val xs = FloatArray(n * tramosPorSegmento)
        val ys = FloatArray(n * tramosPorSegmento)
        var k = 0
        for (s in 0 until n) {
            val i0 = (s + n - 1) % n
            val i2 = (s + 1) % n
            val i3 = (s + 2) % n
            for (j in 0 until tramosPorSegmento) {
                val u = j.toFloat() / tramosPorSegmento
                xs[k] = puntoDeCatmull(pts[i0 * 2], pts[s * 2], pts[i2 * 2], pts[i3 * 2], u)
                ys[k++] = puntoDeCatmull(pts[i0 * 2 + 1], pts[s * 2 + 1], pts[i2 * 2 + 1], pts[i3 * 2 + 1], u)
            }
        }
        return Pair(xs, ys)
    }

    fun remuestrear(xs: FloatArray, ys: FloatArray, cerrada: Boolean, destinoX: FloatArray, destinoY: FloatArray) {
        val n = xs.size
        val segmentos = if (cerrada) n else n - 1
        val acumulado = FloatArray(segmentos + 1)
        for (i in 0 until segmentos) {
            val j = (i + 1) % n
            acumulado[i + 1] = acumulado[i] + hypot(xs[j] - xs[i], ys[j] - ys[i])
        }
        val largo = acumulado[segmentos]
        val m = destinoX.size
        var s = 0
        for (k in 0 until m) {
            val objetivo = if (cerrada) largo * k / m else largo * k / (m - 1)
            while (s < segmentos - 1 && acumulado[s + 1] < objetivo) s++
            val j = (s + 1) % n
            val tramo = acumulado[s + 1] - acumulado[s]
            val u = if (tramo > 1e-6f) ((objetivo - acumulado[s]) / tramo).coerceIn(0f, 1f) else 0f
            destinoX[k] = xs[s] + (xs[j] - xs[s]) * u
            destinoY[k] = ys[s] + (ys[j] - ys[s]) * u
        }
    }
}
