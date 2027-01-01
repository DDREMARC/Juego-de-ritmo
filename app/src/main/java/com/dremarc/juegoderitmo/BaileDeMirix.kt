package com.dremarc.juegoderitmo

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

object CanalesDeMirix {
    const val LX = 0
    const val LY = 1
    const val LR = 2
    const val RX = 3
    const val RY = 4
    const val RR = 5
    const val H = 6
    const val HR = 7
    const val RO = 8
    const val SX = 9
    const val MID = 10
    const val HD = 11
    const val SD = 12
    const val CY = 13
    const val CX = 14
    const val A = 15
    const val BI1 = 16
    const val BI2 = 17
    const val BD1 = 18
    const val BD2 = 19
    const val SW = 20
    const val WI = 21
    const val WD = 22
    const val AB_I = 23
    const val AB_D = 24
    const val C1 = 25
    const val C2 = 26
    const val C3 = 27
    const val CANTIDAD = 28
}

class PoseDeMirix {
    val v = FloatArray(CanalesDeMirix.CANTIDAD)
    var cara = 0
    var manoIzquierda = 0
    var manoDerecha = 0
    var detras = false

    fun copiarDe(o: PoseDeMirix) {
        for (i in v.indices) v[i] = o.v[i]
        cara = o.cara
        manoIzquierda = o.manoIzquierda
        manoDerecha = o.manoDerecha
        detras = o.detras
    }

    fun mezclar(a: PoseDeMirix, b: PoseDeMirix, u: Float) {
        val k = AnimacionDelMenu.suavizado(u)
        for (i in v.indices) v[i] = a.v[i] + (b.v[i] - a.v[i]) * k
        if (a.cara != b.cara) {
            val o = if (u < 0.5f) a else b
            v[CanalesDeMirix.C1] = o.v[CanalesDeMirix.C1]
            v[CanalesDeMirix.C2] = o.v[CanalesDeMirix.C2]
            v[CanalesDeMirix.C3] = o.v[CanalesDeMirix.C3]
        }
        val o = if (u < 0.5f) a else b
        cara = o.cara
        manoIzquierda = o.manoIzquierda
        manoDerecha = o.manoDerecha
        detras = o.detras
    }
}

class TablaDeBaile(canales: Array<String>, discretos: String, val periodo: Float, private val cicla: Boolean = true) {
    private val datos = Array(CanalesDeMirix.CANTIDAD) { decodificar(canales[it]) }
    private val codigos = IntArray(datos[0].size).also { a ->
        var i = 0
        var desde = 0
        val s = discretos
        for (k in 0..s.length) {
            if (k == s.length || s[k] == ',') {
                a[i++] = s.substring(desde, k).toInt()
                desde = k + 1
            }
        }
    }

    val muestras: Int get() = datos[0].size

    fun valor(canal: Int, segundos: Float): Float = if (cicla) interpolar(datos[canal], segundos * TablasDeMirix.MUESTRAS_POR_SEGUNDO) else interpolarSinVuelta(datos[canal], segundos * TablasDeMirix.MUESTRAS_POR_SEGUNDO)

    fun codigo(segundos: Float): Int {
        val n = codigos.size
        var i = floor(segundos * TablasDeMirix.MUESTRAS_POR_SEGUNDO + 0.5f).toInt()
        if (cicla) {
            i %= n
            if (i < 0) i += n
        } else {
            i = i.coerceIn(0, n - 1)
        }
        return codigos[i]
    }

    fun rellenar(pose: PoseDeMirix, segundos: Float) {
        val d = datos
        val u = segundos * TablasDeMirix.MUESTRAS_POR_SEGUNDO
        for (c in 0 until CanalesDeMirix.CANTIDAD) pose.v[c] = if (cicla) interpolar(d[c], u) else interpolarSinVuelta(d[c], u)
        pose.v[CanalesDeMirix.AB_I] = pose.v[CanalesDeMirix.AB_I].coerceIn(0f, 1f)
        pose.v[CanalesDeMirix.AB_D] = pose.v[CanalesDeMirix.AB_D].coerceIn(0f, 1f)
        val k = codigo(segundos)
        pose.cara = k and 15
        pose.manoIzquierda = (k shr 4) and 15
        pose.manoDerecha = (k shr 8) and 15
        pose.detras = (k shr 12) and 1 == 1
    }

