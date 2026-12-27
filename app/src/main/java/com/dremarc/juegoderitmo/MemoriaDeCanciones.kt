package com.dremarc.juegoderitmo

import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.nio.charset.StandardCharsets
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.zip.CRC32
import java.util.zip.CheckedInputStream
import java.util.zip.CheckedOutputStream

interface AlmacenDeBytes {
    fun leer(): ByteArray?
    fun escribir(datos: ByteArray): Boolean

    fun abrirLectura(): InputStream? {
        val d = leer() ?: return null
        return ByteArrayInputStream(d)
    }

    fun escribirConFlujo(cuerpo: (OutputStream) -> Unit): Boolean {
        val bos = ByteArrayOutputStream()
        cuerpo(bos)
        return escribir(bos.toByteArray())
    }
}

class AlmacenEnArchivo(private val archivo: File) : AlmacenDeBytes {
    override fun leer(): ByteArray? = try {
        if (archivo.isFile) archivo.readBytes() else null
    } catch (e: Exception) {
        null
    }

    override fun abrirLectura(): InputStream? = try {
        if (archivo.isFile) FileInputStream(archivo) else null
    } catch (e: Exception) {
        null
    }

    override fun escribir(datos: ByteArray): Boolean = escribirConFlujo { it.write(datos) }

