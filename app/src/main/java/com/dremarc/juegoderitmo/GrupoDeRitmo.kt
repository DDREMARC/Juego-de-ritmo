package com.dremarc.juegoderitmo

object GrupoDeRitmo {
    const val SIN_DATOS = -1
    const val TRANQUILA = 0
    const val MEDIA = 1
    const val RAPIDA = 2
    const val MUY_RAPIDA = 3
    const val CANTIDAD = 4

    val NOMBRES = arrayOf("Tranquila", "Media", "Rápida", "Muy rápida")
    val NOMBRES_DEL_FILTRO = arrayOf("Tranquilas", "Medias", "Rápidas", "Muy rápidas")

    const val BPM_MINIMO = 70f
    const val BPM_MAXIMO = 140f
    const val BPM_DE_REFERENCIA = 105f
    const val NOTAS_POR_SEGUNDO_DE_REFERENCIA = 2f
    const val NOTAS_MINIMAS = 12
    const val PORCENTAJE_MINIMO = 20
    const val LIMITE_TRANQUILA = 0.75f
    const val LIMITE_MEDIA = 1.05f
    const val LIMITE_RAPIDA = 1.4f

    fun nombre(grupo: Int): String = if (grupo in 0 until CANTIDAD) NOMBRES[grupo] else ""

    fun pulsosPorMinuto(periodoMs: Float): Float {
        if (!(periodoMs > 0f)) return 0f
        var b = 60000f / periodoMs
        while (b < BPM_MINIMO) b *= 2f
        while (b >= BPM_MAXIMO) b /= 2f
        return b
    }

    fun notasPorSegundo(notas: Int, duracionMs: Int, porcentaje: Int): Float {
        if (notas < NOTAS_MINIMAS || duracionMs <= 0) return 0f
        val p = if (porcentaje < 0) 100 else porcentaje
        if (p < PORCENTAJE_MINIMO) return 0f
        val segundos = duracionMs / 1000f * min(p, 100) / 100f
        return notas / segundos
    }

    fun velocidad(bpm: Float, notasPorSegundo: Float): Float {
        val a = bpm > 0f
        val b = notasPorSegundo > 0f
        val vb = bpm / BPM_DE_REFERENCIA
        val vn = notasPorSegundo / NOTAS_POR_SEGUNDO_DE_REFERENCIA
        return when {
            a && b -> 0.5f * vb + 0.5f * vn
            a -> vb
            b -> vn
            else -> 0f
        }
    }

    fun clasificar(periodoMs: Float, notas: Int, duracionMs: Int, porcentaje: Int): Int {
        val bpm = pulsosPorMinuto(periodoMs)
        val nps = notasPorSegundo(notas, duracionMs, porcentaje)
        if (bpm <= 0f && nps <= 0f) return SIN_DATOS
        val v = velocidad(bpm, nps)
        return when {
            v < LIMITE_TRANQUILA -> TRANQUILA
            v < LIMITE_MEDIA -> MEDIA
            v < LIMITE_RAPIDA -> RAPIDA
            else -> MUY_RAPIDA
        }
    }

    private fun min(a: Int, b: Int): Int = if (a < b) a else b
}

class FiltroDeRitmo {
    var indice = 0
        private set

    val textoDelBoton: String
        get() = TEXTOS[indice]

    val activo: Boolean
        get() = indice != 0

    fun alternar() {
        indice = (indice + 1) % TEXTOS.size
    }

    fun acepta(grupo: Int): Boolean = indice == 0 || grupo == indice - 1

    companion object {
        const val TEXTO_TODAS = "Ritmo: Todas"
        val TEXTOS = Array(GrupoDeRitmo.CANTIDAD + 1) {
            if (it == 0) TEXTO_TODAS else "Ritmo: " + GrupoDeRitmo.NOMBRES_DEL_FILTRO[it - 1]
        }
    }
}
