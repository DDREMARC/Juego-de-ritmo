package com.dremarc.juegoderitmo

import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min

class MundoLateral(private val puntos: Int = DetectorDeGolpes.PUNTOS_DE_ESPECTRO) {
    val puntosDelPoligono = puntos

    val inferior = Hilo()
    val superior = Hilo()
    val medio = Hilo()
    val perfil = Perfil()
    val pasillo = DesplazamientoDelPasillo()

    var aspecto = 2.2f
    var intensidad = 0f
    var factorDeVelocidad = 1f

    val velocidad: Float
        get() = VELOCIDAD * factorDeVelocidad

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
    var alturaMedios = 0f
        private set

    private val latido = Latido(segundosEnCrecer = 0.05f, segundosEnEncoger = 0.4f)
    private val radios = FloatArray(puntos) { RADIO_MINIMO }
    private var maximoEspectro = NIVEL_MINIMO
    private var maximoGraves = NIVEL_MINIMO
    private var maximoAgudos = NIVEL_MINIMO
    private var maximoMedios = NIVEL_MINIMO
    private var segundosDesdeVertice = 0f
    private var centroDelTerreno = 0.5f
    private var agudosSuaves = 0f
    private var gravesSuaves = 0f

    fun radio(i: Int) = radios[i] * (1f + 0.3f * pulso)

    fun avanzar(
        segundos: Float,
        activo: Boolean,
        fuerza: Float,
        graves: Float,
        agudos: Float,
        espectro: FloatArray,
        golpe: Boolean,
        medios: Float = 0f,
    ) {
        if (!activo || segundos <= 0f) return

        latido.avanzar(fuerza, segundos)
        elevacion = latido.valor

        val olvido = exp(-segundos / SEGUNDOS_DE_MEMORIA)
        maximoGraves = max(NIVEL_MINIMO, maximoGraves * olvido)
        maximoGraves = max(maximoGraves, graves)
        maximoAgudos = max(NIVEL_MINIMO, maximoAgudos * olvido)
        maximoAgudos = max(maximoAgudos, agudos)
        maximoMedios = max(NIVEL_MINIMO, maximoMedios * olvido)
        maximoMedios = max(maximoMedios, medios)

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
        alturaMedios = min(1f, medios / maximoMedios)
        val suavizado = 1f - exp(-segundos / SEGUNDOS_DEL_TERRENO_SUAVE)
        agudosSuaves += (alturaAgudos - agudosSuaves) * suavizado
        gravesSuaves += (alturaGraves - gravesSuaves) * suavizado

        val avance = velocidad * segundos
        inferior.mover(avance)
        superior.mover(avance)
        medio.mover(avance)
        perfil.mover(avance)
        desplazamiento += avance
        pasillo.avanzar(segundos, velocidad * aspecto, golpe, intensidad)

        segundosDesdeVertice += segundos
        if (golpe || segundosDesdeVertice >= SEGUNDOS_ENTRE_VERTICES) {
            val salto = if (golpe) SALTO_DEL_GOLPE else 0f
            inferior.agregar(1f, min(TECHO, 0.08f + 0.10f * elevacion + 0.22f * alturaGraves + salto))
            agregarAlTerreno(segundosDesdeVertice)
            medio.agregar(1f, 0.40f + 0.12f * alturaMedios + 0.04f * elevacion)
            superior.agregar(1f, min(TECHO, 0.60f + 0.08f * elevacion + 0.22f * alturaAgudos + salto))
            segundosDesdeVertice = 0f
        }
    }

    private fun agregarAlTerreno(segundos: Float) {
        val mitad = MITAD_DEL_TERRENO_SUAVE + (MITAD_DEL_TERRENO_DURO - MITAD_DEL_TERRENO_SUAVE) * intensidad
        val deseado = (0.5f + 0.55f * (agudosSuaves - gravesSuaves)).coerceIn(mitad + 0.06f, 0.94f - mitad)
        val pendiente = PENDIENTE_DEL_TERRENO * velocidad * aspecto
        val paso = pendiente * segundos
        centroDelTerreno += ((deseado - centroDelTerreno) * (1f - exp(-segundos / SEGUNDOS_DEL_CENTRO))).coerceIn(-paso, paso)
        centroDelTerreno = centroDelTerreno.coerceIn(mitad + 0.06f, 0.94f - mitad)
        val centro = (centroDelTerreno + pasillo.valor).coerceIn(mitad + 0.06f, 0.94f - mitad)
        perfil.agregar(1f, centro - mitad, centro + mitad, false, false)
    }

    companion object {
        const val VELOCIDAD = 0.22f
        const val X_JUGADOR = 0.2f
        const val PENDIENTE_DEL_TERRENO = 0.65f
        const val MITAD_DEL_TERRENO_SUAVE = 0.20f
        const val MITAD_DEL_TERRENO_DURO = 0.145f
        private const val SEGUNDOS_ENTRE_VERTICES = 0.08f
        private const val SEGUNDOS_DEL_TERRENO_SUAVE = 0.45f
        private const val SEGUNDOS_DEL_CENTRO = 0.4f
        private const val SEGUNDOS_DEL_PULSO = 0.15f
        private const val SEGUNDOS_DE_MEMORIA = 6f
        private const val NIVEL_MINIMO = 0.05f
        private const val RADIO_MINIMO = 0.35f
        private const val SALTO_DEL_GOLPE = 0.08f
        private const val TECHO = 0.98f
    }
}
