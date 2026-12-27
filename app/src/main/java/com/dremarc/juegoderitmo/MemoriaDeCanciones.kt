package com.dremarc.juegoderitmo

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.FileOutputStream
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.zip.CRC32

interface AlmacenDeBytes {
    fun leer(): ByteArray?
    fun escribir(datos: ByteArray): Boolean
}

class AlmacenEnArchivo(private val archivo: File) : AlmacenDeBytes {
    override fun leer(): ByteArray? = try {
        if (archivo.isFile) archivo.readBytes() else null
    } catch (e: Exception) {
        null
    }

    override fun escribir(datos: ByteArray): Boolean = try {
        val tmp = File(archivo.parentFile, archivo.name + ".tmp")
        FileOutputStream(tmp).use {
            it.write(datos)
            it.flush()
            it.fd.sync()
        }
        try {
            Files.move(tmp.toPath(), archivo.toPath(), StandardCopyOption.ATOMIC_MOVE)
        } catch (e: AtomicMoveNotSupportedException) {
            Files.move(tmp.toPath(), archivo.toPath(), StandardCopyOption.REPLACE_EXISTING)
        }
        true
    } catch (e: Exception) {
        false
    }
}

class MemoriaDeCanciones(private val almacen: AlmacenDeBytes, private val maxCanciones: Int = MAX_CANCIONES) {
    private class Entrada(
        val hash: Long,
        var duracionMs: Int,
        var ultimo: Int,
        var cantidad: Int,
        var notas: ByteArray,
        var mascara: ByteArray,
    )

    private val entradas = ArrayList<Entrada>()
    private var reloj = 1
    private var sucio = false
    private var cargado = false

    val tamano: Int get() { cargar(); return entradas.size }

    private fun cargar() {
        if (cargado) return
        cargado = true
        val datos = almacen.leer() ?: return
        val leidas = try { parsear(datos) } catch (e: Exception) { null }
        if (leidas != null) {
            entradas.addAll(leidas)
            for (e in leidas) if (e.ultimo >= reloj) reloj = e.ultimo + 1
        }
    }

    private fun parsear(datos: ByteArray): List<Entrada>? {
        if (datos.size < 6) return null
        val crc = CRC32()
        crc.update(datos, 0, datos.size - 4)
        val esperado = ((datos[datos.size - 4].toLong() and 0xFF) shl 24) or
            ((datos[datos.size - 3].toLong() and 0xFF) shl 16) or
            ((datos[datos.size - 2].toLong() and 0xFF) shl 8) or
            (datos[datos.size - 1].toLong() and 0xFF)
        if (crc.value != esperado) return null
        val inp = DataInputStream(ByteArrayInputStream(datos, 0, datos.size - 4))
        if (inp.readUnsignedByte() != VERSION) return null
        val n = inp.readUnsignedShort()
        if (n > maxCanciones) return null
        val out = ArrayList<Entrada>(n)
        for (i in 0 until n) {
            val hash = inp.readLong()
            val dur = inp.readInt()
            val ult = inp.readInt()
            val cant = inp.readUnsignedShort()
            val lm = inp.readUnsignedShort()
            val ln = inp.readInt()
            if (dur < 0 || cant > RegistroDeNotas.MAX_NOTAS || ln < 0 || ln > inp.available() - lm) return null
            val m = ByteArray(lm)
            inp.readFully(m)
            val nb = ByteArray(ln)
            inp.readFully(nb)
            if (NotasGuardadas.decodificar(nb, cant) == null) return null
            out.add(Entrada(hash, dur, ult, cant, nb, m))
        }
        return out
    }

    private fun buscar(hash: Long, duracionMs: Long): Entrada? {
        var mejor: Entrada? = null
        var mejorD = Long.MAX_VALUE
        for (e in entradas) {
            if (e.hash != hash) continue
            val d = Math.abs(e.duracionMs.toLong() - duracionMs)
            if (d <= TOLERANCIA_MS && d < mejorD) {
                mejor = e
                mejorD = d
            }
        }
        return mejor
    }

    fun get(hash: Long, duracionMs: Long): NotasGuardadas? {
        cargar()
        val e = buscar(hash, duracionMs) ?: return null
        e.ultimo = reloj++
        sucio = true
        return NotasGuardadas.decodificar(e.notas, e.cantidad)
    }

    fun cobertura(hash: Long, duracionMs: Long): Float {
        cargar()
        val e = buscar(hash, duracionMs) ?: return 0f
        return coberturaDe(e.mascara, e.duracionMs)
    }

