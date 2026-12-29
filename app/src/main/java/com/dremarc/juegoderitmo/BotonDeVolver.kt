package com.dremarc.juegoderitmo

class BotonDeVolver(
    private val segundosDeEspera: Float = SEGUNDOS_DE_ESPERA,
    private val segundosDeRetencion: Float = SEGUNDOS_DE_RETENCION
) {
    private var segundosEnSilencio = 0f

    var visible = false
        private set

    fun avanzar(segundos: Float, enJuego: Boolean, silencio: Boolean) {
        if (!enJuego || !silencio) {
            segundosEnSilencio = 0f
            visible = false
            segundosApretado = 0f
            return
        }
        segundosEnSilencio += segundos
        visible = segundosEnSilencio >= segundosDeEspera
    }

    private var segundosApretado = 0f

    val progreso: Float
        get() = (segundosApretado / segundosDeRetencion).coerceIn(0f, 1f)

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
        const val SEGUNDOS_DE_ESPERA = 2f
        const val SEGUNDOS_DE_RETENCION = 0.5f
        const val TEXTO = "Volver al menú"
    }
}
