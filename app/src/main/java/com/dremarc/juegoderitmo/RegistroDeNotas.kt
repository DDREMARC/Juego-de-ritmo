package com.dremarc.juegoderitmo

class NotasGuardadas(
    val tiempos: IntArray,
    val teclas: ByteArray,
    val cantidad: Int,
    val votos: ByteArray? = null,
    val votosMinimos: Int = 0,
    val duraciones: ByteArray? = null,
    val escuchas: Int = 0,
    val porcentajeCapturado: Int = -1,
) {
    fun tiempo(i: Int): Int = tiempos[i]
    fun tecla(i: Int): Int = teclas[i].toInt()

    fun duracionMs(i: Int): Int {
        val d = duraciones ?: return 0
        return (d[i].toInt() and 0xFF) * UNIDAD_DE_DURACION_MS
    }

    fun duracionesEmpacadas(): ByteArray {
        val d = duraciones ?: return VACIO_DE_DURACIONES
        var alguna = false
        for (i in 0 until cantidad) if (d[i].toInt() != 0) { alguna = true; break }
        return if (alguna) d.copyOf(cantidad) else VACIO_DE_DURACIONES
    }

    fun conocida(): Boolean = escuchas >= ESCUCHAS_PARA_CONOCER

    @Volatile private var confirmadasPorSegundo: IntArray? = null

    private fun hayConfirmadasCerca(i: Int, minimo: Int, v: ByteArray): Boolean {
        var c = confirmadasPorSegundo
        if (c == null) {
            val ultimo = if (cantidad > 0) tiempos[cantidad - 1] / 1000 else 0
            c = IntArray((ultimo + 3) * CLAVES_DE_TECLA)
            for (j in 0 until cantidad) {
                if (v[j] >= minimo) c[(tiempos[j] / 1000) * CLAVES_DE_TECLA + (teclas[j].toInt() and 3)]++
            }
            confirmadasPorSegundo = c
        }
        val s = tiempos[i] / 1000
        val k = teclas[i].toInt() and 3
        var suma = 0
        for (d in -1..1) {
            val x = s + d
            if (x < 0 || (x + 1) * CLAVES_DE_TECLA > c.size) continue
            suma += c[x * CLAVES_DE_TECLA + k]
        }
        return suma >= CONFIRMADAS_PARA_FILTRAR
    }

    fun primeroDesde(ms: Int): Int {
        var lo = 0
        var hi = cantidad
        while (lo < hi) {
            val mid = (lo + hi) ushr 1
            if (tiempos[mid] < ms) lo = mid + 1 else hi = mid
        }
        return lo
    }

    fun entre(
        desdeMs: Long,
        horizonteMs: Long,
        desfaseMs: Int,
        outTiempos: IntArray,
        outTeclas: ByteArray,
        outDuraciones: ByteArray? = null,
        soloConfirmadas: Boolean = false,
    ): Int {
        val max = if (outDuraciones == null) minOf(outTiempos.size, outTeclas.size) else minOf(outTiempos.size, outTeclas.size, outDuraciones.size)
        val dur = duraciones
        val ini = (desdeMs - desfaseMs).coerceIn(Int.MIN_VALUE.toLong(), Int.MAX_VALUE.toLong()).toInt()
        val fin = (desdeMs + horizonteMs - desfaseMs).coerceIn(Int.MIN_VALUE.toLong(), Int.MAX_VALUE.toLong()).toInt()
        var i = primeroDesde(ini)
        var n = 0
        val v = votos
        val minimo = if (v == null) 0 else votosMinimos
        while (i < cantidad && n < max && tiempos[i] < fin) {
            if (minimo > 0 && v != null && v[i] < minimo && (soloConfirmadas || hayConfirmadasCerca(i, minimo, v))) {
                i++
                continue
            }
            outTiempos[n] = tiempos[i] + desfaseMs
            outTeclas[n] = teclas[i]
            if (outDuraciones != null) outDuraciones[n] = if (dur == null) 0 else dur[i]
            n++
            i++
        }
        return n
    }

    fun codificar(): ByteArray {
        val buf = ByteArray(cantidad * 5 + 1)
        var p = 0
        var prev = 0
        for (i in 0 until cantidad) {
            var v = ((tiempos[i] - prev).toLong() shl 2) or (teclas[i].toLong() and 3L)
            prev = tiempos[i]
            while (v >= 0x80L) {
                buf[p++] = ((v and 0x7FL) or 0x80L).toByte()
                v = v ushr 7
            }
            buf[p++] = v.toByte()
        }
        return buf.copyOf(p)
    }

    companion object {
        val VACIAS = NotasGuardadas(IntArray(0), ByteArray(0), 0)
        val VACIO_DE_DURACIONES = ByteArray(0)
        const val UNIDAD_DE_DURACION_MS = 50
        const val MAX_UNIDADES_DE_DURACION = 255
        const val MIN_SOSTENIDA_MS = 250
        const val ESCUCHAS_PARA_CONOCER = 3
        const val CONFIRMADAS_PARA_FILTRAR = 2
        private const val CLAVES_DE_TECLA = 4

        fun cuantizar(ms: Long): Int {
            if (ms < MIN_SOSTENIDA_MS) return 0
            return ((ms + UNIDAD_DE_DURACION_MS / 2) / UNIDAD_DE_DURACION_MS).coerceAtMost(MAX_UNIDADES_DE_DURACION.toLong()).toInt()
        }

        fun esSostenida(duracionMs: Int): Boolean = duracionMs >= MIN_SOSTENIDA_MS

        const val MS_MINIMOS_ENTRE_GOLPES_DE_UNA_TECLA = 60.0
        const val MS_DE_AIRE_ANTES_DE_LA_SIGUIENTE = 80.0

        fun duracionRecortada(largoMs: Double, msHastaLaSiguiente: Double): Double {
            if (largoMs <= 0.0 || !esSostenida(largoMs.toInt())) return 0.0
            val tope = msHastaLaSiguiente - MS_DE_AIRE_ANTES_DE_LA_SIGUIENTE
            if (tope >= largoMs) return largoMs
            return if (esSostenida(tope.toInt()) && tope > 0.0) tope else 0.0
        }

        fun esValida(datos: ByteArray, cantidad: Int): Boolean {
            if (cantidad < 0 || cantidad > datos.size) return false
            var p = 0
            var prev = 0L
            for (i in 0 until cantidad) {
                var v = 0L
                var shift = 0
                while (true) {
                    if (p >= datos.size || shift > 35) return false
                    val b = datos[p++].toInt() and 0xFF
                    v = v or ((b and 0x7F).toLong() shl shift)
                    if (b < 0x80) break
                    shift += 7
                }
                prev += v ushr 2
                if (prev > Int.MAX_VALUE) return false
            }
            return true
        }

        fun decodificar(datos: ByteArray, cantidad: Int, duraciones: ByteArray? = null): NotasGuardadas? {
            if (cantidad < 0 || cantidad > datos.size) return null
            val t = IntArray(cantidad)
            val k = ByteArray(cantidad)
            var p = 0
            var prev = 0L
            for (i in 0 until cantidad) {
                var v = 0L
                var shift = 0
                while (true) {
                    if (p >= datos.size || shift > 35) return null
                    val b = datos[p++].toInt() and 0xFF
                    v = v or ((b and 0x7F).toLong() shl shift)
                    if (b < 0x80) break
                    shift += 7
                }
                prev += v ushr 2
                if (prev > Int.MAX_VALUE) return null
                t[i] = prev.toInt()
                k[i] = (v and 3L).toByte()
            }
            val d = if (duraciones != null && cantidad > 0 && duraciones.size == cantidad) duraciones else null
            return NotasGuardadas(t, k, cantidad, null, 0, d)
        }
    }
}

