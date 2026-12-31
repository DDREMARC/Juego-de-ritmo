package com.dremarc.juegoderitmo

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.sin
import kotlin.math.sqrt

class DetectorDeGolpes(private val tasaHz: Int) {

    var ultimaSubida = 0.0
        private set

    val golpeDeBanda = BooleanArray(TECLAS)

    val golpeDeGraves: Boolean
        get() = golpeDeBanda[0]

    val niveles = FloatArray(TECLAS)
    val espectro = FloatArray(PUNTOS_DE_ESPECTRO)

    val flujoDeBanda = DoubleArray(BANDAS)
    val puntajeDeBanda = DoubleArray(BANDAS)

    private val ventanas = Array(BANDAS) { VentanaOrdenada(CAPACIDAD) }
    private val energias = VentanaOrdenada(CAPACIDAD)
    private val candidata = BooleanArray(BANDAS)
    private val teclaElegida = BooleanArray(TECLAS)
    private val horaDelUltimoGolpePorTecla = DoubleArray(TECLAS) { Double.NEGATIVE_INFINITY }
    private var horaDelUltimoGolpe = Double.NEGATIVE_INFINITY

    var repartoAdaptativo = false
        set(valor) {
            if (field == valor) return
            field = valor
            if (!valor) volverAlRepartoViejo()
        }

    var pocoGrave = 0f
        private set

    val bordeDeGravesHz: Double
        get() = bordesDeBanda[2]

    val bordeDeAgudosHz: Double
        get() = bordesDeBanda[4]

    private val bordesDeBanda = BORDES_DE_BANDA.copyOf()
    private val energiaDeReparto = DoubleArray(PUNTOS_DE_REPARTO)
    private val sumaDeReparto = DoubleArray(PUNTOS_DE_REPARTO)
    private val pesosDeReparto = DoubleArray(PUNTOS_DE_REPARTO)
    private val cuentaDeReparto = IntArray(PUNTOS_DE_REPARTO)
    private var puntoDeBin = IntArray(0)
    private var msDeReparto = 0.0
    private var muestrasDeReparto = 0
    private var horaDeRepartoAnterior = Double.NaN
    private var horaDeRevisionDeReparto = Double.NEGATIVE_INFINITY
    private var totalDeReparto = 0.0
    private var fraccionGraveDeReparto = 0.0
    private var cortePropioA = CORTE_VIEJO_A_HZ
    private var cortePropioB = CORTE_VIEJO_B_HZ

    private val anterior = DoubleArray(TECLAS)
    private val desdeViejas = IntArray(TECLAS)
    private val hastaViejas = IntArray(TECLAS)
    private val desdeEspectro = IntArray(PUNTOS_DE_ESPECTRO)
    private val hastaEspectro = IntArray(PUNTOS_DE_ESPECTRO)
    private val desdeBanda = IntArray(BANDAS)
    private val hastaBanda = IntArray(BANDAS)
    private var ultimoBinUtil = 0
    private var desdeBajo = 1
    private var hastaBajo = 0
    private val horasDeBajo = DoubleArray(HISTORIA_DE_BAJO)
    private val energiasDeBajo = DoubleArray(HISTORIA_DE_BAJO)
    private var cantidadDeBajo = 0
    private var siguienteDeBajo = 0
    private var subidaDeBajoDb = 0.0
    private var bajoAbsoluto = false
    private var energiaAnteriorDeBajo = 0.0
    private val subidas = VentanaOrdenada(CAPACIDAD)
    private val nivelesDeBajo = VentanaOrdenada(CAPACIDAD)

    private var tamano = 0
    private var ventana = DoubleArray(0)
    private var coseno = DoubleArray(0)
    private var seno = DoubleArray(0)
    private var re = DoubleArray(0)
    private var im = DoubleArray(0)
    private var magnitud = DoubleArray(0)
    private var logaritmo = DoubleArray(0)
    private var logaritmoAnterior = DoubleArray(0)
    private var logaritmoAnteriorDos = DoubleArray(0)

