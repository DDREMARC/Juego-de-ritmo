package com.dremarc.juegoderitmo

import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.tan
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private const val CUADRO_ORBE = 1f / 60f
private const val JX = MundoLateral.X_JUGADOR
private const val RJ = Partida.R_JUGADOR

private class EscenaDeOrbes(val tipo: Int, var jy: Float, val aspecto: Float, semilla: Int = 11) {
    val orbes = OrbesAtacantes(semilla)
    private val golpes = BooleanArray(3)
    var golpesRecibidos = 0
    var segundos = 0f
    var segundosDesdeElDisparo = -1f
    var primerDisparoListo = false

    fun paso(golpeDeBanda: Boolean = false, intensidad: Float = 1f) {
        golpes.fill(false)
        if (golpeDeBanda) golpes[tipo] = true
        orbes.avanzar(CUADRO_ORBE, true, golpes, intensidad, JX, jy, aspecto, RJ)
        if (orbes.golpeAhora) golpesRecibidos++
        segundos += CUADRO_ORBE
        if (primerDisparoListo) segundosDesdeElDisparo += CUADRO_ORBE
    }

    fun llegarAlPrimerDisparo(): Boolean {
        var guardia = 0
        while (orbes.cantidadDeDisparos == 0 && guardia < 60 * 120) {
            var cargando = false
            for (i in 0 until orbes.cantidadDeOrbes) if (orbes.faseDelOrbe(i) == OrbesAtacantes.FASE_CARGANDO) cargando = true
            paso(golpeDeBanda = !cargando && guardia % 15 == 0)
            guardia++
        }
        primerDisparoListo = orbes.cantidadDeDisparos > 0
        segundosDesdeElDisparo = 0f
        return primerDisparoListo
    }
}

class OrbesAtacantesTest {
    @Test fun `no aparece ningun orbe en los primeros segundos aunque todo suene fuerte`() {
        val o = OrbesAtacantes()
        val todos = BooleanArray(3) { true }
        repeat((OrbesAtacantes.SEGUNDOS_DE_CALMA_INICIAL * 60).toInt() - 2) {
            o.avanzar(CUADRO_ORBE, true, todos, 1f, JX, 0.5f, 2.2f, RJ)
            assertEquals(0, o.cantidadDeOrbes)
        }
    }

    @Test fun `cada banda trae su propio tipo de orbe y solo ese`() {
        for (tipo in 0 until 3) {
            val e = EscenaDeOrbes(tipo, 0.5f, 2.2f)
            repeat(60 * 40) { e.paso(golpeDeBanda = it % 6 == 0) }
            var vistos = 0
            for (i in 0 until e.orbes.cantidadDeOrbes) {
                assertEquals(tipo, e.orbes.tipoDelOrbe(i))
                vistos++
            }
            assertTrue("tipo $tipo", vistos >= 1 || e.orbes.disparosTotales > 0)
        }
    }

    @Test fun `el tope de orbes y de disparos se respeta aunque todas las bandas golpeen sin parar`() {
        val o = OrbesAtacantes(5)
        val todos = BooleanArray(3) { true }
        var maxOrbes = 0
        var maxDisparos = 0
        val tipos = HashSet<Int>()
        repeat(60 * 120) {
            o.avanzar(CUADRO_ORBE, true, todos, 1f, JX, 0.5f, 2.2f, RJ)
            maxOrbes = max(maxOrbes, o.cantidadDeOrbes)
            maxDisparos = max(maxDisparos, o.cantidadDeDisparos)
            for (i in 0 until o.cantidadDeOrbes) tipos.add(o.tipoDelOrbe(i))
        }
        assertEquals(OrbesAtacantes.MAXIMO_DE_ORBES, maxOrbes)
        assertTrue(maxDisparos <= OrbesAtacantes.CAPACIDAD_DE_DISPAROS)
        assertEquals(3, tipos.size)
    }

    @Test fun `con la cancion tranquila solo sale el orbe de graves y uno a la vez`() {
        val o = OrbesAtacantes(9)
        val todos = BooleanArray(3) { true }
        val tipos = HashSet<Int>()
        var maxOrbes = 0
        repeat(60 * 90) {
            o.avanzar(CUADRO_ORBE, true, todos, 0.2f, JX, 0.5f, 2.2f, RJ)
            maxOrbes = max(maxOrbes, o.cantidadDeOrbes)
            for (i in 0 until o.cantidadDeOrbes) tipos.add(o.tipoDelOrbe(i))
        }
        assertEquals(1, maxOrbes)
        assertEquals(setOf(OrbesAtacantes.TIPO_GRAVE), tipos)
    }

