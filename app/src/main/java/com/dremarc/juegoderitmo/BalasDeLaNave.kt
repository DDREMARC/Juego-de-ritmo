package com.dremarc.juegoderitmo

import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

class BalasDeLaNave(semilla: Int = 0x3C1F7A55) {
    private val mundoX = FloatArray(CAPACIDAD)
    private val xs = FloatArray(CAPACIDAD)
    private val bajas = FloatArray(CAPACIDAD)
    private val altas = FloatArray(CAPACIDAD)
    private val bandasBajas = FloatArray(CAPACIDAD)
    private val bandasAltas = FloatArray(CAPACIDAD)
    private val llegadas = DoubleArray(CAPACIDAD)
    private val resueltas = BooleanArray(CAPACIDAD)
    private val golpeadas = BooleanArray(CAPACIDAD)
    private val formas = IntArray(CAPACIDAD)
    private val ids = IntArray(CAPACIDAD)

    private var estado = if (semilla == 0) 1 else semilla
    private var siguienteId = 0
    private var llegadaPrevia = Double.NaN
    private var bandaPreviaBaja = 0f
    private var bandaPreviaAlta = 0f

    var cantidad = 0
        private set
    var golpeAhora = false
        private set
    var esquivadasAhora = 0
        private set
    var colocadas = 0
        private set

    fun x(i: Int) = xs[i]

    fun yBaja(i: Int) = bajas[i]

    fun yAlta(i: Int) = altas[i]

    fun bandaBaja(i: Int) = bandasBajas[i]

    fun bandaAlta(i: Int) = bandasAltas[i]

    fun llegada(i: Int) = llegadas[i]

    fun resuelta(i: Int) = resueltas[i]

    fun golpeada(i: Int) = golpeadas[i]

    fun forma(i: Int) = formas[i]

    fun id(i: Int) = ids[i]

    fun hayBajaEn(i: Int) = !bajas[i].isNaN()

    fun hayAltaEn(i: Int) = !altas[i].isNaN()

    fun reiniciar() {
        cantidad = 0
        golpeAhora = false
        esquivadasAhora = 0
        llegadaPrevia = Double.NaN
    }

    fun objetivoY(xJugador: Float): Float {
        for (i in 0 until cantidad) {
            if (resueltas[i] || xs[i] < xJugador - MARGEN_X_DEL_OBJETIVO) continue
            return (bandasBajas[i] + bandasAltas[i]) / 2f
        }
        return Float.NaN
    }

    fun avanzar(desplazamiento: Float, xJugador: Float, yNave: Float, radioNave: Float, aspecto: Float) {
        golpeAhora = false
        esquivadasAhora = 0
        for (i in 0 until cantidad) xs[i] = mundoX[i] - desplazamiento
        for (i in 0 until cantidad) {
            if (resueltas[i]) continue
            val dx = (xs[i] - xJugador) * aspecto
            if (abs(dx) < RADIO_BALA + radioNave) {
                if (tocaLaBala(bajas[i], dx, yNave, radioNave) || tocaLaBala(altas[i], dx, yNave, radioNave)) {
                    if (!golpeadas[i]) golpeAhora = true
                    golpeadas[i] = true
                }
            }
            if (dx < -(RADIO_BALA + radioNave)) {
                resueltas[i] = true
                if (!golpeadas[i]) esquivadasAhora++
            }
        }
        quitarLasViejas()
    }

    private fun tocaLaBala(y: Float, dx: Float, yNave: Float, radioNave: Float): Boolean {
        if (y.isNaN()) return false
        return hypot(dx, y - yNave) < RADIO_BALA + radioNave
    }

    private fun quitarLasViejas() {
        var escritas = 0
        for (i in 0 until cantidad) {
            if (xs[i] < X_DE_RETIRO) continue
            if (escritas != i) copiar(i, escritas)
            escritas++
        }
        cantidad = escritas
    }

    fun quitar(i: Int) {
        for (k in i until cantidad - 1) copiar(k + 1, k)
        cantidad--
    }

    private fun copiar(de: Int, a: Int) {
        mundoX[a] = mundoX[de]
        xs[a] = xs[de]
        bajas[a] = bajas[de]
        altas[a] = altas[de]
        bandasBajas[a] = bandasBajas[de]
        bandasAltas[a] = bandasAltas[de]
        llegadas[a] = llegadas[de]
        resueltas[a] = resueltas[de]
        golpeadas[a] = golpeadas[de]
        formas[a] = formas[de]
        ids[a] = ids[de]
    }