    private var nivelUltimo = 0f
    private var flujoUltimo = 0f
    private var planitudUltima = 0f
    private var centroideUltimo = 0f
    private var percusivoUltimo = 0f
    private var golpeUltimo = false
    private var hayAnterior = false

    fun procesar(muestras: IntArray, hora: Double): Boolean {
        for (k in golpeDeBanda.indices) golpeDeBanda[k] = false
        golpeUltimo = false
        val n = potenciaDeDosHasta(muestras.size)
        if (n < 8) return false
        preparar(n)

        var energia = 0.0
        for (i in 0 until n) {
            val m = muestras[i]
            energia += m.toDouble() * m
            re[i] = m * ventana[i] / 128.0
            im[i] = 0.0
        }
        fft(n)

        val factor = 4.0 / n
        val ultimo = ultimoBinUtil
        var sumaMag = 0.0
        var sumaMagPorHz = 0.0
        var sumaLn = 0.0
        val hzPorBin = tasaHz.toDouble() / n
        for (b in 1..ultimo) {
            val m = sqrt(re[b] * re[b] + im[b] * im[b]) * factor
            magnitud[b] = m
            logaritmo[b] = ln(1.0 + COMPRESION * m)
            sumaMag += m
            sumaMagPorHz += m * b * hzPorBin
            sumaLn += ln(m + PISO_PLANITUD)
        }

        acumularReparto(hora)

        var suma = 0.0
        for (k in 0 until TECLAS) {
            val ahora = promedioLogaritmico(desdeViejas[k], hastaViejas[k])
            val subida = ahora - anterior[k]
            if (subida > 0) suma += PESOS_DE_SUBIDA[k] * subida
            anterior[k] = ahora
            niveles[k] = ahora.toFloat()
        }
        for (i in 0 until PUNTOS_DE_ESPECTRO) espectro[i] = promedioLogaritmico(desdeEspectro[i], hastaEspectro[i]).toFloat()
        ultimaSubida = suma

        var flujoTotal = 0.0
        for (k in 0 until BANDAS) {
            val d = desdeBanda[k]
            val h = hastaBanda[k]
            if (h < d || !hayAnterior) {
                flujoDeBanda[k] = 0.0
                puntajeDeBanda[k] = 0.0
                candidata[k] = false
                continue
            }
            var f = 0.0
            for (b in d..h) {
                var p = logaritmoAnterior[b]
                val i = logaritmoAnterior[b - 1]
                val s = logaritmoAnterior[b + 1]
                if (i > p) p = i
                if (s > p) p = s
                val l2 = logaritmoAnteriorDos[b]
                if (l2 > p) p = l2
                val x = logaritmo[b] - p
                if (x > 0.0) f += x
            }
            f /= (h - d + 1)
            flujoDeBanda[k] = f
            val v = ventanas[k]
            val mediana = v.mediana()
            val desvio = 1.4826 * v.desviacionAbsoluta(mediana)
            var escala = v.cuantil(CUANTIL_DE_COLA) - mediana
            if (desvio > escala) escala = desvio
            val relativa = FRACCION_DE_LA_MEDIANA * mediana
            if (relativa > escala) escala = relativa
            if (PISO_DE_ESCALA[k] > escala) escala = PISO_DE_ESCALA[k]
            val puntaje = (f - mediana) / escala
            puntajeDeBanda[k] = puntaje
            candidata[k] = puntaje > PUNTAJE_MINIMO
            if (puntaje > PUNTAJE_DE_RUIDO) flujoTotal += ln(1.0 + puntaje - PUNTAJE_DE_RUIDO)
            v.agregar(hora, f)
        }

        subidaAbsolutaDeGraves(hora)

        var algunGolpe = false
        if (hayAnterior) {
            val z = puntajeDeBanda
            val grave = maxOf(z[0], z[1])
            val medio = maxOf(z[2], z[3])
            val sinSpill = medio <= grave * LIMITE_DE_MEDIOS_SOBRE_GRAVES
            val porFlujo = (candidata[0] || candidata[1]) && sinSpill
            val eligeGraves = porFlujo || (bajoAbsoluto && (sinSpill || subidaDeBajoDb >= DB_CONTRA_SPILL))
            val formante = candidata[4] && z[3] >= FRACCION_DE_FORMANTE * z[4]
            val eligeMedios = (candidata[2] || candidata[3] || formante) && grave <= medioMaximo(z) * LIMITE_DE_GRAVES_SOBRE_MEDIOS
            val eligeAgudos = (candidata[5] || (candidata[4] && !formante)) &&
                grave <= maxOf(z[4], z[5]) * LIMITE_DE_GRAVES_SOBRE_AGUDOS
            teclaElegida[0] = eligeGraves
            teclaElegida[1] = eligeMedios
            teclaElegida[2] = eligeAgudos
            for (t in 0 until TECLAS) {
                val espera = if (t == 0 && !porFlujo) MS_ENTRE_GOLPES_DE_BAJO else MS_ENTRE_GOLPES_DE_TECLA
                if (teclaElegida[t] && hora - horaDelUltimoGolpePorTecla[t] >= espera) {
                    golpeDeBanda[t] = true
                    horaDelUltimoGolpePorTecla[t] = hora
                    algunGolpe = true
                }
            }
        }
        val golpe = algunGolpe && hora - horaDelUltimoGolpe >= MS_ENTRE_GOLPES
        if (golpe) horaDelUltimoGolpe = hora
        golpeUltimo = golpe

        val rms = sqrt(energia / n) / 128.0
        nivelUltimo = if (rms <= 1e-6) 0f else limitar(((20.0 * Math.log10(rms) + DB_DE_NIVEL_MINIMO) / (DB_DE_NIVEL_MINIMO - DB_DE_NIVEL_MAXIMO)).toFloat())
        flujoUltimo = limitar((flujoTotal * GANANCIA_DE_FLUJO).toFloat())
        if (sumaMag > PISO_DE_MAGNITUD) {
            val media = sumaMag / ultimo
            planitudUltima = limitar((Math.exp(sumaLn / ultimo) / media).toFloat())
            centroideUltimo = (sumaMagPorHz / sumaMag).toFloat()
            val tipica = energias.mediana()
            percusivoUltimo = if (tipica > PISO_DE_MAGNITUD) limitar(((sumaMag / tipica - 1.0) * GANANCIA_DE_PERCUSION).toFloat()) else 0f
            energias.agregar(hora, sumaMag)
        } else {
            planitudUltima = 0f
            centroideUltimo = 0f
            percusivoUltimo = 0f
            energias.agregar(hora, sumaMag)
        }

        val tmp = logaritmoAnteriorDos
        logaritmoAnteriorDos = logaritmoAnterior
        logaritmoAnterior = logaritmo
        logaritmo = tmp
        hayAnterior = true
        return golpe
    }

