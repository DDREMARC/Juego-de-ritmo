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

class Recuerdo(val notas: NotasGuardadas?, val ritmo: RitmoGuardado?, val mascara: ByteArray? = null, val repartoNuevo: Boolean = true)

class MemoriaDeCanciones(
    private val almacen: AlmacenDeBytes,
    private val reloj: () -> Long = { System.currentTimeMillis() },
    private val caducidadDias: () -> Int = { 0 },
    private val almacenDeReparto: AlmacenDeBytes? = null,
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
        var escuchas: Int = 0,
        var votos: ByteArray = VACIO,
        var duraciones: ByteArray = VACIO,
    )

    private val entradas = ArrayList<Entrada>()
    private val indice = IndiceDeHashes()
    private val ritmoTmp = DoubleArray(3)
    private var sucio = false
    private var hashAbierto = 0L
    private var hayAbierto = false
    private var hashOmitido = 0L
    private var hayOmitido = false
    private var cargado = false
    private val conRepartoNuevo = HashSet<Long>()
    private var repartoSucio = false

    val tamano: Int
        @Synchronized get() {
            cargar()
            return entradas.size
        }

    private fun reindexar() {
        indice.limpiar()
        for (e in entradas) indice.agregar(e.hash, e.duracionMs)
    }

    private fun anadir(e: Entrada) {
        entradas.add(e)
        indice.agregar(e.hash, e.duracionMs)
    }

    private fun cargarReparto() {
        val datos = try {
            almacenDeReparto?.leer()
        } catch (e: Exception) {
            null
        } ?: return
        val inp = DataInputStream(ByteArrayInputStream(datos))
        try {
            for (i in 0 until datos.size / 8) conRepartoNuevo.add(inp.readLong())
        } catch (e: IOException) {
        }
    }

    private fun guardarReparto() {
        val destino = almacenDeReparto ?: return
        if (!repartoSucio) return
        val salida = ByteArrayOutputStream(conRepartoNuevo.size * 8)
        val flujo = DataOutputStream(salida)
        for (h in conRepartoNuevo) flujo.writeLong(h)
        if (destino.escribir(salida.toByteArray())) repartoSucio = false
    }

    private fun marcarRepartoNuevo(hash: Long) {
        if (conRepartoNuevo.add(hash)) repartoSucio = true
    }

    private fun quitarRepartoNuevo(hash: Long) {
        if (conRepartoNuevo.remove(hash)) repartoSucio = true
    }

    @Synchronized
    fun tieneRepartoNuevo(hash: Long): Boolean {
        cargar()
        return hash in conRepartoNuevo
    }

    private fun cargar() {
        if (cargado) return
        cargado = true
        cargarReparto()
        val datos = try {
            val flujo = almacen.abrirLectura()
            if (flujo == null) null else flujo.use { it.readBytes() }
        } catch (e: Exception) {
            null
        }
        if (datos == null) return
        val lectura = CodecDeCanciones.decodificar(datos) ?: return
        for (i in 0 until lectura.n) {
            entradas.add(
                Entrada(
                    lectura.hashes[i],
                    recortar(String(lectura.titulos[i], StandardCharsets.UTF_8)),
                    recortar(String(lectura.artistas[i], StandardCharsets.UTF_8)),
                    lectura.duraciones[i],
                    lectura.ultimos[i],
                    lectura.cantidades[i],
                    lectura.notas[i],
                    lectura.mascaras[i],
                    lectura.periodos[i],
                    lectura.fases[i],
                    lectura.confianzas[i],
                    lectura.escuchas[i],
                    lectura.votos[i],
                    lectura.duracionesDeNotas[i],
                ),
            )
        }
        if (lectura.migrada) {
            val ahora = reloj()
            entradas.sortBy { it.ultimoMs }
            val n = entradas.size
            for (i in 0 until n) entradas[i].ultimoMs = ahora - (n - 1 - i)
            sucio = true
            reindexar()
            guardarAhora()
        } else {
            reindexar()
        }
        aplicarCaducidad()
    }

    private fun buscar(hash: Long, duracionMs: Long): Entrada? {
        val p = indice.buscar(hash, duracionMs, TOLERANCIA_MS)
        return if (p < 0) null else entradas[p]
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

    private fun notasDe(e: Entrada): NotasGuardadas? {
        val base = NotasGuardadas.decodificar(e.notas, e.cantidad, e.duraciones) ?: return null
        val capturado = FusionDeNotas.porcentaje(e.mascara, e.duracionMs)
        if (e.votos.isEmpty()) return NotasGuardadas(base.tiempos, base.teclas, base.cantidad, null, 0, base.duraciones, e.escuchas, capturado)
        val v = ByteArray(base.cantidad)
        FusionDeNotas.desempacarVotos(e.votos, base.cantidad, v)
        return NotasGuardadas(base.tiempos, base.teclas, base.cantidad, v, if (e.escuchas >= ESCUCHAS_PARA_FILTRAR) VOTOS_MINIMOS else 0, base.duraciones, e.escuchas, capturado)
    }

    @Synchronized
    fun abrir(hash: Long, duracionMs: Long, titulo: String, artista: String): Recuerdo? {
        cargar()
        hashAbierto = hash
        hayAbierto = true
        hayOmitido = false
        val e = buscar(hash, duracionMs)
        var res: Recuerdo? = null
        if (e != null) {
            e.ultimoMs = reloj()
            sucio = true
            ponerNombre(e, recortar(titulo), recortar(artista))
            val notas = if (e.cantidad > 0) notasDe(e) else null
            res = Recuerdo(notas, ritmoDe(e), if (e.mascara.isEmpty()) null else e.mascara.copyOf(), hash in conRepartoNuevo)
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
        return notasDe(e)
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
        return FusionDeNotas.cobertura(e.mascara, e.duracionMs)
    }

    @Synchronized
    fun escuchas(hash: Long, duracionMs: Long): Int {
        cargar()
        return buscar(hash, duracionMs)?.escuchas ?: 0
    }

    @Synchronized
    fun ponerRitmo(hash: Long, duracionMs: Long, titulo: String, artista: String, ritmo: RitmoGuardado, desfaseMs: Int = 0): Boolean {
        cargar()
        if (hayOmitido && hashOmitido == hash) return false
        val t = recortar(titulo)
        if (t.isEmpty() || duracionMs <= 0L || duracionMs > RegistroDeNotas.MAX_DURACION_MS) return false
        if (!(ritmo.periodoMs in PERIODO_MINIMO_MS..PERIODO_MAXIMO_MS) || !(ritmo.faseMs >= 0.0 && ritmo.faseMs < ritmo.periodoMs)) return false
        var e = buscar(hash, duracionMs)
        if (e == null) {
            e = Entrada(hash, t, recortar(artista), duracionMs.toInt(), reloj(), 0, VACIO, VACIO)
            anadir(e)
        } else {
            e.ultimoMs = reloj()
            ponerNombre(e, t, recortar(artista))
        }
        val conf = (ritmo.confianza * 100f).toInt().coerceIn(0, 100)
        FusionDeNotas.refinarRitmo(e.periodo.toDouble(), e.fase.toDouble(), e.confianza, e.escuchas, ritmo.periodoMs, ritmo.faseMs, conf, desfaseMs, ritmoTmp)
        e.periodo = ritmoTmp[0].toFloat()
        e.fase = ritmoTmp[1].toFloat()
        e.confianza = ritmoTmp[2].toInt()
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
        confianza: Float = 1f,
    ): Boolean {
        cargar()
        if (hayOmitido && hashOmitido == hash) return false
        val t = recortar(titulo)
        val a = recortar(artista)
        if (t.isEmpty() || duracionMs <= 0L || duracionMs > RegistroDeNotas.MAX_DURACION_MS || notas.cantidad == 0) return false
        val viejo = buscar(hash, duracionMs)
        val ahora = reloj()
        if (viejo == null) {
            anadir(Entrada(hash, t, a, duracionMs.toInt(), ahora, notas.cantidad, notas.codificar(), mascara.copyOf(), escuchas = 1, duraciones = notas.duracionesEmpacadas()))
            sucio = true
            marcarRepartoNuevo(hash)
            return true
        }
        viejo.ultimoMs = ahora
        ponerNombre(viejo, t, a)
        sucio = true
        if (viejo.cantidad == 0) {
            viejo.notas = notas.codificar()
            viejo.cantidad = notas.cantidad
            viejo.votos = VACIO
            viejo.duraciones = notas.duracionesEmpacadas()
            viejo.mascara = unir(viejo.mascara, mascara)
            viejo.escuchas = maxOf(viejo.escuchas, 1)
            marcarRepartoNuevo(hash)
            return true
        }
        if (!fusionar) return false
        val ant = NotasGuardadas.decodificar(viejo.notas, viejo.cantidad, viejo.duraciones) ?: return false
        val gV = ByteArray(ant.cantidad)
        FusionDeNotas.desempacarVotos(viejo.votos, ant.cantidad, gV)
        val tope = minOf(ant.cantidad + notas.cantidad, RegistroDeNotas.MAX_NOTAS)
        val oT = IntArray(ant.cantidad + notas.cantidad)
        val oK = ByteArray(oT.size)
        val oV = ByteArray(oT.size)
        val oM = ByteArray(maxOf(mascara.size, viejo.mascara.size))
        val n = FusionDeNotas.fusionar(
            ant.tiempos, ant.teclas, gV, ant.cantidad,
            notas.tiempos, notas.teclas, notas.cantidad,
            viejo.mascara, mascara, duracionMs.toInt(), confianza, tope,
            oT, oK, oV, oM,
        )
        if (n < 0) return false
        val oD = ByteArray(oT.size)
        FusionDeNotas.fusionarDuraciones(
            ant.tiempos, ant.teclas, gV, ant.duraciones, ant.cantidad,
            notas.tiempos, notas.teclas, notas.duraciones, notas.cantidad,
            oT, oK, oV, n, oD,
        )
        val res = NotasGuardadas(oT, oK, n, null, 0, oD)
        viejo.duraciones = res.duracionesEmpacadas()
        viejo.notas = res.codificar()
        viejo.cantidad = n
        viejo.votos = FusionDeNotas.empacarVotos(oV, n)
        val covNueva = FusionDeNotas.cobertura(mascara, duracionMs.toInt())
        val covVieja = FusionDeNotas.cobertura(viejo.mascara, viejo.duracionMs)
        viejo.mascara = oM
        if (covNueva > covVieja) {
            viejo.duracionMs = duracionMs.toInt()
            reindexar()
        }
        viejo.escuchas = minOf(viejo.escuchas + 1, CodecDeCanciones.MAX_ESCUCHAS)
        return true
    }

    private fun unir(a: ByteArray, b: ByteArray): ByteArray {
        val o = ByteArray(maxOf(a.size, b.size))
        FusionDeNotas.unirMascaras(a, b, o)
        return o
    }

    @Synchronized
    fun unirMascara(
        hash: Long,
        duracionMs: Long,
        titulo: String,
        artista: String,
        mascara: ByteArray,
        crear: Boolean = true,
        unirSiTieneNotas: Boolean = true,
    ): Boolean {
        cargar()
        if (hayOmitido && hashOmitido == hash) return false
        val t = recortar(titulo)
        if (t.isEmpty() || duracionMs <= 0L || duracionMs > RegistroDeNotas.MAX_DURACION_MS || mascara.isEmpty()) return false
        val e = buscar(hash, duracionMs)
        if (e == null) {
            if (!crear) return false
            if (FusionDeNotas.contarBits(mascara, ((duracionMs + 999) / 1000).toInt()) < MIN_BUCKETS_PARA_ENTRADA) return false
            anadir(Entrada(hash, t, recortar(artista), duracionMs.toInt(), reloj(), 0, VACIO, mascara.copyOf(), escuchas = 1))
            sucio = true
            return true
        }
        if (e.cantidad > 0 && !unirSiTieneNotas) return false
        val nueva = unir(e.mascara, mascara)
        if (!nueva.contentEquals(e.mascara)) {
            e.mascara = nueva
            sucio = true
        }
        e.ultimoMs = reloj()
        sucio = true
        return true
    }

    @Synchronized
    fun extender(hash: Long, duracionMs: Long, notas: NotasGuardadas, mascara: ByteArray, titulo: String, artista: String = ""): Boolean {
        cargar()
        if (hayOmitido && hashOmitido == hash) return false
        val e = buscar(hash, duracionMs) ?: return false
        if (e.cantidad == 0 || mascara.isEmpty()) return false
        val ant = NotasGuardadas.decodificar(e.notas, e.cantidad, e.duraciones) ?: return false
        val gV = ByteArray(ant.cantidad)
        FusionDeNotas.desempacarVotos(e.votos, ant.cantidad, gV)
        val tope = RegistroDeNotas.MAX_NOTAS
        val oT = IntArray(ant.cantidad + notas.cantidad)
        val oK = ByteArray(oT.size)
        val oV = ByteArray(oT.size)
        val oD = ByteArray(oT.size)
        val aD = ant.duraciones
        val nD = notas.duraciones
        val viejaMascara = e.mascara
        val buenas = IntArray(notas.cantidad)
        var nb = 0
        for (x in 0 until notas.cantidad) {
            val t = notas.tiempos[x]
            if (t < 0 || FusionDeNotas.bit(viejaMascara, t / RegistroDeNotas.BUCKET_MS.toInt())) continue
            if (cercaDeLasViejas(ant, t, notas.teclas[x].toInt())) continue
            buenas[nb++] = x
        }
        var n = 0
        var i = 0
        var j = 0
        while (i < ant.cantidad || j < nb) {
            val tomaNueva = j < nb && (i >= ant.cantidad || notas.tiempos[buenas[j]] < ant.tiempos[i])
            if (tomaNueva) {
                val x = buenas[j++]
                val t = notas.tiempos[x]
                val k = notas.teclas[x]
                var libre = n < tope
                var q = n - 1
                while (libre && q >= 0 && t - oT[q] < MIN_ENTRE_NOTAS_IGUALES_MS) {
                    if (oK[q] == k) libre = false
                    q--
                }
                if (!libre) continue
                oT[n] = t
                oK[n] = k
                oV[n] = 1
                if (nD != null) oD[n] = nD[x]
                n++
            } else {
                oT[n] = ant.tiempos[i]
                oK[n] = ant.teclas[i]
                oV[n] = gV[i]
                if (aD != null) oD[n] = aD[i]
                n++
                i++
            }
        }
        if (n <= e.cantidad) {
            val nueva = unir(e.mascara, mascara)
            if (!nueva.contentEquals(e.mascara)) {
                e.mascara = nueva
                sucio = true
            }
            return false
        }
        val res = NotasGuardadas(oT, oK, n, null, 0, oD)
        e.duraciones = res.duracionesEmpacadas()
        e.notas = res.codificar()
        e.cantidad = n
        e.votos = FusionDeNotas.empacarVotos(oV, n)
        e.mascara = unir(e.mascara, mascara)
        e.ultimoMs = reloj()
        ponerNombre(e, recortar(titulo), recortar(artista))
        sucio = true
        return true
    }

    private fun cercaDeLasViejas(ant: NotasGuardadas, t: Int, k: Int): Boolean {
        var lo = 0
        var hi = ant.cantidad
        while (lo < hi) {
            val m = (lo + hi) ushr 1
            if (ant.tiempos[m] < t - MIN_ENTRE_NOTAS_IGUALES_MS) lo = m + 1 else hi = m
        }
        var x = lo
        while (x < ant.cantidad && ant.tiempos[x] < t + MIN_ENTRE_NOTAS_IGUALES_MS) {
            if (ant.teclas[x].toInt() == k) return true
            x++
        }
        return false
    }

    @Synchronized
    fun reiniciarCancion(hash: Long, duracionMs: Int): Boolean {
        cargar()
        val p = indice.buscar(hash, duracionMs.toLong(), 0L)
        if (p < 0 || p >= entradas.size) return false
        val e = entradas[p]
        if (e.hash != hash || e.duracionMs != duracionMs) return false
        quitarRepartoNuevo(hash)
        e.cantidad = 0
        e.notas = VACIO
        e.mascara = VACIO
        e.votos = VACIO
        e.duraciones = VACIO
        e.periodo = 0f
        e.fase = 0f
        e.confianza = 0
        e.escuchas = 0
        sucio = true
        return true
    }

    @Synchronized
    fun reforzar(
        hash: Long,
        duracionMs: Long,
        tiempos: IntArray,
        teclas: ByteArray,
        desvios: IntArray,
        cantidad: Int,
    ): Int {
        cargar()
        val e = buscar(hash, duracionMs) ?: return 0
        if (e.cantidad == 0 || cantidad <= 0) return 0
        val ant = NotasGuardadas.decodificar(e.notas, e.cantidad, e.duraciones) ?: return 0
        val gV = ByteArray(ant.cantidad)
        FusionDeNotas.desempacarVotos(e.votos, ant.cantidad, gV)
        val gT = ant.tiempos.copyOf(ant.cantidad)
        val r = FusionDeNotas.reforzar(gT, ant.teclas, gV, ant.cantidad, tiempos, teclas, desvios, cantidad)
        if (r == 0) return 0
        val res = NotasGuardadas(gT, ant.teclas, ant.cantidad, null, 0, ant.duraciones)
        e.notas = res.codificar()
        e.votos = FusionDeNotas.empacarVotos(gV, ant.cantidad)
        e.ultimoMs = reloj()
        sucio = true
        return r
    }

    @Synchronized
    fun reforzarOidas(
        hash: Long,
        duracionMs: Long,
        tiempos: IntArray,
        teclas: ByteArray,
        cantidad: Int,
    ): Int {
        cargar()
        val e = buscar(hash, duracionMs) ?: return 0
        if (e.cantidad == 0 || cantidad <= 0) return 0
        val ant = NotasGuardadas.decodificar(e.notas, e.cantidad, e.duraciones) ?: return 0
        val gV = ByteArray(ant.cantidad)
        FusionDeNotas.desempacarVotos(e.votos, ant.cantidad, gV)
        val tope = ant.cantidad + cantidad
        val oT = IntArray(tope)
        val oK = ByteArray(tope)
        val oV = ByteArray(tope)
        val oD = ByteArray(tope)
        val cuenta = IntArray(2)
        val n = FusionDeNotas.reforzarOidas(
            ant.tiempos, ant.teclas, gV, ant.duraciones, ant.cantidad,
            tiempos, teclas, cantidad, duracionMs.toInt(), RegistroDeNotas.MAX_NOTAS,
            oT, oK, oV, oD, cuenta,
        )
        if (cuenta[0] + cuenta[1] == 0 || n > RegistroDeNotas.MAX_NOTAS) return 0
        val res = NotasGuardadas(oT, oK, n, null, 0, oD)
        e.duraciones = res.duracionesEmpacadas()
        e.notas = res.codificar()
        e.cantidad = n
        e.votos = FusionDeNotas.empacarVotos(oV, n)
        e.ultimoMs = reloj()
        sucio = true
        return cuenta[0] + cuenta[1]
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
        if (quitadas > 0) {
            sucio = true
            reindexar()
        }
        return quitadas
    }

    @Synchronized
    fun purgar(dias: Int): Int {
        cargar()
        return if (dias > 0) purgarInterno(dias) else 0
    }

    @Synchronized
    fun borrar(hash: Long, duracionMs: Int): Boolean {
        cargar()
        val p = indice.buscar(hash, duracionMs.toLong(), 0L)
        if (p < 0 || p >= entradas.size) return false
        val e = entradas[p]
        if (e.hash != hash || e.duracionMs != duracionMs) return false
        entradas.removeAt(p)
        quitarRepartoNuevo(hash)
        sucio = true
        reindexar()
        if (hayAbierto && hashAbierto == hash) {
            hashOmitido = hash
            hayOmitido = true
        }
        return true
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
        val porcentajes = IntArray(n) { FusionDeNotas.porcentaje(ordenadas[it].mascara, ordenadas[it].duracionMs) }
        val veces = IntArray(n) { ordenadas[it].escuchas }
        val hashes = LongArray(n) { ordenadas[it].hash }
        val duraciones = IntArray(n) { ordenadas[it].duracionMs }
        val periodos = FloatArray(n) { ordenadas[it].periodo }
        val notas = IntArray(n) { ordenadas[it].cantidad }
        val viejas = BooleanArray(n) { ordenadas[it].cantidad > 0 && ordenadas[it].hash !in conRepartoNuevo }
        return InstantaneaDeCanciones.crear(titulos, artistas, fechas, reloj(), porcentajes, veces, hashes, duraciones, periodos, notas, viejas)
    }

    @Synchronized
    fun save(): Boolean {
        cargar()
        guardarReparto()
        if (!sucio) return true
        return guardarAhora()
    }

    private fun guardarAhora(): Boolean {
        val c = CancionesPlano(entradas.size)
        for (i in entradas.indices) {
            val e = entradas[i]
            c.hashes[i] = e.hash
            c.duraciones[i] = e.duracionMs
            c.ultimos[i] = e.ultimoMs
            c.cantidades[i] = e.cantidad
            c.escuchas[i] = e.escuchas
            c.periodos[i] = e.periodo
            c.fases[i] = e.fase
            c.confianzas[i] = e.confianza
            c.titulos[i] = e.titulo.toByteArray(StandardCharsets.UTF_8)
            c.artistas[i] = e.artista.toByteArray(StandardCharsets.UTF_8)
            c.mascaras[i] = e.mascara
            c.notas[i] = e.notas
            c.votos[i] = e.votos
            c.duracionesDeNotas[i] = e.duraciones
        }
        val ok = almacen.escribir(CodecDeCanciones.codificar(c))
        if (ok) sucio = false
        return ok
    }

    companion object {
        const val VERSION = CodecDeCanciones.VERSION
        const val VERSION_1 = CodecDeCanciones.VERSION_1
        const val TOLERANCIA_MS = 2000L
        const val MAX_CARACTERES_DE_NOMBRE = 64
        const val DIA_MS = 86_400_000L
        const val PERIODO_MINIMO_MS = 200.0
        const val PERIODO_MAXIMO_MS = 2000.0
        const val ESCUCHAS_PARA_FILTRAR = 3
        const val VOTOS_MINIMOS = 2
        const val MIN_BUCKETS_PARA_ENTRADA = 30
        const val MIN_ENTRE_NOTAS_IGUALES_MS = 70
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

    val golpesVivos: Int get() = n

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
