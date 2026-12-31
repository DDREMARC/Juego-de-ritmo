package com.dremarc.juegoderitmo

import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sin

interface PasilloDeOrbes {
    fun suelo(x: Float): Float
    fun techo(x: Float): Float
    val velocidadDelMundo: Float
}

class OrbesAtacantes(semilla: Int = 0x51D3A7C9) {
    private val tipos = IntArray(MAXIMO_DE_ORBES)
    private val fases = IntArray(MAXIMO_DE_ORBES)
    private val edadesDeFase = FloatArray(MAXIMO_DE_ORBES)
    private val edades = FloatArray(MAXIMO_DE_ORBES)
    private val segundosSinGolpe = FloatArray(MAXIMO_DE_ORBES)
    private val enfriamientos = FloatArray(MAXIMO_DE_ORBES)
    private val cargas = FloatArray(MAXIMO_DE_ORBES)
    private val desfases = FloatArray(MAXIMO_DE_ORBES)
    private val posicionesX = FloatArray(MAXIMO_DE_ORBES)
    private val posicionesY = FloatArray(MAXIMO_DE_ORBES)
    private val fuerzasDeCarga = FloatArray(MAXIMO_DE_ORBES)
    val formacion = FormacionDeOrbes()

    private val tiposDeDisparo = IntArray(CAPACIDAD_DE_DISPAROS)
    private val xs = FloatArray(CAPACIDAD_DE_DISPAROS)
    private val ys = FloatArray(CAPACIDAD_DE_DISPAROS)
    private val angulos = FloatArray(CAPACIDAD_DE_DISPAROS)
    private val radios = FloatArray(CAPACIDAD_DE_DISPAROS)
    private val huecos = FloatArray(CAPACIDAD_DE_DISPAROS)
    private val edadesDeDisparo = FloatArray(CAPACIDAD_DE_DISPAROS)
    private val origenesX = FloatArray(CAPACIDAD_DE_DISPAROS)
    private val origenesY = FloatArray(CAPACIDAD_DE_DISPAROS)
    private val golpeados = BooleanArray(CAPACIDAD_DE_DISPAROS)
    private val guiando = BooleanArray(CAPACIDAD_DE_DISPAROS)
    private val escalas = FloatArray(CAPACIDAD_DE_DISPAROS)
    private val rapideces = FloatArray(CAPACIDAD_DE_DISPAROS)

    private var estado = if (semilla == 0) 1 else semilla
    private var segundosDeEscena = 0f
    private var segundosDesdeAparicion = ESPERA_ENTRE_APARICIONES
    private var dardosPorSoltar = 0
    private var esperaDelDardo = 0f
    private var dardoX = 0f
    private var dardoY = 0f
    private var dardoFuerza = 0.5f
    private var intensidadActual = 0f
    private var aspectoActual = 2.2f
    private var radioActual = Partida.R_JUGADOR

    var habilitados = true
    var pasillo: PasilloDeOrbes? = null
    var efectos: EfectosDeEstado? = null
    var velocidadDelJugador = VELOCIDAD_DEL_JUGADOR_EN_ORBE
    val fuerzaDeBanda = FloatArray(TIPOS) { 0.5f }
    var ataquesAplazados = 0
        private set
    var elementoDelGolpe = EfectosDeEstado.ELEMENTO_MORADO
        private set
    var cantidadDeOrbes = 0
        private set
    var cantidadDeDisparos = 0
        private set
    var golpeAhora = false
        private set
    var golpesTotales = 0
        private set
    var disparosTotales = 0
        private set

    fun tipoDelOrbe(i: Int) = tipos[i]

    fun faseDelOrbe(i: Int) = fases[i]

    fun xDelOrbe(i: Int) = posicionesX[i]

    fun yDelOrbe(i: Int) = posicionesY[i]

    fun cargaDelOrbe(i: Int) = cargas[i]

    fun edadDelOrbe(i: Int) = edades[i]

