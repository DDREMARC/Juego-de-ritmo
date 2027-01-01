package com.dremarc.juegoderitmo

import kotlin.math.abs

object EstiloDePuntajes {
    val ORO = floatArrayOf(255f / 255f, 176f / 255f, 60f / 255f)
    val PLATA = floatArrayOf(208f / 255f, 206f / 255f, 196f / 255f)
    val BRONCE = floatArrayOf(200f / 255f, 130f / 255f, 80f / 255f)
    val RESTO = floatArrayOf(122f / 255f, 122f / 255f, 115f / 255f)

    const val NUMERO_DEL_PRIMERO = 120f
    const val NUMERO_DEL_RESTO = 96f
    const val NOMBRE = 74f
    const val DETALLE = 46f
    const val PUNTAJE_DEL_PRIMERO = 84f
    const val PUNTAJE_DEL_RESTO = 72f

    fun colorDelNumero(puesto: Int): FloatArray = when (puesto) {
        0 -> ORO
        1 -> PLATA
        2 -> BRONCE
        else -> RESTO
    }

    fun tamanoDelNumero(puesto: Int): Float = if (puesto == 0) NUMERO_DEL_PRIMERO else NUMERO_DEL_RESTO

    fun tamanoDelPuntaje(puesto: Int): Float = if (puesto == 0) PUNTAJE_DEL_PRIMERO else PUNTAJE_DEL_RESTO

    fun esVerde(puesto: Int): Boolean = puesto == 0
}

enum class AvisoDePuntajes { NINGUNO, CARGANDO, SIN_PUNTAJES, SIN_PUNTAJES_EN_EL_MODO }

class ListaDePuntajes(private val records: RecordsDeCanciones) {
    val titulos = Array(RecordsDeCanciones.MAXIMO) { "" }
    val detalles = Array(RecordsDeCanciones.MAXIMO) { "" }
    val textosDePuntos = Array(RecordsDeCanciones.MAXIMO) { "" }
    val puntos = IntArray(RecordsDeCanciones.MAXIMO)
    val rachas = IntArray(RecordsDeCanciones.MAXIMO)
    val modos = IntArray(RecordsDeCanciones.MAXIMO)
    val borradas = BooleanArray(RecordsDeCanciones.MAXIMO)

    var filtro = TODOS
        private set
    var cantidad = 0
        private set
    var mejor = 0
        private set
    var textoDelMejor = TextosDeLaLista.SIN_MEJOR
        private set
    var aviso = AvisoDePuntajes.CARGANDO
        private set
    var reconstrucciones = 0
        private set

    private var versionVista = -1
    private var instantaneaVista: InstantaneaDeCanciones? = null
    private var filtroVisto = -2
    private var cargada = false
    private val orden = IntArray(RecordsDeCanciones.MAXIMO)
    private val cabezas = HashMap<Long, Int>()
    private var enlaces = IntArray(0)

    fun fijarFiltro(nuevo: Int): Boolean {
        val f = nuevo.coerceIn(0, TextosDeLaLista.FILTROS_DE_PUNTAJES.size - 1)
        if (f == filtro) return false
        filtro = f
        return true
    }

    fun numero(puesto: Int): String = NUMEROS[puesto]

    fun actualizar(instantanea: InstantaneaDeCanciones?): Boolean {
        if (cargada && versionVista == records.version && instantanea === instantaneaVista && filtro == filtroVisto) return false
        versionVista = records.version
        instantaneaVista = instantanea
        filtroVisto = filtro
        cargada = true
        reconstrucciones++
        if (instantanea == null) {
            cantidad = 0
            mejor = 0
            textoDelMejor = TextosDeLaLista.SIN_MEJOR
            aviso = AvisoDePuntajes.CARGANDO
            return true
        }
        indexar(instantanea)
        var n = 0
        for (i in 0 until records.cantidad) {
            if (filtro != TODOS && records.modoEn(i) != filtro - 1) continue
            orden[n++] = i
        }
        ordenar(n)
        cantidad = n
        for (k in 0 until n) llenar(k, orden[k], instantanea)
        mejor = if (n > 0) puntos[0] else 0
        textoDelMejor = if (n > 0) TextosDeLaLista.puntos(mejor) else TextosDeLaLista.SIN_MEJOR
        aviso = when {
            n > 0 -> AvisoDePuntajes.NINGUNO
            records.cantidad == 0 -> AvisoDePuntajes.SIN_PUNTAJES
            else -> AvisoDePuntajes.SIN_PUNTAJES_EN_EL_MODO
        }
        return true
    }

    fun textoDelAviso(): String = when (aviso) {
        AvisoDePuntajes.NINGUNO -> ""
        AvisoDePuntajes.CARGANDO -> TextosDeLaLista.CARGANDO_PUNTAJES
        AvisoDePuntajes.SIN_PUNTAJES -> TextosDeLaLista.SIN_PUNTAJES
        AvisoDePuntajes.SIN_PUNTAJES_EN_EL_MODO -> TextosDeLaLista.SIN_PUNTAJES_EN_EL_MODO
    }

    private fun indexar(s: InstantaneaDeCanciones) {
        cabezas.clear()
        if (enlaces.size < s.cantidad) enlaces = IntArray(s.cantidad)
        val n = minOf(s.cantidad, s.hashes.size)
        for (i in n - 1 downTo 0) {
            enlaces[i] = cabezas[s.hashes[i]] ?: -1
            cabezas[s.hashes[i]] = i
        }
    }

    private fun buscar(s: InstantaneaDeCanciones, hash: Long, duracion: Int): Int {
        var i = cabezas[hash] ?: return -1
        while (i >= 0) {
            if (i < s.duraciones.size && abs(s.duraciones[i] - duracion) <= MemoriaDeCanciones.TOLERANCIA_MS) return i
            i = enlaces[i]
        }
        return -1
    }

    private fun ordenar(n: Int) {
        var i = 1
        while (i < n) {
            val x = orden[i]
            var j = i - 1
            while (j >= 0 && vaAntes(x, orden[j])) {
                orden[j + 1] = orden[j]
                j--
            }
            orden[j + 1] = x
            i++
        }
    }

    private fun vaAntes(a: Int, b: Int): Boolean {
        val pa = records.puntosEn(a)
        val pb = records.puntosEn(b)
        if (pa != pb) return pa > pb
        val ra = records.rachaEn(a)
        val rb = records.rachaEn(b)
        if (ra != rb) return ra > rb
        return a > b
    }

    private fun llenar(k: Int, r: Int, s: InstantaneaDeCanciones) {
        val j = buscar(s, records.hashEn(r), records.duracionEn(r))
        val borrada = j < 0
        val nombre = if (borrada) "" else s.titulos[j]
        val artista = if (borrada) "" else s.artistas[j]
        titulos[k] = when {
            borrada -> TextosDeLaLista.CANCION_BORRADA
            nombre.isEmpty() -> TextosDeLaLista.CANCION_SIN_NOMBRE
            else -> nombre
        }
        borradas[k] = borrada
        modos[k] = records.modoEn(r)
        puntos[k] = records.puntosEn(r)
        rachas[k] = records.rachaEn(r)
        detalles[k] = TextosDeLaLista.detalleDePuntaje(artista, modos[k], rachas[k])
        textosDePuntos[k] = TextosDeLaLista.puntos(puntos[k])
    }

    companion object {
        const val TODOS = 0
        val NUMEROS = Array(RecordsDeCanciones.MAXIMO + 1) { (it + 1).toString() }
    }
}
