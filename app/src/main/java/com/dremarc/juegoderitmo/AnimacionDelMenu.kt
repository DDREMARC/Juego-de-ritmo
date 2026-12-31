package com.dremarc.juegoderitmo

import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

class AnimacionDelMenu(var reducido: Boolean = false) {
    var segundosDelSimbolo = 0f
        private set
    var segundosDeLaLista = 0f
        private set
    var respiracion = 1f
        private set
    var ondaIzquierda = 0f
        private set
    var ondaDerecha = 0f
        private set

    private var reloj = 0f
    private var musica = 0f
    private var pulsoSuave = 0f

    fun reiniciarElDibujo() {
        segundosDelSimbolo = 0f
    }

    fun reiniciarLaLista() {
        segundosDeLaLista = 0f
    }

    fun avanzar(segundos: Float, pulso: Float, nivel: Float) {
        val dt = min(max(segundos, 0f), 0.1f)
        segundosDelSimbolo = min(segundosDelSimbolo + dt, 60f)
        segundosDeLaLista = min(segundosDeLaLista + dt, 60f)
        reloj += dt
        if (reloj > 4096f) reloj -= 4096f
        if (reducido) {
            respiracion = 1f
            ondaIzquierda = 0f
            ondaDerecha = 0f
            return
        }
        val hay = if (nivel > UMBRAL_DE_MUSICA) 1f else 0f
        musica = acercar(musica, hay, dt, 0.4f)
        pulsoSuave = acercar(pulsoSuave, pulso.coerceIn(0f, 1f), dt, 0.06f)
        respiracion = respiracionDe(musica, pulsoSuave, reloj)
        val n = nivel.coerceIn(0f, 1f)
        val viva = sin(reloj * 9f)
        val viva2 = sin(reloj * 7.3f + 1.7f)
        val lenta = sin(reloj * DOS_PI / PERIODO_LENTO)
        val lenta2 = sin(reloj * DOS_PI / PERIODO_LENTO + 2.1f)
        ondaIzquierda = musica * n * viva + (1f - musica) * 0.3f * lenta
        ondaDerecha = musica * n * viva2 + (1f - musica) * 0.3f * lenta2
    }

    fun rellenoDeFila(fila: Int): Float = relleno(segundosDeLaLista, fila, reducido)

    fun progresoDelDibujo(): Float = progresoDeDibujo(segundosDelSimbolo, reducido)

    fun variante(segundos: Float): Int = varianteDeTrazo(segundos, reducido)

    companion object {
        const val VARIANTES = 3
        const val HERCIOS_DE_VARIANTE = 6f
        const val SEGUNDOS_DE_DIBUJO = 0.9f
        const val RESPIRACION_MAXIMA = 0.04f
        const val PERIODO_LENTO = 4f
        const val SEGUNDOS_DE_RELLENO = 0.5f
        const val RETRASO_MAXIMO_DE_FILA = 0.3f
        const val RETRASO_POR_FILA = 0.05f
        const val ENCOGER_AL_APRETAR = 0.04f
        const val UMBRAL_DE_MUSICA = 0.05f
        private const val DOS_PI = (2.0 * PI).toFloat()

        fun suavizado(t: Float): Float {
            val u = t.coerceIn(0f, 1f)
            return u * u * (3f - 2f * u)
        }

        fun salida(t: Float): Float {
            val u = 1f - t.coerceIn(0f, 1f)
            return 1f - u * u * u
        }

        fun varianteDeTrazo(segundos: Float, reducido: Boolean): Int {
            if (reducido) return 0
            val k = floor(max(segundos, 0f) * HERCIOS_DE_VARIANTE).toLong()
            return (k % VARIANTES).toInt()
        }

        fun tiempoDeVariante(variante: Int): Float = variante * 3.7f

        fun progresoDeDibujo(segundos: Float, reducido: Boolean): Float {
            if (reducido) return 1f
            return salida(segundos / SEGUNDOS_DE_DIBUJO)
        }

        fun respiracionDe(musica: Float, pulso: Float, reloj: Float): Float {
            val m = musica.coerceIn(0f, 1f)
            val alLatido = 2f * pulso.coerceIn(0f, 1f) - 1f
            val lenta = 0.6f * sin(reloj * DOS_PI / PERIODO_LENTO)
            val mezcla = m * alLatido + (1f - m) * lenta
            return 1f + RESPIRACION_MAXIMA * mezcla.coerceIn(-1f, 1f)
        }

        fun relleno(segundos: Float, fila: Int, reducido: Boolean): Float {
            if (reducido) return 1f
            val retraso = min(RETRASO_MAXIMO_DE_FILA, max(0, fila) * RETRASO_POR_FILA)
            return suavizado((segundos - retraso) / SEGUNDOS_DE_RELLENO)
        }

        fun acercar(actual: Float, objetivo: Float, segundos: Float, constante: Float): Float =
            actual + (objetivo - actual) * (1f - exp(-max(segundos, 0f) / constante))

        fun suavizarNivel(actual: Float, objetivo: Float, segundos: Float): Float =
            acercar(actual, objetivo, segundos, if (objetivo > actual) 0.04f else 0.12f)

        fun escalaAlApretar(apretado: Float): Float = 1f - ENCOGER_AL_APRETAR * apretado.coerceIn(0f, 1f)

        fun brilloAlApretar(apretado: Float): Float = 0.4f * apretado.coerceIn(0f, 1f)

        fun disparoDeFlechas(visibilidad: Float, reducido: Boolean): Float {
            if (reducido) return 0f
            return salida(1f - visibilidad.coerceIn(0f, 1f))
        }

        fun alfaDeFlechas(visibilidad: Float, reducido: Boolean): Float {
            val v = visibilidad.coerceIn(0f, 1f)
            return if (reducido) v else min(1f, v * 2f)
        }

        const val ANCHO_DEL_FRENTE = 0.18f

        fun frenteDelDibujo(progreso: Float): Float = progreso.coerceIn(0f, 1f) * (1f + ANCHO_DEL_FRENTE)

        fun deformacionDeDibujo(frente: Float, posicion: Float): Float =
            suavizado((frente - posicion) / ANCHO_DEL_FRENTE)
    }
}