class RegistroDeNotas(private val maxNotas: Int = MAX_NOTAS) {
    private val tiempos = IntArray(maxNotas)
    private val teclas = ByteArray(maxNotas)
    private val duraciones = ByteArray(maxNotas)
    private val abierta = IntArray(TECLAS) { -1 }
    private val ultimoAlto = LongArray(TECLAS)
    private val ultimaPorTecla = LongArray(TECLAS)
    private var mascara = ByteArray(0)
    private var cubiertos = 0
    private var duracion = 0L
    private var buckets = 0
    private var desordenado = false
    private var ultimaMarca = -1L
    private var ultimaPosicionVista = -1L
    private var ultimaContinua = false
    var cantidad = 0
        private set

    val duracionMs: Long get() = duracion

    fun iniciar(duracionMs: Long) {
        duracion = duracionMs.coerceIn(0L, MAX_DURACION_MS)
        buckets = ((duracion + BUCKET_MS - 1) / BUCKET_MS).toInt()
        val bytes = (buckets + 7) / 8
        if (mascara.size < bytes) mascara = ByteArray(bytes) else java.util.Arrays.fill(mascara, 0, mascara.size, 0)
        cubiertos = 0
        cantidad = 0
        desordenado = false
        ultimaMarca = -1L
        ultimaPosicionVista = -1L
        ultimaContinua = false
        java.util.Arrays.fill(ultimaPorTecla, Long.MIN_VALUE / 2)
        java.util.Arrays.fill(abierta, -1)
    }

    fun alNivel(posMs: Long, tecla: Int, alto: Boolean) {
        if (tecla < 0 || tecla >= TECLAS || abierta[tecla] < 0) return
        if (alto) {
            if (posMs > ultimoAlto[tecla]) ultimoAlto[tecla] = posMs
        } else if (posMs - ultimoAlto[tecla] >= GRACIA_DE_SOSTENIDO_MS) {
            cerrar(tecla)
        }
    }

