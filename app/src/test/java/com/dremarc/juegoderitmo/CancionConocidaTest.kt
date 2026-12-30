package com.dremarc.juegoderitmo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CancionConocidaTest {
    private class FuenteFalsa(lista: List<Triple<Int, Int, Int>>) : FuenteDeNotasGuardadas {
        val notas = lista.sortedBy { it.first }
        override var activa = true
        override val desfaseMs = 0
        override fun entre(desdeMs: Long, horizonteMs: Long, tiempos: IntArray, teclas: ByteArray): Int {
            var n = 0
            for ((t, k, _) in notas) {
                if (t < desdeMs || t >= desdeMs + horizonteMs) continue
                if (n >= tiempos.size || n >= teclas.size) break
                tiempos[n] = t
                teclas[n] = k.toByte()
                n++
            }
            return n
        }
    }

    private class Banco(val fuente: FuenteFalsa, val retraso: Double = 0.0) {
        val mundo = MundoLateral()
        val partida = Partida(mundo).also {
            it.conPortal = false
            it.retrasoMs = retraso
            it.modo.empezarEn(Escena.PRIMERA_PERSONA)
            it.guardadas = fuente
            it.ofertaAutomatica = false
        }
        val g = BooleanArray(3)
        var pos = 0.0
        var espectro = ESPECTRO
        val vistas = HashMap<Long, Int>()
        val teclasVistas = BooleanArray(3)

        fun cuadro() {
            pos += 1000.0 * DT
            mundo.avanzar(DT, true, 40f, espectro[0], espectro[espectro.size - 1], espectro, false, 0.7f)
            partida.posicionDeLaCancionMs = pos.toLong()
            partida.avanzar(DT, true, 0f, false, espectro, 0f, false, g)
            val p = partida
            for (i in 0 until p.cantidadDeNotasCayendo) {
                val k = p.teclaDeNotaCayendo(i)
                teclasVistas[k] = true
                vistas[k * 10_000_000L + p.objetivoDeNotaCayendoMs(i).toLong() / 20] = 1
            }
        }
    }

    private fun tresTeclas(segundos: Int, pasoMs: Int): List<Triple<Int, Int, Int>> {
        val notas = ArrayList<Triple<Int, Int, Int>>()
        var t = 2000
        var i = 0
        while (t < segundos * 1000) {
            val k = ((t / TeclasDeMemoria.SEGMENTO_MS) % 3).let { if (i % 5 == 0) (it + 1) % 3 else it }
            notas.add(Triple(t, k, 0))
            t += pasoMs
            i++
        }
        return notas
    }

    @Test fun `con la cancion conocida la calma dura un segundo y no cinco`() {
        val b = Banco(FuenteFalsa(tresTeclas(60, 600)))
        var cuadros = 0
        while (b.partida.fase != FaseDePartida.JUGANDO && cuadros < 60 * 30) {
            b.cuadro()
            cuadros++
        }
        assertEquals(FaseDePartida.JUGANDO, b.partida.fase)
        println("SIM calma con cancion conocida ${cuadros * 1000 / 60} ms")
        assertTrue("cuadros $cuadros", cuadros <= 75)
    }

    @Test fun `sin cancion conocida la calma sigue siendo larga`() {
        val f = FuenteFalsa(tresTeclas(60, 600))
        f.activa = false
        val b = Banco(f)
        var cuadros = 0
        while (b.partida.fase != FaseDePartida.JUGANDO && cuadros < 60 * 30) {
            b.cuadro()
            cuadros++
        }
        assertTrue("cuadros $cuadros", cuadros >= 60 * 4 - 5)
    }

    @Test fun `una cancion conocida lanza notas de las tres teclas y desbloquea los medios`() {
        val b = Banco(FuenteFalsa(tresTeclas(90, 450)))
        var primeraNota = -1
        for (c in 0 until 60 * 30) {
            b.cuadro()
            if (primeraNota < 0 && b.partida.cantidadDeNotasCayendo > 0) primeraNota = c
        }
        println("SIM primera nota a los ${primeraNota * 1000 / 60} ms")
        assertTrue("primera $primeraNota", primeraNota in 0..60 * 4)
        assertEquals(3, b.partida.carrilesActivos)
        for (k in 0 until 3) assertTrue("tecla $k", b.teclasVistas[k])
        assertEquals(Partida.FUENTE_GUARDADAS, b.partida.fuenteDeLasCaidas)
    }

    @Test fun `solo una tecla tiene notas en pantalla lejos de los cambios de tramo`() {
        val b = Banco(FuenteFalsa(tresTeclas(90, 450)))
        var mezclas = 0
        var cuadros = 0
        for (c in 0 until 60 * 60) {
            b.cuadro()
            val p = b.partida
            if (p.fase != FaseDePartida.JUGANDO) continue
            val k = HashSet<Int>()
            for (i in 0 until p.cantidadDeNotasCayendo) k.add(p.teclaDeNotaCayendo(i))
            cuadros++
            if (k.size > 1) mezclas++
        }
        println("SIM cuadros con dos teclas $mezclas de $cuadros")
        assertTrue(mezclas < cuadros * 2 / 3)
    }

    @Test fun `notas rapidas de una misma tecla no se pierden por la regla de trescientos milisegundos`() {
        val notas = ArrayList<Triple<Int, Int, Int>>()
        var t = 2000
        while (t < 40_000) {
            notas.add(Triple(t, 2, 0))
            t += 150
        }
        val b = Banco(FuenteFalsa(notas))
        var maxCaen = 0
        repeat(60 * 25) {
            b.cuadro()
            if (b.partida.cantidadDeNotasCayendo > maxCaen) maxCaen = b.partida.cantidadDeNotasCayendo
        }
        println("SIM maximo de notas cayendo a la vez $maxCaen")
        assertTrue("max $maxCaen", maxCaen >= 6)
    }

    private fun jugarTocando(adelantoMs: Double, cuadros: Int): IntArray {
        val b = Banco(FuenteFalsa(tresTeclas(120, 700)))
        var perfectos = 0
        var greats = 0
        var bads = 0
        val tocadas = HashSet<Long>()
        repeat(cuadros) {
            b.cuadro()
            val p = b.partida
            if (p.fase == FaseDePartida.JUGANDO) {
                for (i in 0 until p.cantidadDeNotasCayendo) {
                    if (p.estadoDeNotaCayendo(i) == Partida.TOCADA) continue
                    val k = p.teclaDeNotaCayendo(i)
                    val clave = k * 10_000_000L + p.objetivoDeNotaCayendoMs(i).toLong() / 20
                    if (p.objetivoDeNotaCayendoMs(i) - p.tiempoMs <= adelantoMs && tocadas.add(clave)) {
                        when (p.tocarNota(k)) {
                            Acierto.PERFECTO -> perfectos++
                            Acierto.BIEN -> greats++
                            else -> bads++
                        }
                        break
                    }
                }
            }
        }
        return intArrayOf(perfectos, greats, bads)
    }

    @Test fun `tocar a tiempo da Perfecto y tocar tarde dentro de 230 ms da Great`() {
        val aTiempo = jugarTocando(0.0, 60 * 40)
        println("SIM a tiempo perfectos ${aTiempo[0]} greats ${aTiempo[1]} otros ${aTiempo[2]}")
        assertTrue(aTiempo[0] >= 10)
        val tarde = jugarTocando(-120.0, 60 * 40)
        println("SIM 120ms tarde perfectos ${tarde[0]} greats ${tarde[1]} otros ${tarde[2]}")
        assertTrue(tarde[1] >= 10)
        assertEquals(0, tarde[0])
        assertEquals(0, tarde[2])
    }

    @Test fun `una nota guardada sin tocar vive hasta la ventana Great`() {
        val b = Banco(FuenteFalsa(listOf(Triple(10_000, 2, 0))))
        var vivaTarde = false
        var murio = false
        for (c in 0 until 60 * 14) {
            b.cuadro()
            val p = b.partida
            val faltan = 10_000 - b.pos
            if (faltan < -100.0 && faltan > -220.0 && p.cantidadDeNotasCayendo > 0) vivaTarde = true
            if (faltan < -300.0 && p.cantidadDeNotasCayendo == 0) murio = true
        }
        assertTrue(vivaTarde)
        assertTrue(murio)
    }

    @Test fun `al reiniciar se borran las caidas retiradas`() {
        val b = Banco(FuenteFalsa(tresTeclas(60, 600)))
        repeat(60 * 20) { b.cuadro() }
        assertTrue("retiradas ${b.partida.caidasRetiradas}", b.partida.caidasRetiradas > 0)
        b.partida.reiniciar()
        assertEquals(0, b.partida.caidasRetiradas)
    }

    private fun intensa(segundos: Int, pasoMs: Int): List<Triple<Int, Int, Int>> {
        val notas = ArrayList<Triple<Int, Int, Int>>()
        var t = 2000
        while (t < segundos * 1000) {
            for (k in 0 until 3) notas.add(Triple(t + k * 10, k, 0))
            t += pasoMs
        }
        return notas
    }

    @Test fun `una seccion intensa deja caer notas de varias teclas a la vez`() {
        val b = Banco(FuenteFalsa(intensa(60, 500)))
        var maxTeclas = 0
        repeat(60 * 40) {
            b.cuadro()
            val p = b.partida
            if (p.fase == FaseDePartida.JUGANDO) {
                val k = HashSet<Int>()
                for (i in 0 until p.cantidadDeNotasCayendo) k.add(p.teclaDeNotaCayendo(i))
                if (k.size > maxTeclas) maxTeclas = k.size
            }
        }
        println("SIM maximo de teclas con notas a la vez $maxTeclas")
        assertTrue("teclas $maxTeclas", maxTeclas >= 2)
    }

    @Test fun `dos notas de teclas distintas a la vez se juzgan cada una en su carril y dan una palabra por carril`() {
        val b = Banco(FuenteFalsa(intensa(60, 500)))
        var verificado = false
        for (c in 0 until 60 * 40) {
            b.cuadro()
            val p = b.partida
            if (p.fase != FaseDePartida.JUGANDO || verificado) continue
            var a = -1
            var z = -1
            for (i in 0 until p.cantidadDeNotasCayendo) {
                if (p.estadoDeNotaCayendo(i) == Partida.TOCADA) continue
                for (j in 0 until p.cantidadDeNotasCayendo) {
                    if (i == j || p.estadoDeNotaCayendo(j) == Partida.TOCADA) continue
                    if (p.teclaDeNotaCayendo(i) < p.teclaDeNotaCayendo(j) && kotlin.math.abs(p.objetivoDeNotaCayendoMs(i) - p.objetivoDeNotaCayendoMs(j)) < 40.0 && kotlin.math.abs(p.objetivoDeNotaCayendoMs(i) - p.tiempoMs) < 20.0) {
                        a = p.teclaDeNotaCayendo(i)
                        z = p.teclaDeNotaCayendo(j)
                    }
                }
            }
            if (a < 0) continue
            val ra = p.tocarNota(a)
            val rz = p.tocarNota(z)
            assertTrue(ra != Acierto.NADA)
            assertTrue(rz != Acierto.NADA)
            b.cuadro()
            assertTrue(p.aciertoDelCarrilAhora[a] != Acierto.NADA)
            assertTrue(p.aciertoDelCarrilAhora[z] != Acierto.NADA)
            val otra = 3 - a - z
            assertEquals(Acierto.NADA, p.aciertoDelCarrilAhora[otra])
            assertEquals(2, p.aciertoDelCarrilAhora.count { it != Acierto.NADA })
            verificado = true
        }
        assertTrue(verificado)
    }

    @Test fun `un toque en una tecla sin nota cae como huerfano y marca fallo solo en su carril`() {
        val b = Banco(FuenteFalsa(listOf(Triple(10_000, 2, 0))))
        b.espectro = FloatArray(ESPECTRO.size)
        repeat(60 * 3) { b.cuadro() }
        b.partida.tocarNota(0)
        var falloEn0 = false
        var falloEnOtra = false
        repeat(60) {
            b.cuadro()
            if (b.partida.falloDelCarrilAhora[0]) falloEn0 = true
            if (b.partida.falloDelCarrilAhora[1] || b.partida.falloDelCarrilAhora[2]) falloEnOtra = true
            assertEquals(0, b.partida.aciertoDelCarrilAhora.count { it != Acierto.NADA })
        }
        assertTrue(falloEn0)
        assertFalse(falloEnOtra)
    }

    @Test fun `las ventanas en milisegundos`() {
        val p = Partida(MundoLateral())
        assertEquals(230.0, p.ventanaGreatMs, 0.0)
        assertEquals(50.0, p.ventanaCompletaDeCaidaMs(), 0.001)
        assertFalse(p.ventanaCompletaDeCaidaMs() >= p.ventanaGreatMs)
    }
}
