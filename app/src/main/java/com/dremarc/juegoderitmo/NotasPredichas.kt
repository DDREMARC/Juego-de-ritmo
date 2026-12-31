package com.dremarc.juegoderitmo

import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min

class NotaPredicha {
    var tecla = 0
        internal set
    var apareceMs = 0.0
        internal set
    var objetivoMs = 0.0
        internal set
    var predichoMs = 0.0
        internal set
    var realMs = Double.NaN
        internal set
    var estado = PENDIENTE
        internal set
    internal var viva = false

    val duracionDeCaidaMs: Double get() = predichoMs - apareceMs

    companion object {
        const val PENDIENTE = 0
        const val CONFIRMADA = 1
        const val FALLIDA = 2
    }
}

class NotasPredichas {
    var bpm = 0.0
        private set
    var confianzaDeTempo = 0f
        private set
    var duracionDeCaidaS = DURACION_NEUTRA
        private set

    var pocoGrave = 0f

    val factorDeVelocidad: Float get() = (DURACION_NEUTRA / duracionDeCaidaS).toFloat()

    var emitidas = 0
        private set
    var confirmadas = 0
        private set
    var falladas = 0
        private set

    var alResolver: ((NotaPredicha) -> Unit)? = null

    var cantidadVisible = 0
        private set

    private val pool = Array(CAPACIDAD_DE_NOTAS) { NotaPredicha() }
    private val visibles = arrayOfNulls<NotaPredicha>(CAPACIDAD_DE_NOTAS)

    private val global = DoubleArray(CAPACIDAD_GLOBAL)
    private var globalInicio = 0
    private var globalCantidad = 0

    private val hist = FloatArray(BINES_DE_HISTOGRAMA)
    private val teclaHoras = Array(TECLAS) { DoubleArray(CAPACIDAD_POR_TECLA) }
    private val teclaCantidad = IntArray(TECLAS)
    private val largas = Array(TECLAS) { DoubleArray(CAPACIDAD_LARGA) }
    private val largaCantidad = IntArray(TECLAS)
    private val rejilla = BooleanArray(TECLAS)
    private val preferencia = FloatArray(BIN_MAXIMO - BIN_MINIMO + 1) { i ->
        val x = ln(60000.0 / ((i + BIN_MINIMO) * MS_POR_BIN + MS_POR_BIN / 2.0) / BPM_PREFERIDO) / ANCHO_DE_PREFERENCIA
        exp(-0.5 * x * x).toFloat()
    }
    private val ciclo = DoubleArray(TECLAS)
    private val ultimoObjetivo = DoubleArray(TECLAS) { Double.NEGATIVE_INFINITY }
    private val fallosSeguidos = IntArray(TECLAS)
    private val evaluacionesFallidas = IntArray(TECLAS)
    private val calidad = FloatArray(TECLAS)
    private val exito = FloatArray(TECLAS) { EXITO_INICIAL }
    private var cadenciaMs = CUADRO_NOMINAL_MS

    private var periodoMs = 0.0
    private var ultimoTempoMs = Double.NEGATIVE_INFINITY
    private var ultimaHora = Double.NEGATIVE_INFINITY
    private var ultimaCapturaMs = Double.NEGATIVE_INFINITY
    private var votosDeCambio = 0
    private var silencioDesdeMs = Double.NaN

    fun nota(i: Int): NotaPredicha = visibles[i]!!

    fun sembrarTempo(bpmGuardado: Double) {
        if (periodoMs > 0.0 || bpmGuardado <= 0.0) return
        periodoMs = 60000.0 / bpmGuardado
        bpm = bpmGuardado
    }

