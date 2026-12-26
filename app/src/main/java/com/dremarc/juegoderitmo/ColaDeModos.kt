package com.dremarc.juegoderitmo

class ColaDeModos(
    private val azar: () -> Float,
    val total: Int = TOTAL,
    val memoria: Int = MEMORIA,
) {
    private val historial = IntArray(memoria) { VACIO }

    val actual: Int
        get() = historial[0]

    fun disponible(modo: Int): Boolean {
        for (i in 0 until memoria) if (historial[i] == modo) return false
        return true
    }

    fun disponibles(): Int {
        var n = 0
        for (m in 0 until total) if (disponible(m)) n++
        return n
    }

    fun elegir(): Int {
        val n = disponibles()
        if (n == 0) return elegirDistintoDelActual()
        var k = (azar() * n).toInt().coerceIn(0, n - 1)
        for (m in 0 until total) {
            if (!disponible(m)) continue
            if (k == 0) return m
            k--
        }
        return 0
    }

    private fun elegirDistintoDelActual(): Int {
        val n = if (actual in 0 until total) total - 1 else total
        var k = (azar() * n).toInt().coerceIn(0, n - 1)
        for (m in 0 until total) {
            if (m == actual) continue
            if (k == 0) return m
            k--
        }
        return 0
    }

    fun registrar(modo: Int) {
        if (modo !in 0 until total) return
        for (i in memoria - 1 downTo 1) historial[i] = historial[i - 1]
        historial[0] = modo
    }

    fun limpiar() {
        for (i in 0 until memoria) historial[i] = VACIO
    }

    fun guardar(): String {
        val s = StringBuilder(memoria)
        for (i in 0 until memoria) s.append(if (historial[i] in 0 until total) ('0' + historial[i]) else '-')
        return s.toString()
    }

    fun cargar(texto: String?) {
        limpiar()
        if (texto == null || texto.length != memoria) return
        for (i in 0 until memoria) {
            val c = texto[i]
            if (c == '-') continue
            val m = c - '0'
            if (m !in 0 until total) {
                limpiar()
                return
            }
            historial[i] = m
        }
    }

    companion object {
        const val ORBE = 0
        const val PIANO = 1
        const val OLA = 2
        const val NAVE = 3
        const val MONIGOTE = 4
        const val TOTAL = 5
        const val MEMORIA = 3
        private const val VACIO = -1
    }
}
