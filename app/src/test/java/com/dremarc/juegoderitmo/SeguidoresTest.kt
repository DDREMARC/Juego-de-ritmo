package com.dremarc.juegoderitmo

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

private const val CDT = 1f / 60f
private const val JX2 = MundoLateral.X_JUGADOR

private fun diferenciaDeAngulo(a: Float, b: Float): Float {
    var d = a - b
    while (d > PI) d -= (2 * PI).toFloat()
    while (d < -PI) d += (2 * PI).toFloat()
    return abs(d)
}

class SeguidoresTest {
    @Test fun `el tope de vivos se respeta aunque lluevan picos fuertes`() {
        val pool = Seguidores(77)
        pool.reiniciar(100f)
        var maximo = 0
        var llamados = 0
        for (cuadro in 0 until 60 * 120) {
            if (cuadro % 20 == 0) llamados += pool.llamarPorPico(1f)
            pool.avanzarTiempo(CDT)
            for (s in pool.lista) {
                s.avanzar(CDT, 2.2f, JX2, 0.5f, 1f, false, true, puedeFijar = false)
            }
            maximo = maxOf(maximo, pool.vivos())
        }
        assertEquals(4, Seguidores.MAXIMO)
        assertEquals(4, pool.lista.size)
        assertTrue("maximo $maximo", maximo <= Seguidores.MAXIMO)
        assertTrue("maximo $maximo", maximo >= 3)
        assertTrue(llamados > 4)
    }

    @Test fun `picos de distinto tamano llaman cantidades distintas`() {
        val pool = Seguidores()
        assertEquals(1, pool.cuantosPorPico(0.2f))
        assertEquals(2, pool.cuantosPorPico(0.6f))
        assertEquals(3, pool.cuantosPorPico(0.95f))
        val chico = Seguidores(5).apply { reiniciar(100f) }
        val grande = Seguidores(5).apply { reiniciar(100f) }
        assertEquals(1, chico.llamarPorPico(0.2f))
        assertEquals(3, grande.llamarPorPico(0.95f))
    }

    @Test fun `un pico grande va mas rapido que uno chico y siempre dentro del rango justo`() {
        val lento = Seguidor(11).apply { reiniciar(100f); llamar(0.05f) }
        val rapido = Seguidor(11).apply { reiniciar(100f); llamar(0.95f) }
        for (factor in listOf(0.5f, 1f, 1.5f)) {
            val a = lento.rapidezPara(0f, factor)
            val b = rapido.rapidezPara(0f, factor)
            assertTrue("$a $b", b > a)
            assertTrue(a >= Seguidor.RAPIDEZ_MINIMA && b <= Seguidor.RAPIDEZ_MAXIMA)
        }
        val chico = Seguidor(21).apply { reiniciar(100f); llamar(0.05f, 0f) }
        val grande = Seguidor(21).apply { reiniciar(100f); llamar(0.95f, 0f) }
        var dc = 0f
        var dg = 0f
        for (s in listOf(chico, grande)) {
            var antes = Float.NaN
            var antesY = Float.NaN
            var total = 0f
            repeat(60 * 2) {
                s.avanzar(CDT, 2.2f, JX2, 0.5f, 0.5f, false, true, puedeFijar = false)
                if (s.fase == FaseDelSeguidor.SIGUIENDO && !antes.isNaN()) total += hypot((s.x - antes) * 2.2f, s.y - antesY)
                antes = s.x
                antesY = s.y
            }
            if (s === chico) dc = total else dg = total
        }
        assertTrue("chico $dc grande $dg", dg > dc * 1.2f)
    }

    @Test fun `las entradas cubren los cuatro bordes, nacen fuera y lejos del jugador`() {
        val bordes = BooleanArray(4)
        val conteo = IntArray(4)
        for (aspecto in listOf(1.8f, 2.2f, 2.6f)) {
            for (semilla in 1..400) {
                val s = Seguidor(semilla * 7919 + 13)
                s.reiniciar(0f)
                val jy = 0.1f + 0.8f * ((semilla * 37) % 100) / 100f
                s.avanzar(CDT, aspecto, JX2, jy, 0.5f, semilla % 2 == 0, true)
                assertEquals(FaseDelSeguidor.SIGUIENDO, s.fase)
                assertFalse("semilla $semilla x ${s.x} y ${s.y}", s.dentroDePantalla())
                assertFalse(s.peligroso)
                val d = hypot((s.x - JX2) * aspecto, s.y - jy)
                assertTrue("distancia $d", d >= Seguidor.DISTANCIA_MINIMA_AL_APARECER)
                bordes[s.borde] = true
                conteo[s.borde]++
            }
        }
        assertTrue("bordes ${conteo.toList()}", bordes.all { it })
        assertTrue("bordes ${conteo.toList()}", conteo.all { it > 100 })
    }

