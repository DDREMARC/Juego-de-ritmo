package com.dremarc.juegoderitmo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CuatroTeclasTest {
    private class Fuente(lista: List<Triple<Int, Int, Int>>) : FuenteDeNotasGuardadas {
        val notas = lista.sortedBy { it.first }
        override var activa = true
        override val desfaseMs = 0
        val ensenadas = ArrayList<Pair<Int, Int>>()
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

        override fun confirmarPerfecto(tiempoGuardadoMs: Int, tecla: Int, desvioMs: Int) {
            ensenadas.add(tiempoGuardadoMs to tecla)
        }
    }

    private class Banco(val fuente: Fuente?) {
        val mundo = MundoLateral()
        val partida = Partida(mundo).also {
            it.conPortal = false
            it.modo.empezarEn(Escena.PRIMERA_PERSONA)
            it.guardadas = fuente
            it.ofertaAutomatica = false
        }
        val g = BooleanArray(3)
        var pos = 0.0
        val lanesVistas = BooleanArray(4)
        var sostenidasAbajo = BooleanArray(4)
        val grados = ArrayList<Pair<Int, Acierto>>()

        fun cuadro() {
            pos += 1000.0 * DT
            mundo.avanzar(DT, true, 40f, ESPECTRO[0], ESPECTRO[ESPECTRO.size - 1], ESPECTRO, false, 0.7f)
            partida.posicionDeLaCancionMs = pos.toLong()
            for (k in 0 until 4) partida.teclaAbajo(k, sostenidasAbajo[k])
            partida.avanzar(DT, true, 0f, false, ESPECTRO, 0f, false, g)
            for (i in 0 until partida.cantidadDeNotasCayendo) lanesVistas[partida.teclaDeNotaCayendo(i)] = true
            for (k in 0 until 4) if (partida.aciertoDelCarrilAhora[k] != Acierto.NADA) grados.add(k to partida.aciertoDelCarrilAhora[k])
        }

        fun hasta(ms: Double) {
            while (pos < ms) cuadro()
        }

        fun armar() {
            repeat(NIVEL_RACHA) { partida.notas.acertarSinNota() }
            repeat(3) { cuadro() }
        }

        fun tresTeclasJuntas() {
            partida.tocarNota(0)
            cuadro()
            partida.tocarNota(1)
            cuadro()
            partida.tocarNota(2)
        }
    }

    private fun conMemoria(hastaMs: Int): List<Triple<Int, Int, Int>> {
        val notas = ArrayList<Triple<Int, Int, Int>>()
        var t = 2000
        while (t < hastaMs) {
            notas.add(Triple(t, (t / 500) % 3, 0))
            t += 500
        }
        return notas
    }

    @Test fun `las tres teclas a la vez con el juego armado y sin notas suben el volumen sin costar vida`() {
        val b = Banco(Fuente(conMemoria(16_000)))
        b.hasta(30_000.0)
        val verticesAntes = b.partida.vertices
        b.armar()
        assertTrue(b.partida.teclas.armado)
        b.tresTeclasJuntas()
        assertEquals(NivelDeTeclas.Estado.SUBIENDO, b.partida.teclas.estado)
        b.hasta(b.pos + 3000.0)
        assertEquals(NivelDeTeclas.Estado.CUATRO, b.partida.teclas.estado)
        assertTrue(b.partida.hayCuatroTeclas)
        assertEquals(verticesAntes, b.partida.vertices)
        assertEquals(0, b.partida.grietas)
        assertFalse(b.partida.falloDeNotaAhora)
    }

    @Test fun `sin armar tres teclas a la vez sin notas son toques huerfanos y cuestan vida`() {
        val b = Banco(Fuente(conMemoria(16_000)))
        b.hasta(30_000.0)
        assertFalse(b.partida.teclas.armado)
        val antes = b.partida.vertices * 10 - b.partida.grietas
        b.tresTeclasJuntas()
        b.hasta(b.pos + 1500.0)
        assertEquals(NivelDeTeclas.Estado.TRES, b.partida.teclas.estado)
        val despues = b.partida.vertices * 10 - b.partida.grietas
        assertTrue("antes $antes despues $despues", b.partida.grietas > 0 || b.partida.vertices < Partida.VERTICES_INICIALES)
        assertTrue(despues < antes || b.partida.vertices < Partida.VERTICES_INICIALES)
    }

    @Test fun `las tres teclas separadas por mas de 250 ms con el juego armado cuestan vida y no suben`() {
        val b = Banco(Fuente(conMemoria(16_000)))
        b.hasta(30_000.0)
        b.armar()
        b.partida.tocarNota(0)
        repeat(20) { b.cuadro() }
        b.partida.tocarNota(1)
        repeat(20) { b.cuadro() }
        b.partida.tocarNota(2)
        b.hasta(b.pos + 1500.0)
        assertEquals(NivelDeTeclas.Estado.TRES, b.partida.teclas.estado)
        assertTrue(b.partida.grietas > 0 || b.partida.vertices < Partida.VERTICES_INICIALES)
    }

    @Test fun `con notas cayendo en esas teclas el juego armado no deja subir`() {
        val notas = ArrayList<Triple<Int, Int, Int>>()
        var t = 2000
        while (t < 80_000) {
            notas.add(Triple(t, (t / 500) % 3, 0))
            t += 500
        }
        val b = Banco(Fuente(notas))
        b.hasta(30_000.0)
        assertTrue(b.partida.teclas.armar())
        b.tresTeclasJuntas()
        assertNotEquals(NivelDeTeclas.Estado.SUBIENDO, b.partida.teclas.estado)
        assertTrue(b.partida.teclas.armado)
    }

    @Test fun `una cancion desconocida tambien ofrece el cuarto con racha de 10 y 20 segundos y abre los medios`() {
        val b = Banco(null)
        b.hasta(36_000.0)
        assertFalse(b.partida.teclas.armado)
        repeat(10) { b.partida.notas.acertarSinNota() }
        repeat(3) { b.cuadro() }
        assertTrue(b.partida.teclas.armado)
        assertEquals(3, b.partida.carrilesActivos)
        b.tresTeclasJuntas()
        assertEquals(NivelDeTeclas.Estado.SUBIENDO, b.partida.teclas.estado)
        assertEquals(0, b.partida.grietas)
    }

    @Test fun `con racha de 9 o antes de 20 segundos no se ofrece`() {
        val b = Banco(null)
        b.hasta(36_000.0)
        repeat(9) { b.partida.notas.acertarSinNota() }
        repeat(3) { b.cuadro() }
        assertFalse(b.partida.teclas.armado)
        val c = Banco(null)
        c.hasta(10_000.0)
        repeat(12) { c.partida.notas.acertarSinNota() }
        repeat(3) { c.cuadro() }
        assertFalse(c.partida.teclas.armado)
    }

    @Test fun `sin cancion guardada con cuatro teclas los golpes de los medios se reparten entre los carriles 1 y 3`() {
        val b = Banco(null)
        b.hasta(36_000.0)
        repeat(10) { b.partida.notas.acertarSinNota() }
        repeat(3) { b.cuadro() }
        b.tresTeclasJuntas()
        b.hasta(b.pos + 4000.0)
        assertTrue(b.partida.hayCuatroTeclas)
        java.util.Arrays.fill(b.lanesVistas, false)
        val vistos = BooleanArray(4)
        var n = 0
        while (n < 40) {
            b.g[1] = true
            b.cuadro()
            b.g[1] = false
            repeat(30) {
                b.cuadro()
                for (i in 0 until b.partida.notas.cantidad) vistos[b.partida.notas.carril(i)] = true
            }
            n++
        }
        assertTrue(vistos[1])
        assertTrue(vistos[3])
    }

    @Test fun `con el modo fijo el piano no cambia solo y el boton lo cambia`() {
        val b = Banco(Fuente(conMemoria(100_000)))
        b.partida.alternarModoFijo()
        assertTrue(b.partida.modoFijo)
        b.hasta(70_000.0)
        assertEquals(Escena.PRIMERA_PERSONA, b.partida.modo.escena)
        assertFalse(b.partida.modo.pendiente)
        b.partida.cambiarDeModoYa()
        b.hasta(b.pos + 4000.0)
        assertNotEquals(Escena.PRIMERA_PERSONA, b.partida.modo.escena)
        assertTrue(b.partida.modoFijo)
    }

    private fun medios(hastaMs: Int): List<Triple<Int, Int, Int>> {
        val notas = ArrayList<Triple<Int, Int, Int>>()
        var t = 2000
        while (t < hastaMs) {
            notas.add(Triple(t, 1, 0))
            t += 400
        }
        return notas
    }

    private fun subirACuatro(b: Banco) {
        b.hasta(30_000.0)
        b.armar()
        b.tresTeclasJuntas()
        b.hasta(b.pos + 3000.0)
        assertTrue(b.partida.hayCuatroTeclas)
    }

    @Test fun `con cuatro teclas las notas de los medios se reparten entre dos carriles`() {
        val f = Fuente(medios(16_000) + medios(40_000).filter { it.first >= 33_000 })
        val b = Banco(f)
        subirACuatro(b)
        java.util.Arrays.fill(b.lanesVistas, false)
        b.hasta(b.pos + 8000.0)
        assertTrue(b.lanesVistas[1])
        assertTrue(b.lanesVistas[3])
        assertFalse(b.lanesVistas[0])
        assertFalse(b.lanesVistas[2])
    }

    @Test fun `con tres teclas los medios van a un solo carril`() {
        val b = Banco(Fuente(medios(60_000)))
        b.hasta(20_000.0)
        assertTrue(b.lanesVistas[1])
        assertFalse(b.lanesVistas[3])
    }

    private fun tocarTodoLoQueCae(b: Banco, hastaMs: Double, adelanto: Double): List<Acierto> {
        val tocadas = HashSet<Long>()
        val resultados = ArrayList<Acierto>()
        while (b.pos < hastaMs) {
            b.cuadro()
            val p = b.partida
            for (i in 0 until p.cantidadDeNotasCayendo) {
                if (p.estadoDeNotaCayendo(i) == Partida.TOCADA) continue
                val k = p.teclaDeNotaCayendo(i)
                val clave = k * 10_000_000L + p.objetivoDeNotaCayendoMs(i).toLong() / 20
                if (p.objetivoDeNotaCayendoMs(i) - p.tiempoMs <= adelanto && tocadas.add(clave)) {
                    resultados.add(p.tocarNota(k))
                    break
                }
            }
        }
        return resultados
    }

    @Test fun `tocar el carril cuatro juzga la nota y ensenia en la tecla de medios original`() {
        val f = Fuente(medios(16_000) + medios(40_000).filter { it.first >= 33_000 })
        val b = Banco(f)
        subirACuatro(b)
        f.ensenadas.clear()
        val r = tocarTodoLoQueCae(b, b.pos + 10_000.0, 0.0)
        assertTrue("perfectos ${r.count { it == Acierto.PERFECTO }}", r.count { it == Acierto.PERFECTO } >= 8)
        assertEquals(0, r.count { it == Acierto.NADA })
        assertTrue(f.ensenadas.isNotEmpty())
        for ((_, tecla) in f.ensenadas) assertEquals(1, tecla)
        assertTrue(b.grados.any { it.first == 3 })
        assertTrue(b.grados.any { it.first == 1 })
    }

    @Test fun `con cuatro teclas se gana un cuarto mas de puntos`() {
        fun puntosDeUnPerfecto(cuatro: Boolean): Int {
            val f = Fuente(medios(16_000) + medios(40_000).filter { it.first >= 33_000 })
            val b = Banco(f)
            if (cuatro) subirACuatro(b) else b.hasta(33_500.0)
            var antes = 0
            var d = 0
            var listo = false
            while (!listo && b.pos < 60_000.0) {
                b.cuadro()
                val p = b.partida
                for (i in 0 until p.cantidadDeNotasCayendo) {
                    if (p.estadoDeNotaCayendo(i) == Partida.TOCADA) continue
                    if (p.objetivoDeNotaCayendoMs(i) - p.tiempoMs <= 0.0) {
                        antes = p.puntos
                        val r = p.tocarNota(p.teclaDeNotaCayendo(i))
                        if (r == Acierto.PERFECTO) {
                            d = p.puntos - antes
                            listo = true
                        }
                        break
                    }
                }
            }
            return d
        }
        val tres = puntosDeUnPerfecto(false)
        val cuatro = puntosDeUnPerfecto(true)
        assertEquals(Partida.PUNTOS_PERFECTO, tres)
        assertTrue("$cuatro", cuatro >= 62)
        assertTrue("$cuatro", cuatro <= 63)
    }

    @Test fun `al cambiar la cancion se vuelve a tres teclas y se pregunta y las notas del carril cuatro se van`() {
        val f = Fuente(medios(16_000) + medios(40_000).filter { it.first >= 33_000 })
        val b = Banco(f)
        subirACuatro(b)
        b.hasta(b.pos + 1500.0)
        b.partida.alCambiarLaCancion()
        b.cuadro()
        assertEquals(NivelDeTeclas.Estado.PREGUNTA, b.partida.teclas.estado)
        assertFalse(b.partida.hayCuatroTeclas)
        assertEquals(1f, b.partida.multiplicadorDePuntos, 0f)
        b.hasta(b.pos + 1500.0)
        assertEquals(0f, b.partida.divisionDeTeclas, 0f)
        for (i in 0 until b.partida.cantidadDeNotasCayendo) assertNotEquals(3, b.partida.teclaDeNotaCayendo(i))
        assertEquals(Acierto.NADA, b.partida.tocarNota(3))
        b.hasta(42_000.0)
        val vertices = b.partida.vertices
        b.tresTeclasJuntas()
        assertEquals(NivelDeTeclas.Estado.SUBIENDO, b.partida.teclas.estado)
        b.hasta(b.pos + 3000.0)
        assertTrue(b.partida.hayCuatroTeclas)
        assertEquals(vertices, b.partida.vertices)
    }

    @Test fun `un silencio largo cuenta como fin de cancion`() {
        val f = Fuente(medios(16_000) + medios(40_000).filter { it.first >= 33_000 })
        val b = Banco(f)
        subirACuatro(b)
        repeat(60 * 21) {
            b.mundo.avanzar(DT, false, 0f, 0f, 0f, ESPECTRO, false, 0f)
            b.partida.avanzar(DT, false, 0f, false, ESPECTRO, 0f, false, b.g)
        }
        assertEquals(NivelDeTeclas.Estado.PREGUNTA, b.partida.teclas.estado)
    }

    @Test fun `un pasaje tranquilo de unos segundos sin audio no saca de cuatro teclas`() {
        val f = Fuente(medios(16_000) + medios(40_000).filter { it.first >= 33_000 })
        val b = Banco(f)
        subirACuatro(b)
        repeat(60 * 12) {
            b.mundo.avanzar(DT, false, 0f, 0f, 0f, ESPECTRO, false, 0f)
            b.partida.avanzar(DT, false, 0f, false, ESPECTRO, 0f, false, b.g)
        }
        assertEquals(NivelDeTeclas.Estado.CUATRO, b.partida.teclas.estado)
        assertTrue(b.partida.hayCuatroTeclas)
    }

    @Test fun `cambiar de escena y volver deja tres teclas y multiplicador uno`() {
        val f = Fuente(medios(16_000) + medios(40_000).filter { it.first >= 33_000 })
        val b = Banco(f)
        subirACuatro(b)
        assertEquals(1.25f, b.partida.multiplicadorDePuntos, 0f)
        var vueltas = 0
        b.partida.modo.forzarCambio()
        while (b.partida.modo.escena == Escena.PRIMERA_PERSONA && vueltas < 60 * 6) {
            b.cuadro()
            vueltas++
        }
        assertNotEquals(Escena.PRIMERA_PERSONA, b.partida.modo.escena)
        b.cuadro()
        assertEquals(NivelDeTeclas.Estado.TRES, b.partida.teclas.estado)
        assertEquals(1f, b.partida.multiplicadorDePuntos, 0f)
        var cambios = 0
        while ((b.partida.modo.escena != Escena.PRIMERA_PERSONA || b.partida.modo.transitando) && cambios < 5) {
            b.partida.modo.forzarCambio()
            vueltas = 0
            while (b.partida.modo.transitando && vueltas < 60 * 6) {
                b.cuadro()
                vueltas++
            }
            cambios++
        }
        assertEquals(Escena.PRIMERA_PERSONA, b.partida.modo.escena)
        b.cuadro()
        assertEquals(NivelDeTeclas.Estado.TRES, b.partida.teclas.estado)
        assertFalse(b.partida.hayCuatroTeclas)
        assertEquals(1f, b.partida.multiplicadorDePuntos, 0f)
        assertEquals(0f, b.partida.divisionDeTeclas, 0f)
    }

    @Test fun `con el juego armado un toque huerfano espera mas antes de costar vida`() {
        val b = Banco(Fuente(conMemoria(16_000)))
        b.hasta(30_000.0)
        b.armar()
        assertTrue(b.partida.teclas.armado)
        b.partida.tocarNota(0)
        var falloTemprano = false
        repeat(10) {
            b.cuadro()
            if (b.partida.falloDeNotaAhora) falloTemprano = true
        }
        assertFalse(falloTemprano)
        var falloTarde = false
        repeat(10) {
            b.cuadro()
            if (b.partida.falloDeNotaAhora) falloTarde = true
        }
        assertTrue(falloTarde)
    }

    @Test fun `reiniciar la partida baja a tres teclas sin preguntar`() {
        val b = Banco(Fuente(medios(16_000) + medios(40_000).filter { it.first >= 33_000 }))
        subirACuatro(b)
        b.partida.reiniciar()
        assertEquals(NivelDeTeclas.Estado.TRES, b.partida.teclas.estado)
        assertFalse(b.partida.hayCuatroTeclas)
    }

    private fun sostenida(): List<Triple<Int, Int, Int>> = listOf(Triple(3000, 2, 20), Triple(8000, 2, 20), Triple(13_000, 2, 20))

    private fun tocarLaLarga(b: Banco, tardeMs: Double, mantener: Boolean, hastaMs: Double, soltarAlMs: Double = Double.MAX_VALUE) {
        var tocado = false
        var tocadoEn = 0.0
        while (b.pos < hastaMs) {
            val p = b.partida
            if (!tocado) {
                for (i in 0 until p.cantidadDeNotasCayendo) {
                    if (!p.esSostenidaLaNotaCayendo(i) || p.estadoDeNotaCayendo(i) == Partida.TOCADA) continue
                    if (p.objetivoDeNotaCayendoMs(i) - p.tiempoMs <= -tardeMs) {
                        assertNotEquals(Acierto.NADA, p.tocarNota(p.teclaDeNotaCayendo(i)))
                        tocado = true
                        tocadoEn = b.pos
                        b.sostenidasAbajo[2] = mantener
                        break
                    }
                }
            }
            if (tocado && b.pos - tocadoEn >= soltarAlMs) b.sostenidasAbajo[2] = false
            b.cuadro()
        }
    }

    private fun tocarSostenida(tardeMs: Double, mantener: Boolean): Pair<Fuente, Banco> {
        val f = Fuente(sostenida())
        val b = Banco(f)
        tocarLaLarga(b, tardeMs, mantener, 6500.0)
        return f to b
    }

    @Test fun `una nota larga solo tocada da Great aunque el toque sea exacto y ensenia`() {
        val (f, b) = tocarSostenida(0.0, false)
        val grados = b.grados
        assertTrue(grados.isNotEmpty())
        assertEquals(Acierto.BIEN, grados[0].second)
        assertEquals(0, grados.count { it.second == Acierto.PERFECTO })
        assertEquals(1, f.ensenadas.size)
    }

    @Test fun `una nota larga mantenida hasta el final da Perfecto`() {
        val (f, b) = tocarSostenida(0.0, true)
        val grados = b.grados
        assertEquals(Acierto.BIEN, grados[0].second)
        assertEquals(1, grados.count { it.second == Acierto.PERFECTO })
        assertEquals(1, f.ensenadas.size)
        assertTrue(b.partida.puntos >= Partida.PUNTOS_PERFECTO)
    }

    @Test fun `una nota larga soltada antes de tiempo se queda en Great`() {
        val b = Banco(Fuente(sostenida()))
        tocarLaLarga(b, 0.0, true, 6500.0, 400.0)
        assertEquals(1, b.grados.count { it.second == Acierto.BIEN })
        assertEquals(0, b.grados.count { it.second == Acierto.PERFECTO })
    }

    @Test fun `una nota larga tocada tarde y mantenida se queda en Great y no ensenia`() {
        val (f, b) = tocarSostenida(150.0, true)
        val grados = b.grados
        assertEquals(Acierto.BIEN, grados[0].second)
        assertEquals(0, grados.count { it.second == Acierto.PERFECTO })
        assertEquals(0, f.ensenadas.size)
        assertTrue(b.partida.puntos >= Partida.PUNTOS_BIEN)
    }

    @Test fun `una nota larga tocada dentro de la ventana de Perfecto y mantenida sube a Perfecto`() {
        val (_, b) = tocarSostenida(30.0, true)
        assertEquals(Acierto.BIEN, b.grados[0].second)
        assertEquals(1, b.grados.count { it.second == Acierto.PERFECTO })
    }

    @Test fun `una nota corta sigue dando Perfecto al tocar a tiempo`() {
        val f = Fuente(listOf(Triple(3000, 2, 0)))
        val b = Banco(f)
        var r = Acierto.NADA
        while (b.pos < 4000.0) {
            if (r == Acierto.NADA && b.pos >= 3000.0) r = b.partida.tocarNota(2)
            b.cuadro()
        }
        assertEquals(Acierto.PERFECTO, r)
        assertEquals(1, f.ensenadas.size)
    }

    @Test fun `en zen tocar a tiempo no ensenia nada a la memoria de la cancion`() {
        val f = Fuente(listOf(Triple(3000, 2, 0)))
        val b = Banco(f)
        b.partida.zen = true
        var r = Acierto.NADA
        while (b.pos < 4000.0) {
            if (r == Acierto.NADA && b.pos >= 3000.0) r = b.partida.tocarNota(2)
            b.cuadro()
        }
        assertTrue(r != Acierto.NADA)
        assertEquals(0, f.ensenadas.size)
        assertEquals(0, b.partida.puntos)
    }

    @Test fun `la geometria de cuatro rombos parte del medio`() {
        val ancho = 1000f
        for (c in 0 until 3) {
            assertEquals(RutaDeToques.centroDeCarril(c, ancho, 3), RutaDeToques.centroDeCarrilDividido(c, ancho, 0f), 0.001f)
        }
        assertEquals(RutaDeToques.centroDeCarril(1, ancho, 3), RutaDeToques.centroDeCarrilDividido(3, ancho, 0f), 0.001f)
        assertEquals(RutaDeToques.centroDeCarril(0, ancho, 4), RutaDeToques.centroDeCarrilDividido(0, ancho, 1f), 0.001f)
        assertEquals(RutaDeToques.centroDeCarril(1, ancho, 4), RutaDeToques.centroDeCarrilDividido(1, ancho, 1f), 0.001f)
        assertEquals(RutaDeToques.centroDeCarril(2, ancho, 4), RutaDeToques.centroDeCarrilDividido(3, ancho, 1f), 0.001f)
        assertEquals(RutaDeToques.centroDeCarril(3, ancho, 4), RutaDeToques.centroDeCarrilDividido(2, ancho, 1f), 0.001f)
        val x1 = RutaDeToques.centroDeCarrilDividido(1, ancho, 0.5f)
        val x3 = RutaDeToques.centroDeCarrilDividido(3, ancho, 0.5f)
        assertTrue(x3 > x1)
        assertEquals(ancho * 352f / 2400f, RutaDeToques.mediaAnchoDeTeclaDividida(ancho, 0f), 0.001f)
        assertEquals(ancho * 264f / 2400f, RutaDeToques.mediaAnchoDeTeclaDividida(ancho, 1f), 0.001f)
        assertEquals(0.5f - 0.1525f / 0.9f, RutaDeToques.inicioDeBandaDividida(1, 0f), 0.001f)
        assertEquals(RutaDeToques.yDeCarril(1, 4) - 0.115f / 0.9f, RutaDeToques.inicioDeBandaDividida(1, 1f), 0.001f)
        assertEquals(RutaDeToques.yDeCarril(3, 4) - 0.115f / 0.9f, RutaDeToques.inicioDeBandaDividida(2, 1f), 0.001f)
        assertEquals(RutaDeToques.yDeCarril(3, 4) + 0.115f / 0.9f, RutaDeToques.finDeBandaDividida(2, 1f), 0.001f)
    }

    @Test fun `un toque en la pista con cuatro ranuras cae en cuatro carriles distintos`() {
        val ancho = 1000f
        val alto = 600f
        val vistos = HashSet<Int>()
        for (r in 0 until 4) {
            val x = RutaDeToques.centroDeCarril(r, ancho, 4)
            val carril = RutaDeToques.carrilDeNota(x, RutaDeToques.yCentroDeTecla(alto), ancho, alto, false, 4)
            assertEquals(r, carril)
            vistos.add(NivelDeTeclas.carrilDeRanura(carril, true))
        }
        assertEquals(setOf(0, 1, 2, 3), vistos)
    }

    private class FuenteDeMedios(val tiempos: List<Int>) : FuenteDeNotasGuardadas {
        override val activa = true
        override val desfaseMs = 0
        override fun entre(desdeMs: Long, horizonteMs: Long, tiempos: IntArray, teclas: ByteArray): Int {
            var n = 0
            for (t in this.tiempos) {
                if (t < desdeMs || t >= desdeMs + horizonteMs) continue
                if (n >= tiempos.size) break
                tiempos[n] = t
                teclas[n] = 1
                n++
            }
            return n
        }
    }

    @Test fun `la division alterna los medios dentro de cada tramo y no depende del orden de la consulta`() {
        val tiempos = (0 until 40).map { 1000 + it * 150 }
        val f = FuenteDeMedios(tiempos)
        val d1 = DivisionDeMedios()
        val directo = tiempos.map { d1.carrilDe(f, it.toLong()) }
        val d2 = DivisionDeMedios()
        val alReves = tiempos.reversed().map { d2.carrilDe(f, it.toLong()) }.reversed()
        assertEquals(directo, alReves)
        assertEquals(setOf(1, 3), directo.toSet())
        val pares = directo.zipWithNext().count { it.first != it.second }
        assertTrue("cambios $pares", pares >= directo.size * 3 / 4)
        assertEquals(directo, tiempos.map { d1.carrilDe(f, it.toLong()) })
    }

    @Test fun `la primera nota de cada tramo de dos segundos cae en el carril de siempre`() {
        val f = FuenteDeMedios(listOf(2100, 2400, 4100, 4300))
        val d = DivisionDeMedios()
        assertEquals(1, d.carrilDe(f, 2100L))
        assertEquals(3, d.carrilDe(f, 2400L))
        assertEquals(1, d.carrilDe(f, 4100L))
        assertEquals(3, d.carrilDe(f, 4300L))
    }

    @Test fun `el trazo del piano guarda el sonido del cuarto carril`() {
        val t = TrazoDelPiano()
        var ms = 0.0
        while (ms <= 400.0) {
            t.muestrear(ms, 0.1f, 0.6f, 0.2f)
            ms += 10.0
        }
        assertEquals(0.6f, t.nivelSonido(3, 200.0), 0.01f)
        t.tocar(3, 500.0)
        assertEquals(1, t.cantidadDeToques(3))
        assertEquals(4, TrazoDelPiano.TECLAS)
    }

    @Test fun `en juego de notas los fallos del carril cuatro se anotan en su carril`() {
        val j = JuegoDeNotas()
        j.agregar(3, 1000.0)
        j.avanzar(1000.0 + JuegoDeNotas.VENTANA_BIEN_MS + 100.0)
        assertTrue(j.falloAhora)
        assertEquals(3, j.carrilDelFallo)
        assertTrue(j.falloDelCarrilAhora[3])
    }

    @Test fun `la memoria de teclas admite mas notas por segundo con cuatro teclas`() {
        val m = TeclasDeMemoria()
        assertEquals(TeclasDeMemoria.MAX_NOTAS_POR_SEGUNDO, m.topeDeNotasPorSegundo, 0f)
        m.topeDeNotasPorSegundo = Partida.TOPE_DE_NOTAS_CON_CUATRO
        assertTrue(m.topeDeNotasPorSegundo > TeclasDeMemoria.MAX_NOTAS_POR_SEGUNDO)
    }

    companion object {
        const val NIVEL_RACHA = 20
    }
}
