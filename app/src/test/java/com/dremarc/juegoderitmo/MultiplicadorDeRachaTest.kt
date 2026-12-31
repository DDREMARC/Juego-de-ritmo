package com.dremarc.juegoderitmo

import org.junit.Assert.assertEquals
import org.junit.Test

class MultiplicadorDeRachaTest {
    private fun perfectos(m: MultiplicadorDeRacha, n: Int) = repeat(n) { m.perfecto() }

    @Test fun `empieza en x1`() {
        assertEquals(1, MultiplicadorDeRacha().nivel)
    }

    @Test fun `el primer perfecto es x1 y cada perfecto seguido suma uno`() {
        val m = MultiplicadorDeRacha()
        m.perfecto()
        assertEquals(1, m.nivel)
        m.perfecto()
        assertEquals(2, m.nivel)
        m.perfecto()
        assertEquals(3, m.nivel)
        perfectos(m, 7)
        assertEquals(10, m.nivel)
    }

    @Test fun `el tope es x100 aunque sigan los perfectos`() {
        val m = MultiplicadorDeRacha()
        perfectos(m, 99)
        assertEquals(99, m.nivel)
        perfectos(m, 500)
        assertEquals(100, m.nivel)
        assertEquals(100, m.perfectos)
    }

    @Test fun `un fallo vuelve a x1 y a contar desde cero`() {
        val m = MultiplicadorDeRacha()
        perfectos(m, 25)
        assertEquals(25, m.nivel)
        m.fallo()
        assertEquals(1, m.nivel)
        perfectos(m, 2)
        assertEquals(2, m.nivel)
    }

    @Test fun `un bien nunca suma y con la bandera actual mantiene el multiplicador`() {
        val m = MultiplicadorDeRacha()
        perfectos(m, 12)
        m.bien()
        m.bien()
        if (MultiplicadorDeRacha.BIEN_ROMPE_LA_RACHA) assertEquals(1, m.nivel) else assertEquals(12, m.nivel)
        m.perfecto()
        assertEquals(if (MultiplicadorDeRacha.BIEN_ROMPE_LA_RACHA) 1 else 13, m.nivel)
    }

    @Test fun `se combina por producto con las cuatro teclas`() {
        val m = MultiplicadorDeRacha()
        assertEquals(1.25f, m.factor(NivelDeTeclas.MULTIPLICADOR_CUATRO), 0f)
        perfectos(m, 3)
        assertEquals(3f, m.factor(1f), 0f)
        assertEquals(3.75f, m.factor(NivelDeTeclas.MULTIPLICADOR_CUATRO), 0f)
        perfectos(m, 200)
        assertEquals(125f, m.factor(NivelDeTeclas.MULTIPLICADOR_CUATRO), 0f)
    }

    @Test fun `en zen siempre x1 y no cuenta perfectos`() {
        val m = MultiplicadorDeRacha()
        m.activo = false
        perfectos(m, 50)
        assertEquals(1, m.nivel)
        assertEquals(0, m.perfectos)
        assertEquals(1f, m.factor(1f), 0f)
    }

    @Test fun `reiniciar deja x1`() {
        val m = MultiplicadorDeRacha()
        perfectos(m, 30)
        m.reiniciar()
        assertEquals(1, m.nivel)
    }

    @Test fun `el tope por nota no se acerca al limite de los records`() {
        val maximoPorNota = (50 * MultiplicadorDeRacha.MAXIMO * NivelDeTeclas.MULTIPLICADOR_CUATRO).toLong()
        assertEquals(true, maximoPorNota * 100_000L < Int.MAX_VALUE)
    }

    @Test fun `la partida empieza en x1 y en zen se queda en x1`() {
        val p = Partida(MundoLateral())
        assertEquals(1, p.multiplicadorDeRacha.nivel)
        p.zen = true
        assertEquals(1, p.multiplicadorDeRacha.nivel)
    }
}
