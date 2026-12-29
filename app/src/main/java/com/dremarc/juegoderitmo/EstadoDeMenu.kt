package com.dremarc.juegoderitmo

import kotlin.math.max
import kotlin.math.min

enum class Pantalla { MENU, SALIENDO, JUEGO, FIN }

class EstadoDeMenu {
    var pantalla = Pantalla.MENU
        private set
    var visibilidad = 1f
        private set

    val aceptaToques: Boolean
        get() = (pantalla == Pantalla.MENU || pantalla == Pantalla.FIN) && visibilidad >= 0.95f

    val jugando: Boolean
        get() = pantalla != Pantalla.MENU

    fun jugar(): Boolean {
        if (pantalla != Pantalla.MENU && pantalla != Pantalla.FIN) return false
        pantalla = Pantalla.SALIENDO
        return true
    }

    fun irAlMenu(): Boolean {
        if (pantalla != Pantalla.FIN) return false
        pantalla = Pantalla.MENU
        return true
    }

    fun salirDelJuego(): Boolean {
        if (pantalla != Pantalla.JUEGO) return false
        pantalla = Pantalla.MENU
        visibilidad = 0f
        return true
    }

    fun avanzar(segundos: Float, fase: FaseDePartida) {
        when (pantalla) {
            Pantalla.MENU -> visibilidad = min(1f, visibilidad + segundos / SEGUNDOS_DE_ENTRADA)
            Pantalla.SALIENDO -> {
                visibilidad = max(0f, visibilidad - segundos / SEGUNDOS_DE_SALIDA)
                if (visibilidad <= 0f) pantalla = Pantalla.JUEGO
            }
            Pantalla.JUEGO -> if (fase == FaseDePartida.TERMINADA) pantalla = Pantalla.FIN
            Pantalla.FIN -> visibilidad = min(1f, visibilidad + segundos / SEGUNDOS_DE_ENTRADA)
        }
    }

    companion object {
        const val SEGUNDOS_DE_SALIDA = 0.6f
        const val SEGUNDOS_DE_ENTRADA = 0.5f
    }
}