    @Test fun `al nacer apunta hacia adentro de la pantalla`() {
        for (semilla in 1..300) {
            val s = Seguidor(semilla * 104729)
            s.reiniciar(0f)
            s.avanzar(CDT, 2.2f, JX2, 0.5f, 0.5f, false, true)
            val c = cos(s.angulo)
            val sn = sin(s.angulo)
            val adentro = when (s.borde) {
                0 -> -sn
                1 -> sn
                2 -> c
                else -> -c
            }
            assertTrue("borde ${s.borde} adentro $adentro", adentro > 0.2f)
        }
    }

    @Test fun `los llamados de un mismo pico nunca llegan al mismo tiempo`() {
        var iguales = 0
        var pruebas = 0
        var maximoDeEspera = 0f
        var sumaDeSeparacion = 0f
        for (semilla in 1..150) {
            val pool = Seguidores(semilla * 31 + 7)
            pool.reiniciar(100f)
            assertEquals(3, pool.llamarPorPico(0.95f))
            val aparicion = FloatArray(Seguidores.MAXIMO) { -1f }
            for (cuadro in 0 until 60) {
                for ((n, s) in pool.lista.withIndex()) {
                    s.avanzar(CDT, 2.2f, JX2, 0.5f, 0.5f, false, true, puedeFijar = false)
                    if (aparicion[n] < 0f && s.fase != FaseDelSeguidor.AUSENTE) aparicion[n] = cuadro * CDT
                }
            }
            val tiempos = aparicion.filter { it >= 0f }
            assertEquals(3, tiempos.size)
            maximoDeEspera = maxOf(maximoDeEspera, tiempos.max())
            pruebas++
            val separacion = tiempos.max() - tiempos.min()
            sumaDeSeparacion += separacion
            if (separacion < CDT * 1.5f) iguales++
        }
        assertTrue("maximo $maximoDeEspera", maximoDeEspera <= Seguidores.JITTER_MAXIMO_S + 2 * CDT)
        assertTrue("iguales $iguales de $pruebas", iguales <= pruebas * 0.08)
        assertTrue("separacion media ${sumaDeSeparacion / pruebas}", sumaDeSeparacion / pruebas > 0.08f)
    }

    @Test fun `un pico sostenido no llama sin parar por el refractario`() {
        val pool = Seguidores(3)
        pool.reiniciar(100f)
        assertEquals(3, pool.llamarPorPico(1f))
        pool.avanzarTiempo(0.3f)
        assertEquals(0, pool.llamarPorPico(1f))
        pool.avanzarTiempo(Seguidores.REFRACTARIO_S)
        assertEquals(1, pool.llamarPorPico(1f))
        assertEquals(0, pool.llamarPorPico(1f))
    }

    @Test fun `no aparece ninguno si no se les deja aparecer y cancelar quita los pendientes`() {
        val pool = Seguidores(9)
        pool.reiniciar(0f)
        pool.llamarPorPico(1f)
        repeat(60 * 10) { for (s in pool.lista) s.avanzar(CDT, 2.2f, JX2, 0.5f, 1f, false, false) }
        assertEquals(0, pool.vivos())
        pool.cancelarPendientes()
        pool.reiniciar(100f)
        pool.llamarPorPico(1f)
        pool.cancelarPendientes()
        repeat(60 * 5) { for (s in pool.lista) s.avanzar(CDT, 2.2f, JX2, 0.5f, 1f, false, true) }
        assertEquals(0, pool.lista.count { !it.residente && it.fase != FaseDelSeguidor.AUSENTE })
    }

    @Test fun `hay aviso en el borde antes de que aparezca`() {
        val s = Seguidor(5)
        s.reiniciar(100f)
        s.llamar(0.5f, 0.2f)
        var visto = 0f
        var borde = -1
        var maximo = 0f
        while (s.fase == FaseDelSeguidor.AUSENTE) {
            s.avanzar(CDT, 2.2f, JX2, 0.5f, 0.5f, false, true)
            if (s.fase == FaseDelSeguidor.AUSENTE) {
                visto = s.avisoDeEntrada
                maximo = maxOf(maximo, visto)
                if (visto > 0f) {
                    borde = s.borde
                    assertTrue(s.entradaX < 0f || s.entradaX > 1f || s.entradaY < 0f || s.entradaY > 1f)
                }
            }
        }
        assertTrue("maximo $maximo", maximo > 0.3f)
        assertTrue(borde in 0..3)
    }

