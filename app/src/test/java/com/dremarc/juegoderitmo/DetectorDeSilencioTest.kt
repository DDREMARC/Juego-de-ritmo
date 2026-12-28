package com.dremarc.juegoderitmo

import org.junit.Assert.assertEquals
import org.junit.Test

class DetectorDeSilencioTest {
    private val ceros = IntArray(1024)

    /** Repite la misma situación por varios segundos y devuelve lo último que dijo el detector. */
    private fun durante(
        segundos: Float, detector: DetectorDeSilencio, hayMusica: Boolean, volumen: Int = 7,
        muestras: (Int) -> IntArray?,
    ): Estado {
        var estado = Estado.OYENDO
        repeat((segundos * 60).toInt()) { i ->
            estado = detector.revisar(muestras(i), 1f / 60f, hayMusica, volumen)
        }
        return estado
    }

    @Test fun `musica muy suave cuenta como sonido`() {
        val suave = durante(5f, DetectorDeSilencio(), true) { i -> IntArray(1024) { if ((it + i) % 2 == 0) 1 else 0 } }
        assertEquals(Estado.OYENDO, suave)
    }

    @Test fun `espera antes de quejarse`() {
        assertEquals(Estado.OYENDO, durante(1f, DetectorDeSilencio(), true) { ceros })
    }

    @Test fun `sin musica pide poner algo`() {
        assertEquals(Estado.NADA_SUENA, durante(3f, DetectorDeSilencio(), false) { ceros })
    }

    @Test fun `con musica y puros ceros avisa que no lo dejan`() {
        assertEquals(Estado.NO_ME_DEJAN, durante(3f, DetectorDeSilencio(), true) { ceros })
        assertEquals(Estado.NO_ME_DEJAN, durante(3f, DetectorDeSilencio(), true) { null })
    }

    @Test fun `volumen en cero tiene su propio aviso`() {
        assertEquals(Estado.VOLUMEN_EN_CERO, durante(3f, DetectorDeSilencio(), true, volumen = 0) { ceros })
    }

    @Test fun `un pedazo repetido no es sonido nuevo`() {
        val pegado = IntArray(1024) { it % 50 }
        assertEquals(Estado.NADA_SUENA, durante(3f, DetectorDeSilencio(), false) { pegado })
    }

    @Test fun `se recupera apenas vuelve el sonido`() {
        val detector = DetectorDeSilencio()
        durante(3f, detector, true) { ceros }
        assertEquals(Estado.OYENDO, detector.revisar(IntArray(1024) { 9 }, 1f / 60f, true, 7))
    }

    @Test fun `al volver de una pausa no avisa de inmediato`() {
        val d = DetectorDeSilencio()
        assertEquals(Estado.NADA_SUENA, durante(10f, d, false) { ceros })
        assertEquals(Estado.OYENDO, durante(1f, d, true) { ceros })
        assertEquals(Estado.NO_ME_DEJAN, durante(3f, d, true) { ceros })
    }

    @Test fun `el sonido nuevo tras la pausa mantiene el aviso apagado`() {
        val d = DetectorDeSilencio()
        durante(10f, d, false) { ceros }
        assertEquals(Estado.OYENDO, durante(5f, d, true) { i -> IntArray(1024) { (it + i) % 7 } })
    }
}
