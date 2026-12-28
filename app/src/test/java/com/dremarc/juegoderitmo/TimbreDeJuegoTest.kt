package com.dremarc.juegoderitmo

import com.dremarc.juegoderitmo.TimbreDeJuego.Accion
import com.dremarc.juegoderitmo.TimbreDeJuego.NORMAL
import com.dremarc.juegoderitmo.TimbreDeJuego.SILENCIO
import com.dremarc.juegoderitmo.TimbreDeJuego.SIN_MODO
import com.dremarc.juegoderitmo.TimbreDeJuego.VIBRAR
import org.junit.Assert.assertEquals
import org.junit.Test

class TimbreDeJuegoTest {
    @Test
    fun alFrenteConInterruptorYTimbreNormalPone() {
        assertEquals(Accion.PONER, TimbreDeJuego.decidir(true, true, SIN_MODO, SIN_MODO, NORMAL))
    }

    @Test
    fun interruptorApagadoNoHaceNada() {
        assertEquals(Accion.NADA, TimbreDeJuego.decidir(false, true, SIN_MODO, SIN_MODO, NORMAL))
    }

    @Test
    fun fueraDePrimerPlanoSinPendienteNoHaceNada() {
        assertEquals(Accion.NADA, TimbreDeJuego.decidir(true, false, SIN_MODO, SIN_MODO, NORMAL))
    }

    @Test
    fun siYaEstabaEnVibrarOSilencioNoSeToca() {
        assertEquals(Accion.NADA, TimbreDeJuego.decidir(true, true, SIN_MODO, SIN_MODO, VIBRAR))
        assertEquals(Accion.NADA, TimbreDeJuego.decidir(true, true, SIN_MODO, SIN_MODO, SILENCIO))
    }

    @Test
    fun yaPuestoYAlFrenteNoRepite() {
        assertEquals(Accion.NADA, TimbreDeJuego.decidir(true, true, NORMAL, VIBRAR, VIBRAR))
    }

    @Test
    fun alSalirDelJuegoRestaura() {
        assertEquals(Accion.RESTAURAR, TimbreDeJuego.decidir(true, false, NORMAL, VIBRAR, VIBRAR))
    }

    @Test
    fun alApagarElInterruptorRestaura() {
        assertEquals(Accion.RESTAURAR, TimbreDeJuego.decidir(false, true, NORMAL, VIBRAR, VIBRAR))
    }

    @Test
    fun siElUsuarioCambioElModoNoRestauraYOlvida() {
        assertEquals(Accion.SOLTAR, TimbreDeJuego.decidir(true, false, NORMAL, VIBRAR, NORMAL))
        assertEquals(Accion.SOLTAR, TimbreDeJuego.decidir(true, false, NORMAL, VIBRAR, SILENCIO))
        assertEquals(Accion.SOLTAR, TimbreDeJuego.decidir(false, true, NORMAL, VIBRAR, NORMAL))
    }

    @Test
    fun siElUsuarioCambioElModoConElJuegoAlFrenteOlvida() {
        assertEquals(Accion.SOLTAR, TimbreDeJuego.decidir(true, true, NORMAL, VIBRAR, NORMAL))
    }

    @Test
    fun trasUnaMuerteDeLaAppRestauraAlArrancarConInterruptorApagado() {
        assertEquals(Accion.RESTAURAR, TimbreDeJuego.decidir(false, true, NORMAL, VIBRAR, VIBRAR))
    }

    @Test
    fun trasUnaMuerteDeLaAppConInterruptorEncendidoSeMantiene() {
        assertEquals(Accion.NADA, TimbreDeJuego.decidir(true, true, NORMAL, VIBRAR, VIBRAR))
    }

    @Test
    fun trasUnaMuerteDeLaAppYCambioDelUsuarioNoRestaura() {
        assertEquals(Accion.SOLTAR, TimbreDeJuego.decidir(false, true, NORMAL, VIBRAR, NORMAL))
    }

    @Test
    fun soloHayPendienteSiHayAmbosModos() {
        assertEquals(Accion.NADA, TimbreDeJuego.decidir(false, false, NORMAL, SIN_MODO, VIBRAR))
        assertEquals(Accion.NADA, TimbreDeJuego.decidir(false, false, SIN_MODO, VIBRAR, VIBRAR))
    }
}