    fun visibilidadDelOrbe(i: Int): Float = when (fases[i]) {
        FASE_APARECIENDO -> (edadesDeFase[i] / SEGUNDOS_DE_APARECER).coerceIn(0f, 1f)
        FASE_SALIENDO -> (1f - edadesDeFase[i] / SEGUNDOS_DE_SALIR).coerceIn(0f, 1f)
        else -> 1f
    }

    fun tipoDelDisparo(i: Int) = tiposDeDisparo[i]

    fun xDelDisparo(i: Int) = xs[i]

    fun yDelDisparo(i: Int) = ys[i]

    fun anguloDelDisparo(i: Int) = angulos[i]

    fun radioDelDisparo(i: Int) = radios[i]

    fun huecoDelDisparo(i: Int) = huecos[i]

    fun escalaDelDisparo(i: Int) = escalas[i]

    fun rapidezDelDisparo(i: Int) = rapideces[i]

    fun guiandoElDisparo(i: Int) = guiando[i]

    fun edadDelDisparo(i: Int) = edadesDeDisparo[i]

    fun origenXDelDisparo(i: Int) = origenesX[i]

    fun origenYDelDisparo(i: Int) = origenesY[i]

    fun hayOrbeDeTipo(tipo: Int): Boolean = indiceDelTipo(tipo) >= 0

    fun despejar() {
        cantidadDeOrbes = 0
        cantidadDeDisparos = 0
        golpeAhora = false
        formacion.reiniciar()
        segundosDeEscena = 0f
        segundosDesdeAparicion = ESPERA_ENTRE_APARICIONES
        dardosPorSoltar = 0
        esperaDelDardo = 0f
    }

    fun maximoPermitido(intensidad: Float): Int =
        1 + (if (intensidad >= INTENSIDAD_PARA_EL_SEGUNDO) 1 else 0) + (if (intensidad >= INTENSIDAD_PARA_EL_TERCERO) 1 else 0)

    fun avanzar(
        segundos: Float,
        puede: Boolean,
        golpes: BooleanArray,
        intensidad: Float,
        jugadorX: Float,
        jugadorY: Float,
        aspecto: Float,
        radioDelJugador: Float,
    ) {
        golpeAhora = false
        if (!puede || !habilitados) {
            if (cantidadDeOrbes > 0 || cantidadDeDisparos > 0) despejar()
            return
        }
        if (segundos <= 0f) return
        intensidadActual = intensidad
        aspectoActual = aspecto
        radioActual = radioDelJugador
        segundosDeEscena += segundos
        segundosDesdeAparicion += segundos
        reaccionarALosGolpes(golpes, intensidad)
        formacion.avanzar(segundos)
        colocarLosOrbes(segundos, aspecto)
        avanzarLosOrbes(segundos, jugadorX, jugadorY, aspecto)
        soltarLosDardosPendientes(segundos, jugadorX, jugadorY, aspecto)
        val pasos = ceil(segundos / PASO_MAXIMO).toInt().coerceAtLeast(1)
        val paso = segundos / pasos
        for (k in 0 until pasos) avanzarLosDisparos(paso, jugadorX, jugadorY, aspecto, radioDelJugador)
    }

    private fun indiceDelTipo(tipo: Int): Int {
        for (i in 0 until cantidadDeOrbes) if (tipos[i] == tipo && fases[i] != FASE_SALIENDO) return i
        return -1
    }

    private fun reaccionarALosGolpes(golpes: BooleanArray, intensidad: Float) {
        for (b in 0 until TIPOS) {
            if (b >= golpes.size || !golpes[b]) continue
            val o = indiceDelTipo(b)
            if (o >= 0) {
                segundosSinGolpe[o] = 0f
                if (fases[o] == FASE_ACTIVO && enfriamientos[o] <= 0f && puedeCargar(b)) {
                    fases[o] = FASE_CARGANDO
                    edadesDeFase[o] = 0f
                    cargas[o] = 0f
                    fuerzasDeCarga[o] = fuerzaDeBanda[b].coerceIn(0f, 1f)
                }
            } else if (puedeAparecer(b, intensidad)) {
                aparecer(b)
            }
        }
    }

