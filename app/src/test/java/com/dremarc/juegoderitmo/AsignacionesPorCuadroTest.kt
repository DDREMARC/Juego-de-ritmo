package com.dremarc.juegoderitmo

import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.sin
import org.junit.Assert.assertTrue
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
    private fun bytesPorIntento(medir: Int, cuadro: (Int) -> Unit): Long {
        val r = Runtime.getRuntime()
        var mejor = Long.MAX_VALUE
        var f = 0
        for (intento in 0 until 6) {
            val antes = r.totalMemory() - r.freeMemory()
            for (i in 0 until medir) cuadro(f++)
            val despues = r.totalMemory() - r.freeMemory()
            if (despues >= antes) mejor = minOf(mejor, despues - antes)
        }
        return mejor
    }

    @Test fun `la partida no asigna memoria por cuadro mientras suena y se toca`() {
        val espectro = FloatArray(DetectorDeGolpes.PUNTOS_DE_ESPECTRO) { 0.5f }
        val partida = Partida(MundoLateral()).also { it.conPortal = false }
        val golpes = BooleanArray(3)
        var f = 0
        val cuadro = { g: Int ->
            val golpe = g % 20 == 0
            golpes[0] = golpe
            golpes[1] = g % 30 == 0
            golpes[2] = g % 45 == 0
            partida.avanzar(1f / 60f, true, 0.5f, golpe, espectro, 20f, golpe, golpes, true, 0f)
            if (g % 40 == 0) partida.tocarNota(g / 40 % 4)
        }
        while (f < 3000) cuadro(f++)
        val bytes = bytesPorIntento(6000) { cuadro(f++) }
        assertTrue("bytes en 6000 cuadros = $bytes", bytes <= LIMITE)
    }

    @Test fun `el ciclo del mundo con oido no asigna memoria por cuadro`() {
        val ciclo = CicloDelMundo(OidoReutilizado(), { true }, { 7 })
        ciclo.jugando = true
        var hora = 0.0
        val cuadro = {
            hora += 16.67
            ciclo.avanzar(1f / 60f, hora)
        }
        repeat(3000) { cuadro() }
        val bytes = bytesPorIntento(6000) { cuadro() }
        assertTrue("bytes en 6000 cuadros = $bytes", bytes <= LIMITE)
    }

    private companion object {
        const val LIMITE = 2_000_000L
    }
}