    fun reiniciar() {
        for (n in pool) n.viva = false
        globalInicio = 0
        globalCantidad = 0
        teclaCantidad.fill(0)
        largaCantidad.fill(0)
        rejilla.fill(false)
        ciclo.fill(0.0)
        ultimoObjetivo.fill(Double.NEGATIVE_INFINITY)
        fallosSeguidos.fill(0)
        evaluacionesFallidas.fill(0)
        calidad.fill(0f)
        exito.fill(EXITO_INICIAL)
        cadenciaMs = CUADRO_NOMINAL_MS
        periodoMs = 0.0
        bpm = 0.0
        confianzaDeTempo = 0f
        duracionDeCaidaS = DURACION_NEUTRA
        ultimoTempoMs = Double.NEGATIVE_INFINITY
        ultimaHora = Double.NEGATIVE_INFINITY
        ultimaCapturaMs = Double.NEGATIVE_INFINITY
        votosDeCambio = 0
        silencioDesdeMs = Double.NaN
        emitidas = 0
        confirmadas = 0
        falladas = 0
        cantidadVisible = 0
    }

    fun avanzar(tMs: Double, golpes: BooleanArray, niveles: FloatArray, lider: Int, capturaNueva: Boolean = true) {
        if (tMs < ultimaHora - 500.0) reiniciar()
        val dtS = if (ultimaHora == Double.NEGATIVE_INFINITY) 0.0 else (tMs - ultimaHora) / 1000.0
        ultimaHora = tMs
        if (capturaNueva) {
            val dtCaptura = tMs - ultimaCapturaMs
            ultimaCapturaMs = tMs
            if (dtCaptura > 5.0 && dtCaptura < 100.0) cadenciaMs += (dtCaptura - cadenciaMs) * 0.1
        }

        controlarSilencio(tMs, niveles)

        var hubo = false
        for (k in 0 until TECLAS) {
            if (!golpes[k]) continue
            val n = teclaCantidad[k]
            if (n > 0 && tMs - teclaHoras[k][n - 1] < REFRACTARIO_MS) continue
            resolverConGolpe(k, tMs)
            agregarEnTecla(k, tMs)
            agregarLarga(k, tMs)
            evaluarCerrojo(k, tMs)
            hubo = true
        }
        if (hubo) agregarGlobal(tMs)

        if (tMs - ultimoTempoMs >= PERIODO_DE_ESTIMACION_MS) {
            ultimoTempoMs = tMs
            estimarTempo(tMs)
        }

        caducarNotas(tMs)
        suavizarDuracion(dtS)
        val l = if (lider in 0 until TECLAS) lider else 0
        emitir(l, tMs)
        reconstruirVisibles(l)
    }

    private fun controlarSilencio(tMs: Double, niveles: FloatArray) {
        var m = 0f
        for (k in 0 until TECLAS) if (niveles[k] > m) m = niveles[k]
        if (m >= NIVEL_DE_SILENCIO) {
            silencioDesdeMs = Double.NaN
            return
        }
        if (silencioDesdeMs.isNaN()) silencioDesdeMs = tMs
        if (tMs - silencioDesdeMs >= SILENCIO_PARA_OLVIDAR_MS) {
            globalCantidad = 0
            teclaCantidad.fill(0)
            largaCantidad.fill(0)
            rejilla.fill(false)
            ciclo.fill(0.0)
            fallosSeguidos.fill(0)
            evaluacionesFallidas.fill(0)
            calidad.fill(0f)
            exito.fill(EXITO_INICIAL)
            periodoMs = 0.0
            bpm = 0.0
            confianzaDeTempo = 0f
            silencioDesdeMs = tMs
        }
    }

    private fun agregarEnTecla(k: Int, t: Double) {
        val a = teclaHoras[k]
        var n = teclaCantidad[k]
        var quitar = 0
        while (quitar < n && t - a[quitar] > MEMORIA_POR_TECLA_MS) quitar++
        if (n - quitar >= CAPACIDAD_POR_TECLA) quitar = n - CAPACIDAD_POR_TECLA + 1
        if (quitar > 0) {
            System.arraycopy(a, quitar, a, 0, n - quitar)
            n -= quitar
        }
        a[n] = t
        teclaCantidad[k] = n + 1
    }