    private fun puedeAparecer(tipo: Int, intensidad: Float): Boolean =
        cantidadDeOrbes < MAXIMO_DE_ORBES &&
            cantidadDeOrbes < maximoPermitido(intensidad) &&
            segundosDeEscena >= SEGUNDOS_DE_CALMA_INICIAL &&
            segundosDesdeAparicion >= ESPERA_ENTRE_APARICIONES &&
            intensidad >= INTENSIDAD_PARA_APARECER[tipo] &&
            azar() < PROBABILIDAD_DE_APARECER

    private fun aparecer(tipo: Int) {
        val i = cantidadDeOrbes++
        tipos[i] = tipo
        fases[i] = FASE_APARECIENDO
        edadesDeFase[i] = 0f
        edades[i] = 0f
        segundosSinGolpe[i] = 0f
        enfriamientos[i] = ENFRIAMIENTO_INICIAL
        cargas[i] = 0f
        fuerzasDeCarga[i] = 0.5f
        segundosDesdeAparicion = 0f
        desfases[i] = FormacionDeOrbes.desfaseDelPuesto(puestoDelOrbe(i), cantidadDeOrbes)
        posicionesX[i] = formacion.xDelOrbe(desfases[i], aspectoActual)
        posicionesY[i] = yDentroDelPasillo(posicionesX[i], formacion.yDelOrbe(desfases[i]))
    }

    private fun yDentroDelPasillo(x: Float, y: Float): Float {
        val p = pasillo ?: return y
        val margen = RADIO_DEL_ORBE * MARGEN_DEL_ORBE_EN_EL_PASILLO
        val bajo = p.suelo(x) + margen
        val alto = p.techo(x) - margen
        return if (alto > bajo) y.coerceIn(bajo, alto) else (bajo + alto) / 2f
    }

    private fun puestoDelOrbe(i: Int): Int {
        var puesto = 0
        for (k in 0 until cantidadDeOrbes) {
            if (k == i) continue
            if (tipos[k] < tipos[i] || (tipos[k] == tipos[i] && k < i)) puesto++
        }
        return puesto
    }

    private fun colocarLosOrbes(segundos: Float, aspecto: Float) {
        val maximo = FormacionDeOrbes.VELOCIDAD_DE_REACOMODO * segundos
        for (i in 0 until cantidadDeOrbes) {
            val meta = FormacionDeOrbes.desfaseDelPuesto(puestoDelOrbe(i), cantidadDeOrbes)
            desfases[i] += diferenciaDeAngulo(meta, desfases[i]).coerceIn(-maximo, maximo)
            posicionesX[i] = formacion.xDelOrbe(desfases[i], aspecto)
            posicionesY[i] = yDentroDelPasillo(posicionesX[i], formacion.yDelOrbe(desfases[i]))
        }
    }

    private fun puedeCargar(tipo: Int): Boolean {
        var vivos = 0
        for (d in 0 until cantidadDeDisparos) if (tiposDeDisparo[d] == tipo) vivos++
        if (efectos?.congelado == true) return false
        val libre = if (tipo == TIPO_MEDIO) vivos + dardosPorSoltar < MAXIMO_DE_DARDOS else vivos == 0
        return libre && cantidadDeDisparos + DISPAROS_POR_ATAQUE[tipo] <= CAPACIDAD_DE_DISPAROS
    }

