package com.dremarc.juegoderitmo

import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.IOException
import java.util.zip.CRC32

class CancionesPlano(val n: Int) {
    var migrada = false
    val hashes = LongArray(n)
    val duraciones = IntArray(n)
    val ultimos = LongArray(n)
    val cantidades = IntArray(n)
    val escuchas = IntArray(n)
    val periodos = FloatArray(n)
    val fases = FloatArray(n)
    val confianzas = IntArray(n)
    val titulos = Array(n) { CodecDeCanciones.VACIO }
    val artistas = Array(n) { CodecDeCanciones.VACIO }
    val mascaras = Array(n) { CodecDeCanciones.VACIO }
    val notas = Array(n) { CodecDeCanciones.VACIO }
    val votos = Array(n) { CodecDeCanciones.VACIO }
    val duracionesDeNotas = Array(n) { CodecDeCanciones.VACIO }
}

object CodecDeCanciones {
    const val VERSION = 4
    const val VERSION_3 = 3
    const val VERSION_2 = 2
    const val VERSION_1 = 1
    const val MAX_MASCARA = 512
    const val MAX_BYTES_DE_NOTAS = RegistroDeNotas.MAX_NOTAS * 5 + 1
    const val MAX_BYTES_DE_CADENA = 512
    const val MAX_ESCUCHAS = 100_000
    val VACIO = ByteArray(0)

    fun decodificar(datos: ByteArray): CancionesPlano? {
        if (MotorNativo.codecActivo) {
            try {
                return MotorNativo.decodificar(datos)
            } catch (e: Throwable) {
                if (e !is MotorNativo.ErrorNativo) MotorNativo.descartar()
            }
        }
        return decodificarReferencia(datos)
    }

    fun decodificarReferencia(datos: ByteArray): CancionesPlano? {
        if (datos.size < 5) return null
        val cuerpo = datos.size - 4
        val crc = CRC32()
        crc.update(datos, 0, cuerpo)
        val esperado = DataInputStream(java.io.ByteArrayInputStream(datos, cuerpo, 4)).readInt().toLong() and 0xFFFFFFFFL
        if (esperado != crc.value) return null
        return try {
            val inp = DataInputStream(java.io.ByteArrayInputStream(datos, 0, cuerpo))
            val version = inp.readUnsignedByte()
            val lista = when (version) {
                VERSION, VERSION_3, VERSION_2 -> leerNueva(inp, version)
                VERSION_1 -> leerVieja(inp)
                else -> null
            } ?: return null
            if (inp.read() != -1) return null
            lista.migrada = version == VERSION_1
            lista
        } catch (e: IOException) {
            null
        } catch (e: RuntimeException) {
            null
        }
    }

    private fun leerNueva(inp: DataInputStream, version: Int): CancionesPlano? {
        val n = leerVar(inp)
        if (n.toLong() * 20L > inp.available()) return null
        val c = CancionesPlano(n)
        for (i in 0 until n) {
            val hash = inp.readLong()
            val dur = leerVar(inp)
            val ult = inp.readLong()
            val cant = leerVar(inp)
            val lm = leerVar(inp)
            val ln = leerVar(inp)
            val banderas = inp.readUnsignedByte()
            var escuchas = if (cant > 0) 1 else 0
            if (version >= VERSION_3) {
                escuchas = leerVar(inp)
                if (escuchas > MAX_ESCUCHAS) return null
            }
            var periodo = 0f
            var fase = 0f
            var conf = 0
            if ((banderas and 1) != 0) {
                periodo = inp.readFloat()
                fase = inp.readFloat()
                conf = inp.readUnsignedByte()
            }
            val titulo = leerCadena(inp)
            val artista = leerCadena(inp)
            if (dur > RegistroDeNotas.MAX_DURACION_MS || cant > RegistroDeNotas.MAX_NOTAS || lm > MAX_MASCARA || ln > MAX_BYTES_DE_NOTAS) return null
            if (ult < 0L || conf > 100 || periodo.isNaN() || fase.isNaN() || periodo < 0f) return null
            val m = ByteArray(lm)
            inp.readFully(m)
            val nb = ByteArray(ln)
            inp.readFully(nb)
            var vb = VACIO
            if (version >= VERSION_3 && (banderas and 2) != 0) {
                vb = ByteArray((cant + 1) / 2)
                inp.readFully(vb)
            }
            var db = VACIO
            if (version >= VERSION && (banderas and 4) != 0) {
                db = ByteArray(cant)
                inp.readFully(db)
            }
            if (!NotasGuardadas.esValida(nb, cant)) return null
            c.hashes[i] = hash
            c.duraciones[i] = dur
            c.ultimos[i] = ult
            c.cantidades[i] = cant
            c.escuchas[i] = escuchas
            c.periodos[i] = periodo
            c.fases[i] = fase
            c.confianzas[i] = conf
            c.titulos[i] = titulo
            c.artistas[i] = artista
            c.mascaras[i] = m
            c.notas[i] = nb
            c.votos[i] = vb
            c.duracionesDeNotas[i] = db
        }
        return c
    }