    fun llenar(c: Caracteristicas) {
        c.nivel = nivelUltimo
        c.flujo = flujoUltimo
        c.planitud = planitudUltima
        c.centroideHz = centroideUltimo
        c.percusivo = percusivoUltimo
        c.golpes = if (golpeUltimo) 1 else 0
    }

    private fun subidaAbsolutaDeGraves(hora: Double) {
        var e = 0.0
        for (b in desdeBajo..hastaBajo) e += magnitud[b] * magnitud[b]
        var minimo = Double.MAX_VALUE
        var ultimas = Double.MAX_VALUE
        for (i in 0 until cantidadDeBajo) {
            if (hora - horasDeBajo[i] > MS_DE_MINIMO_DE_BAJO) continue
            val v = energiasDeBajo[i]
            if (v < minimo) minimo = v
            if (hora - horasDeBajo[i] <= MS_DE_ULTIMAS_DE_BAJO && v < ultimas) ultimas = v
        }
        val previa = energiaAnteriorDeBajo
        energiaAnteriorDeBajo = e
        horasDeBajo[siguienteDeBajo] = hora
        energiasDeBajo[siguienteDeBajo] = e
        siguienteDeBajo = (siguienteDeBajo + 1) % HISTORIA_DE_BAJO
        if (cantidadDeBajo < HISTORIA_DE_BAJO) cantidadDeBajo++
        subidaDeBajoDb = 0.0
        bajoAbsoluto = false
        if (minimo == Double.MAX_VALUE || ultimas == Double.MAX_VALUE || e < PISO_DE_ENERGIA_DE_BAJO) return
        val dMin = 10.0 * Math.log10(e / (minimo + 1e-9))
        val dUlt = 10.0 * Math.log10((PESO_DE_ACTUAL_DE_BAJO * e + (1.0 - PESO_DE_ACTUAL_DE_BAJO) * previa) / (ultimas + 1e-9))
        subidaDeBajoDb = dMin
        val v = subidas
        val mediana = v.mediana()
        var escala = maxOf(1.4826 * v.desviacionAbsoluta(mediana), v.cuantil(CUANTIL_DE_COLA) - mediana)
        if (escala < ESCALA_MINIMA_DE_BAJO) escala = ESCALA_MINIMA_DE_BAJO
        val tipica = nivelesDeBajo.mediana()
        val sobreTipica = tipica <= 0.0 || e >= tipica * FACTOR_SOBRE_TIPICA_DE_BAJO
        nivelesDeBajo.agregar(hora, e)
        bajoAbsoluto = sobreTipica && dUlt >= mediana + PUNTAJE_DE_BAJO * escala
        v.agregar(hora, if (dUlt > 0.0) dUlt else 0.0)
    }