    private fun avanzarLosOrbes(segundos: Float, jugadorX: Float, jugadorY: Float, aspecto: Float) {
        var i = 0
        while (i < cantidadDeOrbes) {
            edades[i] += segundos
            edadesDeFase[i] += segundos
            if (enfriamientos[i] > 0f) enfriamientos[i] -= segundos
            when (fases[i]) {
                FASE_APARECIENDO -> if (edadesDeFase[i] >= SEGUNDOS_DE_APARECER) {
                    fases[i] = FASE_ACTIVO
                    edadesDeFase[i] = 0f
                }
                FASE_ACTIVO -> {
                    segundosSinGolpe[i] += segundos
                    if (segundosSinGolpe[i] >= SEGUNDOS_SIN_GOLPE_PARA_IRSE || edades[i] >= VIDA_MAXIMA) {
                        fases[i] = FASE_SALIENDO
                        edadesDeFase[i] = 0f
                    }
                }
                FASE_CARGANDO -> {
                    cargas[i] += segundos / SEGUNDOS_DE_CARGA[tipos[i]]
                    if (cargas[i] >= 1f) {
                        val lanzado = atacar(i, jugadorX, jugadorY, aspecto, radioActual)
                        if (!lanzado) ataquesAplazados++
                        enfriamientos[i] = if (lanzado) ENFRIAMIENTO[tipos[i]] else ENFRIAMIENTO_TRAS_APLAZAR
                        cargas[i] = 0f
                        fases[i] = FASE_ACTIVO
                        edadesDeFase[i] = 0f
                        segundosSinGolpe[i] = 0f
                    }
                }
                FASE_SALIENDO -> if (edadesDeFase[i] >= SEGUNDOS_DE_SALIR) {
                    quitarElOrbe(i)
                    continue
                }
            }
            i++
        }
    }

    private fun quitarElOrbe(i: Int) {
        for (k in i until cantidadDeOrbes - 1) {
            tipos[k] = tipos[k + 1]
            fases[k] = fases[k + 1]
            edadesDeFase[k] = edadesDeFase[k + 1]
            edades[k] = edades[k + 1]
            segundosSinGolpe[k] = segundosSinGolpe[k + 1]
            enfriamientos[k] = enfriamientos[k + 1]
            cargas[k] = cargas[k + 1]
            fuerzasDeCarga[k] = fuerzasDeCarga[k + 1]
            desfases[k] = desfases[k + 1]
            posicionesX[k] = posicionesX[k + 1]
            posicionesY[k] = posicionesY[k + 1]
        }
        cantidadDeOrbes--
    }

    private fun atacar(i: Int, jugadorX: Float, jugadorY: Float, aspecto: Float, radioDelJugador: Float): Boolean {
        val ox = posicionesX[i]
        val oy = posicionesY[i]
        val fuerza = fuerzasDeCarga[i]
        return when (tipos[i]) {
            TIPO_GRAVE -> {
                lanzarElAnillo(ox, oy, jugadorX, jugadorY, aspecto, radioDelJugador, fuerza)
                true
            }
            TIPO_MEDIO -> {
                lanzarUnDardo(ox, oy, jugadorX, jugadorY, aspecto, fuerza)
                if (intensidadActual > INTENSIDAD_PARA_EL_SEGUNDO_DARDO && dardosPorSoltar == 0) {
                    dardosPorSoltar = 1
                    esperaDelDardo = SEGUNDOS_ENTRE_DARDOS
                    dardoX = ox
                    dardoY = oy
                    dardoFuerza = fuerza
                }
                true
            }
            else -> lanzarElAbanico(ox, oy, jugadorX, jugadorY, aspecto, radioDelJugador, fuerza)
        }
    }

    private fun soltarLosDardosPendientes(segundos: Float, jugadorX: Float, jugadorY: Float, aspecto: Float) {
        if (dardosPorSoltar <= 0) return
        val o = indiceDelTipo(TIPO_MEDIO)
        if (o >= 0) {
            dardoX = posicionesX[o]
            dardoY = posicionesY[o]
        }
        esperaDelDardo -= segundos
        if (esperaDelDardo > 0f) return
        if (cantidadDeDisparos < CAPACIDAD_DE_DISPAROS) lanzarUnDardo(dardoX, dardoY, jugadorX, jugadorY, aspecto, dardoFuerza)
        dardosPorSoltar = 0
    }

