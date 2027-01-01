package com.dremarc.juegoderitmo

import kotlin.math.abs
import kotlin.math.max

interface AlmacenDeRecords {
    fun leer(): String

    fun escribir(texto: String)
}

class ResultadoDeRecord(
    val hayPrevio: Boolean,
    val previoPuntos: Int,
    val previoRacha: Int,
    val puntos: Int,
    val racha: Int,
    val puntosNuevos: Boolean,
    val rachaNueva: Boolean,
) {
    val nuevo: Boolean get() = puntosNuevos || rachaNueva
}

class RecordsDeCanciones(private val almacen: AlmacenDeRecords) {
    private val hashes = LongArray(MAXIMO)
    private val duraciones = IntArray(MAXIMO)
    private val modos = IntArray(MAXIMO)
    private val puntos = IntArray(MAXIMO)
    private val rachas = IntArray(MAXIMO)
    var cantidad = 0
        private set
    var version = 0
        private set

    fun hashEn(i: Int): Long = hashes[i]

    fun duracionEn(i: Int): Int = duraciones[i]

    fun modoEn(i: Int): Int = modos[i]

    fun puntosEn(i: Int): Int = puntos[i]

    fun rachaEn(i: Int): Int = rachas[i]

    fun cargar() {
        cantidad = 0
        version++
        val texto = try {
            almacen.leer()
        } catch (e: RuntimeException) {
            ""
        }
        if (texto.isEmpty() || texto.length > MAXIMO_DE_TEXTO) return
        for (trozo in texto.split(';')) leerEntrada(trozo)
    }

    private fun leerEntrada(trozo: String) {
        val partes = trozo.split(':')
        if (partes.size != 3) return
        val hash = try {
            java.lang.Long.parseUnsignedLong(partes[0], 16)
        } catch (e: NumberFormatException) {
            return
        }
        val duracion = partes[1].toIntOrNull() ?: return
        val valores = partes[2].split('=')
        if (valores.size != 2) return
        val modo = valores[0].toIntOrNull() ?: return
        val numeros = valores[1].split(',')
        if (numeros.size != 2) return
        val p = numeros[0].toIntOrNull() ?: return
        val r = numeros[1].toIntOrNull() ?: return
        if (duracion <= 0 || modo !in 0 until ColaDeModos.TOTAL || p < 0 || r < 0) return
        val pos = buscar(hash, duracion, modo)
        var mejorP = p
        var mejorR = r
        if (pos >= 0) {
            mejorP = max(p, puntos[pos])
            mejorR = max(r, rachas[pos])
            quitar(pos)
        }
        poner(hash, duracion, modo, mejorP, mejorR)
    }

    fun buscar(hash: Long, duracionMs: Int, modo: Int): Int {
        for (i in 0 until cantidad) {
            if (hashes[i] == hash && modos[i] == modo && abs(duraciones[i] - duracionMs) <= MemoriaDeCanciones.TOLERANCIA_MS) return i
        }
        return -1
    }

    fun puntosDe(hash: Long, duracionMs: Int, modo: Int): Int {
        val i = buscar(hash, duracionMs, modo)
        return if (i < 0) 0 else puntos[i]
    }

    fun rachaDe(hash: Long, duracionMs: Int, modo: Int): Int {
        val i = buscar(hash, duracionMs, modo)
        return if (i < 0) 0 else rachas[i]
    }

    fun mejorDe(hash: Long, duracionMs: Int, salida: IntArray): Boolean {
        var hay = false
        for (i in 0 until cantidad) {
            if (hashes[i] != hash || abs(duraciones[i] - duracionMs) > MemoriaDeCanciones.TOLERANCIA_MS) continue
            if (!hay || puntos[i] > salida[1]) {
                salida[0] = modos[i]
                salida[1] = puntos[i]
                salida[2] = rachas[i]
                hay = true
            }
        }
        return hay
    }

    fun registrar(hash: Long, duracionMs: Int, modo: Int, nuevosPuntos: Int, nuevaRacha: Int): ResultadoDeRecord {
        val p = max(0, nuevosPuntos)
        val r = max(0, nuevaRacha)
        val pos = buscar(hash, duracionMs, modo)
        val hayPrevio = pos >= 0
        val previoPuntos = if (hayPrevio) puntos[pos] else 0
        val previoRacha = if (hayPrevio) rachas[pos] else 0
        val mejorPuntos = max(p, previoPuntos)
        val mejorRacha = max(r, previoRacha)
        val duracionGuardada = if (hayPrevio) duraciones[pos] else duracionMs
        if (hayPrevio) quitar(pos)
        poner(hash, duracionGuardada, modo, mejorPuntos, mejorRacha)
        return ResultadoDeRecord(
            hayPrevio, previoPuntos, previoRacha, mejorPuntos, mejorRacha,
            hayPrevio && previoPuntos > 0 && p > previoPuntos,
            hayPrevio && previoRacha > 0 && r > previoRacha,
        )
    }