    companion object {
        fun decodificar(texto: String): FloatArray {
            var n = 1
            for (c in texto) if (c == ',') n++
            val r = FloatArray(n)
            var i = 0
            var desde = 0
            for (k in 0..texto.length) {
                if (k == texto.length || texto[k] == ',') {
                    r[i++] = texto.substring(desde, k).toFloat()
                    desde = k + 1
                }
            }
            return r
        }

        fun interpolarSinVuelta(t: FloatArray, u: Float): Float {
            val n = t.size
            val uu = u.coerceIn(0f, (n - 1).toFloat())
            val i = min(floor(uu).toInt(), n - 2)
            val f = uu - i
            val p0 = t[max(i - 1, 0)]
            val p1 = t[i]
            val p2 = t[i + 1]
            val p3 = t[min(i + 2, n - 1)]
            return p1 + 0.5f * f * (p2 - p0 + f * (2f * p0 - 5f * p1 + 4f * p2 - p3 + f * (3f * (p1 - p2) + p3 - p0)))
        }

        fun interpolar(t: FloatArray, u: Float): Float {
            val n = t.size
            val entero = floor(u).toInt()
            val f = u - entero
            var i = entero % n
            if (i < 0) i += n
            val p0 = t[(i + n - 1) % n]
            val p1 = t[i]
            val p2 = t[(i + 1) % n]
            val p3 = t[(i + 2) % n]
            return p1 + 0.5f * f * (p2 - p0 + f * (2f * p0 - 5f * p1 + 4f * p2 - p3 + f * (3f * (p1 - p2) + p3 - p0)))
        }
    }
}

object BaileDeMirix {
    const val CALMA = 0
    const val SALSA = 1
    const val ELECTRO = 2
    const val ABURRIDA = 3
    const val REACCION = 4
    const val CANTIDAD = 5
    const val BAILES_DE_GRUPO = 3
    const val SEGUNDOS_DE_REACCION = 2.95f
    const val SEGUNDOS_DE_MEZCLA_LARGA = 0.6f

    const val VELOCIDAD_MINIMA = 0.6f
    const val VELOCIDAD_MAXIMA = 1.6f
    const val SEGUNDOS_DE_MEZCLA = 0.45f
    const val SEGUNDOS_DE_ALISADO = 0.6f
    const val CUADROS_DE_LAPIZ_POR_SEGUNDO = 7.5f

    val PULSOS_POR_MINUTO_DE_REFERENCIA = floatArrayOf(60f, 90f, 120f, 60f, 60f)
    val INSTANTE_QUIETO = floatArrayOf(1.5f, 1.58f, 1.04f, 1.0f, 2.95f)

    val tablas: Array<TablaDeBaile> by lazy {
        arrayOf(
            TablaDeBaile(TablasDeMirix.CANALES_CALMA, TablasDeMirix.DISCRETOS_CALMA, TablasDeMirix.MUESTRAS_CALMA / TablasDeMirix.MUESTRAS_POR_SEGUNDO.toFloat()),
            TablaDeBaile(TablasDeMirix.CANALES_SALSA, TablasDeMirix.DISCRETOS_SALSA, TablasDeMirix.MUESTRAS_SALSA / TablasDeMirix.MUESTRAS_POR_SEGUNDO.toFloat()),
            TablaDeBaile(TablasDeMirix.CANALES_ELECTRO, TablasDeMirix.DISCRETOS_ELECTRO, TablasDeMirix.MUESTRAS_ELECTRO / TablasDeMirix.MUESTRAS_POR_SEGUNDO.toFloat()),
            TablaDeBaile(TablasDeMirix.CANALES_ABURRIDA, TablasDeMirix.DISCRETOS_ABURRIDA, TablasDeMirix.MUESTRAS_ABURRIDA / TablasDeMirix.MUESTRAS_POR_SEGUNDO.toFloat()),
            TablaDeBaile(TablasDeMirix.CANALES_REACCION, TablasDeMirix.DISCRETOS_REACCION, SEGUNDOS_DE_REACCION, false),
        )
    }

    fun baileDelGrupo(grupo: Int): Int = when (grupo) {
        GrupoDeRitmo.MEDIA -> SALSA
        GrupoDeRitmo.RAPIDA, GrupoDeRitmo.MUY_RAPIDA -> ELECTRO
        else -> CALMA
    }

    fun velocidad(baile: Int, pulsosPorMinuto: Float): Float {
        if (!(pulsosPorMinuto > 0f) || baile !in 0 until BAILES_DE_GRUPO) return 1f
        return (pulsosPorMinuto / PULSOS_POR_MINUTO_DE_REFERENCIA[baile]).coerceIn(VELOCIDAD_MINIMA, VELOCIDAD_MAXIMA)
    }

    fun indiceSonando(hashes: LongArray, duraciones: IntArray, cantidad: Int, clave: Long, duracionMs: Int, hayAplicacion: Boolean, toleranciaMs: Long): Int {
        if (!hayAplicacion) return -1
        for (r in 0 until cantidad) {
            if (hashes[r] == clave && abs(duraciones[r] - duracionMs).toLong() <= toleranciaMs) return r
        }
        return -1
    }