    private fun nuevoDisparo(tipo: Int, x: Float, y: Float, angulo: Float, fuerza: Float): Int {
        if (cantidadDeDisparos >= CAPACIDAD_DE_DISPAROS) return -1
        val d = cantidadDeDisparos++
        tiposDeDisparo[d] = tipo
        xs[d] = x
        ys[d] = y
        angulos[d] = angulo
        radios[d] = 0f
        huecos[d] = 0f
        edadesDeDisparo[d] = 0f
        origenesX[d] = x
        origenesY[d] = y
        golpeados[d] = false
        guiando[d] = tipo == DISPARO_DARDO
        escalas[d] = ProyectilesDeOrbes.escalaPorFuerza(fuerza)
        rapideces[d] = ProyectilesDeOrbes.rapidezPorFuerza(fuerza)
        disparosTotales++
        return d
    }

    private fun limiteBajo(xDeLlegada: Float, radioDelJugador: Float, sinPasillo: Float): Float {
        val p = pasillo ?: return sinPasillo
        return p.suelo(xDeLlegada) + radioDelJugador + MARGEN_DEL_PASILLO
    }

    private fun limiteAlto(xDeLlegada: Float, radioDelJugador: Float, sinPasillo: Float): Float {
        val p = pasillo ?: return sinPasillo
        return p.techo(xDeLlegada) - radioDelJugador - MARGEN_DEL_PASILLO
    }

    private fun xDeLlegada(jugadorX: Float, segundos: Float): Float = jugadorX + (pasillo?.velocidadDelMundo ?: 0f) * segundos

    private fun lanzarElAnillo(ox: Float, oy: Float, jugadorX: Float, jugadorY: Float, aspecto: Float, radioDelJugador: Float, fuerza: Float) {
        val dx = (jugadorX - ox) * aspecto
        val lado = if (jugadorY < 0.5f) 1f else -1f
        val desvio = lado * (DESVIO_MINIMO_DEL_HUECO + (DESVIO_MAXIMO_DEL_HUECO - DESVIO_MINIMO_DEL_HUECO) * azar())
        val rapidez = ProyectilesDeOrbes.rapidezPorFuerza(fuerza)
        val segundosDeLlegada = max(0f, hypot(dx, jugadorY - oy) - RADIO_DEL_ORBE) / (RAPIDEZ_DEL_ANILLO * rapidez)
        val xLlegada = xDeLlegada(jugadorX, segundosDeLlegada)
        val bajo = limiteBajo(xLlegada, radioDelJugador, MARGEN_DEL_HUECO)
        val alto = limiteAlto(xLlegada, radioDelJugador, 1f - MARGEN_DEL_HUECO)
        val alcance = ProyectilesDeOrbes.alcanceDeSegundos(segundosDeLlegada, velocidadDelJugador, efectos)
        val objetivo = ProyectilesDeOrbes.objetivoDelHueco(jugadorY, jugadorY + desvio, bajo, alto, alcance)
        val d = nuevoDisparo(DISPARO_ANILLO, ox, oy, atan2(objetivo - oy, dx), fuerza)
        if (d < 0) return
        radios[d] = RADIO_DEL_ORBE
        huecos[d] = MEDIO_HUECO_DEL_ANILLO
    }

    private fun lanzarUnDardo(ox: Float, oy: Float, jugadorX: Float, jugadorY: Float, aspecto: Float, fuerza: Float) {
        nuevoDisparo(DISPARO_DARDO, ox, oy, atan2(jugadorY - oy, (jugadorX - ox) * aspecto), fuerza)
    }

