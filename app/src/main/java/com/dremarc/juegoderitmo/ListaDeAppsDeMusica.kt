package com.dremarc.juegoderitmo

object ListaDeAppsDeMusica {
    val PAQUETES_DE_MUSICA: Set<String> = hashSetOf(
        "com.spotify.music",
        "com.google.android.apps.youtube.music",
        "com.amazon.mp3",
        "com.apple.android.music",
        "deezer.android.app",
        "com.aspiro.tidal",
        "com.soundcloud.android",
        "com.sec.android.app.music",
        "com.google.android.music",
        "com.maxmpz.audioplayer",
        "org.videolan.vlc",
        "iad1tya.echo.music",
        "com.spotify.lite",
        "com.google.android.apps.youtube.music.lite",
        "com.google.android.apps.youtube.mango",
        "app.revanced.android.apps.youtube.music",
        "com.vanced.android.apps.youtube.music",
        "com.pandora.android",
        "com.gaana",
        "com.jio.media.jiobeats",
        "com.saavn.android",
        "com.miui.player",
        "com.samsung.android.app.music.chn",
        "com.samsung.android.app.musiclibrary",
        "com.samsung.android.musicplus",
        "com.samsung.android.app.soundpicker",
        "com.samsung.android.app.sharelive.music",
        "com.krosbits.musicolet",
        "app.symfonik.music.player",
        "org.oxycblt.auxio",
        "com.aimp.player",
        "com.qobuz.music",
        "com.rhapsody.napster",
        "com.maxmpz.audioplayer.unlock",
        "com.maxmpz.equalizer",
        "com.maxmpz.audioplayer.full",
        "com.kapp.youtube.final",
        "com.shaiban.audioplayer.mplayer",
        "org.akanework.gramophone",
        "com.zr.namida",
        "com.msob7y.namida",
        "tf.tuna.plexamp",
        "tv.plex.labs.plexamp",
    )

    val PAQUETES_EXCLUIDOS: Set<String> = hashSetOf(
        "com.google.android.youtube",
        "com.zhiliaoapp.musically",
        "com.ss.android.ugc.trill",
        "com.instagram.android",
        "com.facebook.katana",
        "com.facebook.orca",
        "com.whatsapp",
        "com.twitter.android",
        "com.snapchat.android",
        "com.netflix.mediaclient",
        "com.android.chrome",
        "org.mozilla.firefox",
        "com.microsoft.emmx",
        "com.opera.browser",
        "com.brave.browser",
        "com.sec.android.app.sbrowser",
    )

    val ETIQUETAS_DE_RESPALDO: List<String> = listOf("echo")

    private fun coincideEtiqueta(etiqueta: String, r: String): Boolean {
        val reg = Regex("^" + Regex.escape(r) + "(\\s+music)?$", RegexOption.IGNORE_CASE)
        return reg.matches(etiqueta)
    }

    fun permitida(paquete: String?, etiqueta: String? = null): Boolean {
        val p = paquete?.trim()
        if (p.isNullOrEmpty()) return false
        if (p in PAQUETES_EXCLUIDOS) return false
        if (p in PAQUETES_DE_MUSICA) return true
        val e = etiqueta?.trim()
        if (e.isNullOrEmpty()) return false
        for (r in ETIQUETAS_DE_RESPALDO) if (coincideEtiqueta(e, r)) return true
        return false
    }
}