    fun cuadroDeLapiz(segundos: Float): Int = floor(max(segundos, 0f) * CUADROS_DE_LAPIZ_POR_SEGUNDO).toInt()
}

class BailarinDeMirix(var reducido: Boolean = false) {
    val pose = PoseDeMirix()
    private val desde = PoseDeMirix()
    private val hacia = PoseDeMirix()
    private val congelada = PoseDeMirix()
    private val inicial = PoseDeMirix()
    private val codo = PoseDeMirix()
    private val final84 = PoseDeMirix()
    private val relojes = FloatArray(BaileDeMirix.CANTIDAD)
    var baile = BaileDeMirix.ABURRIDA
        private set
    var anterior = -1
        private set
    var mezcla = 1f
        private set
    var velocidad = 1f
        private set
    private var duracionDeMezcla = BaileDeMirix.SEGUNDOS_DE_MEZCLA
    private var primera = true

    fun avanzar(segundos: Float, baileDelGrupo: Int, pulsosPorMinuto: Float, hayMusica: Boolean = true) {
        val dt = min(max(segundos, 0f), 0.1f)
        val t = BaileDeMirix.tablas
        val meta = if (hayMusica) baileDelGrupo else BaileDeMirix.ABURRIDA
        if (reducido) {
            baile = meta
            anterior = -1
            mezcla = 1f
            primera = false
            t[baile].rellenar(pose, BaileDeMirix.INSTANTE_QUIETO[baile])
            return
        }
        if (primera) {
            primera = false
            baile = meta
            velocidad = BaileDeMirix.velocidad(baile, pulsosPorMinuto)
        } else if (baile == BaileDeMirix.REACCION) {
            if (!hayMusica) {
                empezarMezcla(BaileDeMirix.ABURRIDA, false, BaileDeMirix.SEGUNDOS_DE_MEZCLA_LARGA)
            } else if (relojes[BaileDeMirix.REACCION] >= BaileDeMirix.SEGUNDOS_DE_REACCION) {
                empezarMezcla(meta, true, BaileDeMirix.SEGUNDOS_DE_MEZCLA_LARGA)
            }
        } else if (baile == BaileDeMirix.ABURRIDA && hayMusica) {
            inicial.copiarDe(pose)
            baile = BaileDeMirix.REACCION
            anterior = -1
            mezcla = 1f
            relojes[BaileDeMirix.REACCION] = 0f
            prepararReaccion()
        } else if (meta != baile) {
            val larga = meta == BaileDeMirix.ABURRIDA || baile == BaileDeMirix.ABURRIDA
            empezarMezcla(meta, mezcla >= 1f, if (larga) BaileDeMirix.SEGUNDOS_DE_MEZCLA_LARGA else BaileDeMirix.SEGUNDOS_DE_MEZCLA)
        }
        val objetivo = BaileDeMirix.velocidad(baile, pulsosPorMinuto)
        velocidad = AnimacionDelMenu.acercar(velocidad, objetivo, dt, BaileDeMirix.SEGUNDOS_DE_ALISADO)
        avanzarReloj(baile, dt * velocidad, t)
        if (mezcla < 1f) {
            if (anterior >= 0) avanzarReloj(anterior, dt * velocidad, t)
            mezcla = min(1f, mezcla + dt / duracionDeMezcla)
        }
        rellenarDe(baile, hacia, t)
        if (mezcla >= 1f) {
            pose.copiarDe(hacia)
            anterior = -1
        } else {
            if (anterior >= 0) rellenarDe(anterior, desde, t) else desde.copiarDe(congelada)
            pose.mezclar(desde, hacia, mezcla)
        }
    }

    private fun empezarMezcla(nuevo: Int, conservarAnterior: Boolean, duracion: Float) {
        if (conservarAnterior) {
            anterior = baile
        } else {
            congelada.copiarDe(pose)
            anterior = -1
        }
        baile = nuevo
        mezcla = 0f
        duracionDeMezcla = duracion
    }

    private fun prepararReaccion() {
        codo.copiarDe(inicial)
        val v = codo.v
        v[CanalesDeMirix.HD] = 12f
        v[CanalesDeMirix.SD] = 4f
        v[CanalesDeMirix.CY] = 6f
        v[CanalesDeMirix.A] = -4f
        v[CanalesDeMirix.BI1] = 20f
        v[CanalesDeMirix.BI2] = 6f
        v[CanalesDeMirix.BD1] = 54f
        v[CanalesDeMirix.BD2] = -70f
        BaileDeMirix.tablas[BaileDeMirix.REACCION].rellenar(final84, INSTANTE_FINAL)
    }