    fun put(hash: Long, duracionMs: Long, registro: RegistroDeNotas): Boolean =
        put(hash, duracionMs, registro.aNotas(), registro.mascaraCopia())

    fun put(hash: Long, duracionMs: Long, notas: NotasGuardadas, mascara: ByteArray, fusionar: Boolean = true): Boolean {
        cargar()
        if (duracionMs <= 0L || duracionMs > RegistroDeNotas.MAX_DURACION_MS || notas.cantidad == 0) return false
        val viejo = buscar(hash, duracionMs)
        if (viejo == null) {
            val nueva = Entrada(hash, duracionMs.toInt(), reloj++, notas.cantidad, notas.codificar(), mascara.copyOf())
            entradas.add(nueva)
            while (entradas.size > maxCanciones) {
                var idx = 0
                for (i in 1 until entradas.size) if (entradas[i].ultimo < entradas[idx].ultimo) idx = i
                entradas.removeAt(idx)
            }
            sucio = true
            return true
        }
        viejo.ultimo = reloj++
        sucio = true
        if (!fusionar) {
            if (coberturaDe(mascara, duracionMs.toInt()) <= coberturaDe(viejo.mascara, viejo.duracionMs)) return false
            viejo.notas = notas.codificar()
            viejo.cantidad = notas.cantidad
            viejo.mascara = mascara.copyOf()
            viejo.duracionMs = duracionMs.toInt()
            return true
        }
        val ant = NotasGuardadas.decodificar(viejo.notas, viejo.cantidad) ?: NotasGuardadas.VACIAS
        val covNueva = coberturaDe(mascara, duracionMs.toInt())
        val covVieja = coberturaDe(viejo.mascara, viejo.duracionMs)
        val bits = maxOf(mascara.size, viejo.mascara.size) * 8
        val usaNueva = BooleanArray(bits)
        var alguno = false
        val uni = ByteArray(maxOf(mascara.size, viejo.mascara.size))
        for (b in 0 until bits) {
            val n = bit(mascara, b)
            val v = bit(viejo.mascara, b)
            if (n && (!v || covNueva > covVieja)) {
                usaNueva[b] = true
                alguno = true
            }
            if (n || v) uni[b shr 3] = (uni[b shr 3].toInt() or (1 shl (b and 7))).toByte()
        }
        if (!alguno) return false
        val t = IntArray(minOf(ant.cantidad + notas.cantidad, RegistroDeNotas.MAX_NOTAS))
        val k = ByteArray(t.size)
        var i = 0
        var j = 0
        var n = 0
        while (n < t.size) {
            while (i < ant.cantidad && usaNueva.getOrElse(ant.tiempos[i] / 1000) { false }) i++
            while (j < notas.cantidad && !usaNueva.getOrElse(notas.tiempos[j] / 1000) { false }) j++
            val hayA = i < ant.cantidad
            val hayN = j < notas.cantidad
            if (!hayA && !hayN) break
            if (hayA && (!hayN || ant.tiempos[i] <= notas.tiempos[j])) {
                t[n] = ant.tiempos[i]
                k[n] = ant.teclas[i]
                i++
            } else {
                t[n] = notas.tiempos[j]
                k[n] = notas.teclas[j]
                j++
            }
            n++
        }
        val res = NotasGuardadas(t, k, n)
        viejo.notas = res.codificar()
        viejo.cantidad = n
        viejo.mascara = uni
        if (covNueva > covVieja) viejo.duracionMs = duracionMs.toInt()
        return true
    }

    fun save(): Boolean {
        cargar()
        if (!sucio) return true
        val bos = ByteArrayOutputStream(entradas.sumOf { it.notas.size + it.mascara.size + 24 } + 16)
        val out = DataOutputStream(bos)
        out.writeByte(VERSION)
        out.writeShort(entradas.size)
        for (e in entradas) {
            out.writeLong(e.hash)
            out.writeInt(e.duracionMs)
            out.writeInt(e.ultimo)
            out.writeShort(e.cantidad)
            out.writeShort(e.mascara.size)
            out.writeInt(e.notas.size)
            out.write(e.mascara)
            out.write(e.notas)
        }
        out.flush()
        val cuerpo = bos.toByteArray()
        val crc = CRC32()
        crc.update(cuerpo, 0, cuerpo.size)
        val fin = ByteArray(cuerpo.size + 4)
        System.arraycopy(cuerpo, 0, fin, 0, cuerpo.size)
        val c = crc.value
        fin[cuerpo.size] = (c shr 24).toByte()
        fin[cuerpo.size + 1] = (c shr 16).toByte()
        fin[cuerpo.size + 2] = (c shr 8).toByte()
        fin[cuerpo.size + 3] = c.toByte()
        val ok = almacen.escribir(fin)
        if (ok) sucio = false
        return ok
    }

