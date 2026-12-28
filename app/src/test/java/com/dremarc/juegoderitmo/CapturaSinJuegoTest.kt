package com.dremarc.juegoderitmo

import java.io.File
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

private class OidoDeCorpus(private val cancion: CancionSintetica) : FuenteDeAudio {
    var horaMs = 0.0
    var callado = false
    var lecturas = 0L
    override val tasaDeMuestreoHz = CorpusSintetico.TASA
    override val capturas: Long get() = lecturas
    override fun abrir() = true
    override fun cerrar() {}
    fun avanzar(ms: Double) {
        horaMs += ms
        lecturas++
    }
    override fun leer(): IntArray? {
        if (callado) return IntArray(EvaluadorDeDeteccion.LECTURA)
        val fin = Math.round(horaMs * CorpusSintetico.TASA / 1000.0).toInt().coerceIn(EvaluadorDeDeteccion.LECTURA, cancion.audio.size)
        return IntArray(EvaluadorDeDeteccion.LECTURA) {
            Math.round(cancion.audio[fin - EvaluadorDeDeteccion.LECTURA + it] * 127.0).toInt().coerceIn(-128, 127)
        }
    }
}

private class PuenteDeMemoria(val memoria: MemoriaDeCanciones, var ficha: FichaDeMusica?) : PuenteConLaApp {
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
    override val memoriaDeCanciones: MemoriaDeCanciones get() = memoria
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

private const val PASO_MS = 20.0

private class Escenario(
    val cancion: CancionSintetica = CorpusSintetico.a(),
    val almacen: AlmacenEnMemoria = AlmacenEnMemoria(),
    val titulo: String = "Cancion de prueba",
) {
    val oido = OidoDeCorpus(cancion)
    var suena = true
    var juegoActivo = false
    var ficha: FichaDeMusica? = null
    val memoriaDeCanciones = MemoriaDeCanciones(almacen, { 1_700_000_000_000L })
    val memoria = MemoriaDeLaCancion({ memoriaDeCanciones }, { it.run() })
    val captura = CapturaSinJuego(
        oido,
        { suena },
        { 7 },
        memoria,
        { true },
        { ficha },
        { juegoActivo },
    )
    val duracionMs = cancion.duracionMs.toLong()

    fun fichaEn(posicionMs: Long, reproduciendo: Boolean = true) =
        FichaDeMusica(titulo, "Artista", "App", duracionMs, posicionMs, reproduciendo)

    fun correrCancion(desdeMs: Double, hastaMs: Double) {
        var t = desdeMs
        while (t < hastaMs) {
            oido.horaMs = t
            oido.avanzar(0.0)
            ficha = fichaEn(t.toLong())
            captura.avanzar((PASO_MS / 1000.0).toFloat(), t)
            t += PASO_MS
        }
    }

    fun correrSinFicha(desdeMs: Double, ms: Double) {
        var t = desdeMs
        while (t < desdeMs + ms) {
            ficha = null
            oido.avanzar(PASO_MS)
            captura.avanzar((PASO_MS / 1000.0).toFloat(), t)
            t += PASO_MS
        }
    }
}

class CapturaSinJuegoTest {
    private val clave = MemoriaDeCanciones.clave("Cancion de prueba", "Artista")

    @Test fun `aprende una cancion sin juego y la guarda una sola vez al terminar`() {
        val e = Escenario()
        e.correrCancion(1000.0, 29_000.0)
        assertEquals(0, e.almacen.escrituras)
        assertTrue(e.memoria.grabando)
        assertTrue(e.memoria.notasGrabadas >= MemoriaDeLaCancion.MINIMO_DE_NOTAS)
        e.correrSinFicha(29_000.0, 4_000.0)
        assertEquals(1, e.almacen.escrituras)
        e.correrSinFicha(33_000.0, 10_000.0)
        assertEquals(1, e.almacen.escrituras)
        val lector = MemoriaDeCanciones(e.almacen)
        val notas = lector.get(clave, e.duracionMs)
        assertNotNull(notas)
        assertTrue(notas!!.cantidad >= MemoriaDeLaCancion.MINIMO_DE_NOTAS)
        val ritmo = lector.ritmo(clave, e.duracionMs)
        assertNotNull(ritmo)
        assertEquals(60000.0 / 124.0, ritmo!!.periodoMs, 15.0)
        val lista = lector.instantanea()
        assertEquals(1, lista.cantidad)
        assertEquals("Cancion de prueba", lista.titulos[0])
    }

