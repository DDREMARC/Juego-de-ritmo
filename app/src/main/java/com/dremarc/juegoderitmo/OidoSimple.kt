package com.dremarc.juegoderitmo

import android.media.audiofx.Visualizer
import android.os.Process

class OidoSimple : FuenteDeAudio {

    private var visualizer: Visualizer? = null
    private var bytes = ByteArray(0)
    private var anteriores = ByteArray(0)
    private var captura = IntArray(0)
    private var lectura = IntArray(0)
    private var capturaNs = 0L
    private var contador = 0L
    private var hilo: Thread? = null

    @Volatile private var escuchando = false

    override var tasaDeMuestreoHz = 44100
        private set

    override val capturas: Long
        get() = synchronized(this) { contador }

    @Synchronized
    override fun abrir(): Boolean {
        if (visualizer != null) return true
        try {
            val nuevo = Visualizer(0)
            visualizer = nuevo
            nuevo.enabled = false
            nuevo.captureSize = Visualizer.getCaptureSizeRange()[1]
            nuevo.scalingMode = Visualizer.SCALING_MODE_AS_PLAYED
            bytes = ByteArray(nuevo.captureSize)
            anteriores = ByteArray(bytes.size)
            captura = IntArray(bytes.size)
            lectura = IntArray(bytes.size)
            contador = 0L
            val tasa = nuevo.samplingRate / 1000
            if (tasa > 0) tasaDeMuestreoHz = tasa
            nuevo.enabled = true
            if (nuevo.enabled) {
                arrancarElHilo()
                return true
            }
        } catch (e: RuntimeException) {
        }
        cerrar()
        return false
    }

    private fun arrancarElHilo() {
        if (hilo != null) return
        escuchando = true
        val nuevo = Thread({ sondear() }, "oido")
        hilo = nuevo
        nuevo.start()
    }

    private fun sondear() {
        Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_AUDIO)
        while (escuchando) {
            synchronized(this) {
                val actual = visualizer
                if (actual != null) {
                    val resultado = try {
                        actual.getWaveForm(bytes)
                    } catch (e: IllegalStateException) {
                        Visualizer.ERROR
                    }
                    if (resultado == Visualizer.SUCCESS) {
                        val ahora = System.nanoTime()
                        if (!bytes.contentEquals(anteriores)) {
                            System.arraycopy(bytes, 0, anteriores, 0, bytes.size)
                            for (i in bytes.indices) captura[i] = (bytes[i].toInt() and 0xFF) - 128
                            capturaNs = ahora
                            contador++
                        }
                    }
                }
            }
            try {
                Thread.sleep(PAUSA_ENTRE_LECTURAS_MS)
            } catch (e: InterruptedException) {
                return
            }
        }
    }

    @Synchronized
    override fun leer(): IntArray? {
        if (visualizer == null || contador == 0L) return null
        System.arraycopy(captura, 0, lectura, 0, captura.size)
        return lectura
    }

    @Synchronized
    override fun edadDelAudioMs(): Float =
        if (contador == 0L) 0f else (System.nanoTime() - capturaNs) / 1_000_000f

    override fun cerrar() {
        escuchando = false
        val viejo = synchronized(this) {
            val h = hilo
            hilo = null
            h
        }
        viejo?.interrupt()
        synchronized(this) {
            visualizer?.release()
            visualizer = null
            contador = 0L
        }
    }

    private companion object {
        const val PAUSA_ENTRE_LECTURAS_MS = 4L
    }
}