    private fun agregarLarga(k: Int, t: Double) {
        val a = largas[k]
        var n = largaCantidad[k]
        if (n > 0 && t - a[n - 1] < SEPARACION_LARGA_MS) return
        var quitar = 0
        while (quitar < n && t - a[quitar] > MEMORIA_LARGA_MS) quitar++
        if (n - quitar >= CAPACIDAD_LARGA) quitar = n - CAPACIDAD_LARGA + 1
        if (quitar > 0) {
            System.arraycopy(a, quitar, a, 0, n - quitar)
            n -= quitar
        }
        a[n] = t
        largaCantidad[k] = n + 1
    }

    private fun agregarGlobal(t: Double) {
        if (globalCantidad > 0) {
            val ult = global[(globalInicio + globalCantidad - 1) and MASCARA_GLOBAL]
            if (t - ult < FUSION_GLOBAL_MS) return
        }
        while (globalCantidad > 0 && t - global[globalInicio] > VENTANA_DE_TEMPO_MS) {
            globalInicio = (globalInicio + 1) and MASCARA_GLOBAL
            globalCantidad--
        }
        if (globalCantidad == CAPACIDAD_GLOBAL) {
            globalInicio = (globalInicio + 1) and MASCARA_GLOBAL
            globalCantidad--
        }
        global[(globalInicio + globalCantidad) and MASCARA_GLOBAL] = t
        globalCantidad++
    }

    private fun g(i: Int): Double = global[(globalInicio + i) and MASCARA_GLOBAL]

    private fun estimarTempo(tMs: Double) {
        while (globalCantidad > 0 && tMs - global[globalInicio] > VENTANA_DE_TEMPO_MS) {
            globalInicio = (globalInicio + 1) and MASCARA_GLOBAL
            globalCantidad--
        }
        val n = globalCantidad
        if (n < MINIMO_DE_GOLPES_PARA_TEMPO) {
            confianzaDeTempo = 0f
            return
        }
        hist.fill(0f)
        for (i in 0 until n) {
            val ti = g(i)
            var j = i + 1
            while (j < n) {
                val dt = g(j) - ti
                val b = (dt / MS_POR_BIN).toInt()
                if (b >= BINES_DE_HISTOGRAMA - 1) break
                hist[b] += 1f
                j++
            }
        }
        var mejor = -1
        var mejorPuntaje = 0f
        var suma = 0f
        var cuenta = 0
        for (b in BIN_MINIMO..BIN_MAXIMO) {
            val crudo = suave(b) + 0.5f * suave(b * 2) + SUBARMONICO * suave(b / 2)
            suma += crudo
            cuenta++
            val p = crudo * preferencia[b - BIN_MINIMO]
            if (p > mejorPuntaje) {
                mejorPuntaje = p
                mejor = b
            }
        }
        if (mejor < 0 || suma <= 0f) {
            confianzaDeTempo = 0f
            return
        }
        val media = suma / cuenta
        val razon = mejorPuntaje / media
        val c = ((razon - RAZON_MINIMA) / RAZON_RANGO).coerceIn(0f, 1f)
        confianzaDeTempo = confianzaDeTempo + (c - confianzaDeTempo) * 0.5f
        if (c <= 0f) return
        val periodo = refinar(mejor * MS_POR_BIN + MS_POR_BIN / 2.0, n)
        if (periodoMs <= 0.0) {
            periodoMs = periodo
            votosDeCambio = 0
        } else if (abs(periodo / periodoMs - 1.0) < 0.06) {
            periodoMs += (periodo - periodoMs) * 0.3
            votosDeCambio = 0
        } else {
            votosDeCambio++
            if (votosDeCambio >= VOTOS_PARA_CAMBIAR) {
                periodoMs = periodo
                votosDeCambio = 0
            }
        }
        bpm = 60000.0 / periodoMs
    }

    private fun suave(b: Int): Float {
        if (b < 3 || b >= BINES_DE_HISTOGRAMA - 3) return 0f
        return (hist[b - 3] + hist[b + 3] + 2f * (hist[b - 2] + hist[b + 2]) + 3f * (hist[b - 1] + hist[b + 1]) + 4f * hist[b]) * 0.25f
    }

