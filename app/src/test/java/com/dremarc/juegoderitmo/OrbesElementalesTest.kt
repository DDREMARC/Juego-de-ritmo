package com.dremarc.juegoderitmo

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.tan
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

private const val PASO = 1f / 60f
private const val JX2 = MundoLateral.X_JUGADOR

private class PasilloFijo(val sueloY: Float, val techoY: Float, val velocidad: Float = 0f) : PasilloDeOrbes {
    override fun suelo(x: Float) = sueloY
    override fun techo(x: Float) = techoY
    override val velocidadDelMundo: Float get() = velocidad
}

private class EscenaElemental(
    val tipo: Int,
    var jy: Float,
    val pasillo: PasilloDeOrbes? = null,
    val radio: Float = Partida.R_JUGADOR,
    val efectos: EfectosDeEstado? = null,
    val fuerza: Float = 0.5f,
    val intensidad: Float = 1f,
    semilla: Int = 11,
    adelanto: Float = 0f,
) {
    val orbes = OrbesAtacantes(semilla).also {
        if (adelanto > 0f) it.formacion.avanzar(adelanto)
        it.pasillo = pasillo
        it.efectos = efectos
        for (k in 0 until OrbesAtacantes.TIPOS) it.fuerzaDeBanda[k] = fuerza
    }
    private val golpes = BooleanArray(3)
    var golpesRecibidos = 0

    fun paso(golpeDeBanda: Boolean = false) {
        golpes.fill(false)
        if (golpeDeBanda) golpes[tipo] = true
        orbes.avanzar(PASO, true, golpes, intensidad, JX2, jy, 2.2f, radio)
        if (orbes.golpeAhora) golpesRecibidos++
    }

    fun hastaElPrimerDisparo(limite: Int = 60 * 600): Boolean {
        var guardia = 0
        while (orbes.cantidadDeDisparos == 0 && guardia < limite) {
            var cargando = false
            for (i in 0 until orbes.cantidadDeOrbes) if (orbes.faseDelOrbe(i) == OrbesAtacantes.FASE_CARGANDO) cargando = true
            paso(golpeDeBanda = !cargando && guardia % 15 == 0)
            guardia++
        }
        return orbes.cantidadDeDisparos > 0
    }
}

class OrbesElementalesTest {
    @Test fun `las duraciones de los estados son las acordadas y estan como constantes`() {
        assertEquals(1f, EfectosDeEstado.SEGUNDOS_CONGELADO, 0f)
        assertEquals(3f, EfectosDeEstado.SEGUNDOS_DE_QUEMADURA, 0f)
        assertEquals(3f, EfectosDeEstado.SEGUNDOS_RALENTIZADO, 0f)
    }

    @Test fun `congelar inmoviliza un segundo y luego da un respiro sin volver a congelar`() {
        val e = EfectosDeEstado()
        e.aplicar(EfectosDeEstado.ELEMENTO_HIELO)
        assertTrue(e.congelado)
        assertEquals(0f, e.factorDeMovimiento, 0f)
        repeat(59) { e.avanzar(PASO) }
        assertTrue(e.congelado)
        repeat(3) { e.avanzar(PASO) }
        assertFalse(e.congelado)
        assertEquals(1f, e.factorDeMovimiento, 0f)
        e.aplicar(EfectosDeEstado.ELEMENTO_HIELO)
        assertFalse(e.congelado)
        var segundos = 0f
        while (segundos < EfectosDeEstado.SEGUNDOS_INMUNE_TRAS_DESCONGELAR + 0.05f) {
            e.avanzar(PASO)
            segundos += PASO
        }
        e.aplicar(EfectosDeEstado.ELEMENTO_HIELO)
        assertTrue(e.congelado)
    }

