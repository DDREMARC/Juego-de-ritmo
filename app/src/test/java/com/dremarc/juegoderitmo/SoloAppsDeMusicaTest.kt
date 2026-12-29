package com.dremarc.juegoderitmo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SoloAppsDeMusicaTest {
    private fun ficha(app: String, titulo: String = "Tema", pos: Long = 5000L, permitida: Boolean = true, dur: Long = 200_000L) =
        FichaDeMusica(titulo, "Artista", app, dur, pos, true, appDeMusica = permitida)

    @Test fun `las apps de musica conocidas se aceptan`() {
        for (p in listOf("com.spotify.music", "com.google.android.apps.youtube.music", "com.amazon.mp3", "com.apple.android.music", "deezer.android.app", "com.aspiro.tidal", "com.soundcloud.android", "com.sec.android.app.music", "com.google.android.music", "com.maxmpz.audioplayer", "org.videolan.vlc")) {
            assertTrue(p, ListaDeAppsDeMusica.permitida(p))
        }
    }

    @Test fun `youtube normal tiktok instagram facebook y navegadores se rechazan`() {
        for (p in listOf("com.google.android.youtube", "com.zhiliaoapp.musically", "com.instagram.android", "com.facebook.katana", "com.android.chrome", "org.mozilla.firefox", "com.sec.android.app.sbrowser")) {
            assertFalse(p, ListaDeAppsDeMusica.permitida(p))
        }
    }

    @Test fun `una excluida nunca pasa ni por etiqueta`() {
        assertFalse(ListaDeAppsDeMusica.permitida("com.google.android.youtube", "Echo"))
    }

    @Test fun `app desconocida o sin paquete no es musica`() {
        assertFalse(ListaDeAppsDeMusica.permitida("com.ejemplo.reproductor", "Reproductor"))
        assertFalse(ListaDeAppsDeMusica.permitida(null, "Spotify"))
        assertFalse(ListaDeAppsDeMusica.permitida("", "Echo Music"))
        assertFalse(ListaDeAppsDeMusica.permitida("   "))
    }

    @Test fun `echo music se acepta por etiqueta si el paquete no esta en la lista`() {
        assertTrue(ListaDeAppsDeMusica.permitida("com.x.otro", "Echo Music"))
        assertTrue(ListaDeAppsDeMusica.permitida("iad1tya.echo.music"))
        assertFalse(ListaDeAppsDeMusica.permitida("com.x.otro", null))
    }

    @Test fun `reproductores legitimos extra se aceptan`() {
        for (p in listOf("com.spotify.lite", "com.pandora.android", "com.gaana", "com.saavn.android", "com.miui.player", "com.samsung.android.app.music.chn", "com.krosbits.musicolet", "app.symfonik.music.player", "tf.tuna.plexamp", "org.oxycblt.auxio", "com.aimp.player", "com.qobuz.music", "com.rhapsody.napster", "com.zr.namida", "com.maxmpz.audioplayer.unlock", "com.google.android.apps.youtube.music.lite")) {
            assertTrue(p, ListaDeAppsDeMusica.permitida(p))
        }
    }

    @Test fun `la etiqueta echo es palabra completa`() {
        assertTrue(ListaDeAppsDeMusica.permitida("com.x.otro", "echo"))
        assertTrue(ListaDeAppsDeMusica.permitida("com.x.otro", "ECHO MUSIC"))
        assertFalse(ListaDeAppsDeMusica.permitida("com.x.otro", "Echo Dot"))
        assertFalse(ListaDeAppsDeMusica.permitida("com.x.otro", "Alexa Echo"))
        assertFalse(ListaDeAppsDeMusica.permitida("com.x.otro", "Echoes"))
    }

    @Test fun `una app no permitida sonando pausa el aprendizaje`() {
        val v = DecisionDeMusica.evaluar(null, listOf(ficha("YouTube", permitida = false)))
        assertFalse(v.esMusica)
        assertEquals(VeredictoDeMusica.Motivo.APP_NO_MUSICAL, v.motivo)
        assertFalse(v.ficha!!.esMusica)
    }

    @Test fun `una app permitida se aprende`() {
        val v = DecisionDeMusica.evaluar(null, listOf(ficha("Spotify")))
        assertTrue(v.esMusica)
        assertEquals(VeredictoDeMusica.Motivo.MUSICA, v.motivo)
    }

    @Test fun `permitida y no permitida a la vez pausa`() {
        val v = DecisionDeMusica.evaluar(null, listOf(ficha("Spotify"), ficha("YouTube", titulo = "Video", permitida = false)))
        assertFalse(v.esMusica)
        assertEquals(VeredictoDeMusica.Motivo.APP_NO_MUSICAL, v.motivo)
        val v2 = DecisionDeMusica.evaluar(null, listOf(ficha("YouTube", titulo = "Video", permitida = false), ficha("Spotify")))
        assertFalse(v2.esMusica)
    }

    @Test fun `no permitida sin datos tambien pausa`() {
        val sinDatos = FichaDeMusica("", "", "", 0L, 0L, true, appDeMusica = false)
        assertFalse(DecisionDeMusica.evaluar(null, listOf(ficha("Spotify"), sinDatos)).esMusica)
    }

    @Test fun `dos apps permitidas con la misma cancion muestran los dos nombres`() {
        val v = DecisionDeMusica.evaluar(null, listOf(ficha("Spotify"), ficha("Echo Music", pos = 5200L)))
        assertTrue(v.esMusica)
        assertEquals("Spotify + Echo Music", v.ficha!!.aplicacion)
    }

    @Test fun `dos apps permitidas con canciones distintas pausan`() {
        val v = DecisionDeMusica.evaluar(null, listOf(ficha("Spotify"), ficha("Echo Music", titulo = "Otra")))
        assertFalse(v.esMusica)
        assertEquals(VeredictoDeMusica.Motivo.OTRAS_CANCIONES, v.motivo)
    }

    @Test fun `la ficha por defecto es de app de musica`() {
        assertTrue(FichaDeMusica("a", "b", "c", 1L, 0L, true).appDeMusica)
    }
}
