package com.dremarc.juegoderitmo

import kotlin.math.abs
import kotlin.math.min

class CalibradorDeSincronia {
    enum class Estado { IDLE, COLLECTING, DONE, FAILED }
    enum class Motivo { NONE, TOO_FEW, TOO_SPREAD, NO_RHYTHM, AMBIGUOUS, OUT_OF_RANGE, CHANGED, INCONSISTENT, OFF_BEAT, ALIAS_DE_PULSO, SIN_CAMBIO, CANCION_RAPIDA }

    var estado = Estado.IDLE
        private set
    var motivo = Motivo.NONE
        private set
    var toques = 0
        private set
    var proposedMs = 0
        private set
    var medianOffsetMs = 0.0
        private set
    var trimmedMeanMs = 0.0
        private set
    var spreadMs = 0.0
        private set
    var validTaps = 0
        private set
    var periodoDeLaCancionMs = 0.0
        private set

    private class Anillo {
        val datos = DoubleArray(CAPACIDAD_DE_GOLPES)
        var cabeza = 0
        var cuantos = 0

        fun limpiar() {
            cabeza = 0
            cuantos = 0
        }

        fun agregar(t: Double) {
            while (cuantos > 0 && datos[cabeza] < t - VENTANA_DE_GOLPES_MS) {
                cabeza = (cabeza + 1) % CAPACIDAD_DE_GOLPES
                cuantos--
            }
            if (cuantos == CAPACIDAD_DE_GOLPES) {
                cabeza = (cabeza + 1) % CAPACIDAD_DE_GOLPES
                cuantos--
            }
            datos[(cabeza + cuantos) % CAPACIDAD_DE_GOLPES] = t
            cuantos++
        }

        operator fun get(i: Int): Double = datos[(cabeza + i) % CAPACIDAD_DE_GOLPES]
    }

    private class Analisis {
        var mejor = 0.0
        var puntaje = 0.0
        var segundo = 0.0
        var globalFuera = false
        var puntajeGlobal = 0.0
        var candidatoGlobal = 0.0
    }

    private var actualMs = 0
    private val todos = Anillo()
    private val graves = Anillo()
    private val referencia = DoubleArray(CAPACIDAD_DE_GOLPES)
    private var cantidadDeReferencia = 0
    private val auxiliar = DoubleArray(CAPACIDAD_DE_GOLPES)
    private val bajos = DoubleArray(CAPACIDAD_DE_GOLPES)
    private var pulsoMs = 0.0
    private var periodoSugeridoMs = 0.0
    private val tiempos = DoubleArray(MAXIMO_DE_TOQUES)
    private val offsets = DoubleArray(MAXIMO_DE_TOQUES)
    private val orden = DoubleArray(MAXIMO_DE_TOQUES)
    private val todosLosToques = IntArray(MAXIMO_DE_TOQUES) { it }
    private var ultimoToqueMs = -1.0e18

    fun start(retrasoActualMs: Int) {
        actualMs = retrasoActualMs
        toques = 0
        motivo = Motivo.NONE
        validTaps = 0
        ultimoToqueMs = -1.0e18
        estado = Estado.COLLECTING
    }

    fun reiniciar() {
        estado = Estado.IDLE
        motivo = Motivo.NONE
        toques = 0
        validTaps = 0
        todos.limpiar()
        graves.limpiar()
        cantidadDeReferencia = 0
        periodoSugeridoMs = 0.0
        periodoDeLaCancionMs = 0.0
        proposedMs = 0
        medianOffsetMs = 0.0
        trimmedMeanMs = 0.0
        spreadMs = 0.0
        ultimoToqueMs = -1.0e18
    }

    fun fijarTempo(periodoMs: Double) {
        periodoSugeridoMs = if (periodoMs in PERIODO_MINIMO_MS..PERIODO_MAXIMO_MS) periodoMs else 0.0
    }

    fun hit(timeMs: Double, esDeGraves: Boolean = false) {
        todos.agregar(timeMs)
        if (esDeGraves) graves.agregar(timeMs)
    }

    fun tap(timeMs: Double) {
        if (estado != Estado.COLLECTING) return
        if (timeMs - ultimoToqueMs < SEPARACION_MINIMA_DE_TOQUES_MS) return
        ultimoToqueMs = timeMs
        tiempos[toques] = timeMs
        toques++
        if (toques >= TOQUES_NECESARIOS) resolver()
    }

