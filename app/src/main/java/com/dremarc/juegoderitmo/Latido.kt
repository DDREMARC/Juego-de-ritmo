package com.dremarc.juegoderitmo

import kotlin.math.exp
import kotlin.math.max
import kotlin.math.sqrt

/**
 * La fuerza de un pedacito de sonido.
 * Se eleva al cuadrado (para que los negativos no resten), se promedia y se saca la raíz.
 */
fun calcularFuerza(muestras: IntArray): Float {
    if (muestras.isEmpty()) return 0f
    var suma = 0L
    for (m in muestras) suma += m * m
    return sqrt(suma.toFloat() / muestras.size)
}

/**
 * Convierte la fuerza en un latido de 0 a 1.
 * Crece de golpe y se encoge despacio. Juega con estos tres números para cambiar cómo se siente.
 */
class Latido(
    private val segundosEnCrecer: Float = 0.02f,
    private val segundosEnEncoger: Float = 0.25f,
    private val segundosDeMemoria: Float = 6f,
) {
    var valor = 0f
        private set

    /** Lo más fuerte que sonó hace poco. Sirve para comparar la canción consigo misma. */
    private var maximoReciente = FUERZA_MINIMA

    fun avanzar(fuerza: Float, segundos: Float) {
        // El máximo baja de a poquito, así una canción suave también llena el círculo.
        maximoReciente = max(FUERZA_MINIMA, maximoReciente * exp(-segundos / segundosDeMemoria))
        maximoReciente = max(maximoReciente, fuerza)

        val meta = fuerza / maximoReciente
        val tiempo = if (meta > valor) segundosEnCrecer else segundosEnEncoger
        // Avanza una parte de lo que falta. Usar los segundos hace que se vea igual a 60 o 120 cuadros.
        valor += (meta - valor) * (1f - exp(-segundos / tiempo))
    }

    private companion object {
        /** Evita que un ruidito casi mudo se vea como un gran golpe. */
        const val FUERZA_MINIMA = 2f
    }
}
