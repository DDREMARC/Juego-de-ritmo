package com.dremarc.juegoderitmo

import kotlin.math.abs
import kotlin.math.hypot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

private const val CUADRO = 1f / 60f
private const val ASPECTO = 2.2f
private const val JX = MundoLateral.X_JUGADOR

private fun lugarSeguro(s: Seguidor, yActual: Float): Float {
    val c = kotlin.math.cos(s.angulo)
    val sn = kotlin.math.sin(s.angulo)
    val dx = JX * ASPECTO - s.x * ASPECTO
    val margen = Seguidor.RADIO + Partida.R_JUGADOR + 0.05f
    var mejor = yActual
    var mejorDist = Float.MAX_VALUE
    var y = 0.08f
    while (y <= 0.92f) {
        val distancia = abs(dx * sn - (y - s.y) * c)
        if (distancia >= margen && abs(y - yActual) < mejorDist) {
            mejorDist = abs(y - yActual)
            mejor = y
        }
        y += 0.01f
    }
    return mejor
}

class SeguidorTest {
    @Test fun `aparece solo despues de esperar y entra desde fuera de la pantalla`() {
        val s = Seguidor()
        s.reiniciar(1f)
        repeat(30) { s.avanzar(CUADRO, ASPECTO, JX, 0.5f, 0f, false, true) }
        assertEquals(FaseDelSeguidor.AUSENTE, s.fase)
        repeat(60) { s.avanzar(CUADRO, ASPECTO, JX, 0.5f, 0f, false, true) }
        assertEquals(FaseDelSeguidor.SIGUIENDO, s.fase)
        assertFalse(s.dentroDePantalla())
        assertFalse(s.peligroso)
    }

    @Test fun `pedir de atras sube la probabilidad de entrar por la izquierda`() {
        var izquierdaAtras = 0
        var izquierdaDelante = 0
        for (vez in 0 until 200) {
            val atras = Seguidor(0x1234 + vez * 7919).apply { reiniciar(0f) }
            atras.avanzar(CUADRO, ASPECTO, JX, 0.5f, 0f, true, true)
            if (atras.borde == 2) izquierdaAtras++
            val delante = Seguidor(0x1234 + vez * 7919).apply { reiniciar(0f) }
            delante.avanzar(CUADRO, ASPECTO, JX, 0.5f, 0f, false, true)
            if (delante.borde == 2) izquierdaDelante++
        }
        assertTrue("atras $izquierdaAtras delante $izquierdaDelante", izquierdaAtras > izquierdaDelante)
    }

    @Test fun `no aparece si no se le deja aparecer`() {
        val s = Seguidor()
        s.reiniciar(0f)
        repeat(600) { s.avanzar(CUADRO, ASPECTO, JX, 0.5f, 0f, false, false) }
        assertEquals(FaseDelSeguidor.AUSENTE, s.fase)
    }

    @Test fun `gira con limite y ajusta el rumbo hacia el jugador`() {
        val s = Seguidor()
        s.reiniciar(0f)
        s.avanzar(CUADRO, ASPECTO, JX, 0.2f, 0f, false, true)
        var anterior = s.angulo
        var giroMaximo = 0f
        repeat(60) {
            s.avanzar(CUADRO, ASPECTO, JX, 0.2f, 0f, false, true)
            if (s.fase == FaseDelSeguidor.SIGUIENDO) {
                giroMaximo = maxOf(giroMaximo, abs(s.angulo - anterior))
                anterior = s.angulo
            }
        }
        assertTrue("giro $giroMaximo", giroMaximo <= Seguidor.GIRO_MAXIMO * CUADRO + 1e-4f)
        assertTrue(giroMaximo > 0f)
    }

    @Test fun `avisa antes de fijar su camino y despues va recto`() {
        val s = Seguidor()
        s.reiniciar(0f)
        var fases = ArrayList<FaseDelSeguidor>()
        var anguloEnAviso = Float.NaN
        var cambioDeRumbo = false
        var terminado = false
        repeat(60 * 10) {
            s.avanzar(CUADRO, ASPECTO, JX, 0.5f, 0.3f, false, true)
            if (terminado) return@repeat
            if (fases.isEmpty() || fases.last() != s.fase) fases.add(s.fase)
            if (s.fase == FaseDelSeguidor.AVISO && anguloEnAviso.isNaN()) anguloEnAviso = s.angulo
            if ((s.fase == FaseDelSeguidor.AVISO || s.fase == FaseDelSeguidor.FIJO) && abs(s.angulo - anguloEnAviso) > 1e-4f) cambioDeRumbo = true
            if (s.fase == FaseDelSeguidor.AUSENTE && fases.contains(FaseDelSeguidor.FIJO)) terminado = true
        }
        assertTrue("fases $fases", fases.containsAll(listOf(FaseDelSeguidor.SIGUIENDO, FaseDelSeguidor.AVISO, FaseDelSeguidor.FIJO)))
        assertTrue(fases.indexOf(FaseDelSeguidor.AVISO) < fases.indexOf(FaseDelSeguidor.FIJO))
        assertFalse(cambioDeRumbo)
    }

