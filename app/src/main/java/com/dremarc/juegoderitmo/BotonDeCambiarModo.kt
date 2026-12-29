package com.dremarc.juegoderitmo

class BotonDeCambiarModo(
    private val segundosDeEspera: Float = SEGUNDOS_DE_ESPERA,
    private val segundosDeRetencion: Float = SEGUNDOS_DE_RETENCION
) {
    var visible = false
        private set

    private var segundosApretado = 0f

    val progreso: Float
        get() = (segundosApretado / segundosDeRetencion).coerceIn(0f, 1f)

    fun avanzar(segundosEnElModo: Float, enJuego: Boolean, transitando: Boolean, fijo: Boolean) {
        visible = enJuego && !transitando && (segundosEnElModo >= segundosDeEspera || fijo)
        if (!visible) segundosApretado = 0f
    }

    fun soltar() {
        segundosApretado = 0f
    }

    fun mantener(segundos: Float): Boolean {
        if (!visible) {
            segundosApretado = 0f
            return false
        }
        segundosApretado += segundos
        return segundosApretado >= segundosDeRetencion
    }

    fun consumeElToque(x: Float, y: Float, centroX: Float, centroY: Float, rx: Float, ry: Float): Boolean =
        visible && GeometriaDeBotones.contiene(x, y, centroX, centroY, rx, ry)

    companion object {
        const val SEGUNDOS_DE_ESPERA = 45f
        const val SEGUNDOS_DE_RETENCION = 0.5f
        const val TEXTO = "Cambiar modo"
        const val TEXTO_FIJAR = "Fijar modo"
        const val TEXTO_FIJO = "Modo fijo"
    }
}