    override fun escribirConFlujo(cuerpo: (OutputStream) -> Unit): Boolean = try {
        val tmp = File(archivo.parentFile, archivo.name + ".tmp")
        FileOutputStream(tmp).use { fos ->
            val salida = BufferedOutputStream(fos, 1 shl 16)
            cuerpo(salida)
            salida.flush()
            fos.fd.sync()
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

class RitmoGuardado(val periodoMs: Double, val faseMs: Double, val confianza: Float)

class Recuerdo(val notas: NotasGuardadas?, val ritmo: RitmoGuardado?)

class MemoriaDeCanciones(
    private val almacen: AlmacenDeBytes,
    private val reloj: () -> Long = { System.currentTimeMillis() },
    private val caducidadDias: () -> Int = { 0 },
) {
    private class Entrada(
        val hash: Long,
        var titulo: String,
        var artista: String,
        var duracionMs: Int,
        var ultimoMs: Long,
        var cantidad: Int,
        var notas: ByteArray,
        var mascara: ByteArray,
        var periodo: Float = 0f,
        var fase: Float = 0f,
        var confianza: Int = 0,
    )

    private class Lectura(val entradas: ArrayList<Entrada>, val migrada: Boolean)

    private val entradas = ArrayList<Entrada>()
    private var sucio = false
    private var cargado = false

    val tamano: Int
        @Synchronized get() {
            cargar()
            return entradas.size
        }

    private fun cargar() {
        if (cargado) return
        cargado = true
        val flujo = try { almacen.abrirLectura() } catch (e: Exception) { null }
        if (flujo == null) return
        val lectura = try { flujo.use { leerTodo(it) } } catch (e: Exception) { null }
        if (lectura == null) return
        entradas.addAll(lectura.entradas)
        if (lectura.migrada) {
            val ahora = reloj()
            entradas.sortBy { it.ultimoMs }
            val n = entradas.size
            for (i in 0 until n) entradas[i].ultimoMs = ahora - (n - 1 - i)
            sucio = true
            guardarAhora()
        }
        aplicarCaducidad()
    }

    private fun leerTodo(origen: InputStream): Lectura? {
        val crc = CRC32()
        val base = BufferedInputStream(origen, 1 shl 16)
        val inp = DataInputStream(CheckedInputStream(base, crc))
        val version = inp.readUnsignedByte()
        val lista = when (version) {
            VERSION -> leerNueva(inp)
            VERSION_1 -> leerVieja(inp)
            else -> null
        } ?: return null
        val calculado = crc.value
        val esperado = DataInputStream(base).readInt().toLong() and 0xFFFFFFFFL
        if (esperado != calculado) return null
        if (base.read() != -1) return null
        return Lectura(lista, version == VERSION_1)
    }

    private fun leerNueva(inp: DataInputStream): ArrayList<Entrada>? {
        val n = leerVar(inp)
        val out = ArrayList<Entrada>(minOf(n, 4096))
        for (i in 0 until n) {
            val hash = inp.readLong()
            val dur = leerVar(inp)
            val ult = inp.readLong()
            val cant = leerVar(inp)
            val lm = leerVar(inp)
            val ln = leerVar(inp)
            val banderas = inp.readUnsignedByte()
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
            if (NotasGuardadas.decodificar(nb, cant) == null) return null
            out.add(Entrada(hash, titulo, artista, dur, ult, cant, nb, m, periodo, fase, conf))
        }
        return out
    }

    private fun leerVieja(inp: DataInputStream): ArrayList<Entrada>? {
        val n = inp.readUnsignedShort()
        val out = ArrayList<Entrada>(n)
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
            if (NotasGuardadas.decodificar(nb, cant) == null) return null
            out.add(Entrada(hash, "", "", dur, ult.toLong(), cant, nb, m))
        }
        return out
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

    private fun leerCadena(inp: DataInputStream): String {
        val largo = leerVar(inp)
        if (largo > MAX_BYTES_DE_CADENA) throw IOException("cadena larga")
        val b = ByteArray(largo)
        inp.readFully(b)
        return recortar(String(b, StandardCharsets.UTF_8))
    }

    private fun escribirCadena(out: DataOutputStream, s: String) {
        val b = s.toByteArray(StandardCharsets.UTF_8)
        escribirVar(out, b.size)
        out.write(b)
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

    private fun ponerNombre(e: Entrada, titulo: String, artista: String) {
        if (titulo.isEmpty()) return
        if (e.titulo != titulo || e.artista != artista) {
            e.titulo = titulo
            e.artista = artista
            sucio = true
        }
    }

    private fun ritmoDe(e: Entrada): RitmoGuardado? =
        if (e.periodo > 0f) RitmoGuardado(e.periodo.toDouble(), e.fase.toDouble(), e.confianza / 100f) else null

    @Synchronized
    fun abrir(hash: Long, duracionMs: Long, titulo: String, artista: String): Recuerdo? {
        cargar()
        val e = buscar(hash, duracionMs)
        var res: Recuerdo? = null
        if (e != null) {
            e.ultimoMs = reloj()
            sucio = true
            ponerNombre(e, recortar(titulo), recortar(artista))
            val notas = if (e.cantidad > 0) NotasGuardadas.decodificar(e.notas, e.cantidad) else null
            res = Recuerdo(notas, ritmoDe(e))
        }
        aplicarCaducidad()
        return res
    }

    @Synchronized
    fun get(hash: Long, duracionMs: Long): NotasGuardadas? {
        cargar()
        val e = buscar(hash, duracionMs) ?: return null
        e.ultimoMs = reloj()
        sucio = true
        return NotasGuardadas.decodificar(e.notas, e.cantidad)
    }

    @Synchronized
    fun ritmo(hash: Long, duracionMs: Long): RitmoGuardado? {
        cargar()
        val e = buscar(hash, duracionMs) ?: return null
        return ritmoDe(e)
    }

    @Synchronized
    fun cobertura(hash: Long, duracionMs: Long): Float {
        cargar()
        val e = buscar(hash, duracionMs) ?: return 0f
        return coberturaDe(e.mascara, e.duracionMs)
    }

    @Synchronized
    fun ponerRitmo(hash: Long, duracionMs: Long, titulo: String, artista: String, ritmo: RitmoGuardado): Boolean {
        cargar()
        val t = recortar(titulo)
        if (t.isEmpty() || duracionMs <= 0L || duracionMs > RegistroDeNotas.MAX_DURACION_MS) return false
        if (!(ritmo.periodoMs in PERIODO_MINIMO_MS..PERIODO_MAXIMO_MS) || !(ritmo.faseMs >= 0.0 && ritmo.faseMs < ritmo.periodoMs)) return false
        var e = buscar(hash, duracionMs)
        if (e == null) {
            e = Entrada(hash, t, recortar(artista), duracionMs.toInt(), reloj(), 0, VACIO, VACIO)
            entradas.add(e)
        } else {
            e.ultimoMs = reloj()
            ponerNombre(e, t, recortar(artista))
        }
        e.periodo = ritmo.periodoMs.toFloat()
        e.fase = ritmo.faseMs.toFloat()
        e.confianza = (ritmo.confianza * 100f).toInt().coerceIn(0, 100)
        sucio = true
        return true
    }

    fun put(hash: Long, duracionMs: Long, registro: RegistroDeNotas, titulo: String, artista: String = ""): Boolean =
        put(hash, duracionMs, registro.aNotas(), registro.mascaraCopia(), true, titulo, artista)

    @Synchronized
    fun put(
        hash: Long,
        duracionMs: Long,
        notas: NotasGuardadas,
        mascara: ByteArray,
        fusionar: Boolean,
        titulo: String,
        artista: String = "",
    ): Boolean {
        cargar()
        val t = recortar(titulo)
        val a = recortar(artista)
        if (t.isEmpty() || duracionMs <= 0L || duracionMs > RegistroDeNotas.MAX_DURACION_MS || notas.cantidad == 0) return false
        val viejo = buscar(hash, duracionMs)
        val ahora = reloj()
        if (viejo == null) {
            entradas.add(Entrada(hash, t, a, duracionMs.toInt(), ahora, notas.cantidad, notas.codificar(), mascara.copyOf()))
            sucio = true
            return true
        }
        viejo.ultimoMs = ahora
        ponerNombre(viejo, t, a)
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
        val tt = IntArray(minOf(ant.cantidad + notas.cantidad, RegistroDeNotas.MAX_NOTAS))
        val k = ByteArray(tt.size)
        var i = 0
        var j = 0
        var n = 0
        while (n < tt.size) {
            while (i < ant.cantidad && usaNueva.getOrElse(ant.tiempos[i] / 1000) { false }) i++
            while (j < notas.cantidad && !usaNueva.getOrElse(notas.tiempos[j] / 1000) { false }) j++
            val hayA = i < ant.cantidad
            val hayN = j < notas.cantidad
            if (!hayA && !hayN) break
            if (hayA && (!hayN || ant.tiempos[i] <= notas.tiempos[j])) {
                tt[n] = ant.tiempos[i]
                k[n] = ant.teclas[i]
                i++
            } else {
                tt[n] = notas.tiempos[j]
                k[n] = notas.teclas[j]
                j++
            }
            n++
        }
        val res = NotasGuardadas(tt, k, n)
        viejo.notas = res.codificar()
        viejo.cantidad = n
        viejo.mascara = uni
        if (covNueva > covVieja) viejo.duracionMs = duracionMs.toInt()
        return true
    }

    private fun aplicarCaducidad(): Int {
        val dias = caducidadDias()
        return if (dias > 0) purgarInterno(dias) else 0
    }

    private fun purgarInterno(dias: Int): Int {
        val limite = reloj() - dias * DIA_MS
        val antes = entradas.size
        entradas.removeAll { it.ultimoMs < limite }
        val quitadas = antes - entradas.size
        if (quitadas > 0) sucio = true
        return quitadas
    }

    @Synchronized
    fun purgar(dias: Int): Int {
        cargar()
        return if (dias > 0) purgarInterno(dias) else 0
    }

    @Synchronized
    fun contarCaducadas(dias: Int): Int {
        cargar()
        if (dias <= 0) return 0
        val limite = reloj() - dias * DIA_MS
        var c = 0
        for (e in entradas) if (e.ultimoMs < limite) c++
        return c
    }

    @Synchronized
    fun instantanea(): InstantaneaDeCanciones {
        cargar()
        aplicarCaducidad()
        val ordenadas = entradas.sortedWith(compareByDescending<Entrada> { it.ultimoMs }.thenBy { it.titulo })
        val n = ordenadas.size
        val titulos = Array(n) { ordenadas[it].titulo }
        val artistas = Array(n) { ordenadas[it].artista }
        val fechas = LongArray(n) { ordenadas[it].ultimoMs }
        return InstantaneaDeCanciones.crear(titulos, artistas, fechas, reloj())
    }

    @Synchronized
    fun save(): Boolean {
        cargar()
        if (!sucio) return true
        return guardarAhora()
    }

    private fun guardarAhora(): Boolean {
        val ok = almacen.escribirConFlujo { escribirTodo(it) }
        if (ok) sucio = false
        return ok
    }

    private fun escribirTodo(salida: OutputStream) {
        val crc = CRC32()
        val out = DataOutputStream(BufferedOutputStream(CheckedOutputStream(salida, crc), 1 shl 16))
        out.writeByte(VERSION)
        escribirVar(out, entradas.size)
        for (e in entradas) {
            out.writeLong(e.hash)
            escribirVar(out, e.duracionMs)
            out.writeLong(e.ultimoMs)
            escribirVar(out, e.cantidad)
            escribirVar(out, e.mascara.size)
            escribirVar(out, e.notas.size)
            if (e.periodo > 0f) {
                out.writeByte(1)
                out.writeFloat(e.periodo)
                out.writeFloat(e.fase)
                out.writeByte(e.confianza)
            } else {
                out.writeByte(0)
            }
            escribirCadena(out, e.titulo)
            escribirCadena(out, e.artista)
            out.write(e.mascara)
            out.write(e.notas)
        }
        out.flush()
        DataOutputStream(salida).writeInt(crc.value.toInt())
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
        const val VERSION = 2
        const val VERSION_1 = 1
        const val TOLERANCIA_MS = 2000L
        const val MAX_CARACTERES_DE_NOMBRE = 64
        const val DIA_MS = 86_400_000L
        const val PERIODO_MINIMO_MS = 200.0
        const val PERIODO_MAXIMO_MS = 2000.0
        private const val MAX_MASCARA = 512
        private const val MAX_BYTES_DE_NOTAS = RegistroDeNotas.MAX_NOTAS * 5 + 1
        private const val MAX_BYTES_DE_CADENA = 512
        private val VACIO = ByteArray(0)

        fun recortar(s: String): String {
            val t = s.trim()
            if (t.length <= MAX_CARACTERES_DE_NOMBRE) return t
            var fin = MAX_CARACTERES_DE_NOMBRE
            if (Character.isHighSurrogate(t[fin - 1])) fin--
            return t.substring(0, fin).trimEnd()
        }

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