    fun hayAbierta(tecla: Int): Boolean = tecla in 0 until TECLAS && abierta[tecla] >= 0

    private fun cerrar(tecla: Int, tope: Long = Long.MAX_VALUE) {
        val i = abierta[tecla]
        if (i < 0) return
        abierta[tecla] = -1
        duraciones[i] = NotasGuardadas.cuantizar(minOf(ultimoAlto[tecla], tope) - tiempos[i]).toByte()
    }

    fun alPosicion(posMs: Long) {
        if (buckets == 0 || posMs < 0L) return
        val u = ultimaMarca
        ultimaMarca = posMs
        val continua = u >= 0L && posMs > u && posMs - u <= MAX_HUECO_MS
        ultimaContinua = continua
        if (continua) {
            var b = (u / BUCKET_MS).toInt() + 1
            val fin = (posMs / BUCKET_MS).toInt()
            while (b < fin) {
                marcarBucket(b)
                b++
            }
        }
        marcar(posMs)
        ultimaPosicionVista = posMs
        if (continua) cerrarCola()
    }

    fun cerrarColaSiContinua() {
        if (ultimaContinua) cerrarCola()
    }

    fun cerrarCola() {
        val p = ultimaPosicionVista
        if (buckets == 0 || p < 0L || duracion - p > COLA_MS) return
        var b = (p / BUCKET_MS).toInt()
        while (b < buckets) {
            marcarBucket(b)
            b++
        }
    }

    fun cortar() {
        ultimaMarca = -1L
    }

    val bucketsCubiertos: Int get() = cubiertos

    fun porcentajeCon(base: ByteArray?): Int {
        if (buckets <= 0) return -1
        if (base == null || base.isEmpty()) return porcentaje()
        var c = 0
        for (b in 0 until buckets) {
            if (FusionDeNotas.bit(base, b) || FusionDeNotas.bit(mascara, b)) c++
        }
        return FusionDeNotas.porcentajeDe(c, buckets)
    }

    private fun marcar(posMs: Long) {
        if (buckets == 0 || posMs < 0L) return
        marcarBucket((posMs / BUCKET_MS).toInt())
    }

    private fun marcarBucket(b: Int) {
        if (b < 0 || b >= buckets) return
        val bit = 1 shl (b and 7)
        val cur = mascara[b shr 3].toInt()
        if (cur and bit == 0) {
            mascara[b shr 3] = (cur or bit).toByte()
            cubiertos++
        }
    }

    fun onHit(posMs: Long, tecla: Int) {
        if (tecla < 0 || tecla >= TECLAS || posMs < 0L || posMs > MAX_DURACION_MS) return
        if (cantidad >= maxNotas) return
        val ult = ultimaPorTecla[tecla]
        val d = posMs - ult
        if (d < DEDUPE_MS && d > -DEDUPE_MS) return
        if (cantidad > 0 && posMs < tiempos[cantidad - 1]) desordenado = true
        cerrar(tecla, posMs)
        ultimaPorTecla[tecla] = posMs
        tiempos[cantidad] = posMs.toInt()
        teclas[cantidad] = tecla.toByte()
        duraciones[cantidad] = 0
        abierta[tecla] = cantidad
        ultimoAlto[tecla] = posMs
        cantidad++
        marcar(posMs)
    }

    val cobertura: Float
        get() = if (buckets == 0) 0f else cubiertos.toFloat() / buckets.toFloat()

    fun porcentaje(): Int = if (buckets <= 0) -1 else FusionDeNotas.porcentajeDe(cubiertos, buckets)

    fun mascaraCopia(): ByteArray = mascara.copyOf((buckets + 7) / 8)

    fun aNotas(): NotasGuardadas {
        for (t in 0 until TECLAS) cerrar(t)
        ordenar()
        return NotasGuardadas(tiempos.copyOf(cantidad), teclas.copyOf(cantidad), cantidad, null, 0, duraciones.copyOf(cantidad))
    }

    fun finish(): ByteArray = aNotas().codificar()

    private fun ordenar() {
        if (!desordenado) return
        for (i in 1 until cantidad) {
            val t = tiempos[i]
            val k = teclas[i]
            val d = duraciones[i]
            var j = i - 1
            while (j >= 0 && tiempos[j] > t) {
                tiempos[j + 1] = tiempos[j]
                teclas[j + 1] = teclas[j]
                duraciones[j + 1] = duraciones[j]
                j--
            }
            tiempos[j + 1] = t
            teclas[j + 1] = k
            duraciones[j + 1] = d
        }
        desordenado = false
    }

    companion object {
        const val TECLAS = 3
        const val MAX_NOTAS = 3000
        const val DEDUPE_MS = 60L
        const val GRACIA_DE_SOSTENIDO_MS = 120L
        const val BUCKET_MS = 1000L
        const val MAX_HUECO_MS = 2500L
        const val COLA_MS = 3000L
        const val MAX_DURACION_MS = 30L * 60L * 1000L
    }
}
