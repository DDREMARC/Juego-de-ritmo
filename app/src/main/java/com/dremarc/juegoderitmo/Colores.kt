package com.dremarc.juegoderitmo

import androidx.compose.ui.graphics.Color

val Verde = Color(0xFF3DFFA2)
val Cian = Color(0xFF3DD9FF)
val Fondo = Color.Black

fun mensaje(estado: Estado) = when (estado) {
    Estado.OYENDO -> ""
    Estado.NADA_SUENA -> "Pon algo que suene: una canción, un video o un audio."
    Estado.VOLUMEN_EN_CERO -> "Sube un poco el volumen."
    Estado.NO_ME_DEJAN -> "Suena algo, pero no puedo oírlo. Puede que esta app no me deje. Prueba con otra."
}
