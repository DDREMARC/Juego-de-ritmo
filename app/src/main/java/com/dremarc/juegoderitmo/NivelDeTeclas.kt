package com.dremarc.juegoderitmo

import kotlin.math.max
import kotlin.math.min

class NivelDeTeclas {
    enum class Estado { TRES, SUBIENDO, CUATRO, PREGUNTA }

    enum class Aviso { NINGUNO, OFRECER, SUBIENDO, PREGUNTA }

    var estado = Estado.TRES
        private set
    var armado = false
        private set
    var division = 0f
        private set
    var llegoACuatroAhora = false
        private set
    var salioDeCuatroAhora = false
        private set
    var segundosEnElEstado = 0f
        private set

    var anunciando = false
        private set
    var manual = false
        private set
    private var completandoManual = false
    private var objetivoManual = 0f
    var segundosAnunciando = 0f
        private set

    private val toques = DoubleArray(TECLAS_DE_LA_SENAL) { Double.NEGATIVE_INFINITY }
    private var enfriamiento = ENFRIAMIENTO_INICIAL_SEGUNDOS
    private var segundosArmado = 0f

    val hayCuatro: Boolean get() = estado == Estado.CUATRO

    val aceptaElGesto: Boolean get() = armado || anunciando

    val pidiendoElGesto: Boolean get() = estado == Estado.TRES && (armado || anunciando)

    val multiplicador: Float get() = if (estado == Estado.CUATRO) MULTIPLICADOR_CUATRO else 1f

    val aviso: Aviso
        get() = when {
            estado == Estado.SUBIENDO && manual -> Aviso.NINGUNO
            estado == Estado.SUBIENDO -> Aviso.SUBIENDO
            anunciando -> Aviso.SUBIENDO
            estado == Estado.PREGUNTA -> Aviso.PREGUNTA
            armado -> Aviso.OFRECER
            else -> Aviso.NINGUNO
        }

    val segundosRestantesDeLaPregunta: Float
        get() = if (estado == Estado.PREGUNTA) max(0f, PREGUNTA_SEGUNDOS - segundosEnElEstado) else 0f

    fun reiniciar() {
        estado = Estado.TRES
        armado = false
        division = 0f
        llegoACuatroAhora = false
        salioDeCuatroAhora = false
        segundosEnElEstado = 0f
        enfriamiento = ENFRIAMIENTO_INICIAL_SEGUNDOS
        segundosArmado = 0f
        anunciando = false
        segundosAnunciando = 0f
        manual = false
        completandoManual = false
        objetivoManual = 0f
        olvidarToques()
    }

    fun puedeOfrecer(): Boolean = estado == Estado.TRES && !armado && !anunciando && enfriamiento <= 0f

    fun anunciar(): Boolean {
        if (!puedeOfrecer()) return false
        anunciando = true
        segundosAnunciando = 0f
        return true
    }

    fun listaParaSubirSola(): Boolean = anunciando && segundosAnunciando >= LEAD_IN_SEGUNDOS

    fun subirSolo() {
        if (!anunciando || estado != Estado.TRES) return
        anunciando = false
        subir()
    }

    fun cancelarAnuncio() {
        if (!anunciando) return
        anunciando = false
        segundosAnunciando = 0f
        if (estado == Estado.TRES) enfriamiento = ENFRIAMIENTO_SEGUNDOS
    }

    fun puedeSepararAMano(): Boolean = estado == Estado.TRES && !armado && !manual

    fun empezarManual(): Boolean {
        if (!puedeSepararAMano()) return false
        estado = Estado.SUBIENDO
        anunciando = false
        segundosAnunciando = 0f
        manual = true
        completandoManual = false
        objetivoManual = 0f
        segundosEnElEstado = 0f
        olvidarToques()
        return true
    }

    fun moverManual(progreso: Float) {
        if (manual && !completandoManual) objetivoManual = progreso.coerceIn(0f, 1f)
    }

    fun completarManual() {
        if (manual) completandoManual = true
    }

    fun cancelarManual() {
        if (!manual || completandoManual) return
        manual = false
        estado = Estado.TRES
        segundosEnElEstado = 0f
    }

    fun armar(): Boolean {
        if (!puedeOfrecer()) return false
        armado = true
        segundosArmado = 0f
        olvidarToques()
        return true
    }

    fun desarmar() {
        if (!armado) return
        armado = false
        olvidarToques()
        if (estado == Estado.TRES) enfriamiento = ENFRIAMIENTO_SEGUNDOS
    }

    fun registrarToque(carril: Int, ms: Double, hayNotasCerca: Boolean): Boolean {
        if (carril !in 0 until TECLAS_DE_LA_SENAL) return false
        if (!aceptaElGesto || (estado != Estado.TRES && estado != Estado.PREGUNTA)) return false
        if (hayNotasCerca) {
            olvidarToques()
            return false
        }
        toques[carril] = ms
        var minimo = Double.MAX_VALUE
        var maximo = -Double.MAX_VALUE
        for (k in 0 until TECLAS_DE_LA_SENAL) {
            val t = toques[k]
            if (t == Double.NEGATIVE_INFINITY) return false
            if (t < minimo) minimo = t
            if (t > maximo) maximo = t
        }
        if (maximo - minimo > GESTO_MS) return false
        subir()
        return true
    }