    private fun refinar(p: Double, n: Int): Double {
        var suma = 0.0
        var cuenta = 0
        for (i in 0 until n) {
            val ti = g(i)
            var j = i + 1
            while (j < n) {
                val dt = g(j) - ti
                if (dt > 2.0 * p + 40.0) break
                if (abs(dt - p) <= 22.0) {
                    suma += dt
                    cuenta++
                } else if (abs(dt - 2.0 * p) <= 40.0) {
                    suma += dt / 2.0
                    cuenta++
                }
                j++
            }
        }
        return if (cuenta >= 2) suma / cuenta else p
    }

    private fun buscar(k: Int, t: Double, tol: Double): Double = buscarEn(teclaHoras[k], teclaCantidad[k], t, tol)

    private fun buscarEn(a: DoubleArray, n: Int, t: Double, tol: Double): Double {
        var mejor = Double.NaN
        var md = tol
        for (i in 0 until n) {
            val d = abs(a[i] - t)
            if (d <= md) {
                md = d
                mejor = a[i]
            }
        }
        return mejor
    }

    private fun tolerancia(): Double = max(TOLERANCIA_FINA_MS, CADENCIAS_DE_TOLERANCIA * cadenciaMs)

    private fun evaluarCerrojo(k: Int, ahora: Double) {
        if (periodoMs <= 0.0 || (teclaCantidad[k] < 6 && largaCantidad[k] < MINIMO_DE_GOLPES_DE_REJILLA)) {
            ciclo[k] = 0.0
            calidad[k] = 0f
            rejilla[k] = false
            return
        }
        val confiable = confianzaDeTempo >= CONFIANZA_MINIMA_PARA_CERROJO
        if (!confiable && !rejilla[k]) {
            ciclo[k] = 0.0
            calidad[k] = 0f
        }
        var mejorL = 0.0
        var mejorQ = 0f
        if (confiable && teclaCantidad[k] >= 6) {
            for (m in MULTIPLOS) {
                val nominal = periodoMs * m
                val q = probarCiclo(k, nominal, ahora)
                if (q > 0f && q > mejorQ + 0.05f) {
                    mejorQ = q
                    mejorL = ultimoLag
                }
            }
        }
        var porRejilla = false
        if (mejorL <= 0.0) {
            for (m in MULTIPLOS_DE_REJILLA) {
                val q = probarRejilla(k, ahora, periodoMs * m)
                if (q > 0f && q > mejorQ + 0.05f) {
                    mejorQ = q
                    mejorL = ultimoLag
                    porRejilla = true
                }
            }
        }
        if (mejorL > 0.0) {
            ciclo[k] = mejorL
            calidad[k] = mejorQ
            rejilla[k] = porRejilla
            evaluacionesFallidas[k] = 0
        } else {
            evaluacionesFallidas[k]++
            if (fallosSeguidos[k] >= FALLOS_PARA_SOLTAR || (ciclo[k] > 0.0 && evaluacionesFallidas[k] >= EVALUACIONES_PARA_SOLTAR)) {
                ciclo[k] = 0.0
                calidad[k] = 0f
                rejilla[k] = false
                fallosSeguidos[k] = 0
                evaluacionesFallidas[k] = 0
            }
        }
    }

    private var ultimoLag = 0.0
    private val azares = IntArray(FASES_DE_REJILLA_AL_AZAR.size)

    private fun coincidenciaDeRejilla(k: Int, l: Double, desde: Double, tol: Double, desplazamiento: Double = l): Int {
        val a = largas[k]
        val n = largaCantidad[k]
        var c = 0
        for (i in n - 1 downTo 0) {
            if (a[i] < desde) break
            if (a[i] - desplazamiento - tol < a[0]) continue
            if (!buscarEn(a, n, a[i] - desplazamiento, tol).isNaN()) c++
        }
        return c
    }

