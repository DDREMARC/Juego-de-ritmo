package com.dremarc.juegoderitmo

const val TEXTO_PREPARANDO = "Preparando el ritmo\nArrastra el dedo para moverte"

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

    fun mostrar(clave: String?): Boolean {
        if (clave == null) {
            enCurso = null
            return false
        }
        if (clave == enCurso) return true
        if (clave in vistas) return false
        if (puente.pistaVista(clave)) {
            vistas.add(clave)
            return false
        }
        vistas.add(clave)
        puente.marcarPistaVista(clave)
        enCurso = clave
        return true
    }
}
