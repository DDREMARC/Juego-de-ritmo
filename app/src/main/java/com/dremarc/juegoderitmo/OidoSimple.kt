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
    private var contadorLeido = 0L
    private var edadLeida = 0f
    private var hilo: Thread? = null

    @Volatile private var escuchando = false

    override var tasaDeMuestreoHz = 44100
        private set

    override val capturas: Long
        get() = synchronized(this) { contadorLeido }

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
            contadorLeido = 0L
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
        var privado = ByteArray(0)
        var periodoMs = PERIODO_INICIAL_MS
        var ultimoCambioNs = 0L
        while (escuchando) {
            var cambio = false
            val actual = synchronized(this) { visualizer }
            if (actual != null) {
                if (privado.size != bytes.size) privado = ByteArray(bytes.size)
                val resultado = try {
                    actual.getWaveForm(privado)
                } catch (e: RuntimeException) {
                    Visualizer.ERROR
                }
                if (resultado == Visualizer.SUCCESS) cambio = publicar(privado)
            }
            var pausa = PAUSA_ENTRE_LECTURAS_MS
            if (cambio) {
                val ahora = System.nanoTime()
                if (ultimoCambioNs != 0L) {
                    val medido = (ahora - ultimoCambioNs) / 1_000_000f
                    if (medido >= PERIODO_MINIMO_MS && medido <= PERIODO_MAXIMO_MS) periodoMs += 0.2f * (medido - periodoMs)
                }
                ultimoCambioNs = ahora
                pausa = maxOf(PAUSA_ENTRE_LECTURAS_MS, (periodoMs * FRACCION_DE_ESPERA).toLong())
            }
            try {
                Thread.sleep(pausa)
            } catch (e: InterruptedException) {
                return
            }
        }
    }

    private fun publicar(privado: ByteArray): Boolean {
        val ahora = System.nanoTime()
        synchronized(this) {
            if (visualizer == null || privado.size != anteriores.size) return false
            if (privado.contentEquals(anteriores)) return false
            System.arraycopy(privado, 0, anteriores, 0, privado.size)
            for (i in privado.indices) captura[i] = (privado[i].toInt() and 0xFF) - 128
            capturaNs = ahora
            contador++
            return true
        }
    }

    @Synchronized
    override fun leer(): IntArray? {
        if (visualizer == null || contador == 0L) return null
        System.arraycopy(captura, 0, lectura, 0, captura.size)
        contadorLeido = contador
        edadLeida = (System.nanoTime() - capturaNs) / 1_000_000f
        return lectura
    }

    @Synchronized
    override fun edadDelAudioMs(): Float = edadLeida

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
            contadorLeido = 0L
            edadLeida = 0f
        }
    }

    private companion object {
        const val PAUSA_ENTRE_LECTURAS_MS = 5L
        const val PERIODO_INICIAL_MS = 20f
        const val PERIODO_MINIMO_MS = 6f
        const val PERIODO_MAXIMO_MS = 40f
        const val FRACCION_DE_ESPERA = 0.5f
    }
}