    private fun probarRejilla(k: Int, ahora: Double, nominal: Double): Float {
        if (nominal < CICLO_MINIMO_MS || nominal > CICLO_MAXIMO_MS) return 0f
        val a = largas[k]
        val n = largaCantidad[k]
        if (n < MINIMO_DE_GOLPES_DE_REJILLA) return 0f
        val tol = toleranciaDeRejilla()
        val desde = ahora - BARRAS_DE_REJILLA * nominal
        if (a[0] > ahora - MINIMO_DE_BARRAS * nominal) return 0f
        var suma = 0.0
        var parejas = 0
        var i = n - 1
        while (i >= 0 && a[i] >= desde && parejas < PAREJAS_PARA_LAG_DE_REJILLA) {
            val d = buscarEn(a, n, a[i] - nominal, min(100.0, 45.0 + 0.015 * nominal))
            if (!d.isNaN()) {
                suma += a[i] - d
                parejas++
            }
            i--
        }
        if (parejas < 2) return 0f
        val l = suma / parejas
        var vistos = 0
        for (j in n - 1 downTo 0) {
            if (a[j] < desde) break
            if (a[j] - l - tol >= a[0]) vistos++
        }
        if (vistos < MINIMO_DE_VISTOS_DE_REJILLA) return 0f
        val ok = coincidenciaDeRejilla(k, l, desde, tol)
        val q = ok.toFloat() / vistos
        if (q < CALIDAD_MINIMA_DE_REJILLA) return 0f
        var enVentana = 0
        for (j in n - 1 downTo 0) {
            if (a[j] < desde) break
            enVentana++
        }
        if (enVentana > MAXIMA_DENSIDAD_DE_REJILLA * (ahora - max(desde, a[0]))) return 0f
        var base = (1.0 - exp(-enVentana / (ahora - max(desde, a[0])) * 2.0 * tol)).toFloat()
        for (f in FASES_DE_REJILLA_AL_AZAR.indices) azares[f] = coincidenciaDeRejilla(k, l, desde, tol, l * FASES_DE_REJILLA_AL_AZAR[f])
        azares.sort()
        val mediana = (azares[azares.size / 2 - 1] + azares[azares.size / 2]) * 0.5f / vistos
        if (mediana > base) base = mediana
        if (q < RAZON_SOBRE_AZAR * base || q - base < MARGEN_SOBRE_AZAR) return 0f
        ultimoLag = l
        return q
    }

    private fun toleranciaDeRejilla(): Double = max(TOLERANCIA_DE_REJILLA_MS, tolerancia() + 10.0)

    private fun ocupacionDeRanura(k: Int, objetivo: Double, l: Double, tol: Double): Boolean {
        val a = largas[k]
        val n = largaCantidad[k]
        var t = objetivo
        var barras = 0
        var presentes = 0
        while (barras < BARRAS_DE_REJILLA) {
            val previo = t - l
            if (previo + tol < a[0]) break
            val d = buscarEn(a, n, previo, tol)
            barras++
            if (d.isNaN()) {
                t = previo
            } else {
                presentes++
                t = d
            }
        }
        return barras >= MINIMO_DE_BARRAS_DE_RANURA && presentes >= ceil(OCUPACION_MINIMA * barras)
    }

