package com.dremarc.juegoderitmo

import android.Manifest
import android.content.pm.PackageManager
import android.media.AudioManager
import android.os.Bundle
import android.view.WindowManager
import com.badlogic.gdx.backends.android.AndroidApplication
import com.badlogic.gdx.backends.android.AndroidApplicationConfiguration

class MundoActivity : AndroidApplication() {

    private val oido = OidoSimple()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val audio = getSystemService(AudioManager::class.java)!!
        val config = AndroidApplicationConfiguration().apply {
            disableAudio = true
            useAccelerometer = false
            useCompass = false
            useGyroscope = false
            useWakelock = false
        }
        initialize(
            JuegoGdx(
                oido,
                { audio.isMusicActive },
                { audio.getStreamVolume(AudioManager.STREAM_MUSIC) },
            ),
            config,
        )
    }

    override fun onResume() {
        val tengoPermiso =
            checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        val abierto = tengoPermiso && oido.abrir()
        super.onResume()
        if (!abierto) {
            setResult(if (tengoPermiso) SIN_OIDO else SIN_PERMISO)
            finish()
        }
    }

    override fun onPause() {
        super.onPause()
        oido.cerrar()
    }

    companion object {
        const val SIN_OIDO = RESULT_FIRST_USER
        const val SIN_PERMISO = RESULT_FIRST_USER + 1
    }
}