    @Test fun `con las mismas notas guarda lo mismo que el ciclo del juego`() {
        val e = Escenario()
        e.correrCancion(1000.0, 29_000.0)
        e.captura.terminar()

        val almacenDelJuego = AlmacenEnMemoria()
        val oido = OidoDeCorpus(e.cancion)
        val ciclo = CicloDelMundo(oido, { true }, { 7 }, { it.run() })
        val puente = PuenteDeMemoria(MemoriaDeCanciones(almacenDelJuego), null)
        ciclo.puente = puente
        var t = 1000.0
        while (t < 29_000.0) {
            oido.horaMs = t
            oido.avanzar(0.0)
            puente.ficha = e.fichaEn(t.toLong())
            ciclo.avanzar((PASO_MS / 1000.0).toFloat(), t)
            t += PASO_MS
        }
        ciclo.alPausar()

        val a = MemoriaDeCanciones(e.almacen).get(clave, e.duracionMs)!!
        val b = MemoriaDeCanciones(almacenDelJuego).get(clave, e.duracionMs)!!
        assertEquals(b.cantidad, a.cantidad)
        for (i in 0 until a.cantidad) {
            assertEquals(b.tiempo(i), a.tiempo(i))
            assertEquals(b.tecla(i), a.tecla(i))
        }
    }

    @Test fun `los mismos golpes dan los mismos bytes`() {
        val primera = Escenario()
        primera.correrCancion(1000.0, 29_000.0)
        primera.captura.terminar()
        val segunda = Escenario()
        segunda.correrCancion(1000.0, 29_000.0)
        segunda.captura.terminar()
        assertNotNull(primera.almacen.datos)
        assertArrayEquals(primera.almacen.datos, segunda.almacen.datos)
    }

    @Test fun `el archivo que escribe es el mismo formato que lee el juego`() {
        val e = Escenario()
        e.correrCancion(1000.0, 29_000.0)
        e.captura.terminar()
        val juego = MemoriaDeLaCancion({ MemoriaDeCanciones(e.almacen) }, { it.run() })
        val ficha = e.fichaEn(0L)
        val golpes = BooleanArray(3)
        juego.avanzar(ficha, 0L, true, true, 0f, golpes, false, 0.0)
        juego.avanzar(ficha, 20L, true, true, 0f, golpes, false, 20.0)
        assertTrue(juego.cancionConocida)
    }

    @Test fun `sin musica no aprende nada y no escribe`() {
        val e = Escenario()
        e.suena = false
        e.oido.callado = true
        var t = 0.0
        while (t < 60_000.0) {
            e.oido.avanzar(PASO_MS)
            e.ficha = null
            e.captura.avanzar((PASO_MS / 1000.0).toFloat(), t)
            t += PASO_MS
        }
        assertEquals(MemoriaDeLaCancion.SIN_MEMORIA, e.memoria.estado)
        assertFalse(e.captura.activa)
        assertEquals(0, e.almacen.escrituras)
        assertNull(e.almacen.datos)
    }

    @Test fun `sin acceso a la musica no reconoce la cancion y no guarda`() {
        val e = Escenario()
        val sinAcceso = CapturaSinJuego(e.oido, { true }, { 7 }, e.memoria, { false }, { e.ficha }, { false })
        var t = 1000.0
        while (t < 29_000.0) {
            e.oido.horaMs = t
            e.oido.avanzar(0.0)
            e.ficha = e.fichaEn(t.toLong())
            sinAcceso.avanzar((PASO_MS / 1000.0).toFloat(), t)
            t += PASO_MS
        }
        sinAcceso.terminar()
        assertEquals(0, e.almacen.escrituras)
    }

    @Test fun `con el juego a la vista se pausa y no graba dos veces`() {
        val e = Escenario()
        e.juegoActivo = true
        e.correrCancion(1000.0, 15_000.0)
        assertTrue(e.captura.pausada)
        assertFalse(e.memoria.grabando)
        assertEquals(0, e.almacen.escrituras)
        assertEquals(0, e.memoria.notasGrabadas)
    }

    @Test fun `si el juego aparece a mitad de cancion guarda lo aprendido una vez y deja de grabar`() {
        val e = Escenario()
        e.correrCancion(1000.0, 20_000.0)
        assertTrue(e.memoria.grabando)
        e.juegoActivo = true
        e.correrCancion(20_000.0, 29_000.0)
        assertTrue(e.captura.pausada)
        assertFalse(e.memoria.grabando)
        assertEquals(1, e.almacen.escrituras)
        e.correrSinFicha(29_000.0, 5_000.0)
        assertEquals(1, e.almacen.escrituras)
    }

    @Test fun `cuando el juego se va vuelve a aprender`() {
        val e = Escenario()
        e.juegoActivo = true
        e.correrCancion(1000.0, 5_000.0)
        e.juegoActivo = false
        e.correrCancion(5_000.0, 29_000.0)
        assertFalse(e.captura.pausada)
        assertTrue(e.memoria.grabando)
        assertTrue(e.memoria.notasGrabadas > 0)
    }

