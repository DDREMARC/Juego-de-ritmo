package com.dremarc.juegoderitmo

import kotlin.math.max
import kotlin.math.min

enum class Pantalla { MENU, SALIENDO, JUEGO, FIN }

enum class PaginaDelMenu { PRINCIPAL, AJUSTES, MANUAL, PUNTAJES }

class EstadoDeMenu {
    var pantalla = Pantalla.MENU
        private set
    var visibilidad = 1f
        private set
    var pagina = PaginaDelMenu.PRINCIPAL
        private set

    val enAjustes: Boolean
        get() = pantalla == Pantalla.MENU && pagina == PaginaDelMenu.AJUSTES

    fun abrirAjustes(): Boolean {
        if (pantalla != Pantalla.MENU || pagina != PaginaDelMenu.PRINCIPAL) return false
        pagina = PaginaDelMenu.AJUSTES
        return true
    }

    fun cerrarAjustes(): Boolean {
        if (pagina != PaginaDelMenu.AJUSTES) return false
        pagina = PaginaDelMenu.PRINCIPAL
        return true
    }

    val enManual: Boolean
        get() = pantalla == Pantalla.MENU && pagina == PaginaDelMenu.MANUAL

    fun abrirManual(): Boolean {
        if (pantalla != Pantalla.MENU || pagina != PaginaDelMenu.AJUSTES) return false
        pagina = PaginaDelMenu.MANUAL
        return true
    }

    fun cerrarManual(): Boolean {
        if (pagina != PaginaDelMenu.MANUAL) return false
        pagina = PaginaDelMenu.AJUSTES
        return true
    }

    val enPuntajes: Boolean
        get() = pantalla == Pantalla.MENU && pagina == PaginaDelMenu.PUNTAJES

    fun abrirPuntajes(): Boolean {
        if (pantalla != Pantalla.MENU || pagina != PaginaDelMenu.PRINCIPAL) return false
        pagina = PaginaDelMenu.PUNTAJES
        return true
    }

    fun cerrarPuntajes(): Boolean {
        if (pagina != PaginaDelMenu.PUNTAJES) return false
        pagina = PaginaDelMenu.PRINCIPAL
        return true
    }

    val aceptaToques: Boolean
        get() = (pantalla == Pantalla.MENU || pantalla == Pantalla.FIN) && visibilidad >= 0.95f

    val jugando: Boolean
        get() = pantalla != Pantalla.MENU

    fun jugar(): Boolean {
        if (pantalla != Pantalla.MENU && pantalla != Pantalla.FIN) return false
        pantalla = Pantalla.SALIENDO
        pagina = PaginaDelMenu.PRINCIPAL
        return true
    }

    fun irAlMenu(): Boolean {
        if (pantalla != Pantalla.FIN) return false
        pantalla = Pantalla.MENU
        pagina = PaginaDelMenu.PRINCIPAL
        return true
    }

    fun salirDelJuego(): Boolean {
        if (pantalla != Pantalla.JUEGO) return false
        pantalla = Pantalla.MENU
        pagina = PaginaDelMenu.PRINCIPAL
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