    fun reiniciarReparto() {
        energiaDeReparto.fill(0.0)
        msDeReparto = 0.0
        muestrasDeReparto = 0
        horaDeRepartoAnterior = Double.NaN
        horaDeRevisionDeReparto = Double.NEGATIVE_INFINITY
        pocoGrave = 0f
        volverAlRepartoViejo()
    }

    private fun volverAlRepartoViejo() {
        cortePropioA = CORTE_VIEJO_A_HZ
        cortePropioB = CORTE_VIEJO_B_HZ
        if (ponerBordes(cortePropioA, cortePropioB) && tamano > 0) ponerBandas(tamano)
    }

    private fun acumularReparto(hora: Double) {
        val ultimo = ultimoBinUtil
        sumaDeReparto.fill(0.0)
        for (b in 1..ultimo) {
            val p = puntoDeBin[b]
            if (p >= 0) sumaDeReparto[p] += logaritmo[b]
        }
        var dt = if (horaDeRepartoAnterior.isNaN()) 0.0 else hora - horaDeRepartoAnterior
        horaDeRepartoAnterior = hora
        if (dt < 0.0) dt = 0.0
        if (dt > MS_MAXIMOS_DE_REPARTO) dt = MS_MAXIMOS_DE_REPARTO
        msDeReparto += dt
        val olvido = 1.0 - Math.exp(-dt / MS_DE_MEMORIA_DE_REPARTO)
        val inicial = 1.0 / (muestrasDeReparto + 1)
        val alfa = if (olvido > inicial) olvido else inicial
        muestrasDeReparto++
        for (p in 0 until PUNTOS_DE_REPARTO) {
            val c = cuentaDeReparto[p]
            if (c == 0) continue
            energiaDeReparto[p] += alfa * (sumaDeReparto[p] / c - energiaDeReparto[p])
        }
        if (hora - horaDeRevisionDeReparto < MS_ENTRE_REVISIONES_DE_REPARTO) return
        horaDeRevisionDeReparto = hora
        if (msDeReparto < MS_PARA_EMPEZAR_REPARTO || !pesarReparto()) return
        val meta = ((FRACCION_GRAVE_CALMA - fraccionGraveDeReparto) / ANCHO_DE_CALMA).coerceIn(0.0, 1.0)
        pocoGrave += ((meta - pocoGrave) * SUAVIZADO_DE_CALMA).toFloat()
        if (!repartoAdaptativo) return
        val metaA = cortarEn(1.0 / 3.0).coerceIn(CORTE_MINIMO_A_HZ, CORTE_MAXIMO_A_HZ)
        val metaB = maxOf(cortarEn(2.0 / 3.0), metaA * RAZON_MINIMA_ENTRE_CORTES).coerceIn(CORTE_MINIMO_B_HZ, CORTE_MAXIMO_B_HZ)
        cortePropioA = acercar(cortePropioA, metaA)
        cortePropioB = acercar(cortePropioB, metaB)
        val cambioA = Math.abs(ln(cortePropioA / bordesDeBanda[2]))
        val cambioB = Math.abs(ln(cortePropioB / bordesDeBanda[4]))
        if (cambioA < HISTERESIS_DE_REPARTO && cambioB < HISTERESIS_DE_REPARTO) return
        if (ponerBordes(cortePropioA, cortePropioB) && tamano > 0) ponerBandas(tamano)
    }