    private fun probarCiclo(k: Int, nominal: Double, ahora: Double): Float {
        if (nominal < CICLO_MINIMO_MS || nominal > CICLO_MAXIMO_MS) return 0f
        val a = teclaHoras[k]
        val n = teclaCantidad[k]
        val tolFina = tolerancia()
        val tolBusca = max(min(100.0, 45.0 + 0.015 * nominal), 2.0 * cadenciaMs + 10.0)
        var vistos = 0
        var halladas = 0
        var suma = 0.0
        var sumaReciente = 0.0
        var recientesHalladas = 0
        var i = n - 1
        while (i >= 0 && vistos < ONSETS_A_REVISAR) {
            val r = a[i]
            if (r - nominal - tolBusca < a[0]) break
            vistos++
            val d = buscar(k, r - nominal, tolBusca)
            if (!d.isNaN()) {
                halladas++
                suma += r - d
                if (recientesHalladas < PAREJAS_PARA_LAG) {
                    recientesHalladas++
                    sumaReciente += r - d
                }
            }
            i--
        }
        if (vistos < ONSETS_MINIMOS || halladas < MINIMO_DE_PAREJAS || halladas < ceil(FRACCION_MINIMA * vistos)) return 0f
        val l = if (recientesHalladas >= 2) sumaReciente / recientesHalladas else suma / halladas
        var ok = 0
        var recientes = 0
        i = n - 1
        for (v in 0 until vistos) {
            val d = buscar(k, a[i] - l, tolFina)
            if (!d.isNaN()) {
                ok++
                if (v < RECIENTES) recientes++
            }
            i--
        }
        if (ok < MINIMO_DE_PAREJAS || ok < ceil(FRACCION_MINIMA * vistos) || recientes < MINIMO_RECIENTES) return 0f
        val ventana = max(l, VENTANA_ESPERADA_MS)
        var esperadas = 0
        var cumplidas = 0
        for (j in 0 until n) {
            val e = a[j] + l
            if (e > ahora - TOLERANCIA_DE_NOTA_MS) break
            if (e < ahora - ventana) continue
            esperadas++
            if (!buscar(k, e, tolFina).isNaN()) cumplidas++
        }
        if (esperadas < 3 || cumplidas < ceil(FRACCION_MINIMA * esperadas)) return 0f
        val q = ok.toFloat() / vistos
        var azar = 0
        for (f in 0 until FASES_DE_AZAR.size + DESPLAZAMIENTOS_DE_AZAR_MS.size) {
            val desplazamiento = if (f < FASES_DE_AZAR.size) l * FASES_DE_AZAR[f] else DESPLAZAMIENTOS_DE_AZAR_MS[f - FASES_DE_AZAR.size]
            var coinciden = 0
            i = n - 1
            for (v in 0 until vistos) {
                if (!buscar(k, a[i] - desplazamiento, tolFina).isNaN()) coinciden++
                i--
            }
            if (coinciden > azar) azar = coinciden
        }
        val base = azar.toFloat() / vistos
        if (q < CALIDAD_SIN_AZAR && (q < RAZON_SOBRE_AZAR * base || q - base < MARGEN_SOBRE_AZAR)) return 0f
        ultimoLag = l
        return q
    }

    private fun resolverConGolpe(k: Int, t: Double) {
        var elegida: NotaPredicha? = null
        var md = TOLERANCIA_DE_NOTA_MS
        for (n in pool) {
            if (!n.viva || n.tecla != k || n.estado != NotaPredicha.PENDIENTE) continue
            val d = abs(n.objetivoMs - t)
            if (d <= md) {
                md = d
                elegida = n
            }
        }
        if (elegida != null) {
            elegida.estado = NotaPredicha.CONFIRMADA
            elegida.realMs = t
            elegida.objetivoMs = t
            confirmadas++
            fallosSeguidos[k] = 0
            exito[k] += (1f - exito[k]) * RITMO_DE_EXITO
            alResolver?.invoke(elegida)
            elegida.viva = false
        }
    }

    private fun caducarNotas(t: Double) {
        for (n in pool) {
            if (!n.viva || n.estado != NotaPredicha.PENDIENTE) continue
            if (t > n.objetivoMs + TOLERANCIA_DE_NOTA_MS) {
                n.estado = NotaPredicha.FALLIDA
                falladas++
                fallosSeguidos[n.tecla]++
                exito[n.tecla] -= exito[n.tecla] * RITMO_DE_EXITO
                if (fallosSeguidos[n.tecla] >= FALLOS_PARA_SOLTAR || exito[n.tecla] < EXITO_MINIMO) {
                    ciclo[n.tecla] = 0.0
                    fallosSeguidos[n.tecla] = 0
                    exito[n.tecla] = EXITO_INICIAL
                }
                alResolver?.invoke(n)
                n.viva = false
            }
        }
    }