    @Test fun `la quemadura dura tres segundos hace dano cada segundo y no se acumula al repetirse`() {
        val e = EfectosDeEstado()
        e.aplicar(EfectosDeEstado.ELEMENTO_FUEGO)
        assertTrue(e.quemando)
        var ticks = 0
        var segundos = 0f
        while (e.quemando && segundos < 10f) {
            e.avanzar(PASO)
            segundos += PASO
            while (e.tomarQuemadura()) ticks++
            if (segundos in 1.0f..1.1f) e.aplicar(EfectosDeEstado.ELEMENTO_FUEGO)
        }
        assertFalse(e.quemando)
        assertTrue("ticks $ticks", ticks in 3..4)
        assertTrue(segundos in 3.9f..4.2f)
        val solo = EfectosDeEstado()
        solo.aplicar(EfectosDeEstado.ELEMENTO_FUEGO)
        var t = 0
        repeat(60 * 4) {
            solo.avanzar(PASO)
            while (solo.tomarQuemadura()) t++
        }
        assertEquals(3, t)
    }

    @Test fun `ralentizar dura tres segundos y deja un factor de movimiento menor que uno`() {
        val e = EfectosDeEstado()
        e.aplicar(EfectosDeEstado.ELEMENTO_MORADO)
        assertTrue(e.ralentizado)
        assertEquals(EfectosDeEstado.FACTOR_RALENTIZADO, e.factorDeMovimiento, 0f)
        assertTrue(e.factorDeMovimiento in 0.1f..0.6f)
        repeat(60 * 3 - 1) { e.avanzar(PASO) }
        assertTrue(e.ralentizado)
        repeat(3) { e.avanzar(PASO) }
        assertFalse(e.ralentizado)
    }

    @Test fun `el alcance vertical descuenta el congelado y frena el ralentizado`() {
        val e = EfectosDeEstado()
        assertEquals(2f, e.alcanceVertical(2f, 1f), 1e-5f)
        e.aplicar(EfectosDeEstado.ELEMENTO_MORADO)
        assertEquals(2f * EfectosDeEstado.FACTOR_RALENTIZADO, e.alcanceVertical(2f, 1f), 1e-5f)
        e.aplicar(EfectosDeEstado.ELEMENTO_HIELO)
        assertEquals(0f, e.alcanceVertical(1f, 1f), 1e-5f)
        assertEquals(EfectosDeEstado.FACTOR_RALENTIZADO, e.alcanceVertical(2f, 1f), 1e-5f)
    }

    @Test fun `cada orbe aplica su elemento`() {
        assertEquals(EfectosDeEstado.ELEMENTO_FUEGO, EfectosDeEstado.elementoDelOrbe(OrbesAtacantes.TIPO_MEDIO))
        assertEquals(EfectosDeEstado.ELEMENTO_HIELO, EfectosDeEstado.elementoDelOrbe(OrbesAtacantes.TIPO_AGUDO))
        assertEquals(EfectosDeEstado.ELEMENTO_MORADO, EfectosDeEstado.elementoDelOrbe(OrbesAtacantes.TIPO_GRAVE))
        for ((tipo, elemento) in listOf(
            OrbesAtacantes.TIPO_MEDIO to EfectosDeEstado.ELEMENTO_FUEGO,
            OrbesAtacantes.TIPO_AGUDO to EfectosDeEstado.ELEMENTO_HIELO,
            OrbesAtacantes.TIPO_GRAVE to EfectosDeEstado.ELEMENTO_MORADO,
        )) {
            val e = EscenaElemental(tipo, 0.5f)
            assertTrue(e.hastaElPrimerDisparo())
            repeat(60 * 8) { e.paso() }
            assertTrue(e.golpesRecibidos >= 1)
            assertEquals(elemento, e.orbes.elementoDelGolpe)
        }
    }

