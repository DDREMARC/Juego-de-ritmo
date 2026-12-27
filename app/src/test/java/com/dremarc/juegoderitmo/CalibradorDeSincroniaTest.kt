package com.dremarc.juegoderitmo

import java.util.Random
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CalibradorDeSincroniaTest {
    private val periodo = 500.0

    private fun alimentar(
        c: CalibradorDeSincronia,
        offset: Double,
        jitter: Double,
        actual: Int = 250,
        semilla: Long = 1,
        retrasoDeteccion: Double = 0.0,
        toques: Int = 16,
        golpes: Int = 40
    ) {
        val r = Random(semilla)
        for (i in 0 until golpes) {
            val d = if (retrasoDeteccion > 0) r.nextDouble() * retrasoDeteccion else 0.0
            c.hit(i * periodo + d)
        }
        c.start(actual)
        for (i in 10 until 10 + toques) {
            val j = (r.nextDouble() * 2 - 1) * jitter
            c.tap(i * periodo + offset + j)
        }
    }

    @Test
    fun recuperaElOffsetConocido() {
        for (offset in doubleArrayOf(0.0, 80.0, -30.0, 150.0)) {
            val c = CalibradorDeSincronia()
            alimentar(c, offset, 15.0, semilla = offset.toLong() + 7)
            assertEquals(CalibradorDeSincronia.Estado.DONE, c.estado)
            assertEquals(offset, c.medianOffsetMs, 15.0)
            assertEquals(offset, c.trimmedMeanMs, 15.0)
            assertEquals(16, c.validTaps)
        }
    }

    @Test
    fun signoLatenciaSubestimadaHaceCrecerElRetraso() {
        val c = CalibradorDeSincronia()
        alimentar(c, 100.0, 0.0, actual = 200)
        assertEquals(CalibradorDeSincronia.Estado.DONE, c.estado)
        assertEquals(300, c.proposedMs)
        val d = CalibradorDeSincronia()
        alimentar(d, -60.0, 0.0, actual = 300)
        assertEquals(240, d.proposedMs)
    }

    @Test
    fun toleraTresToquesAtipicos() {
        val c = CalibradorDeSincronia()
        val r = Random(5)
        for (i in 0 until 40) c.hit(i * periodo)
        c.start(100)
        for (i in 10 until 26) {
            val atipico = i == 12 || i == 17 || i == 22
            val t = if (atipico) i * periodo + 250.0 + r.nextDouble() * 50 else i * periodo + 60.0 + (r.nextDouble() * 2 - 1) * 10
            c.tap(t)
        }
        assertEquals(CalibradorDeSincronia.Estado.DONE, c.estado)
        assertEquals(60.0, c.medianOffsetMs, 15.0)
        assertEquals(60.0, c.trimmedMeanMs, 15.0)
    }

    @Test
    fun pocosGolpesEsSinRitmo() {
        val c = CalibradorDeSincronia()
        for (i in 0 until 3) c.hit(i * periodo)
        c.start(100)
        for (i in 0 until 16) c.tap(i * periodo)
        assertEquals(CalibradorDeSincronia.Estado.FAILED, c.estado)
        assertEquals(CalibradorDeSincronia.Motivo.NO_RHYTHM, c.motivo)
    }

    @Test
    fun toquesLejosDeGolpesSonPocos() {
        val c = CalibradorDeSincronia()
        for (i in 0 until 12) c.hit(i * periodo)
        c.start(100)
        for (i in 0 until CalibradorDeSincronia.MAXIMO_DE_TOQUES) c.tap(20000.0 + i * periodo)
        assertEquals(CalibradorDeSincronia.Estado.FAILED, c.estado)
        assertEquals(CalibradorDeSincronia.Motivo.TOO_FEW, c.motivo)
    }

    @Test
    fun toquesAlAzarSonMuyDispersos() {
        val c = CalibradorDeSincronia()
        val r = Random(11)
        for (i in 0 until 40) c.hit(i * periodo)
        c.start(100)
        var t = 5000.0
        for (i in 0 until CalibradorDeSincronia.MAXIMO_DE_TOQUES) {
            t += 150.0 + r.nextDouble() * 500.0
            c.tap(t)
        }
        assertEquals(CalibradorDeSincronia.Estado.FAILED, c.estado)
        assertEquals(CalibradorDeSincronia.Motivo.TOO_SPREAD, c.motivo)
    }

    private fun alimentarLento(c: CalibradorDeSincronia, offset: Double, actual: Int) {
        for (i in 0 until 28) c.hit(i * 1000.0)
        c.start(actual)
        for (i in 10 until 26) c.tap(i * 1000.0 + offset)
    }

    @Test
    fun unResultadoFueraDe0A600FallaEnVezDeRecortarse() {
        val a = CalibradorDeSincronia()
        alimentarLento(a, 200.0, 500)
        assertEquals(CalibradorDeSincronia.Estado.FAILED, a.estado)
        assertEquals(CalibradorDeSincronia.Motivo.OUT_OF_RANGE, a.motivo)
        val b = CalibradorDeSincronia()
        alimentarLento(b, -200.0, 50)
        assertEquals(CalibradorDeSincronia.Estado.FAILED, b.estado)
        assertEquals(CalibradorDeSincronia.Motivo.OUT_OF_RANGE, b.motivo)
    }

    private fun medir(c: CalibradorDeSincronia, periodoDeGolpes: Double, retrasoReal: Double, actual: Int = 30) {
        var t = 0.0
        while (t < 15000.0) {
            c.hit(t)
            t += periodoDeGolpes
        }
        c.start(actual)
        for (i in 10 until 26) c.tap(i * periodo + retrasoReal - actual)
    }

    @Test
    fun golpesCadaMediaSegundoDanElRetrasoRealONada() {
        for (real in doubleArrayOf(180.0, 230.0, 330.0)) {
            val c = CalibradorDeSincronia()
            medir(c, 500.0, real)
            assertEquals("real $real ${c.motivo}", CalibradorDeSincronia.Estado.DONE, c.estado)
            assertEquals(real, c.proposedMs.toDouble(), 10.0)
        }
    }

    @Test
    fun unRetrasoPequenoConUnAliasDentroDeRangoEsAmbiguo() {
        val c = CalibradorDeSincronia()
        medir(c, 500.0, 100.0)
        assertEquals(CalibradorDeSincronia.Estado.FAILED, c.estado)
        assertEquals(CalibradorDeSincronia.Motivo.CANCION_RAPIDA, c.motivo)
    }

    @Test
    fun golpesMasRapidosQueLosToquesSonAmbiguosYFallan() {
        for (periodoDeGolpes in doubleArrayOf(125.0, 250.0)) {
            for (real in doubleArrayOf(100.0, 180.0, 230.0, 330.0)) {
                val c = CalibradorDeSincronia()
                medir(c, periodoDeGolpes, real)
                assertEquals("golpes $periodoDeGolpes real $real", CalibradorDeSincronia.Estado.FAILED, c.estado)
                assertEquals(CalibradorDeSincronia.Motivo.AMBIGUOUS, c.motivo)
            }
        }
    }

    @Test
    fun nuncaDaUnValorSeguroEquivocado() {
        for (periodoDeGolpes in doubleArrayOf(125.0, 250.0, 500.0)) {
            for (real in doubleArrayOf(100.0, 180.0, 230.0, 330.0)) {
                val c = CalibradorDeSincronia()
                medir(c, periodoDeGolpes, real)
                if (c.estado == CalibradorDeSincronia.Estado.DONE) assertEquals(real, c.proposedMs.toDouble(), 10.0)
            }
        }
    }

    @Test
    fun invalidarDejaElResultadoEnFallo() {
        val c = CalibradorDeSincronia()
        alimentar(c, 80.0, 5.0)
        assertEquals(CalibradorDeSincronia.Estado.DONE, c.estado)
        c.invalidar()
        assertEquals(CalibradorDeSincronia.Estado.FAILED, c.estado)
        assertEquals(CalibradorDeSincronia.Motivo.CHANGED, c.motivo)
    }

    @Test
    fun reiniciarVuelveAIdleYSePuedeRepetir() {
        val c = CalibradorDeSincronia()
        alimentar(c, 80.0, 5.0)
        assertEquals(CalibradorDeSincronia.Estado.DONE, c.estado)
        c.reiniciar()
        assertEquals(CalibradorDeSincronia.Estado.IDLE, c.estado)
        assertEquals(0, c.toques)
        c.tap(1000.0)
        assertEquals(0, c.toques)
        alimentar(c, -30.0, 5.0)
        assertEquals(CalibradorDeSincronia.Estado.DONE, c.estado)
        assertEquals(-30.0, c.medianOffsetMs, 15.0)
    }

    @Test
    fun cuentaToquesMientrasReune() {
        val c = CalibradorDeSincronia()
        for (i in 0 until 40) c.hit(i * periodo)
        c.start(100)
        assertEquals(CalibradorDeSincronia.Estado.COLLECTING, c.estado)
        for (i in 0 until 5) c.tap(5000.0 + i * periodo)
        assertEquals(5, c.toques)
        assertEquals(CalibradorDeSincronia.Estado.COLLECTING, c.estado)
    }

    @Test
    fun detectorConDemoraIrregular() {
        val c = CalibradorDeSincronia()
        alimentar(c, 90.0, 10.0, retrasoDeteccion = 40.0, semilla = 3)
        assertEquals(CalibradorDeSincronia.Estado.DONE, c.estado)
        assertTrue(abs(c.medianOffsetMs - 70.0) < 30.0)
        assertTrue(c.spreadMs < CalibradorDeSincronia.MAXIMA_DISPERSION_MS)
    }

    private class Golpe(val t: Double, val graves: Boolean)

    private class Evento(val t: Double, val golpe: Golpe?, val toque: Boolean, val marca: Double = t)

    private fun cancionDeBongos(r: Random, duracion: Double): List<Golpe> {
        val l = ArrayList<Golpe>()
        var base = 0.0
        while (base < duracion) {
            l.add(Golpe(base, true))
            l.add(Golpe(base + 1000.0, true))
            if (r.nextDouble() < 0.5) l.add(Golpe(base + 1250.0, true))
            if (r.nextDouble() < 0.3) l.add(Golpe(base + 1500.0, true))
            base += 2000.0
        }
        var h = 0.0
        while (h < duracion) {
            if (h % 500.0 != 0.0) l.add(Golpe(h, false))
            h += 125.0
        }
        return l
    }

    private fun cancionDePulso(duracion: Double, conBandera: Boolean): List<Golpe> {
        val l = ArrayList<Golpe>()
        var h = 0.0
        while (h < duracion) {
            if (h % 500.0 == 0.0) l.add(Golpe(h, conBandera)) else l.add(Golpe(h, false))
            h += 125.0
        }
        return l
    }

    private fun simular(
        cancion: List<Golpe>,
        real: Double,
        actual: Int,
        r: Random,
        jitter: Double = 20.0,
        intervalo: Double = 500.0,
        cambioA: Double = Double.NaN,
        atipicos: Int = 0
    ): CalibradorDeSincronia {
        val eventos = ArrayList<Evento>()
        for (g in cancion) {
            val detectado = g.t + (r.nextDouble() * 2 - 1) * 8.0
            eventos.add(Evento(detectado, g, false, detectado + actual))
        }
        val primero = 3 + r.nextInt(3)
        for (k in 0 until CalibradorDeSincronia.MAXIMO_DE_TOQUES) {
            val retraso = if (!cambioA.isNaN() && k >= 8) cambioA else real
            val torpeza = if (k < atipicos * 5 && k % 5 == 2) (if (r.nextBoolean()) 1 else -1) * (150.0 + r.nextDouble() * 150.0) else 0.0
            eventos.add(Evento((primero + k) * intervalo + retraso + torpeza + (r.nextDouble() * 2 - 1) * jitter, null, true))
        }
        eventos.sortBy { it.t }
        val c = CalibradorDeSincronia()
        c.start(actual)
        for (e in eventos) {
            if (e.toque) c.tap(e.t) else c.hit(e.marca, e.golpe!!.graves)
            if (c.estado != CalibradorDeSincronia.Estado.COLLECTING) break
        }
        return c
    }

    private class Resultado(var hechos: Int = 0, var buenos: Int = 0, var malos: Int = 0, val motivos: IntArray = IntArray(CalibradorDeSincronia.Motivo.values().size))

    private fun medirMuchos(tipo: Int, semillas: Int = 200, intervalo: Double = 500.0, jitter: Double = 20.0, atipicos: Int = 0): Resultado {
        val reales = doubleArrayOf(100.0, 180.0, 230.0, 330.0)
        val res = Resultado()
        for (s in 0 until semillas) {
            val r = Random(1000L + s)
            val real = reales[s % 4]
            val actual = r.nextInt(401)
            val cancion = when (tipo) {
                0 -> cancionDeBongos(r, 40000.0)
                1 -> cancionDePulso(40000.0, true)
                else -> cancionDePulso(40000.0, false)
            }
            val c = simular(cancion, real, actual, r, jitter = jitter, intervalo = intervalo, atipicos = atipicos)
            res.motivos[c.motivo.ordinal]++
            if (c.estado == CalibradorDeSincronia.Estado.DONE) {
                res.hechos++
                if (abs(c.proposedMs - real) > 40.0) res.malos++ else res.buenos++
            }
        }
        return res
    }

    @Test
    fun bongosDanUnValorBuenoEnLaMayoriaYNuncaUnoMalo() {
        val res = medirMuchos(0)
        assertEquals(0, res.malos)
        assertTrue("buenos ${res.buenos}", res.buenos >= 90)
    }

    @Test
    fun pulsoFijoConHatsDensosConGravesBanderaNuncaDaUnValorMalo() {
        val res = medirMuchos(1)
        assertEquals(0, res.malos)
        assertTrue("buenos ${res.buenos}", res.buenos >= 80)
    }

    @Test
    fun pulsoFijoConHatsDensosSinBanderaFallaSinValorMalo() {
        val res = medirMuchos(2)
        assertEquals(0, res.malos)
    }

    @Test
    fun conToquesTorpesYMasJitterNuncaDaUnValorMalo() {
        for (tipo in 0..2) {
            val res = medirMuchos(tipo, jitter = 35.0, atipicos = 3)
            assertEquals(0, res.malos)
        }
    }

    @Test
    fun tocarCadaDosTiemposTambienFunciona() {
        val res = medirMuchos(0, intervalo = 1000.0)
        assertEquals(0, res.malos)
    }

    @Test
    fun siElRetrasoCambiaALaMitadFallaPorInconsistencia() {
        for (s in 0 until 20) {
            val r = Random(77L + s)
            val c = simular(cancionDeBongos(r, 40000.0), 150.0, 150, r, cambioA = 300.0)
            assertEquals(CalibradorDeSincronia.Estado.FAILED, c.estado)
            assertTrue("${c.motivo}", c.motivo == CalibradorDeSincronia.Motivo.INCONSISTENT || c.motivo == CalibradorDeSincronia.Motivo.TOO_SPREAD || c.motivo == CalibradorDeSincronia.Motivo.AMBIGUOUS || c.motivo == CalibradorDeSincronia.Motivo.TOO_FEW)
        }
    }

    @Test
    fun tocarCadaTresTiemposEsFueraDeTempo() {
        val c = CalibradorDeSincronia()
        for (i in 0 until 52) c.hit(i * 400.0, true)
        c.start(100)
        for (i in 0 until 16) c.tap(1200.0 + i * 1200.0 + 200.0)
        assertEquals(CalibradorDeSincronia.Estado.FAILED, c.estado)
        assertEquals(CalibradorDeSincronia.Motivo.OFF_BEAT, c.motivo)
    }

    @Test
    fun golpesDeGravesEscasosNoSeMezclanConLosDensos() {
        val c = CalibradorDeSincronia()
        var t = 0.0
        while (t < 15000.0) {
            c.hit(t, t % 500.0 == 0.0)
            t += 125.0
        }
        c.start(30)
        for (i in 10 until 26) c.tap(i * periodo + 280.0)
        assertEquals(CalibradorDeSincronia.Estado.DONE, c.estado)
        assertEquals(310.0, c.proposedMs.toDouble(), 10.0)
    }

    private class Escenario(val periodo: Double, val patron: (Int) -> Int, val cada: Int, val offset: Int = 0)

    private fun correrEscenario(e: Escenario, real: Double, actual: Int, r: Random, jitter: Double = 15.0, pista: Boolean = false): CalibradorDeSincronia {
        val eventos = ArrayList<Evento>()
        var i = 0
        while (i * e.periodo / 2 < 60000.0) {
            val t = i * e.periodo / 2 + (r.nextDouble() * 2 - 1) * 10.0
            val tipo = e.patron(i)
            if (tipo > 0) eventos.add(Evento(t, Golpe(t, tipo == 2), false, t + actual))
            i++
        }
        val inicio = 20 + e.offset
        for (k in 0 until CalibradorDeSincronia.MAXIMO_DE_TOQUES) {
            eventos.add(Evento((inicio + k * e.cada) * e.periodo + real + r.nextGaussian() * jitter, null, true))
        }
        eventos.sortBy { it.t }
        val c = CalibradorDeSincronia()
        if (pista) c.fijarTempo(e.periodo)
        c.start(actual)
        for (ev in eventos) {
            if (ev.toque) c.tap(ev.t) else c.hit(ev.marca, ev.golpe!!.graves)
            if (c.estado != CalibradorDeSincronia.Estado.COLLECTING) break
        }
        return c
    }

    private fun malos(e: Escenario, semillas: Int, pista: Boolean, realMin: Double = 40.0, realRango: Int = 260, actualCero: Boolean = false): Pair<Int, Int> {
        var hechos = 0
        var malos = 0
        for (s in 0 until semillas) {
            val r = Random(s.toLong())
            val real = realMin + r.nextInt(realRango)
            val actual = if (actualCero || s % 2 == 0) 0 else r.nextInt(301)
            val c = correrEscenario(e, real, actual, r, pista = pista)
            if (c.estado == CalibradorDeSincronia.Estado.DONE) {
                hechos++
                if (abs(c.proposedMs - real) > 40.0) malos++
            }
        }
        return hechos to malos
    }

    @Test
    fun tocarElContratiempoNuncaDaUnValorMalo() {
        for (beat in doubleArrayOf(333.0, 429.0, 500.0)) {
            val e = Escenario(beat, { i -> if (i % 4 == 0) 2 else if (i % 4 == 2) 1 else 0 }, 2, offset = 1)
            assertEquals("beat $beat con caja", 0, malos(e, 300, false).second)
            assertEquals("beat $beat con pista", 0, malos(e, 300, true).second)
        }
    }

    @Test
    fun bajoSincopadoNuncaDaUnValorMalo() {
        for (beat in doubleArrayOf(333.0, 375.0, 500.0)) {
            for (cada in 1..2) {
                val e = Escenario(beat, { i -> when (i % 8) { 0, 3, 4, 7 -> 2; 2, 6 -> 1; else -> 0 } }, cada)
                assertEquals("beat $beat cada $cada", 0, malos(e, 300, true).second)
            }
        }
    }

    @Test
    fun bombosEnCadaPulsoRapidoFallanConMotivoDeAliasYNuncaDanValorMalo() {
        for (bpm in intArrayOf(100, 110, 120, 125, 130, 140)) {
            val beat = 60000.0 / bpm
            for (cada in 1..2) {
                val e = Escenario(beat, { i -> if (i % 2 == 0) 2 else 0 }, cada)
                val res = malos(e, 150, false, realMin = 60.0, realRango = 60, actualCero = true)
                assertEquals("bpm $bpm cada $cada", 0, res.second)
            }
        }
        val c = correrEscenario(Escenario(500.0, { i -> if (i % 2 == 0) 2 else 0 }, 1), 80.0, 0, Random(4))
        assertEquals(CalibradorDeSincronia.Estado.FAILED, c.estado)
        assertEquals(CalibradorDeSincronia.Motivo.CANCION_RAPIDA, c.motivo)
    }

    @Test
    fun contarDeADosSoloSeSugiereSiPuedeAyudar() {
        for (bpm in intArrayOf(120, 140, 160)) {
            val beat = 60000.0 / bpm
            for (cada in 1..2) {
                for (s in 0 until 60) {
                    val r = Random(s.toLong())
                    val c = correrEscenario(Escenario(beat, { i -> if (i % 2 == 0) 2 else 0 }, cada), 40.0 + r.nextInt(60), 0, r)
                    assertTrue("bpm $bpm cada $cada ${c.motivo}", c.motivo != CalibradorDeSincronia.Motivo.ALIAS_DE_PULSO)
                }
            }
        }
    }

    @Test
    fun siHayBombosSoloCadaDosPulsosContarDeADosSiSeSugiere() {
        var alias = 0
        var raros = 0
        for (s in 0 until 60) {
            val r = Random(s.toLong())
            val c = correrEscenario(Escenario(500.0, { i -> if (i % 4 == 0) 2 else if (i % 2 == 0) 1 else 0 }, 1), 40.0 + r.nextInt(60), 0, r)
            if (c.estado == CalibradorDeSincronia.Estado.FAILED && c.motivo == CalibradorDeSincronia.Motivo.ALIAS_DE_PULSO) alias++
            if (c.motivo == CalibradorDeSincronia.Motivo.CANCION_RAPIDA) raros++
        }
        println("ALIAS $alias RAPIDA $raros")
        assertTrue("alias $alias", alias > 0)
        assertEquals(0, raros)
    }

    private fun malosSinPista(patron: (Int) -> Int, beat: Double, cada: Int, offset: Int, semillas: Int): Pair<Int, Int> =
        malos(Escenario(beat, patron, cada, offset), semillas, false)

    @Test
    fun contratiempoSoloConBomboSinPistaNuncaDaUnValorMalo() {
        for (beat in doubleArrayOf(333.0, 429.0, 500.0, 600.0)) {
            val res = malosSinPista({ i -> if (i % 4 == 0) 2 else 0 }, beat, 2, 1, 500)
            println("CONTRATIEMPO beat $beat hechos ${res.first} malos ${res.second}")
            assertEquals("beat $beat", 0, res.second)
        }
    }

    @Test
    fun tocarLosBombosSinPistaSigueDandoValorBueno() {
        for (beat in doubleArrayOf(333.0, 429.0, 500.0)) {
            val res = malosSinPista({ i -> if (i % 4 == 0) 2 else 0 }, beat, 2, 0, 200)
            println("EN BOMBO beat $beat hechos ${res.first} malos ${res.second}")
            assertEquals("beat $beat", 0, res.second)
            assertTrue("beat $beat hechos ${res.first}", res.first >= 150)
        }
    }

    @Test
    fun bajoSincopadoSinPistaNuncaDaUnValorMalo() {
        for (beat in doubleArrayOf(333.0, 375.0, 500.0)) {
            for (cada in 1..2) {
                val res = malosSinPista({ i -> when (i % 8) { 0, 3, 4, 7 -> 2; 2, 6 -> 1; else -> 0 } }, beat, cada, 0, 300)
                assertEquals("beat $beat cada $cada", 0, res.second)
            }
        }
    }

    @Test
    fun siElRetrasoActualYaEraUnAliasNoSeConfirmaConDone() {
        val c = correrEscenario(Escenario(500.0, { i -> if (i % 2 == 0) 2 else 0 }, 1), 100.0, 100, Random(9), jitter = 5.0)
        assertEquals(CalibradorDeSincronia.Estado.FAILED, c.estado)
        assertEquals(CalibradorDeSincronia.Motivo.SIN_CAMBIO, c.motivo)
    }

    @Test
    fun siElRetrasoActualYaEraBuenoSinAliasDaDone() {
        val c = correrEscenario(Escenario(500.0, { i -> if (i % 2 == 0) 2 else 0 }, 1), 250.0, 250, Random(9), jitter = 5.0)
        assertEquals(CalibradorDeSincronia.Estado.DONE, c.estado)
        assertEquals(250.0, c.proposedMs.toDouble(), 15.0)
    }

    @Test
    fun tablaDeCompletadoConJitterYRetrasosNuncaDaUnValorMalo() {
        val minimos = mapOf("0 15 180" to 250, "0 25 180" to 130, "0 35 180" to 40, "1 15 180" to 400, "1 25 180" to 350, "1 35 180" to 250)
        for (tipo in 0..1) for (jitter in doubleArrayOf(15.0, 25.0, 35.0)) for (real in doubleArrayOf(30.0, 180.0, 240.0)) {
            var buenos = 0
            var malos = 0
            for (s in 0 until 500) {
                val r = Random(9000L + s)
                val actual = r.nextInt(401)
                val cancion = if (tipo == 0) cancionDeBongos(r, 40000.0) else cancionDePulso(40000.0, true)
                val c = simular(cancion, real, actual, r, jitter = jitter)
                if (c.estado == CalibradorDeSincronia.Estado.DONE) {
                    if (abs(c.proposedMs - real) > 40.0) malos++ else buenos++
                }
            }
            println("TABLA ${if (tipo == 0) "bongos" else "pulso"} jitter $jitter real $real: buenos $buenos malos $malos fallidos ${500 - buenos - malos}")
            assertEquals("tipo $tipo jitter $jitter real $real", 0, malos)
            val minimo = minimos["$tipo ${jitter.toInt()} ${real.toInt()}"]
            if (minimo != null) assertTrue("tipo $tipo jitter $jitter real $real buenos $buenos", buenos >= minimo)
        }
    }

    private fun malosConBombos135(beat: Double, pista: Boolean, jitter: Double, tocarBombos: Boolean = false): Pair<Int, Int> {
        val e = Escenario(beat, { i -> if (i % 8 == 0 || i % 8 == 4 || i % 8 == 5) 2 else 0 }, 2, offset = if (tocarBombos) 0 else 1)
        var hechos = 0
        var malos = 0
        for (s in 0 until 500) {
            val r = Random(s.toLong())
            val real = 40.0 + r.nextInt(261)
            val actual = if (s % 2 == 0) 0 else r.nextInt(301)
            val c = correrEscenario(e, real, actual, r, jitter = jitter, pista = pista)
            if (c.estado == CalibradorDeSincronia.Estado.DONE) {
                hechos++
                if (abs(c.proposedMs - real) > 40.0) {
                    malos++
                    println("MAL s $s real $real actual $actual prop ${c.proposedMs} per ${c.periodoDeLaCancionMs}")
                }
            }
        }
        return hechos to malos
    }

    @Test
    fun bombosEnUnoTresYYDeTresTocandoDosYCuatroNuncaDanValorMalo() {
        var total = 0
        for (bpm in intArrayOf(85, 90, 95)) {
            for (jitter in doubleArrayOf(15.0, 25.0)) {
                for (pista in booleanArrayOf(false, true)) {
                    val res = malosConBombos135(60000.0 / bpm, pista, jitter)
                    println("BOMBOS135 bpm $bpm jitter $jitter pista $pista hechos ${res.first} malos ${res.second}")
                    total += res.second
                }
            }
        }
        assertEquals(0, total)
    }

    @Test
    fun bombosEnUnoTresYYDeTresTocandoLosBombosSigueDandoValorBueno() {
        for (bpm in intArrayOf(85, 90, 95)) {
            for (jitter in doubleArrayOf(15.0, 25.0)) {
                val res = malosConBombos135(60000.0 / bpm, false, jitter, tocarBombos = true)
                println("BOMBOS135EN bpm $bpm jitter $jitter hechos ${res.first} malos ${res.second}")
                assertEquals("bpm $bpm jitter $jitter", 0, res.second)
            }
        }
    }
}
