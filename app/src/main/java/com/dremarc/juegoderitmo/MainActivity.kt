package com.dremarc.juegoderitmo

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.unit.sp

private enum class Paso { PEDIR_PERMISO, IR_A_AJUSTES, LISTO, SIN_OIDO }

class MainActivity : ComponentActivity() {

    private var paso by mutableStateOf(Paso.PEDIR_PERMISO)
    private val actualizador by lazy { Actualizador(this) }
    private var enSegundoPlano by mutableStateOf(false)

    private val pedirPermiso =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { aceptado ->
            paso = if (aceptado) Paso.LISTO else Paso.IR_A_AJUSTES
        }

    private val volverDelJuego =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { resultado ->
            paso = when (resultado.resultCode) {
                MundoActivity.SIN_OIDO -> Paso.SIN_OIDO
                MundoActivity.SIN_PERMISO -> Paso.IR_A_AJUSTES
                else -> Paso.LISTO
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        savedInstanceState?.getInt(CLAVE_PASO)?.let { paso = Paso.entries[it] }

        setContent {
            when (paso) {
                Paso.LISTO -> PantallaInicio(actualizador, enSegundoPlano) { jugar() }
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
                ) { jugar() }
            }
        }
    }

    override fun onStop() {
        enSegundoPlano = true
        super.onStop()
    }

    override fun onSaveInstanceState(salida: Bundle) {
        super.onSaveInstanceState(salida)
        salida.putInt(CLAVE_PASO, paso.ordinal)
    }

    override fun onStart() {
        super.onStart()
        enSegundoPlano = false
        val tengoPermiso =
            checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        if (tengoPermiso && (paso == Paso.PEDIR_PERMISO || paso == Paso.IR_A_AJUSTES)) paso = Paso.LISTO
    }

    private fun jugar() {
        volverDelJuego.launch(Intent(this, MundoActivity::class.java))
    }

    private companion object {
        const val CLAVE_PASO = "paso"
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
        modifier = Modifier.fillMaxSize().background(Fondo).safeDrawingPadding().verticalScroll(rememberScrollState()).padding(horizontal = 48.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(texto, color = Color.White, fontSize = 16.sp, textAlign = TextAlign.Center)
        Button(onClick = alTocar) { Text(boton, fontSize = 16.sp) }
    }
}