    private fun lanzarElAbanico(ox: Float, oy: Float, jugadorX: Float, jugadorY: Float, aspecto: Float, radioDelJugador: Float, fuerza: Float): Boolean {
        if (cantidadDeDisparos + BALAS_DEL_ABANICO > CAPACIDAD_DE_DISPAROS) return false
        val escala = ProyectilesDeOrbes.escalaPorFuerza(fuerza)
        val rapidez = ProyectilesDeOrbes.rapidezPorFuerza(fuerza)
        val radioDeLaBala = ProyectilesDeOrbes.radioDelCristal(escala)
        val separacion = 2f * (radioDelJugador + radioDeLaBala) + CARRIL_LIBRE_DEL_ABANICO
        val dx = (jugadorX - ox) * aspecto
        val segundosDeLlegada = hypot(dx, jugadorY - oy) / (RAPIDEZ_DE_LA_BALA * rapidez)
        val xLlegada = xDeLlegada(jugadorX, segundosDeLlegada)
        val bajo = limiteBajo(xLlegada, radioDelJugador, radioDelJugador)
        val alto = limiteAlto(xLlegada, radioDelJugador, 1f - radioDelJugador)
        val alcance = ProyectilesDeOrbes.alcanceDeSegundos(segundosDeLlegada, velocidadDelJugador, efectos)
        val desvio = ProyectilesDeOrbes.desvioSeguroDelAbanico(jugadorY, BALAS_DEL_ABANICO, separacion, bajo, alto, alcance, radioDelJugador + radioDeLaBala)
        if (desvio.isNaN()) return false
        val apuntado = jugadorY + desvio
        val distancia = hypot(dx, apuntado - oy).coerceAtLeast(DISTANCIA_MINIMA_DEL_ABANICO)
        val base = atan2(apuntado - oy, dx)
        val paso = separacion / distancia
        val mitad = (BALAS_DEL_ABANICO - 1) / 2f
        for (k in 0 until BALAS_DEL_ABANICO) nuevoDisparo(DISPARO_BALA, ox, oy, base + (k - mitad) * paso, fuerza)
        return true
    }

    private fun avanzarLosDisparos(segundos: Float, jugadorX: Float, jugadorY: Float, aspecto: Float, radioDelJugador: Float) {
        var d = 0
        while (d < cantidadDeDisparos) {
            edadesDeDisparo[d] += segundos
            val ritmo = segundos * rapideces[d] * ProyectilesDeOrbes.impulsoDeLanzamiento(edadesDeDisparo[d])
            var quitar = false
            when (tiposDeDisparo[d]) {
                DISPARO_ANILLO -> quitar = avanzarElAnillo(d, ritmo, jugadorX, jugadorY, aspecto, radioDelJugador)
                DISPARO_DARDO -> quitar = avanzarElDardo(d, segundos, ritmo, jugadorX, jugadorY, aspecto, radioDelJugador)
                else -> quitar = avanzarLaBala(d, ritmo, jugadorX, jugadorY, aspecto, radioDelJugador)
            }
            if (quitar) {
                quitarElDisparo(d)
                continue
            }
            d++
        }
    }

    private fun avanzarElAnillo(d: Int, ritmo: Float, jugadorX: Float, jugadorY: Float, aspecto: Float, radioDelJugador: Float): Boolean {
        radios[d] += RAPIDEZ_DEL_ANILLO * ritmo
        if (!golpeados[d]) {
            val dx = (jugadorX - origenesX[d]) * aspecto
            val dy = jugadorY - origenesY[d]
            val distancia = hypot(dx, dy)
            if (ProyectilesDeOrbes.tocaLaBandaDelAnillo(distancia, radios[d], escalas[d], radioDelJugador)) {
                val diferencia = diferenciaDeAngulo(atan2(dy, dx), angulos[d])
                if (!ProyectilesDeOrbes.dentroDelHueco(diferencia, radios[d], huecos[d], radioDelJugador)) registrarGolpe(d)
            }
        }
        return radios[d] > max(origenesX[d] * aspecto + MARGEN_DE_SALIDA, LimitesDePantalla.radioDeRetiroDelAnillo(origenesX[d], origenesY[d], aspecto, ProyectilesDeOrbes.mitadDeLaBandaDelAnillo(escalas[d]), MARGEN_DE_SALIDA))
    }