    private fun armarReferencia(): Motivo {
        cantidadDeReferencia = 0
        periodoDeLaCancionMs = 0.0
        pulsoMs = periodoSugeridoMs
        if (pulsoMs <= 0.0 && todos.cuantos >= MINIMO_DE_GOLPES) {
            for (i in 0 until todos.cuantos) auxiliar[i] = todos[i]
            pulsoMs = estimarPeriodo(auxiliar, todos.cuantos)
        }
        if (graves.cuantos >= MINIMO_DE_GOLPES) {
            var nb = 0
            var ultimo = -1.0e18
            for (i in 0 until graves.cuantos) {
                val t = graves[i]
                if (t - ultimo >= SEPARACION_DE_GRAVES_MS) {
                    bajos[nb++] = t
                    ultimo = t
                }
            }
            if (nb >= MINIMO_DE_GOLPES) {
                var p = estimarPeriodo(bajos, nb)
                if (p <= 0.0) p = periodoSugeridoMs
                if (p <= 0.0) return Motivo.NO_RHYTHM
                if (periodoSugeridoMs <= 0.0 && pulsoMs > 0.0 && !sonMultiplos(p, pulsoMs)) pulsoMs = p
                if (pulsoMs > 0.0) {
                    val faseDeBajos = faseDeCuadricula(bajos, nb, pulsoMs)
                    if (faseDeBajos.isNaN()) return Motivo.AMBIGUOUS
                    if (todos.cuantos >= MINIMO_DE_GOLPES) {
                        for (i in 0 until todos.cuantos) auxiliar[i] = todos[i]
                        val faseGlobal = faseDeCuadricula(auxiliar, todos.cuantos, pulsoMs)
                        if (!faseGlobal.isNaN() && abs(desvioDeFase(faseDeBajos, faseGlobal, pulsoMs)) > TOLERANCIA_DE_CUADRICULA_MS) return Motivo.AMBIGUOUS
                    }
                }
                periodoDeLaCancionMs = p
                for (i in 0 until nb) referencia[i] = bajos[i]
                cantidadDeReferencia = nb
                return Motivo.NONE
            }
        }
        val n = todos.cuantos
        if (n < MINIMO_DE_GOLPES) return Motivo.NO_RHYTHM
        for (i in 0 until n) auxiliar[i] = todos[i]
        var p = pulsoMs
        if (p <= 0.0) p = estimarPeriodo(auxiliar, n)
        if (p <= 0.0) return Motivo.NO_RHYTHM
        periodoDeLaCancionMs = p
        if (!armarCuadricula(auxiliar, n, p)) return Motivo.AMBIGUOUS
        return if (cantidadDeReferencia >= MINIMO_DE_GOLPES) Motivo.NONE else Motivo.NO_RHYTHM
    }

    private fun sonMultiplos(a: Double, b: Double): Boolean {
        val razon = maxOf(a, b) / minOf(a, b)
        return abs(razon - Math.round(razon)) <= TOLERANCIA_DE_TEMPO * razon
    }

    private fun estimarPeriodo(a: DoubleArray, n: Int): Double {
        val bines = (2 * PERIODO_MAXIMO_MS / MS_POR_BIN).toInt() + 2
        val hist = FloatArray(bines)
        for (i in 0 until n) {
            for (j in i + 1 until n) {
                val dt = a[j] - a[i]
                if (dt < PERIODO_MINIMO_MS * 0.9) continue
                val b = (dt / MS_POR_BIN).toInt()
                if (b >= bines) break
                hist[b] += 1f
            }
        }
        val desde = (PERIODO_MINIMO_MS / MS_POR_BIN).toInt()
        val hasta = (PERIODO_MAXIMO_MS / MS_POR_BIN).toInt()
        var mejor = -1
        var mejorPuntaje = 0f
        var suma = 0f
        var cuenta = 0
        for (b in desde..hasta) {
            val p = suavizado(hist, b) + 0.5f * suavizado(hist, b * 2)
            suma += p
            cuenta++
            if (p > mejorPuntaje) {
                mejorPuntaje = p
                mejor = b
            }
        }
        if (mejor < 0 || cuenta == 0) return 0.0
        for (k in 4 downTo 2) {
            val sub = Math.round(mejor.toDouble() / k).toInt()
            if (sub < desde) continue
            val ps = suavizado(hist, sub) + 0.5f * suavizado(hist, sub * 2)
            if (ps >= mejorPuntaje * FRACCION_DE_SUBMULTIPLO) {
                mejor = sub
                mejorPuntaje = ps
                break
            }
        }
        val media = suma / cuenta
        if (mejorPuntaje < MINIMO_DE_VOTOS || mejorPuntaje < media * RAZON_MINIMA_DE_PERIODO) return 0.0
        val centro = mejor * MS_POR_BIN + MS_POR_BIN / 2.0
        var s = 0.0
        var c = 0
        for (i in 0 until n) {
            for (j in i + 1 until n) {
                val dt = a[j] - a[i]
                if (dt > centro * 1.06) break
                if (dt >= centro * 0.94) {
                    s += dt
                    c++
                }
            }
        }
        return if (c > 0) s / c else centro
    }

