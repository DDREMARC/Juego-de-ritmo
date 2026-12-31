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

    fun cargar() {
        cantidad = 0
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
    }

    private fun poner(hash: Long, duracionMs: Int, modo: Int, p: Int, r: Int) {
        if (cantidad == MAXIMO) quitar(0)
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
    private val hashes = LongArray(CANCIONES)
    private val duraciones = IntArray(CANCIONES)
    private val segundos = FloatArray(CANCIONES)
    private var usadas = 0
    private val segundosPorModo = FloatArray(ColaDeModos.TOTAL)
    private var total = 0f
    private var ultimo = 0f
    private var avisada = false
    private var cacheCancion = -2
    private var cacheModo = -2
    private var cachePuntos = 0

    fun reiniciar() {
        usadas = 0
        for (i in 0 until CANCIONES) segundos[i] = 0f
        for (i in segundosPorModo.indices) segundosPorModo[i] = 0f
        total = 0f
        ultimo = 0f
        avisada = false
        cacheCancion = -2
        cacheModo = -2
        cachePuntos = 0
    }

    val segundosTotales: Float get() = total

    fun avanzar(tiempoJugado: Float, identificada: Boolean, hash: Long, duracionMs: Int, modo: Int) {
        var delta = tiempoJugado - ultimo
        ultimo = tiempoJugado
        if (delta <= 0f) return
        if (delta > DELTA_MAXIMO) delta = DELTA_MAXIMO
        total += delta
        if (modo in segundosPorModo.indices) segundosPorModo[modo] += delta
        if (!identificada || duracionMs <= 0) return
        var slot = -1
        for (i in 0 until usadas) {
            if (hashes[i] == hash && abs(duraciones[i] - duracionMs) <= MemoriaDeCanciones.TOLERANCIA_MS) {
                slot = i
                break
            }
        }
        if (slot < 0) {
            slot = if (usadas < CANCIONES) usadas++ else menosEscuchada()
            hashes[slot] = hash
            duraciones[slot] = duracionMs
            segundos[slot] = 0f
        }
        segundos[slot] += delta
    }

    private fun menosEscuchada(): Int {
        var m = 0
        for (i in 1 until usadas) if (segundos[i] < segundos[m]) m = i
        return m
    }

    private fun cancionDominante(): Int {
        var m = -1
        for (i in 0 until usadas) if (segundos[i] >= SEGUNDOS_EN_UNA_CANCION && (m < 0 || segundos[i] > segundos[m])) m = i
        return m
    }

    private fun modoDominante(): Int {
        var m = 0
        for (i in 1 until segundosPorModo.size) if (segundosPorModo[i] > segundosPorModo[m]) m = i
        return m
    }

    fun superoElRecord(records: RecordsDeCanciones, puntos: Int): Boolean {
        if (avisada) return false
        val c = cancionDominante()
        if (c < 0) return false
        val m = modoDominante()
        if (c != cacheCancion || m != cacheModo) {
            cacheCancion = c
            cacheModo = m
            cachePuntos = records.puntosDe(hashes[c], duraciones[c], m)
        }
        if (cachePuntos <= 0 || puntos <= cachePuntos) return false
        avisada = true
        return true
    }

    fun cerrar(records: RecordsDeCanciones, puntos: Int, racha: Int): ResultadoDeRecord? {
        if (total < SEGUNDOS_MINIMOS) return null
        val c = cancionDominante()
        if (c < 0) return null
        return records.registrar(hashes[c], duraciones[c], modoDominante(), puntos, racha)
    }

    companion object {
        const val CANCIONES = 4
        const val SEGUNDOS_MINIMOS = 15f
        const val SEGUNDOS_EN_UNA_CANCION = 30f
        const val DELTA_MAXIMO = 1f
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