    @Test fun `el factor de tamano y de velocidad va de 0,7 a 1,25 y un golpe fuerte es grande y lento`() {
        assertEquals(0.7f, ProyectilesDeOrbes.escalaPorFuerza(0f), 1e-6f)
        assertEquals(1.25f, ProyectilesDeOrbes.escalaPorFuerza(1f), 1e-6f)
        assertEquals(0.7f, ProyectilesDeOrbes.escalaPorFuerza(-3f), 1e-6f)
        assertEquals(1.25f, ProyectilesDeOrbes.escalaPorFuerza(9f), 1e-6f)
        assertEquals(1.25f, ProyectilesDeOrbes.rapidezPorFuerza(0f), 1e-6f)
        assertEquals(0.7f, ProyectilesDeOrbes.rapidezPorFuerza(1f), 1e-6f)
        var anterior = 0f
        for (k in 0..20) {
            val f = k / 20f
            val esc = ProyectilesDeOrbes.escalaPorFuerza(f)
            assertTrue(esc >= anterior)
            anterior = esc
            assertTrue(esc in 0.7f..1.25f)
            assertTrue(ProyectilesDeOrbes.rapidezPorFuerza(f) in 0.7f..1.25f)
            assertEquals(1.95f, esc + ProyectilesDeOrbes.rapidezPorFuerza(f), 1e-5f)
        }
        val suave = EscenaElemental(OrbesAtacantes.TIPO_MEDIO, 0.5f, fuerza = 0f)
        val duro = EscenaElemental(OrbesAtacantes.TIPO_MEDIO, 0.5f, fuerza = 1f)
        assertTrue(suave.hastaElPrimerDisparo())
        assertTrue(duro.hastaElPrimerDisparo())
        assertTrue(suave.orbes.escalaDelDisparo(0) < duro.orbes.escalaDelDisparo(0))
        assertTrue(suave.orbes.rapidezDelDisparo(0) > duro.orbes.rapidezDelDisparo(0))
    }

    @Test fun `el impulso de lanzamiento es suave y se acaba`() {
        assertTrue(ProyectilesDeOrbes.impulsoDeLanzamiento(0f) > 1.5f)
        assertEquals(1f, ProyectilesDeOrbes.impulsoDeLanzamiento(2f), 1e-3f)
        var anterior = Float.MAX_VALUE
        for (k in 0..30) {
            val v = ProyectilesDeOrbes.impulsoDeLanzamiento(k * 0.02f)
            assertTrue(v <= anterior)
            anterior = v
        }
    }

    @Test fun `la bola de fuego persigue mientras esta lejos y deja de girar al acercarse`() {
        assertTrue(ProyectilesDeOrbes.sigueGuiando(ProyectilesDeOrbes.DISTANCIA_PARA_FIJAR + 0.01f))
        assertFalse(ProyectilesDeOrbes.sigueGuiando(ProyectilesDeOrbes.DISTANCIA_PARA_FIJAR))
        val e = EscenaElemental(OrbesAtacantes.TIPO_MEDIO, 0.5f, intensidad = 0.5f)
        assertTrue(e.hastaElPrimerDisparo())
        assertTrue(e.orbes.guiandoElDisparo(0))
        e.jy = 0.9f
        var fijadoEn = Float.NaN
        var anguloFijo = 0f
        var guardia = 0
        while (e.orbes.cantidadDeDisparos > 0 && guardia < 60 * 8) {
            val d = 0
            val distancia = hypot((e.orbes.xDelDisparo(d) - JX2) * 2.2f, e.orbes.yDelDisparo(d) - e.jy)
            if (e.orbes.guiandoElDisparo(d)) {
                assertTrue("guiando a $distancia", distancia > ProyectilesDeOrbes.DISTANCIA_PARA_FIJAR - 0.03f)
            } else {
                if (fijadoEn.isNaN()) {
                    fijadoEn = distancia
                    anguloFijo = e.orbes.anguloDelDisparo(d)
                }
                assertEquals(anguloFijo, e.orbes.anguloDelDisparo(d), 0f)
                e.jy = (e.jy - 0.3f * PASO).coerceIn(0.1f, 0.9f)
            }
            e.paso()
            guardia++
        }
        assertFalse(fijadoEn.isNaN())
        assertTrue(fijadoEn <= ProyectilesDeOrbes.DISTANCIA_PARA_FIJAR + 0.03f)
    }

