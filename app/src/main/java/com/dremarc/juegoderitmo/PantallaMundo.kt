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
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

val Verde = Color(0xFF3DFFA2)
val Cian = Color(0xFF3DD9FF)
val Fondo = Color.Black

@Composable
fun PantallaMundo(oido: FuenteDeAudio, audio: AudioManager) {
    var cuadro by remember { mutableLongStateOf(0L) }
    var estado by remember { mutableStateOf(Estado.OYENDO) }
    var datos by remember { mutableStateOf("") }
    val mundo = remember { MundoLateral() }
    val cosenos = remember { FloatArray(mundo.puntosDelPoligono) { cos(-PI / 2 + 2 * PI * it / mundo.puntosDelPoligono).toFloat() } }
    val senos = remember { FloatArray(mundo.puntosDelPoligono) { sin(-PI / 2 + 2 * PI * it / mundo.puntosDelPoligono).toFloat() } }

    LaunchedEffect(oido) {
        val silencio = DetectorDeSilencio()
        val golpes = DetectorDeGolpes(oido.tasaDeMuestreoHz)
        var totalGolpes = 0
        var antes = withFrameNanos { it }
        var cuadros = 0
        var reloj = 0f
        while (true) {
            val ahora = withFrameNanos { it }
            val segundos = ((ahora - antes) / 1_000_000_000f).coerceIn(0f, 0.1f)
            antes = ahora

            val muestras = oido.leer()
            val fuerza = if (muestras == null) 0f else calcularFuerza(muestras)
            val golpe = muestras != null && golpes.procesar(muestras, ahora / 1_000_000.0)
            if (golpe) totalGolpes++

            val hayMusica = audio.isMusicActive
            estado = silencio.revisar(
                muestras, segundos, hayMusica, audio.getStreamVolume(AudioManager.STREAM_MUSIC),
            )

            mundo.avanzar(
                segundos = segundos,
                activo = estado == Estado.OYENDO && hayMusica && muestras != null,
                fuerza = fuerza,
                graves = golpes.niveles[0],
                agudos = golpes.niveles[golpes.niveles.size - 1],
                espectro = golpes.espectro,
                golpe = golpe,
            )
            cuadro++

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
            if (cuadro < 0) return@Canvas
            val ancho = size.width
            val alto = size.height
            val fino = 1.5.dp.toPx()
            val grueso = 8.dp.toPx()
            val punto = 2.5.dp.toPx()

            val fase = mundo.desplazamiento % SEPARACION_DE_REJILLA
            for (k in 0..(1f / SEPARACION_DE_REJILLA).toInt() + 1) {
                val x = (k * SEPARACION_DE_REJILLA - fase) * ancho
                drawLine(Verde.copy(alpha = 0.07f), Offset(x, 0f), Offset(x, alto), 1.dp.toPx())
            }
            for (k in 1..3) {
                val y = alto * k / 4f
                drawLine(Verde.copy(alpha = 0.07f), Offset(0f, y), Offset(ancho, y), 1.dp.toPx())
            }

            dibujarHilo(mundo.inferior, Verde, ancho, alto, fino, grueso, punto)
            dibujarHilo(mundo.superior, Cian, ancho, alto, fino, grueso, punto)

            val centroX = ancho * 0.22f
            val centroY = alto * 0.5f
            val tamano = minOf(ancho, alto) * 0.09f
            val n = mundo.puntosDelPoligono
            for (i in 0 until n) {
                val j = (i + 1) % n
                val ri = mundo.radio(i) * tamano
                val rj = mundo.radio(j) * tamano
                val xi = centroX + cosenos[i] * ri
                val yi = centroY + senos[i] * ri
                val xj = centroX + cosenos[j] * rj
                val yj = centroY + senos[j] * rj
                drawLine(Verde.copy(alpha = 0.12f + 0.2f * mundo.pulso), Offset(xi, yi), Offset(xj, yj), grueso)
                drawLine(Verde, Offset(xi, yi), Offset(xj, yj), fino)
                drawLine(Verde.copy(alpha = 0.25f), Offset(centroX, centroY), Offset(xi, yi), 1.dp.toPx())
                drawCircle(Color.White, punto, Offset(xi, yi))
            }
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

private const val SEPARACION_DE_REJILLA = 0.1f

private fun DrawScope.dibujarHilo(
    hilo: Hilo,
    color: Color,
    ancho: Float,
    alto: Float,
    fino: Float,
    grueso: Float,
    punto: Float,
) {
    for (i in 0 until hilo.cantidad - 1) {
        val a = Offset(hilo.x(i) * ancho, (1f - hilo.y(i)) * alto)
        val b = Offset(hilo.x(i + 1) * ancho, (1f - hilo.y(i + 1)) * alto)
        drawLine(color.copy(alpha = 0.12f), a, b, grueso)
        drawLine(color, a, b, fino)
        drawCircle(color, punto, a)
    }
}

private fun mensaje(estado: Estado) = when (estado) {
    Estado.OYENDO -> ""
    Estado.NADA_SUENA -> "Pon algo que suene: una canción, un video o un audio."
    Estado.VOLUMEN_EN_CERO -> "Sube un poco el volumen."
    Estado.NO_ME_DEJAN -> "Suena algo, pero no puedo oírlo. Puede que esta app no me deje. Prueba con otra."
}
