package com.dremarc.juegoderitmo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SoloMusicaTest {
    private fun ficha(titulo: String = "Tema", app: String = "Spotify", dur: Long = 200_000L, pos: Long = 5000L, artista: String = "Artista") =
        FichaDeMusica(titulo, artista, app, dur, pos, true)

    private val musica = ConfigDeAudio(UsoDeAudio.MEDIOS, TipoDeContenido.MUSICA)

    @Test fun `una sola cancion con audio de musica se aprende`() {
        val v = DecisionDeMusica.evaluar(listOf(musica), listOf(ficha()))
        assertTrue(v.esMusica)
        assertEquals(VeredictoDeMusica.Motivo.MUSICA, v.motivo)
        assertEquals("Spotify", v.ficha!!.aplicacion)
        assertTrue(v.ficha!!.esMusica)
    }

    @Test fun `un aviso o una voz o un juego o una llamada pausan el aprendizaje`() {
        for (uso in listOf(UsoDeAudio.NOTIFICACION, UsoDeAudio.ASISTENTE, UsoDeAudio.LLAMADA, UsoDeAudio.ALARMA, UsoDeAudio.JUEGO, UsoDeAudio.OTRO)) {
            val v = DecisionDeMusica.evaluar(listOf(musica, ConfigDeAudio(uso, TipoDeContenido.SONIDO)), listOf(ficha()))
            assertFalse("$uso", v.esMusica)
            assertEquals(VeredictoDeMusica.Motivo.OTRO_SONIDO, v.motivo)
            assertFalse(v.ficha!!.esMusica)
        }
    }

    @Test fun `medios con voz o pelicula no es musica`() {
        assertFalse(DecisionDeMusica.evaluar(listOf(ConfigDeAudio(UsoDeAudio.MEDIOS, TipoDeContenido.VOZ)), listOf(ficha())).esMusica)
        assertFalse(DecisionDeMusica.evaluar(listOf(ConfigDeAudio(UsoDeAudio.MEDIOS, TipoDeContenido.PELICULA)), listOf(ficha())).esMusica)
    }

    @Test fun `sin etiqueta cuenta como musica solo si hay sesion con titulo y duracion`() {
        val sinEtiqueta = ConfigDeAudio(UsoDeAudio.DESCONOCIDO, TipoDeContenido.DESCONOCIDO)
        assertTrue(DecisionDeMusica.evaluar(listOf(sinEtiqueta), listOf(ficha())).esMusica)
        assertFalse(DecisionDeMusica.evaluar(listOf(sinEtiqueta), listOf(ficha(titulo = ""))).esMusica)
        assertFalse(DecisionDeMusica.evaluar(listOf(sinEtiqueta), listOf(ficha(dur = 0L))).esMusica)
    }

    @Test fun `mas audio de medios que sesiones de forma sostenida significa que suena algo sin sesion`() {
        val v = DecisionDeMusica.evaluar(listOf(musica, musica), listOf(ficha()))
        assertFalse(v.esMusica)
        assertEquals(VeredictoDeMusica.Motivo.SONIDO_SIN_SESION, v.motivo)
    }

    @Test fun `un cruce de Spotify con dos reproductores y una sesion sigue siendo musica en una lectura y pausa si dura`() {
        val una = listOf(ficha())
        val dos = listOf(musica, musica)
        assertTrue(DecisionDeMusica.hayExceso(dos, una))
        val primera = DecisionDeMusica.evaluar(dos, una, Long.MAX_VALUE, 1)
        assertTrue(primera.esMusica)
        assertEquals(VeredictoDeMusica.Motivo.MUSICA, primera.motivo)
        val sostenida = DecisionDeMusica.evaluar(dos, una, Long.MAX_VALUE, DecisionDeMusica.EVALUACIONES_PARA_EXCESO)
        assertFalse(sostenida.esMusica)
        assertEquals(VeredictoDeMusica.Motivo.SONIDO_SIN_SESION, sostenida.motivo)
        assertFalse(DecisionDeMusica.hayExceso(listOf(musica), una))
        assertFalse(DecisionDeMusica.hayExceso(null, una))
    }

    @Test fun `sin lista de audio se decide solo por las sesiones`() {
        assertTrue(DecisionDeMusica.evaluar(null, listOf(ficha())).esMusica)
        assertTrue(DecisionDeMusica.evaluar(emptyList(), listOf(ficha())).esMusica)
    }

    @Test fun `la misma cancion en dos apps y a compas se aprende y muestra las dos apps`() {
        val v = DecisionDeMusica.evaluar(
            listOf(musica, musica),
            listOf(ficha(app = "Spotify", pos = 5000L), ficha(app = "YouTube", pos = 5600L, dur = 200_800L)),
        )
        assertTrue(v.esMusica)
        assertEquals("Spotify + YouTube", v.ficha!!.aplicacion)
        assertEquals(5000L, v.ficha!!.posicionMs)
    }

    @Test fun `la misma cancion fuera de compas no se aprende`() {
        val v = DecisionDeMusica.evaluar(
            listOf(musica, musica),
            listOf(ficha(app = "Spotify", pos = 5000L), ficha(app = "YouTube", pos = 9000L)),
        )
        assertFalse(v.esMusica)
        assertEquals(VeredictoDeMusica.Motivo.DESFASADAS, v.motivo)
    }

    @Test fun `dos canciones distintas a la vez no se aprenden`() {
        val v = DecisionDeMusica.evaluar(listOf(musica, musica), listOf(ficha(), ficha(titulo = "Otra", app = "YouTube")))
        assertFalse(v.esMusica)
        assertEquals(VeredictoDeMusica.Motivo.OTRAS_CANCIONES, v.motivo)
    }

    @Test fun `una sesion sonando sin titulo junto a una cancion pausa el aprendizaje`() {
        val v = DecisionDeMusica.evaluar(listOf(musica, musica), listOf(ficha(), ficha(titulo = "", dur = 0L, app = "TikTok")))
        assertFalse(v.esMusica)
        assertEquals(VeredictoDeMusica.Motivo.SESION_SIN_DATOS, v.motivo)
    }

    @Test fun `sin sesiones sonando no hay veredicto de pausa`() {
        val v = DecisionDeMusica.evaluar(listOf(musica), emptyList())
        assertTrue(v.esMusica)
        assertNull(v.ficha)
    }

    @Test fun `un aviso corto se retiene unos segundos aunque el audio ya no se vea`() {
        assertFalse(DecisionDeMusica.evaluar(listOf(musica), listOf(ficha()), 1000L).esMusica)
        assertTrue(DecisionDeMusica.evaluar(listOf(musica), listOf(ficha()), DecisionDeMusica.MS_DE_RETENCION_DE_SONIDO_AJENO).esMusica)
    }

    @Test fun `los codigos de Android se traducen`() {
        assertEquals(UsoDeAudio.MEDIOS, ConfigDeAudio.usoDe(1))
        assertEquals(UsoDeAudio.NOTIFICACION, ConfigDeAudio.usoDe(5))
        assertEquals(UsoDeAudio.NOTIFICACION, ConfigDeAudio.usoDe(10))
        assertEquals(UsoDeAudio.ASISTENTE, ConfigDeAudio.usoDe(16))
        assertEquals(UsoDeAudio.JUEGO, ConfigDeAudio.usoDe(14))
        assertEquals(UsoDeAudio.LLAMADA, ConfigDeAudio.usoDe(2))
        assertEquals(UsoDeAudio.DESCONOCIDO, ConfigDeAudio.usoDe(0))
        assertEquals(TipoDeContenido.MUSICA, ConfigDeAudio.contenidoDe(2))
        assertEquals(TipoDeContenido.VOZ, ConfigDeAudio.contenidoDe(1))
        assertEquals(TipoDeContenido.PELICULA, ConfigDeAudio.contenidoDe(3))
        assertTrue(ConfigDeAudio.de(1, 2).pareceMusica())
        assertFalse(ConfigDeAudio.de(1, 1).pareceMusica())
        assertTrue(DecisionDeMusica.haySonidoAjeno(listOf(ConfigDeAudio.de(1, 2), ConfigDeAudio.de(5, 4))))
        assertFalse(DecisionDeMusica.haySonidoAjeno(listOf(ConfigDeAudio.de(1, 2))))
    }

    @Test fun `sin musica no hay progreso ni notas aprendidas`() {
        val almacen = AlmacenEnMemoria()
        val m = MemoriaDeCanciones(almacen)
        val mem = MemoriaDeLaCancion({ m }, { it.run() })
        val golpes = BooleanArray(3)
        val f = ficha(dur = 30_000L)
        for (i in 0 until 40) {
            golpes[0] = true
            mem.avanzar(f.copy(esMusica = false, posicionMs = i * 250L), i * 250L, true, true, 0f, golpes, true, i * 250.0)
        }
        assertTrue(mem.porcentajeCapturado <= 0)
        assertEquals(0, mem.notasGrabadas)
        val otra = MemoriaDeLaCancion({ m }, { it.run() })
        for (i in 0 until 40) {
            golpes[0] = true
            otra.avanzar(f.copy(posicionMs = i * 250L), i * 250L, true, true, 0f, golpes, true, i * 250.0)
        }
        assertTrue(otra.porcentajeCapturado > 0)
        assertTrue(otra.notasGrabadas > 0)
    }

    @Test fun `sin musica un perfecto o un toque de oido no se guarda`() {
        val almacen = AlmacenEnMemoria()
        val m = MemoriaDeCanciones(almacen)
        val mem = memoriaConocida(m)
        val f = ficha(titulo = "Tema", dur = 30_000L)
        val golpes = BooleanArray(3)
        for (i in 0 until 5) mem.avanzar(f.copy(esMusica = false, posicionMs = 13_000L + i * 50L), 13_000L + i * 50L, true, true, 0f, golpes, false, 13_000.0 + i * 50.0)
        mem.confirmarPerfecto(2000, 1, 20)
        mem.confirmarDeOido(1)
        assertEquals(0, mem.confirmadasPerfectas)
        assertEquals(0, mem.confirmadasDeOido)
    }

    private val titulo = "Tema"

    private fun memoriaConocida(m: MemoriaDeCanciones): MemoriaDeLaCancion {
        val t = IntArray(40) { 1000 + it * 500 }
        val k = ByteArray(40) { (it % 3).toByte() }
        m.put(MemoriaDeCanciones.clave(titulo, "Artista"), 30_000L, NotasGuardadas(t, k, 40), ByteArray(4) { 0xFF.toByte() }, true, titulo, "Artista")
        val mem = MemoriaDeLaCancion({ m }, { it.run() })
        val golpes = BooleanArray(3)
        val f = ficha(dur = 30_000L)
        mem.avanzar(f, 0L, true, true, 0f, golpes, false, 0.0)
        mem.avanzar(f.copy(posicionMs = 50L), 50L, true, true, 0f, golpes, false, 50.0)
        assertTrue(mem.cancionConocida)
        return mem
    }

    @Test fun `un toque de oido sobre un golpe oido guarda nota nueva o refuerza la que hay`() {
        val almacen = AlmacenEnMemoria()
        val m = MemoriaDeCanciones(almacen)
        val mem = memoriaConocida(m)
        val h = MemoriaDeCanciones.clave(titulo, "Artista")
        val f = ficha(dur = 30_000L)
        val golpes = BooleanArray(3)
        var pos = 100L
        while (pos <= 12_000L) {
            java.util.Arrays.fill(golpes, false)
            var nuevo = false
            if (pos >= 1000L && (pos - 1000L) % 500L == 0L) {
                golpes[(((pos - 1000L) / 500L) % 3L).toInt()] = true
                nuevo = true
            }
            mem.avanzar(f.copy(posicionMs = pos), pos, true, true, 0f, golpes, nuevo, pos.toDouble())
            pos += 50L
        }
        assertTrue("conf=${mem.confianza}", mem.confianza >= MemoriaDeLaCancion.UMBRAL_DE_CONFIANZA)
        mem.confirmarDeOido(1)
        pos = 12_250L
        java.util.Arrays.fill(golpes, false)
        golpes[0] = true
        mem.avanzar(f.copy(posicionMs = pos), pos, true, true, 0f, golpes, true, pos.toDouble())
        mem.confirmarDeOido(0)
        pos = 12_300L
        java.util.Arrays.fill(golpes, false)
        mem.avanzar(f.copy(posicionMs = pos), pos, true, true, 0f, golpes, false, pos.toDouble())
        mem.confirmarDeOido(2)
        mem.confirmarDeOido(0)
        assertEquals(2, mem.confirmadasDeOido)
        mem.alPausar()
        val g = MemoriaDeCanciones(almacen).abrir(h, 30_000L, titulo, "Artista")!!.notas!!
        assertEquals(41, g.cantidad)
        var buscada = -1
        for (i in 0 until g.cantidad) if (g.tiempos[i] in 12_200..12_300 && g.teclas[i].toInt() == 0) buscada = i
        assertTrue(buscada >= 0)
        assertEquals(1, g.votos!![buscada].toInt())
        var reforzada = -1
        for (i in 0 until g.cantidad) if (g.tiempos[i] == 12_000 && g.teclas[i].toInt() == 1) reforzada = i
        assertTrue(reforzada >= 0)
        assertEquals(2, g.votos!![reforzada].toInt())
        for (i in 1 until g.cantidad) assertTrue(g.tiempos[i - 1] <= g.tiempos[i])
    }

    @Test fun `una cancion nueva no guarda toques de oido`() {
        val mem = MemoriaDeLaCancion({ MemoriaDeCanciones(AlmacenEnMemoria()) }, { it.run() })
        val golpes = BooleanArray(3)
        golpes[0] = true
        mem.avanzar(ficha(dur = 30_000L), 1000L, true, true, 0f, golpes, true, 1000.0)
        mem.confirmarDeOido(0)
        assertEquals(0, mem.confirmadasDeOido)
    }

    @Test fun `reforzarOidas anade ordenado refuerza una vez y respeta tope y teclas`() {
        val gT = intArrayOf(1000, 2000, 3000)
        val gK = byteArrayOf(0, 1, 2)
        val gV = byteArrayOf(1, 3, 1)
        val oT = IntArray(10)
        val oK = ByteArray(10)
        val oV = ByteArray(10)
        val oD = ByteArray(10)
        val cuenta = IntArray(2)
        val n = FusionDeNotas.reforzarOidas(
            gT, gK, gV, null, 3,
            intArrayOf(2010, 2020, 2500, 500, 99_999, 1500), byteArrayOf(1, 1, 0, 2, 0, 3), 6,
            10_000, 100, oT, oK, oV, oD, cuenta,
        )
        assertEquals(5, n)
        assertEquals(1, cuenta[0])
        assertEquals(2, cuenta[1])
        assertEquals(listOf(500, 1000, 2003, 2500, 3000), oT.take(5))
        assertEquals(listOf<Byte>(2, 0, 1, 0, 2), oK.take(5))
        assertEquals(listOf<Byte>(1, 1, 4, 1, 1), oV.take(5))
        val n2 = FusionDeNotas.reforzarOidas(gT, gK, gV, null, 3, intArrayOf(5000), byteArrayOf(0), 1, 10_000, 3, oT, oK, oV, oD, cuenta)
        assertEquals(3, n2)
        assertEquals(0, cuenta[1])
    }

    @Test fun `la memoria no cambia el formato y reforzarOidas de una cancion que no existe no hace nada`() {
        val m = MemoriaDeCanciones(AlmacenEnMemoria())
        assertEquals(0, m.reforzarOidas(9L, 10_000L, intArrayOf(1000), byteArrayOf(0), 1))
        assertNotNull(m)
    }
}