    @Test fun `la bola de fuego ya fijada se esquiva con una reaccion normal`() {
        for (jy in listOf(0.2f, 0.5f, 0.8f)) for (fuerza in listOf(0f, 0.5f, 1f)) {
            val e = EscenaElemental(OrbesAtacantes.TIPO_MEDIO, jy, fuerza = fuerza, intensidad = 0.5f)
            assertTrue(e.hastaElPrimerDisparo())
            var reaccion = -1f
            var segundos = 0f
            var guardia = 0
            while (e.orbes.cantidadDeDisparos > 0 && guardia < 60 * 8) {
                if (!e.orbes.guiandoElDisparo(0)) {
                    if (reaccion < 0f) reaccion = segundos
                    if (segundos - reaccion >= 0.25f) e.jy = (e.jy + (if (jy < 0.5f) 1f else -1f) * 0.9f * PASO).coerceIn(0.03f, 0.97f)
                }
                e.paso()
                segundos += PASO
                guardia++
            }
            assertEquals("jy $jy fuerza $fuerza", 0, e.golpesRecibidos)
        }
    }

    @Test fun `el hueco del anillo se dibuja y se golpea con el mismo angulo`() {
        for (radio in listOf(0.2f, 0.5f, 1.2f)) {
            val hueco = OrbesAtacantes.MEDIO_HUECO_DEL_ANILLO
            val abertura = ProyectilesDeOrbes.abertura(hueco, radio)
            assertEquals(hueco, abertura * radio, 1e-5f)
            assertTrue(ProyectilesDeOrbes.dentroDelHueco(abertura - 0.001f, radio, hueco, 0f))
            assertFalse(ProyectilesDeOrbes.dentroDelHueco(abertura + 0.001f, radio, hueco, 0f))
            val conJugador = (hueco - Partida.R_JUGADOR) / radio
            assertTrue(ProyectilesDeOrbes.dentroDelHueco(conJugador - 0.001f, radio, hueco, Partida.R_JUGADOR))
            assertFalse(ProyectilesDeOrbes.dentroDelHueco(conJugador + 0.001f, radio, hueco, Partida.R_JUGADOR))
        }
        assertEquals(PI.toFloat(), ProyectilesDeOrbes.abertura(0.2f, 0.1f), 1e-6f)
    }

    @Test fun `la banda del anillo coincide con los bordes dibujados`() {
        val escala = 1f
        val u = ProyectilesDeOrbes.UNIDAD_DEL_ANILLO * escala
        val radio = 0.5f
        val fuera = radio + ProyectilesDeOrbes.UNIDADES_DE_ANILLO_FUERA * u
        val dentro = radio - ProyectilesDeOrbes.UNIDADES_DE_ANILLO_DENTRO * u
        assertTrue(ProyectilesDeOrbes.tocaLaBandaDelAnillo(fuera - 0.0005f, radio, escala, 0f))
        assertFalse(ProyectilesDeOrbes.tocaLaBandaDelAnillo(fuera + 0.0005f, radio, escala, 0f))
        assertTrue(ProyectilesDeOrbes.tocaLaBandaDelAnillo(dentro + 0.0005f, radio, escala, 0f))
        assertFalse(ProyectilesDeOrbes.tocaLaBandaDelAnillo(dentro - 0.0005f, radio, escala, 0f))
    }

    @Test fun `el cristal golpea justo hasta los extremos dibujados`() {
        for (escala in listOf(0.7f, 1f, 1.25f)) {
            val u = ProyectilesDeOrbes.UNIDAD_DEL_CRISTAL * escala
            val delante = ProyectilesDeOrbes.extremoDelanteroDelCristal(escala)
            val detras = ProyectilesDeOrbes.extremoTraseroDelCristal(escala)
            assertEquals(56f * u, delante, 1e-6f)
            assertEquals(-42f * u, detras, 1e-6f)
            assertTrue(ProyectilesDeOrbes.tocaElCristal(delante - 0.001f, 0f, escala, 0f))
            assertFalse(ProyectilesDeOrbes.tocaElCristal(delante + 0.001f, 0f, escala, 0f))
            assertTrue(ProyectilesDeOrbes.tocaElCristal(detras + 0.001f, 0f, escala, 0f))
            assertFalse(ProyectilesDeOrbes.tocaElCristal(detras - 0.001f, 0f, escala, 0f))
            assertTrue(ProyectilesDeOrbes.tocaElCristal(0f, 17f * u - 0.0005f, escala, 0f))
            assertFalse(ProyectilesDeOrbes.tocaElCristal(0f, 17f * u + 0.0005f, escala, 0f))
        }
    }

