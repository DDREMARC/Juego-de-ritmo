package com.dremarc.juegoderitmo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

private class OidoDeRelleno : FuenteDeAudio {
    override val tasaDeMuestreoHz = 44100
    override fun abrir() = true
    override fun leer(): IntArray? = IntArray(1024)
    override fun cerrar() {}
}

private class PuenteConCancion(var ficha: FichaDeMusica?) : PuenteConLaApp {
    override val tienePermiso = true
    override val permisoDenegado = false
    override val oidoDisponible = true
    override val versionActual = "t"
    override val estadoDeActualizacion: EstadoDeActualizacion = EstadoDeActualizacion.Nada
    override val avisoDeActualizacion = ""
    override val latenciaDeSalidaMs = 100
    override val etiquetaDeSincronia = ""
    override val musicaSonando: FichaDeMusica? get() = ficha
    override val accesoALaMusica = true
    override fun pedirPermiso() {}
    override fun abrirAjustes() {}
    override fun reintentarOido() {}
    override fun buscarActualizacion() {}
    override fun descargar() {}
    override fun instalar() {}
    override fun alEmpezarAJugar() {}
    override fun controlDeMusica(boton: Int) {}
    override fun ajustarSincronia(deltaMs: Int) {}
}

class CapturaEnVivoTest {
    @Test fun `el marcador guarda titulo y porcentaje y se limpia`() {
        val m = MarcadorDeCaptura()
        assertEquals(-1, m.porcentaje)
        assertFalse(m.vigente(0.0))
        m.publicar("Tema", 37, 1000.0)
        assertEquals(37, m.porcentaje)
        assertEquals("Tema", m.titulo)
        assertTrue(m.vigente(1000.0 + MarcadorDeCaptura.VIGENCIA_MS))
        m.limpiar()
        assertEquals(-1, m.porcentaje)
        assertEquals("", m.titulo)
        assertFalse(m.vigente(1000.0))
    }

    @Test fun `el marcador caduca si el servicio deja de publicar`() {
        val m = MarcadorDeCaptura()
        m.publicar("Tema", 50, 1000.0)
        assertFalse(m.vigente(1000.0 + MarcadorDeCaptura.VIGENCIA_MS + 1.0))
    }

    @Test fun `la linea muestra titulo y porcentaje`() {
        val l = LineaDeCaptura()
        assertEquals("Tema  \u00b7  Aprendiendo una canci\u00f3n 37%", l.actualizar("Tema", 37))
        assertEquals("Tema  \u00b7  M\u00fasica ya capturada - 100%", l.actualizar("Tema", 100))
        assertEquals("Aprendiendo una canci\u00f3n 5%", l.actualizar("", 5))
        assertEquals("", l.actualizar("Tema", -1))
    }

    @Test fun `la barra de arriba dice el aprendizaje una sola vez y con el porcentaje`() {
        val l = LineaDeCaptura()
        l.actualizar("Tema", 37)
        assertEquals("Aprendiendo \u00b7 37 %", l.textoDeLaBarra)
        assertEquals(37, l.porcentaje)
        l.actualizar("Tema", 100)
        assertEquals("Capturada \u00b7 100 %", l.textoDeLaBarra)
        l.actualizar("Tema", -1)
        assertEquals("", l.textoDeLaBarra)
        assertFalse(l.textoDeLaBarra.contains("canci"))
    }

    @Test fun `la linea no reconstruye el texto si nada cambia`() {
        val l = LineaDeCaptura()
        val a = l.actualizar("Tema", 37)
        assertSame(a, l.actualizar("Tema", 37))
        assertSame(a, l.actualizar(String("Tema".toCharArray()), 37))
        val b = l.actualizar("Tema", 38)
        assertFalse(a == b)
        assertSame(b, l.texto)
        val c = l.actualizar("Otro", 38)
        assertTrue(c.startsWith("Otro"))
    }

