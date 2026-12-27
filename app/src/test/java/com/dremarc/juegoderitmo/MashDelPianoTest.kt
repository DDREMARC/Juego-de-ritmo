package com.dremarc.juegoderitmo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MashDelPianoTest {
    private val SALUD_INICIAL = 0.51f

    private class Resultado(val muerteS: Double, val salud: Float)

    private fun machacar(intervaloMs: Int, carriles: List<Int>, irregular: Boolean, bajo: Boolean, semilla: Int, maximoS: Int): Resultado {
        val espectro = if (bajo) FloatArray(DetectorDeGolpes.PUNTOS_DE_ESPECTRO) { 0.2f } else ESPECTRO
        val e = Escena2(irregular = irregular, espectro = espectro, inicioDeCancionMs = semilla * 37.0)
        e.tocando = false
        e.hastaJugando()
        val inicio = e.partida.tiempoMs
        var proximo = e.partida.tiempoMs + semilla * 11.0
        var cuadros = 0
        while (cuadros < maximoS * 60 && e.partida.fase == FaseDePartida.JUGANDO) {
            e.cuadro()
            cuadros++
            if (cuadros % 600 == 0) e.partida.modo.quedarseAqui()
            if (e.partida.tiempoMs >= proximo) {
                proximo = e.partida.tiempoMs + intervaloMs
                for (c in carriles) e.partida.tocarNota(c)
            }
        }
        val muerte = if (e.partida.fase == FaseDePartida.TERMINADA) (e.partida.tiempoMs - inicio) / 1000.0 else -1.0
        return Resultado(muerte, e.partida.salud)
    }

    private fun comprobar(intervaloMs: Int, carriles: List<Int>, irregular: Boolean, bajo: Boolean, vivos: ArrayList<String>) {
        for (semilla in 1..5) {
            val r = machacar(intervaloMs, carriles, irregular, bajo, semilla, 180)
            println("MASH cada $intervaloMs carriles $carriles irregular $irregular bajo $bajo semilla $semilla muerte ${r.muerteS} salud ${r.salud}")
            if (r.muerteS !in 1.0..90.0 && !(bajo && r.salud <= SALUD_INICIAL)) vivos.add("cada $intervaloMs carriles $carriles semilla $semilla muerte ${r.muerteS} salud ${r.salud}")
        }
    }

    @Test fun `una tecla sin parar no mantiene vivo en una cancion irregular`() {
        val vivos = ArrayList<String>()
        for (iv in listOf(83, 133, 200, 300, 400)) comprobar(iv, listOf(0), true, false, vivos)
        assertTrue("$vivos", vivos.isEmpty())
    }

    @Test fun `una tecla sin parar no mantiene vivo en una cancion sostenida y baja`() {
        val vivos = ArrayList<String>()
        for (iv in listOf(83, 133, 200, 300, 400)) comprobar(iv, listOf(0), false, true, vivos)
        assertTrue("$vivos", vivos.isEmpty())
    }

    @Test fun `dos teclas a la vez no mantienen vivo`() {
        val vivos = ArrayList<String>()
        comprobar(183, listOf(0, 2), true, false, vivos)
        comprobar(183, listOf(0, 2), false, true, vivos)
        assertTrue("$vivos", vivos.isEmpty())
    }

    private fun correrEnElPiano(e: Escena2, segundos: Float) {
        repeat((segundos * 60).toInt()) {
            e.partida.modo.quedarseAqui()
            e.cuadro()
        }
    }

    private fun campo(e: Partida, nombre: String, valor: Any) {
        val f = Partida::class.java.getDeclaredField(nombre)
        f.isAccessible = true
        f.set(e, valor)
    }

    private fun metodo(e: Partida, nombre: String, vararg args: Any) {
        val m = Partida::class.java.declaredMethods.first { it.name == nombre }
        m.isAccessible = true
        m.invoke(e, *args.take(m.parameterCount).toTypedArray())
    }

    @Test fun `un fallo con invulnerabilidad nunca sube la vida`() {
        val e = Escena2(irregular = true)
        e.tocando = false
        e.hastaJugando()
        val p = e.partida
        campo(p, "vertices", 5)
        campo(p, "grietas", 2)
        campo(p, "curacionParcial", 0.75f)
        metodo(p, "agrietar")
        assertTrue(p.invulnerable)
        val tras = p.salud
        metodo(p, "curar", 0.5f, true)
        val curada = p.salud
        assertTrue(curada > tras)
        correrEnElPiano(e, 1f)
        assertTrue(p.invulnerable)
        val antes = p.salud
        val vertices = p.vertices
        campo(p, "ultimaGrietaMs", Double.NEGATIVE_INFINITY)
        metodo(p, "agrietar")
        assertTrue("antes $antes despues ${p.salud}", p.salud <= antes)
        assertEquals(vertices, p.vertices)
        for (i in 0 until 6) {
            campo(p, "ultimaGrietaMs", Double.NEGATIVE_INFINITY)
            val s = p.salud
            metodo(p, "agrietar")
            assertTrue("fallo $i subio de $s a ${p.salud}", p.salud <= s)
        }
    }

    @Test fun `un acierto de oido y uno que cae en el mismo cuadro publican el que cae`() {
        val e = Escena2()
        e.hastaJugando()
        correrEnElPiano(e, 25f)
        e.tocando = false
        val p = e.partida
        var listo = false
        var cuadros = 0
        while (!listo && cuadros < 1200) {
            for (i in 0 until p.cantidadDeNotasCayendo) {
                val estado = p.estadoDeNotaCayendo(i)
                if (listo || (estado != NotaPredicha.PENDIENTE && estado != NotaPredicha.CONFIRMADA) || p.teclaDeNotaCayendo(i) != 0) continue
                if (p.tiempoMs < p.objetivoDeNotaCayendoMs(i) - 5.0) continue
                p.notas.agregar(2, p.tiempoMs)
                val oido = p.tocarNota(2)
                val cae = p.tocarNota(0)
                assertTrue(oido != Acierto.NADA)
                assertTrue(cae != Acierto.NADA)
                listo = true
            }
            e.partida.modo.quedarseAqui()
            if (!listo) e.cuadro()
            cuadros++
        }
        assertTrue(listo)
        e.cuadro()
        assertEquals(0, p.carrilDelAciertoAhora)
        assertFalse(p.aciertoDeOidoAhora)
    }

    @Test fun `un toque muy adelantado sobre una nota que cae con retraso no paga dos veces`() {
        for (retraso in listOf(120.0, 150.0, 200.0)) {
            for (adelanto in listOf(240.0, 280.0, 320.0)) {
                val e = Escena2(periodoMs = 750.0, retraso = retraso, espectro = FloatArray(DetectorDeGolpes.PUNTOS_DE_ESPECTRO) { 0.03f })
                e.hastaJugando()
                correrEnElPiano(e, 25f)
                e.tocando = false
                val p = e.partida
                val vistas = HashSet<Long>()
                var oidos = 0
                var aciertos = 0
                repeat(60 * 20) {
                    for (i in 0 until p.cantidadDeNotasCayendo) {
                        val o = p.objetivoDeNotaCayendoMs(i)
                        if (p.estadoDeNotaCayendo(i) != NotaPredicha.PENDIENTE || p.tiempoMs < o - adelanto) continue
                        if (vistas.add((o / 200).toLong())) {
                            p.tocarNota(0)
                            break
                        }
                    }
                    p.modo.quedarseAqui()
                    e.cuadro()
                    if (p.aciertoDeNotaAhora != Acierto.NADA) {
                        aciertos++
                        if (p.aciertoDeOidoAhora) oidos++
                    }
                }
                assertEquals("retraso $retraso adelanto $adelanto aciertos $aciertos", 0, oidos)
                assertTrue("retraso $retraso adelanto $adelanto toques ${vistas.size}", vistas.size >= 10)
            }
        }
    }
}
