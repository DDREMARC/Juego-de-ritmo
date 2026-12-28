package com.dremarc.juegoderitmo

import org.junit.Assert.assertEquals
import org.junit.Test

class FichaDeMusicaTest {
    private fun ficha(titulo: String = "T", artista: String = "A", duracion: Long = 200_000L, pos: Long = 50_000L) =
        FichaDeMusica(titulo, artista, "Spotify", duracion, pos, true)

    @Test
    fun tiempoCorto() {
        assertEquals("0:00", FichaDeMusica.tiempoComoTexto(0))
        assertEquals("0:05", FichaDeMusica.tiempoComoTexto(5_999))
        assertEquals("3:07", FichaDeMusica.tiempoComoTexto(187_000))
    }

    @Test
    fun tiempoConHoras() {
        assertEquals("1:00:00", FichaDeMusica.tiempoComoTexto(3_600_000))
        assertEquals("1:02:03", FichaDeMusica.tiempoComoTexto(3_723_000))
    }

    @Test
    fun tiempoNegativo() {
        assertEquals("0:00", FichaDeMusica.tiempoComoTexto(-5000))
    }

    @Test
    fun progresoNormal() {
        assertEquals(0.25f, ficha().progreso(), 0.0001f)
    }

    @Test
    fun progresoSinDuracion() {
        assertEquals(0f, ficha(duracion = 0).progreso(), 0f)
    }

    @Test
    fun progresoSeLimita() {
        assertEquals(1f, ficha(pos = 999_999L).progreso(), 0f)
        assertEquals(0f, ficha(pos = -10L).progreso(), 0f)
    }

    @Test
    fun lineaCompleta() {
        assertEquals("Canto · Ella", ficha("Canto", "Ella").lineaDeTitulo())
    }

    @Test
    fun lineaSaltaVacios() {
        assertEquals("Canto", ficha("Canto", "").lineaDeTitulo())
        assertEquals("Ella", ficha("  ", "Ella").lineaDeTitulo())
        assertEquals("", ficha("", "").lineaDeTitulo())
    }

    @Test
    fun appsConocidas() {
        assertEquals("Spotify", FichaDeMusica.nombreDeLaApp("com.spotify.music"))
        assertEquals("YouTube Music", FichaDeMusica.nombreDeLaApp("com.google.android.apps.youtube.music"))
        assertEquals("TIDAL", FichaDeMusica.nombreDeLaApp("com.aspiro.tidal"))
    }

    @Test
    fun appDesconocida() {
        assertEquals("Reproductor", FichaDeMusica.nombreDeLaApp("com.ejemplo.reproductor"))
        assertEquals("Sola", FichaDeMusica.nombreDeLaApp("sola"))
    }

    @Test
    fun nombreRealDeLaAppGanaSobreLaLista() {
        assertEquals("Echo Music", FichaDeMusica.nombreDeLaApp("com.spotify.music") { "Echo Music" })
        assertEquals("Echo Music", FichaDeMusica.nombreDeLaApp("com.ejemplo.reproductor") { "  Echo Music " })
    }

    @Test
    fun sinNombreRealSeUsaLaListaYLuegoElPaquete() {
        assertEquals("Spotify", FichaDeMusica.nombreDeLaApp("com.spotify.music") { null })
        assertEquals("Spotify", FichaDeMusica.nombreDeLaApp("com.spotify.music") { "  " })
        assertEquals("Reproductor", FichaDeMusica.nombreDeLaApp("com.ejemplo.reproductor") { null })
    }

    @Test
    fun elNombreSePreguntaUnaSolaVezPorPaquete() {
        var preguntas = 0
        val nombres = NombresDeApps { preguntas++; "Echo Music" }
        repeat(100) { assertEquals("Echo Music", nombres.de("com.x.echo")) }
        assertEquals(1, preguntas)
        nombres.de("com.y.otra")
        assertEquals(2, preguntas)
    }
}