    private fun avanzarElDardo(d: Int, segundos: Float, ritmo: Float, jugadorX: Float, jugadorY: Float, aspecto: Float, radioDelJugador: Float): Boolean {
        val dx = (jugadorX - xs[d]) * aspecto
        val dy = jugadorY - ys[d]
        if (guiando[d]) {
            if (!ProyectilesDeOrbes.sigueGuiando(hypot(dx, dy))) {
                guiando[d] = false
            } else {
                val maximo = GIRO_DEL_DARDO * segundos
                angulos[d] += diferenciaDeAngulo(atan2(dy, dx), angulos[d]).coerceIn(-maximo, maximo)
            }
        }
        xs[d] += cos(angulos[d]) * RAPIDEZ_DEL_DARDO * ritmo / aspecto
        ys[d] += sin(angulos[d]) * RAPIDEZ_DEL_DARDO * ritmo
        val radio = ProyectilesDeOrbes.RADIO_DE_LA_BOLA * escalas[d]
        if (hypot((xs[d] - jugadorX) * aspecto, ys[d] - jugadorY) < radio + radioDelJugador) {
            registrarGolpe(d)
            return true
        }
        return fueraDePantalla(d) || edadesDeDisparo[d] > vidaDelDardo(d, aspecto)
    }

    private fun avanzarLaBala(d: Int, ritmo: Float, jugadorX: Float, jugadorY: Float, aspecto: Float, radioDelJugador: Float): Boolean {
        xs[d] += cos(angulos[d]) * RAPIDEZ_DE_LA_BALA * ritmo / aspecto
        ys[d] += sin(angulos[d]) * RAPIDEZ_DE_LA_BALA * ritmo
        val ca = cos(angulos[d])
        val sa = sin(angulos[d])
        val px = (jugadorX - xs[d]) * aspecto
        val py = jugadorY - ys[d]
        val lx = px * ca + py * sa
        val ly = -px * sa + py * ca
        if (ProyectilesDeOrbes.tocaElCristal(lx, ly, escalas[d], radioDelJugador)) {
            registrarGolpe(d)
            return true
        }
        return fueraDePantalla(d)
    }

    private fun vidaDelDardo(d: Int, aspecto: Float): Float =
        max(VIDA_DEL_DARDO, LimitesDePantalla.vidaSegura(LimitesDePantalla.recorridoMaximo(aspecto, MARGEN_DE_SALIDA), RAPIDEZ_DEL_DARDO * rapideces[d]))

    private fun fueraDePantalla(d: Int): Boolean = xs[d] < -0.12f || xs[d] > 1.15f || ys[d] < -0.15f || ys[d] > 1.15f

    private fun registrarGolpe(d: Int) {
        golpeados[d] = true
        golpeAhora = true
        golpesTotales++
        elementoDelGolpe = when (tiposDeDisparo[d]) {
            DISPARO_DARDO -> EfectosDeEstado.ELEMENTO_FUEGO
            DISPARO_BALA -> EfectosDeEstado.ELEMENTO_HIELO
            else -> EfectosDeEstado.ELEMENTO_MORADO
        }
    }

    private fun quitarElDisparo(d: Int) {
        val ultimo = cantidadDeDisparos - 1
        if (d != ultimo) {
            tiposDeDisparo[d] = tiposDeDisparo[ultimo]
            xs[d] = xs[ultimo]
            ys[d] = ys[ultimo]
            angulos[d] = angulos[ultimo]
            radios[d] = radios[ultimo]
            huecos[d] = huecos[ultimo]
            edadesDeDisparo[d] = edadesDeDisparo[ultimo]
            origenesX[d] = origenesX[ultimo]
            origenesY[d] = origenesY[ultimo]
            golpeados[d] = golpeados[ultimo]
            guiando[d] = guiando[ultimo]
            escalas[d] = escalas[ultimo]
            rapideces[d] = rapideces[ultimo]
        }
        cantidadDeDisparos = ultimo
    }

    private fun diferenciaDeAngulo(a: Float, b: Float): Float {
        var d = a - b
        while (d > PI) d -= (2 * PI).toFloat()
        while (d < -PI) d += (2 * PI).toFloat()
        return d
    }