    @Test fun `si el jugador se queda quieto lo alcanza`() {
        for (intensidad in listOf(0f, 0.5f, 1f)) {
            val s = Seguidor()
            s.reiniciar(0f)
            var golpe = false
            var cuadros = 0
            while (!golpe && cuadros < 60 * 12) {
                s.avanzar(CUADRO, ASPECTO, JX, 0.5f, intensidad, false, true)
                golpe = s.golpeo(JX, 0.5f, ASPECTO, Partida.R_JUGADOR)
                cuadros++
            }
            assertTrue("intensidad $intensidad", golpe)
        }
    }

    @Test fun `un jugador que se aparta a tiempo siempre lo esquiva`() {
        for (intensidad in listOf(0f, 0.5f, 1f)) {
            for (altura in listOf(0.15f, 0.5f, 0.85f)) {
                for (atras in listOf(false, true)) {
                    val s = Seguidor()
                    s.reiniciar(0f)
                    var y = altura
                    var meta = altura
                    var golpes = 0
                    var avisos = 0
                    repeat(60 * 60) {
                        s.avanzar(CUADRO, ASPECTO, JX, y, intensidad, atras, true)
                        if (s.fase == FaseDelSeguidor.AVISO && s.segundosEnLaFase < CUADRO * 1.5f) {
                            avisos++
                            meta = lugarSeguro(s, y)
                        }
                        if (s.fase == FaseDelSeguidor.AVISO || s.fase == FaseDelSeguidor.FIJO) {
                            val paso = 0.9f * CUADRO
                            y = (y + (meta - y).coerceIn(-paso, paso)).coerceIn(0.08f, 0.92f)
                        }
                        if (s.golpeo(JX, y, ASPECTO, Partida.R_JUGADOR)) {
                            golpes++
                            s.deshacerse(intensidad)
                        }
                    }
                    assertTrue("sin avisos con intensidad $intensidad", avisos > 0)
                    assertEquals("intensidad $intensidad altura $altura atras $atras", 0, golpes)
                }
            }
        }
    }

    @Test fun `siempre hay un seguidor en escena y vuelve pronto despues de irse`() {
        val s = Seguidor()
        s.reiniciar(0f)
        var cuadrosAusente = 0
        var maximoAusente = 0
        var salidas = 0
        var estabaPresente = false
        repeat(60 * 120) {
            s.avanzar(CUADRO, ASPECTO, JX, 0.5f, 0.4f, it % 2 == 0, true)
            if (s.golpeo(JX, 0.5f, ASPECTO, Partida.R_JUGADOR)) s.deshacerse(0.4f)
            if (s.fase == FaseDelSeguidor.AUSENTE) {
                cuadrosAusente++
                if (estabaPresente) salidas++
                estabaPresente = false
            } else {
                maximoAusente = maxOf(maximoAusente, cuadrosAusente)
                cuadrosAusente = 0
                estabaPresente = true
            }
        }
        assertTrue("salidas $salidas", salidas >= 8)
        assertTrue("maximo ausente ${maximoAusente / 60f} s", maximoAusente / 60f <= Seguidor.ESPERA_SUAVE + 0.2f)
    }

    @Test fun `no es peligroso mientras sigue fuera de la pantalla`() {
        val s = Seguidor()
        s.reiniciar(0f)
        s.avanzar(CUADRO, ASPECTO, 0.9f, 1.05f, 0f, false, true)
        assertTrue(s.y > 1f)
        assertFalse(s.golpeo(0.9f, 1.05f, ASPECTO, Partida.R_JUGADOR))
    }

    @Test fun `la rapidez crece con la intensidad pero tiene tope`() {
        fun recorrido(intensidad: Float): Float {
            val s = Seguidor()
            s.reiniciar(0f)
            s.avanzar(CUADRO, ASPECTO, JX, 0.5f, intensidad, false, true)
            val y0 = s.y
            repeat(30) { s.avanzar(CUADRO, ASPECTO, JX, 0.5f, intensidad, false, true) }
            return hypot(0f, y0 - s.y)
        }
        assertTrue(recorrido(1f) > recorrido(0f))
        assertTrue(recorrido(5f) <= recorrido(1f) * 1.8f)
    }
}

class SeguidorTraviesoTest {
    @Test fun `algunos seguidores se quedan quietos a medio camino y luego siguen y vienen de los dos lados`() {
        var quietos = 0
        var reanudaron = 0
        var porDelante = 0
        var porDetras = 0
        for (vez in 0 until 40) {
            val s = Seguidor(0x1000 + vez * 7919)
            s.reiniciar(0f)
            var yaVisto = false
            var estuvoQuieto = false
            var xPrevio = Float.NaN
            var yPrevio = Float.NaN
            repeat(60 * 6) {
                s.avanzar(1f / 60f, 2.2f, 0.2f, 0.5f, 0.5f, vez % 2 == 0, true)
                if (s.fase == FaseDelSeguidor.SIGUIENDO) {
                    if (!yaVisto) {
                        yaVisto = true
                        if (s.x > 0.5f) porDelante++ else porDetras++
                    }
                    if (s.quieto) estuvoQuieto = true
                    if (estuvoQuieto && !s.quieto && !xPrevio.isNaN() && (s.x != xPrevio || s.y != yPrevio)) reanudaron++
                    xPrevio = s.x
                    yPrevio = s.y
                }
                if (s.fase == FaseDelSeguidor.AUSENTE) {
                    if (estuvoQuieto) quietos++
                    estuvoQuieto = false
                    yaVisto = false
                }
            }
        }
        assertTrue("quietos $quietos", quietos > 0)
        assertTrue("reanudaron $reanudaron", reanudaron > 0)
        assertTrue("delante $porDelante detras $porDetras", porDelante > 0 && porDetras > 0)
    }
}