    @Test fun `el radio de la bola de fuego es el de su silueta`() {
        assertEquals(34f * ProyectilesDeOrbes.UNIDAD_DE_LA_BOLA, ProyectilesDeOrbes.RADIO_DE_LA_BOLA, 1e-6f)
        assertEquals(16f * ProyectilesDeOrbes.UNIDAD_DEL_ANILLO, OrbesAtacantes.GROSOR_DEL_ANILLO, 1e-6f)
    }

    private fun alturaDelHueco(e: EscenaElemental): Float {
        val o = e.orbes
        val dx = (JX2 - o.origenXDelDisparo(0)) * 2.2f
        return o.origenYDelDisparo(0) + dx * tan(o.anguloDelDisparo(0))
    }

    @Test fun `el hueco del anillo cae dentro del pasillo y a distancia alcanzable aun ralentizado`() {
        val pasillos = listOf(PasilloFijo(0.1f, 0.9f), PasilloFijo(0.3f, 0.65f), PasilloFijo(0.42f, 0.6f), PasilloFijo(0.2f, 0.4f))
        for (pasillo in pasillos) for (lento in listOf(false, true)) for (semilla in 1..4) for (fraccion in listOf(0.1f, 0.5f, 0.9f)) {
            val radio = 0.03f
            val bajo = pasillo.sueloY + radio
            val alto = pasillo.techoY - radio
            val efectos = EfectosDeEstado().also { if (lento) it.aplicar(EfectosDeEstado.ELEMENTO_MORADO) }
            val jy = bajo + (alto - bajo) * fraccion
            val e = EscenaElemental(OrbesAtacantes.TIPO_GRAVE, jy, pasillo, radio, efectos, semilla = semilla)
            e.orbes.velocidadDelJugador = 0.6f
            assertTrue(e.hastaElPrimerDisparo())
            val meta = alturaDelHueco(e)
            assertTrue("meta $meta fuera de ${pasillo.sueloY}..${pasillo.techoY}", meta in bajo - 1e-3f..alto + 1e-3f)
            val segundos = (hypot((JX2 - e.orbes.origenXDelDisparo(0)) * 2.2f, jy - e.orbes.origenYDelDisparo(0)) - OrbesAtacantes.RADIO_DEL_ORBE) / OrbesAtacantes.RAPIDEZ_DEL_ANILLO
            val alcance = ProyectilesDeOrbes.alcanceDeSegundos(segundos, 0.6f, efectos)
            val suelta = abs(meta - jy)
            assertTrue("alcance $alcance distancia $suelta", suelta <= alcance + OrbesAtacantes.MEDIO_HUECO_DEL_ANILLO)
        }
    }

