package com.dremarc.juegoderitmo

import java.lang.management.ManagementFactory
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.sin
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

private class OidoReutilizado : FuenteDeAudio {
    override val tasaDeMuestreoHz = 44100
    private val bloque = IntArray(1024)
    private var muestra = 0

    override fun abrir() = true

    override fun leer(): IntArray {
        for (i in bloque.indices) {
            val t = (muestra + i) / 44100.0
            bloque[i] = (100 * sin(2 * PI * 60 * t) * exp(-((muestra + i) % 22050 / 44100.0) / 0.05)).roundToInt()
        }
        muestra += bloque.size
        return bloque
    }

    override fun cerrar() {}
}

class AsignacionesPorCuadroTest {
    private val medidor = ManagementFactory.getThreadMXBean() as? com.sun.management.ThreadMXBean

    private fun bytesPorCuadro(calentar: Int, medir: Int, cuadro: (Int) -> Unit): Long {
        val m = medidor!!
        assumeTrue(m.isThreadAllocatedMemorySupported)
        m.isThreadAllocatedMemoryEnabled = true
        val id = Thread.currentThread().id
        for (i in 0 until calentar) cuadro(i)
        val antes = m.getThreadAllocatedBytes(id)
        for (i in 0 until medir) cuadro(calentar + i)
        return (m.getThreadAllocatedBytes(id) - antes) / medir
    }

    @Test fun `la partida no asigna memoria por cuadro mientras suena y se toca`() {
        assumeTrue(medidor != null)
        val espectro = FloatArray(DetectorDeGolpes.PUNTOS_DE_ESPECTRO) { 0.5f }
        val partida = Partida(MundoLateral()).also { it.conPortal = false }
        val golpes = BooleanArray(3)
        val bytes = bytesPorCuadro(3000, 6000) { f ->
            val golpe = f % 20 == 0
            golpes[0] = golpe
            golpes[1] = f % 30 == 0
            golpes[2] = f % 45 == 0
            partida.avanzar(1f / 60f, true, 0.5f, golpe, espectro, 20f, golpe, golpes, true, 0f)
            if (f % 40 == 0) partida.tocarNota(f / 40 % 4)
        }
        assertTrue("bytes por cuadro = $bytes", bytes <= 64)
    }

    @Test fun `el ciclo del mundo con oido no asigna memoria por cuadro`() {
        assumeTrue(medidor != null)
        val ciclo = CicloDelMundo(OidoReutilizado(), { true }, { 7 })
        ciclo.jugando = true
        var hora = 0.0
        val bytes = bytesPorCuadro(3000, 6000) {
            hora += 16.67
            ciclo.avanzar(1f / 60f, hora)
        }
        assertTrue("bytes por cuadro = $bytes", bytes <= 128)
    }
}
