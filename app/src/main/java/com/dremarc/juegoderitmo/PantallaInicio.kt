package com.dremarc.juegoderitmo

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch

@Composable
fun PantallaInicio(actualizador: Actualizador, enSegundoPlano: Boolean, alJugar: () -> Unit) {
    var estado by remember { mutableStateOf<EstadoDeActualizacion>(EstadoDeActualizacion.Nada) }
    var aviso by remember { mutableStateOf("") }
    val alcance = rememberCoroutineScope()
    val versionActual = remember { actualizador.versionActual() }
    var trabajo by remember { mutableStateOf<Job?>(null) }
    var yaBusco by remember { mutableStateOf(false) }

    fun buscar(enSilencio: Boolean) {
        if (estado is EstadoDeActualizacion.Buscando || estado is EstadoDeActualizacion.Descargando) return
        estado = EstadoDeActualizacion.Buscando
        aviso = ""
        trabajo = alcance.launch {
            estado = try {
                val nuevo = actualizador.buscar()
                if (nuevo == null) EstadoDeActualizacion.AlDia else EstadoDeActualizacion.Disponible(nuevo)
            } catch (e: ErrorDeActualizacion) {
                if (enSilencio) EstadoDeActualizacion.Nada else EstadoDeActualizacion.Fallo(e.mensajeParaElUsuario)
            }
        }
    }

    fun descargar(lanzamiento: Lanzamiento) {
        estado = EstadoDeActualizacion.Descargando(0)
        aviso = ""
        val anterior = trabajo
        trabajo = alcance.launch {
            anterior?.cancelAndJoin()
            estado = try {
                val archivo = actualizador.descargar(lanzamiento) { estado = EstadoDeActualizacion.Descargando(it) }
                EstadoDeActualizacion.ListoParaInstalar(archivo)
            } catch (e: ErrorDeActualizacion) {
                EstadoDeActualizacion.Fallo(e.mensajeParaElUsuario)
            }
        }
    }

    fun instalar(archivo: java.io.File) {
        if (actualizador.puedeInstalar()) {
            actualizador.abrirInstalador(archivo)
        } else {
            aviso = "Activa «instalar apps desconocidas» para esta app y toca Instalar otra vez."
            actualizador.abrirPermisoDeInstalar()
        }
    }

    LaunchedEffect(enSegundoPlano) {
        if (enSegundoPlano) {
            trabajo?.cancel()
            trabajo = null
            if (estado is EstadoDeActualizacion.Buscando || estado is EstadoDeActualizacion.Descargando) {
                estado = EstadoDeActualizacion.Nada
            }
        } else if (!yaBusco) {
            yaBusco = true
            buscar(enSilencio = true)
        }
    }

    val actual = estado
    val texto = when (actual) {
        EstadoDeActualizacion.Nada -> ""
        EstadoDeActualizacion.Buscando -> "Buscando actualización…"
        EstadoDeActualizacion.AlDia -> "Ya tienes la última versión."
        is EstadoDeActualizacion.Disponible -> "Hay una versión nueva: ${actual.lanzamiento.version}"
        is EstadoDeActualizacion.Descargando -> "Descargando… ${actual.porcentaje} %"
        is EstadoDeActualizacion.ListoParaInstalar -> "Descargada y comprobada. Lista para instalar."
        is EstadoDeActualizacion.Fallo -> actual.mensaje
    }
    val ocupado = estado is EstadoDeActualizacion.Buscando || estado is EstadoDeActualizacion.Descargando

    Row(
        modifier = Modifier.fillMaxSize().background(Fondo).safeDrawingPadding().padding(horizontal = 32.dp, vertical = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(32.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("Juego de ritmo", color = Color.White, fontSize = 32.sp, textAlign = TextAlign.Center)
            Text("Versión $versionActual", color = Verde.copy(alpha = 0.7f), fontSize = 14.sp)
            if (texto.isNotEmpty()) Text(texto, color = Color.White, fontSize = 16.sp, textAlign = TextAlign.Center)
            if (aviso.isNotEmpty()) Text(aviso, color = Color.White, fontSize = 16.sp, textAlign = TextAlign.Center)
        }
        Column(
            modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Button(onClick = alJugar) { Text("Jugar", fontSize = 18.sp) }
            OutlinedButton(onClick = { buscar(enSilencio = false) }, enabled = !ocupado) {
                Text("Buscar actualización", fontSize = 16.sp)
            }
            if (actual is EstadoDeActualizacion.Disponible) {
                Button(onClick = { descargar(actual.lanzamiento) }) { Text("Descargar", fontSize = 16.sp) }
            }
            if (actual is EstadoDeActualizacion.ListoParaInstalar) {
                Button(onClick = { instalar(actual.archivo) }) { Text("Instalar", fontSize = 16.sp) }
            }
        }
    }
}