    private fun suavizarDuracion(dtS: Double) {
        if (dtS <= 0.0) return
        val base = if (bpm > 0.0 && confianzaDeTempo > 0.1f) duracionParaBpm(bpm) else DURACION_NEUTRA
        val meta = base * (1.0 + EXTRA_DE_CAIDA_EN_CALMA * pocoGrave.coerceIn(0f, 1f))
        duracionDeCaidaS += (meta - duracionDeCaidaS) * (1.0 - exp(-dtS / SEGUNDOS_DE_SUAVIZADO))
    }

    private fun emitir(k: Int, ahora: Double) {
        val l = ciclo[k]
        if (l <= 0.0) return
        val porRejilla = rejilla[k]
        val a = if (porRejilla) largas[k] else teclaHoras[k]
        val n = if (porRejilla) largaCantidad[k] else teclaCantidad[k]
        val anticipo = duracionDeCaidaS * 1000.0
        val tol = tolerancia()
        val horizonte = ahora + anticipo
        var intentos = 0
        while (intentos < 6) {
            intentos++
            val minimo = ultimoObjetivo[k] + SEPARACION_MINIMA_MS
            var mejor = Double.POSITIVE_INFINITY
            for (i in n - 1 downTo 0) {
                val tj = a[i]
                if (tj < ahora - l - tol) break
                var c = tj + l
                if (porRejilla) {
                    if (c < minimo || c > horizonte) continue
                    if (!ocupacionDeRanura(k, c, l, tol)) continue
                } else {
                    if (calidad[k] < CALIDAD_SIN_VOTO && !respaldada(k, tj, l, tol)) continue
                    if (c < minimo) c = tj + ceil((minimo - tj) / l) * l
                }
                if (c < mejor) mejor = c
            }
            if (mejor > horizonte) return
            if (mejor < ahora + anticipo * ANTICIPO_MINIMO) {
                ultimoObjetivo[k] = mejor
                continue
            }
            val libre = libre() ?: return
            libre.viva = true
            libre.tecla = k
            libre.apareceMs = ahora
            libre.predichoMs = mejor
            libre.objetivoMs = mejor
            libre.realMs = Double.NaN
            libre.estado = NotaPredicha.PENDIENTE
            ultimoObjetivo[k] = mejor
            emitidas++
            return
        }
    }

    private fun respaldada(k: Int, tj: Double, l: Double, tol: Double): Boolean {
        var votos = 0
        for (c in 1..CICLOS_DE_VOTO) {
            if (!buscar(k, tj - c * l, tol).isNaN()) votos++
        }
        return votos >= VOTOS_MINIMOS
    }

    private fun libre(): NotaPredicha? {
        for (n in pool) if (!n.viva) return n
        return null
    }

    private fun reconstruirVisibles(lider: Int) {
        var c = 0
        for (n in pool) {
            if (n.viva && n.tecla == lider && n.estado == NotaPredicha.PENDIENTE) {
                visibles[c++] = n
            }
        }
        cantidadVisible = c
    }