    private fun subir() {
        estado = Estado.SUBIENDO
        manual = false
        completandoManual = false
        segundosEnElEstado = 0f
        armado = false
        anunciando = false
        segundosAnunciando = 0f
        olvidarToques()
    }

    fun cancionTermino() {
        when (estado) {
            Estado.CUATRO, Estado.SUBIENDO -> {
                if (estado == Estado.CUATRO) salioDeCuatroAhora = true
                preguntar()
            }
            Estado.PREGUNTA -> segundosEnElEstado = 0f
            Estado.TRES -> {
                armado = false
                anunciando = false
                olvidarToques()
            }
        }
    }

    private fun preguntar() {
        manual = false
        completandoManual = false
        anunciando = false
        estado = Estado.PREGUNTA
        segundosEnElEstado = 0f
        armado = true
        olvidarToques()
    }

    fun avanzar(segundos: Float) {
        llegoACuatroAhora = false
        if (segundos <= 0f) return
        segundosEnElEstado += segundos
        when (estado) {
            Estado.SUBIENDO -> if (manual) {
                if (completandoManual) {
                    division = min(1f, division + segundos / SEGUNDOS_DE_REMATE)
                } else {
                    val objetivo = suavizar(objetivoManual)
                    division += (objetivo - division) * min(1f, segundos * SEGUIMIENTO_MANUAL)
                }
                if (division >= 0.999f) {
                    estado = Estado.CUATRO
                    manual = false
                    completandoManual = false
                    division = 1f
                    segundosEnElEstado = 0f
                    llegoACuatroAhora = true
                }
            } else {
                division = suavizar(min(1f, segundosEnElEstado / SEGUNDOS_DE_SUBIDA))
                if (segundosEnElEstado >= SEGUNDOS_DE_SUBIDA) {
                    estado = Estado.CUATRO
                    division = 1f
                    segundosEnElEstado = 0f
                    llegoACuatroAhora = true
                }
            }
            Estado.CUATRO -> division = 1f
            Estado.PREGUNTA -> {
                division = max(0f, division - segundos / SEGUNDOS_DE_UNION)
                if (segundosEnElEstado >= PREGUNTA_SEGUNDOS) {
                    estado = Estado.TRES
                    armado = false
                    enfriamiento = ENFRIAMIENTO_SEGUNDOS
                    segundosEnElEstado = 0f
                    olvidarToques()
                }
            }
            Estado.TRES -> {
                division = max(0f, division - segundos / SEGUNDOS_DE_UNION)
                if (enfriamiento > 0f) enfriamiento = max(0f, enfriamiento - segundos)
                if (anunciando) segundosAnunciando += segundos
                if (armado) {
                    segundosArmado += segundos
                    if (segundosArmado >= ARMADO_SEGUNDOS) desarmar()
                }
            }
        }
    }

    fun consumirSalida(): Boolean {
        val salio = salioDeCuatroAhora
        salioDeCuatroAhora = false
        return salio
    }

    private fun olvidarToques() {
        java.util.Arrays.fill(toques, Double.NEGATIVE_INFINITY)
    }

    companion object {
        const val TECLAS_DE_LA_SENAL = 3
        const val OFERTA_AUTOMATICA = true
        const val LEAD_IN_SEGUNDOS = 3.5f
        const val ESPERA_MAXIMA_SEGUNDOS = 6f
        const val SEGUNDOS_DE_REMATE = 0.4f
        const val SEGUIMIENTO_MANUAL = 14f
        const val CARRILES = 4
        const val GESTO_MS = 250.0
        const val MULTIPLICADOR_CUATRO = 1.25f
        const val SEGUNDOS_DE_SUBIDA = 0.9f
        const val SEGUNDOS_DE_UNION = 0.5f
        const val ARMADO_SEGUNDOS = 12f
        const val PREGUNTA_SEGUNDOS = 15f
        const val ENFRIAMIENTO_SEGUNDOS = 45f
        const val ENFRIAMIENTO_INICIAL_SEGUNDOS = 20f
        const val CARRIL_DIVIDIDO = 3
        const val CARRIL_DE_LOS_MEDIOS = 1

        fun suavizar(u: Float): Float {
            val x = u.coerceIn(0f, 1f)
            return x * x * (3f - 2f * x)
        }

        fun bandaDeCarril(carril: Int): Int = if (carril == CARRIL_DIVIDIDO) CARRIL_DE_LOS_MEDIOS else carril

        fun ranuraDeCarril(carril: Int, cuatro: Boolean): Int {
            if (!cuatro) return if (carril == CARRIL_DIVIDIDO) CARRIL_DE_LOS_MEDIOS else carril
            return when (carril) {
                0 -> 0
                1 -> 1
                3 -> 2
                2 -> 3
                else -> -1
            }
        }

        fun carrilDeRanura(ranura: Int, cuatro: Boolean): Int {
            if (!cuatro) return if (ranura in 0..2) ranura else -1
            return when (ranura) {
                0 -> 0
                1 -> 1
                2 -> 3
                3 -> 2
                else -> -1
            }
        }
    }
}