    private fun suavizado(h: FloatArray, b: Int): Float {
        if (b < 3 || b >= h.size - 3) return 0f
        return h[b - 3] + h[b + 3] + 2f * (h[b - 2] + h[b + 2]) + 3f * (h[b - 1] + h[b + 1]) + 4f * h[b]
    }

    private fun desvioDeFase(t: Double, fase: Double, p: Double): Double {
        var d = (t - fase) % p
        if (d < 0) d += p
        if (d > p / 2) d -= p
        return d
    }

    private fun faseDeCuadricula(a: DoubleArray, n: Int, p: Double): Double {
        var mejorFase = a[0]
        var mejorCuenta = -1
        for (i in 0 until n) {
            var cuenta = 0
            for (j in 0 until n) if (abs(desvioDeFase(a[j], a[i], p)) <= TOLERANCIA_DE_CUADRICULA_MS) cuenta++
            if (cuenta > mejorCuenta) {
                mejorCuenta = cuenta
                mejorFase = a[i]
            }
        }
        var suma = 0.0
        var cuantos = 0
        for (j in 0 until n) {
            val d = desvioDeFase(a[j], mejorFase, p)
            if (abs(d) <= TOLERANCIA_DE_CUADRICULA_MS) {
                suma += d
                cuantos++
            }
        }
        val fase = mejorFase + suma / cuantos
        var rival = 0
        for (i in 0 until n) {
            if (abs(desvioDeFase(a[i], fase, p)) <= 2 * TOLERANCIA_DE_CUADRICULA_MS) continue
            var cuenta = 0
            for (j in 0 until n) if (abs(desvioDeFase(a[j], a[i], p)) <= TOLERANCIA_DE_CUADRICULA_MS) cuenta++
            if (cuenta > rival) rival = cuenta
        }
        return if (rival >= mejorCuenta * FRACCION_DE_FASE_RIVAL) Double.NaN else fase
    }

    private fun llenarReferenciaDeCuadricula(a: DoubleArray, n: Int, fase: Double, p: Double) {
        var celdaActual = Long.MIN_VALUE
        var desvioActual = 0.0
        for (j in 0 until n) {
            val x = (a[j] - fase) / p
            val celda = Math.round(x)
            val desvio = (x - celda) * p
            if (abs(desvio) > TOLERANCIA_DE_CUADRICULA_MS) continue
            if (celda == celdaActual) {
                if (abs(desvio) < abs(desvioActual)) {
                    referencia[cantidadDeReferencia - 1] = a[j]
                    desvioActual = desvio
                }
            } else {
                referencia[cantidadDeReferencia++] = a[j]
                celdaActual = celda
                desvioActual = desvio
            }
        }
    }

    private fun armarCuadricula(a: DoubleArray, n: Int, p: Double): Boolean {
        val fase = faseDeCuadricula(a, n, p)
        if (fase.isNaN()) return false
        llenarReferenciaDeCuadricula(a, n, fase, p)
        return true
    }

    private fun distanciaMinima(x: Double): Double {
        var lo = 0
        var hi = cantidadDeReferencia
        while (lo < hi) {
            val mid = (lo + hi) ushr 1
            if (referencia[mid] < x) lo = mid + 1 else hi = mid
        }
        var mejor = RADIO_DE_BUSQUEDA_MS
        if (lo < cantidadDeReferencia) mejor = min(mejor, referencia[lo] - x)
        if (lo > 0) mejor = min(mejor, x - referencia[lo - 1])
        return mejor
    }