    private fun leerVieja(inp: DataInputStream): CancionesPlano? {
        val n = inp.readUnsignedShort()
        val c = CancionesPlano(n)
        for (i in 0 until n) {
            val hash = inp.readLong()
            val dur = inp.readInt()
            val ult = inp.readInt()
            val cant = inp.readUnsignedShort()
            val lm = inp.readUnsignedShort()
            val ln = inp.readInt()
            if (dur < 0 || dur > RegistroDeNotas.MAX_DURACION_MS || cant > RegistroDeNotas.MAX_NOTAS || ln < 0 || ln > MAX_BYTES_DE_NOTAS || lm > MAX_MASCARA) return null
            val m = ByteArray(lm)
            inp.readFully(m)
            val nb = ByteArray(ln)
            inp.readFully(nb)
            if (!NotasGuardadas.esValida(nb, cant)) return null
            c.hashes[i] = hash
            c.duraciones[i] = dur
            c.ultimos[i] = ult.toLong()
            c.cantidades[i] = cant
            c.escuchas[i] = if (cant > 0) 1 else 0
            c.mascaras[i] = m
            c.notas[i] = nb
        }
        return c
    }

    fun codificar(c: CancionesPlano): ByteArray {
        if (MotorNativo.codecActivo) {
            try {
                return MotorNativo.codificar(c)
            } catch (e: Throwable) {
                if (e !is MotorNativo.ErrorNativo) MotorNativo.descartar()
            }
        }
        return codificarReferencia(c)
    }

    fun codificarReferencia(c: CancionesPlano): ByteArray {
        val bos = ByteArrayOutputStream()
        val out = DataOutputStream(bos)
        out.writeByte(VERSION)
        escribirVar(out, c.n)
        for (i in 0 until c.n) {
            out.writeLong(c.hashes[i])
            escribirVar(out, c.duraciones[i])
            out.writeLong(c.ultimos[i])
            escribirVar(out, c.cantidades[i])
            escribirVar(out, c.mascaras[i].size)
            escribirVar(out, c.notas[i].size)
            val conRitmo = c.periodos[i] > 0f
            val conVotos = c.votos[i].isNotEmpty()
            val conDuraciones = c.duracionesDeNotas[i].isNotEmpty() && c.duracionesDeNotas[i].size == c.cantidades[i]
            out.writeByte((if (conRitmo) 1 else 0) or (if (conVotos) 2 else 0) or (if (conDuraciones) 4 else 0))
            escribirVar(out, c.escuchas[i])
            if (conRitmo) {
                out.writeFloat(c.periodos[i])
                out.writeFloat(c.fases[i])
                out.writeByte(c.confianzas[i])
            }
            escribirVar(out, c.titulos[i].size)
            out.write(c.titulos[i])
            escribirVar(out, c.artistas[i].size)
            out.write(c.artistas[i])
            out.write(c.mascaras[i])
            out.write(c.notas[i])
            if (conVotos) out.write(c.votos[i])
            if (conDuraciones) out.write(c.duracionesDeNotas[i])
        }
        out.flush()
        val cuerpo = bos.toByteArray()
        val crc = CRC32()
        crc.update(cuerpo, 0, cuerpo.size)
        val fin = ByteArray(cuerpo.size + 4)
        System.arraycopy(cuerpo, 0, fin, 0, cuerpo.size)
        val v = crc.value.toInt()
        fin[cuerpo.size] = (v shr 24).toByte()
        fin[cuerpo.size + 1] = (v shr 16).toByte()
        fin[cuerpo.size + 2] = (v shr 8).toByte()
        fin[cuerpo.size + 3] = v.toByte()
        return fin
    }

    private fun leerVar(inp: DataInputStream): Int {
        var v = 0
        var desplazamiento = 0
        while (true) {
            val b = inp.readUnsignedByte()
            if (desplazamiento == 28 && b > 7) throw IOException("entero largo")
            v = v or ((b and 0x7F) shl desplazamiento)
            if (b < 0x80) return v
            desplazamiento += 7
            if (desplazamiento > 28) throw IOException("entero largo")
        }
    }

    private fun escribirVar(out: DataOutputStream, valor: Int) {
        var v = valor
        while ((v and 0x7F.inv()) != 0) {
            out.writeByte((v and 0x7F) or 0x80)
            v = v ushr 7
        }
        out.writeByte(v)
    }

    private fun leerCadena(inp: DataInputStream): ByteArray {
        val largo = leerVar(inp)
        if (largo > MAX_BYTES_DE_CADENA) throw IOException("cadena larga")
        val b = ByteArray(largo)
        inp.readFully(b)
        return b
    }
}