class SeguidorFrenaTest {
    @Test fun `un jugador quieto no recibe golpes mientras el seguidor todavia lo persigue`() {
        for (altura in listOf(0.15f, 0.5f, 0.85f)) {
            for (atras in listOf(false, true)) {
                val s = Seguidor()
                s.reiniciar(0f)
                var golpesSiguiendo = 0
                repeat(60 * 90) {
                    val fase = s.fase
                    s.avanzar(1f / 60f, 2.2f, 0.2f, altura, 0.5f, atras, true, puedeFijar = it % 600 < 300)
                    if (fase == FaseDelSeguidor.SIGUIENDO && s.golpeo(0.2f, altura, 2.2f, Partida.R_JUGADOR)) {
                        golpesSiguiendo++
                        s.deshacerse(0.5f)
                    }
                }
                org.junit.Assert.assertEquals("altura $altura atras $atras", 0, golpesSiguiendo)
            }
        }
    }

    @Test fun `llamar adelanta la aparicion de un seguidor ausente`() {
        val s = Seguidor()
        s.reiniciar(30f)
        s.avanzar(1f / 60f, 2.2f, 0.2f, 0.5f, 0.5f, false, true)
        org.junit.Assert.assertEquals(FaseDelSeguidor.AUSENTE, s.fase)
        s.llamar()
        s.avanzar(1f / 60f, 2.2f, 0.2f, 0.5f, 0.5f, false, true)
        org.junit.Assert.assertEquals(FaseDelSeguidor.SIGUIENDO, s.fase)
    }

    private fun aSiguiendo(semilla: Int): Seguidor {
        val s = Seguidor(semilla)
        s.reiniciar(0f)
        var n = 0
        while (s.fase != FaseDelSeguidor.SIGUIENDO && n++ < 600) s.avanzar(CUADRO, ASPECTO, JX, 0.5f, 0.4f, false, true, puedeFijar = false)
        return s
    }

    @Test fun `al rendirse sale por un borde sin desaparecer en pantalla y sin ser peligroso`() {
        for (semilla in 1..40) {
            val s = aSiguiendo(semilla * 7919)
            assertEquals(FaseDelSeguidor.SIGUIENDO, s.fase)
            var cuadros = 0
            var vioSaliendo = false
            while (s.fase != FaseDelSeguidor.AUSENTE && cuadros++ < 60 * 30) {
                val antes = s.fase
                val enPantalla = s.dentroDePantalla()
                s.avanzar(CUADRO, ASPECTO, JX, 0.5f, 0.4f, false, true, puedeFijar = false)
                if (s.fase == FaseDelSeguidor.SALIENDO) {
                    vioSaliendo = true
                    assertFalse(s.peligroso)
                    assertFalse(s.golpeo(s.x, s.y, ASPECTO, 1f))
                }
                if (s.fase == FaseDelSeguidor.AUSENTE && antes != FaseDelSeguidor.AUSENTE) {
                    assertEquals(FaseDelSeguidor.SALIENDO, antes)
                    assertFalse("desaparecio en pantalla semilla $semilla", s.dentroDePantalla() && enPantalla)
                }
            }
            assertTrue(vioSaliendo)
            assertEquals(FaseDelSeguidor.AUSENTE, s.fase)
            assertTrue("tardo $cuadros", cuadros < 60 * 12)
        }
    }

    @Test fun `pedir salida convierte uno en pantalla en SALIENDO y uno fuera lo deshace`() {
        val s = aSiguiendo(99)
        repeat(90) { s.avanzar(CUADRO, ASPECTO, JX, 0.5f, 0.4f, false, true, puedeFijar = false) }
        assertTrue(s.dentroDePantalla())
        s.pedirSalida(0.5f)
        assertEquals(FaseDelSeguidor.SALIENDO, s.fase)
        assertFalse(s.peligroso)
        assertEquals(Float.POSITIVE_INFINITY, s.segundosParaCruzar(JX, ASPECTO, 0.5f, 1f), 0f)
        var n = 0
        while (s.fase != FaseDelSeguidor.AUSENTE && n++ < 60 * 12) s.avanzar(CUADRO, ASPECTO, JX, 0.5f, 0.5f, false, true)
        assertEquals(FaseDelSeguidor.AUSENTE, s.fase)
        val f = aSiguiendo(5)
        assertFalse(f.dentroDePantalla())
        f.pedirSalida(0.5f)
        assertEquals(FaseDelSeguidor.AUSENTE, f.fase)
    }
}
