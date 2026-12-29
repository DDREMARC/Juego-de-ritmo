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

    fun permitida(paquete: String?, etiqueta: String? = null): Boolean {
        val p = paquete?.trim()
        if (p.isNullOrEmpty()) return false
        if (p in PAQUETES_EXCLUIDOS) return false
        if (p in PAQUETES_DE_MUSICA) return true
        val e = etiqueta?.trim()
        if (e.isNullOrEmpty()) return false
        for (r in ETIQUETAS_DE_RESPALDO) if (e.contains(r, ignoreCase = true)) return true
        return false
    }
}