    @Test fun `en un pasillo estrecho el abanico siempre deja un carril alcanzable o se aplaza`() {
        val pasillos = listOf(PasilloFijo(0.1f, 0.9f), PasilloFijo(0.35f, 0.6f), PasilloFijo(0.4f, 0.58f), PasilloFijo(0.44f, 0.56f))
        var lanzados = 0
        for (pasillo in pasillos) for (fraccion in listOf(0f, 0.3f, 0.5f, 1f)) for (fuerza in listOf(0f, 1f)) for (semilla in 1..3) {
            val radio = 0.03f
            val bajo = pasillo.sueloY + radio
            val alto = pasillo.techoY - radio
            if (alto <= bajo) continue
            val jy = bajo + (alto - bajo) * fraccion
            val e = EscenaElemental(OrbesAtacantes.TIPO_AGUDO, jy, pasillo, radio, fuerza = fuerza, semilla = semilla)
            e.orbes.velocidadDelJugador = 0.6f
            var guardia = 0
            while (e.orbes.cantidadDeDisparos == 0 && e.orbes.ataquesAplazados == 0 && guardia < 60 * 400) {
                var cargando = false
                for (i in 0 until e.orbes.cantidadDeOrbes) if (e.orbes.faseDelOrbe(i) == OrbesAtacantes.FASE_CARGANDO) cargando = true
                e.paso(golpeDeBanda = !cargando && guardia % 15 == 0)
                guardia++
            }
            if (e.orbes.cantidadDeDisparos == 0) {
                assertTrue(e.orbes.ataquesAplazados > 0)
                continue
            }
            lanzados++
            val escala = e.orbes.escalaDelDisparo(0)
            val holgura = radio + ProyectilesDeOrbes.radioDelCristal(escala)
            val ys = FloatArray(e.orbes.cantidadDeDisparos)
            for (k in ys.indices) {
                val dx = (JX2 - e.orbes.origenXDelDisparo(k)) * 2.2f
                ys[k] = e.orbes.origenYDelDisparo(k) + dx * tan(e.orbes.anguloDelDisparo(k))
            }
            var hay = false
            var y = bajo
            while (y <= alto) {
                var libre = true
                for (k in ys.indices) if (abs(y - ys[k]) < holgura) libre = false
                if (libre) hay = true
                y += 0.002f
            }
            assertTrue("pasillo ${pasillo.sueloY}..${pasillo.techoY} jy $jy", hay)
        }
        assertTrue(lanzados > 0)
    }

    @Test fun `el abanico se aplaza cuando el pasillo no deja carril y se cuenta`() {
        val imposible = ProyectilesDeOrbes.desvioSeguroDelAbanico(0.5f, 5, 0.22f, 0.5f, 0.5f, 0f, 0.3f)
        assertTrue(imposible.isNaN())
        val facil = ProyectilesDeOrbes.desvioSeguroDelAbanico(0.5f, 5, 0.22f, 0.05f, 0.95f, 0.5f, 0.06f)
        assertEquals(0f, facil, 0f)
        val estrecho = ProyectilesDeOrbes.desvioSeguroDelAbanico(0.5f, 5, 0.222f, 0.445f, 0.555f, 0.2f, 0.061f)
        assertFalse(estrecho.isNaN())
        assertTrue(ProyectilesDeOrbes.hayCarrilLibre(0.5f + estrecho, 5, 0.222f, 0.5f, 0.445f, 0.555f, 0.2f, 0.061f))
    }

    @Test fun `con el jugador congelado los orbes no disparan`() {
        val efectos = EfectosDeEstado()
        efectos.aplicar(EfectosDeEstado.ELEMENTO_HIELO)
        val e = EscenaElemental(OrbesAtacantes.TIPO_GRAVE, 0.5f, efectos = efectos)
        var orbes = 0
        repeat(60 * 25) {
            e.paso(golpeDeBanda = true)
            orbes = maxOf(orbes, e.orbes.cantidadDeOrbes)
        }
        assertTrue(orbes > 0)
        assertEquals(0, e.orbes.disparosTotales)
    }

    @Test fun `en el pasillo los orbes se quedan entre el suelo y el techo`() {
        val pasillo = PasilloFijo(0.35f, 0.6f)
        val e = EscenaElemental(OrbesAtacantes.TIPO_GRAVE, 0.5f, pasillo, 0.03f)
        var vistos = 0
        repeat(60 * 90) {
            e.paso(golpeDeBanda = it % 6 == 0)
            for (i in 0 until e.orbes.cantidadDeOrbes) {
                vistos++
                assertTrue(e.orbes.yDelOrbe(i) in pasillo.sueloY..pasillo.techoY)
            }
        }
        assertTrue(vistos > 0)
    }