    private fun rellenarDe(b: Int, destino: PoseDeMirix, t: Array<TablaDeBaile>) {
        val s = relojes[b]
        t[b].rellenar(destino, s)
        if (b != BaileDeMirix.REACCION || s >= INSTANTE_FINAL) return
        val v = destino.v
        for (c in 0..CanalesDeMirix.WD) {
            v[c] = when {
                s < 0.22f -> inicial.v[c]
                s < 0.5f -> inicial.v[c] + (codo.v[c] - inicial.v[c]) * AnimacionDelMenu.suavizado((s - 0.22f) / 0.28f)
                else -> codo.v[c] + (final84.v[c] - codo.v[c]) * AnimacionDelMenu.suavizado((s - 0.5f) / 0.34f)
            }
        }
    }

    private fun avanzarReloj(b: Int, dt: Float, t: Array<TablaDeBaile>) {
        var r = relojes[b] + dt
        val p = t[b].periodo
        if (b == BaileDeMirix.REACCION) {
            relojes[b] = min(r, p)
            return
        }
        if (r >= p) r -= floor(r / p) * p
        relojes[b] = r
    }

    fun segundosDelBaile(b: Int): Float = relojes[b]

    companion object {
        const val INSTANTE_FINAL = 0.84f
    }
}

class DisposicionDeMirix {
    var visible = false
        private set
    var origenX = 0f
        private set
    var origenY = 0f
        private set
    var escala = 0f
        private set
    var sueloY = 0f
        private set
    var sueloX0 = 0f
        private set
    var sueloX1 = 0f
        private set
    var izquierda = 0f
        private set
    var derecha = 0f
        private set
    var arriba = 0f
        private set

    fun calcular(l: DisposicionDelMenu, margenIzquierdo: Float, panelIzquierda: Float, panelAbajo: Float) {
        visible = false
        val ancho = l.ancho
        val alto = l.alto
        val d = l.densidad
        if (!(ancho > 0f) || !(alto > 0f)) return
        val uv = alto / 1080f
        val sx = min(uv, ancho / 2400f)
        val cx = ancho / 2f
        val sueloDeDiseno = alto - SUELO_Y * uv
        val topeDeDiseno = alto - SUELO_Y * uv + (ALTO_SOBRE_SUELO) * sx
        val hueco = 16f * d
        var limiteIzq = max(margenIzquierdo, 0f) + 8f * d
        var limiteDer = Float.MAX_VALUE
        for (s in DisposicionDelMenu.PRIMERO_DE_PRINCIPAL..DisposicionDelMenu.ULTIMO_DE_PRINCIPAL) {
            if (!l.visible[s] || l.x1[s] - l.x0[s] < 1f) continue
            if (l.y1[s] < sueloDeDiseno - 6f * sx || l.y0[s] > topeDeDiseno) continue
            if (l.x0[s] - hueco < limiteDer) limiteDer = l.x0[s] - hueco
        }
        if (topeDeDiseno > panelAbajo && panelIzquierda - hueco < limiteDer) limiteDer = panelIzquierda - hueco
        val disponible = limiteDer - limiteIzq
        val total = EXTENSION_IZQUIERDA + EXTENSION_DERECHA
        val f = min(sx, disponible / total)
        if (!(f >= MINIMO_RELATIVO * sx) || !(f > 0f)) return
        val ideal = cx + (ORIGEN_X - 1200f) * sx
        val ox = ideal.coerceIn(limiteIzq + EXTENSION_IZQUIERDA * f, max(limiteIzq + EXTENSION_IZQUIERDA * f, limiteDer - EXTENSION_DERECHA * f))
        escala = f * ESCALA_DE_DISENO
        origenX = ox
        sueloY = alto - SUELO_Y * uv
        origenY = sueloY + SUELO_LOCAL * escala
        izquierda = ox - EXTENSION_IZQUIERDA * f
        derecha = ox + EXTENSION_DERECHA * f
        arriba = sueloY + ALTO_SOBRE_SUELO * f
        sueloX0 = ox - 240f * f
        sueloX1 = ox + 240f * f
        visible = true
    }

    companion object {
        const val ESCALA_DE_DISENO = 1.36f
        const val ORIGEN_X = 330f
        const val SUELO_Y = 988f
        const val SUELO_LOCAL = 284.8f
        const val EXTENSION_IZQUIERDA = 300f
        const val EXTENSION_DERECHA = 300f
        const val ALTO_SOBRE_SUELO = 710f
        const val MINIMO_RELATIVO = 0.5f
    }
}