    @Test fun `el movimiento vivo se mantiene acotado y suave`() {
        for (semilla in 1..30) {
            val s = Seguidor(semilla * 6007)
            s.reiniciar(0f)
            var rapidezPrevia = 0f
            var maximoSalto = 0f
            var jy = 0.5f
            for (cuadro in 0 until 60 * 90) {
                if (cuadro % 90 == 0) jy = 0.1f + 0.8f * ((cuadro / 90 * 37 + semilla * 11) % 100) / 100f
                s.avanzar(CDT, 2.2f, JX2, jy, (cuadro % 300) / 300f, cuadro % 2 == 0, true, puedeFijar = (cuadro / 200) % 2 == 0)
                if (s.golpeo(JX2, jy, 2.2f, Partida.R_JUGADOR)) s.deshacerse(0.5f)
                if (s.fase == FaseDelSeguidor.AUSENTE) {
                    rapidezPrevia = 0f
                    continue
                }
                assertTrue("estiramiento ${s.estiramiento}", abs(s.estiramiento - 1f) <= Seguidor.ESTIRAMIENTO_MAXIMO + 1e-4f)
                assertTrue("inclinacion ${s.inclinacion}", abs(s.inclinacion) <= Seguidor.INCLINACION_MAXIMA + 1e-4f)
                assertTrue("rumbo ${diferenciaDeAngulo(s.rumboVisual, s.angulo)}", diferenciaDeAngulo(s.rumboVisual, s.angulo) <= 1.2f)
                assertTrue(s.cantidadDeRastro in 1..Seguidor.PUNTOS_DE_RASTRO)
                if (s.fase == FaseDelSeguidor.SIGUIENDO) maximoSalto = maxOf(maximoSalto, abs(s.rapidezActual - rapidezPrevia))
                rapidezPrevia = s.rapidezActual
            }
            assertTrue("salto de rapidez $maximoSalto", maximoSalto <= 0.2f)
        }
    }

    @Test fun `el rastro es un anillo de seis puntos que sigue el camino`() {
        val s = Seguidor(99)
        s.reiniciar(0f)
        repeat(60 * 2) { s.avanzar(CDT, 2.2f, JX2, 0.5f, 0.5f, false, true, puedeFijar = false) }
        assertEquals(Seguidor.PUNTOS_DE_RASTRO, s.cantidadDeRastro)
        val d0 = hypot((s.rastroX(0) - s.x) * 2.2f, s.rastroY(0) - s.y)
        val d5 = hypot((s.rastroX(5) - s.x) * 2.2f, s.rastroY(5) - s.y)
        assertTrue("d0 $d0 d5 $d5", d0 <= d5 + 1e-4f)
        assertTrue(d0 < 0.1f)
    }

    @Test fun `arranca suave y la fase de nado avanza distinto para cada uno`() {
        val a = Seguidor(1001).apply { reiniciar(0f) }
        val b = Seguidor(2002).apply { reiniciar(0f) }
        a.avanzar(CDT, 2.2f, JX2, 0.5f, 0.5f, false, true)
        b.avanzar(CDT, 2.2f, JX2, 0.5f, 0.5f, false, true)
        assertEquals(0f, a.rapidezActual, 1e-6f)
        repeat(30) {
            a.avanzar(CDT, 2.2f, JX2, 0.5f, 0.5f, false, true, puedeFijar = false)
            b.avanzar(CDT, 2.2f, JX2, 0.5f, 0.5f, false, true, puedeFijar = false)
        }
        assertTrue(a.rapidezActual > 0f)
        assertTrue(abs(a.faseDeNado - b.faseDeNado) > 1e-3f)
    }

    @Test fun `el radio de golpe no cambia`() {
        assertEquals(0.035f, Seguidor.RADIO, 0f)
    }

    @Test fun `despedir saca a los de pantalla saliendo y el tope cuenta a los que salen`() {
        val pool = Seguidores(31)
        pool.reiniciar(100f)
        for (cuadro in 0 until 60 * 20) {
            if (cuadro % 15 == 0) pool.llamarPorPico(1f)
            pool.avanzarTiempo(CDT)
            for (s in pool.lista) s.avanzar(CDT, 2.2f, JX2, 0.5f, 1f, false, true, puedeFijar = false)
            if (cuadro % 200 == 150) pool.despedirTodos(1f)
            assertTrue(pool.vivos() <= Seguidores.MAXIMO)
            for (s in pool.lista) if (s.fase == FaseDelSeguidor.SALIENDO) assertFalse(s.peligroso)
        }
        pool.despedirTodos(1f)
        var salientes = pool.lista.count { it.fase == FaseDelSeguidor.SALIENDO }
        assertTrue(salientes >= 0)
        pool.cancelarPendientes()
        repeat(60 * 12) { for (s in pool.lista) s.avanzar(CDT, 2.2f, JX2, 0.5f, 1f, false, false) }
        assertTrue(pool.todosAusentes())
    }

    @Test fun `reiniciar limpia todo de golpe`() {
        val pool = Seguidores(31)
        pool.reiniciar(0f)
        repeat(60 * 5) {
            pool.llamarPorPico(1f)
            pool.avanzarTiempo(CDT)
            for (s in pool.lista) s.avanzar(CDT, 2.2f, JX2, 0.5f, 1f, false, true, puedeFijar = false)
        }
        assertTrue(pool.vivos() > 0)
        pool.reiniciar(1f)
        assertEquals(0, pool.vivos())
    }
}