    @Test fun `un orbe se va cuando su banda deja de golpear y todo se limpia sin escena activa`() {
        val e = EscenaDeOrbes(OrbesAtacantes.TIPO_AGUDO, 0.5f, 2.2f)
        repeat(60 * 30) { e.paso(golpeDeBanda = it % 6 == 0) }
        assertTrue(e.orbes.cantidadDeOrbes > 0)
        repeat(60 * 12) { e.paso(golpeDeBanda = false) }
        assertEquals(0, e.orbes.cantidadDeOrbes)
        assertEquals(0, e.orbes.cantidadDeDisparos)
        repeat(60 * 30) { e.paso(golpeDeBanda = it % 6 == 0) }
        assertTrue(e.orbes.cantidadDeOrbes > 0)
        e.orbes.avanzar(CUADRO_ORBE, false, BooleanArray(3), 1f, JX, 0.5f, 2.2f, RJ)
        assertEquals(0, e.orbes.cantidadDeOrbes)
        assertEquals(0, e.orbes.cantidadDeDisparos)
    }

    @Test fun `deshabilitados no hacen nada`() {
        val o = OrbesAtacantes()
        o.habilitados = false
        val todos = BooleanArray(3) { true }
        repeat(60 * 30) { o.avanzar(CUADRO_ORBE, true, todos, 1f, JX, 0.5f, 2.2f, RJ) }
        assertEquals(0, o.cantidadDeOrbes)
        assertEquals(0, o.disparosTotales)
    }

    @Test fun `cada orbe ataca distinto una onda con hueco un dardo que persigue y un abanico de cinco`() {
        val anillo = EscenaDeOrbes(OrbesAtacantes.TIPO_GRAVE, 0.5f, 2.2f)
        assertTrue(anillo.llegarAlPrimerDisparo())
        assertEquals(1, anillo.orbes.cantidadDeDisparos)
        assertEquals(OrbesAtacantes.DISPARO_ANILLO, anillo.orbes.tipoDelDisparo(0))
        assertTrue(anillo.orbes.huecoDelDisparo(0) > 0f)

        val dardo = EscenaDeOrbes(OrbesAtacantes.TIPO_MEDIO, 0.5f, 2.2f)
        assertTrue(dardo.llegarAlPrimerDisparo())
        assertEquals(OrbesAtacantes.DISPARO_DARDO, dardo.orbes.tipoDelDisparo(0))
        val inicial = dardo.orbes.anguloDelDisparo(0)
        dardo.jy = 0.9f
        repeat(30) { dardo.paso() }
        assertTrue(abs(dardo.orbes.anguloDelDisparo(0) - inicial) > 0.05f)

        val abanico = EscenaDeOrbes(OrbesAtacantes.TIPO_AGUDO, 0.5f, 2.2f)
        assertTrue(abanico.llegarAlPrimerDisparo())
        assertEquals(OrbesAtacantes.BALAS_DEL_ABANICO, abanico.orbes.cantidadDeDisparos)
        for (i in 0 until abanico.orbes.cantidadDeDisparos) assertEquals(OrbesAtacantes.DISPARO_BALA, abanico.orbes.tipoDelDisparo(i))
    }

    private fun yDelHueco(e: EscenaDeOrbes): Float {
        val o = e.orbes
        val ox = o.origenXDelDisparo(0)
        val oy = o.origenYDelDisparo(0)
        val dx = (JX - ox) * e.aspecto
        return oy + dx * tan(o.anguloDelDisparo(0))
    }

    @Test fun `el anillo golpea a quien se queda quieto y se esquiva yendo al hueco`() {
        for (aspecto in listOf(1.78f, 2.2f, 2.4f)) {
            for (jy in listOf(0.08f, 0.25f, 0.5f, 0.75f, 0.92f)) {
                for (semilla in listOf(1, 2, 3, 4)) {
                    val quieto = EscenaDeOrbes(OrbesAtacantes.TIPO_GRAVE, jy, aspecto, semilla)
                    assertTrue(quieto.llegarAlPrimerDisparo())
                    repeat(60 * 8) { quieto.paso() }
                    assertTrue("quieto aspecto $aspecto jy $jy semilla $semilla", quieto.golpesRecibidos >= 1)

                    val agil = EscenaDeOrbes(OrbesAtacantes.TIPO_GRAVE, jy, aspecto, semilla)
                    assertTrue(agil.llegarAlPrimerDisparo())
                    val meta = yDelHueco(agil)
                    assertTrue("hueco fuera de pantalla $meta", meta in 0.05f..0.95f)
                    repeat(60 * 8) {
                        if (agil.segundosDesdeElDisparo >= 0.35f) {
                            val paso = 0.5f * CUADRO_ORBE
                            agil.jy += (meta - agil.jy).coerceIn(-paso, paso)
                        }
                        agil.paso()
                    }
                    assertEquals("agil aspecto $aspecto jy $jy semilla $semilla", 0, agil.golpesRecibidos)
                }
            }
        }
    }

