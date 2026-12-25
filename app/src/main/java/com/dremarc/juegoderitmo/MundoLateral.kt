package com.dremarc.juegoderitmo

import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min

class MundoLateral(private val puntos: Int = DetectorDeGolpes.PUNTOS_DE_ESPECTRO) {
    val puntosDelPoligono = puntos

    val inferior = Hilo()
    val superior = Hilo()

    var desplazamiento = 0f
        private set
    var pulso = 0f
        private set
    var elevacion = 0f
        private set
    var alturaGraves = 0f
        private set
    var alturaAgudos = 0f
        private set

    private val latido = Latido(segundosEnCrecer = 0.05f, segundosEnEncoger = 0.4f)
    private val radios = FloatArray(puntos) { RADIO_MINIMO }
    private var maximoEspectro = NIVEL_MINIMO
    private var maximoGraves = NIVEL_MINIMO
    private var maximoAgudos = NIVEL_MINIMO
    private var segundosDesdeVertice = 0f

    fun radio(i: Int) = radios[i] * (1f + 0.3f * pulso)

    fun avanzar(
        segundos: Float,
        activo: Boolean,
        fuerza: Float,
        graves: Float,
        agudos: Float,
        espectro: FloatArray,
        golpe: Boolean,
    ) {
        if (!activo || segundos <= 0f) return

        latido.avanzar(fuerza, segundos)
        elevacion = latido.valor

        val olvido = exp(-segundos / SEGUNDOS_DE_MEMORIA)
        maximoGraves = max(NIVEL_MINIMO, maximoGraves * olvido)
        maximoGraves = max(maximoGraves, graves)
        maximoAgudos = max(NIVEL_MINIMO, maximoAgudos * olvido)
        maximoAgudos = max(maximoAgudos, agudos)

        maximoEspectro = max(NIVEL_MINIMO, maximoEspectro * olvido)
        for (i in 0 until min(puntos, espectro.size)) maximoEspectro = max(maximoEspectro, espectro[i])
        for (i in 0 until min(puntos, espectro.size)) {
            val meta = RADIO_MINIMO + (1f - RADIO_MINIMO) * min(1f, espectro[i] / maximoEspectro)
            val tiempo = if (meta > radios[i]) 0.03f else 0.2f
            radios[i] += (meta - radios[i]) * (1f - exp(-segundos / tiempo))
        }

        pulso = if (golpe) 1f else pulso * exp(-segundos / SEGUNDOS_DEL_PULSO)

        alturaGraves = min(1f, graves / maximoGraves)
        alturaAgudos = min(1f, agudos / maximoAgudos)

        val avance = VELOCIDAD * segundos
        inferior.mover(avance)
        superior.mover(avance)
        desplazamiento += avance

        segundosDesdeVertice += segundos
        if (golpe || segundosDesdeVertice >= SEGUNDOS_ENTRE_VERTICES) {
            val salto = if (golpe) SALTO_DEL_GOLPE else 0f
            inferior.agregar(1f, min(TECHO, 0.10f + 0.20f * elevacion + 0.30f * alturaGraves + salto))
            superior.agregar(1f, min(TECHO, 0.62f + 0.12f * elevacion + 0.25f * alturaAgudos + salto))
            segundosDesdeVertice = 0f
        }
    }

    companion object {
        const val VELOCIDAD = 0.3f
        const val X_JUGADOR = 0.22f
        private const val SEGUNDOS_ENTRE_VERTICES = 0.08f
        private const val SEGUNDOS_DEL_PULSO = 0.15f
        private const val SEGUNDOS_DE_MEMORIA = 6f
        private const val NIVEL_MINIMO = 0.05f
        private const val RADIO_MINIMO = 0.35f
        private const val SALTO_DEL_GOLPE = 0.08f
        private const val TECHO = 0.98f
    }
}