    fun borrar(hash: Long, duracionMs: Int): Boolean {
        var quito = false
        var i = 0
        while (i < cantidad) {
            if (hashes[i] == hash && abs(duraciones[i] - duracionMs) <= MemoriaDeCanciones.TOLERANCIA_MS) {
                quitar(i)
                quito = true
            } else {
                i++
            }
        }
        return quito
    }

    fun guardar() {
        try {
            almacen.escribir(codificar())
        } catch (e: RuntimeException) {
        }
    }

    fun codificar(): String {
        val s = StringBuilder(cantidad * 28)
        for (i in 0 until cantidad) {
            if (i > 0) s.append(';')
            s.append(java.lang.Long.toHexString(hashes[i])).append(':').append(duraciones[i]).append(':')
                .append(modos[i]).append('=').append(puntos[i]).append(',').append(rachas[i])
        }
        return s.toString()
    }

    private fun quitar(pos: Int) {
        for (i in pos until cantidad - 1) copiar(i + 1, i)
        cantidad--
        version++
    }

    private fun posicionDelMenor(): Int {
        var menor = 0
        for (i in 1 until cantidad) if (puntos[i] < puntos[menor]) menor = i
        return menor
    }

    private fun poner(hash: Long, duracionMs: Int, modo: Int, p: Int, r: Int) {
        if (cantidad == MAXIMO) quitar(posicionDelMenor())
        version++
        hashes[cantidad] = hash
        duraciones[cantidad] = duracionMs
        modos[cantidad] = modo
        puntos[cantidad] = p
        rachas[cantidad] = r
        cantidad++
    }

    private fun copiar(de: Int, a: Int) {
        hashes[a] = hashes[de]
        duraciones[a] = duraciones[de]
        modos[a] = modos[de]
        puntos[a] = puntos[de]
        rachas[a] = rachas[de]
    }

    companion object {
        const val MAXIMO = 400
        const val MAXIMO_DE_TEXTO = MAXIMO * 64
    }
}

class CorridaParaRecord {
    private var hash = 0L
    private var duracion = 0
    private var titulo = ""
    private var identificada = false
    private var iniciada = false
    private var cerrada = false
    private var reabrir = false
    private var segundosCancion = 0f
    private var puntosBase = 0
    private var rachaMaxima = 0
    private val segundosPorModo = FloatArray(ColaDeModos.TOTAL)
    private var total = 0f
    private var ultimoTiempo = 0f
    private var canciones = 0
    private var cierrePendiente = false
    private var avisada = false
    private var cacheModo = -2
    private var cachePuntos = 0

    var hayUltima = false
        private set
    var ultimaPuntos = 0
        private set
    var ultimaRacha = 0
        private set
    var ultimaSegundos = 0f
        private set
    var ultimaTitulo = ""
        private set
    var ultimaResultado: ResultadoDeRecord? = null
        private set

    fun reiniciar() {
        hash = 0L
        duracion = 0
        titulo = ""
        identificada = false
        iniciada = false
        cerrada = false
        reabrir = false
        segundosCancion = 0f
        puntosBase = 0
        rachaMaxima = 0
        for (i in segundosPorModo.indices) segundosPorModo[i] = 0f
        total = 0f
        ultimoTiempo = 0f
        canciones = 0
        cierrePendiente = false
        avisada = false
        cacheModo = -2
        cachePuntos = 0
        hayUltima = false
        ultimaPuntos = 0
        ultimaRacha = 0
        ultimaSegundos = 0f
        ultimaTitulo = ""
        ultimaResultado = null
    }

    val segundosTotales: Float get() = total

    val cancionesCerradas: Int get() = canciones

    fun consumirCierre(): Boolean {
        val c = cierrePendiente
        cierrePendiente = false
        return c
    }

    fun reabrirCancion() {
        if (cerrada) reabrir = true
    }

    private fun mismaCancion(h: Long, d: Int): Boolean = hash == h && abs(duracion - d) <= MemoriaDeCanciones.TOLERANCIA_MS

    private fun abrir(esIdentificada: Boolean, h: Long, d: Int, t: String, puntos: Int) {
        identificada = esIdentificada && d > 0
        hash = h
        duracion = d
        titulo = t
        iniciada = true
        cerrada = false
        reabrir = false
        segundosCancion = 0f
        puntosBase = puntos
        rachaMaxima = 0
        for (i in segundosPorModo.indices) segundosPorModo[i] = 0f
        avisada = false
        cacheModo = -2
        cachePuntos = 0
    }