    @Test fun `el dardo golpea a quien no se mueve y se esquiva al dejar de perseguir`() {
        for (aspecto in listOf(1.78f, 2.2f, 2.4f)) {
            for (jy in listOf(0.08f, 0.25f, 0.5f, 0.75f, 0.92f)) {
                for (semilla in listOf(1, 2, 3)) {
                    val quieto = EscenaDeOrbes(OrbesAtacantes.TIPO_MEDIO, jy, aspecto, semilla)
                    assertTrue(quieto.llegarAlPrimerDisparo())
                    repeat(60 * 8) { quieto.paso() }
                    assertTrue("quieto aspecto $aspecto jy $jy semilla $semilla", quieto.golpesRecibidos >= 1)

                    val agil = EscenaDeOrbes(OrbesAtacantes.TIPO_MEDIO, jy, aspecto, semilla)
                    assertTrue(agil.llegarAlPrimerDisparo())
                    var direccion = 0f
                    repeat(60 * 8) {
                        if (agil.segundosDesdeElDisparo >= OrbesAtacantes.SEGUNDOS_DE_GUIA + 0.1f) {
                            if (direccion == 0f) direccion = if (agil.jy < 0.5f) 1f else -1f
                            agil.jy = (agil.jy + direccion * 0.9f * CUADRO_ORBE).coerceIn(0.03f, 0.97f)
                        }
                        agil.paso()
                    }
                    assertEquals("agil aspecto $aspecto jy $jy semilla $semilla", 0, agil.golpesRecibidos)
                }
            }
        }
    }

    @Test fun `el abanico golpea a quien no se mueve y deja carriles libres`() {
        for (aspecto in listOf(1.78f, 2.2f, 2.4f)) {
            for (jy in listOf(0.08f, 0.25f, 0.5f, 0.75f, 0.92f)) {
                val quieto = EscenaDeOrbes(OrbesAtacantes.TIPO_AGUDO, jy, aspecto)
                assertTrue(quieto.llegarAlPrimerDisparo())
                repeat(60 * 8) { quieto.paso() }
                assertTrue("quieto aspecto $aspecto jy $jy", quieto.golpesRecibidos >= 1)

                val agil = EscenaDeOrbes(OrbesAtacantes.TIPO_AGUDO, jy, aspecto)
                assertTrue(agil.llegarAlPrimerDisparo())
                val destino = jy + (if (jy < 0.5f) 1f else -1f) * (OrbesAtacantes.SEPARACION_DEL_ABANICO / 2f)
                repeat(60 * 8) {
                    if (agil.segundosDesdeElDisparo >= 0.3f) {
                        val paso = 0.6f * CUADRO_ORBE
                        agil.jy += (destino - agil.jy).coerceIn(-paso, paso)
                    }
                    agil.paso()
                }
                assertEquals("agil aspecto $aspecto jy $jy", 0, agil.golpesRecibidos)
            }
        }
    }

    @Test fun `el hueco del anillo y el carril del abanico caben con holgura para el jugador`() {
        assertTrue(OrbesAtacantes.MEDIO_HUECO_DEL_ANILLO - RJ >= 0.1f)
        assertTrue(OrbesAtacantes.DESVIO_MINIMO_DEL_HUECO > OrbesAtacantes.MEDIO_HUECO_DEL_ANILLO - RJ)
        assertTrue(OrbesAtacantes.SEPARACION_DEL_ABANICO - 2f * (RJ + OrbesAtacantes.RADIO_DE_LA_BALA) >= 0.09f)
        assertTrue(OrbesAtacantes.SEGUNDOS_DE_CARGA.all { it >= 0.4f })
        assertTrue(OrbesAtacantes.POSICION_X.all { it in 0.8f..1f })
    }

    @Test fun `un golpe consume el disparo y no hace dano repetido`() {
        val e = EscenaDeOrbes(OrbesAtacantes.TIPO_GRAVE, 0.5f, 2.2f)
        assertTrue(e.llegarAlPrimerDisparo())
        repeat(60 * 10) { e.paso() }
        assertEquals(1, e.golpesRecibidos)
        assertEquals(0, e.orbes.cantidadDeDisparos)
    }

    @Test fun `la distancia al jugador al soltar siempre da tiempo a reaccionar`() {
        val dx = (OrbesAtacantes.POSICION_X.min() - JX) * 1.78f
        val distancia = hypot(dx, 0f)
        assertTrue(distancia / OrbesAtacantes.RAPIDEZ_DEL_ANILLO >= 2f)
        assertTrue(distancia / OrbesAtacantes.RAPIDEZ_DEL_DARDO >= 1.5f)
        assertTrue(distancia / OrbesAtacantes.RAPIDEZ_DE_LA_BALA >= 1.2f)
    }
}