    private fun puntaje(retraso: Double, sel: IntArray, m: Int): Double {
        val desplazamiento = retraso - actualMs
        var suma = 0.0
        for (s in 0 until m) suma += distanciaMinima(tiempos[sel[s]] - desplazamiento)
        return suma
    }

    private fun elegible(c: Double): Boolean = c >= 0.0 && c <= MAXIMO_RETRASO_MS

    private fun analizar(sel: IntArray, m: Int, candidatos: DoubleArray, puntajes: DoubleArray, r: Analisis, centro: Double = Double.NaN) {
        val pasos = candidatos.size
        var mejorE = -1
        var mejorG = 0
        for (c in 0 until pasos) {
            puntajes[c] = puntaje(candidatos[c], sel, m)
            if (puntajes[c] < puntajes[mejorG]) mejorG = c
            val dentro = centro.isNaN() || abs(candidatos[c] - centro) <= RADIO_ALREDEDOR_DEL_CENTRO_MS
            if (dentro && elegible(candidatos[c]) && (mejorE < 0 || puntajes[c] < puntajes[mejorE] ||
                    (puntajes[c] == puntajes[mejorE] && abs(candidatos[c] - actualMs) < abs(candidatos[mejorE] - actualMs)))) mejorE = c
        }
        if (mejorE < 0) mejorE = 0
        r.mejor = candidatos[mejorE]
        r.puntaje = puntajes[mejorE]
        var segundo = Double.MAX_VALUE
        for (c in 0 until pasos) {
            if (!elegible(candidatos[c]) || abs(candidatos[c] - r.mejor) <= SEPARACION_AMBIGUA_MINIMA_MS) continue
            if (puntajes[c] < segundo) segundo = puntajes[c]
        }
        r.segundo = segundo
        r.puntajeGlobal = puntajes[mejorG]
        r.globalFuera = !elegible(candidatos[mejorG])
        r.candidatoGlobal = candidatos[mejorG]
    }

    private fun asignar(sel: IntArray, m: Int, retraso: Double): Int {
        val desplazamiento = retraso - actualMs
        var n = 0
        for (s in 0 until m) {
            val t = tiempos[sel[s]]
            var mejor = RADIO_DE_ASIGNACION_MS
            var hallado = Double.NaN
            var lo = 0
            var hi = cantidadDeReferencia
            val x = t - desplazamiento
            while (lo < hi) {
                val mid = (lo + hi) ushr 1
                if (referencia[mid] < x) lo = mid + 1 else hi = mid
            }
            for (k in intArrayOf(lo - 1, lo)) {
                if (k < 0 || k >= cantidadDeReferencia) continue
                val d = abs(x - referencia[k])
                if (d <= mejor) {
                    mejor = d
                    hallado = t - referencia[k]
                }
            }
            if (!hallado.isNaN()) {
                offsets[n] = hallado
                n++
            }
        }
        return n
    }

    private fun ordenar(n: Int) {
        for (i in 1 until n) {
            val v = orden[i]
            var j = i - 1
            while (j >= 0 && orden[j] > v) {
                orden[j + 1] = orden[j]
                j--
            }
            orden[j + 1] = v
        }
    }

    private fun medianaDeOrden(n: Int): Double =
        if (n % 2 == 1) orden[n / 2] else (orden[n / 2 - 1] + orden[n / 2]) * 0.5

    private fun medianaDeOffsets(n: Int): Double {
        for (i in 0 until n) orden[i] = offsets[i]
        ordenar(n)
        return medianaDeOrden(n)
    }

    private fun medianaDeLaMitad(sel: IntArray, m: Int, candidatos: DoubleArray, puntajes: DoubleArray, a: Analisis, centro: Double): Double {
        analizar(sel, m, candidatos, puntajes, a, centro)
        val n = asignar(sel, m, a.mejor)
        if (n < MINIMO_DE_TOQUES_POR_MITAD) return Double.NaN
        return medianaDeOffsets(n)
    }

    private var intervaloDeToquesMs = 0.0

    private fun centroDeAlias(distancia: Double): Double {
        val d = abs(distancia)
        val signo = if (distancia < 0) -1.0 else 1.0
        for (per in doubleArrayOf(intervaloDeToquesMs, periodoDeLaCancionMs)) {
            if (per <= 0.0) continue
            for (k in 1..ALIAS_MULTIPLOS) if (abs(d - k * per) <= SEPARACION_AMBIGUA_MINIMA_MS) return signo * k * per
        }
        if (pulsoMs > 0.0) {
            if (abs(d - pulsoMs) <= SEPARACION_AMBIGUA_MINIMA_MS) return signo * pulsoMs
            if (abs(d - pulsoMs * 0.5) <= SEPARACION_AMBIGUA_MINIMA_MS) return signo * pulsoMs * 0.5
        }
        return Double.NaN
    }

