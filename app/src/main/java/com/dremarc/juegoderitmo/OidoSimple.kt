package com.dremarc.juegoderitmo

import android.media.audiofx.Visualizer

/**
 * Escucha la mezcla final que sale del teléfono: una canción, un anuncio, un audio.
 * No abre el micrófono y no guarda nada: cada lectura pisa la anterior.
 */
class OidoSimple : FuenteDeAudio {

    private var visualizer: Visualizer? = null
    private var bytes = ByteArray(0)
    private var muestras = IntArray(0)

    // Visualizer da la tasa en milihercios (44100000 = 44100 Hz). Si falla, se asume 44100.
    override var tasaDeMuestreoHz = 44100
        private set

    @Synchronized
    override fun abrir(): Boolean {
        if (visualizer != null) return true
        try {
            // 0 = «todo lo que suena», no una canción en particular.
            val nuevo = Visualizer(0)
            visualizer = nuevo
            nuevo.enabled = false // los ajustes solo se pueden cambiar apagado
            nuevo.captureSize = Visualizer.getCaptureSizeRange()[1] // el pedazo más grande
            // Importante: el otro modo (NORMALIZED) aplana los golpes.
            nuevo.scalingMode = Visualizer.SCALING_MODE_AS_PLAYED
            bytes = ByteArray(nuevo.captureSize)
            muestras = IntArray(bytes.size)
            val tasa = nuevo.samplingRate / 1000
            if (tasa > 0) tasaDeMuestreoHz = tasa
            nuevo.enabled = true
            if (nuevo.enabled) return true
        } catch (e: RuntimeException) {
            // Algunos teléfonos no dejan crear este oído.
        }
        cerrar()
        return false
    }

    @Synchronized
    override fun leer(): IntArray? {
        val actual = visualizer ?: return null
        val resultado = try {
            actual.getWaveForm(bytes)
        } catch (e: IllegalStateException) {
            return null
        }
        if (resultado != Visualizer.SUCCESS) return null
        // Android manda números de 0 a 255 donde 128 es silencio.
        // «and 0xFF» quita el signo del byte; luego restamos 128.
        for (i in bytes.indices) muestras[i] = (bytes[i].toInt() and 0xFF) - 128
        return muestras
    }

    @Synchronized
    override fun cerrar() {
        visualizer?.release()
        visualizer = null
    }
}
