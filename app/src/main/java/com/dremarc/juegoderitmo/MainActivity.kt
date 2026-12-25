package com.dremarc.juegoderitmo

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

private enum class Paso { PEDIR_PERMISO, IR_A_AJUSTES, JUGAR, SIN_OIDO }

class MainActivity : ComponentActivity() {

    private val oido = OidoSimple()
    private var paso by mutableStateOf(Paso.PEDIR_PERMISO)

    private val pedirPermiso =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { aceptado ->
            if (aceptado) empezarAOir() else paso = Paso.IR_A_AJUSTES
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        // Ojo: nunca pedimos el «foco de audio». Si lo hiciéramos, la canción se detendría.
        val audio = getSystemService(AudioManager::class.java)!!

        setContent {
            when (paso) {
                Paso.JUGAR -> PantallaCirculo(oido, audio)
                Paso.PEDIR_PERMISO -> Aviso(
                    "Para seguir la música necesito permiso de audio.\n\n" +
                        "Android lo llama micrófono, pero el juego solo oye lo que suena dentro del teléfono. " +
                        "No graba ni guarda nada.",
                    "Dar permiso",
                ) { pedirPermiso.launch(Manifest.permission.RECORD_AUDIO) }
                Paso.IR_A_AJUSTES -> Aviso(
                    "Sin ese permiso no puedo oír la música. Actívalo en Ajustes > Permisos > Micrófono.",
                    "Abrir ajustes",
                ) { abrirAjustes() }
                Paso.SIN_OIDO -> Aviso(
                    "Tu teléfono no me dejó escuchar su sonido interno.",
                    "Probar otra vez",
                ) { empezarAOir() }
            }
        }
    }

    // Al volver a la app se abre el oído; al salir se cierra. Así nunca escucha a escondidas.
    override fun onStart() {
        super.onStart()
        val tengoPermiso =
            checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        if (tengoPermiso) empezarAOir()
    }

    override fun onStop() {
        oido.cerrar()
        super.onStop()
    }

    private fun empezarAOir() {
        paso = if (oido.abrir()) Paso.JUGAR else Paso.SIN_OIDO
    }

    private fun abrirAjustes() {
        startActivity(
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null)),
        )
    }
}

@Composable
private fun Aviso(texto: String, boton: String, alTocar: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().background(Fondo).padding(32.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(texto, color = Color.White, textAlign = TextAlign.Center)
        Button(onClick = alTocar) { Text(boton) }
    }
}
