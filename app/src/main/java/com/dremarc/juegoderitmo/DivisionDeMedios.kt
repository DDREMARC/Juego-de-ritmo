package com.dremarc.juegoderitmo

class DivisionDeMedios(private val segmentoMs: Int = SEGMENTO_MS) {
    private val tiempos = IntArray(CAPACIDAD_DEL_BUFFER)
    private val teclas = ByteArray(CAPACIDAD_DEL_BUFFER)
    private val clavesEnCache = LongArray(CAPACIDAD_DE_LA_CACHE) { Long.MIN_VALUE }
    private val carrilesEnCache = IntArray(CAPACIDAD_DE_LA_CACHE)
    private var siguiente = 0
    private var proximoEnVivo = NivelDeTeclas.CARRIL_DE_LOS_MEDIOS

    fun siguienteEnVivo(): Int {
        val carril = proximoEnVivo
        proximoEnVivo = if (carril == NivelDeTeclas.CARRIL_DE_LOS_MEDIOS) NivelDeTeclas.CARRIL_DIVIDIDO else NivelDeTeclas.CARRIL_DE_LOS_MEDIOS
        return carril
    }

    fun reiniciar() {
        proximoEnVivo = NivelDeTeclas.CARRIL_DE_LOS_MEDIOS
        java.util.Arrays.fill(clavesEnCache, Long.MIN_VALUE)
        siguiente = 0
    }

    fun carrilDe(fuente: FuenteDeNotasGuardadas, notaMs: Long): Int {
        for (i in 0 until CAPACIDAD_DE_LA_CACHE) if (clavesEnCache[i] == notaMs) return carrilesEnCache[i]
        val carril = if (notasDeLosMediosAntes(fuente, notaMs) % 2 == 0) NivelDeTeclas.CARRIL_DE_LOS_MEDIOS else NivelDeTeclas.CARRIL_DIVIDIDO
        clavesEnCache[siguiente] = notaMs
        carrilesEnCache[siguiente] = carril
        siguiente = (siguiente + 1) % CAPACIDAD_DE_LA_CACHE
        return carril
    }

    private fun notasDeLosMediosAntes(fuente: FuenteDeNotasGuardadas, notaMs: Long): Int {
        val desfase = fuente.desfaseMs.toLong()
        val inicio = desfase + Math.floorDiv(notaMs - desfase, segmentoMs.toLong()) * segmentoMs
        var desde = inicio
        var cuenta = 0
        while (desde < notaMs) {
            val n = fuente.entre(desde, notaMs - desde, tiempos, teclas)
            for (j in 0 until n) {
                if (tiempos[j] >= notaMs) break
                if (teclas[j].toInt() == NivelDeTeclas.CARRIL_DE_LOS_MEDIOS) cuenta++
            }
            if (n < tiempos.size) break
            desde = tiempos[n - 1] + 1L
        }
        return cuenta
    }

    companion object {
        const val SEGMENTO_MS = 2000
        private const val CAPACIDAD_DEL_BUFFER = 128
        private const val CAPACIDAD_DE_LA_CACHE = 64
    }
}