    companion object {
        const val TECLAS = 3
        const val DURACION_NEUTRA = 1.0
        const val DURACION_MINIMA_S = 0.8
        const val DURACION_MAXIMA_S = 1.2
        const val BPM_LENTO = 70.0
        const val BPM_RAPIDO = 180.0
        const val TOLERANCIA_DE_NOTA_MS = 110.0
        const val EXTRA_DE_CAIDA_EN_CALMA = 0.25

        fun duracionParaBpm(bpm: Double): Double {
            val x = ((bpm - BPM_LENTO) / (BPM_RAPIDO - BPM_LENTO)).coerceIn(0.0, 1.0)
            return DURACION_MAXIMA_S + (DURACION_MINIMA_S - DURACION_MAXIMA_S) * x
        }

        private const val CAPACIDAD_DE_NOTAS = 24
        private const val CAPACIDAD_GLOBAL = 256
        private const val MASCARA_GLOBAL = CAPACIDAD_GLOBAL - 1
        private const val CAPACIDAD_POR_TECLA = 64
        private const val CAPACIDAD_LARGA = 64
        private const val MEMORIA_LARGA_MS = 45000.0
        private const val SEPARACION_LARGA_MS = 120.0
        private val MULTIPLOS_DE_REJILLA = doubleArrayOf(2.0, 4.0, 8.0)
        private const val BARRAS_DE_REJILLA = 16
        private const val MINIMO_DE_BARRAS = 6
        private const val MINIMO_DE_BARRAS_DE_RANURA = 5
        private const val MINIMO_DE_GOLPES_DE_REJILLA = 8
        private const val MINIMO_DE_VISTOS_DE_REJILLA = 6
        private const val PAREJAS_PARA_LAG_DE_REJILLA = 4
        private const val CALIDAD_MINIMA_DE_REJILLA = 0.6f
        private const val OCUPACION_MINIMA = 0.7
        private const val TOLERANCIA_DE_REJILLA_MS = 55.0
        private const val MAXIMA_DENSIDAD_DE_REJILLA = 0.002
        private const val MEMORIA_POR_TECLA_MS = 12000.0
        private const val VENTANA_DE_TEMPO_MS = 8000.0
        private const val FUSION_GLOBAL_MS = 50.0
        private const val REFRACTARIO_MS = 60.0
        private const val PERIODO_DE_ESTIMACION_MS = 400.0
        private const val MS_POR_BIN = 5.0
        private const val SUBARMONICO = 0.5f
        private const val BPM_PREFERIDO = 115.0
        private const val ANCHO_DE_PREFERENCIA = 0.9
        private const val BINES_DE_HISTOGRAMA = 362
        private const val BIN_MINIMO = 67
        private const val BIN_MAXIMO = 171
        private const val MINIMO_DE_GOLPES_PARA_TEMPO = 10
        private const val RAZON_MINIMA = 2.0f
        private const val RAZON_RANGO = 4.0f
        private const val VOTOS_PARA_CAMBIAR = 3
        private const val CONFIANZA_MINIMA_PARA_CERROJO = 0.3f
        private val MULTIPLOS = doubleArrayOf(0.5, 1.0, 2.0, 4.0)
        private const val CICLO_MINIMO_MS = 150.0
        private const val CICLO_MAXIMO_MS = 3600.0
        private const val ONSETS_A_REVISAR = 10
        private const val ONSETS_MINIMOS = 5
        private const val MINIMO_DE_PAREJAS = 4
        private const val RECIENTES = 4
        private const val PAREJAS_PARA_LAG = 3
        private const val MINIMO_RECIENTES = 2
        private const val FRACCION_MINIMA = 0.6
        private const val CALIDAD_SIN_VOTO = 0.9f
        private const val CICLOS_DE_VOTO = 3
        private val FASES_DE_REJILLA_AL_AZAR = doubleArrayOf(0.06, 0.19, 0.31, 0.44, 0.56, 0.69, 0.81, 0.94)
        private val FASES_DE_AZAR = doubleArrayOf(0.37, 0.83)
        private val DESPLAZAMIENTOS_DE_AZAR_MS = doubleArrayOf(370.0, 830.0)
        private const val RAZON_SOBRE_AZAR = 1.5f
        private const val MARGEN_SOBRE_AZAR = 0.25f
        private const val CALIDAD_SIN_AZAR = 0.95f
        private const val VOTOS_MINIMOS = 2
        private const val FALLOS_PARA_SOLTAR = 3
        private const val EVALUACIONES_PARA_SOLTAR = 2
        private const val EXITO_INICIAL = 0.8f
        private const val EXITO_MINIMO = 0.55f
        private const val RITMO_DE_EXITO = 0.2f
        private const val CUADRO_NOMINAL_MS = 16.7
        private const val CADENCIAS_DE_TOLERANCIA = 1.5
        private const val TOLERANCIA_FINA_MS = 40.0
        private const val VENTANA_ESPERADA_MS = 1500.0
        private const val SEPARACION_MINIMA_MS = 140.0
        private const val ANTICIPO_MINIMO = 0.6
        private const val SEGUNDOS_DE_SUAVIZADO = 4.0
        private const val NIVEL_DE_SILENCIO = 0.02f
        private const val SILENCIO_PARA_OLVIDAR_MS = 1500.0
    }
}
