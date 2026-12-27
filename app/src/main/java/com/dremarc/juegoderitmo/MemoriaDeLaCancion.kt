package com.dremarc.juegoderitmo

import java.util.concurrent.Executors

interface FuenteDeNotasGuardadas {
    val activa: Boolean
    val desfaseMs: Int
    fun entre(desdeMs: Long, horizonteMs: Long, tiempos: IntArray, teclas: ByteArray): Int
}

class MemoriaDeLaCancion(
    private val proveedor: () -> MemoriaDeCanciones?,
    private val ejecutar: (Runnable) -> Unit = EJECUTOR_POR_DEFECTO,
) : FuenteDeNotasGuardadas {
    private class Carga(val generacion: Int, val notas: NotasGuardadas?)

    private val registro = RegistroDeNotas()
    private val alineador = AlineadorDeNotas()
    private val candado = Any()
    @Volatile private var guardadas: NotasGuardadas? = null
    @Volatile private var carga: Carga? = null
    @Volatile private var generacion = 0
    private var cancionActiva = false
    private var clave = 0L
    private var tituloDeLaClave: String? = null
    private var artistaDeLaClave: String? = null
    private var claveDeLaFicha = 0L
    private var duracionMs = 0L
    private var ultimaPosicionMs = 0L
    private var sinFichaDesdeMs = Double.NaN

    val grabando: Boolean
        @Synchronized get() = cancionActiva

    val cancionConocida: Boolean
        get() = guardadas != null

    val confianza: Float
        @Synchronized get() = if (guardadas == null) 0f else alineador.confianza

    @get:Synchronized
    override val desfaseMs: Int
        get() = alineador.desfaseMs

    @get:Synchronized
    override val activa: Boolean
        get() = guardadas != null && alineador.confianza >= UMBRAL_DE_CONFIANZA

    val notasGrabadas: Int
        @Synchronized get() = registro.cantidad

    val coberturaGrabada: Float
        @Synchronized get() = registro.cobertura

    val estado: Int
        @Synchronized get() = when {
            !cancionActiva -> SIN_MEMORIA
            guardadas == null -> GRABANDO
            alineador.confianza >= UMBRAL_DE_CONFIANZA -> USANDO
            else -> ALINEANDO
        }

    @Synchronized
    override fun entre(desdeMs: Long, horizonteMs: Long, tiempos: IntArray, teclas: ByteArray): Int {
        val g = guardadas ?: return 0
        return g.entre(desdeMs, horizonteMs, alineador.desfaseMs, tiempos, teclas)
    }

    @Synchronized
    fun avanzar(
        ficha: FichaDeMusica?,
        posicionMs: Long,
        acceso: Boolean,
        activo: Boolean,
        edadMs: Float,
        golpes: BooleanArray,
        golpesNuevos: Boolean,
        horaMs: Double,
    ) {
        val valida = acceso && ficha != null && ficha.titulo.isNotBlank() &&
            ficha.duracionMs > 0L && ficha.duracionMs <= RegistroDeNotas.MAX_DURACION_MS
        if (!valida || ficha == null) {
            if (cancionActiva) {
                if (sinFichaDesdeMs.isNaN()) sinFichaDesdeMs = horaMs
                else if (horaMs - sinFichaDesdeMs >= MS_SIN_FICHA_PARA_CERRAR) terminarCancion(false)
            }
            return
        }
        sinFichaDesdeMs = Double.NaN
        if (ficha.titulo !== tituloDeLaClave || ficha.artista !== artistaDeLaClave) {
            claveDeLaFicha = MemoriaDeCanciones.clave(ficha.titulo, ficha.artista)
            tituloDeLaClave = ficha.titulo
            artistaDeLaClave = ficha.artista
        }
        val k = claveDeLaFicha
        val reinicio = cancionActiva && posicionMs < ultimaPosicionMs - MS_DE_SALTO_ATRAS && posicionMs < MS_DE_INICIO
        val otra = !cancionActiva || k != clave ||
            Math.abs(ficha.duracionMs - duracionMs) > MemoriaDeCanciones.TOLERANCIA_MS
        if (otra || reinicio) {
            terminarCancion(false)
            empezar(k, ficha.duracionMs)
        }
        ultimaPosicionMs = posicionMs
        recogerCarga()
        if (!ficha.reproduciendo || !activo) return
        registro.alPosicion(posicionMs)
        val g = guardadas
        if (g != null) alineador.alPosicion(posicionMs)
        if (!golpesNuevos) return
        val pos = posicionMs - edadMs.toLong()
        for (t in 0 until RegistroDeNotas.TECLAS) {
            if (!golpes[t]) continue
            registro.onHit(pos, t)
            if (g != null) alineador.onHit(pos, t, g)
        }
    }

    @Synchronized
    fun alPausar() {
        terminarCancion(false)
    }

    private fun empezar(k: Long, dur: Long) {
        cancionActiva = true
        clave = k
        duracionMs = dur
        ultimaPosicionMs = 0L
        registro.iniciar(dur)
        alineador.reiniciar()
        guardadas = null
        carga = null
        val gen = ++generacion
        ejecutar(
            Runnable {
                val notas = try {
                    synchronized(candado) { proveedor()?.get(k, dur) }
                } catch (e: RuntimeException) {
                    null
                }
                carga = Carga(gen, notas)
            },
        )
    }

    private fun recogerCarga() {
        val c = carga ?: return
        if (c.generacion != generacion) return
        carga = null
        if (c.notas != null && c.notas.cantidad > 0) {
            guardadas = c.notas
            alineador.reiniciar()
        }
    }

    private fun terminarCancion(sincrono: Boolean) {
        if (!cancionActiva) return
        cancionActiva = false
        val alineada = guardadas != null && alineador.confianza >= UMBRAL_DE_CONFIANZA
        val desfase = alineador.desfaseMs
        guardadas = null
        carga = null
        generacion++
        alineador.reiniciar()
        if (registro.cantidad < MINIMO_DE_NOTAS || registro.cobertura < COBERTURA_MINIMA) return
        val notas = if (alineada) desplazar(registro.aNotas(), desfase) else registro.aNotas()
        val mascara = if (alineada) desplazarMascara(registro.mascaraCopia(), desfase) else registro.mascaraCopia()
        val k = clave
        val dur = duracionMs
        val tarea = Runnable {
            try {
                synchronized(candado) {
                    val m = proveedor()
                    if (m != null) {
                        m.put(k, dur, notas, mascara, alineada)
                        m.save()
                    }
                }
            } catch (e: RuntimeException) {
            }
        }
        if (sincrono) tarea.run() else ejecutar(tarea)
    }

    companion object {
        fun desplazar(notas: NotasGuardadas, desfaseMs: Int): NotasGuardadas {
            if (desfaseMs == 0) return notas
            val t = IntArray(notas.cantidad)
            val k = ByteArray(notas.cantidad)
            var n = 0
            for (i in 0 until notas.cantidad) {
                val v = notas.tiempos[i] - desfaseMs
                if (v < 0) continue
                t[n] = v
                k[n] = notas.teclas[i]
                n++
            }
            return NotasGuardadas(t, k, n)
        }

        fun desplazarMascara(mascara: ByteArray, desfaseMs: Int): ByteArray {
            val pasos = Math.round(desfaseMs / RegistroDeNotas.BUCKET_MS.toFloat())
            if (pasos == 0) return mascara
            val out = ByteArray(mascara.size)
            for (b in 0 until mascara.size * 8) {
                if ((mascara[b shr 3].toInt() and (1 shl (b and 7))) == 0) continue
                val d = b - pasos
                if (d < 0 || (d shr 3) >= out.size) continue
                out[d shr 3] = (out[d shr 3].toInt() or (1 shl (d and 7))).toByte()
            }
            return out
        }

        const val SIN_MEMORIA = 0
        const val GRABANDO = 1
        const val ALINEANDO = 2
        const val USANDO = 3
        const val UMBRAL_DE_CONFIANZA = 0.4f
        const val MINIMO_DE_NOTAS = 20
        const val COBERTURA_MINIMA = 0.3f
        private const val MS_SIN_FICHA_PARA_CERRAR = 3000.0
        private const val MS_DE_SALTO_ATRAS = 10000L
        private const val MS_DE_INICIO = 10000L

        private val HILO by lazy {
            Executors.newSingleThreadExecutor { r -> Thread(r, "memoria-de-canciones").apply { isDaemon = true } }
        }

        val EJECUTOR_POR_DEFECTO: (Runnable) -> Unit = { HILO.execute(it) }
    }
}
