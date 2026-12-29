package com.dremarc.juegoderitmo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NivelDeTeclasTest {
    private fun listo(): NivelDeTeclas {
        val n = NivelDeTeclas()
        n.avanzar(NivelDeTeclas.ENFRIAMIENTO_INICIAL_SEGUNDOS + 0.1f)
        assertTrue(n.armar())
        return n
    }

    private fun tresTeclas(n: NivelDeTeclas, t: Double, saltoMs: Double = 20.0, hayNotas: Boolean = false): Boolean {
        n.registrarToque(0, t, hayNotas)
        n.registrarToque(1, t + saltoMs, hayNotas)
        return n.registrarToque(2, t + 2 * saltoMs, hayNotas)
    }

    @Test fun `empieza en tres teclas sin armar ni dividir`() {
        val n = NivelDeTeclas()
        assertEquals(NivelDeTeclas.Estado.TRES, n.estado)
        assertFalse(n.armado)
        assertEquals(0f, n.division, 0f)
        assertEquals(1f, n.multiplicador, 0f)
        assertEquals(NivelDeTeclas.Aviso.NINGUNO, n.aviso)
    }

    @Test fun `no se ofrece antes del enfriamiento inicial`() {
        val n = NivelDeTeclas()
        assertFalse(n.armar())
        n.avanzar(NivelDeTeclas.ENFRIAMIENTO_INICIAL_SEGUNDOS + 0.1f)
        assertTrue(n.puedeOfrecer())
        assertTrue(n.armar())
        assertEquals(NivelDeTeclas.Aviso.OFRECER, n.aviso)
    }

    @Test fun `tres teclas a la vez con el juego armado suben el volumen`() {
        val n = listo()
        assertTrue(tresTeclas(n, 1000.0))
        assertEquals(NivelDeTeclas.Estado.SUBIENDO, n.estado)
        assertEquals(NivelDeTeclas.Aviso.SUBIENDO, n.aviso)
        assertFalse(n.armado)
        assertEquals(1f, n.multiplicador, 0f)
    }

    @Test fun `sin armar las tres teclas no hacen nada`() {
        val n = NivelDeTeclas()
        n.avanzar(100f)
        assertFalse(n.armado)
        assertFalse(tresTeclas(n, 1000.0))
        assertEquals(NivelDeTeclas.Estado.TRES, n.estado)
    }

    @Test fun `la senal necesita las tres teclas dentro de 250 milisegundos`() {
        val n = listo()
        assertFalse(tresTeclas(n, 1000.0, 140.0))
        assertEquals(NivelDeTeclas.Estado.TRES, n.estado)
        assertTrue(tresTeclas(n, 5000.0, 100.0))
    }

    @Test fun `justo en el borde de 250 milisegundos cuenta y un poco mas no`() {
        val n = listo()
        n.registrarToque(0, 0.0, false)
        n.registrarToque(1, 75.0, false)
        assertTrue(n.registrarToque(2, NivelDeTeclas.GESTO_MS, false))
        val m = listo()
        m.registrarToque(0, 0.0, false)
        m.registrarToque(1, 75.0, false)
        assertFalse(m.registrarToque(2, NivelDeTeclas.GESTO_MS + 1.0, false))
    }

    @Test fun `con notas cayendo en esas teclas no cuenta y borra lo acumulado`() {
        val n = listo()
        n.registrarToque(0, 1000.0, false)
        n.registrarToque(1, 1020.0, true)
        assertFalse(n.registrarToque(2, 1040.0, false))
        assertEquals(NivelDeTeclas.Estado.TRES, n.estado)
        assertTrue(n.armado)
    }

    @Test fun `tras usarse queda desarmada hasta el proximo aviso`() {
        val n = listo()
        assertTrue(tresTeclas(n, 1000.0))
        n.avanzar(NivelDeTeclas.SEGUNDOS_DE_SUBIDA + 0.1f)
        assertEquals(NivelDeTeclas.Estado.CUATRO, n.estado)
        assertFalse(n.armado)
        assertFalse(tresTeclas(n, 9000.0))
        assertEquals(NivelDeTeclas.Estado.CUATRO, n.estado)
    }

    @Test fun `la subida dura y deja la division completa y el multiplicador`() {
        val n = listo()
        tresTeclas(n, 1000.0)
        n.avanzar(NivelDeTeclas.SEGUNDOS_DE_SUBIDA / 2f)
        assertEquals(NivelDeTeclas.Estado.SUBIENDO, n.estado)
        assertEquals(0.5f, n.division, 0.02f)
        assertFalse(n.llegoACuatroAhora)
        n.avanzar(NivelDeTeclas.SEGUNDOS_DE_SUBIDA)
        assertEquals(NivelDeTeclas.Estado.CUATRO, n.estado)
        assertTrue(n.llegoACuatroAhora)
        assertEquals(1f, n.division, 0f)
        assertEquals(NivelDeTeclas.MULTIPLICADOR_CUATRO, n.multiplicador, 0f)
        assertEquals(1.25f, n.multiplicador, 0f)
        n.avanzar(0.016f)
        assertFalse(n.llegoACuatroAhora)
    }

    @Test fun `un aviso ofrecido que nadie usa caduca y espera su enfriamiento`() {
        val n = listo()
        n.avanzar(NivelDeTeclas.ARMADO_SEGUNDOS + 0.1f)
        assertFalse(n.armado)
        assertFalse(n.puedeOfrecer())
        n.avanzar(NivelDeTeclas.ENFRIAMIENTO_SEGUNDOS + 0.1f)
        assertTrue(n.puedeOfrecer())
    }

    @Test fun `al terminar la cancion con cuatro teclas vuelve a tres y pregunta`() {
        val n = listo()
        tresTeclas(n, 1000.0)
        n.avanzar(NivelDeTeclas.SEGUNDOS_DE_SUBIDA + 0.1f)
        n.cancionTermino()
        assertEquals(NivelDeTeclas.Estado.PREGUNTA, n.estado)
        assertEquals(NivelDeTeclas.Aviso.PREGUNTA, n.aviso)
        assertTrue(n.armado)
        assertTrue(n.consumirSalida())
        assertFalse(n.consumirSalida())
        assertFalse(n.hayCuatro)
        assertEquals(1f, n.multiplicador, 0f)
        var antes = n.division
        repeat(10) {
            n.avanzar(0.02f)
            assertTrue(n.division <= antes)
            antes = n.division
        }
        n.avanzar(NivelDeTeclas.SEGUNDOS_DE_UNION)
        assertEquals(0f, n.division, 0f)
    }

    @Test fun `responder si a la pregunta es repetir las tres teclas y sube otra vez`() {
        val n = listo()
        tresTeclas(n, 1000.0)
        n.avanzar(NivelDeTeclas.SEGUNDOS_DE_SUBIDA + 0.1f)
        n.cancionTermino()
        n.avanzar(2f)
        assertTrue(tresTeclas(n, 50_000.0))
        assertEquals(NivelDeTeclas.Estado.SUBIENDO, n.estado)
        n.avanzar(NivelDeTeclas.SEGUNDOS_DE_SUBIDA + 0.1f)
        assertEquals(NivelDeTeclas.Estado.CUATRO, n.estado)
    }

    @Test fun `si no se responde la pregunta caduca y se queda en tres sin armar`() {
        val n = listo()
        tresTeclas(n, 1000.0)
        n.avanzar(NivelDeTeclas.SEGUNDOS_DE_SUBIDA + 0.1f)
        n.cancionTermino()
        n.avanzar(NivelDeTeclas.PREGUNTA_SEGUNDOS + 0.1f)
        assertEquals(NivelDeTeclas.Estado.TRES, n.estado)
        assertFalse(n.armado)
        assertEquals(NivelDeTeclas.Aviso.NINGUNO, n.aviso)
        assertFalse(tresTeclas(n, 90_000.0))
    }

    @Test fun `cambiar de cancion durante la pregunta la mantiene y reinicia el plazo`() {
        val n = listo()
        tresTeclas(n, 1000.0)
        n.avanzar(NivelDeTeclas.SEGUNDOS_DE_SUBIDA + 0.1f)
        n.cancionTermino()
        n.avanzar(10f)
        n.cancionTermino()
        n.avanzar(10f)
        assertEquals(NivelDeTeclas.Estado.PREGUNTA, n.estado)
    }

    @Test fun `cancion que termina sin cuatro teclas solo borra el aviso`() {
        val n = listo()
        n.cancionTermino()
        assertEquals(NivelDeTeclas.Estado.TRES, n.estado)
        assertFalse(n.armado)
    }

    @Test fun `terminar la cancion mientras sube tambien pregunta`() {
        val n = listo()
        tresTeclas(n, 1000.0)
        n.avanzar(0.5f)
        n.cancionTermino()
        assertEquals(NivelDeTeclas.Estado.PREGUNTA, n.estado)
    }

    @Test fun `reiniciar vuelve a tres sin aviso`() {
        val n = listo()
        tresTeclas(n, 1000.0)
        n.avanzar(NivelDeTeclas.SEGUNDOS_DE_SUBIDA + 0.1f)
        n.reiniciar()
        assertEquals(NivelDeTeclas.Estado.TRES, n.estado)
        assertEquals(0f, n.division, 0f)
        assertFalse(n.armado)
        assertFalse(n.puedeOfrecer())
    }

    @Test fun `el mapa de teclas de cuatro carriles pone el medio dividido entre los medios y los agudos`() {
        assertEquals(0, NivelDeTeclas.ranuraDeCarril(0, true))
        assertEquals(1, NivelDeTeclas.ranuraDeCarril(1, true))
        assertEquals(2, NivelDeTeclas.ranuraDeCarril(3, true))
        assertEquals(3, NivelDeTeclas.ranuraDeCarril(2, true))
        for (c in 0 until 4) assertEquals(c, NivelDeTeclas.carrilDeRanura(NivelDeTeclas.ranuraDeCarril(c, true), true))
        for (c in 0 until 3) assertEquals(c, NivelDeTeclas.carrilDeRanura(NivelDeTeclas.ranuraDeCarril(c, false), false))
        assertEquals(1, NivelDeTeclas.bandaDeCarril(3))
        assertEquals(2, NivelDeTeclas.bandaDeCarril(2))
        assertEquals(-1, NivelDeTeclas.carrilDeRanura(3, false))
    }

    @Test fun `la subida sigue una curva suave que empieza y acaba despacio`() {
        assertEquals(0f, NivelDeTeclas.suavizar(0f), 0f)
        assertEquals(1f, NivelDeTeclas.suavizar(1f), 0f)
        assertEquals(0.5f, NivelDeTeclas.suavizar(0.5f), 0.001f)
        assertTrue(NivelDeTeclas.suavizar(0.1f) < 0.1f)
        assertTrue(NivelDeTeclas.suavizar(0.9f) > 0.9f)
        assertTrue(NivelDeTeclas.SEGUNDOS_DE_SUBIDA in 0.6f..0.9f)
    }

    @Test fun `tres dedos a 200 ms cuentan con la ventana de 250`() {
        val n = listo()
        assertTrue(tresTeclas(n, 1000.0, 100.0))
    }
}