    private fun esAlias(distancia: Double): Boolean = !centroDeAlias(distancia).isNaN()

    private fun enRangoHolgado(c: Double): Boolean = c >= -HOLGURA_DE_ALIAS_MS && c <= MAXIMO_RETRASO_MS + HOLGURA_DE_ALIAS_MS

    private fun esAliasPosible(distancia: Double, mejor: Double): Boolean {
        val centro = centroDeAlias(distancia)
        return !centro.isNaN() && enRangoHolgado(mejor + centro)
    }

    private fun veredictoDeMargen(a: Analisis, m: Int, candidatos: DoubleArray, puntajes: DoubleArray): Motivo {
        var falla = false
        var rivalNoAlias = false
        for (c in candidatos.indices) {
            if (!enRangoHolgado(candidatos[c])) continue
            val d = candidatos[c] - a.mejor
            if (abs(d) <= SEPARACION_AMBIGUA_MINIMA_MS) continue
            if (!elegible(candidatos[c]) && !esAliasPosible(d, a.mejor)) continue
            val brecha = puntajes[c] - a.puntaje
            if (esAlias(d)) {
                val minimo = if (esAliasPosible(d, a.mejor)) MARGEN_CONTRA_ALIAS_POR_TOQUE_MS else MARGEN_POR_TOQUE_MS
                if (brecha < minimo * m) falla = true
            } else if (brecha < MARGEN_POR_TOQUE_MS * m) {
                rivalNoAlias = true
            }
        }
        if (rivalNoAlias) return Motivo.AMBIGUOUS
        if (!falla) return Motivo.NONE
        if (abs(a.mejor - actualMs) <= TOLERANCIA_SIN_CAMBIO_MS) return Motivo.SIN_CAMBIO
        return if (contarDeADosAyuda()) Motivo.ALIAS_DE_PULSO else Motivo.CANCION_RAPIDA
    }

    private fun contarDeADosAyuda(): Boolean {
        val p = periodoDeLaCancionMs
        if (p <= 0.0) return false
        if (intervaloDeToquesMs >= RAZON_DE_CUENTA_DE_A_DOS * p) return false
        if (pulsoMs > 0.0 && p <= pulsoMs * RAZON_DE_BAJOS_EN_CADA_PULSO) return false
        return true
    }

    private fun calcularIntervaloDeToques() {
        val n = toques - 1
        for (i in 0 until n) orden[i] = tiempos[i + 1] - tiempos[i]
        ordenar(n)
        intervaloDeToquesMs = medianaDeOrden(n)
    }

    private fun toquesCoincidenConElTempo(): Boolean {
        val p = periodoDeLaCancionMs
        for (razon in RAZONES_DE_TEMPO) {
            if (abs(intervaloDeToquesMs / (p * razon) - 1.0) <= TOLERANCIA_DE_TEMPO) return true
        }
        return false
    }

