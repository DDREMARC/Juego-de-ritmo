package com.dremarc.juegoderitmo

import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min

enum class FaseDePartida { CALMA, JUGANDO, TERMINADA }

class Partida(
    private val mundo: MundoLateral,
    val predictor: PredictorDeRitmo = PredictorDeRitmo(),
) {
    var fase = FaseDePartida.CALMA
        private set
    var vertices = VERTICES_INICIALES
        private set
    var esquivadas = 0
        private set
    var rachaActual = 0
        private set
    var mejorRacha = 0
        private set
    var segundosJugados = 0f
        private set
    var segundosDesdeElFinal = 0f
        private set
    var choqueAhora = false
        private set
    var esquivaAhora = false
        private set
    var jugador = 0f
        private set
    var tiempoMs = 0.0
        private set

    val invulnerable: Boolean
        get() = tiempoMs < invulnerableHastaMs

    var cantidadDeObstaculos = 0
        private set

    var destino = 0
        private set
    private var ultimoSaltoMs = Double.NEGATIVE_INFINITY
    private var invulnerableHastaMs = Double.NEGATIVE_INFINITY
    private var segundosEnCalma = 0f
    private var ultimaLlegadaMs = Double.NaN
    private var ultimaCreacionMs = Double.NEGATIVE_INFINITY
    private var energiaGraves = 0f
    private var energiaAgudos = 0f
    private var energiaMedios = 0f
    private var alturaSuavizada = Float.NaN
    private var ultimoHilo = -1
    private var repetidos = 0

    private val hilos = IntArray(MAXIMO_DE_OBSTACULOS)
    private val llegadas = DoubleArray(MAXIMO_DE_OBSTACULOS)
    private val resueltos = BooleanArray(MAXIMO_DE_OBSTACULOS)
    private val ids = IntArray(MAXIMO_DE_OBSTACULOS)
    private var siguienteId = 0

    fun hiloDelObstaculo(i: Int) = hilos[i]

    fun llegadaDelObstaculo(i: Int) = llegadas[i]

    fun resueltoElObstaculo(i: Int) = resueltos[i]

    fun idDelObstaculo(i: Int) = ids[i]

    fun xDelObstaculo(i: Int) = MundoLateral.X_JUGADOR + ((llegadas[i] - tiempoMs) / 1000.0).toFloat() * MundoLateral.VELOCIDAD

    fun alturaDelJugador(): Float = if (alturaSuavizada.isNaN()) objetivoDeAltura() else alturaSuavizada

    private fun objetivoDeAltura(): Float {
        val t = jugador * jugador * (3f - 2f * jugador)
        val abajo = mundo.inferior.alturaSuave(MundoLateral.X_JUGADOR)
        val arriba = mundo.superior.alturaSuave(MundoLateral.X_JUGADOR)
        return abajo + (arriba - abajo) * t
    }

    fun saltar() {
        if (fase == FaseDePartida.TERMINADA) return
        destino = 1 - destino
        ultimoSaltoMs = tiempoMs
    }

    fun reiniciar() {
        fase = FaseDePartida.CALMA
        vertices = VERTICES_INICIALES
        esquivadas = 0
        rachaActual = 0
        mejorRacha = 0
        segundosJugados = 0f
        segundosDesdeElFinal = 0f
        segundosEnCalma = 0f
        cantidadDeObstaculos = 0
        ultimaLlegadaMs = Double.NaN
        ultimaCreacionMs = Double.NEGATIVE_INFINITY
        invulnerableHastaMs = Double.NEGATIVE_INFINITY
        ultimoSaltoMs = Double.NEGATIVE_INFINITY
        ultimoHilo = -1
        repetidos = 0
        destino = 0
        jugador = 0f
        alturaSuavizada = Float.NaN
        energiaGraves = 0f
        energiaAgudos = 0f
        energiaMedios = 0f
        predictor.reiniciar()
    }

    fun avanzar(segundos: Float, activo: Boolean, subida: Float, golpe: Boolean) {
        choqueAhora = false
        esquivaAhora = false
        if (fase == FaseDePartida.TERMINADA) {
            segundosDesdeElFinal += segundos
            return
        }
        if (!activo || segundos <= 0f) return

        tiempoMs += segundos * 1000.0
        segundosJugados += segundos
        predictor.agregar(subida, tiempoMs)

        val paso = segundos / SEGUNDOS_DE_SALTO
        jugador = if (destino > jugador) min(destino.toFloat(), jugador + paso) else max(destino.toFloat(), jugador - paso)

        val ventana = max(0.5f, (predictor.periodoMs / 500.0).toFloat())
        val mezcla = 1f - exp(-segundos / ventana)
        energiaGraves += (mundo.alturaGraves - energiaGraves) * mezcla
        energiaAgudos += (mundo.alturaAgudos - energiaAgudos) * mezcla
        energiaMedios += (mundo.alturaMedios - energiaMedios) * mezcla
        val objetivo = objetivoDeAltura()
        alturaSuavizada = if (alturaSuavizada.isNaN()) objetivo else alturaSuavizada + (objetivo - alturaSuavizada) * (1f - exp(-segundos / SEGUNDOS_DE_ALTURA))

        if (fase == FaseDePartida.CALMA) {
            segundosEnCalma += segundos
            val ritmoListo = segundosEnCalma >= CALMA_MINIMA && predictor.confianza >= UMBRAL_DE_CONFIANZA
            if (ritmoListo || segundosEnCalma >= CALMA_MAXIMA) fase = FaseDePartida.JUGANDO
            return
        }

        val confiable = predictor.confianza >= UMBRAL_DE_CONFIANZA && predictor.periodoMs > 0.0
        if (confiable) ajustarLlegadas()
        crearObstaculos(confiable, golpe)
        resolver()
        limpiar()
    }

    private fun ajustarLlegadas() {
        val periodo = predictor.periodoMs
        for (i in 0 until cantidadDeObstaculos) {
            if (resueltos[i] || llegadas[i] - tiempoMs <= periodo) continue
            val ajustada = predictor.golpeMasCercano(llegadas[i])
            if (kotlin.math.abs(ajustada - llegadas[i]) >= periodo / 2) continue
            if (!separadoDeLosDemas(ajustada, MS_ENTRE_TOQUES, i)) continue
            if (llegadas[i] == ultimaLlegadaMs) ultimaLlegadaMs = ajustada
            llegadas[i] = ajustada
        }
    }

    private fun crearObstaculos(confiable: Boolean, golpe: Boolean) {
        if (cantidadDeObstaculos >= MAXIMO_DE_OBSTACULOS) return
        val viajeMs = (1.0 - MundoLateral.X_JUGADOR) / MundoLateral.VELOCIDAD * 1000.0
        if (confiable) {
            val periodo = predictor.periodoMs
            var llegada = if (ultimaLlegadaMs.isNaN()) {
                predictor.proximoGolpe(tiempoMs + viajeMs)
            } else {
                predictor.golpeMasCercano(ultimaLlegadaMs + TIEMPOS_ENTRE_OBSTACULOS * periodo)
            }
            if (llegada.isNaN()) return
            if (!ultimaLlegadaMs.isNaN()) {
                if (llegada - tiempoMs > viajeMs) return
                if (llegada < tiempoMs + viajeMs * 0.7) llegada = predictor.proximoGolpe(tiempoMs + viajeMs)
            }
            if (llegada.isNaN() || !separadoDeLosDemas(llegada, max(MS_ENTRE_TOQUES, periodo))) return
            crear(llegada)
        } else if (golpe && tiempoMs - ultimaCreacionMs >= MS_SIN_RITMO) {
            val llegada = tiempoMs + viajeMs
            if (separadoDeLosDemas(llegada, MS_ENTRE_TOQUES)) crear(llegada)
        }
    }

    private fun separadoDeLosDemas(llegada: Double, minimoMs: Double, ignorar: Int = -1): Boolean {
        if (ignorar < 0 && !ultimaLlegadaMs.isNaN() && llegada - ultimaLlegadaMs < minimoMs) return false
        for (i in 0 until cantidadDeObstaculos) {
            if (i != ignorar && !resueltos[i] && kotlin.math.abs(llegadas[i] - llegada) < minimoMs) return false
        }
        return true
    }

    private fun crear(llegada: Double) {
        var hilo = when {
            energiaMedios > energiaGraves && energiaMedios > energiaAgudos -> if (ultimoHilo == 0) 1 else 0
            energiaGraves >= energiaAgudos -> 0
            else -> 1
        }
        if (hilo == ultimoHilo && repetidos >= 2) hilo = 1 - hilo
        repetidos = if (hilo == ultimoHilo) repetidos + 1 else 1
        ultimoHilo = hilo
        hilos[cantidadDeObstaculos] = hilo
        llegadas[cantidadDeObstaculos] = llegada
        resueltos[cantidadDeObstaculos] = false
        ids[cantidadDeObstaculos] = siguienteId++
        cantidadDeObstaculos++
        ultimaLlegadaMs = llegada
        ultimaCreacionMs = tiempoMs
    }

    private fun resolver() {
        for (i in 0 until cantidadDeObstaculos) {
            if (resueltos[i] || llegadas[i] > tiempoMs) continue
            resueltos[i] = true
            val efectivo = if (jugador > 0.5f) 1 else 0
            if (efectivo == hilos[i]) {
                if (invulnerable) continue
                vertices--
                choqueAhora = true
                rachaActual = 0
                invulnerableHastaMs = tiempoMs + if (predictor.periodoMs > 0.0) min(MS_DE_INVULNERABILIDAD, 3 * predictor.periodoMs) else MS_DE_INVULNERABILIDAD
                if (vertices <= VERTICES_PARA_PERDER) {
                    fase = FaseDePartida.TERMINADA
                    segundosDesdeElFinal = 0f
                    return
                }
            } else {
                esquivadas++
                rachaActual++
                mejorRacha = max(mejorRacha, rachaActual)
                esquivaAhora = true
                if (tiempoMs - ultimoSaltoMs <= MS_DE_SALTO_CERCA && vertices < MAXIMO_DE_VERTICES) vertices++
            }
        }
    }

    private fun limpiar() {
        var escritos = 0
        for (i in 0 until cantidadDeObstaculos) {
            if (resueltos[i] && xDelObstaculo(i) < MundoLateral.X_JUGADOR - 0.15f) continue
            if (escritos != i) {
                hilos[escritos] = hilos[i]
                llegadas[escritos] = llegadas[i]
                resueltos[escritos] = resueltos[i]
                ids[escritos] = ids[i]
            }
            escritos++
        }
        cantidadDeObstaculos = escritos
    }

    companion object {
        const val VERTICES_INICIALES = 5
        const val MAXIMO_DE_VERTICES = 8
        const val VERTICES_PARA_PERDER = 2
        const val UMBRAL_DE_CONFIANZA = 0.35f
        const val TIEMPOS_ENTRE_OBSTACULOS = 4
        private const val MAXIMO_DE_OBSTACULOS = 12
        private const val SEGUNDOS_DE_SALTO = 0.12f
        private const val SEGUNDOS_DE_ALTURA = 0.06f
        private const val CALMA_MINIMA = 4f
        private const val CALMA_MAXIMA = 12f
        private const val MS_ENTRE_TOQUES = 300.0
        private const val MS_SIN_RITMO = 3500.0
        private const val MS_DE_INVULNERABILIDAD = 1500.0
        private const val MS_DE_SALTO_CERCA = 300.0
    }
}