    @Test fun `el control abre con musica y cierra sin ella`() {
        val c = ControlDeCaptura()
        assertEquals(ControlDeCaptura.Orden.NADA, c.decidir(0L, false, false))
        assertFalse(c.abierto)
        assertEquals(ControlDeCaptura.Orden.ABRIR, c.decidir(1_500L, true, false))
        assertTrue(c.abierto)
        assertEquals(ControlDeCaptura.Orden.NADA, c.decidir(3_000L, true, false))
        assertEquals(ControlDeCaptura.Orden.CERRAR, c.decidir(4_500L, false, false))
        assertFalse(c.abierto)
        assertEquals(ControlDeCaptura.Orden.NADA, c.decidir(6_000L, false, false))
    }

    @Test fun `el control se cierra mientras el juego esta a la vista y vuelve despues`() {
        val c = ControlDeCaptura()
        assertEquals(ControlDeCaptura.Orden.ABRIR, c.decidir(0L, true, false))
        assertEquals(ControlDeCaptura.Orden.CERRAR, c.decidir(1_500L, true, true))
        assertEquals(ControlDeCaptura.Orden.NADA, c.decidir(3_000L, true, true))
        assertEquals(ControlDeCaptura.Orden.ABRIR, c.decidir(4_500L, true, false))
    }

    @Test fun `tras veinte minutos seguidos de silencio se detiene solo`() {
        val c = ControlDeCaptura()
        val veinte = ControlDeCaptura.LIMITE_DE_SILENCIO_MS
        assertEquals(20L * 60L * 1000L, veinte)
        c.decidir(0L, false, false)
        assertEquals(ControlDeCaptura.Orden.NADA, c.decidir(veinte - 1L, false, false))
        assertEquals(ControlDeCaptura.Orden.DETENER, c.decidir(veinte, false, false))
    }

    @Test fun `la musica reinicia la cuenta del silencio`() {
        val c = ControlDeCaptura()
        val veinte = ControlDeCaptura.LIMITE_DE_SILENCIO_MS
        c.decidir(0L, false, false)
        assertEquals(ControlDeCaptura.Orden.ABRIR, c.decidir(veinte - 1_000L, true, false))
        assertEquals(ControlDeCaptura.Orden.CERRAR, c.decidir(veinte + 500L, false, false))
        assertEquals(ControlDeCaptura.Orden.NADA, c.decidir(veinte + 500L + veinte - 1L, false, false))
        assertEquals(ControlDeCaptura.Orden.DETENER, c.decidir(veinte + 500L + veinte, false, false))
    }

    @Test fun `si falla abrir el visualizador el control puede volver a intentar`() {
        val c = ControlDeCaptura()
        assertEquals(ControlDeCaptura.Orden.ABRIR, c.decidir(0L, true, false))
        c.alFallarLaApertura()
        assertFalse(c.abierto)
        assertEquals(ControlDeCaptura.Orden.ABRIR, c.decidir(1_500L, true, false))
    }

    @Test fun `solo hay una memoria de canciones en todo el proceso`() {
        MemoriaDeLaApp.olvidarParaPruebas()
        val carpeta = File(System.getProperty("java.io.tmpdir"), "memoria-compartida-" + System.nanoTime())
        carpeta.mkdirs()
        try {
            val deLaActividad = MemoriaDeLaApp.obtener(carpeta, { 1L }, { 0 })
            val delServicio = MemoriaDeLaApp.obtener(carpeta, { 2L }, { 30 })
            assertSame(deLaActividad, delServicio)
            assertEquals("memoria_de_canciones.bin", MemoriaDeLaApp.NOMBRE_DEL_ARCHIVO)
        } finally {
            MemoriaDeLaApp.olvidarParaPruebas()
            carpeta.deleteRecursively()
        }
    }

    @Test fun `los textos del modo capturador`() {
        assertEquals("Modo capturador:\nApagado", TextosDeCaptura.boton(false))
        assertEquals("Modo capturador:\nEncendido", TextosDeCaptura.boton(true))
        assertEquals("", TextosDeCaptura.aviso(false, true, ""))
        assertEquals("", TextosDeCaptura.aviso(false, false, ""))
        assertEquals(TextosDeCaptura.PRIVACIDAD, TextosDeCaptura.aviso(true, true, ""))
        assertEquals(TextosDeCaptura.SIN_ACCESO, TextosDeCaptura.aviso(true, false, ""))
        assertEquals(TextosDeCaptura.SIN_NOTIFICACIONES, TextosDeCaptura.aviso(false, true, TextosDeCaptura.SIN_NOTIFICACIONES))
        assertTrue(TextosDeCaptura.PRIVACIDAD.contains("nunca el micrófono"))
        assertTrue(TextosDeCaptura.PRIVACIDAD.contains("no se guarda audio"))
    }
}
