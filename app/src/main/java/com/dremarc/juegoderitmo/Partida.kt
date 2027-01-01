package com.dremarc.juegoderitmo

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

enum class FaseDePartida { CALMA, JUGANDO, TERMINADA }

class Partida(
    private val mundo: MundoLateral,
    val predictor: PredictorDeRitmo = PredictorDeRitmo(),
    val intensidad: IntensidadDeCancion = IntensidadDeCancion(),
    val modo: ModoDeVista = ModoDeVista(),
    val seguidores: Seguidores = Seguidores(),
    val ola: Ola = Ola(),
    val notas: JuegoDeNotas = JuegoDeNotas(),
    val velocidadCancion: VelocidadDeLaCancion = VelocidadDeLaCancion(),
    val ritmoDeLaOla: RitmoDeLaOla = RitmoDeLaOla(),
    val monigote: Monigote = Monigote(),
    val pinchos: Pinchos = Pinchos(),
) {
    val seguidor: Seguidor
        get() = seguidores.primero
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
    var curacionParcial = 0f
        private set
    var aciertoDeOidoAhora = false
        private set
    var aciertoSecundarioAhora = Acierto.NADA
        private set
    var carrilDelSecundarioAhora = -1
        private set
    var secundarioDeOidoAhora = false
        private set
    var neutroDeNotaAhora = false
        private set
    var carrilDelNeutroAhora = -1
        private set
    var aspecto = 2.2f
    var sostenido = false
    var empujePedido = false
    var planeoPedido = false
    val embestida = EmbestidaDelMonigote()
    val balas = BalasDeLaNave()
    val caja = CajaSorpresa()
    val lanzadas = NotasLanzadas()
    val expansivas = NotasExpansivas()
    var resultadoDeLaCaja = -1
        private set
    var segundosDelResultado = 0f
        private set
    var portalPerdido = false
        private set
    val orbes = OrbesAtacantes()
    val efectos = EfectosDeEstado()
    var zen = false
    private var bandasAhora = SIN_GOLPES
    private val pasilloDeOrbes = object : PasilloDeOrbes {
        override fun suelo(x: Float): Float = mundo.perfil.sueloEn(x)
        override fun techo(x: Float): Float = mundo.perfil.techoEn(x)
        override val velocidadDelMundo: Float get() = mundo.velocidad
    }

    init {
        orbes.efectos = efectos
    }
    private var llegadaPlaneadaDeBalaMs = Double.NaN
    private var ultimaLlegadaDeBalaMs = Double.NEGATIVE_INFINITY
    private var segundosDeNave = 0f
    val lluvia = NotasDelMonigote()
    var indiceDeNota = 0
        private set
    var notasRotas = 0
        private set
    var embestidaAhora = false
        private set
    var retrasoMs = 0.0
    var conPortal = true
    var carrilDelAciertoAhora = -1
        private set
    var carrilDelFalloAhora = -1
        private set
    val reflejo = ReflejoDelPiano()
    val caidas = NotasPredichas()
    var notasQueCaen = true
    var guardadas: FuenteDeNotasGuardadas? = null
    var posicionDeLaCancionMs = -1L
    var puente: PuenteConLaApp? = null
    val calibrador = CalibradorDeSincronia()
    val bonoDeReflejoAhora = IntArray(CARRILES_DEL_JUEGO)
    private val bonoDeReflejoPendiente = IntArray(CARRILES_DEL_JUEGO)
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
    var modoFijo = false
        private set
    private var fijadoPorEleccion = false
    var alCambiarElHistorial: ((String) -> Unit)? = null

    init {
        modo.porEnergia = false
        cola.registrar(ColaDeModos.ORBE)
    }

    fun alternarModoFijo() {
        modoFijo = !modoFijo
        fijadoPorEleccion = false
        if (modoFijo) {
            hayPortal = false
            segundosParaElPortal = PORTAL_ESPERA_INICIAL
        }
    }

    fun cambiarDeModoYa() {
        if (modo.transitando || modo.pendiente || fase != FaseDePartida.JUGANDO) return
        hayPortal = false
        destinoDelPortal = otroModo()
        segundosParaElPortal = PORTAL_ESPERA_INICIAL
        irAlDestinoDelPortal()
    }

    fun entrar(historial: String?, elegido: Int = SIN_ELECCION) {
        modoFijo = false
        fijadoPorEleccion = false
        cola.cargar(historial)
        var s = semilla xor System.nanoTime().toInt()
        if (s == 0) s = 1
        semilla = s
        azar()
        azar()
        if (elegido in 0 until ColaDeModos.TOTAL) {
            iniciarEn(elegido)
            fijarPorEleccion()
        } else {
            iniciarEn(cola.elegir())
        }
    }

    fun aplicarEleccion(elegido: Int) {
        if (elegido !in 0 until ColaDeModos.TOTAL) {
            if (fijadoPorEleccion) {
                modoFijo = false
                fijadoPorEleccion = false
            }
            return
        }
        iniciarEn(elegido)
        fijarPorEleccion()
    }

    private fun fijarPorEleccion() {
        fijadoPorEleccion = fijadoPorEleccion || !modoFijo
        modoFijo = true
        hayPortal = false
        segundosParaElPortal = PORTAL_ESPERA_INICIAL
    }

    private fun iniciarEn(elegido: Int) {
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

    val modoParaRecord: Int get() = modoActual()

    private fun modoActual() = when (modo.escena) {
        Escena.PRIMERA_PERSONA -> ColaDeModos.PIANO
        Escena.OLA -> if (nave) ColaDeModos.NAVE else ColaDeModos.OLA
        Escena.MONIGOTE -> ColaDeModos.MONIGOTE
        Escena.ORBE -> ColaDeModos.ORBE
    }

    private fun centinela(e: Escena) = if (e == Escena.OLA || e == Escena.MONIGOTE) Escena.ORBE else e

    private fun anotar(m: Int) {
        if (zen) return
        cola.registrar(m)
        alCambiarElHistorial?.invoke(cola.guardar())
    }

    var destinoDelPortal = Escena.PRIMERA_PERSONA
        private set
    val rastro = RastroDeVoz()
    var puntos = 0
        private set(valor) {
            if (!zen || valor <= 0) field = valor
        }
    var sobreElRastro = false
        private set
    private var puntosPendientes = 0f
    private var segundosParaMuestra = 0f
    private var vozActivaAntes = false
    private var alturaDeLaVoz = 0.5f

    val salud: Float
        get() = ((vertices - VERTICES_PARA_PERDER - (grietas - curacionParcial) / GRIETAS_POR_VERTICE) /
            (MAXIMO_DE_VERTICES - VERTICES_PARA_PERDER)).coerceIn(0f, 1f)

    fun xDelPortal(): Float = MundoLateral.X_JUGADOR + ((portalLlegadaMs - tiempoMs) / 1000.0).toFloat() * mundo.velocidad

    val yDelJugador: Float
        get() {
            val base = jugadorY + (ola.y - jugadorY) * modo.mezclaOla
            return base + (monigote.y - base) * modo.mezclaMonigote
        }

    val velocidadDeLaOla: Float
        get() = mundo.velocidad * aspecto * ritmoDeLaOla.factor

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
    private var secundarioPendiente = Acierto.NADA
    private var carrilSecundarioPendiente = -1
    private var secundarioDeOidoPendiente = false
    private var deOidoPendiente = false
    private var neutroPendiente = false
    private var carrilNeutroPendiente = -1
    private var falloDeTocarPendiente = false
    private var carrilDelFalloPendiente = -1
    private var usandoGuardadas = false
    private var graciaHastaMs = 0.0
    private var pianoPreparado = false
    private var ultimoCastigoPorTocarMs = Double.NEGATIVE_INFINITY
    private val teclasAbajo = BooleanArray(CARRILES_DEL_JUEGO)
    private val tapHuerfano = DoubleArray(CARRILES_DEL_JUEGO) { Double.NEGATIVE_INFINITY }
    private val tapHuerfanoEnRafaga = BooleanArray(CARRILES_DEL_JUEGO)
    private val ultimoToquePorCarrilMs = DoubleArray(CARRILES_DEL_JUEGO) { Double.NEGATIVE_INFINITY }
    private val ultimoMaloPorCarrilMs = DoubleArray(CARRILES_DEL_JUEGO) { Double.NEGATIVE_INFINITY }
    private val ultimoAciertoPorCarrilMs = DoubleArray(CARRILES_DEL_JUEGO) { Double.NEGATIVE_INFINITY }
    private var inicioDeVentanaDeCuracionMs = Double.NEGATIVE_INFINITY
    private var curadoEnLaVentana = 0f
    private var edadActual = 0f
    private var ultimoGolpeDeAudioMs = Double.NEGATIVE_INFINITY
    private var ultimoAciertoDeOlaMs = Double.NEGATIVE_INFINITY
    private var ultimoGolpeGraveMs = Double.NEGATIVE_INFINITY
    private val segundosSinGolpe = FloatArray(3)
    private val segundosSostenida = FloatArray(3)
    private val retencionConfirmada = BooleanArray(3)
    private val retencionFallida = BooleanArray(3)
    private var ultimaGrietaMs = Double.NEGATIVE_INFINITY
    private var ultimaNotaMs = Double.NEGATIVE_INFINITY
    private var carrilDeLaUltimaNota = -1
    private var horaDeLaUltimaNota = Double.NEGATIVE_INFINITY
    private val ultimaNotaPorCarrilMs = DoubleArray(CARRILES_DEL_JUEGO) { Double.NEGATIVE_INFINITY }
    private val ultimoGolpeOidoPorCarrilMs = DoubleArray(CARRILES_DEL_JUEGO) { Double.NEGATIVE_INFINITY }
    private val silencioHastaPorCarrilMs = DoubleArray(CARRILES_DEL_JUEGO)
    private val ultimoFinDeSostenidoMs = DoubleArray(CARRILES_DEL_JUEGO) { Double.NEGATIVE_INFINITY }
    var pistaDelPiano = 0
        private set
    val trazo = TrazoDelPiano()
    private val lider = LiderDeBanda()
    private val liderDeMemoria = TeclasDeMemoria()
    val teclas = NivelDeTeclas()
    val separacion = SeparacionConDedos()
    var ofertaAutomatica = NivelDeTeclas.OFERTA_AUTOMATICA
    private val toquesDeLaSeparacion = DoubleArray(2) { Double.NEGATIVE_INFINITY }
    private var cuentaDeToquesDeLaSeparacion = 0
    private val divisionDeMedios = DivisionDeMedios()
    private val sostenidaPorCompletar = BooleanArray(CARRILES_DEL_JUEGO)
    private val sostenidaTomadaPerfecta = BooleanArray(CARRILES_DEL_JUEGO)
    private var restoDeMultiplicador = 0f
    private var preguntaPorSilenciaHecha = false
    private var mascaraDeMemoria = 0
    private val nivelesDelLider = FloatArray(3)
    private var ultimoGolpeDelLiderMs = Double.NEGATIVE_INFINITY
    val bandaLider: Int
        get() = lider.banda

    val hayCuatroTeclas: Boolean
        get() = teclas.hayCuatro && carrilesActivos >= 3

    val divisionDeTeclas: Float
        get() = if (carrilesActivos >= 3) teclas.division else 0f

    val multiplicadorDePuntos: Float
        get() = teclas.multiplicador

    val multiplicadorDeRacha = MultiplicadorDeRacha()

    private fun racha(acierto: Acierto) {
        multiplicadorDeRacha.activo = !zen
        when (acierto) {
            Acierto.PERFECTO -> multiplicadorDeRacha.perfecto()
            Acierto.NADA -> multiplicadorDeRacha.fallo()
            Acierto.BIEN -> multiplicadorDeRacha.bien()
        }
    }

    fun alCambiarLaCancion() {
        teclas.cancionTermino()
    }

    fun carrilEnFoco(carril: Int): Boolean {
        val banda = NivelDeTeclas.bandaDeCarril(carril)
        return if (usandoGuardadas && mascaraDeMemoria != 0) (mascaraDeMemoria shr banda) and 1 == 1 else banda == lider.banda
    }

    val aciertoDelCarrilAhora = Array(CARRILES_DEL_JUEGO) { Acierto.NADA }
    val aciertoDeOidoDelCarrilAhora = BooleanArray(CARRILES_DEL_JUEGO)
    val falloDelCarrilAhora = BooleanArray(CARRILES_DEL_JUEGO)
    private val aciertoPendientePorCarril = Array(CARRILES_DEL_JUEGO) { Acierto.NADA }
    private val deOidoPendientePorCarril = BooleanArray(CARRILES_DEL_JUEGO)
    private val falloPendientePorCarril = BooleanArray(CARRILES_DEL_JUEGO)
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

    val relojDeLaCancionMs: Double get() = relojDeLaCancion

    fun sembrarRitmo(periodoMs: Double, faseDeCancionMs: Double): Boolean {
        val q = relojDeLaCancion
        if (q.isNaN()) return false
        if (predictor.periodoMs <= 0.0 && periodoMs > 0.0) {
            var f = (faseDeCancionMs - q) % periodoMs
            if (f < 0.0) f += periodoMs
            predictor.sembrar(periodoMs, f, CONFIANZA_DE_RITMO_GUARDADO)
            caidas.sembrarTempo(60000.0 / periodoMs)
        }
        return true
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
        seguidores.reiniciar(1.5f)
        velocidadCancion.reiniciar()
        ritmoDeLaOla.reiniciar()
        mundo.pasillo.reiniciar()
        ola.reiniciar()
        reiniciarLasBalas()
        orbes.despejar()
        efectos.limpiar()
        ultimoGolpeDeAudioMs = Double.NEGATIVE_INFINITY
        ultimoAciertoDeOlaMs = Double.NEGATIVE_INFINITY
        ola.y = 0.5f
        sostenido = false
        notas.reiniciar()
        caidas.reiniciar()
        caidasRetiradas = 0
        cancelarCalibracion()
        grietas = 0
        curacionParcial = 0f
        acierroPendiente = Acierto.NADA
        secundarioPendiente = Acierto.NADA
        limpiarPorCarril()
        deOidoPendiente = false
        neutroPendiente = false
        escenaAnterior = centinela(modo.escena)
        olaActiva = false
        nivelGraves = 0f
        nivelAgudos = 0f
        monigote.reiniciar()
        pinchos.reiniciar()
        reiniciarLaMochila()
        saltoPendiente = false
        ultimoVuelcoMs = Double.NEGATIVE_INFINITY
        puntos = 0
        puntosPendientes = 0f
        multiplicadorDeRacha.reiniciar()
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
        teclas.reiniciar()
        separacion.reiniciar()
        cuentaDeToquesDeLaSeparacion = 0
        restoDeMultiplicador = 0f
        preguntaPorSilenciaHecha = false
        sobreElRastro = false
        vozActivaAntes = false
        rastro.reiniciar()
        reiniciarLaCaja()
        seguirLaEscena(true)
        hayPortal = false
        portalPerdido = false
        portalRecogidoAhora = false
        segundosParaElPortal = PORTAL_ESPERA_INICIAL
        segundosDesdeElPortal = PORTAL_ESPACIO_MINIMO
        parteAnterior = PartesDeLaCancion.Parte.CALMA
        restoDeBeats = 0f
    }

    val segundosSinAudio: Float get() = segundosInactiva

    val ritmoConocido: Boolean get() = cancionReconocida()

    private fun cancionReconocida(): Boolean =
        (predictor.confianza >= UMBRAL_DE_CONFIANZA && predictor.periodoMs > 0.0) || fuenteGuardadaLista() != null

    fun tocarEnLaOla(tapMs: Double = Double.NaN): Acierto {
        if (!juegoActivo || !modo.enOla || modo.transitando || fase != FaseDePartida.JUGANDO) return Acierto.NADA
        val t = if (tapMs.isNaN()) tiempoMs else tapMs.coerceIn(tiempoMs - MS_MAXIMOS_DE_TOQUE_ATRASADO, tiempoMs + MS_MAXIMOS_DE_TOQUE_ADELANTADO)
        if (tiempoMs - ultimoAciertoDeOlaMs < MS_ENTRE_ACIERTOS_EN_OLA) return Acierto.NADA
        val tAudio = t - edadActual
        val cercaDeLaPrediccion = predictor.confianza >= UMBRAL_DE_CONFIANZA && predictor.periodoMs > 0.0 &&
            abs(tAudio - predictor.golpeMasCercano(tAudio)) <= JuegoDeNotas.VENTANA_BIEN_MS
        val cercaDeUnGolpe = abs(tAudio - ultimoGolpeDeAudioMs) <= JuegoDeNotas.VENTANA_BIEN_MS
        if (!cercaDeLaPrediccion && !cercaDeUnGolpe) return Acierto.NADA
        ultimoAciertoDeOlaMs = tiempoMs
        puntos += PUNTOS_BIEN
        acierroPendiente = Acierto.BIEN
        carrilPendiente = 1
        deOidoPendiente = false
        return Acierto.BIEN
    }

    fun tocarNota(carril: Int, tapMs: Double = Double.NaN): Acierto {
        if (calibrando) {
            tocarCalibracion()
            return Acierto.NADA
        }
        if (!juegoActivo) return Acierto.NADA
        if (!modo.enPrimeraPersona || modo.transitando || fase != FaseDePartida.JUGANDO) return Acierto.NADA
        if (carril !in 0 until CARRILES_DEL_JUEGO || (carril == 1 && carrilesActivos < 3) || (carril == NivelDeTeclas.CARRIL_DIVIDIDO && !teclas.hayCuatro)) return Acierto.NADA
        val t = if (tapMs.isNaN()) tiempoMs else tapMs.coerceIn(tiempoMs - MS_MAXIMOS_DE_TOQUE_ATRASADO, tiempoMs + MS_MAXIMOS_DE_TOQUE_ADELANTADO)
        trazo.tocar(carril, tiempoMs)
        val enRafaga = tiempoMs - ultimoToquePorCarrilMs[carril] < MS_DE_TOQUE_DOBLE || tiempoMs - ultimoMaloPorCarrilMs[carril] < MS_ANTIMACHACAR
        ultimoToquePorCarrilMs[carril] = tiempoMs
        val banda = NivelDeTeclas.bandaDeCarril(carril)
        var resultado = notas.tocar(carril, t, ventanaCompletaDeCaidaMs())
        val tomaPerfecta = resultado == Acierto.PERFECTO
        val deMemoria = resultado == Acierto.PERFECTO && notas.caidaDelAcierto && esCaidaGuardada(carril, notas.claveDelAcierto)
        val sostenidaDeMemoria = resultado != Acierto.NADA && notas.caidaDelAcierto && esSostenidaGuardada(carril, notas.claveDelAcierto)
        if (resultado == Acierto.PERFECTO && (!deMemoria || sostenidaDeMemoria)) resultado = Acierto.BIEN
        if (resultado != Acierto.NADA) {
            ultimoAciertoPorCarrilMs[carril] = tiempoMs
            trazo.calificar(carril, true, tiempoMs)
            racha(resultado)
            sumarPuntos(if (resultado == Acierto.PERFECTO) PUNTOS_PERFECTO else PUNTOS_BIEN)
            guardarAcierroAnterior()
            acierroPendiente = resultado
            carrilPendiente = carril
            aciertoPendientePorCarril[carril] = resultado
            if (notas.caidaDelAcierto) {
                retirarCaidaTocada(carril, notas.claveDelAcierto)
                sostenidaPorCompletar[carril] = sostenidaDeMemoria
                sostenidaTomadaPerfecta[carril] = sostenidaDeMemoria && tomaPerfecta
                deOidoPendiente = false
                if (deMemoria && !zen) guardadas?.confirmarPerfecto(notas.claveDelAcierto.toInt(), banda, correccionDeOido(carril, notas.claveDelAcierto))
                if (!enRafaga) curarPorAcierto(false, resultado == Acierto.PERFECTO)
            } else {
                val bono = reflejo.registrar(t - notas.aparicionDelAcierto)
                sumarPuntos(bono)
                if (bono > 0) bonoDeReflejoPendiente[carril] = bono
                deOidoPendiente = true
                if (!zen) guardadas?.confirmarDeOido(banda)
                if (!enRafaga) curarPorAcierto(true, resultado == Acierto.PERFECTO)
            }
            deOidoPendientePorCarril[carril] = deOidoPendiente
        } else if (tiempoMs - ultimoAciertoPorCarrilMs[carril] < MS_DE_TOQUE_REPETIDO_IGNORADO) {
            trazo.perdonar(carril, tiempoMs)
        } else if (abs(tiempoMs - objetivoRetiradoPorCarrilMs[carril]) <= JuegoDeNotas.VENTANA_BIEN_MS) {
            ultimoMaloPorCarrilMs[carril] = tiempoMs
            trazo.perdonar(carril, tiempoMs)
            if (usandoGuardadas) {
                neutroPendiente = true
                carrilNeutroPendiente = carril
            }
        } else if (segundosSostenida[banda] <= 0f && tiempoMs - ultimoGolpeOidoPorCarrilMs[carril] > MS_DE_TOQUE_SOBRE_GOLPE_IGNORADO + retrasoMs) {
            if (tapHuerfano[carril] == Double.NEGATIVE_INFINITY) {
                tapHuerfano[carril] = tiempoMs
                tapHuerfanoEnRafaga[carril] = enRafaga
            } else if (usandoGuardadas && !(carril == 1 && separacion.ocupada)) {
                avisarMal(carril)
            }
            ultimoMaloPorCarrilMs[carril] = tiempoMs
        } else {
            ultimoMaloPorCarrilMs[carril] = tiempoMs
            trazo.perdonar(carril, tiempoMs)
            if (usandoGuardadas && segundosSostenida[banda] <= 0f) avisarMal(carril)
        }
        if (resultado == Acierto.NADA && carril < NivelDeTeclas.TECLAS_DE_LA_SENAL && teclas.aceptaElGesto) registrarGestoDeLasTresTeclas(carril)
        return resultado
    }

    private fun separacionPermitida(): Boolean =
        SeparacionConDedos.GESTO_ABRIR_DEDOS_ACTIVO && juegoActivo && modo.enPrimeraPersona && !modo.transitando && fase == FaseDePartida.JUGANDO &&
            carrilesActivos >= 3 && !hayCuatroTeclas && modo.segundosEnElModo >= SeparacionConDedos.SEGUNDOS_MINIMOS_DE_PIANO &&
            ((teclas.estado == NivelDeTeclas.Estado.TRES && !teclas.armado) || teclas.manual)

    fun separacionAlTocar(dedo: Int, x: Float, y: Float, ancho: Float, alto: Float, juzgada: Boolean) {
        val antes = separacion.ocupada
        separacion.alTocar(dedo, x, y, tiempoMs, ancho, alto, separacionPermitida(), juzgada)
        if (separacion.ocupada && (!antes || separacion.evaluando)) {
            if (cuentaDeToquesDeLaSeparacion < 2) toquesDeLaSeparacion[cuentaDeToquesDeLaSeparacion++] = trazo.inicioDelUltimo(1)
        }
        if (!separacion.ocupada) cuentaDeToquesDeLaSeparacion = 0
        aplicarSeparacion()
    }

    fun separacionAlMover(dedo: Int, x: Float, y: Float) {
        separacion.alMover(dedo, x, y, tiempoMs)
        aplicarSeparacion()
    }

    fun separacionAlSoltar(dedo: Int) {
        separacion.alSoltar(dedo, tiempoMs)
        if (!separacion.ocupada) cuentaDeToquesDeLaSeparacion = 0
        aplicarSeparacion()
    }

    private fun aplicarSeparacion() {
        if (separacion.evaluando && !teclas.manual) teclas.empezarManual()
        if (separacion.evaluando) teclas.moverManual(separacion.progreso)
        if (separacion.consumirCompletada()) {
            teclas.completarManual()
            consumirToquesDeLaSeparacion()
        }
        if (separacion.consumirCancelada()) teclas.cancelarManual()
    }

    private fun consumirToquesDeLaSeparacion() {
        for (i in 0 until cuentaDeToquesDeLaSeparacion) trazo.perdonar(1, toquesDeLaSeparacion[i])
        cuentaDeToquesDeLaSeparacion = 0
        tapHuerfano[1] = Double.NEGATIVE_INFINITY
        tapHuerfanoEnRafaga[1] = false
        ultimoMaloPorCarrilMs[1] = Double.NEGATIVE_INFINITY
        falloPendientePorCarril[1] = false
        if (carrilDelFalloPendiente == 1) {
            falloDeTocarPendiente = false
            carrilDelFalloPendiente = -1
        }
    }

    private fun hayNotasCercaDeLosMedios(): Boolean {
        for (i in 0 until notas.cantidad) {
            if (notas.estado(i) != JuegoDeNotas.PENDIENTE || notas.carril(i) != 1) continue
            val faltan = notas.tiempo(i) - tiempoMs
            if (faltan >= -JuegoDeNotas.VENTANA_BIEN_MS && faltan <= MS_SIN_NOTAS_PARA_EL_GESTO) return true
        }
        return false
    }

    private fun atenderAnuncioDelCuarto() {
        if (!teclas.anunciando) return
        if (fase != FaseDePartida.JUGANDO || modo.transitando || !modo.enPrimeraPersona) {
            teclas.cancelarAnuncio()
            return
        }
        if (!teclas.listaParaSubirSola()) return
        if (!hayNotasCercaDeLosMedios() && !separacion.ocupada) teclas.subirSolo()
        else if (teclas.segundosAnunciando >= NivelDeTeclas.ESPERA_MAXIMA_SEGUNDOS) teclas.cancelarAnuncio()
    }

    private fun registrarGestoDeLasTresTeclas(carril: Int) {
        if (!teclas.registrarToque(carril, tiempoMs, hayNotasCercaDeLasTresTeclas())) return
        for (k in 0 until NivelDeTeclas.TECLAS_DE_LA_SENAL) {
            tapHuerfano[k] = Double.NEGATIVE_INFINITY
            tapHuerfanoEnRafaga[k] = false
            ultimoMaloPorCarrilMs[k] = Double.NEGATIVE_INFINITY
            falloPendientePorCarril[k] = false
            trazo.perdonar(k, trazo.inicioDelUltimo(k))
        }
        if (carrilDelFalloPendiente in 0 until NivelDeTeclas.TECLAS_DE_LA_SENAL) {
            falloDeTocarPendiente = false
            carrilDelFalloPendiente = -1
        }
    }

    private fun hayNotasCercaDeLasTresTeclas(): Boolean {
        for (i in 0 until notas.cantidad) {
            if (notas.estado(i) != JuegoDeNotas.PENDIENTE || notas.carril(i) !in 0 until NivelDeTeclas.TECLAS_DE_LA_SENAL) continue
            val faltan = notas.tiempo(i) - tiempoMs
            if (faltan >= -JuegoDeNotas.VENTANA_BIEN_MS && faltan <= MS_SIN_NOTAS_PARA_EL_GESTO) return true
        }
        return false
    }

    private fun sumarPuntos(base: Int) {
        puntos += base
        multiplicadorDeRacha.activo = !zen
        val extra = base * (multiplicadorDeRacha.factor(teclas.multiplicador) - 1f)
        if (extra == 0f) return
        restoDeMultiplicador += extra
        val enteros = restoDeMultiplicador.toInt()
        puntos += enteros
        restoDeMultiplicador -= enteros
    }

    private fun completarSostenida(carril: Int) {
        sostenidaPorCompletar[carril] = false
        trazo.calificarSostenida(carril, true, trazo.inicioDelUltimo(carril))
        if (!sostenidaTomadaPerfecta[carril]) return
        guardarAcierroAnterior()
        acierroPendiente = Acierto.PERFECTO
        carrilPendiente = carril
        aciertoPendientePorCarril[carril] = Acierto.PERFECTO
        deOidoPendientePorCarril[carril] = false
        deOidoPendiente = false
        racha(Acierto.PERFECTO)
        sumarPuntos(PUNTOS_PERFECTO - PUNTOS_BIEN)
        curar(CURACION_PERFECTO - CURACION_POR_ACIERTO, false)
    }

    private fun guardarAcierroAnterior() {
        if (acierroPendiente == Acierto.NADA || carrilPendiente !in 0 until CARRILES_DEL_JUEGO) return
        secundarioPendiente = acierroPendiente
        carrilSecundarioPendiente = carrilPendiente
        secundarioDeOidoPendiente = deOidoPendiente
    }

    private fun limpiarPorCarril() {
        for (c in 0 until CARRILES_DEL_JUEGO) {
            aciertoPendientePorCarril[c] = Acierto.NADA
            deOidoPendientePorCarril[c] = false
            falloPendientePorCarril[c] = false
            aciertoDelCarrilAhora[c] = Acierto.NADA
            aciertoDeOidoDelCarrilAhora[c] = false
            falloDelCarrilAhora[c] = false
        }
    }

    private fun avisarMal(carril: Int) {
        falloPendientePorCarril[carril] = true
        falloDeTocarPendiente = true
        carrilDelFalloPendiente = carril
    }

    val mejorRachaFinal: Int get() = max(mejorRacha, notas.mejorRacha)

    val ventanaGreatMs: Double get() = JuegoDeNotas.VENTANA_BIEN_MS

    fun ventanaCompletaDeCaidaMs(): Double = FRACCION_DE_PRECISION_DE_CAIDA * caidas.duracionDeCaidaS * 1000.0

    private fun correccionDeOido(carril: Int, clave: Double): Int {
        for (i in 0 until CAPACIDAD_DE_CAIDAS) {
            if (cViva[i] && cGuardada[i] && cTecla[i] == carril && cClave[i] == clave) {
                val c = cCorreccion[i]
                return if (c.isNaN()) FusionDeNotas.SIN_OIDO else Math.round(c).toInt()
            }
        }
        return FusionDeNotas.SIN_OIDO
    }

    private fun esSostenidaGuardada(carril: Int, clave: Double): Boolean {
        for (i in 0 until CAPACIDAD_DE_CAIDAS) {
            if (cViva[i] && cGuardada[i] && cTecla[i] == carril && cClave[i] == clave) return cDuracion[i] > 0.0
        }
        return false
    }

    private fun esCaidaGuardada(carril: Int, clave: Double): Boolean {
        for (i in 0 until CAPACIDAD_DE_CAIDAS) {
            if (cViva[i] && cGuardada[i] && cTecla[i] == carril && cClave[i] == clave) return true
        }
        return false
    }

    private fun curarPorAcierto(deOido: Boolean, perfecto: Boolean = false) {
        var cantidad = if (perfecto) {
            if (deOido) CURACION_PERFECTO_DE_OIDO else CURACION_PERFECTO
        } else {
            if (deOido) CURACION_DE_OIDO else CURACION_POR_ACIERTO
        }
        if (notas.racha > 0 && notas.racha % RACHA_DE_BONO_DE_VIDA == 0) cantidad += CURACION_DE_RACHA
        curar(cantidad, deOido)
    }

    private fun curar(pedidas: Float, limitar: Boolean) {
        if (fase != FaseDePartida.JUGANDO) return
        var grietasSanadas = pedidas
        if (limitar) {
            if (tiempoMs - inicioDeVentanaDeCuracionMs >= MS_DE_VENTANA_DE_CURACION) {
                inicioDeVentanaDeCuracionMs = tiempoMs
                curadoEnLaVentana = 0f
            }
            grietasSanadas = min(pedidas, MAXIMO_CURADO_POR_VENTANA - curadoEnLaVentana)
            if (grietasSanadas <= 0f) return
            curadoEnLaVentana += grietasSanadas
        }
        curacionParcial += grietasSanadas
        while (curacionParcial >= 1f) {
            curacionParcial -= 1f
            if (grietas > 0) {
                grietas--
            } else if (vertices < MAXIMO_DE_VERTICES) {
                vertices++
                grietas = GRIETAS_POR_VERTICE - 1
            } else {
                curacionParcial = 0f
                return
            }
        }
        if (vertices >= MAXIMO_DE_VERTICES && grietas == 0) curacionParcial = 0f
    }

    fun teclaAbajo(tecla: Int, abajo: Boolean) {
        if (tecla in teclasAbajo.indices) {
            teclasAbajo[tecla] = abajo
            trazo.sostener(tecla, abajo, tiempoMs)
        }
    }

    private val sinPeligroActivo: Boolean
        get() = fase == FaseDePartida.CALMA || fase == FaseDePartida.JUGANDO

    fun saltar(): Boolean {
        if (!modo.enMonigote || modo.transitando || !sinPeligroActivo) return false
        val salto = monigote.saltar()
        if (salto) saltoPendiente = true
        return salto
    }

    private fun reiniciarLaMochila() {
        embestida.reiniciar()
        lluvia.reiniciar()
        empujePedido = false
        planeoPedido = false
        indiceDeNota = 0
        notasRotas = 0
        embestidaAhora = false
    }

    fun embestir(): Boolean {
        if (!modo.enMonigote || modo.transitando || !sinPeligroActivo) return false
        if (!embestida.iniciar()) return false
        embestidaAhora = true
        return true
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
        capturaNueva: Boolean = true,
        pocoGrave: Float = 0f,
    ) {
        caidas.pocoGrave = pocoGrave
        capturaNuevaAhora = capturaNueva
        bandasAhora = golpesDeBanda
        juegoActivo = activo
        edadActual = edadDelAudioMs.coerceIn(0f, 80f)
        choqueAhora = false
        esquivaAhora = false
        if (falloDeTocarPendiente) {
            notas.romperRacha()
            racha(Acierto.NADA)
        }
        falloDeNotaAhora = falloDeTocarPendiente
        carrilDelFalloAhora = if (falloDeTocarPendiente) carrilDelFalloPendiente else -1
        falloDeTocarPendiente = false
        portalRecogidoAhora = false
        subioDeNivelAhora = false
        saltoAhora = saltoPendiente
        saltoPendiente = false
        embestidaAhora = false
        for (c in 0 until CARRILES_DEL_JUEGO) {
            aciertoDelCarrilAhora[c] = aciertoPendientePorCarril[c]
            aciertoDeOidoDelCarrilAhora[c] = deOidoPendientePorCarril[c] && aciertoPendientePorCarril[c] != Acierto.NADA
            falloDelCarrilAhora[c] = falloPendientePorCarril[c]
            aciertoPendientePorCarril[c] = Acierto.NADA
            deOidoPendientePorCarril[c] = false
            falloPendientePorCarril[c] = false
        }
        aciertoDeNotaAhora = acierroPendiente
        carrilDelAciertoAhora = if (acierroPendiente != Acierto.NADA) carrilPendiente else -1
        acierroPendiente = Acierto.NADA
        aciertoDeOidoAhora = deOidoPendiente && aciertoDeNotaAhora != Acierto.NADA
        deOidoPendiente = false
        aciertoSecundarioAhora = secundarioPendiente
        carrilDelSecundarioAhora = if (secundarioPendiente != Acierto.NADA) carrilSecundarioPendiente else -1
        secundarioDeOidoAhora = secundarioDeOidoPendiente && secundarioPendiente != Acierto.NADA
        secundarioPendiente = Acierto.NADA
        secundarioDeOidoPendiente = false
        neutroDeNotaAhora = neutroPendiente
        carrilDelNeutroAhora = if (neutroPendiente) carrilNeutroPendiente else -1
        neutroPendiente = false
        for (c in 0 until CARRILES_DEL_JUEGO) {
            bonoDeReflejoAhora[c] = bonoDeReflejoPendiente[c]
            bonoDeReflejoPendiente[c] = 0
        }
        confirmadoAhora.fill(false)
        cantidadDeDestellos = 0
        if (avanzarCalibracion(segundos, activo, golpe, edadDelAudioMs, golpeDeGraves)) return
        if (fase == FaseDePartida.TERMINADA) {
            segundosDesdeElFinal += segundos
            return
        }
        if (!activo) {
            moverSinPeligro(segundos)
            segundosInactiva += segundos
            if (segundosInactiva >= SEGUNDOS_INACTIVA_PARA_OLVIDAR && !caidasOlvidadas) olvidarLasCaidas()
            if (segundosInactiva >= SEGUNDOS_SIN_AUDIO_PARA_PREGUNTAR && !preguntaPorSilenciaHecha) {
                preguntaPorSilenciaHecha = true
                teclas.cancionTermino()
            }
            return
        }
        segundosInactiva = 0f
        preguntaPorSilenciaHecha = false
        caidasOlvidadas = false
        if (segundos <= 0f) return

        tiempoMs += segundos * 1000.0
        segundosJugados += segundos
        val tiempoDelAudio = max(0.0, tiempoMs - edadDelAudioMs.coerceIn(0f, 80f))
        predictor.agregar(subida, tiempoDelAudio)
        if (golpe) ultimoGolpeDeAudioMs = tiempoDelAudio
        intensidad.avanzar(segundos, tiempoMs, golpe, espectro, predictor.bpm)
        mundo.intensidad = intensidad.valor
        velocidadCancion.avanzar(segundos, predictor.bpm, intensidad.valor)
        mundo.factorDeVelocidad = velocidadCancion.factor
        ritmoDeLaOla.avanzar(segundos, cancionReconocida(), predictor.bpm, intensidad.valor)
        ola.tamano.avanzar(segundos)
        mundo.aspecto = aspecto
        val suavizado = 1f - exp(-segundos / SEGUNDOS_DE_NIVEL)
        nivelGraves += (mundo.alturaGraves - nivelGraves) * suavizado
        nivelAgudos += (mundo.alturaAgudos - nivelAgudos) * suavizado
        modo.avanzar(segundos, mundo.elevacion)
        muestrearLaVoz(segundos, espectro)
        seguirLaEscena()
        vigilarLaCancion(segundos)
        alimentarCaidas(golpesDeBanda, segundos)

        avanzarLosEfectos(segundos)
        seguirAlDedo(segundos)

        if (fase == FaseDePartida.CALMA) {
            moverLaOlaOElMonigoteSinPeligro(segundos)
            segundosEnCalma += segundos
            val ritmoListo = segundosEnCalma >= CALMA_MINIMA && predictor.confianza >= UMBRAL_DE_CONFIANZA
            val cancionConocida = segundosEnCalma >= CALMA_CON_CANCION_CONOCIDA && fuenteGuardadaLista() != null
            if (ritmoListo || cancionConocida || segundosEnCalma >= CALMA_MAXIMA) {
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
            avanzarLaOla(segundos, golpe)
            return
        }

        val confiable = predictor.confianza >= UMBRAL_DE_CONFIANZA && predictor.periodoMs > 0.0
        if (confiable) ajustarLlegadas()
        if (!modo.transitando && !modo.pendiente) crearOnda(confiable, golpe)
        resolver()
        if (fase == FaseDePartida.TERMINADA) return
        avanzarElSeguidor(segundos, golpeDeGraves)
        if (fase == FaseDePartida.TERMINADA) return
        avanzarLosOrbes(segundos, golpesDeBanda)
        if (fase == FaseDePartida.TERMINADA) return
        if (modo.pendiente && sinObstaculosSinResolver() && seguidores.todosAusentes()) modo.comenzarCambio()
        limpiar()
    }

    private fun seguirAlDedo(segundos: Float) {
        if (modo.enOla && !modo.transitando) return
        olaActiva = false
        val factor = efectos.factorDeMovimiento
        if (factor <= 0f) return
        val paso = (objetivoY - jugadorY) * (1f - exp(-segundos / SEGUNDOS_DE_SEGUIMIENTO))
        val limite = OrbesAtacantes.VELOCIDAD_DEL_JUGADOR_EN_ORBE * factor * segundos
        jugadorY += if (factor < 1f) paso.coerceIn(-limite, limite) else paso
    }

    private fun avanzarLosEfectos(segundos: Float) {
        if (zen || modo.enPrimeraPersona || modo.enMonigote || fase != FaseDePartida.JUGANDO) {
            efectos.limpiar()
            return
        }
        efectos.avanzar(segundos)
        while (efectos.tomarQuemadura()) quemar()
    }

    private fun quemar() {
        choqueAhora = true
        grietas++
        if (grietas >= GRIETAS_POR_VERTICE) {
            grietas = 0
            recibirDano(1, false)
        }
    }

    private fun moverLaOlaOElMonigoteSinPeligro(segundos: Float) {
        despedirYAvanzarSalientes(segundos)
        if (modo.transitando) return
        if (modo.enMonigote) {
            monigote.planeando = planeoPedido
            monigote.empujando = empujePedido
            monigote.avanzar(segundos)
            embestida.avanzar(segundos)
        } else if (modo.enOla) {
            ola.avanzar(segundos, sostenido, velocidadDeLaOla)
            jugadorY = ola.y
            objetivoY = ola.y
        }
    }

    private fun moverSinPeligro(segundos: Float) {
        if (segundos <= 0f) return
        modo.animar(segundos)
        seguirLaEscena()
        if (modo.enOla) olaActiva = false
        seguirAlDedo(segundos)
        moverLaOlaOElMonigoteSinPeligro(segundos)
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
            if (portalPerdido) {
                if (xDelPortal() < PORTAL_X_DE_RETIRO) {
                    hayPortal = false
                    portalPerdido = false
                }
                return
            }
            if (hayPinchoCerca(portalLlegadaMs, PORTAL_SEPARACION_MS / 2)) {
                hayPortal = false
                segundosParaElPortal = PORTAL_REINTENTO
                return
            }
            if (tiempoMs < portalLlegadaMs) return
            segundosDesdeElPortal = 0f
            val alcance = if (modo.enOla) PORTAL_ALCANCE_EN_OLA else if (modo.enMonigote) PORTAL_ALCANCE_EN_MONIGOTE else PORTAL_RADIO + R_JUGADOR
            if (abs(yDelPortal - yDelJugador) < alcance) {
                hayPortal = false
                portalRecogidoAhora = true
                puntos += PUNTOS_DEL_PORTAL
                abrirLaCaja()
            } else {
                portalPerdido = true
                segundosParaElPortal = PORTAL_ESPERA_TRAS_FALLAR
            }
            return
        }
        if (modoFijo) return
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
            val suelo = mundo.perfil.sueloEn(x) + Ola.RADIO_GRANDE + MARGEN_DEL_PORTAL_EN_OLA
            val techo = mundo.perfil.techoEn(x) - Ola.RADIO_GRANDE - MARGEN_DEL_PORTAL_EN_OLA
            val medio = (suelo + techo) / 2f
            (if (techo > suelo) (if (azar() < 0.5f) suelo else techo) else medio).coerceIn(MARGEN_Y, 1f - MARGEN_Y)
        } else {
            MARGEN_Y + 0.05f + azar() * (1f - 2 * MARGEN_Y - 0.1f)
        }
        portalLlegadaMs = llegada
        destinoDelPortal = otroModo()
        portalPerdido = false
        hayPortal = true
        segundosDesdeElPortal = 0f
    }

    private fun abrirLaCaja() {
        if (!modo.enOla || zen || modo.transitando) {
            irAlDestinoDelPortal()
            return
        }
        val resultado = caja.sortear(vertices >= MAXIMO_DE_VERTICES, ola.tamano.grande)
        resultadoDeLaCaja = resultado
        segundosDelResultado = 0f
        when (resultado) {
            CajaSorpresa.NOTAS_LANZADAS -> lanzadas.lanzar()
            CajaSorpresa.NOTAS_EXPANSIVAS -> {
                expansivas.iniciar(MundoLateral.X_JUGADOR, ola.y)
                invulnerableHastaMs = max(invulnerableHastaMs, tiempoMs + NotasExpansivas.DURACION * 1000.0)
            }
            CajaSorpresa.GRANDE -> ola.tamano.agrandar(CajaSorpresa.SEGUNDOS_GRANDE)
            CajaSorpresa.VIDA -> {
                vertices = CajaSorpresa.vidaTras(vertices, MAXIMO_DE_VERTICES)
                grietas = 0
                curacionParcial = 0f
            }
            CajaSorpresa.INVERTIR -> caja.invertir()
            else -> {
                irAlDestinoDelPortal()
                return
            }
        }
        segundosParaElPortal = PORTAL_ESPERA_INICIAL
        modoDelPortal = -1
    }

    val textoDeLaCaja: String
        get() = if (resultadoDeLaCaja >= 0 && segundosDelResultado < CajaSorpresa.SEGUNDOS_DEL_TEXTO) CajaSorpresa.texto(resultadoDeLaCaja) else ""

    private fun reiniciarLaCaja() {
        caja.reiniciar()
        lanzadas.reiniciar()
        expansivas.reiniciar()
        resultadoDeLaCaja = -1
        segundosDelResultado = 0f
    }

    private fun avanzarLasNotasDeLaCaja(segundos: Float) {
        caja.avanzar(segundos)
        if (resultadoDeLaCaja >= 0) segundosDelResultado += segundos
        lanzadas.avanzar(segundos, MundoLateral.X_JUGADOR, ola.y)
        for (i in 0 until NotasLanzadas.CAPACIDAD) {
            if (!lanzadas.viva(i)) continue
            if (choncaLaNota(lanzadas.x(i), lanzadas.y(i))) {
                lanzadas.consumir(i)
                notasRotas++
                puntos += PUNTOS_POR_ROMPER
            }
        }
        expansivas.avanzar(segundos)
        if (expansivas.limpiarAhora) limpiarElMapa()
    }

    private fun choncaLaNota(x: Float, y: Float): Boolean {
        val radio = NotasLanzadas.RADIO
        for (i in 0 until balas.cantidad) {
            if (balas.resuelta(i)) continue
            val dx = (balas.x(i) - x) * aspecto
            if (balas.hayBajaEn(i) && hypot(dx, balas.yBaja(i) - y) < radio + BalasDeLaNave.RADIO_BALA) {
                balas.quitar(i)
                return true
            }
            if (balas.hayAltaEn(i) && hypot(dx, balas.yAlta(i) - y) < radio + BalasDeLaNave.RADIO_BALA) {
                balas.quitar(i)
                return true
            }
        }
        for (i in 0 until orbes.cantidadDeOrbes) {
            if (hypot((orbes.xDelOrbe(i) - x) * aspecto, orbes.yDelOrbe(i) - y) < radio + OrbesAtacantes.RADIO_DEL_ORBE) {
                orbes.quitarElOrbe(i)
                return true
            }
        }
        for (i in 0 until orbes.cantidadDeDisparos) {
            if (hypot((orbes.xDelDisparo(i) - x) * aspecto, orbes.yDelDisparo(i) - y) < radio + OrbesAtacantes.RADIO_DEL_ORBE) {
                orbes.quitarElDisparo(i)
                return true
            }
        }
        return false
    }

    private fun limpiarElMapa() {
        balas.reiniciar()
        orbes.despejar()
        efectos.limpiar()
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
            if (escena == Escena.OLA && modo.transitando) ola.y = dentroDelPasillo(CENTRO_DE_ENTRADA_DE_LA_OLA)
            return
        }
        reiniciarLasBalas()
        orbes.despejar()
        efectos.limpiar()
        if (escena == Escena.OLA) {
            if (!reentrada) nave = decidirLaNave()
            golpesDeMuro = 0
            segundosSinMuro = 0f
            ola.reiniciar()
            ola.inercia = nave
            segundosParaElGiro = PRIMER_GIRO_MIN + PRIMER_GIRO_EXTRA * azar()
            ola.y = dentroDelPasillo(CENTRO_DE_ENTRADA_DE_LA_OLA)
        } else if (escenaAnterior == Escena.OLA) {
            jugadorY = ola.y
            objetivoY = ola.y
        }
        if (escena == Escena.MONIGOTE) {
            monigote.reiniciar()
            pinchos.reiniciar()
            reiniciarLaMochila()
            ultimoVuelcoMs = Double.NEGATIVE_INFINITY
        } else if (escenaAnterior == Escena.MONIGOTE) {
            jugadorY = monigote.y.coerceIn(MARGEN_Y, 1f - MARGEN_Y)
            objetivoY = jugadorY
            pinchos.reiniciar()
            reiniciarLaMochila()
        }
        if (escena != Escena.PRIMERA_PERSONA) notas.limpiar()
        limpiarElPiano()
        hayPortal = false
        segundosParaElPortal = PORTAL_ESPERA_INICIAL
        seguidores.despedirTodos(nivelGraves)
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
        reiniciarLasBalas()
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

    private var radioPrevioDeLaOla = 0f

    private fun avanzarLaOla(segundos: Float, golpe: Boolean) {
        despedirYAvanzarSalientes(segundos)
        if (!olaActiva) {
            olaActiva = true
            radioPrevioDeLaOla = ola.radio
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
        ola.avanzar(segundos, caja.controles(sostenido), velocidadDeLaOla * efectos.factorDeMovimiento)
        val suelo = mundo.perfil.sueloEn(MundoLateral.X_JUGADOR)
        val techo = mundo.perfil.techoEn(MundoLateral.X_JUGADOR)
        val radioAhora = ola.radio
        if (radioAhora > radioPrevioDeLaOla && mundo.perfil.cantidad > 1 && suelo + radioAhora <= techo - radioAhora) {
            ola.y = ola.y.coerceIn(suelo + radioAhora, techo - radioAhora)
        }
        radioPrevioDeLaOla = radioAhora
        val choca = mundo.perfil.cantidad > 1 && (ola.y - ola.radio < suelo || ola.y + ola.radio > techo)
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
        avanzarLasNotasDeLaCaja(segundos)
        if (nave) {
            avanzarLasBalas(segundos, golpe)
            if (fase == FaseDePartida.TERMINADA) return
        }
        avanzarLosOrbes(segundos, bandasAhora)
        if (fase == FaseDePartida.TERMINADA) return
        if (modo.pendiente) modo.comenzarCambio()
        cantidadDeObstaculos = 0
        notas.limpiar()
    }

    private fun reiniciarLasBalas() {
        reiniciarLaCaja()
        balas.reiniciar()
        llegadaPlaneadaDeBalaMs = Double.NaN
        ultimaLlegadaDeBalaMs = Double.NEGATIVE_INFINITY
        segundosDeNave = 0f
    }

    private fun avanzarLasBalas(segundos: Float, golpe: Boolean) {
        segundosDeNave += segundos
        balas.avanzar(mundo.desplazamiento, MundoLateral.X_JUGADOR, ola.y, ola.radio, aspecto)
        if (balas.golpeAhora && !invulnerable && !modo.transitando) {
            recibirDano()
            if (fase == FaseDePartida.TERMINADA) return
        }
        if (balas.esquivadasAhora > 0 && !modo.transitando) {
            for (k in 0 until balas.esquivadasAhora) {
                esquivadas++
                rachaActual++
                mejorRacha = max(mejorRacha, rachaActual)
                puntos += PUNTOS_POR_ESQUIVAR * (1 + min(rachaActual, 20) / 5)
            }
            esquivaAhora = true
        }
        if (modo.pendiente || modo.transitando || segundosDeNave < SEGUNDOS_SIN_BALAS_AL_ENTRAR || mundo.perfil.cantidad < PERFIL_MINIMO_PARA_BALAS) return
        crearBalas(golpe)
    }

    private fun crearBalas(golpe: Boolean) {
        val velocidad = mundo.velocidad
        if (velocidad <= 0f) return
        val adelanto = (BALAS_X_DE_NACIMIENTO - MundoLateral.X_JUGADOR) / velocidad * 1000.0
        val confiable = predictor.confianza >= UMBRAL_DE_CONFIANZA && predictor.periodoMs > 0.0
        val llegada: Double
        if (confiable) {
            if (llegadaPlaneadaDeBalaMs.isNaN()) {
                val periodo = predictor.periodoMs
                val separacion = max(BalasDeLaNave.MS_MINIMOS_ENTRE_COMPUERTAS, BALAS_BEATS_ENTRE_COMPUERTAS * periodo)
                val desde = max(tiempoMs + adelanto, ultimaLlegadaDeBalaMs + separacion)
                llegadaPlaneadaDeBalaMs = predictor.proximoGolpe(desde - retrasoMs) + retrasoMs
            }
            if (llegadaPlaneadaDeBalaMs.isNaN() || tiempoMs + adelanto < llegadaPlaneadaDeBalaMs) return
            llegada = llegadaPlaneadaDeBalaMs
            llegadaPlaneadaDeBalaMs = Double.NaN
        } else {
            if (!golpe || tiempoMs + adelanto - ultimaLlegadaDeBalaMs < BALAS_MS_SIN_RITMO) return
            llegada = tiempoMs + adelanto
        }
        ultimaLlegadaDeBalaMs = llegada
        if (hayPortal && abs(llegada - portalLlegadaMs) < PORTAL_SEPARACION_MS) return
        balas.colocar(
            mundo.perfil, mundo.desplazamiento, velocidad, MundoLateral.X_JUGADOR,
            llegada, tiempoMs, ola.y, velocidadDeLaOla, nivelAgudos,
        )
    }

    private fun avanzarElMonigote(segundos: Float, golpe: Boolean, golpeDeGraves: Boolean) {
        monigote.planeando = planeoPedido
        monigote.empujando = empujePedido
        monigote.avanzar(segundos)
        embestida.avanzar(segundos)
        avanzarLaLluviaDeNotas(segundos, golpe)
        val confiable = predictor.confianza >= UMBRAL_DE_CONFIANZA && predictor.periodoMs > 0.0
        if (!monigote.cayendoAlOtroLado && !modo.pendiente) crearPinchos(confiable, golpe)
        resolverPinchos()
        if (fase == FaseDePartida.TERMINADA) return
        avanzarElSeguidor(segundos, golpeDeGraves)
        if (fase == FaseDePartida.TERMINADA) return
        if (modo.pendiente) modo.comenzarCambio()
        cantidadDeObstaculos = 0
        notas.limpiar()
        pinchos.limpiar(tiempoMs, mundo.velocidad)
    }

    private fun avanzarLaLluviaDeNotas(segundos: Float, golpe: Boolean) {
        if (golpe) indiceDeNota = (indiceDeNota + 1) % NotasDelMonigote.CANTIDAD_DE_TONOS
        val signo = if (monigote.invertido) -1f else 1f
        lluvia.alimentar(
            segundos, monigote.propulsando && !modo.pendiente, tiempoMs,
            monigote.y + signo * DESPLAZAMIENTO_DE_LA_MOCHILA, monigote.invertido, indiceDeNota,
        )
        lluvia.avanzar(segundos)
        val rotos = lluvia.romperPinchos(pinchos) + lluvia.romperSeguidores(seguidores, tiempoMs, mundo.velocidad, aspecto, nivelGraves)
        if (rotos > 0) {
            notasRotas += rotos
            puntos += PUNTOS_POR_ROMPER * rotos
        }
    }

    val puedeVoltear: Boolean
        get() = juegoActivo && modo.enMonigote && !modo.transitando && fase == FaseDePartida.JUGANDO &&
            !monigote.cayendoAlOtroLado && tiempoMs - ultimoVuelcoMs >= MS_ENTRE_VUELCOS

    fun fijarGravedad(arriba: Boolean): Boolean {
        if (!modo.enMonigote || modo.transitando || !sinPeligroActivo) return false
        if (monigote.invertido == arriba || monigote.cayendoAlOtroLado) return false
        if (juegoActivo && tiempoMs - ultimoVuelcoMs < MS_ENTRE_VUELCOS) return false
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
        if (hayCruceCerca(llegada)) return
        if (azar() < PROBABILIDAD_DE_PAR_DE_CIRCULOS) {
            val extension = ParesDeCirculos.extension(azar())
            pinchos.agregarPar(llegada, ParesDeCirculos.centro(azar(), extension), extension)
            return
        }
        val enElTecho = azar() < 0.5f
        pinchos.agregar(llegada, enElTecho)
        if (azar() < nivelAgudos * PROBABILIDAD_DE_PAR_MAXIMA) {
            val periodo = predictor.periodoMs
            val separacion = if (confiable) Math.round(MS_ENTRE_PINCHOS_DEL_PAR / periodo).coerceAtLeast(1) * periodo else MS_ENTRE_PINCHOS_DEL_PAR
            val segunda = llegada + separacion
            val choqueConElOrbe = hayCruceCerca(segunda)
            if (!(hayPortal && abs(segunda - portalLlegadaMs) < PORTAL_SEPARACION_MS) && !choqueConElOrbe) pinchos.agregar(segunda, enElTecho)
        }
    }

    private fun resolverPinchos() {
        for (i in 0 until pinchos.cantidad) {
            if (pinchos.resuelto(i)) continue
            val dt = tiempoMs - pinchos.llegada(i) + embestida.desplazamientoEnMs(mundo.velocidad)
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
            val golpeado = if (pinchos.esPar(i)) {
                ParesDeCirculos.toca(pinchos.centro(i), pinchos.extension(i), monigote.y, monigote.invertido)
            } else {
                val alturaSobreElPincho = if (pinchos.enElTecho(i)) Monigote.TECHO_Y - monigote.y else monigote.y - Monigote.SUELO_Y
                alturaSobreElPincho < Pinchos.ALTURA * ALTURA_UTIL_DEL_PINCHO
            }
            if (golpeado) {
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

    fun xDeLaNota(i: Int): Float = MundoLateral.X_JUGADOR + ((lluvia.llegada(i) - tiempoMs) / 1000.0).toFloat() * mundo.velocidad

    private fun despedirYAvanzarSalientes(segundos: Float) {
        seguidores.despedirTodos(nivelGraves)
        for (s in seguidores.lista) {
            if (s.fase == FaseDelSeguidor.SALIENDO) s.avanzar(segundos, aspecto, MundoLateral.X_JUGADOR, yDelJugador, nivelGraves, false, false)
        }
    }

    private fun avanzarElSeguidor(segundos: Float, golpeDeGraves: Boolean) {
        val puede = fase == FaseDePartida.JUGANDO && !modo.transitando && !modo.pendiente && !modo.enOla
        seguidores.avanzarTiempo(segundos)
        if (puede) atenderUnGolpeDeGraves(segundos, golpeDeGraves) else seguidores.cancelarPendientes()
        seguidores.factorDeRefractario = if (modo.enMonigote) FACTOR_DE_REFRACTARIO_EN_MONIGOTE else 1f
        val atras = nivelGraves >= 0.55f || azar() < PROBABILIDAD_DE_ATRAS
        val coseno = if (modo.enMonigote) COSENO_MINIMO_EN_MONIGOTE else Seguidor.COSENO_MINIMO_PARA_FIJAR
        for (s in seguidores.lista) {
            s.avanzar(
                segundos, aspecto, MundoLateral.X_JUGADOR, yDelJugador, nivelGraves, atras, puede,
                puedeFijar = elCruceEstaLibre(s),
                cosenoMinimoParaFijar = coseno,
                factorDeVelocidad = velocidadCancion.factor,
            )
            if (modo.transitando) s.pedirSalida(nivelGraves)
            val xDelMonigote = if (modo.enMonigote) MundoLateral.X_JUGADOR + embestida.x else MundoLateral.X_JUGADOR
            if (s.golpeo(xDelMonigote, yDelJugador, aspecto, R_JUGADOR)) {
                s.deshacerse(nivelGraves)
                if (!invulnerable && !modo.transitando) recibirDano()
                if (fase == FaseDePartida.TERMINADA) return
            }
        }
    }

    private fun avanzarLosOrbes(segundos: Float, golpesDeBanda: BooleanArray) {
        val enOla = modo.enOla
        val puede = fase == FaseDePartida.JUGANDO && !modo.transitando && !modo.pendiente && (modo.escena == Escena.ORBE || enOla)
        orbes.pasillo = if (enOla) pasilloDeOrbes else null
        orbes.velocidadDelJugador = if (enOla) velocidadDeLaOla else OrbesAtacantes.VELOCIDAD_DEL_JUGADOR_EN_ORBE
        orbes.fuerzaDeBanda[OrbesAtacantes.TIPO_GRAVE] = nivelGraves
        orbes.fuerzaDeBanda[OrbesAtacantes.TIPO_MEDIO] = mundo.alturaMedios
        orbes.fuerzaDeBanda[OrbesAtacantes.TIPO_AGUDO] = nivelAgudos
        val radio = if (enOla) ola.radio else R_JUGADOR
        orbes.avanzar(segundos, puede, golpesDeBanda, intensidad.valor, MundoLateral.X_JUGADOR, yDelJugador, aspecto, radio)
        if (!orbes.golpeAhora || zen || invulnerable) return
        val elemento = orbes.elementoDelGolpe
        efectos.aplicar(elemento)
        if (elemento == EfectosDeEstado.ELEMENTO_FUEGO) return
        recibirDano()
        if (elemento == EfectosDeEstado.ELEMENTO_HIELO && efectos.congelado) {
            invulnerableHastaMs = max(invulnerableHastaMs, tiempoMs + (EfectosDeEstado.SEGUNDOS_CONGELADO + MARGEN_TRAS_CONGELAR) * 1000.0)
        }
    }

    private fun cruceDelSeguidorMs(s: Seguidor): Double {
        val segundosDelCruce = s.segundosParaCruzar(MundoLateral.X_JUGADOR, aspecto, nivelGraves, velocidadCancion.factor)
        return if (segundosDelCruce.isInfinite()) Double.NaN else tiempoMs + segundosDelCruce * 1000.0
    }

    private fun hayCruceCerca(ms: Double): Boolean {
        for (s in seguidores.lista) {
            if (!s.residente && s.fase != FaseDelSeguidor.AVISO && s.fase != FaseDelSeguidor.FIJO) continue
            val cruce = cruceDelSeguidorMs(s)
            if (!cruce.isNaN() && abs(ms - cruce) < MS_LIBRES_ALREDEDOR_DEL_CRUCE) return true
        }
        return false
    }

    private fun elCruceEstaLibre(s: Seguidor): Boolean {
        val cruce = cruceDelSeguidorMs(s)
        if (cruce.isNaN()) return true
        if (hayObstaculoCerca(cruce, MS_LIBRES_ALREDEDOR_DEL_CRUCE) || hayPinchoCerca(cruce, MS_LIBRES_ALREDEDOR_DEL_CRUCE) || cruce - ultimaResolucionMs < MS_LIBRES_ALREDEDOR_DEL_CRUCE) return false
        for (o in seguidores.lista) {
            if (o === s || (o.fase != FaseDelSeguidor.AVISO && o.fase != FaseDelSeguidor.FIJO)) continue
            val otro = cruceDelSeguidorMs(o)
            if (!otro.isNaN() && abs(otro - cruce) < MS_ENTRE_CRUCES) return false
        }
        return true
    }

    private fun tamanoDelPico(): Float {
        val alto = mundo.alturaGraves
        return (0.65f * alto + 0.7f * max(0f, alto - nivelGraves)).coerceIn(0f, 1f)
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
        val llamados = seguidores.llamarPorPico(tamanoDelPico())
        if (llamados > 0) {
            golpesDeGravesContados++
            seguidoresLlamados += llamados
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
        teclas.reiniciar()
        separacion.reiniciar()
        cuentaDeToquesDeLaSeparacion = 0
        divisionDeMedios.reiniciar()
        sostenidaPorCompletar.fill(false)
        sostenidaTomadaPerfecta.fill(false)
        carrilesActivos = CARRILES_AL_EMPEZAR
        graciaHastaMs = 0.0
        pistaDelPiano = 0
        segundosDeLaPista = 0f
        trazo.reiniciar()
        reflejo.reiniciar()
        limpiarCaidas()
        ultimoAciertoPorCarrilMs.fill(Double.NEGATIVE_INFINITY)
        bonoDeReflejoPendiente.fill(0)
        bonoDeReflejoAhora.fill(0)
        deOidoPendiente = false
        neutroPendiente = false
        lider.reiniciar()
        liderDeMemoria.reiniciar()
        usandoGuardadas = false
        ultimoGolpeDelLiderMs = Double.NEGATIVE_INFINITY
        falloDeTocarPendiente = false
        ultimaGrietaMs = Double.NEGATIVE_INFINITY
        ultimaNotaMs = Double.NEGATIVE_INFINITY
        carrilDeLaUltimaNota = -1
        horaDeLaUltimaNota = Double.NEGATIVE_INFINITY
        for (k in 0 until CARRILES_DEL_JUEGO) {
            ultimaNotaPorCarrilMs[k] = Double.NEGATIVE_INFINITY
            ultimoGolpeOidoPorCarrilMs[k] = Double.NEGATIVE_INFINITY
            silencioHastaPorCarrilMs[k] = 0.0
            ultimoFinDeSostenidoMs[k] = Double.NEGATIVE_INFINITY
            teclasAbajo[k] = false
            sostenidaGuardadaHasta[k] = Double.NEGATIVE_INFINITY
            tapHuerfano[k] = Double.NEGATIVE_INFINITY
            tapHuerfanoEnRafaga[k] = false
            ultimoToquePorCarrilMs[k] = Double.NEGATIVE_INFINITY
            ultimoMaloPorCarrilMs[k] = Double.NEGATIVE_INFINITY
        }
        for (k in 0 until 3) {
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

    private fun fuenteGuardadaLista(): FuenteDeNotasGuardadas? {
        if (!notasQueCaen) return null
        val fuente = guardadas ?: return null
        return if (fuente.activa && !relojDeLaCancion.isNaN()) fuente else null
    }

    private fun carrilDeBanda(banda: Int): Int = if (banda == 1 && carrilesActivos < 3) -1 else banda

    private fun bandaDeCarril(carril: Int): Int = if (carril == 1 && carrilesActivos < 3) -1 else NivelDeTeclas.bandaDeCarril(carril)

    private fun elegirBanda(golpesDeBanda: BooleanArray, soloGuia: Boolean): Int {
        if (golpesDeBanda[0]) ultimoGolpeGraveMs = tiempoMs
        val guia = lider.banda
        if (golpesDeBanda[guia] && (guia != 1 || carrilesActivos >= 3)) {
            ultimoGolpeDelLiderMs = tiempoMs
            return guia
        }
        if (soloGuia || tiempoMs - ultimoGolpeDelLiderMs < MS_DE_RESPETO_AL_LIDER) return -1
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
        despedirYAvanzarSalientes(segundos)
        if (pistaDelPiano != 0) {
            segundosDeLaPista += segundos
            if (segundosDeLaPista >= SEGUNDOS_DE_LA_PISTA) pistaDelPiano = 0
        }
        val fuenteConocida = fuenteGuardadaLista()
        if (fuenteConocida != null && !usandoGuardadas && pianoPreparado) graciaHastaMs = max(graciaHastaMs, tiempoMs + MS_DE_GRACIA_TRAS_SALTO)
        usandoGuardadas = fuenteConocida != null
        if (!pianoPreparado) {
            pianoPreparado = true
            graciaHastaMs = tiempoMs + MS_DE_GRACIA_DEL_PIANO
            for (k in 0 until 3) silencioHastaPorCarrilMs[k] = tiempoMs + (if (fuenteConocida != null) 0.0 else MS_SIN_NOTAS_AL_EMPEZAR)
            pistaDelPiano = PISTA_INICIAL
            segundosDeLaPista = 0f
        }
        if (fuenteConocida != null && carrilesActivos < RutaDeToques.CARRILES_DEL_PIANO) {
            carrilesActivos = RutaDeToques.CARRILES_DEL_PIANO
            silencioHastaPorCarrilMs[1] = 0.0
        }
        if (carrilesActivos < RutaDeToques.CARRILES_DEL_PIANO && modo.segundosEnElModo >= SEGUNDOS_MINIMOS_PARA_TECLA_NUEVA && notas.racha >= RACHA_PARA_TECLA_NUEVA) {
            carrilesActivos = RutaDeToques.CARRILES_DEL_PIANO
            subioDeNivelAhora = true
            silencioHastaPorCarrilMs[1] = tiempoMs + MS_SIN_NOTAS_TRAS_TECLA_NUEVA
            graciaHastaMs = tiempoMs + MS_DE_GRACIA_DEL_PIANO
            pistaDelPiano = PISTA_TECLA_NUEVA
            segundosDeLaPista = 0f
            notas.limpiar()
            limpiarCaidas()
            for (k in 0 until CARRILES_DEL_JUEGO) ultimoGolpeOidoPorCarrilMs[k] = tiempoMs
        }
        teclas.avanzar(segundos)
        separacion.avanzar(tiempoMs, separacionPermitida())
        aplicarSeparacion()
        atenderAnuncioDelCuarto()
        if (teclas.llegoACuatroAhora) alLlegarACuatro()
        liderDeMemoria.topeDeNotasPorSegundo = if (teclas.hayCuatro) TOPE_DE_NOTAS_CON_CUATRO else TeclasDeMemoria.MAX_NOTAS_POR_SEGUNDO
        if (fase == FaseDePartida.JUGANDO && teclas.puedeOfrecer() &&
            modo.segundosEnElModo >= SEGUNDOS_MINIMOS_PARA_CUATRO && notas.racha >= RACHA_PARA_CUATRO && !hayNotasCercaDeLasTresTeclas() && !separacion.ocupada
        ) {
            if (carrilesActivos < RutaDeToques.CARRILES_DEL_PIANO) {
                carrilesActivos = RutaDeToques.CARRILES_DEL_PIANO
                subioDeNivelAhora = true
                silencioHastaPorCarrilMs[1] = tiempoMs + MS_SIN_NOTAS_TRAS_TECLA_NUEVA
            }
            if (ofertaAutomatica) teclas.anunciar() else teclas.armar()
        }
        for (b in 0 until 3) nivelesDelLider[b] = alturaDeBanda(b)
        lider.avanzar(segundos, golpesDeBanda, nivelesDelLider, carrilesActivos >= 3)
        if (fuenteConocida != null) {
            val ahoraCancion = (relojDeLaCancion + tiempoMs - retrasoMs).toLong()
            mascaraDeMemoria = liderDeMemoria.mascaraEn(fuenteConocida, ahoraCancion)
            if (mascaraDeMemoria != 0 && (mascaraDeMemoria shr lider.banda) and 1 == 0) {
                val principal = liderDeMemoria.principalEn(fuenteConocida, ahoraCancion)
                if (principal in 0 until 3) lider.ceder(principal)
            }
        } else {
            mascaraDeMemoria = 0
            liderDeMemoria.reiniciar()
        }
        notas.carrilLiderAhora = carrilDeBanda(lider.banda)
        trazo.muestrear(tiempoMs, nivelesDelLider[0], nivelesDelLider[1], nivelesDelLider[2], nivelesDelLider[1])
        sincronizarCaidas(golpesDeBanda, fuenteConocida)
        val bandaOida = elegirBanda(golpesDeBanda, fuenteConocida != null)
        var oidas = if (bandaOida >= 0) 1 shl bandaOida else 0
        if (fuenteConocida != null && mascaraDeMemoria != 0) {
            oidas = 0
            for (b in 0 until 3) if (golpesDeBanda[b] && (mascaraDeMemoria shr b) and 1 == 1) oidas = oidas or (1 shl b)
        }
        for (banda in 0 until 3) {
            if (!golpesDeBanda[banda]) continue
            val carril = carrilDeBanda(banda)
            if (carril < 0) continue
            if ((oidas shr banda) and 1 == 0 || tiempoMs < silencioHastaPorCarrilMs[carril]) marcarGolpeOido(carril)
        }
        for (banda in 0 until 3) {
            if ((oidas shr banda) and 1 == 0) continue
            var carrilOido = carrilDeBanda(banda)
            val medioEnVivo = banda == NivelDeTeclas.CARRIL_DE_LOS_MEDIOS && hayCuatroTeclas && fuenteConocida == null
            if (medioEnVivo) carrilOido = divisionDeMedios.siguienteEnVivo()
            if (carrilOido >= 0 && tiempoMs >= silencioHastaPorCarrilMs[carrilOido]) oirGolpe(carrilOido)
            if (medioEnVivo) {
                val otro = if (carrilOido == NivelDeTeclas.CARRIL_DIVIDIDO) NivelDeTeclas.CARRIL_DE_LOS_MEDIOS else NivelDeTeclas.CARRIL_DIVIDIDO
                if (tiempoMs >= silencioHastaPorCarrilMs[otro]) oirGolpe(otro, false)
            }
        }
        if (hayCuatroTeclas && fuenteConocida != null && (oidas shr 1) and 1 == 1 && tiempoMs >= silencioHastaPorCarrilMs[NivelDeTeclas.CARRIL_DIVIDIDO]) oirGolpe(NivelDeTeclas.CARRIL_DIVIDIDO, false)
        notas.avanzar(tiempoMs)
        val enGracia = tiempoMs < graciaHastaMs
        for (k in 0 until CARRILES_DEL_JUEGO) {
            if (tapHuerfano[k] == Double.NEGATIVE_INFINITY || tiempoMs - tapHuerfano[k] < msParaMadurarHuerfano(k)) continue
            if (k == 1 && separacion.ocupada) continue
            trazo.calificar(k, false, tapHuerfano[k])
            tapHuerfano[k] = Double.NEGATIVE_INFINITY
            ultimoMaloPorCarrilMs[k] = tiempoMs
            falloDeNotaAhora = true
            carrilDelFalloAhora = k
            falloDelCarrilAhora[k] = true
            carrilPendiente = k
            notas.romperRacha()
            racha(Acierto.NADA)
            if (!enGracia && tiempoMs - ultimoCastigoPorTocarMs >= MS_ENTRE_CASTIGOS_POR_TOCAR) {
                ultimoCastigoPorTocarMs = tiempoMs
                agrietar()
            }
        }
        if (notas.falloAhora) {
            falloDeNotaAhora = true
            racha(Acierto.NADA)
            carrilDelFalloAhora = notas.carrilDelFallo
            for (c in 0 until CARRILES_DEL_JUEGO) if (notas.falloDelCarrilAhora[c]) falloDelCarrilAhora[c] = true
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
                puntosPendientes += PUNTOS_POR_SEGUNDO_RETENIENDO * segundos * multiplicadorDeRacha.factor(teclas.multiplicador)
                val enteros = puntosPendientes.toInt()
                puntos += enteros
                puntosPendientes -= enteros
                if (!retencionConfirmada[banda] && segundosSostenida[banda] >= SEGUNDOS_PARA_RETENER + SEGUNDOS_DE_PRUEBA_DE_RETENCION) {
                    retencionConfirmada[banda] = true
                    trazo.calificarSostenida(carril, true, trazo.inicioDelUltimo(carril))
                    guardarAcierroAnterior()
                    acierroPendiente = if (fuenteDeLasCaidas == FUENTE_GUARDADAS) Acierto.PERFECTO else Acierto.BIEN
                    carrilPendiente = carril
                    aciertoPendientePorCarril[carril] = acierroPendiente
                    deOidoPendientePorCarril[carril] = false
                    deOidoPendiente = false
                }
            } else if (!retencionConfirmada[banda] && !retencionFallida[banda] && segundosSostenida[banda] >= SEGUNDOS_PARA_RETENER + SEGUNDOS_DE_PRUEBA_DE_RETENCION) {
                retencionFallida[banda] = true
                trazo.calificar(carril, false, trazo.inicioDelUltimo(carril))
                notas.romperRacha()
                racha(Acierto.NADA)
                falloDeNotaAhora = true
                carrilDelFalloAhora = carril
                falloDelCarrilAhora[carril] = true
                if (!enGracia) agrietar()
            }
        }
        for (k in 0 until CARRILES_DEL_JUEGO) {
            val hasta = sostenidaGuardadaHasta[k]
            if (hasta == Double.NEGATIVE_INFINITY) continue
            val bandaDelCarril = bandaDeCarril(k)
            if (sostenidaPorCompletar[k] && teclasAbajo[k] && tiempoMs >= hasta - MS_DE_TOLERANCIA_AL_SOLTAR_SOSTENIDA) completarSostenida(k)
            if (tiempoMs >= hasta || !teclasAbajo[k]) {
                sostenidaGuardadaHasta[k] = Double.NEGATIVE_INFINITY
                sostenidaPorCompletar[k] = false
            } else if (bandaDelCarril < 0 || segundosSostenida[bandaDelCarril] < SEGUNDOS_PARA_RETENER) {
                puntosPendientes += PUNTOS_POR_SEGUNDO_RETENIENDO * segundos * multiplicadorDeRacha.factor(teclas.multiplicador)
                val enteros = puntosPendientes.toInt()
                puntos += enteros
                puntosPendientes -= enteros
            }
        }
        if (!modoFijo && modo.segundosEnElModo >= SEGUNDOS_DEL_PIANO && !modo.pendiente) modo.pedirCambio(otroModo())
        if (modo.pendiente) modo.comenzarCambio()
    }

    private fun marcarGolpeOido(carril: Int) {
        ultimoGolpeOidoPorCarrilMs[carril] = tiempoMs
        if (carril == NivelDeTeclas.CARRIL_DE_LOS_MEDIOS && hayCuatroTeclas) ultimoGolpeOidoPorCarrilMs[NivelDeTeclas.CARRIL_DIVIDIDO] = tiempoMs
    }

    private fun alLlegarACuatro() {
        graciaHastaMs = max(graciaHastaMs, tiempoMs + MS_DE_GRACIA_AL_SUBIR)
        notas.limpiar()
        limpiarCaidas()
        divisionDeMedios.reiniciar()
        for (k in 0 until CARRILES_DEL_JUEGO) ultimoGolpeOidoPorCarrilMs[k] = tiempoMs
    }

    private fun msParaMadurarHuerfano(carril: Int): Double =
        if (carril < NivelDeTeclas.TECLAS_DE_LA_SENAL && teclas.aceptaElGesto) MS_DE_TOQUE_ADELANTADO_ARMADO else MS_DE_TOQUE_ADELANTADO

    private fun oirGolpe(carrilOido: Int, pedir: Boolean = true) {
        val tapAbierto = tiempoMs - tapHuerfano[carrilOido] <= msParaMadurarHuerfano(carrilOido)
        if (notasQueCaen && confirmadoAhora[carrilOido]) {
            ultimoGolpeOidoPorCarrilMs[carrilOido] = tiempoMs
            if (tapAbierto) {
                trazo.perdonar(carrilOido, tapHuerfano[carrilOido])
                tapHuerfano[carrilOido] = Double.NEGATIVE_INFINITY
            }
        } else if (tapAbierto) {
            val enRafaga = tapHuerfanoEnRafaga[carrilOido]
            trazo.calificar(carrilOido, true, tapHuerfano[carrilOido])
            tapHuerfano[carrilOido] = Double.NEGATIVE_INFINITY
            ultimoMaloPorCarrilMs[carrilOido] = Double.NEGATIVE_INFINITY
            notas.acertarSinNota()
            sumarPuntos(PUNTOS_BIEN)
            guardarAcierroAnterior()
            acierroPendiente = Acierto.BIEN
            carrilPendiente = carrilOido
            aciertoPendientePorCarril[carrilOido] = Acierto.BIEN
            deOidoPendientePorCarril[carrilOido] = true
            deOidoPendiente = true
            if (!zen) guardadas?.confirmarDeOido(NivelDeTeclas.bandaDeCarril(carrilOido))
            if (!enRafaga) curarPorAcierto(true, false)
        } else if (pedir) {
            pedirNota(carrilOido)
        }
    }

    fun hayNotaAlAlcance(carril: Int): Boolean =
        notas.hayPendienteCerca(carril, tiempoMs, MS_DE_MARGEN_DE_ALCANCE) || hayCaidaPendienteEnElCarril(carril)

    private fun hayCaidaPendienteEnElCarril(carril: Int): Boolean {
        if (!notasQueCaen) return false
        for (i in 0 until CAPACIDAD_DE_CAIDAS) {
            if (!cViva[i] || cTecla[i] != carril) continue
            if (cEstado[i] == TOCADA) {
                if (abs(cObjetivo[i] - relojDeCaida) <= MS_DE_VENTANA_DE_CAIDA_TOCADA) return true
                continue
            }
            if (cEstado[i] != NotaPredicha.PENDIENTE) continue
            if (abs(cObjetivo[i] - relojDeCaida) <= MS_DE_VENTANA_DE_CAIDA_PENDIENTE || relojDeCaida == Double.NEGATIVE_INFINITY) return true
        }
        return false
    }

    private fun pedirNota(carril: Int) {
        val llegada = tiempoMs + retrasoMs + MS_DE_REACCION - edadActual
        val escala = factorDeSeparacionDeNotas()
        val cerca = tiempoMs - ultimaNotaMs < MS_ENTRE_NOTAS_DEL_PIANO * escala
        if (tiempoMs - ultimaNotaPorCarrilMs[carril] < MS_ENTRE_NOTAS_DE_UNA_TECLA * escala) {
            ultimoGolpeOidoPorCarrilMs[carril] = tiempoMs
            return
        }
        if (hayCaidaPendienteEnElCarril(carril) || (carril == NivelDeTeclas.CARRIL_DE_LOS_MEDIOS && hayCuatroTeclas && hayCaidaPendienteEnElCarril(NivelDeTeclas.CARRIL_DIVIDIDO))) {
            ultimoGolpeOidoPorCarrilMs[carril] = tiempoMs
            return
        }
        if (hayCaidaDeOtraTecla(carril, llegada, MS_MINIMOS_ENTRE_TECLAS_DISTINTAS, true)) {
            ultimoGolpeOidoPorCarrilMs[carril] = tiempoMs
            ultimaNotaMs = tiempoMs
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
            if (invulnerable) {
                grietas = GRIETAS_POR_VERTICE - 1
            } else {
                grietas = 0
                recibirDano(1, false)
            }
        }
    }

    private fun recibirDano(costo: Int = 1, rompeLaRacha: Boolean = true) {
        if (zen) return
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
            if (hayCruceCerca(ajustada)) continue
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
        if (hayCruceCerca(llegada)) return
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
            if (resueltos[i] && LimitesDePantalla.saliPorLaIzquierda(xDelObstaculo(i), radios[i] / aspecto, LimitesDePantalla.MARGEN_X)) continue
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

    private val confirmadoAhora = BooleanArray(CARRILES_DEL_JUEGO)
    private var segundosInactiva = 0f
    private var caidasOlvidadas = false
    private val oTecla = IntArray(CAPACIDAD_DE_OMITIDAS)
    private val oClave = DoubleArray(CAPACIDAD_DE_OMITIDAS)
    private val oHasta = DoubleArray(CAPACIDAD_DE_OMITIDAS) { Double.NEGATIVE_INFINITY }
    private val objetivoRetiradoPorCarrilMs = DoubleArray(CARRILES_DEL_JUEGO) { Double.NEGATIVE_INFINITY }
    private val cViva = BooleanArray(CAPACIDAD_DE_CAIDAS)
    private val cTecla = IntArray(CAPACIDAD_DE_CAIDAS)
    private val cClave = DoubleArray(CAPACIDAD_DE_CAIDAS)
    private val cAparece = DoubleArray(CAPACIDAD_DE_CAIDAS)
    private val cObjetivo = DoubleArray(CAPACIDAD_DE_CAIDAS)
    private val cFin = DoubleArray(CAPACIDAD_DE_CAIDAS)
    private val cEstado = IntArray(CAPACIDAD_DE_CAIDAS)
    private val cGuardada = BooleanArray(CAPACIDAD_DE_CAIDAS)
    private val cDuracion = DoubleArray(CAPACIDAD_DE_CAIDAS)
    private val cCorreccion = DoubleArray(CAPACIDAD_DE_CAIDAS) { Double.NaN }
    private val sostenidaGuardadaHasta = DoubleArray(CARRILES_DEL_JUEGO) { Double.NEGATIVE_INFINITY }
    private val cDestello = BooleanArray(CAPACIDAD_DE_CAIDAS)
    private val cVisto = BooleanArray(CAPACIDAD_DE_CAIDAS)
    private val visibles = IntArray(CAPACIDAD_DE_CAIDAS)
    private val destellos = IntArray(CAPACIDAD_DE_DESTELLOS)
    private val nivelesDeCaida = FloatArray(3)
    private val bufferDeTiempos = IntArray(CAPACIDAD_DE_BUFFER)
    private val bufferDeTeclas = ByteArray(CAPACIDAD_DE_BUFFER)
    private val bufferDeDuraciones = ByteArray(CAPACIDAD_DE_BUFFER)
    private var relojDeCaida = Double.NEGATIVE_INFINITY
    private var desfaseDeCaida = 0.0
    private var edadSuave = -1f
    private val reloj = RelojDeLaCancion()
    private var relojDeLaCancion: Double
        get() = reloj.valor
        set(v) {
            reloj.valor = v
        }
    private var ultimaCaidaMs = Double.NEGATIVE_INFINITY
    private var capturaNuevaAhora = true
    private var relojDeCalibracionMs = 0.0
    private var segundosDelCuadroDeCalibracion = 0f
    private var segundosSinAudioCalibrando = 0f
    private var retrasoAlCalibrar = 0.0
    private var rutaAlCalibrar = ""
    var audioActivo = false
        private set

    var cantidadDeNotasCayendo = 0
        private set
    var cantidadDeDestellos = 0
        private set
    var fuenteDeLasCaidas = FUENTE_NINGUNA
        private set

    val factorDeCaida: Float get() = caidas.factorDeVelocidad
    val duracionDeCaidaS: Double get() = caidas.duracionDeCaidaS

    fun teclaDeNotaCayendo(i: Int): Int = cTecla[visibles[i]]

    fun objetivoDeNotaCayendoMs(i: Int): Double = cObjetivo[visibles[i]]

    fun estadoDeNotaCayendo(i: Int): Int = cEstado[visibles[i]]

    fun duracionDeNotaCayendoMs(i: Int): Double = cDuracion[visibles[i]]

    fun esSostenidaLaNotaCayendo(i: Int): Boolean = cDuracion[visibles[i]] > 0.0

    fun largoDeNotaCayendo(i: Int): Float {
        val d = cDuracion[visibles[i]]
        val span = caidas.duracionDeCaidaS * 1000.0
        if (d <= 0.0 || span <= 0.0) return 0f
        return (d / span).toFloat().coerceIn(0f, 1f)
    }

    fun progresoDeNotaCayendo(i: Int): Float {
        val k = visibles[i]
        val span = cObjetivo[k] - cAparece[k]
        if (span <= 0.0) return 1f
        return ((tiempoMs - cAparece[k]) / span).toFloat().coerceIn(0f, 1f)
    }

    fun desvanecimientoDeNotaCayendo(i: Int): Float {
        val k = visibles[i]
        if (cEstado[k] != NotaPredicha.FALLIDA) return 0f
        return ((tiempoMs - cFin[k]) / MS_DE_DESVANECER).toFloat().coerceIn(0f, 1f)
    }

    fun teclaDelDestello(i: Int): Int = destellos[i]

    val calibrando: Boolean get() = calibrador.estado == CalibradorDeSincronia.Estado.COLLECTING
    val estadoDeCalibracion: CalibradorDeSincronia.Estado get() = calibrador.estado
    val toquesDeCalibracion: Int get() = calibrador.toques
    val motivoDeCalibracion: CalibradorDeSincronia.Motivo get() = calibrador.motivo
    val resultadoDeCalibracionMs: Int get() = calibrador.proposedMs
    val progresoDeCalibracion: Float get() = (calibrador.toques.toFloat() / CalibradorDeSincronia.TOQUES_NECESARIOS).coerceAtMost(1f)

    fun iniciarCalibracion(): Boolean {
        if (!audioActivo) return false
        calibrador.reiniciar()
        if (caidas.bpm > 0.0 && caidas.confianzaDeTempo >= CONFIANZA_DE_TEMPO_PARA_CALIBRAR) {
            calibrador.fijarTempo(60000.0 / caidas.bpm)
        } else if (predictor.periodoMs > 0.0 && predictor.confianza >= CONFIANZA_DE_TEMPO_PARA_CALIBRAR) {
            calibrador.fijarTempo(predictor.periodoMs)
        }
        calibrador.start(retrasoMs.toInt())
        retrasoAlCalibrar = retrasoMs
        rutaAlCalibrar = puente?.etiquetaDeSincronia ?: ""
        segundosSinAudioCalibrando = 0f
        return true
    }

    val calibracionInvalidada: Boolean get() = calibrador.estado == CalibradorDeSincronia.Estado.FAILED && calibrador.motivo == CalibradorDeSincronia.Motivo.CHANGED

    private fun vigilarCambiosDeCalibracion() {
        val estado = calibrador.estado
        if (estado != CalibradorDeSincronia.Estado.COLLECTING && estado != CalibradorDeSincronia.Estado.DONE) return
        if (retrasoMs != retrasoAlCalibrar || (puente?.etiquetaDeSincronia ?: "") != rutaAlCalibrar) calibrador.invalidar()
    }

    fun cancelarCalibracion() {
        calibrador.reiniciar()
    }

    fun aceptarCalibracion(): Boolean {
        vigilarCambiosDeCalibracion()
        if (calibrador.estado != CalibradorDeSincronia.Estado.DONE) return false
        val ms = calibrador.proposedMs
        puente?.fijarSincronia(ms)
        retrasoMs = ms.toDouble()
        calibrador.reiniciar()
        return true
    }

    fun tocarCalibracion(): Boolean {
        if (!calibrando) return false
        val antes = calibrador.toques
        calibrador.tap(relojDeCalibracionMs + segundosDelCuadroDeCalibracion * 500.0)
        if (calibrador.toques == antes) return false
        puente?.vibrar(MS_DE_VIBRACION_POR_TOQUE)
        return true
    }

    fun avanzarCalibracion(segundos: Float, activo: Boolean, golpe: Boolean, edadDelAudioMs: Float, golpeDeGraves: Boolean = false): Boolean {
        relojDeCalibracionMs += segundos * 1000.0
        segundosDelCuadroDeCalibracion = segundos
        audioActivo = activo
        vigilarCambiosDeCalibracion()
        if (activo && (golpe || golpeDeGraves)) calibrador.hit(relojDeCalibracionMs - edadDelAudioMs.coerceIn(0f, 80f) + retrasoMs, golpeDeGraves)
        if (calibrador.estado != CalibradorDeSincronia.Estado.COLLECTING) return false
        if (activo) {
            segundosSinAudioCalibrando = 0f
        } else {
            segundosSinAudioCalibrando += segundos
            if (segundosSinAudioCalibrando >= SEGUNDOS_SIN_AUDIO_PARA_CANCELAR) cancelarCalibracion()
        }
        return calibrador.estado == CalibradorDeSincronia.Estado.COLLECTING
    }

    private fun buscarCaida(tecla: Int, clave: Double, guardada: Boolean): Int {
        for (i in 0 until CAPACIDAD_DE_CAIDAS) {
            if (cViva[i] && cTecla[i] == tecla && cClave[i] == clave && cGuardada[i] == guardada) return i
        }
        return -1
    }

    private fun hayCaidaDeOtraTecla(tecla: Int, objetivo: Double, margenMs: Double, soloPendientes: Boolean = false): Boolean {
        for (i in 0 until CAPACIDAD_DE_CAIDAS) {
            if (!cViva[i] || cTecla[i] == tecla) continue
            val estado = cEstado[i]
            if (estado != NotaPredicha.PENDIENTE && (soloPendientes || estado != NotaPredicha.CONFIRMADA)) continue
            if (abs(cObjetivo[i] - objetivo) < margenMs) return true
        }
        return false
    }

    private fun estaOmitida(tecla: Int, clave: Double): Boolean {
        for (k in 0 until CAPACIDAD_DE_OMITIDAS) {
            if (oHasta[k] > tiempoMs && oTecla[k] == tecla && oClave[k] == clave) return true
        }
        return false
    }

    private fun omitir(tecla: Int, clave: Double, objetivo: Double) {
        var libre = 0
        for (k in 0 until CAPACIDAD_DE_OMITIDAS) {
            if (oHasta[k] <= tiempoMs) {
                libre = k
                break
            }
            if (oHasta[k] < oHasta[libre]) libre = k
        }
        oTecla[libre] = tecla
        oClave[libre] = clave
        oHasta[libre] = objetivo + MS_DE_MEMORIA_DE_OMITIDAS
    }

    private fun hayNotaDeOidoDeOtraTecla(tecla: Int, objetivo: Double, margenMs: Double): Boolean {
        for (i in 0 until notas.cantidad) {
            if (notas.esCaida(i) || notas.estado(i) != JuegoDeNotas.PENDIENTE || notas.carril(i) == tecla) continue
            if (abs(notas.tiempo(i) - objetivo) < margenMs) return true
        }
        return false
    }

    private fun crearCaida(tecla: Int, clave: Double, aparece: Double, objetivo: Double, guardada: Boolean, duracionMs: Double = 0.0): Int {
        if (estaOmitida(tecla, clave)) return -1
        if (!guardada) {
            if (hayNotaDeOidoDeOtraTecla(tecla, objetivo, MS_MINIMOS_ENTRE_TECLAS_DISTINTAS)) {
                omitir(tecla, clave, objetivo)
                return -1
            }
            if (hayCaidaDeOtraTecla(tecla, objetivo, MS_MINIMOS_ENTRE_TECLAS_DISTINTAS)) {
                omitir(tecla, clave, objetivo)
                return -1
            }
            if (objetivo - ultimaCaidaMs < MS_MINIMOS_ENTRE_CAIDAS && objetivo >= ultimaCaidaMs) return -1
        }
        val separacion = if (guardada) MS_MINIMOS_ENTRE_GUARDADAS_DE_UNA_TECLA else MS_MINIMOS_ENTRE_CAIDAS
        for (i in 0 until CAPACIDAD_DE_CAIDAS) {
            if (cViva[i] && cTecla[i] == tecla && abs(cObjetivo[i] - objetivo) < separacion) return -1
        }
        var libre = -1
        for (i in 0 until CAPACIDAD_DE_CAIDAS) if (!cViva[i]) { libre = i; break }
        if (libre < 0) return -1
        if (!notas.agregarCaida(tecla, objetivo, clave, if (guardada) MS_MINIMOS_ENTRE_GUARDADAS_DE_UNA_TECLA else 100.0, guardada)) return -1
        cViva[libre] = true
        cTecla[libre] = tecla
        cClave[libre] = clave
        cAparece[libre] = aparece
        cObjetivo[libre] = objetivo
        cFin[libre] = 0.0
        cEstado[libre] = NotaPredicha.PENDIENTE
        cGuardada[libre] = guardada
        cDuracion[libre] = duracionMs
        cCorreccion[libre] = Double.NaN
        cDestello[libre] = false
        cVisto[libre] = true
        if (objetivo > ultimaCaidaMs) ultimaCaidaMs = objetivo
        return libre
    }

    var caidasRetiradas = 0
        private set

    private fun quitarCaida(i: Int) {
        if (cEstado[i] == NotaPredicha.PENDIENTE) {
            caidasRetiradas++
            notas.quitarCaida(cTecla[i], cClave[i])
            recordarRetirada(cTecla[i], cObjetivo[i])
        }
        cViva[i] = false
    }

    private fun recordarRetirada(tecla: Int, objetivo: Double) {
        if (tecla in 0 until CARRILES_DEL_JUEGO) objetivoRetiradoPorCarrilMs[tecla] = objetivo
    }

    private fun olvidarLasCaidas() {
        caidasOlvidadas = true
        for (i in 0 until CAPACIDAD_DE_CAIDAS) if (cViva[i]) quitarCaida(i)
        limpiarCaidas()
        caidas.reiniciar()
        relojDeCaida = Double.NEGATIVE_INFINITY
        edadSuave = -1f
        relojDeLaCancion = Double.NaN
    }

    private fun limpiarCaidas() {
        oHasta.fill(Double.NEGATIVE_INFINITY)
        objetivoRetiradoPorCarrilMs.fill(Double.NEGATIVE_INFINITY)
        cViva.fill(false)
        cantidadDeNotasCayendo = 0
        cantidadDeDestellos = 0
        fuenteDeLasCaidas = FUENTE_NINGUNA
        ultimaCaidaMs = Double.NEGATIVE_INFINITY
    }

    private fun retirarCaidaTocada(carril: Int, clave: Double) {
        for (i in 0 until CAPACIDAD_DE_CAIDAS) {
            if (cViva[i] && cTecla[i] == carril && cClave[i] == clave && cEstado[i] != TOCADA) {
                cEstado[i] = TOCADA
                cDestello[i] = true
                if (cGuardada[i] && cDuracion[i] > 0.0) sostenidaGuardadaHasta[carril] = cObjetivo[i] + cDuracion[i]
                var v = 0
                for (j in 0 until cantidadDeNotasCayendo) if (visibles[j] != i) visibles[v++] = visibles[j]
                cantidadDeNotasCayendo = v
                omitir(carril, clave, cObjetivo[i])
                return
            }
        }
    }

    private fun alResolverCaida(n: NotaPredicha) {
        if (n.estado == NotaPredicha.CONFIRMADA && n.tecla in 0 until 3) confirmadoAhora[n.tecla] = true
        val i = buscarCaida(n.tecla, n.apareceMs, false)
        if (i < 0) return
        if (n.estado == NotaPredicha.CONFIRMADA) {
            if (cEstado[i] != NotaPredicha.PENDIENTE) return
            cEstado[i] = NotaPredicha.CONFIRMADA
            cObjetivo[i] = n.realMs
            notas.confirmarCaida(n.tecla, n.apareceMs, n.realMs)
        } else if (cEstado[i] == NotaPredicha.PENDIENTE) {
            notas.quitarCaida(n.tecla, n.apareceMs)
            recordarRetirada(n.tecla, cObjetivo[i])
            cEstado[i] = NotaPredicha.FALLIDA
            cFin[i] = tiempoMs
        }
    }

    private fun alimentarCaidas(golpes: BooleanArray, segundos: Float) {
        if (!notasQueCaen) return
        if (caidas.alResolver == null) caidas.alResolver = { alResolverCaida(it) }
        edadSuave = if (edadSuave < 0f) edadActual else edadSuave + (edadActual - edadSuave) * (1f - exp(-segundos / SEGUNDOS_DE_EDAD_SUAVE))
        desfaseDeCaida = retrasoMs - edadSuave
        var t = tiempoMs + desfaseDeCaida
        if (t < relojDeCaida && relojDeCaida - t < MS_DE_TEMBLOR_DEL_RELOJ) t = relojDeCaida
        relojDeCaida = t
        reloj.avanzar(posicionDeLaCancionMs, tiempoMs)
        if (reloj.salto) graciaHastaMs = max(graciaHastaMs, tiempoMs + MS_DE_GRACIA_TRAS_SALTO)
        for (b in 0 until 3) nivelesDeCaida[b] = alturaDeBanda(b)
        caidas.avanzar(t, golpes, nivelesDeCaida, lider.banda, capturaNuevaAhora)
    }

    private fun sincronizarCaidas(golpes: BooleanArray, fuente: FuenteDeNotasGuardadas?) {
        cantidadDeNotasCayendo = 0
        if (!notasQueCaen) {
            fuenteDeLasCaidas = FUENTE_NINGUNA
            return
        }
        val lead = carrilDeBanda(lider.banda)
        val usarGuardadas = fuente != null
        fuenteDeLasCaidas = if (usarGuardadas) FUENTE_GUARDADAS else FUENTE_PREDICHAS
        for (i in 0 until CAPACIDAD_DE_CAIDAS) {
            if (cViva[i] && cEstado[i] == NotaPredicha.PENDIENTE && (cGuardada[i] != usarGuardadas || (cTecla[i] == NivelDeTeclas.CARRIL_DIVIDIDO && !hayCuatroTeclas))) quitarCaida(i)
            cVisto[i] = false
        }
        if (fuente != null) {
            sincronizarGuardadas(fuente, golpes)
        } else if (lead >= 0 && tiempoMs >= silencioHastaPorCarrilMs[lead]) {
            sincronizarPredichas(lead)
        }
        retirarCaidas(lead, usarGuardadas)
        var v = 0
        var d = 0
        for (i in 0 until CAPACIDAD_DE_CAIDAS) {
            if (!cViva[i]) continue
            if (cEstado[i] == NotaPredicha.CONFIRMADA && !cDestello[i] && tiempoMs >= cObjetivo[i]) {
                cDestello[i] = true
                if (d < CAPACIDAD_DE_DESTELLOS) destellos[d++] = cTecla[i]
            }
            if (cEstado[i] != TOCADA) visibles[v++] = i
        }
        cantidadDeNotasCayendo = v
        cantidadDeDestellos = d
    }

    private fun sincronizarPredichas(lead: Int) {
        for (j in 0 until caidas.cantidadVisible) {
            val n = caidas.nota(j)
            if (n.tecla != lead) continue
            val i = buscarCaida(n.tecla, n.apareceMs, false)
            if (i >= 0) {
                cVisto[i] = true
            } else {
                crearCaida(n.tecla, n.apareceMs, n.apareceMs - desfaseDeCaida, n.objetivoMs, false)
            }
        }
    }

    private fun sincronizarGuardadas(fuente: FuenteDeNotasGuardadas, golpes: BooleanArray) {
        val q = relojDeLaCancion
        val dur = caidas.duracionDeCaidaS * 1000.0
        val pos = q + tiempoMs
        val desde = (pos - retrasoMs - MS_DE_VENTANA_PASADA).toLong()
        val n = fuente.entre(desde, (dur + MS_DE_VENTANA_PASADA).toLong(), bufferDeTiempos, bufferDeTeclas, bufferDeDuraciones)
        val desfase = fuente.desfaseMs
        for (j in 0 until n) {
            val banda = bufferDeTeclas[j].toInt()
            if (banda !in 0 until 3 || (banda == 1 && carrilesActivos < 3)) continue
            if (!liderDeMemoria.admite(fuente, bufferDeTiempos[j].toLong(), banda)) continue
            val lead = if (banda == NivelDeTeclas.CARRIL_DE_LOS_MEDIOS && hayCuatroTeclas) divisionDeMedios.carrilDe(fuente, bufferDeTiempos[j].toLong()) else banda
            val h = bufferDeTiempos[j] - q + retrasoMs
            val clave = (bufferDeTiempos[j] - desfase).toDouble()
            val largo = ((bufferDeDuraciones[j].toInt() and 0xFF) * NotasGuardadas.UNIDAD_DE_DURACION_MS).toDouble()
            val sostenida = NotasGuardadas.duracionRecortada(largo, msHastaLaSiguienteDeLaTecla(fuente, j, n, banda))
            val i = buscarCaida(lead, clave, true)
            if (i >= 0) {
                cVisto[i] = true
                if (cEstado[i] == NotaPredicha.PENDIENTE) {
                    cDuracion[i] = sostenida
                    cObjetivo[i] = h
                    cAparece[i] = h - dur
                    notas.moverCaida(lead, clave, h)
                }
            } else if (h - dur >= tiempoMs - MS_DE_APARICION_TARDIA && h - tiempoMs <= dur) {
                crearCaida(lead, clave, h - dur, h, true, sostenida)
            }
        }
        for (k in 0 until 3) if (golpes[k]) confirmarGuardada(fuente, k, n, q)
    }

    private fun msHastaLaSiguienteDeLaTecla(fuente: FuenteDeNotasGuardadas, j: Int, n: Int, banda: Int): Double {
        if (!NotasGuardadas.esSostenida(((bufferDeDuraciones[j].toInt() and 0xFF) * NotasGuardadas.UNIDAD_DE_DURACION_MS))) return Double.POSITIVE_INFINITY
        for (m in j + 1 until n) {
            if (bufferDeTeclas[m].toInt() != banda || bufferDeTiempos[m] <= bufferDeTiempos[j]) continue
            if (!liderDeMemoria.admite(fuente, bufferDeTiempos[m].toLong(), banda)) continue
            return (bufferDeTiempos[m] - bufferDeTiempos[j]).toDouble()
        }
        return Double.POSITIVE_INFINITY
    }

    private fun confirmarGuardada(fuente: FuenteDeNotasGuardadas, lead: Int, n: Int, q: Double) {
        var mejor = -1
        var md = MS_DE_AJUSTE_AL_OIDO
        for (i in 0 until CAPACIDAD_DE_CAIDAS) {
            if (!cViva[i] || !cGuardada[i] || NivelDeTeclas.bandaDeCarril(cTecla[i]) != lead || cEstado[i] != NotaPredicha.PENDIENTE) continue
            val dd = abs(cObjetivo[i] - relojDeCaida)
            if (dd <= md && (mejor < 0 || dd < md)) {
                md = dd
                mejor = i
            }
        }
        if (mejor < 0) {
            if (hayGuardadaTocadaCerca(lead)) {
                confirmarOido(lead, true)
                return
            }
            for (j in 0 until n) {
                if (bufferDeTeclas[j].toInt() != lead) continue
                if (!liderDeMemoria.admite(fuente, bufferDeTiempos[j].toLong(), lead)) continue
                if (abs(bufferDeTiempos[j] - q + retrasoMs - relojDeCaida) <= NotasPredichas.TOLERANCIA_DE_NOTA_MS) confirmarOido(lead, true)
            }
            return
        }
        cEstado[mejor] = NotaPredicha.CONFIRMADA
        cCorreccion[mejor] = relojDeCaida - cObjetivo[mejor]
        cObjetivo[mejor] = relojDeCaida
        notas.confirmarCaida(cTecla[mejor], cClave[mejor], relojDeCaida)
        confirmadoAhora[lead] = true
        confirmadoAhora[cTecla[mejor]] = true
    }

    private fun confirmarOido(banda: Int, ambosCarriles: Boolean) {
        confirmadoAhora[banda] = true
        if (ambosCarriles && banda == NivelDeTeclas.CARRIL_DE_LOS_MEDIOS && hayCuatroTeclas) confirmadoAhora[NivelDeTeclas.CARRIL_DIVIDIDO] = true
    }

    private fun hayGuardadaTocadaCerca(tecla: Int): Boolean {
        for (i in 0 until CAPACIDAD_DE_CAIDAS) {
            if (!cViva[i] || !cGuardada[i] || NivelDeTeclas.bandaDeCarril(cTecla[i]) != tecla || cEstado[i] != TOCADA) continue
            if (abs(cObjetivo[i] - relojDeCaida) <= NotasPredichas.TOLERANCIA_DE_NOTA_MS) return true
        }
        return false
    }

    private fun retirarCaidas(lead: Int, guardadasActivas: Boolean) {
        for (i in 0 until CAPACIDAD_DE_CAIDAS) {
            if (!cViva[i]) continue
            when (cEstado[i]) {
                NotaPredicha.PENDIENTE -> {
                    val espera = if (cGuardada[i]) JuegoDeNotas.VENTANA_BIEN_MS else NotasPredichas.TOLERANCIA_DE_NOTA_MS + MS_DE_ESPERA_DE_PREDICHA_VENCIDA
                    val vencida = tiempoMs > cObjetivo[i] + espera
                    val perdida = !cVisto[i] && (if (cGuardada[i]) guardadasActivas else cTecla[i] == lead)
                    if (vencida || perdida) quitarCaida(i)
                }
                NotaPredicha.CONFIRMADA -> {
                    val permanencia = if (cGuardada[i]) JuegoDeNotas.VENTANA_BIEN_MS else MS_DE_PERMANENCIA_CONFIRMADA
                    if (tiempoMs > cObjetivo[i] + permanencia) {
                        if (cGuardada[i]) notas.quitarCaida(cTecla[i], cClave[i])
                        cViva[i] = false
                    }
                }
                NotaPredicha.FALLIDA -> if (tiempoMs > cFin[i] + MS_DE_DESVANECER) cViva[i] = false
                else -> if (tiempoMs > cObjetivo[i] + MS_DE_PERMANENCIA_TOCADA) cViva[i] = false
            }
        }
    }

    private fun azar(): Float {
        semilla = semilla xor (semilla shl 13)
        semilla = semilla xor (semilla ushr 17)
        semilla = semilla xor (semilla shl 5)
        return (semilla ushr 8) / 16777216f
    }

    companion object {
        const val SIN_ELECCION = -1
        const val FUENTE_NINGUNA = 0
        const val FUENTE_PREDICHAS = 1
        const val FUENTE_GUARDADAS = 2
        const val TOCADA = 3
        private const val CAPACIDAD_DE_CAIDAS = 32
        private const val MS_MINIMOS_ENTRE_GUARDADAS_DE_UNA_TECLA = NotasGuardadas.MS_MINIMOS_ENTRE_GOLPES_DE_UNA_TECLA
        private const val CALMA_CON_CANCION_CONOCIDA = 1f
        private const val CAPACIDAD_DE_DESTELLOS = 8
        private const val CAPACIDAD_DE_OMITIDAS = 8
        private const val MS_MINIMOS_ENTRE_TECLAS_DISTINTAS = 250.0
        private const val MS_DE_MEMORIA_DE_OMITIDAS = 600.0
        private const val MS_DE_ESPERA_DE_PREDICHA_VENCIDA = 200.0
        private const val MS_DE_VENTANA_DE_CAIDA_PENDIENTE = 400.0
        private const val MS_DE_MARGEN_DE_ALCANCE = 120.0
        private const val MS_DE_VENTANA_DE_CAIDA_TOCADA = 250.0
        private const val MS_MAXIMOS_DE_TOQUE_ATRASADO = 150.0
        private const val MS_MAXIMOS_DE_TOQUE_ADELANTADO = 60.0
        const val FRACCION_DE_PRECISION_DE_CAIDA = 0.05
        const val CURACION_POR_ACIERTO = 0.25f
        const val CURACION_DE_OIDO = 0.5f
        const val CURACION_PERFECTO = 0.5f
        const val CURACION_PERFECTO_DE_OIDO = 1f
        const val CURACION_DE_RACHA = 1f
        const val RACHA_DE_BONO_DE_VIDA = 10
        private const val CAPACIDAD_DE_BUFFER = 96
        private const val SEGUNDOS_DE_EDAD_SUAVE = 0.3f
        private const val MS_DE_TEMBLOR_DEL_RELOJ = 40.0
        private const val MS_DE_VENTANA_PASADA = 300.0
        const val MS_DE_TOQUE_REPETIDO_IGNORADO = 120.0
        private const val MS_DE_GRACIA_TRAS_SALTO = 1500.0
        const val MS_DE_APARICION_TARDIA = 40.0
        const val MS_DE_AJUSTE_AL_OIDO = 50.0
        private const val MS_MINIMOS_ENTRE_CAIDAS = 300.0
        private const val MS_DE_DESVANECER = 400.0
        private const val MS_DE_PERMANENCIA_CONFIRMADA = 250.0
        private const val MS_DE_PERMANENCIA_TOCADA = 1000.0
        private const val MS_DE_VIBRACION_POR_TOQUE = 18
        private const val CONFIANZA_DE_TEMPO_PARA_CALIBRAR = 0.5f
        private const val SEGUNDOS_SIN_AUDIO_PARA_CANCELAR = 5f
        private const val SEGUNDOS_INACTIVA_PARA_OLVIDAR = 1f
        const val VERTICES_INICIALES = 5
        const val MAXIMO_DE_VERTICES = 8
        const val VERTICES_PARA_PERDER = 2
        const val UMBRAL_DE_CONFIANZA = 0.35f
        const val CONFIANZA_DE_RITMO_GUARDADO = 0.4f
        const val R_JUGADOR = 0.045f
        private const val MARGEN_TRAS_CONGELAR = 0.3f
        const val MARGEN_Y = 0.08f
        const val MS_SOLIDO = 450f
        const val LEAD_SUAVE_MS = 1500.0
        const val LEAD_DURO_MS = 1000.0
        const val MS_ENTRE_ONDAS = 300.0
        private const val MS_DE_GRACIA_AL_ENTRAR_EN_OLA = 1200.0
        private const val MS_ENTRE_ACIERTOS_EN_OLA = 200.0
        private const val MARGEN_AL_ENTRAR_EN_OLA = 0.06f
        private const val CENTRO_DE_ENTRADA_DE_LA_OLA = 0.82f
        const val PORTAL_X_DE_RETIRO = -0.15f
        const val ANTICIPO_DE_NOTAS_MS = 1800.0
        const val GRIETAS_POR_VERTICE = 3
        const val GRIETAS_DE_VIDA_COMPLETA = (MAXIMO_DE_VERTICES - VERTICES_PARA_PERDER) * GRIETAS_POR_VERTICE
        const val CARRILES_AL_EMPEZAR = 2
        const val CARRILES_DEL_JUEGO = NivelDeTeclas.CARRILES
        const val SEGUNDOS_DE_AVISO_DEL_GIRO = 1.6f
        private const val PRIMER_GIRO_MIN = 12f
        private const val PRIMER_GIRO_EXTRA = 8f
        private const val GIRO_MIN = 16f
        private const val GIRO_EXTRA = 10f
        private const val MS_DE_GRACIA_AL_GIRAR = 900.0
        private const val MS_LIBRES_ALREDEDOR_DEL_CRUCE = 1000.0
        private const val MS_ENTRE_CRUCES = 700.0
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
        private const val MS_MINIMOS_ENTRE_GRUPOS = 560.0
        private const val PROBABILIDAD_DE_PAR_DE_CIRCULOS = 0.28f
        private const val FACTOR_DE_REFRACTARIO_EN_MONIGOTE = 0.5f
        private const val DESPLAZAMIENTO_DE_LA_MOCHILA = 0.05f
        const val PUNTOS_POR_ROMPER = 15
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
        private const val MS_DE_TOQUE_ADELANTADO_ARMADO = 200.0
        private const val MS_SIN_OTROS_TRAS_UN_BOMBO = 80.0
        private const val MS_DE_GRACIA_DEL_PIANO = 7000.0
        private const val MS_ENTRE_NOTAS_DEL_PIANO = 450.0
        private const val MS_DE_RESPETO_AL_LIDER = 500.0
        private const val MS_ENTRE_NOTAS_DE_UNA_TECLA = 700.0
        private const val MS_ENTRE_GRIETAS = 900.0
        private const val MS_ANTIMACHACAR = 500.0
        private const val MS_DE_TOQUE_DOBLE = 450.0
        private const val MS_DE_VENTANA_DE_CURACION = 1500.0
        private const val MAXIMO_CURADO_POR_VENTANA = 1f
        private const val MS_ENTRE_SOSTENIDOS = 1500.0
        private const val MS_SIN_NOTAS_AL_EMPEZAR = 5000.0
        private const val MS_SIN_NOTAS_TRAS_TECLA_NUEVA = 4000.0
        private const val MS_DE_TOQUE_SOBRE_GOLPE_IGNORADO = 300.0
        private const val MS_ENTRE_CASTIGOS_POR_TOCAR = 600.0
        private const val SEGUNDOS_DEL_PIANO = 50f
        private const val SEGUNDOS_MINIMOS_PARA_TECLA_NUEVA = 14f
        private const val SEGUNDOS_MINIMOS_PARA_CUATRO = 20f
        private const val RACHA_PARA_CUATRO = 10
        private const val SEGUNDOS_SIN_AUDIO_PARA_PREGUNTAR = 20f
        private const val MS_SIN_NOTAS_PARA_EL_GESTO = 600.0
        private const val MS_DE_GRACIA_AL_SUBIR = 3000.0
        private const val MS_DE_TOLERANCIA_AL_SOLTAR_SOSTENIDA = 120.0
        const val TOPE_DE_NOTAS_CON_CUATRO = 20f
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
        const val BALAS_X_DE_NACIMIENTO = 0.97f
        const val BALAS_BEATS_ENTRE_COMPUERTAS = 2.0
        const val BALAS_MS_SIN_RITMO = 2200.0
        const val SEGUNDOS_SIN_BALAS_AL_ENTRAR = 3.5f
        const val PERFIL_MINIMO_PARA_BALAS = 12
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
