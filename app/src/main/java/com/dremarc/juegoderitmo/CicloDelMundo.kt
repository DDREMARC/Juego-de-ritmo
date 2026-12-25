package com.dremarc.juegoderitmo

class CicloDelMundo(
    private val oido: FuenteDeAudio,
    private val hayMusica: () -> Boolean,
    private val volumen: () -> Int,
) {
    val mundo = MundoLateral()
    val partida = Partida(mundo)

    var estado = Estado.OYENDO
        private set
    var totalGolpes = 0
        private set
    var golpeAhora = false
        private set
    var datos = ""
        private set

    private val golpes = DetectorDeGolpes(oido.tasaDeMuestreoHz)
    private val silencio = DetectorDeSilencio()
    private var suena = false
    private var volumenActual = 0
    private var segundosSinPreguntar = SEGUNDOS_ENTRE_PREGUNTAS
    private var cuadros = 0
    private var reloj = 0f

    fun avanzar(segundos: Float, horaMs: Double) {
        val muestras = oido.leer()
        val fuerza = if (muestras == null) 0f else calcularFuerza(muestras)
        golpeAhora = muestras != null && golpes.procesar(muestras, horaMs)
        if (golpeAhora) totalGolpes++

        segundosSinPreguntar += segundos
        if (segundosSinPreguntar >= SEGUNDOS_ENTRE_PREGUNTAS) {
            suena = hayMusica()
            volumenActual = volumen()
            segundosSinPreguntar = 0f
        }
        estado = silencio.revisar(muestras, segundos, suena, volumenActual)

        val activo = estado == Estado.OYENDO && suena && muestras != null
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
        partida.avanzar(segundos, activo, golpes.ultimaSubida.toFloat(), golpeAhora, golpes.espectro)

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

    private companion object {
        const val SEGUNDOS_ENTRE_PREGUNTAS = 0.25f
    }
}
