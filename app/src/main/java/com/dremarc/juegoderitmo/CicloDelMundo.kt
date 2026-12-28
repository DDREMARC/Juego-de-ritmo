package com.dremarc.juegoderitmo

import kotlin.math.sin

class CicloDelMundo(
    private val oido: FuenteDeAudio,
    private val hayMusica: () -> Boolean,
    private val volumen: () -> Int,
) {
    val mundo = MundoLateral()
    val partida = Partida(mundo)
    val onda = OndaCircular()

    var jugando = false

    var puente: PuenteConLaApp? = null
        set(valor) {
            field = valor
            partida.puente = valor
            valor?.registrarAlPausar { alPausar() }
        }

    val memoria = MemoriaDeLaCancion({ puente?.memoriaDeCanciones })
    val canciones = VistaDeCanciones({ puente?.memoriaDeCanciones })
    private var ritmoAplicado: RitmoGuardado? = null

    var estado = Estado.OYENDO
        private set
    var totalGolpes = 0
        private set
    var golpeAhora = false
        private set
    var golpeDeGravesAhora = false
        private set
    val golpesDeBandaAhora = BooleanArray(3)
    val caracteristicas = Caracteristicas()
    val perfil = PerfilDeCancion()
    val partes = PartesDeLaCancion()
    var datos = ""
        private set

    init {
        partida.cancion = perfil
        partida.partesDeCancion = partes
        partida.guardadas = memoria
    }

    private var ficha: FichaDeMusica? = null
    private var accesoALaMusica = false
    private var posicionAncla = 0L
    private var horaAncla = 0.0
    private var retrocesoVisto = false
    private var segundosSinLeerLaFicha = SEGUNDOS_ENTRE_PREGUNTAS

    fun alPausar() {
        memoria.alPausar()
    }

    private fun posicionDeLaMusica(horaMs: Double): Long {
        val f = ficha ?: return -1L
        if (!f.reproduciendo) return posicionAncla
        val pos = posicionAncla + (horaMs - horaAncla).toLong()
        return if (f.duracionMs > 0L) pos.coerceAtMost(f.duracionMs) else pos
    }

    private fun leerLaFicha(segundos: Float, horaMs: Double) {
        segundosSinLeerLaFicha += segundos
        if (segundosSinLeerLaFicha < SEGUNDOS_ENTRE_PREGUNTAS) return
        segundosSinLeerLaFicha = 0f
        val p = puente
        accesoALaMusica = p != null && p.accesoALaMusica
        val f = if (accesoALaMusica) p?.musicaSonando else null
        val previa = ficha
        ficha = f
        if (f == null) {
            retrocesoVisto = false
            return
        }
        val misma = previa != null && previa.reproduciendo && f.reproduciendo &&
            previa.titulo == f.titulo && previa.artista == f.artista && previa.duracionMs == f.duracionMs
        if (misma && f.posicionMs < posicionAncla + (horaMs - horaAncla).toLong() - MS_DE_RETROCESO_DUDOSO && !retrocesoVisto) {
            retrocesoVisto = true
            return
        }
        retrocesoVisto = false
        posicionAncla = f.posicionMs
        horaAncla = horaMs
    }

    private var tasaUsada = oido.tasaDeMuestreoHz
    private var golpes = DetectorDeGolpes(tasaUsada)
    private val silencio = DetectorDeSilencio()
    private val espectroTranquilo = FloatArray(DetectorDeGolpes.PUNTOS_DE_ESPECTRO)
    var suena = false
        private set
    private var volumenActual = 0
    private var segundosSinPreguntar = SEGUNDOS_ENTRE_PREGUNTAS
    private var cuadros = 0
    private var reloj = 0f
    private var segundosTranquilos = 0f
    private val nivelesParaLaMemoria = FloatArray(3)
    private var capturaAnterior = -1L
    private var ultimaFuerza = 0f

    fun empezarPartida() {
        partida.reiniciar()
        ritmoAplicado = null
        perfil.reiniciar()
        partes.reiniciar()
    }

    fun avanzar(segundos: Float, horaMs: Double) {
        if (oido.tasaDeMuestreoHz != tasaUsada) {
            tasaUsada = oido.tasaDeMuestreoHz
            golpes = DetectorDeGolpes(tasaUsada)
        }
        val muestras = oido.leer()
        val capturaActual = oido.capturas
        val capturaNueva = capturaActual == 0L || capturaActual != capturaAnterior
        capturaAnterior = capturaActual
        if (muestras == null) ultimaFuerza = 0f else if (capturaNueva) ultimaFuerza = calcularFuerza(muestras)
        val fuerza = ultimaFuerza
        val edad = oido.edadDelAudioMs().toDouble()
        val procesada = muestras != null && capturaNueva
        golpeAhora = procesada && golpes.procesar(muestras!!, horaMs - edad)
        golpeDeGravesAhora = procesada && golpes.golpeDeGraves
        for (k in golpesDeBandaAhora.indices) golpesDeBandaAhora[k] = procesada && golpes.golpeDeBanda[k]
        if (golpeAhora) totalGolpes++
        if (procesada) {
            golpes.llenar(caracteristicas)
        } else if (muestras == null) {
            caracteristicas.nivel = 0f
            caracteristicas.flujo = 0f
            caracteristicas.golpes = 0
        } else {
            caracteristicas.golpes = 0
        }

        segundosSinPreguntar += segundos
        if (segundosSinPreguntar >= SEGUNDOS_ENTRE_PREGUNTAS) {
            suena = hayMusica()
            volumenActual = volumen()
            segundosSinPreguntar = 0f
        }
        estado = silencio.revisar(muestras, segundos, suena, volumenActual)

        val activo = estado == Estado.OYENDO && suena && muestras != null
        leerLaFicha(segundos, horaMs)
        val posicionMusical = posicionDeLaMusica(horaMs)
        partida.posicionDeLaCancionMs = if (activo && ficha?.reproduciendo == true) posicionMusical else -1L
        nivelesParaLaMemoria[0] = mundo.alturaGraves
        nivelesParaLaMemoria[1] = mundo.alturaMedios
        nivelesParaLaMemoria[2] = mundo.alturaAgudos
        memoria.avanzar(ficha, posicionMusical, accesoALaMusica, activo, edad.toFloat(), golpesDeBandaAhora, procesada, horaMs, nivelesParaLaMemoria)
        if (activo) {
            perfil.avanzar(segundos, caracteristicas)
            partes.avanzar(segundos, caracteristicas)
        }
        onda.avanzar(segundos, if (activo) muestras else null)
        if (activo) {
            mundo.avanzar(
                segundos = segundos,
                activo = activo,
                fuerza = fuerza,
                graves = golpes.niveles[0],
                agudos = golpes.niveles[golpes.niveles.size - 1],
                espectro = golpes.espectro,
                golpe = golpeAhora,
                medios = golpes.niveles[1],
            )
        } else {
            avanzarTranquilo(segundos)
        }
        if (jugando) {
            partida.avanzar(
                segundos, activo, if (capturaNueva) golpes.ultimaSubida.toFloat() else 0f, golpeAhora, golpes.espectro,
                edad.toFloat(), golpeDeGravesAhora, golpesDeBandaAhora, capturaNueva,
            )
            val guardado = memoria.ritmoGuardado
            if (guardado != null && guardado !== ritmoAplicado && partida.sembrarRitmo(guardado.periodoMs, guardado.faseMs)) {
                ritmoAplicado = guardado
            }
            if (activo) {
                val predictor = partida.predictor
                memoria.muestrearRitmo(predictor.periodoMs, predictor.faseMs, predictor.confianza, partida.relojDeLaCancionMs, horaMs)
            }
        } else {
            partida.animarVista(segundos)
            partida.avanzarCalibracion(segundos, activo, golpeAhora, edad.toFloat(), golpeDeGravesAhora)
        }

        cuadros++
        reloj += segundos
        if (reloj >= 0.5f) {
            val porSegundo = (cuadros / reloj).toInt()
            val texto = if (suena) "sí" else "no"
            datos = "fuerza ${fuerza.toInt()}  ·  golpes $totalGolpes  ·  suena algo: $texto  ·  ritmo ${partida.predictor.bpm.toInt()} (${(partida.predictor.confianza * 100).toInt()} %)  ·  peso ${(partida.intensidad.valor * 100).toInt()} %  ·  $porSegundo cuadros/s"
            cuadros = 0
            reloj = 0f
        }
    }

    private fun avanzarTranquilo(segundos: Float) {
        segundosTranquilos += segundos
        val t = segundosTranquilos
        for (i in espectroTranquilo.indices) {
            espectroTranquilo[i] = 0.35f + 0.2f * sin(t * 0.7f + i * 0.9f)
        }
        mundo.avanzar(
            segundos = segundos,
            activo = true,
            fuerza = 10f + 3f * sin(t * 0.5f),
            graves = 0.4f + 0.15f * sin(t * 0.8f),
            agudos = 0.35f + 0.1f * sin(t * 1.1f + 1f),
            espectro = espectroTranquilo,
            golpe = false,
            medios = 0.4f + 0.12f * sin(t * 0.6f + 2f),
        )
    }

    private companion object {
        const val SEGUNDOS_ENTRE_PREGUNTAS = 0.25f
        const val MS_DE_RETROCESO_DUDOSO = 500L
    }
}