    private fun resolver() {
        val m = toques
        val ultimo = m >= MAXIMO_DE_TOQUES
        proposedMs = actualMs
        val referenciaLista = armarReferencia()
        if (referenciaLista != Motivo.NONE) {
            terminarConFallo(true, referenciaLista)
            return
        }
        calcularIntervaloDeToques()
        val margenDeBusqueda = maxOf(MARGEN_DE_BUSQUEDA_MS, minOf(pulsoMs, MAXIMO_MARGEN_DE_BUSQUEDA_MS) + HOLGURA_DE_ALIAS_MS)
        val pasos = ((MAXIMO_RETRASO_MS + 2 * margenDeBusqueda) / PASO_DE_BUSQUEDA_MS).toInt() + 1
        val candidatos = DoubleArray(pasos) { -margenDeBusqueda + it * PASO_DE_BUSQUEDA_MS }
        val puntajes = DoubleArray(pasos)
        val completo = Analisis()
        analizar(todosLosToques, m, candidatos, puntajes, completo)
        val margenCompleto = MARGEN_POR_TOQUE_MS * m
        val desplazamiento = completo.mejor
        if (completo.globalFuera && completo.puntaje - completo.puntajeGlobal >= margenCompleto) {
            terminarConFallo(ultimo, Motivo.OUT_OF_RANGE)
            return
        }
        val n = asignar(todosLosToques, m, desplazamiento)
        validTaps = n
        if (n < MINIMO_DE_TOQUES_VALIDOS) {
            terminarConFallo(ultimo, Motivo.TOO_FEW)
            return
        }
        val mediana = medianaDeOffsets(n)
        for (i in 0 until n) orden[i] = abs(offsets[i] - mediana)
        ordenar(n)
        val mad = medianaDeOrden(n) * ESCALA_DE_MAD
        for (i in 0 until n) orden[i] = abs(offsets[i] - mediana)
        val descartar = minOf(TOQUES_DESCARTADOS, n - 1)
        var suma = 0.0
        var cuenta = 0
        for (i in 0 until n) {
            var mayores = 0
            for (j in 0 until n) if (orden[j] > orden[i] || (orden[j] == orden[i] && j < i)) mayores++
            if (mayores >= descartar) {
                suma += offsets[i]
                cuenta++
            }
        }
        medianOffsetMs = mediana
        trimmedMeanMs = if (cuenta > 0) suma / cuenta else mediana
        spreadMs = mad
        val propuesto = actualMs + mediana
        if (mad > MAXIMA_DISPERSION_MS) {
            terminarConFallo(ultimo, Motivo.TOO_SPREAD)
            return
        }
        if (!toquesCoincidenConElTempo()) {
            terminarConFallo(ultimo, Motivo.OFF_BEAT)
            return
        }
        val veredicto = veredictoDeMargen(completo, m, candidatos, puntajes)
        if (veredicto != Motivo.NONE) {
            terminarConFallo(ultimo, veredicto)
            return
        }
        if (intervaloDeToquesMs >= 2 * PERIODO_MINIMO_MS && completo.mejor >= intervaloDeToquesMs * 0.5 - HOLGURA_DE_ALIAS_MS) {
            terminarConFallo(true, Motivo.AMBIGUOUS)
            return
        }
        if (pulsoMs > 0.0 && abs(intervaloDeToquesMs / pulsoMs - 2.0) <= TOLERANCIA_DE_DOBLE_PULSO &&
            (enRangoHolgado(completo.mejor - pulsoMs) || enRangoHolgado(completo.mejor + pulsoMs))) {
            terminarConFallo(ultimo, Motivo.AMBIGUOUS)
            return
        }
        val a = Analisis()
        val seleccion = IntArray(m / 2)
        val mitades = Array(2) { DoubleArray(2) }
        var particionesConEvidencia = 0
        val lejos = abs(propuesto - actualMs) > MAXIMA_DIFERENCIA_PLAUSIBLE_MS
        val tolerancia = if (lejos) TOLERANCIA_ESTRECHA_ENTRE_MITADES_MS else maxOf(TOLERANCIA_ENTRE_MITADES_MS, minOf(MAXIMA_TOLERANCIA_ENTRE_MITADES_MS, FACTOR_DE_MAD_ENTRE_MITADES * mad))
        val toleranciaMediana = maxOf(TOLERANCIA_ENTRE_MITADES_MS, minOf(MAXIMA_TOLERANCIA_ENTRE_MITADES_MS, FACTOR_DE_MAD_ENTRE_MITADES * mad))
        for (particion in 0 until 2) {
            var completa = true
            for (lado in 0 until 2) {
                for (s in seleccion.indices) {
                    seleccion[s] = if (particion == 0) lado * seleccion.size + s else 2 * s + lado
                }
                val mediaMitad = medianaDeLaMitad(seleccion, seleccion.size, candidatos, puntajes, a, completo.mejor)
                if (mediaMitad.isNaN()) {
                    completa = false
                    continue
                }
                val vm = veredictoDeMargen(a, seleccion.size, candidatos, puntajes)
                if (vm != Motivo.NONE) {
                    terminarConFallo(ultimo, vm)
                    return
                }
                mitades[particion][lado] = mediaMitad
            }
            if (!completa) {
                if (particion == 0) {
                    terminarConFallo(ultimo, Motivo.TOO_FEW)
                    return
                }
                continue
            }
            particionesConEvidencia++
            if (abs(mitades[particion][0] - mitades[particion][1]) > tolerancia) {
                terminarConFallo(ultimo, Motivo.INCONSISTENT)
                return
            }
            for (lado in 0 until 2) {
                if (abs(mitades[particion][lado] - mediana) > toleranciaMediana) {
                    terminarConFallo(ultimo, Motivo.INCONSISTENT)
                    return
                }
            }
        }
        if (particionesConEvidencia < 1) {
            terminarConFallo(ultimo, Motivo.TOO_FEW)
            return
        }
        if (propuesto < 0.0 || propuesto > MAXIMO_RETRASO_MS) {
            terminarConFallo(ultimo, Motivo.OUT_OF_RANGE)
            return
        }
        proposedMs = Math.round(propuesto).toInt()
        motivo = Motivo.NONE
        estado = Estado.DONE
    }

