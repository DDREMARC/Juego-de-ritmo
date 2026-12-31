package com.dremarc.juegoderitmo

object EstadoDeCaptura {
    const val COMPLETA = 100

    fun completa(porcentaje: Int): Boolean = porcentaje >= COMPLETA

    fun texto(porcentaje: Int): String = when {
        porcentaje < 0 -> ""
        porcentaje >= COMPLETA -> "M\u00fasica ya capturada - 100%"
        else -> "Aprendiendo una canci\u00f3n $porcentaje%"
    }

    fun textoDeLaBarra(porcentaje: Int): String = when {
        porcentaje < 0 -> ""
        porcentaje >= COMPLETA -> "Capturada \u00b7 100 %"
        else -> "Aprendiendo \u00b7 $porcentaje %"
    }
}
