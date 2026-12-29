package com.dremarc.juegoderitmo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private class AlmacenDeApp : AlmacenDeBytes {
    var datos: ByteArray? = null
    override fun leer(): ByteArray? = datos
    override fun escribir(datos: ByteArray): Boolean {
        this.datos = datos.copyOf()
        return true
    }
}

class AppDeLaCancionSonandoTest {
    private val clave = MemoriaDeCanciones.clave("Tema", "Artista")

    private fun ficha(app: String, reproduciendo: Boolean = true, titulo: String = "Tema", musica: Boolean = true) =
        FichaDeMusica(titulo, "Artista", app, 200_000L, 0L, reproduciendo, esMusica = musica)

    private fun correr(mem: MemoriaDeLaCancion, f: FichaDeMusica, activo: Boolean = true, segundos: Int = 3) {
        val golpes = BooleanArray(3)
        var hora = 10_000.0
        for (i in 0 until segundos * 60) {
            hora += 1000.0 / 60
            mem.avanzar(f, i * 1000L / 60, true, activo, 0f, golpes, false, hora)
        }
    }

    @Test fun `la cancion sonando muestra su app y las otras filas no`() {
        val a = AppDeLaFila()
        a.actualizarDesde(true, clave, 200_000, "Spotify", MarcadorDeCaptura(), 0.0)
        assertEquals("Spotify", a.deLaFila(clave, 200_000))
        assertEquals("Spotify", a.deLaFila(clave, 201_500))
        assertEquals("", a.deLaFila(MemoriaDeCanciones.clave("Otra", "Artista"), 200_000))
        assertEquals("", a.deLaFila(clave, 260_000))
    }

    @Test fun `dos apps con la misma cancion se muestran unidas`() {
        val v = DecisionDeMusica.evaluar(null, listOf(ficha("Spotify"), ficha("Echo Music")))
        assertTrue(v.esMusica)
        val a = AppDeLaFila()
        a.actualizarDesde(true, clave, 200_000, v.ficha!!.aplicacion, MarcadorDeCaptura(), 0.0)
        assertEquals("Spotify + Echo Music", a.deLaFila(clave, 200_000))
    }

    @Test fun `al parar desaparece el nombre`() {
        val mem = MemoriaDeLaCancion({ MemoriaDeCanciones(AlmacenDeApp()) }, { it.run() })
        correr(mem, ficha("Spotify"))
        assertEquals("Spotify", mem.aplicacionSonando)
        assertEquals(clave, mem.claveSonando)
        correr(mem, ficha("Spotify", reproduciendo = false))
        assertEquals("", mem.aplicacionSonando)
        correr(mem, ficha("Spotify"))
        assertEquals("Spotify", mem.aplicacionSonando)
        mem.alPausar()
        assertEquals("", mem.aplicacionSonando)
        val a = AppDeLaFila()
        a.actualizarDesde(true, mem.claveSonando, mem.duracionSonando, mem.aplicacionSonando, MarcadorDeCaptura(), 0.0)
        assertEquals("", a.deLaFila(clave, 200_000))
    }

    @Test fun `si la ficha no es musica no hay nombre`() {
        val mem = MemoriaDeLaCancion({ MemoriaDeCanciones(AlmacenDeApp()) }, { it.run() })
        correr(mem, ficha("YouTube", musica = false))
        assertEquals("", mem.aplicacionSonando)
        correr(mem, ficha("YouTube").copy(appDeMusica = false))
        assertEquals("", mem.aplicacionSonando)
    }

    @Test fun `sin juego manda el servicio y caduca`() {
        val m = MarcadorDeCaptura()
        m.publicarApp(clave, 200_000, "Echo Music", 1000.0)
        val a = AppDeLaFila()
        a.actualizarDesde(false, 0L, 0, "", m, 1500.0)
        assertEquals("Echo Music", a.deLaFila(clave, 200_000))
        a.actualizarDesde(false, 0L, 0, "", m, 1000.0 + MarcadorDeCaptura.VIGENCIA_MS + 1.0)
        assertEquals("", a.deLaFila(clave, 200_000))
        m.publicarApp(clave, 200_000, "Echo Music", 5000.0)
        m.limpiar()
        a.actualizarDesde(false, 0L, 0, "", m, 5000.0)
        assertEquals("", a.deLaFila(clave, 200_000))
    }

    @Test fun `con el juego escuchando manda el juego`() {
        val m = MarcadorDeCaptura()
        m.publicarApp(clave, 200_000, "Echo Music", 1000.0)
        val a = AppDeLaFila()
        a.actualizarDesde(true, clave, 200_000, "Spotify", m, 1000.0)
        assertEquals("Spotify", a.deLaFila(clave, 200_000))
    }

    @Test fun `el archivo de canciones es identico sea cual sea la app`() {
        val bytes = ArrayList<ByteArray>()
        for (app in listOf("Spotify", "Echo Music", "Spotify + Echo Music")) {
            val almacen = AlmacenDeApp()
            val mem = MemoriaDeLaCancion({ MemoriaDeCanciones(almacen, { 1_000_000L }) }, { it.run() })
            val golpes = BooleanArray(3)
            var hora = 10_000.0
            for (i in 0 until 8 * 60) {
                hora += 1000.0 / 60
                mem.avanzar(ficha(app), i * 1000L / 60, true, true, 0f, golpes, false, hora)
                mem.muestrearRitmo(500.0, 123.0, 0.9f, 40_000.0, hora)
            }
            mem.alPausar()
            bytes.add(almacen.datos!!)
        }
        assertTrue(bytes[0].contentEquals(bytes[1]))
        assertTrue(bytes[0].contentEquals(bytes[2]))
    }
}