    private class Corrida(val zen: Boolean) {
        val mundo = MundoLateral()
        val partida = Partida(mundo).also {
            it.conPortal = false
            it.zen = zen
        }
        val espectro = FloatArray(DetectorDeGolpes.PUNTOS_DE_ESPECTRO) { 1f }
        val bandas = BooleanArray(3)
        var pulsos = 0
        var efectoVisto = false

        fun cuadro() {
            var golpe = false
            if (partida.tiempoMs >= pulsos * 500.0) {
                golpe = true
                pulsos++
                bandas.fill(true)
            }
            mundo.avanzar(PASO, true, 40f, espectro[0], espectro[espectro.size - 1] - 0.04f, espectro, golpe, 0.7f)
            partida.avanzar(PASO, true, if (golpe) 1f else 0f, golpe, espectro, 0f, golpe, bandas)
            bandas.fill(false)
            if (partida.efectos.alguno) efectoVisto = true
        }
    }

    @Test fun `en zen no hay puntos ni dano ni estados ni final aunque todo golpee`() {
        val zen = Corrida(true)
        val normal = Corrida(false)
        var cuadros = 0
        while ((zen.partida.fase != FaseDePartida.JUGANDO || normal.partida.fase != FaseDePartida.JUGANDO) && cuadros < 60 * 40) {
            zen.cuadro()
            normal.cuadro()
            cuadros++
        }
        zen.partida.orbes.habilitados = true
        normal.partida.orbes.habilitados = true
        repeat(60 * 150) {
            zen.cuadro()
            normal.cuadro()
            assertEquals(0, zen.partida.puntos)
            assertEquals(Partida.VERTICES_INICIALES, zen.partida.vertices)
            assertEquals(0, zen.partida.grietas)
            assertFalse(zen.partida.efectos.alguno)
            assertTrue(zen.partida.fase != FaseDePartida.TERMINADA)
        }
        assertFalse(zen.efectoVisto)
        assertTrue("el testigo no recibio nada", normal.partida.vertices < Partida.VERTICES_INICIALES || normal.partida.fase == FaseDePartida.TERMINADA || normal.efectoVisto)
        assertTrue(zen.partida.orbes.disparosTotales > 0)
    }

    @Test fun `en zen los puntos se quedan en cero aunque se sumen y se pueden reiniciar`() {
        val c = Corrida(true)
        repeat(60 * 60) { c.cuadro() }
        assertEquals(0, c.partida.puntos)
        c.partida.reiniciar()
        assertEquals(0, c.partida.puntos)
    }

    @Test fun `en la ola los orbes tambien atacan y respetan el techo y el suelo`() {
        val c = Corrida(true)
        var cuadros = 0
        while (c.partida.fase != FaseDePartida.JUGANDO && cuadros < 60 * 40) {
            c.cuadro()
            cuadros++
        }
        c.partida.orbes.habilitados = true
        var vueltas = 0
        while (!c.partida.modo.enOla && vueltas < 4) {
            c.partida.modo.forzarCambio()
            var n = 0
            while (c.partida.modo.transitando && n < 60 * 4) {
                c.cuadro()
                n++
            }
            vueltas++
        }
        assertTrue(c.partida.modo.enOla)
        val antes = c.partida.orbes.disparosTotales
        var orbesVistos = 0
        repeat(60 * 90) {
            c.cuadro()
            if (!c.partida.modo.enOla) return@repeat
            val o = c.partida.orbes
            for (i in 0 until o.cantidadDeOrbes) {
                orbesVistos++
                val x = o.xDelOrbe(i)
                if (c.mundo.perfil.cantidad > 1) {
                    assertTrue(o.yDelOrbe(i) >= c.mundo.perfil.sueloEn(x) - 1e-3f)
                    assertTrue(o.yDelOrbe(i) <= c.mundo.perfil.techoEn(x) + 1e-3f)
                }
            }
        }
        assertTrue(orbesVistos > 0)
        assertTrue(c.partida.orbes.disparosTotales > antes)
    }
}
