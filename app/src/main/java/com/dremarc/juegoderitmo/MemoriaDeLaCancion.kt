package com.dremarc.juegoderitmo

import java.util.concurrent.Executors

interface FuenteDeNotasGuardadas {
    val activa: Boolean
    val desfaseMs: Int
    fun entre(desdeMs: Long, horizonteMs: Long, tiempos: IntArray, teclas: ByteArray): Int

    fun confirmarPerfecto(tiempoGuardadoMs: Int, tecla: Int, desvioMs: Int) {
    }

    fun confirmarDeOido(tecla: Int) {
    }

    fun entreConfirmadas(desdeMs: Long, horizonteMs: Long, tiempos: IntArray, teclas: ByteArray): Int =
        entre(desdeMs, horizonteMs, tiempos, teclas)

    fun entre(desdeMs: Long, horizonteMs: Long, tiempos: IntArray, teclas: ByteArray, duraciones: ByteArray): Int {
        val n = entre(desdeMs, horizonteMs, tiempos, teclas)
        java.util.Arrays.fill(duraciones, 0, minOf(n, duraciones.size), 0)
        return n
    }
}

object DecisionDeMemoria {
    const val UMBRAL_NUEVA = 0.4f
    const val UMBRAL_CONOCIDA = 0.25f

    fun activa(hayNotas: Boolean, conocida: Boolean, confianza: Float, golpesVivos: Int, caida: Boolean = false): Boolean {
        if (!hayNotas) return false
        if (!conocida || caida) return confianza >= UMBRAL_NUEVA
        return golpesVivos < AlineadorDeNotas.MIN_GOLPES || confianza >= UMBRAL_CONOCIDA
    }
}

class CapturaDeRitmo {
    var periodoMs = 0.0
        private set
    var faseDeCancionMs = 0.0
        private set
    var confianza = 0f
        private set
    val valido: Boolean get() = periodoMs > 0.0

    private var candidatoP = 0.0
    private var candidatoF = 0.0
    private var estableMs = 0.0
    private var ultimaHoraMs = Double.NaN

    fun reiniciar() {
        periodoMs = 0.0
        faseDeCancionMs = 0.0
        confianza = 0f
        candidatoP = 0.0
        candidatoF = 0.0
        estableMs = 0.0
        ultimaHoraMs = Double.NaN
    }

    fun muestrear(periodo: Double, faseMs: Double, confianzaViva: Float, relojDeCancionMs: Double, horaMs: Double) {
        val dt = if (ultimaHoraMs.isNaN()) 0.0 else horaMs - ultimaHoraMs
        ultimaHoraMs = horaMs
        if (!(periodo > 0.0) || relojDeCancionMs.isNaN() || confianzaViva < CONFIANZA_MINIMA || dt < 0.0 || dt > MS_MAXIMOS_ENTRE_MUESTRAS) {
            candidatoP = 0.0
            estableMs = 0.0
            return
        }
        var f = (faseMs + relojDeCancionMs) % periodo
        if (f < 0.0) f += periodo
        var mismaFase = false
        if (candidatoP > 0.0) {
            var d = (f - candidatoF) % candidatoP
            if (d > candidatoP / 2.0) d -= candidatoP
            if (d < -candidatoP / 2.0) d += candidatoP
            mismaFase = Math.abs(d) < FASE_MAXIMA * candidatoP
        }
        val mismoPeriodo = candidatoP > 0.0 && Math.abs(periodo - candidatoP) < PERIODO_MAXIMO * candidatoP
        if (mismaFase && mismoPeriodo) {
            estableMs += dt
        } else {
            estableMs = 0.0
            candidatoP = periodo
            candidatoF = f
        }
        if (estableMs >= MS_PARA_FIRMAR) {
            periodoMs = periodo
            faseDeCancionMs = f
            confianza = confianzaViva
        }
    }

    fun aRitmo(): RitmoGuardado? = if (valido) RitmoGuardado(periodoMs, faseDeCancionMs, confianza) else null

    companion object {
        const val CONFIANZA_MINIMA = 0.5f
        const val MS_PARA_FIRMAR = 5000.0
        const val FASE_MAXIMA = 0.1
        const val PERIODO_MAXIMO = 0.02
        private const val MS_MAXIMOS_ENTRE_MUESTRAS = 1000.0
    }
}

