package com.dremarc.juegoderitmo

import kotlin.math.max
import kotlin.math.min

class PideRepetir {
    enum class Destino { NORMAL, BOTON }

    private var clave = 0L
    private var pedido = false
    private var usado = false
    private var permitido = false

    var alfa = 0f
        private set
    var angulo = 0f
        private set

    val activo: Boolean get() = pedido && permitido && alfa >= ALFA_MINIMA_PARA_TOCAR

    fun reiniciar() {
        clave = 0L
        pedido = false
        usado = false
        permitido = false
        alfa = 0f
    }

    fun ocultar() {
        pedido = false
    }

    fun actualizar(nuevaClave: Long, duracionMs: Long, posicionMs: Long, sonando: Boolean) {
        if (nuevaClave != clave) {
            clave = nuevaClave
            pedido = false
            usado = false
        }
        if (duracionMs < DURACION_MINIMA_MS || !sonando) {
            pedido = false
            return
        }
        val faltan = duracionMs - posicionMs
        if (faltan > REARME_MS) {
            pedido = false
            usado = false
            return
        }
        if (!usado && posicionMs > 0L && faltan <= ANTES_DEL_FINAL_MS) pedido = true
    }

    fun avanzar(segundos: Float, puedeVerse: Boolean) {
        permitido = puedeVerse
        val objetivo = if (pedido && puedeVerse) 1f else 0f
        val paso = segundos / SEGUNDOS_DE_FUNDIDO
        alfa = if (alfa < objetivo) min(objetivo, alfa + paso) else max(objetivo, alfa - paso)
        if (alfa > 0f) {
            angulo += GIRO_POR_SEGUNDO * segundos
            if (angulo >= DOS_PI) angulo -= DOS_PI
        }
    }

    fun enrutar(enElCirculo: Boolean, hayNotaAlAlcance: Boolean): Destino {
        if (!activo || !enElCirculo || hayNotaAlAlcance) return Destino.NORMAL
        return Destino.BOTON
    }

    fun tocado() {
        usado = true
        pedido = false
    }

    companion object {
        const val ANTES_DEL_FINAL_MS = 3000L
        const val REARME_MS = 5000L
        const val DURACION_MINIMA_MS = 20_000L
        const val SEGUNDOS_DE_FUNDIDO = 0.4f
        const val SEGUNDOS_POR_VUELTA = 6f
        const val ALFA_MINIMA_PARA_TOCAR = 0.5f
        const val DOS_PI = 6.2831855f
        const val GIRO_POR_SEGUNDO = DOS_PI / SEGUNDOS_POR_VUELTA
        const val CENTRO_X = 1200f
        const val CENTRO_Y = 555f
        const val RADIO = 78f
        const val GROSOR = 24f
        const val RADIO_DE_TOQUE = 130f
        const val Y_DEL_TEXTO = 712f
        const val TEXTO = "¿Repetir?"

        fun enCirculo(x: Float, y: Float, cx: Float, cy: Float, radio: Float): Boolean {
            val dx = x - cx
            val dy = y - cy
            return dx * dx + dy * dy <= radio * radio
        }
    }
}