    @Test fun `si el juego no escucha y el servicio publica se ve el del servicio`() {
        val m = MarcadorDeCaptura()
        m.publicar("Del servicio", 60, 500.0)
        val l = LineaDeCaptura()
        assertEquals("Del servicio  \u00b7  Aprendiendo una canci\u00f3n 60%", l.actualizarDesde(false, "", -1, m, 1000.0))
        assertEquals("Juego  \u00b7  Aprendiendo una canci\u00f3n 10%", l.actualizarDesde(true, "Juego", 10, m, 1000.0))
        assertEquals("", l.actualizarDesde(false, "", -1, m, 500.0 + MarcadorDeCaptura.VIGENCIA_MS + 10.0))
    }

    @Test fun `el limitador deja pasar pocas veces por segundo`() {
        val r = RitmoDeMuestreo(0.25f)
        var veces = 0
        repeat(120) { if (r.toca(1f / 60f)) veces++ }
        assertTrue(veces in 7..9)
    }

    @Test fun `en la app siempre captura la app y fuera solo el servicio`() {
        for (musica in listOf(true, false)) for (modo in listOf(true, false)) {
            assertEquals(QuienCaptura.Quien.APP, QuienCaptura.decidir(true, true, modo, musica))
        }
        assertEquals(QuienCaptura.Quien.SERVICIO, QuienCaptura.decidir(false, false, true, true))
        assertEquals(QuienCaptura.Quien.SERVICIO, QuienCaptura.decidir(true, false, true, true))
        assertEquals(QuienCaptura.Quien.NADIE, QuienCaptura.decidir(false, false, false, true))
        assertEquals(QuienCaptura.Quien.NADIE, QuienCaptura.decidir(false, false, true, false))
    }

    @Test fun `con la app a la vista el servicio nunca abre y sin ella si`() {
        val a = ControlDeCaptura()
        assertEquals(ControlDeCaptura.Orden.NADA, a.decidir(0L, true, JuegoALaVista.calcular(true, true)))
        val b = ControlDeCaptura()
        assertEquals(ControlDeCaptura.Orden.ABRIR, b.decidir(0L, true, JuegoALaVista.calcular(true, false)))
    }

    @Test fun `el ciclo graba la cancion en el menu y jugando`() {
        for (jugando in listOf(false, true)) {
            val ficha = FichaDeMusica("Tema", "Artista", "App", 200_000L, 1000L, true)
            val ciclo = CicloDelMundo(OidoDeRelleno(), { true }, { 7 }, { it.run() })
            ciclo.puente = PuenteConCancion(ficha)
            ciclo.jugando = jugando
            repeat(30) { ciclo.avanzar(1f / 60f, it * 16.67) }
            assertTrue(ciclo.memoria.grabando)
            assertEquals("Tema", ciclo.memoria.tituloDeLaCancion)
            assertTrue(ciclo.memoria.porcentajeCapturado >= 0)
        }
    }

    @Test fun `el servicio publica el porcentaje y lo limpia al terminar`() {
        val marcador = MarcadorDeCaptura()
        val almacen = AlmacenEnMemoria()
        val memoriaDeCanciones = MemoriaDeCanciones(almacen, { 1_700_000_000_000L })
        val memoria = MemoriaDeLaCancion({ memoriaDeCanciones }, { it.run() })
        var ficha: FichaDeMusica? = null
        val captura = CapturaSinJuego(OidoDeRelleno(), { true }, { 7 }, memoria, { true }, { ficha }, { false }, marcador)
        var t = 0.0
        repeat(100) {
            ficha = FichaDeMusica("Tema", "Artista", "App", 200_000L, t.toLong(), true)
            captura.avanzar(0.02f, t)
            t += 20.0
        }
        assertEquals("Tema", marcador.titulo)
        assertTrue(marcador.porcentaje >= 0)
        captura.terminar()
        assertEquals(-1, marcador.porcentaje)
    }

    @Test fun `con el juego a la vista el servicio no publica`() {
        val marcador = MarcadorDeCaptura()
        marcador.publicar("Viejo", 20, 0.0)
        val memoriaDeCanciones = MemoriaDeCanciones(AlmacenEnMemoria(), { 1_700_000_000_000L })
        val memoria = MemoriaDeLaCancion({ memoriaDeCanciones }, { it.run() })
        val captura = CapturaSinJuego(OidoDeRelleno(), { true }, { 7 }, memoria, { true }, { null }, { true }, marcador)
        captura.avanzar(0.02f, 20.0)
        assertEquals(-1, marcador.porcentaje)
    }
}