class MemoriaDeLaCancion(
    private val proveedor: () -> MemoriaDeCanciones?,
    private val ejecutar: (Runnable) -> Unit = EJECUTOR_POR_DEFECTO,
) : FuenteDeNotasGuardadas {
    private class Carga(val generacion: Int, val notas: NotasGuardadas?, val ritmo: RitmoGuardado?, val mascara: ByteArray?, val repartoViejo: Boolean = false)

    private val registro = RegistroDeNotas()
    private val alineador = AlineadorDeNotas()
    private val captura = CapturaDeRitmo()
    private val candado = Any()
    @Volatile private var guardadas: NotasGuardadas? = null
    @Volatile private var guardadasConRepartoViejo = false
    @Volatile private var carga: Carga? = null
    @Volatile private var generacion = 0
    @Volatile var ritmoGuardado: RitmoGuardado? = null
        private set
    private var cancionActiva = false
    private var clave = 0L
    private var tituloActual = ""
    private var artistaActual = ""
    private var tituloDeLaClave: String? = null
    private var artistaDeLaClave: String? = null
    private var claveDeLaFicha = 0L
    private var duracionMs = 0L
    private var ultimaPosicionMs = 0L
    private var sinFichaDesdeMs = Double.NaN
    private var alineadaEstaEscucha = false
    private var caidaTrasAlinear = false
    private var alineadaAlgunaVez = false
    private var desfaseBueno = 0
    private var porcentajeGuardado = -1
    @Volatile private var mascaraGuardada: ByteArray? = null
    private val confirmadasT = IntArray(MAX_CONFIRMADAS)
    private val confirmadasK = ByteArray(MAX_CONFIRMADAS)
    private val confirmadasD = IntArray(MAX_CONFIRMADAS)
    private var confirmadas = 0
    private val oidasT = IntArray(MAX_CONFIRMADAS)
    private val oidasK = ByteArray(MAX_CONFIRMADAS)
    private var oidas = 0
    private val golpeHoraMs = DoubleArray(RegistroDeNotas.TECLAS) { Double.NaN }
    private val golpePosMs = LongArray(RegistroDeNotas.TECLAS)
    private val golpeUsado = BooleanArray(RegistroDeNotas.TECLAS)
    private val umbralDeSostenido = UmbralDeSostenido()
    private var ultimaHoraMs = Double.NaN
    private var oyendoAhora = false
    private var sinMusica = false
    private var aplicacionActual = ""

    @Synchronized
    override fun confirmarPerfecto(tiempoGuardadoMs: Int, tecla: Int, desvioMs: Int) {
        if (!cancionActiva || guardadas == null || sinMusica || confirmadas >= MAX_CONFIRMADAS || tecla !in 0 until RegistroDeNotas.TECLAS) return
        confirmadasT[confirmadas] = tiempoGuardadoMs
        confirmadasK[confirmadas] = tecla.toByte()
        confirmadasD[confirmadas] = desvioMs
        confirmadas++
    }

    @Synchronized
    override fun confirmarDeOido(tecla: Int) {
        if (!cancionActiva || guardadas == null || !oyendoAhora || oidas >= MAX_CONFIRMADAS || tecla !in 0 until RegistroDeNotas.TECLAS) return
        val hora = golpeHoraMs[tecla]
        if (hora.isNaN() || golpeUsado[tecla] || ultimaHoraMs - hora > MS_VENTANA_DE_OIDO || golpePosMs[tecla] < 0L) return
        golpeUsado[tecla] = true
        oidasT[oidas] = golpePosMs[tecla].toInt()
        oidasK[oidas] = tecla.toByte()
        oidas++
    }

    val confirmadasDeOido: Int
        @Synchronized get() = oidas

    val confirmadasPerfectas: Int
        @Synchronized get() = confirmadas

    val porcentajeCapturado: Int
        @Synchronized get() = if (!cancionActiva) -1 else if (guardadas != null) maxOf(porcentajeGuardado, registro.porcentajeCon(mascaraGuardada)) else registro.porcentajeCon(mascaraGuardada)

    val grupoDeRitmo: Int
        @Synchronized get() = if (!cancionActiva) GrupoDeRitmo.SIN_DATOS else GrupoDeRitmo.clasificar((ritmoGuardado?.periodoMs ?: 0.0).toFloat(), guardadas?.cantidad ?: 0, duracionMs.toInt(), porcentajeGuardado)

    val grabando: Boolean
        @Synchronized get() = cancionActiva

    val tituloDeLaCancion: String
        @Synchronized get() = if (cancionActiva) tituloActual else ""

    val aplicacionSonando: String
        @Synchronized get() = if (cancionActiva && oyendoAhora) aplicacionActual else ""

    val claveSonando: Long
        @Synchronized get() = clave

    val duracionSonando: Int
        @Synchronized get() = duracionMs.toInt()

    val cancionConocida: Boolean
        get() = guardadas != null

    val repartoAdaptativo: Boolean
        get() = guardadas == null || !guardadasConRepartoViejo

    val confianza: Float
        @Synchronized get() = if (guardadas == null) 0f else alineador.confianza

    @get:Synchronized
    override val desfaseMs: Int
        get() = alineador.desfaseMs

    @get:Synchronized
    override val activa: Boolean
        get() = activaInterna()

    private fun activaInterna(): Boolean {
        val g = guardadas ?: return false
        refrescarHisteresis()
        return DecisionDeMemoria.activa(true, g.conocida(), alineador.confianza, alineador.golpesVivos, caidaTrasAlinear)
    }

    private fun refrescarHisteresis() {
        val c = alineador.confianza
        if (c >= UMBRAL_DE_ALINEACION_FIRME) {
            alineadaAlgunaVez = true
            desfaseBueno = alineador.desfaseMs
        }
        if (c >= DecisionDeMemoria.UMBRAL_NUEVA) {
            alineadaEstaEscucha = true
            caidaTrasAlinear = false
        } else if (alineadaEstaEscucha && c < DecisionDeMemoria.UMBRAL_CONOCIDA) {
            caidaTrasAlinear = true
        }
    }

    val ritmoCapturado: Boolean
        @Synchronized get() = captura.valido

    val notasGrabadas: Int
        @Synchronized get() = registro.cantidad

    val coberturaGrabada: Float
        @Synchronized get() = registro.cobertura

    val estado: Int
        @Synchronized get() = when {
            !cancionActiva -> SIN_MEMORIA
            guardadas == null -> GRABANDO
            activaInterna() -> USANDO
            else -> ALINEANDO
        }

    @Synchronized
    override fun entre(desdeMs: Long, horizonteMs: Long, tiempos: IntArray, teclas: ByteArray): Int {
        val g = guardadas ?: return 0
        return g.entre(desdeMs, horizonteMs, alineador.desfaseMs, tiempos, teclas)
    }

    @Synchronized
    override fun entreConfirmadas(desdeMs: Long, horizonteMs: Long, tiempos: IntArray, teclas: ByteArray): Int {
        val g = guardadas ?: return 0
        return g.entre(desdeMs, horizonteMs, alineador.desfaseMs, tiempos, teclas, null, true)
    }

    @Synchronized
    override fun entre(desdeMs: Long, horizonteMs: Long, tiempos: IntArray, teclas: ByteArray, duraciones: ByteArray): Int {
        val g = guardadas ?: return 0
        return g.entre(desdeMs, horizonteMs, alineador.desfaseMs, tiempos, teclas, duraciones)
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
        niveles: FloatArray? = null,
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
        val reinicio = cancionActiva && DetectorDeReinicio.esReinicio(ultimaPosicionMs, posicionMs)
        val otra = !cancionActiva || k != clave ||
            Math.abs(ficha.duracionMs - duracionMs) > MemoriaDeCanciones.TOLERANCIA_MS
        val aprendible = ficha.esMusica && ficha.appDeMusica
        if (otra || reinicio) {
            terminarCancion(false)
            if (aprendible) empezar(k, ficha.duracionMs, ficha.titulo, ficha.artista)
        }
        ultimaPosicionMs = posicionMs
        ultimaHoraMs = horaMs
        sinMusica = !aprendible
        oyendoAhora = ficha.reproduciendo && activo && !sinMusica
        aplicacionActual = ficha.aplicacion
        recogerCarga()
        if (!ficha.reproduciendo || !activo) {
            registro.cortar()
            return
        }
        if (!sinMusica) registro.alPosicion(posicionMs) else registro.cortar()
        val g = guardadas
        if (g != null) alineador.alPosicion(posicionMs)
        val pos = posicionMs - edadMs.toLong()
        if (golpesNuevos) {
            for (t in 0 until RegistroDeNotas.TECLAS) {
                if (!golpes[t]) continue
                if (!sinMusica) {
                    registro.onHit(pos, t)
                    umbralDeSostenido.nuevoGolpe(t)
                    golpeHoraMs[t] = horaMs - edadMs
                    golpePosMs[t] = pos
                    golpeUsado[t] = false
                }
                if (g != null) alineador.onHit(pos, t, g)
            }
        }
        if (!sinMusica && niveles != null && niveles.size >= RegistroDeNotas.TECLAS) {
            for (t in 0 until RegistroDeNotas.TECLAS) {
                if (registro.hayAbierta(t)) registro.alNivel(pos, t, umbralDeSostenido.alto(t, niveles[t])) else umbralDeSostenido.nuevoGolpe(t)
            }
        }
        if (g != null) refrescarHisteresis()
    }

    @Synchronized
    fun muestrearRitmo(periodoMs: Double, faseMs: Double, confianza: Float, relojDeCancionMs: Double, horaMs: Double) {
        if (!cancionActiva || sinMusica) return
        captura.muestrear(periodoMs, faseMs, confianza, relojDeCancionMs, horaMs)
    }

    @Synchronized
    fun olvidarLoAprendido(hash: Long, duracion: Int, despues: Runnable? = null) {
        if (!cancionActiva || clave != hash || Math.abs(duracionMs - duracion) > MemoriaDeCanciones.TOLERANCIA_MS) {
            if (despues != null) ejecutar(despues)
            return
        }
        captura.reiniciar()
        ritmoGuardado = null
        registro.iniciar(duracionMs)
        alineador.reiniciar()
        alineadaEstaEscucha = false
        caidaTrasAlinear = false
        alineadaAlgunaVez = false
        desfaseBueno = 0
        guardadas = null
        porcentajeGuardado = -1
        mascaraGuardada = null
        confirmadas = 0
        oidas = 0
        java.util.Arrays.fill(golpeHoraMs, Double.NaN)
        java.util.Arrays.fill(golpeUsado, false)
        carga = null
        generacion++
        if (despues != null) ejecutar(despues)
    }

    @Synchronized
    fun alPausar() {
        terminarCancion(false)
    }

    private fun empezar(k: Long, dur: Long, titulo: String, artista: String) {
        cancionActiva = true
        clave = k
        tituloActual = titulo
        artistaActual = artista
        duracionMs = dur
        captura.reiniciar()
        ritmoGuardado = null
        ultimaPosicionMs = 0L
        registro.iniciar(dur)
        umbralDeSostenido.reiniciar()
        alineador.reiniciar()
        alineadaEstaEscucha = false
        caidaTrasAlinear = false
        alineadaAlgunaVez = false
        desfaseBueno = 0
        guardadas = null
        porcentajeGuardado = -1
        confirmadas = 0
        oidas = 0
        java.util.Arrays.fill(golpeHoraMs, Double.NaN)
        java.util.Arrays.fill(golpeUsado, false)
        oyendoAhora = false
        carga = null
        mascaraGuardada = null
        val gen = ++generacion
        ejecutar(
            Runnable {
                val recuerdo = try {
                    synchronized(candado) { proveedor()?.abrir(k, dur, titulo, artista) }
                } catch (e: RuntimeException) {
                    null
                }
                carga = Carga(gen, recuerdo?.notas, recuerdo?.ritmo, recuerdo?.mascara, recuerdo != null && !recuerdo.repartoNuevo)
            },
        )
    }

    private fun recogerCarga() {
        val c = carga ?: return
        if (c.generacion != generacion) return
        carga = null
        if (c.notas != null && c.notas.cantidad > 0) {
            guardadasConRepartoViejo = c.repartoViejo
            guardadas = c.notas
            porcentajeGuardado = c.notas.porcentajeCapturado
            alineador.reiniciar()
            alineadaEstaEscucha = false
            caidaTrasAlinear = false
        }
        ritmoGuardado = c.ritmo
        mascaraGuardada = c.mascara
    }

    private fun terminarCancion(sincrono: Boolean) {
        if (!cancionActiva) return
        cancionActiva = false
        val alineada = guardadas != null && alineador.confianza >= UMBRAL_DE_CONFIANZA
        val desfase = alineador.desfaseMs
        registro.cerrarColaSiContinua()
        val extiende = !alineada && alineadaAlgunaVez && guardadas != null && porcentajeGuardado < 100 && registro.cantidad > 0
        val desfaseDeExtension = desfaseBueno
        alineadaAlgunaVez = false
        desfaseBueno = 0
        val confianzaDeAlineacion = alineador.confianza
        guardadas = null
        carga = null
        ritmoGuardado = null
        mascaraGuardada = null
        generacion++
        alineador.reiniciar()
        val nConfirmadas = confirmadas
        val nOidas = if (alineada) oidas else 0
        val soloPerfecto = (nConfirmadas > 0 || nOidas > 0) && porcentajeGuardado >= 100
        val conNotas = !soloPerfecto && registro.cantidad >= MINIMO_DE_NOTAS && registro.cobertura >= COBERTURA_MINIMA
        val refuerzoT = if (nConfirmadas > 0) confirmadasT.copyOf(nConfirmadas) else null
        val refuerzoK = if (nConfirmadas > 0) confirmadasK.copyOf(nConfirmadas) else null
        val refuerzoD = if (nConfirmadas > 0) confirmadasD.copyOf(nConfirmadas) else null
        var oidaT: IntArray? = null
        var oidaK: ByteArray? = null
        if (nOidas > 0 && alineada) {
            val t = IntArray(nOidas)
            val k = ByteArray(nOidas)
            var m = 0
            for (i in 0 until nOidas) {
                val v = oidasT[i] - desfase
                if (v < 0) continue
                t[m] = v
                k[m] = oidasK[i]
                m++
            }
            if (m > 0) {
                oidaT = t.copyOf(m)
                oidaK = k.copyOf(m)
            }
        }
        confirmadas = 0
        oidas = 0
        oyendoAhora = false
        java.util.Arrays.fill(golpeHoraMs, Double.NaN)
        porcentajeGuardado = -1
        val notas = if (!conNotas) null else if (alineada) desplazar(registro.aNotas(), desfase) else registro.aNotas()
        val mascara = if (!conNotas) null else if (alineada) desplazarMascara(registro.mascaraCopia(), desfase) else registro.mascaraCopia()
        val vivaCubierta = registro.bucketsCubiertos > 0
        val puedeCrearMascara = registro.cobertura >= COBERTURA_MINIMA_SOLO_MASCARA &&
            (captura.valido || registro.cantidad >= MINIMO_DE_NOTAS_SOLO_MASCARA)
        val mascaraViva = if (!vivaCubierta) null else if (alineada) desplazarMascara(registro.mascaraCopia(), desfase) else registro.mascaraCopia()
        val extNotas = if (extiende) desplazar(registro.aNotas(), desfaseDeExtension) else null
        val extMascara = if (extiende) desplazarMascara(registro.mascaraCopia(), desfaseDeExtension) else null
        val ritmo = captura.aRitmo()
        captura.reiniciar()
        val k = clave
        val dur = duracionMs
        val titulo = tituloActual
        val artista = artistaActual
        val tarea = Runnable {
            try {
                synchronized(candado) {
                    val m = proveedor()
                    if (m != null) {
                        val fusionada = notas != null && mascara != null &&
                            m.put(k, dur, notas, mascara, alineada, titulo, artista, confianzaDeAlineacion)
                        if (refuerzoT != null && refuerzoK != null && refuerzoD != null) m.reforzar(k, dur, refuerzoT, refuerzoK, refuerzoD, refuerzoT.size)
                        if (oidaT != null && oidaK != null) m.reforzarOidas(k, dur, oidaT, oidaK, oidaT.size)
                        if (extNotas != null && extMascara != null) m.extender(k, dur, extNotas, extMascara, titulo, artista)
                        else if (mascaraViva != null) m.unirMascara(k, dur, titulo, artista, mascaraViva, puedeCrearMascara, fusionada || alineada)
                        if (ritmo != null) m.ponerRitmo(k, dur, titulo, artista, ritmo, if (alineada) desfase else if (extiende) desfaseDeExtension else 0)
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
            val d = ByteArray(notas.cantidad)
            val dv = notas.duraciones
            var n = 0
            for (i in 0 until notas.cantidad) {
                val v = notas.tiempos[i] - desfaseMs
                if (v < 0) continue
                t[n] = v
                k[n] = notas.teclas[i]
                if (dv != null) d[n] = dv[i]
                n++
            }
            return NotasGuardadas(t, k, n, null, 0, if (dv != null) d else null)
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
        const val UMBRAL_DE_ALINEACION_FIRME = 0.6f
        const val MAX_CONFIRMADAS = 2048
        const val MINIMO_DE_NOTAS = 20
        const val COBERTURA_MINIMA = 0.3f
        const val COBERTURA_MINIMA_SOLO_MASCARA = 0.3f
        const val MINIMO_DE_NOTAS_SOLO_MASCARA = 5
        private const val MS_SIN_FICHA_PARA_CERRAR = 3000.0
        const val MS_VENTANA_DE_OIDO = 700.0

        private val HILO by lazy {
            Executors.newSingleThreadExecutor { r -> Thread(r, "memoria-de-canciones").apply { isDaemon = true } }
        }

        val EJECUTOR_POR_DEFECTO: (Runnable) -> Unit = { HILO.execute(it) }
    }
}