    private fun acercar(actual: Double, meta: Double): Double {
        val paso = ln(meta / actual).coerceIn(-PASO_DE_REPARTO, PASO_DE_REPARTO)
        return actual * Math.exp(paso)
    }

    private fun pesarReparto(): Boolean {
        var total = 0.0
        var primero = -1
        for (p in 0 until PUNTOS_DE_REPARTO) {
            if (cuentaDeReparto[p] == 0) {
                pesosDeReparto[p] = -1.0
                continue
            }
            val w = energiaDeReparto[p] - PISO_DE_REPARTO
            pesosDeReparto[p] = if (w > 0.0) w else 0.0
            if (primero < 0) primero = p
        }
        if (primero < 0) return false
        var previo = pesosDeReparto[primero]
        for (p in 0 until PUNTOS_DE_REPARTO) {
            if (pesosDeReparto[p] < 0.0) pesosDeReparto[p] = previo else previo = pesosDeReparto[p]
            total += pesosDeReparto[p]
        }
        if (total < TOTAL_MINIMO_DE_REPARTO) return false
        totalDeReparto = total
        fraccionGraveDeReparto = fraccionHasta(CORTE_VIEJO_A_HZ)
        return true
    }

    private fun fraccionHasta(hz: Double): Double {
        val x = (ln(hz / REPARTO_DESDE_HZ) / LN_DEL_RANGO_DE_REPARTO * PUNTOS_DE_REPARTO).coerceIn(0.0, PUNTOS_DE_REPARTO.toDouble())
        val i = x.toInt()
        var acumulado = 0.0
        for (p in 0 until i) acumulado += pesosDeReparto[p]
        if (i < PUNTOS_DE_REPARTO) acumulado += pesosDeReparto[i] * (x - i)
        return acumulado / totalDeReparto
    }

    private fun cortarEn(fraccion: Double): Double {
        val objetivo = fraccion * totalDeReparto
        var acumulado = 0.0
        for (p in 0 until PUNTOS_DE_REPARTO) {
            val w = pesosDeReparto[p]
            if (w > 0.0 && acumulado + w >= objetivo) {
                val x = p + (objetivo - acumulado) / w
                return REPARTO_DESDE_HZ * Math.exp(x / PUNTOS_DE_REPARTO * LN_DEL_RANGO_DE_REPARTO)
            }
            acumulado += w
        }
        return REPARTO_HASTA_HZ
    }

