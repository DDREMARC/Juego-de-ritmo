package com.dremarc.juegoderitmo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CapturaPerfectaTest {
    @Test fun `el texto de captura dice capturando por debajo de cien y ya capturada en cien`() {
        assertEquals("Aprendiendo una canci\u00f3n 0%", EstadoDeCaptura.texto(0))
        assertEquals("Aprendiendo una canci\u00f3n 37%", EstadoDeCaptura.texto(37))
        assertEquals("Aprendiendo una canci\u00f3n 99%", EstadoDeCaptura.texto(99))
        assertEquals("M\u00fasica ya capturada - 100%", EstadoDeCaptura.texto(100))
        assertEquals("", EstadoDeCaptura.texto(-1))
        assertTrue(EstadoDeCaptura.completa(100))
        assertFalse(EstadoDeCaptura.completa(99))
    }

    @Test fun `cien por cien es cada segundo de la cancion oido al menos una vez`() {
        val duracion = 10_000
        val llena = ByteArray(2) { 0xFF.toByte() }
        assertEquals(100, FusionDeNotas.porcentaje(llena, duracion))
        val casi = ByteArray(2)
        for (b in 0 until 9) casi[b shr 3] = (casi[b shr 3].toInt() or (1 shl (b and 7))).toByte()
        assertEquals(90, FusionDeNotas.porcentaje(casi, duracion))
        assertEquals("Aprendiendo una canci\u00f3n 90%", EstadoDeCaptura.texto(FusionDeNotas.porcentaje(casi, duracion)))
    }

    @Test fun `perfecto cura el doble que great y las constantes son estas`() {
        assertEquals(2f * Partida.CURACION_POR_ACIERTO, Partida.CURACION_PERFECTO, 1e-6f)
        assertEquals(2f * Partida.CURACION_DE_OIDO, Partida.CURACION_PERFECTO_DE_OIDO, 1e-6f)
        assertEquals(18, Partida.GRIETAS_DE_VIDA_COMPLETA)
        assertEquals(1.39f, 100f * Partida.CURACION_POR_ACIERTO / Partida.GRIETAS_DE_VIDA_COMPLETA, 0.01f)
        assertEquals(2.78f, 100f * Partida.CURACION_PERFECTO / Partida.GRIETAS_DE_VIDA_COMPLETA, 0.01f)
        assertEquals(5.56f, 100f * Partida.CURACION_PERFECTO_DE_OIDO / Partida.GRIETAS_DE_VIDA_COMPLETA, 0.01f)
    }

    @Test fun `reforzar suma un voto y acerca el tiempo sin borrar ni anadir notas`() {
        val t = intArrayOf(1000, 2000, 3000)
        val k = byteArrayOf(0, 1, 2)
        val v = byteArrayOf(1, 3, 1)
        val n = FusionDeNotas.reforzar(t, k, v, 3, intArrayOf(2010, 5000), byteArrayOf(1, 1), intArrayOf(40, 0), 2)
        assertEquals(1, n)
        assertEquals(1000, t[0])
        assertEquals(2008, t[1])
        assertEquals(3000, t[2])
        assertEquals(1, v[0].toInt())
        assertEquals(4, v[1].toInt())
        assertEquals(1, v[2].toInt())
    }

    @Test fun `reforzar no pasa de los votos maximos ni cruza a la nota vecina ni cuenta dos veces la misma`() {
        val t = intArrayOf(1000, 1030)
        val k = byteArrayOf(0, 0)
        val v = byteArrayOf(FusionDeNotas.MAX_VOTOS.toByte(), 1)
        val n = FusionDeNotas.reforzar(t, k, v, 2, intArrayOf(1000, 1000, 1000), byteArrayOf(0, 0, 0), intArrayOf(-100, 100, 100), 3)
        assertEquals(2, n)
        assertEquals(FusionDeNotas.MAX_VOTOS, v[0].toInt())
        assertTrue(t[0] <= t[1])
        assertTrue(t[0] >= 0)
    }

    @Test fun `reforzar promedia con peso por votos limita cada muestra a treinta y siempre suma voto`() {
        val t = intArrayOf(1000, 2000, 3000)
        val k = byteArrayOf(0, 1, 2)
        val v = byteArrayOf(1, 4, FusionDeNotas.MAX_VOTOS.toByte())
        FusionDeNotas.reforzar(t, k, v, 3, intArrayOf(1070, 2070, 3070), byteArrayOf(0, 1, 2), intArrayOf(70, 70, 70), 3)
        assertEquals(1015, t[0])
        assertEquals(2006, t[1])
        assertEquals(3002, t[2])
        assertEquals(2, v[0].toInt())
        assertEquals(5, v[1].toInt())
        assertEquals(FusionDeNotas.MAX_VOTOS, v[2].toInt())
    }

    @Test fun `reforzar sin muestra del audio solo suma voto y no mueve el tiempo`() {
        val t = intArrayOf(1000)
        val k = byteArrayOf(0)
        val v = byteArrayOf(2)
        FusionDeNotas.reforzar(t, k, v, 1, intArrayOf(1040), byteArrayOf(0), intArrayOf(FusionDeNotas.SIN_OIDO), 1)
        assertEquals(1000, t[0])
        assertEquals(3, v[0].toInt())
    }

    @Test fun `muchas muestras iguales del audio llevan el tiempo hacia la media sin pasarse`() {
        val t = intArrayOf(1000)
        val k = byteArrayOf(0)
        val v = byteArrayOf(1)
        for (i in 0 until 40) {
            val desvio = 1020 - t[0]
            FusionDeNotas.reforzar(t, k, v, 1, intArrayOf(t[0]), byteArrayOf(0), intArrayOf(desvio), 1)
        }
        assertTrue(t[0] in 1000..1020)
        assertTrue(t[0] >= 1015)
    }

    @Test fun `reforzar ignora una tecla distinta o una nota fuera del margen`() {
        val t = intArrayOf(1000)
        val k = byteArrayOf(0)
        val v = byteArrayOf(2)
        assertEquals(0, FusionDeNotas.reforzar(t, k, v, 1, intArrayOf(1000, 1200), byteArrayOf(1, 0), intArrayOf(0, 0), 2))
        assertEquals(2, v[0].toInt())
        assertEquals(1000, t[0])
    }

    private fun notas(vararg ms: Int): NotasGuardadas = NotasGuardadas(ms.copyOf(), ByteArray(ms.size) { (it % 3).toByte() }, ms.size)

    @Test fun `la memoria refuerza una nota guardada y sobrevive al guardar y abrir`() {
        val almacen = AlmacenEnMemoria()
        val m = MemoriaDeCanciones(almacen)
        val mascara = ByteArray(2) { 0xFF.toByte() }
        assertTrue(m.put(7L, 10_000L, notas(1000, 2000, 3000, 4000), mascara, true, "Tema"))
        assertEquals(100, m.abrir(7L, 10_000L, "Tema", "")!!.notas!!.porcentajeCapturado)
        val r = m.reforzar(7L, 10_000L, intArrayOf(2030), byteArrayOf(1), intArrayOf(30), 1)
        assertEquals(1, r)
        assertTrue(m.save())
        val otra = MemoriaDeCanciones(almacen)
        val g = otra.abrir(7L, 10_000L, "Tema", "")!!.notas!!
        assertEquals(4, g.cantidad)
        assertEquals(1000, g.tiempos[0])
        assertEquals(2015, g.tiempos[1])
        assertEquals(2, g.votos!![1].toInt())
        assertEquals(1, g.votos!![0].toInt())
    }

    @Test fun `reforzar una cancion que no existe no hace nada`() {
        val m = MemoriaDeCanciones(AlmacenEnMemoria())
        assertEquals(0, m.reforzar(9L, 10_000L, intArrayOf(1000), byteArrayOf(0), intArrayOf(0), 1))
    }

    @Test fun `una cancion con el cien por cien solo aprende de los perfectos y no pierde notas`() {
        val almacen = AlmacenEnMemoria()
        val m = MemoriaDeCanciones(almacen)
        val mascara = ByteArray(2) { 0xFF.toByte() }
        val h = MemoriaDeCanciones.clave("Tema", "")
        m.put(h, 10_000L, notas(1000, 2000, 3000, 4000, 5000), mascara, true, "Tema")
        val mem = MemoriaDeLaCancion({ m }, { it.run() })
        val ficha = FichaDeMusica("Tema", "", "App", 10_000L, 0L, true)
        val golpes = BooleanArray(3)
        mem.avanzar(ficha, 0L, true, true, 0f, golpes, false, 0.0)
        mem.avanzar(ficha, 100L, true, true, 0f, golpes, false, 100.0)
        assertTrue(mem.cancionConocida)
        mem.confirmarPerfecto(2000, 1, 20)
        mem.confirmarPerfecto(3000, 2, 0)
        assertEquals(2, mem.confirmadasPerfectas)
        mem.alPausar()
        val g = MemoriaDeCanciones(almacen).abrir(h, 10_000L, "Tema", "")!!.notas!!
        assertEquals(5, g.cantidad)
        assertEquals(2, g.votos!![1].toInt())
        assertEquals(2, g.votos!![2].toInt())
        assertEquals(1, g.votos!![0].toInt())
    }

    @Test fun `sin cancion conocida confirmar perfecto no guarda nada`() {
        val mem = MemoriaDeLaCancion({ MemoriaDeCanciones(AlmacenEnMemoria()) }, { it.run() })
        mem.confirmarPerfecto(1000, 0, 0)
        assertEquals(0, mem.confirmadasPerfectas)
    }

    @Test fun `el toque a tiempo con las notas guardadas es perfecto y refuerza y sin ellas solo es great`() {
        val almacen = AlmacenEnMemoria()
        val primera = Escena2(almacen = almacen)
        primera.conMemoria = true
        var perfectosSinMemoria = 0
        var aciertosSinMemoria = 0
        primera.hastaJugando()
        repeat(60 * 70) {
            primera.cuadro()
            if (primera.partida.aciertoDeNotaAhora == Acierto.PERFECTO) perfectosSinMemoria++
            if (primera.partida.aciertoDeNotaAhora != Acierto.NADA) aciertosSinMemoria++
        }
        assertEquals(0, perfectosSinMemoria)
        primera.memoria.alPausar()
        val segunda = Escena2(almacen = almacen)
        segunda.conMemoria = true
        segunda.hastaJugando()
        segunda.correr(15f)
        assertEquals(MemoriaDeLaCancion.USANDO, segunda.memoria.estado)
        segunda.golpesActivos = false
        var perfectos = 0
        var great = 0
        repeat(60 * 10) {
            segunda.cuadro()
            if (segunda.partida.aciertoDeNotaAhora == Acierto.PERFECTO) perfectos++
            if (segunda.partida.aciertoDeNotaAhora == Acierto.BIEN) great++
        }
        assertTrue("perfectos $perfectos great $great", perfectos >= 3)
        assertTrue(segunda.memoria.confirmadasPerfectas >= perfectos)
    }
}
