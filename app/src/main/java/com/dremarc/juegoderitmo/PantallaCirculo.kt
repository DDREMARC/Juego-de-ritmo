package com.dremarc.juegoderitmo

import android.media.AudioManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

val Verde = Color(0xFF3DFFA2)
val Fondo = Color(0xFF050A08)

@Composable
fun PantallaCirculo(oido: FuenteDeAudio, audio: AudioManager) {
    var latido by remember { mutableFloatStateOf(0f) }
    var estado by remember { mutableStateOf(Estado.OYENDO) }
    var datos by remember { mutableStateOf("") }

    // Este bucle da una vuelta por cada cuadro que dibuja la pantalla.
    LaunchedEffect(oido) {
        val motor = Latido()
        val silencio = DetectorDeSilencio()
        val golpes = DetectorDeGolpes(oido.tasaDeMuestreoHz)
        var totalGolpes = 0
        var antes = withFrameNanos { it }
        var cuadros = 0
        var reloj = 0f
        while (true) {
            val ahora = withFrameNanos { it }
            // Si la app estuvo tapada, no cuenta todo ese tiempo como un solo cuadro.
            val segundos = ((ahora - antes) / 1_000_000_000f).coerceIn(0f, 0.1f)
            antes = ahora

            val muestras = oido.leer()
            val fuerza = if (muestras == null) 0f else calcularFuerza(muestras)
            // Hora en milisegundos, para medir cuánto pasa entre un golpe y otro.
            if (muestras != null && golpes.procesar(muestras, ahora / 1_000_000.0)) totalGolpes++
            motor.avanzar(fuerza, segundos)
            latido = motor.valor

            val hayMusica = audio.isMusicActive
            estado = silencio.revisar(
                muestras, segundos, hayMusica, audio.getStreamVolume(AudioManager.STREAM_MUSIC),
            )

            // Los números de abajo cambian dos veces por segundo, para poder leerlos.
            cuadros++
            reloj += segundos
            if (reloj >= 0.5f) {
                val porSegundo = (cuadros / reloj).toInt()
                val suena = if (hayMusica) "sí" else "no"
                datos = "fuerza ${fuerza.toInt()}  ·  golpes $totalGolpes  ·  suena algo: $suena  ·  $porSegundo cuadros/s"
                cuadros = 0
                reloj = 0f
            }
        }
    }

    Box(Modifier.fillMaxSize().background(Fondo)) {
        Canvas(Modifier.fillMaxSize()) {
            // «latido» se lee aquí adentro: así solo se redibuja, no se rehace la pantalla.
            val radio = size.minDimension * (0.12f + 0.28f * latido)
            // El brillo: una línea gruesa casi transparente y otra fina encima.
            drawCircle(Verde.copy(alpha = 0.10f + 0.15f * latido), radio, style = Stroke(22.dp.toPx()))
            drawCircle(Verde, radio, style = Stroke(3.dp.toPx()))
        }
        Text(
            text = mensaje(estado),
            color = Color.White,
            fontSize = 18.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.align(Alignment.TopCenter).padding(top = 96.dp, start = 32.dp, end = 32.dp),
        )
        Text(
            text = datos,
            color = Verde.copy(alpha = 0.7f),
            fontSize = 12.sp,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 56.dp),
        )
    }
}

private fun mensaje(estado: Estado) = when (estado) {
    Estado.OYENDO -> ""
    Estado.NADA_SUENA -> "Pon algo que suene: una canción, un video o un audio."
    Estado.VOLUMEN_EN_CERO -> "Sube un poco el volumen."
    Estado.NO_ME_DEJAN -> "Suena algo, pero no puedo oírlo. Puede que esta app no me deje. Prueba con otra."
}