    private fun ponerBordes(a: Double, b: Double): Boolean {
        val sa = Math.sqrt(a / CORTE_VIEJO_A_HZ)
        val sb = Math.sqrt(b / CORTE_VIEJO_B_HZ)
        var cambio = false
        for (k in 1 until BORDES_DE_BANDA.size - 1) {
            val nuevo = when (k) {
                1 -> BORDES_DE_BANDA[1] * sa
                2 -> a
                3 -> BORDES_DE_BANDA[3] * sa * sb
                4 -> b
                else -> BORDES_DE_BANDA[5] * sb
            }
            if (nuevo != bordesDeBanda[k]) cambio = true
            bordesDeBanda[k] = nuevo
        }
        return cambio
    }

    private fun medioMaximo(z: DoubleArray): Double = maxOf(z[2], z[3], z[4])

    private fun promedioLogaritmico(desde: Int, hasta: Int): Double {
        if (hasta < desde) return 0.0
        var suma = 0.0
        for (b in desde..hasta) suma += magnitud[b]
        return ln(1.0 + 10.0 * suma / (hasta - desde + 1))
    }

    private fun limitar(v: Float): Float = if (v < 0f) 0f else if (v > 1f) 1f else v

    private fun bin(hz: Double, n: Int): Double = hz * n / tasaHz

    private fun preparar(n: Int) {
        if (n == tamano) return
        tamano = n
        ventana = DoubleArray(n) { 0.5 - 0.5 * cos(2 * PI * it / (n - 1)) }
        coseno = DoubleArray(n / 2) { cos(2 * PI * it / n) }
        seno = DoubleArray(n / 2) { -sin(2 * PI * it / n) }
        re = DoubleArray(n)
        im = DoubleArray(n)
        val tope = n / 2 - 1
        magnitud = DoubleArray(n / 2 + 1)
        logaritmo = DoubleArray(n / 2 + 1)
        logaritmoAnterior = DoubleArray(n / 2 + 1)
        logaritmoAnteriorDos = DoubleArray(n / 2 + 1)
        hayAnterior = false
        for (k in 0 until TECLAS) {
            desdeViejas[k] = maxOf(1, Math.ceil(bin(BORDES_VIEJOS[k], n)).toInt())
            hastaViejas[k] = minOf(tope, Math.floor(bin(BORDES_VIEJOS[k + 1], n)).toInt())
        }
        val razon = Math.pow(ESPECTRO_HASTA_HZ / ESPECTRO_DESDE_HZ, 1.0 / PUNTOS_DE_ESPECTRO)
        for (i in 0 until PUNTOS_DE_ESPECTRO) {
            desdeEspectro[i] = maxOf(1, Math.ceil(bin(ESPECTRO_DESDE_HZ * Math.pow(razon, i.toDouble()), n)).toInt())
            hastaEspectro[i] = minOf(tope, Math.floor(bin(ESPECTRO_DESDE_HZ * Math.pow(razon, i + 1.0), n)).toInt())
        }
        var utiles = ponerBandas(n)
        val razonDeReparto = LN_DEL_RANGO_DE_REPARTO / PUNTOS_DE_REPARTO
        puntoDeBin = IntArray(n / 2 + 1) { -1 }
        cuentaDeReparto.fill(0)
        for (b in 1..tope) {
            val hz = b.toDouble() * tasaHz / n
            if (hz < REPARTO_DESDE_HZ || hz >= REPARTO_HASTA_HZ) continue
            val p = (ln(hz / REPARTO_DESDE_HZ) / razonDeReparto).toInt().coerceIn(0, PUNTOS_DE_REPARTO - 1)
            puntoDeBin[b] = p
            cuentaDeReparto[p]++
        }
        energiaDeReparto.fill(0.0)
        msDeReparto = 0.0
        muestrasDeReparto = 0
        cantidadDeBajo = 0
        siguienteDeBajo = 0
        energiaAnteriorDeBajo = 0.0
        for (k in 0 until TECLAS) if (hastaViejas[k] > utiles) utiles = hastaViejas[k]
        for (i in 0 until PUNTOS_DE_ESPECTRO) if (hastaEspectro[i] > utiles) utiles = hastaEspectro[i]
        ultimoBinUtil = minOf(tope, utiles)
    }