    fun colocar(
        perfil: Perfil,
        desplazamiento: Float,
        velocidadDelMundo: Float,
        xJugador: Float,
        llegadaMs: Double,
        tiempoMs: Double,
        yNave: Float,
        velocidadVertical: Float,
        nivel: Float,
    ): Boolean {
        if (cantidad >= CAPACIDAD || perfil.cantidad < 2) return false
        val x = xJugador + ((llegadaMs - tiempoMs) / 1000.0).toFloat() * velocidadDelMundo
        if (x > X_MAXIMA_AL_NACER || x < X_MINIMA_AL_NACER) return false
        val previaPasada = llegadaPrevia.isNaN() || llegadaPrevia <= tiempoMs
        if (!previaPasada && llegadaMs - llegadaPrevia < MS_MINIMOS_ENTRE_COMPUERTAS) return false
        val desdeBaja = if (previaPasada) yNave else bandaPreviaBaja
        val desdeAlta = if (previaPasada) yNave else bandaPreviaAlta
        val segundos = ((llegadaMs - (if (previaPasada) tiempoMs else llegadaPrevia)) / 1000.0).toFloat()
        val alcance = FRACCION_DE_ALCANCE * velocidadVertical * (segundos - SEGUNDOS_DE_REACCION)
        if (alcance <= 0f) return false
        val suelo = perfil.sueloEn(x) + Ola.RADIO_GRANDE + MARGEN_DE_PARED
        val techo = perfil.techoEn(x) - Ola.RADIO_GRANDE - MARGEN_DE_PARED
        if (techo - suelo < BANDA_MINIMA) return false
        for (intento in 0 until INTENTOS) {
            val forma = if (intento == 0) elegirForma(nivel) else FORMA_PAR
            val c = suelo + (techo - suelo) * azar()
            val alta = if (forma == FORMA_PAR || forma == FORMA_ARRIBA) c + SEPARACION_DEL_HUECO else Float.NaN
            val baja = when (forma) {
                FORMA_PAR, FORMA_ABAJO -> c - SEPARACION_DEL_HUECO
                FORMA_APUNTADA -> yNave.coerceIn(suelo, techo)
                else -> Float.NaN
            }
            var bandaBaja = suelo
            var bandaAlta = techo
            if (!baja.isNaN()) if (baja <= c) bandaBaja = max(bandaBaja, baja + EXCLUSION) else bandaAlta = min(bandaAlta, baja - EXCLUSION)
            if (!alta.isNaN()) if (alta <= c) bandaBaja = max(bandaBaja, alta + EXCLUSION) else bandaAlta = min(bandaAlta, alta - EXCLUSION)
            if (c < bandaBaja || c > bandaAlta || bandaAlta - bandaBaja < BANDA_MINIMA) continue
            if (distanciaALaBanda(desdeBaja, bandaBaja, bandaAlta) > alcance || distanciaALaBanda(desdeAlta, bandaBaja, bandaAlta) > alcance) continue
            val i = cantidad++
            mundoX[i] = x + desplazamiento
            xs[i] = x
            bajas[i] = baja
            altas[i] = alta
            bandasBajas[i] = bandaBaja
            bandasAltas[i] = bandaAlta
            llegadas[i] = llegadaMs
            resueltas[i] = false
            golpeadas[i] = false
            formas[i] = forma
            ids[i] = siguienteId++
            llegadaPrevia = llegadaMs
            bandaPreviaBaja = bandaBaja
            bandaPreviaAlta = bandaAlta
            colocadas++
            return true
        }
        return false
    }

    private fun distanciaALaBanda(p: Float, baja: Float, alta: Float): Float = max(0f, max(baja - p, p - alta))

    private fun elegirForma(nivel: Float): Int {
        val r = azar()
        return when {
            nivel >= NIVEL_PARA_APUNTAR && r < PROBABILIDAD_DE_APUNTAR -> FORMA_APUNTADA
            r < PROBABILIDAD_DE_UNA -> if (azar() < 0.5f) FORMA_ARRIBA else FORMA_ABAJO
            else -> FORMA_PAR
        }
    }

    private fun azar(): Float {
        estado = estado xor (estado shl 13)
        estado = estado xor (estado ushr 17)
        estado = estado xor (estado shl 5)
        return (estado ushr 8) / 16777216f
    }

    companion object {
        const val CAPACIDAD = 8
        const val RADIO_BALA = 0.035f
        const val HOLGURA_DE_PASO = 0.06f
        const val EXCLUSION = RADIO_BALA + Ola.RADIO_GRANDE
        const val SEPARACION_DEL_HUECO = EXCLUSION + HOLGURA_DE_PASO
        const val MARGEN_DE_PARED = 0.01f
        const val BANDA_MINIMA = 2f * HOLGURA_DE_PASO
        const val MS_MINIMOS_ENTRE_COMPUERTAS = 1100.0
        const val FRACCION_DE_ALCANCE = 0.6f
        const val SEGUNDOS_DE_REACCION = 0.35f
        const val X_MAXIMA_AL_NACER = 0.98f
        const val X_MINIMA_AL_NACER = 0.6f
        const val X_DE_RETIRO = -0.1f
        const val MARGEN_X_DEL_OBJETIVO = 0.06f
        const val INTENTOS = 6
        const val NIVEL_PARA_APUNTAR = 0.5f
        const val PROBABILIDAD_DE_APUNTAR = 0.5f
        const val PROBABILIDAD_DE_UNA = 0.4f
        const val FORMA_PAR = 0
        const val FORMA_ARRIBA = 1
        const val FORMA_ABAJO = 2
        const val FORMA_APUNTADA = 3
    }
}