    fun avanzar(
        tiempoJugado: Float,
        esIdentificada: Boolean,
        h: Long,
        d: Int,
        modo: Int,
        puntos: Int,
        racha: Int,
        t: String,
        records: RecordsDeCanciones,
    ) {
        var delta = tiempoJugado - ultimoTiempo
        ultimoTiempo = tiempoJugado
        if (delta <= 0f) return
        if (delta > DELTA_MAXIMO) delta = DELTA_MAXIMO
        total += delta
        val ident = esIdentificada && d > 0
        if (!iniciada) {
            abrir(ident, h, d, t, puntos)
        } else if (cerrada) {
            if (reabrir || (ident && !mismaCancion(h, d))) abrir(ident, h, d, t, puntos)
        } else if (ident) {
            if (!identificada) {
                identificada = true
                hash = h
                duracion = d
                titulo = t
            } else if (!mismaCancion(h, d)) {
                cerrarCancion(records, puntos)
                abrir(true, h, d, t, puntos)
            }
        }
        if (cerrada) return
        segundosCancion += delta
        if (modo in segundosPorModo.indices) segundosPorModo[modo] += delta
        if (racha > rachaMaxima) rachaMaxima = racha
    }

    private fun modoDominante(): Int {
        var m = 0
        for (i in 1 until segundosPorModo.size) if (segundosPorModo[i] > segundosPorModo[m]) m = i
        return m
    }

    fun superoElRecord(records: RecordsDeCanciones, puntos: Int): Boolean {
        if (avisada || !iniciada || cerrada || !identificada || segundosCancion < SEGUNDOS_EN_UNA_CANCION) return false
        val m = modoDominante()
        if (m != cacheModo) {
            cacheModo = m
            cachePuntos = records.puntosDe(hash, duracion, m)
        }
        if (cachePuntos <= 0 || puntos - puntosBase <= cachePuntos) return false
        avisada = true
        return true
    }

    fun cerrarCancion(records: RecordsDeCanciones, puntos: Int): ResultadoDeRecord? {
        if (!iniciada || cerrada) return null
        cerrada = true
        if (segundosCancion < SEGUNDOS_MINIMOS) return null
        canciones++
        val p = if (puntos > puntosBase) puntos - puntosBase else 0
        var r: ResultadoDeRecord? = null
        if (identificada) {
            r = records.registrar(hash, duracion, modoDominante(), p, rachaMaxima)
            cierrePendiente = true
        }
        hayUltima = true
        ultimaPuntos = p
        ultimaRacha = rachaMaxima
        ultimaSegundos = segundosCancion
        ultimaTitulo = titulo
        ultimaResultado = r
        return r
    }

    fun cerrarAlTerminar(records: RecordsDeCanciones, puntos: Int): ResultadoDeRecord? {
        if (iniciada && !cerrada) cerrarCancion(records, puntos)
        return if (hayUltima) ultimaResultado else null
    }

    companion object {
        const val SEGUNDOS_MINIMOS = 15f
        const val SEGUNDOS_EN_UNA_CANCION = 30f
        const val DELTA_MAXIMO = 1f
    }
}

class AvisoDeFinDeCancion {
    private var clave = 0L
    private var disparado = false

    fun reiniciar() {
        clave = 0L
        disparado = false
    }

    fun actualizar(nuevaClave: Long, duracionMs: Long, posicionMs: Long): Int {
        if (nuevaClave != clave) {
            clave = nuevaClave
            disparado = false
        }
        if (duracionMs < DURACION_MINIMA_MS) return NADA
        if (!disparado) {
            if (posicionMs > 0L && posicionMs >= duracionMs - ANTES_DEL_FINAL_MS) {
                disparado = true
                return FIN
            }
        } else if (posicionMs < duracionMs - REARME_MS) {
            disparado = false
            return REINICIO
        }
        return NADA
    }

    companion object {
        const val NADA = 0
        const val FIN = 1
        const val REINICIO = 2
        const val ANTES_DEL_FINAL_MS = 1000L
        const val REARME_MS = 5000L
        const val DURACION_MINIMA_MS = 20_000L
    }
}

object TextosDeRecord {
    const val NUEVO = "¡Récord nuevo!"
    const val SUPERADO = "¡Récord superado!"

    fun linea(r: ResultadoDeRecord): String = "Récord: ${r.puntos} puntos · racha ${r.racha}"

    fun nuevo(r: ResultadoDeRecord): String = when {
        r.puntosNuevos && r.rachaNueva -> "$NUEVO Antes: ${r.previoPuntos} puntos · racha ${r.previoRacha}"
        r.puntosNuevos -> "$NUEVO Puntos, antes ${r.previoPuntos}"
        r.rachaNueva -> "$NUEVO Racha, antes ${r.previoRacha}"
        else -> ""
    }
}
