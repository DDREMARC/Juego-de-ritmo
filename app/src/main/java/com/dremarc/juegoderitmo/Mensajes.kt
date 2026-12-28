package com.dremarc.juegoderitmo

const val TEXTO_PREPARANDO = "Preparando el ritmo"
const val TEXTO_PREPARANDO_ORBE = "Preparando el ritmo\nArrastra el dedo para moverte"
const val TEXTO_PREPARANDO_OLA = "Preparando el ritmo\nMantén el dedo para subir"
const val TEXTO_PREPARANDO_MONIGOTE = "Preparando el ritmo\nToca para saltar"

fun textoPreparando(escena: Escena) = when (escena) {
    Escena.ORBE -> TEXTO_PREPARANDO_ORBE
    Escena.OLA -> TEXTO_PREPARANDO_OLA
    Escena.MONIGOTE -> TEXTO_PREPARANDO_MONIGOTE
    Escena.PRIMERA_PERSONA -> TEXTO_PREPARANDO
}

fun textoDeCalma(escena: Escena, porcentaje: Int, conocida: Boolean): String {
    if (conocida || porcentaje < 0 || porcentaje >= EstadoDeCaptura.COMPLETA) return textoPreparando(escena)
    val ayuda = textoPreparando(escena).substringAfter('\n', "")
    val titulo = EstadoDeCaptura.texto(porcentaje)
    return if (ayuda.isEmpty()) titulo else titulo + "\n" + ayuda
}

class TextoDeCalmaEnCache {
    private var escena: Escena? = null
    private var porcentaje = Int.MIN_VALUE
    private var conocida = false
    private var texto = ""

    fun de(escena: Escena, porcentaje: Int, conocida: Boolean): String {
        if (escena != this.escena || porcentaje != this.porcentaje || conocida != this.conocida) {
            this.escena = escena
            this.porcentaje = porcentaje
            this.conocida = conocida
            texto = textoDeCalma(escena, porcentaje, conocida)
        }
        return texto
    }
}

fun mensaje(estado: Estado) = when (estado) {
    Estado.OYENDO -> ""
    Estado.NADA_SUENA -> "Pon algo que suene: una canción, un video o un audio."
    Estado.VOLUMEN_EN_CERO -> "Sube un poco el volumen."
    Estado.NO_ME_DEJAN -> "Suena algo, pero no puedo oírlo. Puede que esta app no me deje. Prueba con otra."
}

object ClavesDePista {
    const val PIANO = "pista_piano"
    const val OLA = "pista_ola"
    const val NAVE = "pista_nave"
    const val MONIGOTE = "pista_monigote"
}

class PistasDeModo(private val puente: PuenteConLaApp) {
    private val vistas = HashSet<String>()
    private var enCurso: String? = null
    private var segundosVista = 0f

    fun mostrar(clave: String?, segundos: Float = 0f, visible: Boolean = true): Boolean {
        if (clave == null) {
            enCurso = null
            segundosVista = 0f
            return false
        }
        if (clave != enCurso) {
            if (clave in vistas) return false
            if (puente.pistaVista(clave)) {
                vistas.add(clave)
                return false
            }
            enCurso = clave
            segundosVista = 0f
        }
        if (visible && clave !in vistas) {
            segundosVista += segundos
            if (segundosVista >= SEGUNDOS_PARA_MARCAR) {
                vistas.add(clave)
                puente.marcarPistaVista(clave)
            }
        }
        return true
    }

    companion object {
        const val SEGUNDOS_PARA_MARCAR = 1.5f
    }
}
