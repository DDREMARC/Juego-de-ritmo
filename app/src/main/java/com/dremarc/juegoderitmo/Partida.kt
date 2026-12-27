package com.dremarc.juegoderitmo

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min

enum class FaseDePartida { CALMA, JUGANDO, TERMINADA }

class Partida(
    private val mundo: MundoLateral,
    val predictor: PredictorDeRitmo = PredictorDeRitmo(),
    val intensidad: IntensidadDeCancion = IntensidadDeCancion(),
    val modo: ModoDeVista = ModoDeVista(),
    val seguidor: Seguidor = Seguidor(),
    val ola: Ola = Ola(),
    val notas: JuegoDeNotas = JuegoDeNotas(),
    val velocidadCancion: VelocidadDeLaCancion = VelocidadDeLaCancion(),
    val monigote: Monigote = Monigote(),
    val pinchos: Pinchos = Pinchos(),
) {
    var cancion: PerfilDeCancion? = null
    var partesDeCancion: PartesDeLaCancion? = null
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
    var jugadorY = 0.5f
        private set
    var tiempoMs = 0.0
        private set
    var aciertoDeNotaAhora = Acierto.NADA
        private set
    var falloDeNotaAhora = false
        private set
    var grietas = 0
        private set
    var aspecto = 2.2f
    var sostenido = false
    var retrasoMs = 0.0
    var conPortal = true
    var carrilDelAciertoAhora = -1
        private set
    var carrilDelFalloAhora = -1
        private set
    val reflejo = ReflejoDelPiano()
    val bonoDeReflejoAhora = IntArray(3)
    private val bonoDeReflejoPendiente = IntArray(3)
    var nivelGraves = 0f
        private set
    var nivelAgudos = 0f
        private set
    var hayPortal = false
        private set
    var carrilesActivos = CARRILES_AL_EMPEZAR
        private set
    var subioDeNivelAhora = false
        private set
    var nave = false
        private set
    private var segundosParaElGiro = 0f
    var saltoAhora = false
        private set
    private var saltoPendiente = false
    private var juegoActivo = true
    private var ondasPorGolpe = 0
    private var obstaculosExtra = 0
    var golpesDeMuro = 0
        private set
    private var segundosSinMuro = 0f
    private var ultimaResolucionMs = Double.NEGATIVE_INFINITY
    private var segundosDeUnaOndaPendiente = 0f
    var golpesDeGravesRecibidos = 0
        private set
    var golpesDeGravesContados = 0
        private set
    var golpesDeGravesPerdidos = 0
        private set
    var seguidoresLlamados = 0
        private set
    private var ultimoVuelcoMs = 0.0
    private var ultimaCuracionMs = Double.NEGATIVE_INFINITY

    val giroProximo: Boolean
        get() = modo.enOla && !modo.transitando && segundosParaElGiro in 0f..SEGUNDOS_DE_AVISO_DEL_GIRO
    var yDelPortal = 0f
        private set
    var portalRecogidoAhora = false
        private set
    private var carrilPendiente = -1
    private var portalLlegadaMs = 0.0
    private var segundosParaElPortal = PORTAL_ESPERA_INICIAL
    private var restoDeBeats = 0f
    private var beatsDeseados = 0f
    private var beatsUsados = 1
    private var segundosDesdeElPortal = PORTAL_ESPACIO_MINIMO
    private var parteAnterior = PartesDeLaCancion.Parte.CALMA

    private val cola = ColaDeModos({ azar() })
    private var modoDelPortal = -1
    var alCambiarElHistorial: ((String) -> Unit)? = null

    init {
        modo.porEnergia = false
        cola.registrar(ColaDeModos.ORBE)
    }

    fun entrar(historial: String?) {
        cola.cargar(historial)
        var s = semilla xor System.nanoTime().toInt()
        if (s == 0) s = 1
        semilla = s
        azar()
        azar()
        val elegido = cola.elegir()
        nave = elegido == ColaDeModos.NAVE
        modo.empezarEn(escenaDe(elegido))
        anotar(elegido)
        modoDelPortal = -1
        escenaAnterior = centinela(modo.escena)
        seguirLaEscena(true)
    }

    private fun escenaDe(m: Int) = when (m) {
        ColaDeModos.PIANO -> Escena.PRIMERA_PERSONA
        ColaDeModos.OLA, ColaDeModos.NAVE -> Escena.OLA
        ColaDeModos.MONIGOTE -> Escena.MONIGOTE
        else -> Escena.ORBE
    }

    private fun modoActual() = when (modo.escena) {
        Escena.PRIMERA_PERSONA -> ColaDeModos.PIANO
        Escena.OLA -> if (nave) ColaDeModos.NAVE else ColaDeModos.OLA
        Escena.MONIGOTE -> ColaDeModos.MONIGOTE
        Escena.ORBE -> ColaDeModos.ORBE
    }

    private fun centinela(e: Escena) = if (e == Escena.OLA || e == Escena.MONIGOTE) Escena.ORBE else e

    private fun anotar(m: Int) {
        cola.registrar(m)
        alCambiarElHistorial?.invoke(cola.guardar())
    }

    var destinoDelPortal = Escena.PRIMERA_PERSONA
        private set
    val rastro = RastroDeVoz()
    var puntos = 0
        private set
    var sobreElRastro = false
        private set
    private var puntosPendientes = 0f
    private var segundosParaMuestra = 0f
    private var vozActivaAntes = false
    private var alturaDeLaVoz = 0.5f

    val salud: Float
        get() = ((vertices - VERTICES_PARA_PERDER - grietas.toFloat() / GRIETAS_POR_VERTICE) /
            (MAXIMO_DE_VERTICES - VERTICES_PARA_PERDER)).coerceIn(0f, 1f)

    fun xDelPortal(): Float = MundoLateral.X_JUGADOR + ((portalLlegadaMs - tiempoMs) / 1000.0).toFloat() * mundo.velocidad

    val yDelJugador: Float
        get() {
            val base = jugadorY + (ola.y - jugadorY) * modo.mezclaOla
            return base + (monigote.y - base) * modo.mezclaMonigote
        }

    val velocidadDeLaOla: Float
        get() = mundo.velocidad * aspecto

    val invulnerable: Boolean
        get() = tiempoMs < invulnerableHastaMs

    var cantidadDeObstaculos = 0
        private set

    private var objetivoY = 0.5f
    private var invulnerableHastaMs = Double.NEGATIVE_INFINITY
    private var segundosEnCalma = 0f
    private var ultimaLlegadaMs = Double.NaN
    private var corredorAnterior = 0.5f
    private var semilla = 0x1F2E3D4C
    private var siguienteId = 0
    private var siguienteOnda = 0
    private var escenaAnterior = Escena.ORBE
    private var olaActiva = false
    private var acierroPendiente = Acierto.NADA
    private var falloDeTocarPendiente = false
    private var graciaHastaMs = 0.0
    private var pianoPreparado = false
    private var ultimoCastigoPorTocarMs = Double.NEGATIVE_INFINITY
    private val teclasAbajo = BooleanArray(3)
    private val tapHuerfano = DoubleArray(3) { Double.NEGATIVE_INFINITY }
    private var edadActual = 0f
    private var ultimoGolpeGraveMs = Double.NEGATIVE_INFINITY
    private val segundosSinGolpe = FloatArray(3)
    private val segundosSostenida = FloatArray(3)
    private val retencionConfirmada = BooleanArray(3)
    private val retencionFallida = BooleanArray(3)
    private var ultimaGrietaMs = Double.NEGATIVE_INFINITY
    private var ultimaNotaMs = Double.NEGATIVE_INFINITY
    private var carrilDeLaUltimaNota = -1
    private var horaDeLaUltimaNota = Double.NEGATIVE_INFINITY
    private val ultimaNotaPorCarrilMs = DoubleArray(3) { Double.NEGATIVE_INFINITY }
    private val ultimoGolpeOidoPorCarrilMs = DoubleArray(3) { Double.NEGATIVE_INFINITY }
    private val silencioHastaPorCarrilMs = DoubleArray(3)
    private val ultimoFinDeSostenidoMs = DoubleArray(3) { Double.NEGATIVE_INFINITY }
    var pistaDelPiano = 0
        private set
    val trazo = TrazoDelPiano()
    private val lider = LiderDeBanda()
    private val nivelesDelLider = FloatArray(3)
    private var ultimoGolpeDelLiderMs = Double.NEGATIVE_INFINITY
    val bandaLider: Int
        get() = lider.banda
    private var segundosDeLaPista = 0f

    private val ys = FloatArray(MAXIMO_DE_OBSTACULOS)
    private val radios = FloatArray(MAXIMO_DE_OBSTACULOS)
    private val llegadas = DoubleArray(MAXIMO_DE_OBSTACULOS)
    private val resueltos = BooleanArray(MAXIMO_DE_OBSTACULOS)
    private val ids = IntArray(MAXIMO_DE_OBSTACULOS)
    private val ondas = IntArray(MAXIMO_DE_OBSTACULOS)
    private val exigentes = BooleanArray(MAXIMO_DE_OBSTACULOS)
    private val avisos = FloatArray(MAXIMO_DE_OBSTACULOS)

    fun yDelObstaculo(i: Int) = ys[i]

    fun radioDelObstaculo(i: Int) = radios[i]

    fun llegadaDelObstaculo(i: Int) = llegadas[i]

    fun resueltoElObstaculo(i: Int) = resueltos[i]

    fun idDelObstaculo(i: Int) = ids[i]

    fun ondaDelObstaculo(i: Int) = ondas[i]

    fun segundosParaLlegar(i: Int) = ((llegadas[i] - tiempoMs) / 1000.0).toFloat()

    fun xDelObstaculo(i: Int) = MundoLateral.X_JUGADOR + segundosParaLlegar(i) * mundo.velocidad

    fun solidoElObstaculo(i: Int) = segundosParaLlegar(i) * 1000f <= MS_SOLIDO

    fun progresoDelAviso(i: Int): Float {
        val falta = segundosParaLlegar(i) * 1000f
        val total = max(1f, avisos[i] - MS_SOLIDO)
        return (1f - (falta - MS_SOLIDO) / total).coerceIn(0f, 1f)
    }

    fun mover(objetivo: Float) {
        if (fase == FaseDePartida.TERMINADA) return
        objetivoY = objetivo.coerceIn(MARGEN_Y, 1f - MARGEN_Y)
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
        invulnerableHastaMs = Double.NEGATIVE_INFINITY
        corredorAnterior = 0.5f
        objetivoY = 0.5f
        jugadorY = 0.5f
        predictor.reiniciar()
        intensidad.reiniciar()
        modo.quedarseAqui()
        seguidor.reiniciar(1.5f)
        velocidadCancion.reiniciar()
        ola.y = 0.5f
        sostenido = false
        notas.reiniciar()
        grietas = 0
        acierroPendiente = Acierto.NADA
        escenaAnterior = centinela(modo.escena)
        olaActiva = false
        nivelGraves = 0f
        nivelAgudos = 0f
        monigote.reiniciar()
        pinchos.reiniciar()
        saltoPendiente = false
        ultimoVuelcoMs = Double.NEGATIVE_INFINITY
        puntos = 0
        puntosPendientes = 0f
        golpesDeMuro = 0
        segundosSinMuro = 0f
        ondasPorGolpe = 0
        obstaculosExtra = 0
        ultimaResolucionMs = Double.NEGATIVE_INFINITY
        segundosDeUnaOndaPendiente = 0f
        golpesDeGravesRecibidos = 0
        golpesDeGravesContados = 0
        golpesDeGravesPerdidos = 0
        seguidoresLlamados = 0
        ultimaCuracionMs = Double.NEGATIVE_INFINITY
        limpiarElPiano()
        sobreElRastro = false
        vozActivaAntes = false
        rastro.reiniciar()
        seguirLaEscena(true)
        hayPortal = false
        portalRecogidoAhora = false
        segundosParaElPortal = PORTAL_ESPERA_INICIAL
        segundosDesdeElPortal = PORTAL_ESPACIO_MINIMO
        parteAnterior = PartesDeLaCancion.Parte.CALMA
        restoDeBeats = 0f
    }

    fun tocarNota(carril: Int): Acierto {
        if (!modo.enPrimeraPersona || modo.transitando || fase != FaseDePartida.JUGANDO) return Acierto.NADA
        if (carril !in 0 until 3 || (carril == 1 && carrilesActivos < 3)) return Acierto.NADA
        trazo.tocar(carril, tiempoMs)
        val resultado = notas.tocar(carril, tiempoMs)
        if (resultado != Acierto.NADA) {
            trazo.calificar(carril, true, tiempoMs)
            puntos += if (resultado == Acierto.PERFECTO) PUNTOS_PERFECTO else PUNTOS_BIEN
            acierroPendiente = resultado
            carrilPendiente = carril
            val bono = reflejo.registrar(tiempoMs - notas.aparicionDelAcierto)
            puntos += bono
            if (bono > 0) bonoDeReflejoPendiente[carril] = bono
        } else if (segundosSostenida[carril] <= 0f && tiempoMs - ultimoGolpeOidoPorCarrilMs[carril] > MS_DE_TOQUE_SOBRE_GOLPE_IGNORADO + retrasoMs) {
            tapHuerfano[carril] = tiempoMs
        } else {
            trazo.perdonar(carril, tiempoMs)
        }
        return resultado
    }

    fun teclaAbajo(tecla: Int, abajo: Boolean) {
        if (tecla in teclasAbajo.indices) {
            teclasAbajo[tecla] = abajo
            trazo.sostener(tecla, abajo, tiempoMs)
        }
    }

    fun saltar(): Boolean {
        if (!juegoActivo || !modo.enMonigote || modo.transitando || fase != FaseDePartida.JUGANDO) return false
        val salto = monigote.saltar()
        if (salto) saltoPendiente = true
        return salto
    }

    fun animarVista(segundos: Float) {
        modo.animar(segundos)
    }

    fun avanzar(
        segundos: Float,
        activo: Boolean,
        subida: Float,
        golpe: Boolean,
        espectro: FloatArray,
        edadDelAudioMs: Float = 0f,
        golpeDeGraves: Boolean = false,
        golpesDeBanda: BooleanArray = SIN_GOLPES,
    ) {
        juegoActivo = activo
        edadActual = edadDelAudioMs.coerceIn(0f, 80f)
        choqueAhora = false
        esquivaAhora = false
        falloDeNotaAhora = falloDeTocarPendiente
        carrilDelFalloAhora = -1
        falloDeTocarPendiente = false
        portalRecogidoAhora = false
        subioDeNivelAhora = false
        saltoAhora = saltoPendiente
        saltoPendiente = false
        aciertoDeNotaAhora = acierroPendiente
        carrilDelAciertoAhora = if (acierroPendiente != Acierto.NADA) carrilPendiente else -1
        acierroPendiente = Acierto.NADA
        for (c in 0 until 3) {
            bonoDeReflejoAhora[c] = bonoDeReflejoPendiente[c]
            bonoDeReflejoPendiente[c] = 0
        }
        if (fase == FaseDePartida.TERMINADA) {
            segundosDesdeElFinal += segundos
            return
        }
        if (!activo || segundos <= 0f) return

        tiempoMs += segundos * 1000.0
        segundosJugados += segundos
        val tiempoDelAudio = max(0.0, tiempoMs - edadDelAudioMs.coerceIn(0f, 80f))
        predictor.agregar(subida, tiempoDelAudio)
        intensidad.avanzar(segundos, tiempoMs, golpe, espectro, predictor.bpm)
        mundo.intensidad = intensidad.valor
        velocidadCancion.avanzar(segundos, predictor.bpm, intensidad.valor)
        mundo.factorDeVelocidad = velocidadCancion.factor
        mundo.aspecto = aspecto
        val suavizado = 1f - exp(-segundos / SEGUNDOS_DE_NIVEL)
        nivelGraves += (mundo.alturaGraves - nivelGraves) * suavizado
        nivelAgudos += (mundo.alturaAgudos - nivelAgudos) * suavizado
        modo.avanzar(segundos, mundo.elevacion)
        muestrearLaVoz(segundos, espectro)
        seguirLaEscena()
        vigilarLaCancion(segundos)

        if (!(modo.enOla && !modo.transitando)) {
            olaActiva = false
            jugadorY += (objetivoY - jugadorY) * (1f - exp(-segundos / SEGUNDOS_DE_SEGUIMIENTO))
        }

        if (fase == FaseDePartida.CALMA) {
            segundosEnCalma += segundos
            val ritmoListo = segundosEnCalma >= CALMA_MINIMA && predictor.confianza >= UMBRAL_DE_CONFIANZA
            if (ritmoListo || segundosEnCalma >= CALMA_MAXIMA) {
                fase = FaseDePartida.JUGANDO
                modo.quedarseAqui()
            }
            return
        }

        avanzarElPortal(segundos)
        puntuarElRastro(segundos)
        if (modo.enMonigote && !modo.transitando) {
            avanzarElMonigote(segundos, golpe, golpeDeGraves)
            return
        }
        if (modo.enPrimeraPersona && !modo.transitando) {
            avanzarElPiano(segundos, golpesDeBanda, espectro)
            return
        }
        if (modo.enOla && !modo.transitando) {
            avanzarLaOla(segundos)
            return
        }

        val confiable = predictor.confianza >= UMBRAL_DE_CONFIANZA && predictor.periodoMs > 0.0
        if (confiable) ajustarLlegadas()
        if (!modo.transitando && !modo.pendiente) crearOnda(confiable, golpe)
        resolver()
        if (fase == FaseDePartida.TERMINADA) return
        avanzarElSeguidor(segundos, golpeDeGraves)
        if (fase == FaseDePartida.TERMINADA) return
        if (modo.pendiente && sinObstaculosSinResolver() && seguidor.fase == FaseDelSeguidor.AUSENTE) modo.comenzarCambio()
        limpiar()
    }

    private fun muestrearLaVoz(segundos: Float, espectro: FloatArray) {
        rastro.mover(mundo.velocidad * segundos)
        segundosParaMuestra -= segundos
        if (segundosParaMuestra > 0f) return
        segundosParaMuestra = PASO_DEL_RASTRO
        val activa = mundo.alturaMedios >= UMBRAL_DE_LA_VOZ && espectro.size > BIN_MEDIO_ALTO
        if (activa) {
            var suma = 0f
            var pesada = 0f
            for (i in BIN_MEDIO_BAJO..BIN_MEDIO_ALTO) {
                suma += espectro[i]
                pesada += espectro[i] * i
            }
            if (suma > 1e-6f) {
                val t = (pesada / suma - BIN_MEDIO_BAJO) / (BIN_MEDIO_ALTO - BIN_MEDIO_BAJO)
                val meta = 0.15f + 0.7f * t.coerceIn(0f, 1f)
                alturaDeLaVoz += (meta - alturaDeLaVoz) * 0.5f
                rastro.agregar(1.05f, alturaDeLaVoz, vozActivaAntes)
            }
        }
        vozActivaAntes = activa
    }

    private fun puntuarElRastro(segundos: Float) {
        sobreElRastro = false
        if (modo.enPrimeraPersona) return
        if (modo.transitando) return
        val y = rastro.yEn(MundoLateral.X_JUGADOR)
        if (y.isNaN() || abs(y - yDelJugador) >= RADIO_DEL_RASTRO) return
        sobreElRastro = true
        puntosPendientes += PUNTOS_POR_SEGUNDO_DE_RASTRO * segundos
        val enteros = puntosPendientes.toInt()
        puntos += enteros
        puntosPendientes -= enteros
    }

    private fun factorDeDificultad(): Float {
        val c = cancion
        val p = partesDeCancion
        if (c == null && p == null) return 1f
        var f = if (c == null) 0f else (c.exigencia() - EXIGENCIA_MEDIA) * DIFICULTAD_POR_EXIGENCIA
        if (p != null) {
            f += when (p.parte) {
                PartesDeLaCancion.Parte.CALMA -> -DIFICULTAD_POR_PARTE
                PartesDeLaCancion.Parte.CLIMAX -> DIFICULTAD_POR_PARTE
                PartesDeLaCancion.Parte.SOSTENIDO -> DIFICULTAD_POR_PARTE / 3f
                PartesDeLaCancion.Parte.SUBIDA -> 0f
            }
        }
        return 1f + f.coerceIn(-DIFICULTAD_MAXIMA, DIFICULTAD_MAXIMA)
    }

    private fun factorDeSeparacionDeNotas(): Double {
        val c = cancion ?: return 1.0
        return (c.separacionDeNotasMs() / SEPARACION_DE_NOTAS_MEDIA_MS).toDouble().coerceIn(FACTOR_MINIMO_DE_NOTAS, FACTOR_MAXIMO_DE_NOTAS)
    }

    private fun vigilarLaCancion(segundos: Float) {
        segundosDesdeElPortal += segundos
        val p = partesDeCancion ?: return
        val nueva = p.parte
        val previa = parteAnterior
        parteAnterior = nueva
        if (!p.cambioAhora || nueva == previa) return
        val sube = nueva == PartesDeLaCancion.Parte.CLIMAX ||
            (previa == PartesDeLaCancion.Parte.CALMA && nueva == PartesDeLaCancion.Parte.SUBIDA)
        if (!sube || hayPortal || !conPortal || modo.transitando || modo.pendiente) return
        if (segundosDesdeElPortal < PORTAL_ESPACIO_MINIMO) return
        segundosParaElPortal = min(segundosParaElPortal, PORTAL_ESPERA_ADELANTADA)
    }

    private fun avanzarElPortal(segundos: Float) {
        if (!conPortal) {
            hayPortal = false
            return
        }
        if (modo.transitando || modo.pendiente) {
            hayPortal = false
            return
        }
        if (hayPortal) {
            if (hayPinchoCerca(portalLlegadaMs, PORTAL_SEPARACION_MS / 2)) {
                hayPortal = false
                segundosParaElPortal = PORTAL_REINTENTO
                return
            }
            if (tiempoMs < portalLlegadaMs) return
            hayPortal = false
            segundosDesdeElPortal = 0f
            val alcance = if (modo.enOla) PORTAL_ALCANCE_EN_OLA else if (modo.enMonigote) PORTAL_ALCANCE_EN_MONIGOTE else PORTAL_RADIO + R_JUGADOR
            if (abs(yDelPortal - yDelJugador) < alcance) {
                portalRecogidoAhora = true
                puntos += PUNTOS_DEL_PORTAL
                irAlDestinoDelPortal()
            } else {
                segundosParaElPortal = PORTAL_ESPERA_TRAS_FALLAR
            }
            return
        }
        if (modo.enMonigote && monigote.cayendoAlOtroLado) return
        segundosParaElPortal -= segundos
        if (segundosParaElPortal > 0f || modo.segundosEnElModo < PORTAL_MINIMO_EN_EL_MODO) return
        val llegada = tiempoMs + PORTAL_ANTICIPO_MS
        if (hayObstaculoCerca(llegada, PORTAL_SEPARACION_MS) || hayPinchoCerca(llegada, PORTAL_SEPARACION_MS)) {
            segundosParaElPortal = PORTAL_REINTENTO
            return
        }
        val x = MundoLateral.X_JUGADOR + (PORTAL_ANTICIPO_MS / 1000.0).toFloat() * mundo.velocidad
        yDelPortal = if (modo.enMonigote) {
            0.5f
        } else if (modo.enOla && mundo.perfil.cantidad > 1) {
            val suelo = mundo.perfil.sueloEn(x) + Ola.RADIO + MARGEN_DEL_PORTAL_EN_OLA
            val techo = mundo.perfil.techoEn(x) - Ola.RADIO - MARGEN_DEL_PORTAL_EN_OLA
            val medio = (suelo + techo) / 2f
            (if (techo > suelo) (if (azar() < 0.5f) suelo else techo) else medio).coerceIn(MARGEN_Y, 1f - MARGEN_Y)
        } else {
            MARGEN_Y + 0.05f + azar() * (1f - 2 * MARGEN_Y - 0.1f)
        }
        portalLlegadaMs = llegada
        destinoDelPortal = otroModo()
        hayPortal = true
        segundosDesdeElPortal = 0f
    }

    private fun otroModo(): Escena {
        modoDelPortal = cola.elegir()
        return escenaDe(modoDelPortal)
    }

    private fun hayPinchoCerca(llegada: Double, separacionMs: Double): Boolean {
        for (i in 0 until pinchos.cantidad) if (!pinchos.resuelto(i) && abs(pinchos.llegada(i) - llegada) < separacionMs) return true
        return false
    }

    private fun hayObstaculoCerca(llegada: Double, separacionMs: Double): Boolean {
        for (i in 0 until cantidadDeObstaculos) {
            if (!resueltos[i] && abs(llegadas[i] - llegada) < separacionMs) return true
        }
        return false
    }

    private fun seguirLaEscena(reentrada: Boolean = false) {
        val escena = modo.escena
        if (escena == escenaAnterior) {
            if (escena == Escena.OLA && modo.transitando) ola.y = dentroDelPasillo(jugadorY)
            return
        }
        if (escena == Escena.OLA) {
            if (!reentrada) nave = decidirLaNave()
            golpesDeMuro = 0
            segundosSinMuro = 0f
            ola.reiniciar()
            ola.inercia = nave
            segundosParaElGiro = PRIMER_GIRO_MIN + PRIMER_GIRO_EXTRA * azar()
            ola.y = dentroDelPasillo(jugadorY)
        } else if (escenaAnterior == Escena.OLA) {
            jugadorY = ola.y
            objetivoY = ola.y
        }
        if (escena == Escena.MONIGOTE) {
            monigote.reiniciar()
            pinchos.reiniciar()
            ultimoVuelcoMs = Double.NEGATIVE_INFINITY
        } else if (escenaAnterior == Escena.MONIGOTE) {
            jugadorY = monigote.y.coerceIn(MARGEN_Y, 1f - MARGEN_Y)
            objetivoY = jugadorY
            pinchos.reiniciar()
        }
        if (escena != Escena.PRIMERA_PERSONA) notas.limpiar()
        limpiarElPiano()
        hayPortal = false
        segundosParaElPortal = PORTAL_ESPERA_INICIAL
        seguidor.deshacerse(nivelGraves)
        golpesDeGravesPerdidos += ondasPorGolpe + obstaculosExtra
        ondasPorGolpe = 0
        obstaculosExtra = 0
        segundosDeUnaOndaPendiente = 0f
        escenaAnterior = escena
        if (!reentrada) {
            modoDelPortal = -1
            anotar(modoActual())
        }
    }

    fun irAlDestinoDelPortal() {
        if (destinoDelPortal == Escena.OLA && modo.enOla && !modo.transitando) {
            cambiarDeOla()
        } else {
            modo.pedirCambio(destinoDelPortal)
        }
    }

    private fun cambiarDeOla() {
        nave = modoDelPortal == ColaDeModos.NAVE
        val y = ola.y
        ola.reiniciar()
        ola.inercia = nave
        ola.y = y
        modo.quedarseAqui()
        segundosParaElGiro = PRIMER_GIRO_MIN + PRIMER_GIRO_EXTRA * azar()
        golpesDeMuro = 0
        segundosSinMuro = 0f
        invulnerableHastaMs = max(invulnerableHastaMs, tiempoMs + MS_DE_GRACIA_AL_ENTRAR_EN_OLA)
        hayPortal = false
        segundosParaElPortal = PORTAL_ESPERA_INICIAL
        modoDelPortal = -1
        anotar(modoActual())
    }

    private fun decidirLaNave(): Boolean {
        if (modoDelPortal == ColaDeModos.NAVE) return true
        if (modoDelPortal == ColaDeModos.OLA) return false
        val navePuede = cola.disponible(ColaDeModos.NAVE)
        val olaPuede = cola.disponible(ColaDeModos.OLA)
        if (navePuede != olaPuede) return navePuede
        return azar() < 0.5f
    }

    private fun dentroDelPasillo(y: Float): Float {
        if (mundo.perfil.cantidad < 2) return y
        val suelo = mundo.perfil.sueloEn(MundoLateral.X_JUGADOR) + MARGEN_AL_ENTRAR_EN_OLA
        val techo = mundo.perfil.techoEn(MundoLateral.X_JUGADOR) - MARGEN_AL_ENTRAR_EN_OLA
        return if (techo > suelo) y.coerceIn(suelo, techo) else y
    }

    private fun avanzarLaOla(segundos: Float) {
        if (!olaActiva) {
            olaActiva = true
            invulnerableHastaMs = max(invulnerableHastaMs, tiempoMs + MS_DE_GRACIA_AL_ENTRAR_EN_OLA)
        }
        if (!modo.transitando) {
            segundosParaElGiro -= segundos
            if (segundosParaElGiro <= 0f) {
                ola.invertida = !ola.invertida
                invulnerableHastaMs = max(invulnerableHastaMs, tiempoMs + MS_DE_GRACIA_AL_GIRAR)
                segundosParaElGiro = GIRO_MIN + GIRO_EXTRA * azar()
            }
        }
        ola.avanzar(segundos, sostenido, velocidadDeLaOla)
        val suelo = mundo.perfil.sueloEn(MundoLateral.X_JUGADOR)
        val techo = mundo.perfil.techoEn(MundoLateral.X_JUGADOR)
        val choca = mundo.perfil.cantidad > 1 && (ola.y - Ola.RADIO < suelo || ola.y + Ola.RADIO > techo)
        if (choca) {
            segundosSinMuro = 0f
            if (!invulnerable) {
                recibirDano(1 shl min(golpesDeMuro, GOLPES_DE_MURO_MAXIMOS))
                golpesDeMuro++
                if (fase == FaseDePartida.TERMINADA) return
            }
        } else {
            segundosSinMuro += segundos
            if (segundosSinMuro >= SEGUNDOS_PARA_OLVIDAR_LOS_MUROS) golpesDeMuro = 0
        }
        jugadorY = ola.y
        objetivoY = ola.y
        if (modo.pendiente) modo.comenzarCambio()
        cantidadDeObstaculos = 0
        notas.limpiar()
    }

    private fun avanzarElMonigote(segundos: Float, golpe: Boolean, golpeDeGraves: Boolean) {
        monigote.planeando = sostenido
        monigote.avanzar(segundos)
        val confiable = predictor.confianza >= UMBRAL_DE_CONFIANZA && predictor.periodoMs > 0.0
        if (!monigote.cayendoAlOtroLado && !modo.pendiente) crearPinchos(confiable, golpe)
        resolverPinchos()
        if (fase == FaseDePartida.TERMINADA) return
        avanzarElSeguidor(segundos, golpeDeGraves)
        if (fase == FaseDePartida.TERMINADA) return
        if (modo.pendiente) modo.comenzarCambio()
        cantidadDeObstaculos = 0
        notas.limpiar()
        pinchos.limpiar(tiempoMs)
    }

    val puedeVoltear: Boolean
        get() = juegoActivo && modo.enMonigote && !modo.transitando && fase == FaseDePartida.JUGANDO &&
            !monigote.cayendoAlOtroLado && tiempoMs - ultimoVuelcoMs >= MS_ENTRE_VUELCOS

    fun fijarGravedad(arriba: Boolean): Boolean {
        if (!juegoActivo || !modo.enMonigote || modo.transitando || fase != FaseDePartida.JUGANDO) return false
        if (monigote.invertido == arriba || monigote.cayendoAlOtroLado) return false
        if (tiempoMs - ultimoVuelcoMs < MS_ENTRE_VUELCOS) return false
        monigote.invertir()
        ultimoVuelcoMs = tiempoMs
        return true
    }

    private fun crearPinchos(confiable: Boolean, golpe: Boolean) {
        if (pinchos.cantidad > Pinchos.CAPACIDAD - 3) return
        val ultima = pinchos.ultimaLlegada()
        val grupo = MS_MINIMOS_ENTRE_GRUPOS / factorDeDificultad()
        val llegada: Double
        if (confiable) {
            val periodo = predictor.periodoMs
            if (ultima.isNaN()) {
                llegada = predictor.proximoGolpe(tiempoMs + LEAD_DE_PINCHOS_MS - retrasoMs) + retrasoMs
            } else {
                val golpes = max(1, Math.ceil(grupo / periodo).toInt())
                var candidata = predictor.golpeMasCercano(ultima + golpes * periodo - retrasoMs) + retrasoMs
                if (candidata - tiempoMs > LEAD_DE_PINCHOS_MS) return
                if (candidata < tiempoMs + LEAD_DE_PINCHOS_MS * 0.7) candidata = predictor.proximoGolpe(tiempoMs + LEAD_DE_PINCHOS_MS - retrasoMs) + retrasoMs
                llegada = candidata
            }
            if (llegada.isNaN()) return
        } else {
            if (!golpe) return
            if (!ultima.isNaN() && tiempoMs + LEAD_DE_PINCHOS_MS - ultima < grupo) return
            llegada = tiempoMs + LEAD_DE_PINCHOS_MS
        }
        if (!ultima.isNaN() && llegada - ultima < grupo) return
        if (hayPortal && abs(llegada - portalLlegadaMs) < PORTAL_SEPARACION_MS) return
        val cruceDelOrbe = cruceDelSeguidorMs()
        if (!cruceDelOrbe.isNaN() && abs(llegada - cruceDelOrbe) < MS_LIBRES_ALREDEDOR_DEL_CRUCE) return
        val enElTecho = azar() < 0.5f
        pinchos.agregar(llegada, enElTecho)
        if (azar() < nivelAgudos * PROBABILIDAD_DE_PAR_MAXIMA) {
            val periodo = predictor.periodoMs
            val separacion = if (confiable) Math.round(MS_ENTRE_PINCHOS_DEL_PAR / periodo).coerceAtLeast(1) * periodo else MS_ENTRE_PINCHOS_DEL_PAR
            val segunda = llegada + separacion
            val choqueConElOrbe = !cruceDelOrbe.isNaN() && abs(segunda - cruceDelOrbe) < MS_LIBRES_ALREDEDOR_DEL_CRUCE
            if (!(hayPortal && abs(segunda - portalLlegadaMs) < PORTAL_SEPARACION_MS) && !choqueConElOrbe) pinchos.agregar(segunda, enElTecho)
        }
    }

    private fun resolverPinchos() {
        for (i in 0 until pinchos.cantidad) {
            if (pinchos.resuelto(i)) continue
            val dt = tiempoMs - pinchos.llegada(i)
            if (dt > Pinchos.MEDIO_ANCHO_MS) {
                pinchos.marcarResuelto(i)
                ultimaResolucionMs = tiempoMs
                esquivadas++
                rachaActual++
                mejorRacha = max(mejorRacha, rachaActual)
                esquivaAhora = true
                puntos += PUNTOS_POR_ESQUIVAR * (1 + min(rachaActual, 20) / 5)
                continue
            }
            if (dt < -Pinchos.MEDIO_ANCHO_MS) continue
            val alturaSobreElPincho = if (pinchos.enElTecho(i)) Monigote.TECHO_Y - monigote.y else monigote.y - Monigote.SUELO_Y
            if (alturaSobreElPincho < Pinchos.ALTURA * ALTURA_UTIL_DEL_PINCHO) {
                pinchos.marcarResuelto(i)
                ultimaResolucionMs = tiempoMs
                if (!invulnerable) {
                    recibirDano()
                    if (fase == FaseDePartida.TERMINADA) return
                }
            }
        }
    }

    fun xDelPincho(i: Int): Float = MundoLateral.X_JUGADOR + ((pinchos.llegada(i) - tiempoMs) / 1000.0).toFloat() * mundo.velocidad

    private fun avanzarElSeguidor(segundos: Float, golpeDeGraves: Boolean) {
        val puede = fase == FaseDePartida.JUGANDO && !modo.transitando && !modo.pendiente && !modo.enOla
        if (puede) atenderUnGolpeDeGraves(segundos, golpeDeGraves)
        seguidor.avanzar(
            segundos, aspecto, MundoLateral.X_JUGADOR, yDelJugador, nivelGraves, nivelGraves >= 0.55f || azar() < PROBABILIDAD_DE_ATRAS, puede,
            puedeFijar = elCruceEstaLibre(),
            cosenoMinimoParaFijar = if (modo.enMonigote) COSENO_MINIMO_EN_MONIGOTE else Seguidor.COSENO_MINIMO_PARA_FIJAR,
            factorDeVelocidad = velocidadCancion.factor,
        )
        if (modo.transitando && seguidor.fase != FaseDelSeguidor.AUSENTE) seguidor.deshacerse(nivelGraves)
        if (seguidor.golpeo(MundoLateral.X_JUGADOR, yDelJugador, aspecto, R_JUGADOR)) {
            seguidor.deshacerse(nivelGraves)
            if (!invulnerable && !modo.transitando) recibirDano()
        }
    }

    private fun cruceDelSeguidorMs(): Double {
        val segundosDelCruce = seguidor.segundosParaCruzar(MundoLateral.X_JUGADOR, aspecto, nivelGraves, velocidadCancion.factor)
        return if (segundosDelCruce.isInfinite()) Double.NaN else tiempoMs + segundosDelCruce * 1000.0
    }

    private fun elCruceEstaLibre(): Boolean {
        val cruce = cruceDelSeguidorMs()
        if (cruce.isNaN()) return true
        return !hayObstaculoCerca(cruce, MS_LIBRES_ALREDEDOR_DEL_CRUCE) && !hayPinchoCerca(cruce, MS_LIBRES_ALREDEDOR_DEL_CRUCE) && cruce - ultimaResolucionMs >= MS_LIBRES_ALREDEDOR_DEL_CRUCE
    }

    private fun atenderUnGolpeDeGraves(segundos: Float, golpeDeGraves: Boolean) {
        if (ondasPorGolpe > 0 || obstaculosExtra > 0) {
            segundosDeUnaOndaPendiente += segundos
            if (segundosDeUnaOndaPendiente >= SEGUNDOS_DE_VIDA_DE_UN_GOLPE) {
                if (obstaculosExtra > 0) obstaculosExtra-- else ondasPorGolpe--
                golpesDeGravesPerdidos++
                segundosDeUnaOndaPendiente = 0f
            }
        } else {
            segundosDeUnaOndaPendiente = 0f
        }
        if (!golpeDeGraves) return
        golpesDeGravesRecibidos++
        if (seguidor.fase == FaseDelSeguidor.AUSENTE) {
            seguidor.llamar()
            golpesDeGravesContados++
            seguidoresLlamados++
        } else if (modo.enMonigote) {
            golpesDeGravesPerdidos++
        } else if (ondasPorGolpe < MAXIMO_DE_ONDAS_POR_GOLPE) {
            ondasPorGolpe++
        } else if (obstaculosExtra < MAXIMO_DE_OBSTACULOS_EXTRA) {
            obstaculosExtra++
        } else {
            golpesDeGravesPerdidos++
        }
    }


    private fun limpiarElPiano() {
        pianoPreparado = false
        carrilesActivos = CARRILES_AL_EMPEZAR
        graciaHastaMs = 0.0
        pistaDelPiano = 0
        segundosDeLaPista = 0f
        trazo.reiniciar()
        reflejo.reiniciar()
        bonoDeReflejoPendiente.fill(0)
        bonoDeReflejoAhora.fill(0)
        lider.reiniciar()
        ultimoGolpeDelLiderMs = Double.NEGATIVE_INFINITY
        falloDeTocarPendiente = false
        ultimaGrietaMs = Double.NEGATIVE_INFINITY
        ultimaNotaMs = Double.NEGATIVE_INFINITY
        carrilDeLaUltimaNota = -1
        horaDeLaUltimaNota = Double.NEGATIVE_INFINITY
        for (k in 0 until 3) {
            ultimaNotaPorCarrilMs[k] = Double.NEGATIVE_INFINITY
            ultimoGolpeOidoPorCarrilMs[k] = Double.NEGATIVE_INFINITY
            silencioHastaPorCarrilMs[k] = 0.0
            ultimoFinDeSostenidoMs[k] = Double.NEGATIVE_INFINITY
            teclasAbajo[k] = false
            tapHuerfano[k] = Double.NEGATIVE_INFINITY
            segundosSinGolpe[k] = 0f
            segundosSostenida[k] = 0f
            retencionConfirmada[k] = false
            retencionFallida[k] = false
        }
    }

    private fun otraSostenida(banda: Int): Boolean {
        for (b in 0 until 3) if (b != banda && segundosSostenida[b] > 0f) return true
        return false
    }

    private fun carrilDeBanda(banda: Int): Int = if (banda == 1 && carrilesActivos < 3) -1 else banda

    private fun elegirBanda(golpesDeBanda: BooleanArray): Int {
        if (golpesDeBanda[0]) ultimoGolpeGraveMs = tiempoMs
        val guia = lider.banda
        if (golpesDeBanda[guia] && (guia != 1 || carrilesActivos >= 3)) {
            ultimoGolpeDelLiderMs = tiempoMs
            return guia
        }
        if (tiempoMs - ultimoGolpeDelLiderMs < MS_DE_RESPETO_AL_LIDER) return -1
        val otra = when {
            golpesDeBanda[0] -> 0
            tiempoMs - ultimoGolpeGraveMs < MS_SIN_OTROS_TRAS_UN_BOMBO -> -1
            golpesDeBanda[1] && carrilesActivos >= 3 -> 1
            golpesDeBanda[2] -> 2
            else -> -1
        }
        if (otra >= 0) {
            lider.ceder(otra)
            ultimoGolpeDelLiderMs = tiempoMs
        }
        return otra
    }

    private fun alturaDeBanda(banda: Int): Float = when (banda) {
        0 -> mundo.alturaGraves
        1 -> mundo.alturaMedios
        else -> mundo.alturaAgudos
    }

    private fun nivelAbsolutoDeBanda(banda: Int, espectro: FloatArray): Float {
        if (espectro.size < 8) return 0f
        val desde = if (banda == 0) 0 else if (banda == 1) 2 else 6
        val hasta = if (banda == 0) 1 else if (banda == 1) 5 else 7
        var suma = 0f
        for (i in desde..hasta) suma += espectro[i]
        return suma / (hasta - desde + 1)
    }

    private fun avanzarElPiano(segundos: Float, golpesDeBanda: BooleanArray, espectro: FloatArray) {
        cantidadDeObstaculos = 0
        hayPortal = false
        if (seguidor.fase != FaseDelSeguidor.AUSENTE) seguidor.deshacerse(nivelGraves)
        if (pistaDelPiano != 0) {
            segundosDeLaPista += segundos
            if (segundosDeLaPista >= SEGUNDOS_DE_LA_PISTA) pistaDelPiano = 0
        }
        if (!pianoPreparado) {
            pianoPreparado = true
            graciaHastaMs = tiempoMs + MS_DE_GRACIA_DEL_PIANO
            for (k in 0 until 3) silencioHastaPorCarrilMs[k] = tiempoMs + MS_SIN_NOTAS_AL_EMPEZAR
            pistaDelPiano = PISTA_INICIAL
            segundosDeLaPista = 0f
        }
        if (carrilesActivos < RutaDeToques.CARRILES_DEL_PIANO && modo.segundosEnElModo >= SEGUNDOS_MINIMOS_PARA_TECLA_NUEVA && notas.racha >= RACHA_PARA_TECLA_NUEVA) {
            carrilesActivos = RutaDeToques.CARRILES_DEL_PIANO
            subioDeNivelAhora = true
            silencioHastaPorCarrilMs[1] = tiempoMs + MS_SIN_NOTAS_TRAS_TECLA_NUEVA
            graciaHastaMs = tiempoMs + MS_DE_GRACIA_DEL_PIANO
            pistaDelPiano = PISTA_TECLA_NUEVA
            segundosDeLaPista = 0f
            notas.limpiar()
            for (k in 0 until 3) ultimoGolpeOidoPorCarrilMs[k] = tiempoMs
        }
        for (b in 0 until 3) nivelesDelLider[b] = alturaDeBanda(b)
        lider.avanzar(segundos, golpesDeBanda, nivelesDelLider, carrilesActivos >= 3)
        trazo.muestrear(tiempoMs, nivelesDelLider[0], nivelesDelLider[1], nivelesDelLider[2])
        val bandaOida = elegirBanda(golpesDeBanda)
        val carrilOido = if (bandaOida >= 0) carrilDeBanda(bandaOida) else -1
        for (banda in 0 until 3) {
            if (!golpesDeBanda[banda]) continue
            val carril = carrilDeBanda(banda)
            if (carril < 0) continue
            if (banda != bandaOida || tiempoMs < silencioHastaPorCarrilMs[carril]) ultimoGolpeOidoPorCarrilMs[carril] = tiempoMs
        }
        if (carrilOido >= 0 && tiempoMs >= silencioHastaPorCarrilMs[carrilOido]) {
            if (tiempoMs - tapHuerfano[carrilOido] <= MS_DE_TOQUE_ADELANTADO) {
                trazo.calificar(carrilOido, true, tapHuerfano[carrilOido])
                tapHuerfano[carrilOido] = Double.NEGATIVE_INFINITY
                notas.acertarSinNota()
                puntos += PUNTOS_BIEN
                acierroPendiente = Acierto.BIEN
                carrilPendiente = carrilOido
            } else {
                pedirNota(carrilOido)
            }
        }
        notas.avanzar(tiempoMs)
        val enGracia = tiempoMs < graciaHastaMs
        for (k in 0 until 3) {
            if (tapHuerfano[k] == Double.NEGATIVE_INFINITY || tiempoMs - tapHuerfano[k] < MS_DE_TOQUE_ADELANTADO) continue
            trazo.calificar(k, false, tapHuerfano[k])
            tapHuerfano[k] = Double.NEGATIVE_INFINITY
            falloDeNotaAhora = true
            carrilDelFalloAhora = k
            carrilPendiente = k
            notas.romperRacha()
            if (!enGracia && tiempoMs - ultimoCastigoPorTocarMs >= MS_ENTRE_CASTIGOS_POR_TOCAR) {
                ultimoCastigoPorTocarMs = tiempoMs
                agrietar()
            }
        }
        if (notas.falloAhora) {
            falloDeNotaAhora = true
            carrilDelFalloAhora = notas.carrilDelFallo
            if (!enGracia) agrietar()
        }
        for (banda in 0 until 3) {
            val carril = carrilDeBanda(banda)
            if (carril < 0) continue
            if (golpesDeBanda[banda]) segundosSinGolpe[banda] = 0f else segundosSinGolpe[banda] += segundos
            val puedeEmpezar = banda == lider.banda && !otraSostenida(banda)
            val sostenida = (puedeEmpezar || segundosSostenida[banda] > 0f) && tiempoMs >= silencioHastaPorCarrilMs[carril] && tiempoMs - ultimoFinDeSostenidoMs[carril] >= MS_ENTRE_SOSTENIDOS && alturaDeBanda(banda) >= UMBRAL_DE_SOSTENIDO && nivelAbsolutoDeBanda(banda, espectro) >= NIVEL_ABSOLUTO_PARA_SOSTENER && segundosSinGolpe[banda] >= SEGUNDOS_SIN_GOLPE_PARA_SOSTENER
            if (!sostenida) {
                if (segundosSostenida[banda] >= SEGUNDOS_PARA_RETENER) ultimoFinDeSostenidoMs[carril] = tiempoMs
                segundosSostenida[banda] = 0f
                retencionConfirmada[banda] = false
                retencionFallida[banda] = false
                continue
            }
            segundosSostenida[banda] += segundos
            if (segundosSostenida[banda] < SEGUNDOS_PARA_RETENER) continue
            if (teclasAbajo[carril]) {
                puntosPendientes += PUNTOS_POR_SEGUNDO_RETENIENDO * segundos
                val enteros = puntosPendientes.toInt()
                puntos += enteros
                puntosPendientes -= enteros
                if (!retencionConfirmada[banda] && segundosSostenida[banda] >= SEGUNDOS_PARA_RETENER + SEGUNDOS_DE_PRUEBA_DE_RETENCION) {
                    retencionConfirmada[banda] = true
                    trazo.calificarSostenida(carril, true, trazo.inicioDelUltimo(carril))
                    acierroPendiente = Acierto.PERFECTO
                    carrilPendiente = carril
                }
            } else if (!retencionConfirmada[banda] && !retencionFallida[banda] && segundosSostenida[banda] >= SEGUNDOS_PARA_RETENER + SEGUNDOS_DE_PRUEBA_DE_RETENCION) {
                retencionFallida[banda] = true
                trazo.calificar(carril, false, trazo.inicioDelUltimo(carril))
                falloDeNotaAhora = true
                carrilDelFalloAhora = carril
                if (!enGracia) agrietar()
            }
        }
        if (modo.segundosEnElModo >= SEGUNDOS_DEL_PIANO && !modo.pendiente) modo.pedirCambio(otroModo())
        if (modo.pendiente) modo.comenzarCambio()
    }

    private fun pedirNota(carril: Int) {
        val llegada = tiempoMs + retrasoMs + MS_DE_REACCION - edadActual
        val escala = factorDeSeparacionDeNotas()
        val cerca = tiempoMs - ultimaNotaMs < MS_ENTRE_NOTAS_DEL_PIANO * escala
        if (tiempoMs - ultimaNotaPorCarrilMs[carril] < MS_ENTRE_NOTAS_DE_UNA_TECLA * escala) {
            ultimoGolpeOidoPorCarrilMs[carril] = tiempoMs
            return
        }
        if (carril == 0 && cerca && carrilDeLaUltimaNota > 0) {
            if (notas.quitarPendiente(carrilDeLaUltimaNota, horaDeLaUltimaNota - 1.0)) {
                ultimoGolpeOidoPorCarrilMs[carrilDeLaUltimaNota] = tiempoMs
            }
            ultimaNotaMs = Double.NEGATIVE_INFINITY
        } else if (cerca) {
            ultimoGolpeOidoPorCarrilMs[carril] = tiempoMs
            return
        }
        if (notas.agregar(carril, llegada, SEPARACION_DE_NOTAS_MS, tiempoMs + retrasoMs.coerceIn(0.0, MAXIMO_RETRASO_DE_REFLEJO_MS))) {
            ultimaNotaMs = tiempoMs
            ultimaNotaPorCarrilMs[carril] = tiempoMs
            carrilDeLaUltimaNota = carril
            horaDeLaUltimaNota = llegada
        }
    }

    private fun agrietar() {
        if (tiempoMs - ultimaGrietaMs < MS_ENTRE_GRIETAS) return
        ultimaGrietaMs = tiempoMs
        grietas++
        if (grietas >= GRIETAS_POR_VERTICE) {
            grietas = 0
            if (!invulnerable) recibirDano(1, false)
        }
    }

    private fun recibirDano(costo: Int = 1, rompeLaRacha: Boolean = true) {
        vertices -= costo
        choqueAhora = true
        if (rompeLaRacha) rachaActual = 0
        invulnerableHastaMs = tiempoMs + if (predictor.periodoMs > 0.0) {
            min(MS_DE_INVULNERABILIDAD, 3 * predictor.periodoMs)
        } else {
            MS_DE_INVULNERABILIDAD
        }
        if (vertices <= VERTICES_PARA_PERDER) {
            fase = FaseDePartida.TERMINADA
            segundosDesdeElFinal = 0f
        }
    }

    private fun leadActualMs(): Double = LEAD_SUAVE_MS + (LEAD_DURO_MS - LEAD_SUAVE_MS) * intensidad.valor

    private fun beatsEntreOndas(factor: Float): Int {
        if (ondasPorGolpe > 0) return 1
        beatsDeseados = tiemposEntreOndas() / factor + restoDeBeats
        beatsUsados = max(1, kotlin.math.floor(beatsDeseados + 1e-4f).toInt())
        return beatsUsados
    }

    private fun tiemposEntreOndas(): Int = 3 - Math.round(2f * nivelAgudos)

    private fun ajustarLlegadas() {
        val periodo = predictor.periodoMs
        for (i in 0 until cantidadDeObstaculos) {
            if (resueltos[i] || llegadas[i] - tiempoMs <= periodo) continue
            val ajustada = predictor.golpeMasCercano(llegadas[i] - retrasoMs) + retrasoMs
            if (abs(ajustada - llegadas[i]) >= periodo / 2 || abs(ajustada - llegadas[i]) < 1e-9) continue
            if (!separadaDeLasDemas(ajustada, max(MS_ENTRE_ONDAS, periodo * 0.95), ondas[i])) continue
            if (hayPortal && abs(ajustada - portalLlegadaMs) < PORTAL_SEPARACION_MS) continue
            val cruce = cruceDelSeguidorMs()
            if (!cruce.isNaN() && abs(ajustada - cruce) < MS_LIBRES_ALREDEDOR_DEL_CRUCE) continue
            val vieja = llegadas[i]
            for (j in 0 until cantidadDeObstaculos) if (ondas[j] == ondas[i]) llegadas[j] = ajustada
            if (vieja == ultimaLlegadaMs) ultimaLlegadaMs = ajustada
        }
    }

    private fun separadaDeLasDemas(llegada: Double, minimoMs: Double, ondaPropia: Int): Boolean {
        for (i in 0 until cantidadDeObstaculos) {
            if (ondas[i] != ondaPropia && !resueltos[i] && abs(llegadas[i] - llegada) < minimoMs) return false
        }
        return true
    }

    private fun crearOnda(confiable: Boolean, golpe: Boolean) {
        val lead = leadActualMs()
        val factor = factorDeDificultad()
        val extra = min(obstaculosExtra, MAXIMO_EXTRA_POR_ONDA)
        val maximoPorOnda = Math.round((1f + 4f * nivelAgudos) * factor) + extra
        if (cantidadDeObstaculos + maximoPorOnda > MAXIMO_DE_OBSTACULOS) return
        var llegada: Double
        if (confiable) {
            val periodo = predictor.periodoMs
            if (ultimaLlegadaMs.isNaN()) {
                llegada = predictor.proximoGolpe(tiempoMs + lead - retrasoMs) + retrasoMs
            } else {
                llegada = predictor.golpeMasCercano(ultimaLlegadaMs + (beatsEntreOndas(factor)) * periodo - retrasoMs) + retrasoMs
                if (llegada - tiempoMs > lead) return
                if (llegada < tiempoMs + lead * 0.7) llegada = predictor.proximoGolpe(tiempoMs + lead - retrasoMs) + retrasoMs
            }
            if (llegada.isNaN()) return
            if (!separadaDeLasDemas(llegada, max(MS_ENTRE_ONDAS, periodo), -1)) return
            if (hayPortal && abs(llegada - portalLlegadaMs) < PORTAL_SEPARACION_MS) return
            if (!ultimaLlegadaMs.isNaN() && llegada - ultimaLlegadaMs < max(MS_ENTRE_ONDAS, periodo)) return
        } else {
            if (!golpe && ondasPorGolpe == 0 && obstaculosExtra == 0) return
            llegada = tiempoMs + lead
            val separacion = max(MS_ENTRE_ONDAS, (MS_SIN_RITMO_SUAVE - (MS_SIN_RITMO_SUAVE - MS_SIN_RITMO_DURO) * nivelAgudos) / factor)
            if (!ultimaLlegadaMs.isNaN() && llegada - ultimaLlegadaMs < separacion) return
            if (!separadaDeLasDemas(llegada, MS_ENTRE_ONDAS, -1)) return
            if (hayPortal && abs(llegada - portalLlegadaMs) < PORTAL_SEPARACION_MS) return
        }
        val cruce = cruceDelSeguidorMs()
        if (!cruce.isNaN() && abs(llegada - cruce) < MS_LIBRES_ALREDEDOR_DEL_CRUCE) return
        val antes = cantidadDeObstaculos
        poblarOnda(llegada, maximoPorOnda)
        val colocados = cantidadDeObstaculos - antes
        if (colocados > 0) {
            if (confiable && ondasPorGolpe == 0) restoDeBeats = beatsDeseados - beatsUsados
            if (ondasPorGolpe > 0) {
                ondasPorGolpe--
                golpesDeGravesContados++
                segundosDeUnaOndaPendiente = 0f
            }
            val usados = (colocados - (maximoPorOnda - extra)).coerceIn(0, extra)
            if (usados > 0) {
                obstaculosExtra -= usados
                golpesDeGravesContados += usados
                segundosDeUnaOndaPendiente = 0f
            }
        }
    }

    private fun poblarOnda(llegada: Double, cuantos: Int) {
        val mitad = MITAD_SUAVE + (MITAD_DURA - MITAD_SUAVE) * intensidad.valor
        val radioBase = RADIO_SUAVE + (RADIO_DURO - RADIO_SUAVE) * (0.3f * intensidad.valor + 0.7f * nivelAgudos)
        val dt = if (ultimaLlegadaMs.isNaN()) 2.0 else ((llegada - ultimaLlegadaMs) / 1000.0).coerceIn(0.2, 4.0)
        val alcance = (VELOCIDAD_JUSTA * dt - mitad).toFloat().coerceAtLeast(ALCANCE_MINIMO)
        val minimo = max(mitad + 0.05f, corredorAnterior - alcance)
        val maximo = min(1f - mitad - 0.05f, corredorAnterior + alcance)
        var corredor = if (maximo > minimo) minimo + azar() * (maximo - minimo) else corredorAnterior
        if (maximo > minimo) {
            for (intento in 0 until 3) {
                val otro = minimo + azar() * (maximo - minimo)
                if (abs(otro - jugadorY) > abs(corredor - jugadorY)) corredor = otro
            }
        }
        corredorAnterior = corredor
        val onda = siguienteOnda++
        var puestos = 0
        for (k in 0 until cuantos) {
            val radio = VibracionDeObstaculos.radioDeCreacion(radioBase, azar(), nivelAgudos)
            var y = Float.NaN
            if (k == 0 && abs(jugadorY - corredor) > mitad + radio + R_JUGADOR) {
                y = jugadorY
            } else {
                for (intento in 0 until 8) {
                    val candidato = MARGEN_Y + azar() * (1f - 2 * MARGEN_Y)
                    if (abs(candidato - corredor) >= mitad + radio) {
                        y = candidato
                        break
                    }
                }
            }
            if (y.isNaN()) continue
            val lugar = cantidadDeObstaculos
            ys[lugar] = y
            radios[lugar] = radio
            llegadas[lugar] = llegada
            resueltos[lugar] = false
            ids[lugar] = siguienteId++
            ondas[lugar] = onda
            exigentes[lugar] = abs(y - jugadorY) < radio + R_JUGADOR
            avisos[lugar] = (llegada - tiempoMs).toFloat()
            cantidadDeObstaculos++
            puestos++
        }
        if (puestos > 0) ultimaLlegadaMs = llegada
    }

    private fun resolver() {
        var i = 0
        while (i < cantidadDeObstaculos) {
            if (resueltos[i] || llegadas[i] > tiempoMs) {
                i++
                continue
            }
            val onda = ondas[i]
            var choca = false
            var exigia = false
            for (j in 0 until cantidadDeObstaculos) {
                if (ondas[j] != onda || resueltos[j]) continue
                resueltos[j] = true
                ultimaResolucionMs = tiempoMs
                if (abs(ys[j] - jugadorY) < radios[j] + R_JUGADOR) choca = true
                if (exigentes[j]) exigia = true
            }
            if (modo.transitando) {
                i++
                continue
            }
            if (choca) {
                if (!invulnerable) {
                    recibirDano()
                    if (fase == FaseDePartida.TERMINADA) return
                }
            } else {
                esquivadas++
                rachaActual++
                mejorRacha = max(mejorRacha, rachaActual)
                esquivaAhora = true
                puntos += PUNTOS_POR_ESQUIVAR * (1 + min(rachaActual, 20) / 5)
                if (exigia && vertices < MAXIMO_DE_VERTICES && tiempoMs - ultimaCuracionMs >= MS_ENTRE_CURACIONES) {
                    vertices++
                    ultimaCuracionMs = tiempoMs
                }
            }
            i++
        }
    }

    private fun sinObstaculosSinResolver(): Boolean {
        for (i in 0 until cantidadDeObstaculos) if (!resueltos[i]) return false
        return true
    }

    private fun limpiar() {
        var escritos = 0
        for (i in 0 until cantidadDeObstaculos) {
            if (resueltos[i] && xDelObstaculo(i) < MundoLateral.X_JUGADOR - 0.15f) continue
            if (escritos != i) {
                ys[escritos] = ys[i]
                radios[escritos] = radios[i]
                llegadas[escritos] = llegadas[i]
                resueltos[escritos] = resueltos[i]
                ids[escritos] = ids[i]
                ondas[escritos] = ondas[i]
                exigentes[escritos] = exigentes[i]
                avisos[escritos] = avisos[i]
            }
            escritos++
        }
        cantidadDeObstaculos = escritos
    }

    private fun azar(): Float {
        semilla = semilla xor (semilla shl 13)
        semilla = semilla xor (semilla ushr 17)
        semilla = semilla xor (semilla shl 5)
        return (semilla ushr 8) / 16777216f
    }

    companion object {
        const val VERTICES_INICIALES = 5
        const val MAXIMO_DE_VERTICES = 8
        const val VERTICES_PARA_PERDER = 2
        const val UMBRAL_DE_CONFIANZA = 0.35f
        const val R_JUGADOR = 0.045f
        const val MARGEN_Y = 0.08f
        const val MS_SOLIDO = 450f
        const val LEAD_SUAVE_MS = 1500.0
        const val LEAD_DURO_MS = 1000.0
        const val MS_ENTRE_ONDAS = 300.0
        private const val MS_DE_GRACIA_AL_ENTRAR_EN_OLA = 1200.0
        private const val MARGEN_AL_ENTRAR_EN_OLA = 0.06f
        const val ANTICIPO_DE_NOTAS_MS = 1800.0
        const val GRIETAS_POR_VERTICE = 3
        const val CARRILES_AL_EMPEZAR = 2
        const val SEGUNDOS_DE_AVISO_DEL_GIRO = 1.6f
        private const val PRIMER_GIRO_MIN = 12f
        private const val PRIMER_GIRO_EXTRA = 8f
        private const val GIRO_MIN = 16f
        private const val GIRO_EXTRA = 10f
        private const val MS_DE_GRACIA_AL_GIRAR = 900.0
        private const val MS_LIBRES_ALREDEDOR_DEL_CRUCE = 1000.0
        private const val COSENO_MINIMO_EN_MONIGOTE = 0.5f
        private const val ALCANCE_MINIMO = 0.1f
        private const val MAXIMO_DE_ONDAS_POR_GOLPE = 2
        private const val GOLPES_DE_MURO_MAXIMOS = 3
        private const val SEGUNDOS_PARA_OLVIDAR_LOS_MUROS = 6f
        private const val MAXIMO_DE_OBSTACULOS_EXTRA = 4
        private const val MAXIMO_EXTRA_POR_ONDA = 2
        private const val SEGUNDOS_DE_VIDA_DE_UN_GOLPE = 1.6f
        private const val MS_ENTRE_VUELCOS = 700.0
        private const val LEAD_DE_PINCHOS_MS = 1600.0
        private const val MS_MINIMOS_ENTRE_GRUPOS = 800.0
        private const val MS_ENTRE_PINCHOS_DEL_PAR = 650.0
        private const val PROBABILIDAD_DE_PAR_MAXIMA = 0.8f
        private const val ALTURA_UTIL_DEL_PINCHO = 0.85f
        const val PORTAL_ALCANCE_EN_OLA = 0.06f
        const val PORTAL_ALCANCE_EN_MONIGOTE = 0.15f
        private const val MARGEN_DEL_PORTAL_EN_OLA = 0.03f
        private const val MS_ENTRE_CURACIONES = 8000.0
        private const val SEPARACION_DE_NOTAS_MS = 120.0
        private const val MS_DE_REACCION = 110.0
        private const val MAXIMO_RETRASO_DE_REFLEJO_MS = 600.0
        private const val MS_DE_TOQUE_ADELANTADO = 160.0
        private const val MS_SIN_OTROS_TRAS_UN_BOMBO = 80.0
        private const val MS_DE_GRACIA_DEL_PIANO = 7000.0
        private const val MS_ENTRE_NOTAS_DEL_PIANO = 450.0
        private const val MS_DE_RESPETO_AL_LIDER = 500.0
        private const val MS_ENTRE_NOTAS_DE_UNA_TECLA = 700.0
        private const val MS_ENTRE_GRIETAS = 900.0
        private const val MS_ENTRE_SOSTENIDOS = 1500.0
        private const val MS_SIN_NOTAS_AL_EMPEZAR = 5000.0
        private const val MS_SIN_NOTAS_TRAS_TECLA_NUEVA = 4000.0
        private const val MS_DE_TOQUE_SOBRE_GOLPE_IGNORADO = 300.0
        private const val MS_ENTRE_CASTIGOS_POR_TOCAR = 600.0
        private const val SEGUNDOS_DEL_PIANO = 50f
        private const val SEGUNDOS_MINIMOS_PARA_TECLA_NUEVA = 14f
        private const val RACHA_PARA_TECLA_NUEVA = 8
        private const val SEGUNDOS_DE_LA_PISTA = 7f
        private const val UMBRAL_DE_SOSTENIDO = 0.5f
        private const val NIVEL_ABSOLUTO_PARA_SOSTENER = 0.25f
        private const val SEGUNDOS_SIN_GOLPE_PARA_SOSTENER = 0.35f
        private const val SEGUNDOS_PARA_RETENER = 0.7f
        private const val SEGUNDOS_DE_PRUEBA_DE_RETENCION = 0.5f
        private const val PUNTOS_POR_SEGUNDO_RETENIENDO = 40f
        const val PISTA_INICIAL = 1
        const val PISTA_TECLA_NUEVA = 2
        val SIN_GOLPES = BooleanArray(3)
        const val PORTAL_RADIO = 0.055f
        const val PUNTOS_POR_ESQUIVAR = 10
        const val PUNTOS_PERFECTO = 50
        const val PUNTOS_BIEN = 25
        const val PUNTOS_DEL_PORTAL = 100
        const val PUNTOS_POR_SEGUNDO_DE_RASTRO = 60f
        const val RADIO_DEL_RASTRO = 0.07f
        private const val PROBABILIDAD_DE_ATRAS = 0.4f
        private const val UMBRAL_DE_LA_VOZ = 0.55f
        private const val PASO_DEL_RASTRO = 0.06f
        private const val BIN_MEDIO_BAJO = 2
        private const val BIN_MEDIO_ALTO = 5
        const val PORTAL_ANTICIPO_MS = 3000.0
        private const val PORTAL_ESPERA_INICIAL = 6f
        private const val PORTAL_ESPERA_TRAS_FALLAR = 7f
        private const val PORTAL_REINTENTO = 0.7f
        private const val PORTAL_MINIMO_EN_EL_MODO = 14f
        private const val PORTAL_ESPACIO_MINIMO = 4f
        private const val PORTAL_ESPERA_ADELANTADA = 1f
        private const val DIFICULTAD_MAXIMA = 0.25f
        private const val DIFICULTAD_POR_PARTE = 0.15f
        private const val DIFICULTAD_POR_EXIGENCIA = 0.3f
        private const val EXIGENCIA_MEDIA = 0.3f
        private const val SEPARACION_DE_NOTAS_MEDIA_MS = 525f
        private const val FACTOR_MINIMO_DE_NOTAS = 0.8
        private const val FACTOR_MAXIMO_DE_NOTAS = 1.5
        private const val PORTAL_SEPARACION_MS = 700.0
        private const val SEGUNDOS_DE_NIVEL = 1.2f
        private const val MAXIMO_DE_OBSTACULOS = 32
        private const val SEGUNDOS_DE_SEGUIMIENTO = 0.05f
        private const val CALMA_MINIMA = 4f
        private const val CALMA_MAXIMA = 12f
        private const val MS_SIN_RITMO = 3500.0
        private const val MS_SIN_RITMO_SUAVE = 700.0
        private const val MS_SIN_RITMO_DURO = 400.0
        private const val MS_DE_INVULNERABILIDAD = 1500.0
        private const val VELOCIDAD_JUSTA = 1.1
        private const val MITAD_SUAVE = 0.17f
        private const val MITAD_DURA = 0.115f
        private const val RADIO_SUAVE = 0.055f
        private const val RADIO_DURO = 0.09f
    }
}
