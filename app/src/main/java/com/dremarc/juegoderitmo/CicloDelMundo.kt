package com.dremarc.juegoderitmo

import kotlin.math.sin

class CicloDelMundo(
    private val oido: FuenteDeAudio,
    private val hayMusica: () -> Boolean,
    private val volumen: () -> Int,
    ejecutar: (Runnable) -> Unit = MemoriaDeLaCancion.EJECUTOR_POR_DEFECTO,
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

    val memoria = MemoriaDeLaCancion({ puente?.memoriaDeCanciones }, ejecutar)
    val canciones = VistaDeCanciones({ puente?.memoriaDeCanciones })
    private var ritmoAplicado: RitmoGuardado? = null
    private var claveDeLaCancion: String? = null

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

    private val analisis = AnalisisDeAudio(oido, hayMusica, volumen)
    private val seguimiento = SeguimientoDeLaFicha({ puente?.accesoALaMusica == true }, { puente?.musicaSonando })

    fun alPausar() {
        memoria.alPausar()
    }

    private val espectroTranquilo = FloatArray(DetectorDeGolpes.PUNTOS_DE_ESPECTRO)
    val suena: Boolean get() = analisis.suena
    private var cuadros = 0
    private var reloj = 0f
    private var segundosTranquilos = 0f
    private var ultimaFuerza = 0f

    fun empezarPartida() {
        partida.reiniciar()
        ritmoAplicado = null
        claveDeLaCancion = null
        perfil.reiniciar()
        partes.reiniciar()
    }

    fun avanzar(segundos: Float, horaMs: Double) {
        analisis.avanzar(segundos, horaMs)
        val golpes = analisis.detector
        val muestras = analisis.muestras
        val capturaNueva = analisis.capturaNueva
        if (muestras == null) ultimaFuerza = 0f else if (capturaNueva) ultimaFuerza = calcularFuerza(muestras)
        val fuerza = ultimaFuerza
        val edad = analisis.edadMs
        val procesada = analisis.procesada
        golpeAhora = analisis.golpeAhora
        golpeDeGravesAhora = analisis.golpeDeGravesAhora
        for (k in golpesDeBandaAhora.indices) golpesDeBandaAhora[k] = analisis.golpesDeBandaAhora[k]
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

        estado = analisis.estado

        val activo = analisis.activo
        seguimiento.avanzar(segundos, horaMs)
        val ficha = seguimiento.ficha
        val claveDeLaFicha = if (ficha != null && ficha.esMusica) "${ficha.titulo}|${ficha.artista}|${ficha.duracionMs}" else null
        if (claveDeLaFicha != null) {
            if (claveDeLaCancion != null && claveDeLaFicha != claveDeLaCancion) partida.alCambiarLaCancion()
            if (claveDeLaFicha != claveDeLaCancion) analisis.reiniciarReparto()
            claveDeLaCancion = claveDeLaFicha
        }
        val accesoALaMusica = seguimiento.accesoALaMusica
        val posicionMusical = seguimiento.posicion(horaMs)
        partida.posicionDeLaCancionMs = if (activo && ficha?.reproduciendo == true) posicionMusical else -1L
        memoria.avanzar(ficha, posicionMusical, accesoALaMusica, activo, edad.toFloat(), golpesDeBandaAhora, procesada, horaMs, analisis.alturasDeBanda)
        analisis.repartoAdaptativo = memoria.repartoAdaptativo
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
                edad.toFloat(), golpeDeGravesAhora, golpesDeBandaAhora, capturaNueva, analisis.pocoGrave,
            )
            val guardado = memoria.ritmoGuardado
            if (guardado != null && guardado !== ritmoAplicado && partida.sembrarRitmo(guardado.periodoMs, guardado.faseMs)) {
                ritmoAplicado = guardado
            }
            if (activo && ficha?.esMusica != false) {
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
}
