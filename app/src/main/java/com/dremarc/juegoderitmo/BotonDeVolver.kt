package com.dremarc.juegoderitmo

class BotonDeVolver(private val segundosDeEspera: Float = SEGUNDOS_DE_ESPERA) {
    private var segundosEnSilencio = 0f

    var visible = false
        private set

    fun avanzar(segundos: Float, enJuego: Boolean, silencio: Boolean) {
        if (!enJuego || !silencio) {
            segundosEnSilencio = 0f
            visible = false
            return
        }
        segundosEnSilencio += segundos
        visible = segundosEnSilencio >= segundosDeEspera
    }

    fun consumeElToque(x: Float, y: Float, centroX: Float, centroY: Float, rx: Float, ry: Float): Boolean =
        visible && GeometriaDeBotones.contiene(x, y, centroX, centroY, rx, ry)

    companion object {
        const val SEGUNDOS_DE_ESPERA = 2f
        const val TEXTO = "Volver al menú"
    }
}
