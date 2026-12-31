package com.dremarc.juegoderitmo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SeparacionConDedosTest {
    private val ancho = 1000f
    private val alto = 2000f
    private val yMedio = RutaDeToques.yCentroDeTecla(alto)

    private fun dos(s: SeparacionConDedos, ms: Double = 0.0, dx: Float = 50f, juzgada: Boolean = false) {
        s.alTocar(0, 500f - dx, yMedio, ms, ancho, alto, true, false)
        s.alTocar(1, 500f + dx, yMedio, ms + 50.0, ancho, alto, true, juzgada)
    }

    private fun abrir(s: SeparacionConDedos, ms: Double, dx: Float) {
        s.alMover(0, 500f - dx, yMedio, ms)
        s.alMover(1, 500f + dx, yMedio, ms)
    }

    @Test fun `dos dedos en la tecla del medio que se separan 8 por ciento del ancho abren`() {
        val s = SeparacionConDedos()
        dos(s)
        assertTrue(s.evaluando)
        abrir(s, 200.0, 85f)
        assertTrue(s.progreso > 0f && s.progreso < 1f)
        assertFalse(s.completadaAhora)
        abrir(s, 400.0, 100f)
        assertTrue(s.consumirCompletada())
        assertEquals(1f, s.progreso, 0f)
    }

    @Test fun `el progreso sigue a los dedos y sube de forma continua`() {
        val s = SeparacionConDedos()
        dos(s)
        var antes = 0f
        for (i in 1..9) {
            abrir(s, 100.0 + i * 20, 50f + i * 3f)
            assertTrue(s.progreso >= antes)
            antes = s.progreso
        }
        assertTrue(antes > 0.5f)
    }

    @Test fun `no abre si separan menos del umbral`() {
        val s = SeparacionConDedos()
        dos(s)
        abrir(s, 300.0, 85f)
        assertFalse(s.completadaAhora)
    }

    @Test fun `no abre fuera de los 800 ms`() {
        val s = SeparacionConDedos()
        dos(s)
        abrir(s, 1000.0, 120f)
        assertFalse(s.completadaAhora)
        assertTrue(s.consumirCancelada())
    }

    @Test fun `la separacion tiene que ser sobre todo horizontal`() {
        val s = SeparacionConDedos()
        dos(s)
        s.alMover(0, 400f, yMedio - 80f, 300.0)
        s.alMover(1, 600f, yMedio + 80f, 300.0)
        assertFalse(s.completadaAhora)
    }

    @Test fun `levantar pronto cancela y el progreso vuelve a cero`() {
        val s = SeparacionConDedos()
        dos(s)
        abrir(s, 200.0, 80f)
        s.alSoltar(1, 250.0)
        assertTrue(s.consumirCancelada())
        assertEquals(0f, s.progreso, 0f)
        assertFalse(s.completadaAhora)
    }

    @Test fun `los dos dedos tienen que bajar a menos de 300 ms`() {
        val s = SeparacionConDedos()
        s.alTocar(0, 450f, yMedio, 0.0, ancho, alto, true, false)
        s.alTocar(1, 550f, yMedio, 400.0, ancho, alto, true, false)
        assertFalse(s.evaluando)
    }

    @Test fun `los dos dedos tienen que empezar en la tecla del medio y no en los vecinos`() {
        val s = SeparacionConDedos()
        s.alTocar(0, 180f, yMedio, 0.0, ancho, alto, true, false)
        s.alTocar(1, 500f, yMedio, 40.0, ancho, alto, true, false)
        assertFalse(s.evaluando)
        val t = SeparacionConDedos()
        t.alTocar(0, 500f, yMedio, 0.0, ancho, alto, true, false)
        t.alTocar(1, 830f, yMedio, 40.0, ancho, alto, true, false)
        assertFalse(t.evaluando)
        val u = SeparacionConDedos()
        u.alTocar(0, 500f, yMedio + 400f, 0.0, ancho, alto, true, false)
        assertFalse(u.ocupada)
    }

    @Test fun `si un dedo juzga una nota es un toque normal`() {
        val s = SeparacionConDedos()
        dos(s, juzgada = true)
        assertFalse(s.evaluando)
        val t = SeparacionConDedos()
        t.alTocar(0, 450f, yMedio, 0.0, ancho, alto, true, true)
        assertFalse(t.ocupada)
    }

    @Test fun `no empieza si no esta permitida`() {
        val s = SeparacionConDedos()
        s.alTocar(0, 450f, yMedio, 0.0, ancho, alto, false, false)
        assertFalse(s.ocupada)
    }

    @Test fun `diez segundos de enfriamiento entre usos`() {
        val s = SeparacionConDedos()
        dos(s)
        abrir(s, 200.0, 100f)
        assertTrue(s.consumirCompletada())
        s.alSoltar(0, 300.0)
        s.alSoltar(1, 300.0)
        s.alTocar(0, 450f, yMedio, 5000.0, ancho, alto, true, false)
        assertFalse(s.ocupada)
        s.alTocar(0, 450f, yMedio, 11_000.0, ancho, alto, true, false)
        assertTrue(s.ocupada)
    }

    @Test fun `un solo dedo suelto no se queda reteniendo`() {
        val s = SeparacionConDedos()
        s.alTocar(0, 450f, yMedio, 0.0, ancho, alto, true, false)
        assertTrue(s.ocupada)
        s.avanzar(400.0, true)
        assertFalse(s.ocupada)
    }

    private class Fuente(lista: List<Triple<Int, Int, Int>>) : FuenteDeNotasGuardadas {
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

        override fun entre(desdeMs: Long, horizonteMs: Long, tiempos: IntArray, teclas: ByteArray, duraciones: ByteArray): Int {
            var n = 0
            for ((t, k, d) in notas) {
                if (t < desdeMs || t >= desdeMs + horizonteMs) continue
                if (n >= tiempos.size || n >= teclas.size || n >= duraciones.size) break
                tiempos[n] = t
                teclas[n] = k.toByte()
                duraciones[n] = d.toByte()
                n++
            }
            return n
        }

        override fun confirmarPerfecto(tiempoGuardadoMs: Int, tecla: Int, desvioMs: Int) {}
    }

    private class Banco(fuente: Fuente? = null) {
        val mundo = MundoLateral()
        val partida = Partida(mundo).also {
            it.guardadas = fuente
            it.conPortal = false
            it.modo.empezarEn(Escena.PRIMERA_PERSONA)
            it.ofertaAutomatica = false
            it.alternarModoFijo()
        }
        val g = BooleanArray(3)
        var pos = 0.0

        fun cuadro() {
            pos += 1000.0 * DT
            mundo.avanzar(DT, true, 40f, ESPECTRO[0], ESPECTRO[ESPECTRO.size - 1], ESPECTRO, false, 0.7f)
            partida.posicionDeLaCancionMs = pos.toLong()
            partida.avanzar(DT, true, 0f, false, ESPECTRO, 0f, false, g)
        }

        fun hasta(ms: Double) {
            while (pos < ms) cuadro()
        }

        fun cuadros(n: Int) {
            repeat(n) { cuadro() }
        }

        fun conTresCarriles(): Banco {
            hasta(30_000.0)
            repeat(8) { partida.notas.acertarSinNota() }
            cuadros(3)
            check(partida.carrilesActivos >= 3) { "lanes ${partida.carrilesActivos} modo ${partida.modo.segundosEnElModo} fase ${partida.fase} esc ${partida.modo.escena} racha ${partida.notas.racha}" }
            return this
        }

        fun vida() = partida.vertices * 10 - partida.grietas
    }

    private val ancho2 = 1000f
    private val alto2 = 2000f

    private fun bancoListo(conFuente: Boolean = false): Banco {
        val f = if (conFuente) Fuente((0 until 30).map { Triple(2000 + it * 500, it % 3, 0) }) else null
        return Banco(f).conTresCarriles()
    }

    private fun tocarDos(b: Banco, dx: Float = 50f) {
        b.partida.tocarNota(1)
        b.partida.separacionAlTocar(0, 500f - dx, yMedio, ancho2, alto2, false)
        b.cuadros(3)
        b.partida.tocarNota(1)
        b.partida.separacionAlTocar(1, 500f + dx, yMedio, ancho2, alto2, false)
    }

    private fun moverA(b: Banco, dx: Float) {
        b.partida.separacionAlMover(0, 500f - dx, yMedio)
        b.partida.separacionAlMover(1, 500f + dx, yMedio)
    }

    @Test fun `con los dedos la tecla se parte siguiendolos y llega a cuatro sin costar vida`() {
        val b = bancoListo()
        val vida = b.vida()
        tocarDos(b)
        assertEquals(NivelDeTeclas.Estado.SUBIENDO, b.partida.teclas.estado)
        assertTrue(b.partida.teclas.manual)
        assertEquals(NivelDeTeclas.Aviso.NINGUNO, b.partida.teclas.aviso)
        moverA(b, 70f)
        b.cuadros(10)
        val medio = b.partida.teclas.division
        assertTrue(medio > 0f && medio < 1f)
        moverA(b, 100f)
        b.cuadros(60)
        assertEquals(NivelDeTeclas.Estado.CUATRO, b.partida.teclas.estado)
        assertTrue(b.partida.hayCuatroTeclas)
        assertEquals(1f, b.partida.divisionDeTeclas, 0f)
        assertEquals(1.25f, b.partida.multiplicadorDePuntos, 0f)
        b.partida.separacionAlSoltar(0)
        b.partida.separacionAlSoltar(1)
        b.cuadros(120)
        assertEquals(vida, b.vida())
        assertFalse(b.partida.falloDeNotaAhora)
    }

    @Test fun `levantar los dedos a medias hace volver la tecla y deja tres`() {
        val b = bancoListo()
        tocarDos(b)
        moverA(b, 75f)
        b.cuadros(15)
        assertTrue(b.partida.teclas.division > 0.05f)
        b.partida.separacionAlSoltar(0)
        b.partida.separacionAlSoltar(1)
        b.cuadros(60)
        assertEquals(NivelDeTeclas.Estado.TRES, b.partida.teclas.estado)
        assertEquals(0f, b.partida.divisionDeTeclas, 0f)
        assertFalse(b.partida.hayCuatroTeclas)
    }

    @Test fun `un toque rapido en el medio que no se abre sigue costando vida`() {
        val b = bancoListo(true)
        val vida = b.vida()
        b.partida.tocarNota(1)
        b.partida.separacionAlTocar(0, 450f, yMedio, ancho2, alto2, false)
        b.cuadros(5)
        b.partida.separacionAlSoltar(0)
        b.cuadros(60)
        assertTrue(b.vida() < vida || b.partida.vertices < Partida.VERTICES_INICIALES)
    }

    @Test fun `dos toques rapidos en el medio sin abrirse tambien cuestan vida`() {
        val b = bancoListo(true)
        val vida = b.vida()
        tocarDos(b)
        b.cuadros(3)
        b.partida.separacionAlSoltar(0)
        b.partida.separacionAlSoltar(1)
        b.cuadros(90)
        assertTrue(b.vida() < vida || b.partida.vertices < Partida.VERTICES_INICIALES)
        assertEquals(NivelDeTeclas.Estado.TRES, b.partida.teclas.estado)
    }

    @Test fun `dos dedos en teclas vecinas no cuentan`() {
        val b = bancoListo()
        b.partida.tocarNota(0)
        b.partida.separacionAlTocar(0, 200f, yMedio, ancho2, alto2, false)
        b.partida.tocarNota(2)
        b.partida.separacionAlTocar(1, 800f, yMedio, ancho2, alto2, false)
        assertFalse(b.partida.separacion.ocupada)
        assertEquals(NivelDeTeclas.Estado.TRES, b.partida.teclas.estado)
    }

    @Test fun `con cuatro teclas ya no se puede volver a abrir`() {
        val b = bancoListo()
        tocarDos(b)
        moverA(b, 100f)
        b.cuadros(60)
        assertEquals(NivelDeTeclas.Estado.CUATRO, b.partida.teclas.estado)
        b.partida.separacionAlSoltar(0)
        b.partida.separacionAlSoltar(1)
        b.hasta(b.pos + 12_000.0)
        b.partida.separacionAlTocar(0, 450f, yMedio, ancho2, alto2, false)
        assertFalse(b.partida.separacion.ocupada)
    }

    @Test fun `con la oferta armada no se puede abrir con los dedos`() {
        val b = bancoListo()
        b.hasta(b.pos + 21_000.0)
        assertTrue(b.partida.teclas.armar())
        tocarDos(b)
        assertFalse(b.partida.separacion.evaluando)
        assertNotEquals(NivelDeTeclas.Estado.SUBIENDO, b.partida.teclas.estado)
    }

    @Test fun `la oferta no se arma mientras los dedos evaluan`() {
        val b = bancoListo()
        b.hasta(b.pos + 21_000.0)
        tocarDos(b)
        repeat(10) { b.partida.notas.acertarSinNota() }
        b.cuadros(5)
        assertFalse(b.partida.teclas.armado)
        assertFalse(b.partida.teclas.anunciando)
    }

    private fun conAuto(): Banco {
        val b = Banco().conTresCarriles()
        b.partida.ofertaAutomatica = true
        b.hasta(40_000.0)
        return b
    }

    @Test fun `la oferta automatica anuncia y despues de 3,5 s sube sola sin tres teclas ni vida`() {
        val b = conAuto()
        val vida = b.vida()
        repeat(10) { b.partida.notas.acertarSinNota() }
        b.cuadros(3)
        assertTrue(b.partida.teclas.anunciando)
        assertFalse(b.partida.teclas.armado)
        assertEquals(NivelDeTeclas.Aviso.SUBIENDO, b.partida.teclas.aviso)
        assertEquals(NivelDeTeclas.Estado.TRES, b.partida.teclas.estado)
        b.cuadros(150)
        assertEquals(NivelDeTeclas.Estado.TRES, b.partida.teclas.estado)
        b.cuadros(100)
        assertEquals(NivelDeTeclas.Estado.SUBIENDO, b.partida.teclas.estado)
        b.cuadros(90)
        assertEquals(NivelDeTeclas.Estado.CUATRO, b.partida.teclas.estado)
        assertTrue(b.partida.hayCuatroTeclas)
        assertEquals(vida, b.vida())
        assertEquals(1.25f, b.partida.multiplicadorDePuntos, 0f)
    }

    @Test fun `con el anuncio puesto las tres teclas juntas suben ya y sin costar vida`() {
        val b = conAuto()
        val vida = b.vida()
        repeat(10) { b.partida.notas.acertarSinNota() }
        b.cuadros(3)
        assertTrue(b.partida.teclas.anunciando)
        b.partida.tocarNota(0)
        b.cuadros(1)
        b.partida.tocarNota(1)
        b.cuadros(1)
        b.partida.tocarNota(2)
        assertEquals(NivelDeTeclas.Estado.SUBIENDO, b.partida.teclas.estado)
        assertFalse(b.partida.teclas.anunciando)
        b.cuadros(120)
        assertEquals(NivelDeTeclas.Estado.CUATRO, b.partida.teclas.estado)
        assertEquals(vida, b.vida())
    }

    @Test fun `la subida automatica no necesita tocar las tres teclas`() {
        val b = conAuto()
        repeat(10) { b.partida.notas.acertarSinNota() }
        b.cuadros(300)
        assertTrue(b.partida.hayCuatroTeclas)
    }

    @Test fun `la oferta automatica no arma el gesto de las tres teclas`() {
        val b = conAuto()
        repeat(10) { b.partida.notas.acertarSinNota() }
        b.cuadros(3)
        assertFalse(b.partida.teclas.armado)
    }

    @Test fun `con la oferta automatica apagada vuelve el aviso de las tres teclas`() {
        val b = Banco().conTresCarriles()
        b.partida.ofertaAutomatica = false
        b.hasta(40_000.0)
        repeat(10) { b.partida.notas.acertarSinNota() }
        b.cuadros(3)
        assertTrue(b.partida.teclas.armado)
        assertFalse(b.partida.teclas.anunciando)
        assertTrue(NivelDeTeclas.OFERTA_AUTOMATICA)
    }

    @Test fun `al terminar la cancion el aviso de pregunta sigue armado para las tres teclas`() {
        val b = conAuto()
        repeat(10) { b.partida.notas.acertarSinNota() }
        b.cuadros(300)
        b.partida.alCambiarLaCancion()
        b.cuadros(2)
        assertEquals(NivelDeTeclas.Estado.PREGUNTA, b.partida.teclas.estado)
        assertTrue(b.partida.teclas.armado)
    }

    @Test fun `el anuncio sin hueco se cancela y espera el enfriamiento`() {
        val n = NivelDeTeclas()
        n.avanzar(NivelDeTeclas.ENFRIAMIENTO_INICIAL_SEGUNDOS + 0.1f)
        assertTrue(n.anunciar())
        assertFalse(n.puedeOfrecer())
        n.avanzar(NivelDeTeclas.LEAD_IN_SEGUNDOS + 0.01f)
        assertTrue(n.listaParaSubirSola())
        n.cancelarAnuncio()
        assertFalse(n.anunciando)
        assertFalse(n.puedeOfrecer())
        n.avanzar(NivelDeTeclas.ENFRIAMIENTO_SEGUNDOS + 0.1f)
        assertTrue(n.puedeOfrecer())
    }

    @Test fun `el modo manual sigue el objetivo y completa`() {
        val n = NivelDeTeclas()
        assertTrue(n.empezarManual())
        n.moverManual(0.5f)
        repeat(30) { n.avanzar(0.016f) }
        assertEquals(NivelDeTeclas.suavizar(0.5f), n.division, 0.02f)
        n.completarManual()
        repeat(40) { n.avanzar(0.016f) }
        assertEquals(NivelDeTeclas.Estado.CUATRO, n.estado)
        assertEquals(1f, n.division, 0f)
    }
}