    private fun terminarConFallo(ultimo: Boolean, m: Motivo) {
        if (!ultimo && (m == Motivo.TOO_FEW || m == Motivo.AMBIGUOUS || m == Motivo.INCONSISTENT || m == Motivo.TOO_SPREAD)) return
        fallar(m)
    }

    fun invalidar() {
        if (estado == Estado.COLLECTING || estado == Estado.DONE) fallar(Motivo.CHANGED)
    }

    private fun fallar(m: Motivo) {
        motivo = m
        estado = Estado.FAILED
    }

    companion object {
        const val TOQUES_NECESARIOS = 16
        const val MAXIMO_DE_TOQUES = 24
        const val MINIMO_DE_TOQUES_VALIDOS = 8
        const val MINIMO_DE_TOQUES_POR_MITAD = 4
        const val TOQUES_DESCARTADOS = 3
        const val RADIO_DE_BUSQUEDA_MS = 150.0
        const val RADIO_DE_ASIGNACION_MS = 150.0
        const val RADIO_ALREDEDOR_DEL_CENTRO_MS = 200.0
        const val MAXIMA_DISPERSION_MS = 60.0
        const val MAXIMO_RETRASO_MS = 600
        const val VENTANA_DE_GOLPES_MS = 20000.0
        const val CAPACIDAD_DE_GOLPES = 256
        const val MINIMO_DE_GOLPES = 8
        const val SEPARACION_MINIMA_DE_TOQUES_MS = 80.0
        const val MARGEN_DE_BUSQUEDA_MS = 300.0
        const val MAXIMO_MARGEN_DE_BUSQUEDA_MS = 1000.0
        const val PASO_DE_BUSQUEDA_MS = 5.0
        const val SEPARACION_AMBIGUA_MINIMA_MS = 40.0
        const val MARGEN_POR_TOQUE_MS = 12.0
        const val MARGEN_CONTRA_ALIAS_POR_TOQUE_MS = 40.0
        const val ALIAS_MULTIPLOS = 3
        const val TOLERANCIA_SIN_CAMBIO_MS = 40.0
        const val TOLERANCIA_ENTRE_MITADES_MS = 35.0
        const val MAXIMA_TOLERANCIA_ENTRE_MITADES_MS = 60.0
        const val FACTOR_DE_MAD_ENTRE_MITADES = 1.5
        const val TOLERANCIA_ESTRECHA_ENTRE_MITADES_MS = 20.0
        const val MAXIMA_DIFERENCIA_PLAUSIBLE_MS = 350.0
        const val TOLERANCIA_DE_TEMPO = 0.08
        const val TOLERANCIA_DE_DOBLE_PULSO = 0.16
        const val HOLGURA_DE_ALIAS_MS = 50.0
        const val SEPARACION_DE_GRAVES_MS = 200.0
        const val TOLERANCIA_DE_CUADRICULA_MS = 35.0
        const val PERIODO_MINIMO_MS = 280.0
        const val PERIODO_MAXIMO_MS = 1600.0
        private const val FRACCION_DE_SUBMULTIPLO = 0.6f
        private const val FRACCION_DE_FASE_RIVAL = 0.6
        private const val MS_POR_BIN = 10.0
        private const val MINIMO_DE_VOTOS = 4f
        private const val RAZON_MINIMA_DE_PERIODO = 2.5f
        private val RAZONES_DE_TEMPO = doubleArrayOf(0.5, 1.0, 2.0)
        private const val RAZON_DE_CUENTA_DE_A_DOS = 1.6
        private const val RAZON_DE_BAJOS_EN_CADA_PULSO = 1.3
        private const val ESCALA_DE_MAD = 1.4826
    }
}