    private fun bit(m: ByteArray, b: Int): Boolean = (b shr 3) < m.size && (m[b shr 3].toInt() and (1 shl (b and 7))) != 0

    private fun coberturaDe(m: ByteArray, duracionMs: Int): Float {
        val buckets = (duracionMs + 999) / 1000
        if (buckets <= 0) return 0f
        var c = 0
        for (b in 0 until buckets) if (bit(m, b)) c++
        return c.toFloat() / buckets
    }

    companion object {
        const val MAX_CANCIONES = 200
        const val VERSION = 1
        const val TOLERANCIA_MS = 2000L

        fun clave(titulo: String, artista: String): Long {
            var h = -0x340d631b7bdddcdbL
            h = mezclar(h, titulo)
            h = mezclar(h, artista)
            return h
        }

        private fun mezclar(inicio: Long, s: String): Long {
            var h = inicio
            for (c in s) {
                if (c.isLetterOrDigit()) {
                    h = (h xor c.lowercaseChar().code.toLong()) * 0x100000001b3L
                }
            }
            return (h xor 124L) * 0x100000001b3L
        }
    }
}

class AlineadorDeNotas {
    private val tiemposVivos = IntArray(VENTANA)
    private val teclasVivas = ByteArray(VENTANA)
    private var n = 0
    private var cabeza = 0
    private val diffs = IntArray(VENTANA * 24)
    private var ultimaPos = Long.MIN_VALUE
    private var retrocesoPendiente = false

    var desfaseMs = 0
        private set
    var confianza = 0f
        private set

    fun reiniciar() {
        n = 0
        cabeza = 0
        confianza = 0f
        ultimaPos = Long.MIN_VALUE
        retrocesoPendiente = false
    }

    fun alPosicion(posMs: Long) {
        val u = ultimaPos
        if (u == Long.MIN_VALUE) {
            ultimaPos = posMs
            return
        }
        val d = posMs - u
        if (d < -SALTO_ATRAS_MS && !retrocesoPendiente) {
            retrocesoPendiente = true
            return
        }
        retrocesoPendiente = false
        ultimaPos = posMs
        if (d < -SALTO_ATRAS_MS || d > SALTO_ADELANTE_MS) {
            n = 0
            cabeza = 0
            confianza = 0f
        }
    }

    fun onHit(posMs: Long, tecla: Int, notas: NotasGuardadas) {
        if (tecla < 0 || tecla >= RegistroDeNotas.TECLAS) return
        tiemposVivos[cabeza] = posMs.toInt()
        teclasVivas[cabeza] = tecla.toByte()
        cabeza = (cabeza + 1) % VENTANA
        if (n < VENTANA) n++
        if (n >= MIN_GOLPES && notas.cantidad > 0) estimar(notas)
    }

    private fun estimar(notas: NotasGuardadas) {
        var m = 0
        for (h in 0 until n) {
            val t = tiemposVivos[h]
            val k = teclasVivas[h]
            var i = notas.primeroDesde(t - RANGO_MS)
            while (i < notas.cantidad && notas.tiempos[i] <= t + RANGO_MS && m < diffs.size) {
                if (notas.teclas[i] == k) diffs[m++] = t - notas.tiempos[i]
                i++
            }
        }
        if (m == 0) {
            confianza = 0f
            return
        }
        ordenar(m)
        var mejorIni = 0
        var mejorCnt = 0
        var j = 0
        for (i in 0 until m) {
            while (diffs[i] - diffs[j] > ANCHO_MS) j++
            if (i - j + 1 > mejorCnt) {
                mejorCnt = i - j + 1
                mejorIni = j
            }
        }
        desfaseMs = diffs[mejorIni + mejorCnt / 2]
        confianza = minOf(1f, mejorCnt.toFloat() / n.toFloat())
    }

    private fun ordenar(m: Int) {
        for (i in 1 until m) {
            val v = diffs[i]
            var j = i - 1
            while (j >= 0 && diffs[j] > v) {
                diffs[j + 1] = diffs[j]
                j--
            }
            diffs[j + 1] = v
        }
    }

    companion object {
        const val VENTANA = 16
        const val MIN_GOLPES = 6
        const val RANGO_MS = 300
        const val ANCHO_MS = 40
        const val SALTO_ATRAS_MS = 500L
        const val SALTO_ADELANTE_MS = 3000L
    }
}