    private fun ponerBandas(n: Int): Int {
        val tope = n / 2 - 1
        var utiles = 1
        for (k in 0 until BANDAS) {
            desdeBanda[k] = maxOf(2, Math.ceil(bin(bordesDeBanda[k], n)).toInt())
            hastaBanda[k] = minOf(tope - 1, Math.floor(bin(bordesDeBanda[k + 1], n)).toInt())
            if (hastaBanda[k] >= desdeBanda[k] && hastaBanda[k] + 1 > utiles) utiles = hastaBanda[k] + 1
        }
        desdeBajo = maxOf(1, Math.ceil(bin(bordesDeBanda[0], n)).toInt())
        hastaBajo = maxOf(desdeBajo, minOf(hastaBanda[1], Math.floor(bin(HZ_DE_BAJO, n)).toInt()))
        return utiles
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

    private class VentanaOrdenada(private val capacidad: Int) {
        private val horas = DoubleArray(capacidad)
        private val valores = DoubleArray(capacidad)
        private val ordenados = DoubleArray(capacidad)
        private var primero = 0
        private var cantidad = 0

        fun agregar(hora: Double, valor: Double) {
            while (cantidad > 0 && hora - horas[primero] > MS_DE_MEMORIA) quitarPrimero()
            if (cantidad == capacidad) quitarPrimero()
            val lugar = (primero + cantidad) % capacidad
            horas[lugar] = hora
            valores[lugar] = valor
            cantidad++
            var i = cantidad - 1
            while (i > 0 && ordenados[i - 1] > valor) {
                ordenados[i] = ordenados[i - 1]
                i--
            }
            ordenados[i] = valor
        }

        private fun quitarPrimero() {
            val v = valores[primero]
            var lo = 0
            var hi = cantidad - 1
            while (lo < hi) {
                val medio = (lo + hi) ushr 1
                if (ordenados[medio] < v) lo = medio + 1 else hi = medio
            }
            System.arraycopy(ordenados, lo + 1, ordenados, lo, cantidad - lo - 1)
            primero = (primero + 1) % capacidad
            cantidad--
        }

        fun mediana(): Double {
            if (cantidad == 0) return 0.0
            return if (cantidad % 2 == 1) ordenados[cantidad / 2] else 0.5 * (ordenados[cantidad / 2 - 1] + ordenados[cantidad / 2])
        }

        fun cuantil(q: Double): Double {
            if (cantidad == 0) return 0.0
            return ordenados[((cantidad - 1) * q).toInt()]
        }

        fun desviacionAbsoluta(mediana: Double): Double {
            if (cantidad < 2) return 0.0
            var hi = 0
            while (hi < cantidad && ordenados[hi] < mediana) hi++
            var lo = hi - 1
            val quiero = (cantidad + 1) / 2
            var ultima = 0.0
            for (paso in 0 until quiero) {
                val dl = if (lo >= 0) mediana - ordenados[lo] else Double.MAX_VALUE
                val dh = if (hi < cantidad) ordenados[hi] - mediana else Double.MAX_VALUE
                if (dl <= dh) {
                    ultima = dl
                    lo--
                } else {
                    ultima = dh
                    hi++
                }
            }
            return ultima
        }
    }

    companion object {
        const val TECLAS = 3
        const val BANDAS = 6
        const val PUNTOS_DE_ESPECTRO = 8

        private val BORDES_DE_BANDA = doubleArrayOf(40.0, 100.0, 220.0, 700.0, 2200.0, 5500.0, 12000.0)
        private val BORDES_VIEJOS = doubleArrayOf(40.0, 150.0, 2000.0, 10000.0)
        private val PESOS_DE_SUBIDA = doubleArrayOf(1.5, 1.0, 0.5)
        private val PISO_DE_ESCALA = doubleArrayOf(0.2, 0.16, 0.07, 0.035, 0.02, 0.012)

        const val PUNTOS_DE_REPARTO = 16
        const val CORTE_VIEJO_A_HZ = 220.0
        const val CORTE_VIEJO_B_HZ = 2200.0
        const val CORTE_MINIMO_A_HZ = 120.0
        const val CORTE_MAXIMO_A_HZ = 800.0
        const val CORTE_MINIMO_B_HZ = 900.0
        const val CORTE_MAXIMO_B_HZ = 6000.0
        private const val RAZON_MINIMA_ENTRE_CORTES = 2.5
        private const val REPARTO_DESDE_HZ = 40.0
        private const val REPARTO_HASTA_HZ = 12000.0
        private val LN_DEL_RANGO_DE_REPARTO = ln(REPARTO_HASTA_HZ / REPARTO_DESDE_HZ)
        private const val MS_DE_MEMORIA_DE_REPARTO = 8000.0
        private const val MS_MAXIMOS_DE_REPARTO = 2000.0
        private const val MS_PARA_EMPEZAR_REPARTO = 3000.0
        private const val MS_ENTRE_REVISIONES_DE_REPARTO = 250.0
        private const val PASO_DE_REPARTO = 0.04
        private const val HISTERESIS_DE_REPARTO = 0.06
        private const val PISO_DE_REPARTO = 0.35
        private const val TOTAL_MINIMO_DE_REPARTO = 0.05
        private const val FRACCION_GRAVE_CALMA = 0.25
        private const val ANCHO_DE_CALMA = 0.15
        private const val SUAVIZADO_DE_CALMA = 0.1

        private const val HISTORIA_DE_BAJO = 32
        private const val HZ_DE_BAJO = 150.0
        private const val PESO_DE_ACTUAL_DE_BAJO = 0.9
        private const val MS_DE_MINIMO_DE_BAJO = 150.0
        private const val MS_DE_ULTIMAS_DE_BAJO = 40.0
        private const val PISO_DE_ENERGIA_DE_BAJO = 2e-5
        private const val FACTOR_SOBRE_TIPICA_DE_BAJO = 2.5
        private const val DB_CONTRA_SPILL = 12.0
        private const val PUNTAJE_DE_BAJO = 3.5
        private const val ESCALA_MINIMA_DE_BAJO = 1.5
        private const val CAPACIDAD = 512
        private const val PUNTAJE_DE_RUIDO = 2.0
        private const val MS_DE_MEMORIA = 1500.0
        private const val COMPRESION = 1500.0
        private const val PUNTAJE_MINIMO = 4.5
        private const val CUANTIL_DE_COLA = 0.75
        private const val FRACCION_DE_LA_MEDIANA = 0.3
        private const val LIMITE_DE_MEDIOS_SOBRE_GRAVES = 2.5
        private const val LIMITE_DE_GRAVES_SOBRE_MEDIOS = 0.7
        private const val LIMITE_DE_GRAVES_SOBRE_AGUDOS = 2.0
        private const val FRACCION_DE_FORMANTE = 0.15
        private const val MS_ENTRE_GOLPES_DE_TECLA = 120.0
        private const val MS_ENTRE_GOLPES_DE_BAJO = 80.0
        private const val MS_ENTRE_GOLPES = 200.0
        private const val ESPECTRO_DESDE_HZ = 40.0
        private const val ESPECTRO_HASTA_HZ = 10000.0
        private const val PISO_PLANITUD = 1e-6
        private const val PISO_DE_MAGNITUD = 1e-4
        private const val DB_DE_NIVEL_MINIMO = 48.0
        private const val DB_DE_NIVEL_MAXIMO = 6.0
        private const val GANANCIA_DE_FLUJO = 0.25
        private const val GANANCIA_DE_PERCUSION = 0.5
    }
}