    private fun azar(): Float {
        estado = estado xor (estado shl 13)
        estado = estado xor (estado ushr 17)
        estado = estado xor (estado shl 5)
        return (estado ushr 8) / 16777216f
    }

    companion object {
        const val TIPOS = 3
        const val TIPO_GRAVE = 0
        const val TIPO_MEDIO = 1
        const val TIPO_AGUDO = 2
        const val DISPARO_ANILLO = 0
        const val DISPARO_DARDO = 1
        const val DISPARO_BALA = 2
        const val FASE_APARECIENDO = 0
        const val FASE_ACTIVO = 1
        const val FASE_CARGANDO = 2
        const val FASE_SALIENDO = 3

        const val MAXIMO_DE_ORBES = 3
        const val CAPACIDAD_DE_DISPAROS = 24
        const val MAXIMO_DE_DARDOS = 2
        const val BALAS_DEL_ABANICO = 5
        val DISPAROS_POR_ATAQUE = intArrayOf(1, 1, BALAS_DEL_ABANICO)

        const val RADIO_DEL_ORBE = 0.05f

        val INTENSIDAD_PARA_APARECER = floatArrayOf(0.15f, 0.3f, 0.5f)
        const val INTENSIDAD_PARA_EL_SEGUNDO = 0.45f
        const val INTENSIDAD_PARA_EL_TERCERO = 0.7f
        const val INTENSIDAD_PARA_EL_SEGUNDO_DARDO = 0.7f
        const val PROBABILIDAD_DE_APARECER = 0.4f
        const val SEGUNDOS_DE_CALMA_INICIAL = 5f
        const val ESPERA_ENTRE_APARICIONES = 2.5f
        const val SEGUNDOS_DE_APARECER = 0.9f
        const val SEGUNDOS_DE_SALIR = 0.6f
        const val SEGUNDOS_SIN_GOLPE_PARA_IRSE = 4.5f
        const val VIDA_MAXIMA = 18f
        const val ENFRIAMIENTO_INICIAL = 0.6f
        val ENFRIAMIENTO = floatArrayOf(1.8f, 1.0f, 1.2f)
        val SEGUNDOS_DE_CARGA = floatArrayOf(0.75f, 0.5f, 0.45f)

        const val RAPIDEZ_DEL_ANILLO = 0.42f
        const val GROSOR_DEL_ANILLO = 0.02f
        const val MEDIO_HUECO_DEL_ANILLO = 0.17f
        const val DESVIO_MINIMO_DEL_HUECO = 0.16f
        const val DESVIO_MAXIMO_DEL_HUECO = 0.3f
        const val MARGEN_DEL_HUECO = 0.12f
        const val MARGEN_DE_SALIDA = 0.35f

        const val RAPIDEZ_DEL_DARDO = 0.55f
        const val RADIO_DEL_DARDO = ProyectilesDeOrbes.RADIO_DE_LA_BOLA
        const val GIRO_DEL_DARDO = 1.7f
        const val VIDA_DEL_DARDO = 5f
        const val SEGUNDOS_ENTRE_DARDOS = 0.35f

        const val RAPIDEZ_DE_LA_BALA = 0.75f
        const val RADIO_DE_LA_BALA = ProyectilesDeOrbes.MEDIO_ANCHO_DEL_CRISTAL
        const val CARRIL_LIBRE_DEL_ABANICO = 0.1f
        const val SEPARACION_DEL_ABANICO = 2f * (Partida.R_JUGADOR + RADIO_DE_LA_BALA) + CARRIL_LIBRE_DEL_ABANICO
        const val DISTANCIA_MINIMA_DEL_ABANICO = 0.5f

        const val PASO_MAXIMO = 0.03f
        const val VELOCIDAD_DEL_JUGADOR_EN_ORBE = 1.2f
        const val MARGEN_DEL_PASILLO = 0.01f
        const val MARGEN_DEL_ORBE_EN_EL_PASILLO = 1.4f
        const val ENFRIAMIENTO_TRAS_APLAZAR = 0.5f
    }
}
