package com.dremarc.juegoderitmo

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

enum class FaseDelSeguidor { AUSENTE, SIGUIENDO, AVISO, FIJO, SALIENDO }

class Seguidor(semillaInicial: Int = 0x5EED1234, val residente: Boolean = true) {
    var fase = FaseDelSeguidor.AUSENTE
        private set
    var x = 0f
        private set
    var y = 0f
        private set
    var angulo = 0f
        private set
    var modelo = 0
        private set
    var segundosEnLaFase = 0f
        private set
    var fueraDePantalla = true
        private set
    var borde = 0
        private set
    var fuerzaDePico = -1f
        private set
    var rapidezActual = 0f
        private set
    var rumboVisual = 0f
        private set
    var inclinacion = 0f
        private set
    var estiramiento = 1f
        private set
    var faseDeNado = 0f
        private set
    var cantidadDeRastro = 0
        private set
    var entradaX = 0f
        private set
    var entradaY = 0f
        private set
    var entradaLista = false
        private set
    var llamado = false
        private set

    val peligroso: Boolean
        get() = (fase == FaseDelSeguidor.AVISO || fase == FaseDelSeguidor.FIJO) && y <= 1.0f && y >= -0.02f && x >= -0.02f && x <= 1.02f

    val anguloVisual: Float
        get() = rumboVisual + inclinacion

    val disponible: Boolean
        get() = fase == FaseDelSeguidor.AUSENTE && !llamado

    val avisoDeEntrada: Float
        get() = if (fase == FaseDelSeguidor.AUSENTE && entradaLista && espera.isFinite()) (1f - espera / AVISO_DE_ENTRADA).coerceIn(0f, 1f) else 0f

    val rapidezFijada: Float
        get() = rapidezFija

    private var espera = 0.6f
    private var durezaAlSalir = 0f
    private var rapidezFija = 0f
    private var travieso = false
    private var segundosParaParar = 0f
    private var segundosQuieto = 0f
    private var yaParo = false
    private var variacion = 1f
    private var aceleracionSuave = 0f
    private var segundosDelRastro = 0f
    private var cabezaDelRastro = 0
    private val rastroEnX = FloatArray(PUNTOS_DE_RASTRO)
    private val rastroEnY = FloatArray(PUNTOS_DE_RASTRO)

    val quieto: Boolean
        get() = segundosQuieto > 0f
    private var semilla = if (semillaInicial == 0) 1 else semillaInicial

    init {
        if (!residente) espera = Float.POSITIVE_INFINITY
    }

    fun rastroX(i: Int): Float = rastroEnX[(cabezaDelRastro - i + PUNTOS_DE_RASTRO * 2) % PUNTOS_DE_RASTRO]

    fun rastroY(i: Int): Float = rastroEnY[(cabezaDelRastro - i + PUNTOS_DE_RASTRO * 2) % PUNTOS_DE_RASTRO]

    fun llamar(fuerza: Float = -1f, retraso: Float = 0f) {
        if (fase != FaseDelSeguidor.AUSENTE) return
        espera = min(espera, max(0f, retraso))
        llamado = true
        if (fuerza >= 0f) fuerzaDePico = fuerza.coerceIn(0f, 1f)
    }

    fun cancelarLlamada() {
        if (fase != FaseDelSeguidor.AUSENTE || residente) return
        espera = Float.POSITIVE_INFINITY
        llamado = false
        entradaLista = false
        fuerzaDePico = -1f
    }

    fun reiniciar(esperaInicial: Float = 0.6f) {
        fase = FaseDelSeguidor.AUSENTE
        segundosQuieto = 0f
        espera = if (residente) esperaInicial else Float.POSITIVE_INFINITY
        segundosEnLaFase = 0f
        limpiarEstado()
    }

    fun deshacerse(intensidad: Float) {
        segundosQuieto = 0f
        fase = FaseDelSeguidor.AUSENTE
        espera = if (residente) ESPERA_SUAVE + (ESPERA_DURA - ESPERA_SUAVE) * intensidad else Float.POSITIVE_INFINITY
        segundosEnLaFase = 0f
        limpiarEstado()
    }

    fun pedirSalida(intensidad: Float) {
        if (fase == FaseDelSeguidor.AUSENTE || fase == FaseDelSeguidor.SALIENDO) return
        if (x in LIMITE_VISIBLE_MIN..LIMITE_VISIBLE_MAX_X && y in LIMITE_VISIBLE_MIN..LIMITE_VISIBLE_MAX_Y) empezarASalir(intensidad) else deshacerse(intensidad)
    }

    private fun empezarASalir(intensidad: Float) {
        fase = FaseDelSeguidor.SALIENDO
        segundosEnLaFase = 0f
        segundosQuieto = 0f
        durezaAlSalir = intensidad.coerceIn(0f, 1f)
        if (rapidezActual < RAPIDEZ_MINIMA) rapidezActual = RAPIDEZ_MINIMA
    }

    private fun limpiarEstado() {
        llamado = false
        entradaLista = false
        fuerzaDePico = -1f
        rapidezActual = 0f
        aceleracionSuave = 0f
        estiramiento = 1f
        inclinacion = 0f
        cantidadDeRastro = 0
        variacion = 1f
    }

    fun rapidezPara(intensidad: Float, factorDeVelocidad: Float): Float {
        val fuerza = if (fuerzaDePico >= 0f) fuerzaDePico else intensidad.coerceIn(0f, 1f)
        val base = (RAPIDEZ_SUAVE + (RAPIDEZ_DURA - RAPIDEZ_SUAVE) * fuerza) * variacion * factorDeVelocidad.coerceIn(0.5f, 1.5f)
        return base.coerceIn(RAPIDEZ_MINIMA, RAPIDEZ_MAXIMA)
    }

    fun avanzar(
        segundos: Float,
        aspecto: Float,
        jugadorX: Float,
        jugadorY: Float,
        intensidad: Float,
        desdeAtras: Boolean,
        puedeAparecer: Boolean,
        puedeFijar: Boolean = true,
        cosenoMinimoParaFijar: Float = COSENO_MINIMO_PARA_FIJAR,
        factorDeVelocidad: Float = 1f,
    ) {
        if (segundos <= 0f) return
        if (fase == FaseDelSeguidor.AUSENTE) {
            if (!puedeAparecer) return
            espera -= segundos
            if (espera <= AVISO_DE_ENTRADA && !entradaLista) elegirEntrada(aspecto, jugadorX, jugadorY, desdeAtras)
            if (espera <= 0f) aparecer(aspecto, jugadorX, jugadorY, desdeAtras)
            return
        }
        segundosEnLaFase += segundos
        val dureza = intensidad.coerceIn(0f, 1f)
        val rapidez = rapidezPara(dureza, factorDeVelocidad)
        val xh = x * aspecto
        val dx = jugadorX * aspecto - xh
        val dy = jugadorY - y
        val distancia = hypot(dx, dy)
        when (fase) {
            FaseDelSeguidor.SIGUIENDO -> {
                var diferencia = atan2(dy, dx) - angulo
                while (diferencia > PI) diferencia -= (2 * PI).toFloat()
                while (diferencia < -PI) diferencia += (2 * PI).toFloat()
                val maximo = GIRO_MAXIMO * segundos
                angulo += diferencia.coerceIn(-maximo, maximo)
                if (travieso && !yaParo && segundosEnLaFase >= segundosParaParar) {
                    yaParo = true
                    segundosQuieto = SEGUNDOS_QUIETO
                }
                val enEspera = !puedeFijar
                val cerca = distancia < DISTANCIA_PARA_FIJAR + 0.15f
                val apunta = abs(cos(angulo)) >= cosenoMinimoParaFijar
                val freno = if (cerca && (enEspera || !apunta || distancia < DISTANCIA_MINIMA_PARA_FIJAR)) 0f else if (enEspera) 0.5f else 1f
                val arranque = smooth((segundosEnLaFase / SEGUNDOS_DE_ARRANQUE).coerceIn(0f, 1f))
                val objetivo = if (segundosQuieto > 0f) 0f else rapidez * freno * arranque
                if (segundosQuieto > 0f) segundosQuieto = max(0f, segundosQuieto - segundos)
                rapidezActual += (objetivo - rapidezActual) * (1f - exp(-segundos * SUAVIZADO_DE_RAPIDEZ))
                avanzarRecto(segundos, rapidezActual, aspecto)
                val listo = segundosEnLaFase >= SEGUNDOS_PARA_FIJAR || distancia <= DISTANCIA_PARA_FIJAR
                val enPantalla = x in 0f..1f && y in 0f..1f
                if (puedeFijar && enPantalla && (!travieso || yaParo) && segundosQuieto <= 0f && listo && distancia >= DISTANCIA_MINIMA_PARA_FIJAR && abs(cos(angulo)) >= cosenoMinimoParaFijar) {
                    fase = FaseDelSeguidor.AVISO
                    segundosEnLaFase = 0f
                    rapidezFija = rapidez
                } else if (segundosEnLaFase >= SEGUNDOS_PARA_RENDIRSE) {
                    empezarASalir(dureza)
                }
            }
            FaseDelSeguidor.AVISO -> {
                rapidezActual = rapidezFija * 0.5f
                avanzarRecto(segundos, rapidezActual, aspecto)
                if (segundosEnLaFase >= SEGUNDOS_DE_AVISO) {
                    fase = FaseDelSeguidor.FIJO
                    segundosEnLaFase = 0f
                }
            }
            FaseDelSeguidor.FIJO -> {
                rapidezActual = rapidezFija
                avanzarRecto(segundos, rapidezActual, aspecto)
                val xa = x * aspecto
                if (xa < -MARGEN_DE_RETIRO || xa > aspecto + MARGEN_DE_RETIRO || y < -MARGEN_DE_RETIRO || y > 1f + MARGEN_DE_RETIRO) deshacerse(dureza)
            }
            FaseDelSeguidor.SALIENDO -> {
                val hx = (x - 0.5f) * aspecto
                val hy = y - 0.5f
                if (hypot(hx, hy) > 0.02f) {
                    var diferencia = atan2(hy, hx) - angulo
                    while (diferencia > PI) diferencia -= (2 * PI).toFloat()
                    while (diferencia < -PI) diferencia += (2 * PI).toFloat()
                    val maximo = GIRO_AL_SALIR * segundos
                    angulo += diferencia.coerceIn(-maximo, maximo)
                }
                rapidezActual += (RAPIDEZ_AL_SALIR - rapidezActual) * (1f - exp(-segundos * SUAVIZADO_AL_SALIR))
                avanzarRecto(segundos, rapidezActual, aspecto)
                val xa = x * aspecto
                if (xa < -MARGEN_DE_SALIDA || xa > aspecto + MARGEN_DE_SALIDA || y < -MARGEN_DE_SALIDA || y > 1f + MARGEN_DE_SALIDA) deshacerse(durezaAlSalir)
            }
            FaseDelSeguidor.AUSENTE -> {}
        }
        if (fase != FaseDelSeguidor.AUSENTE) actualizarVisual(segundos)
    }

    fun segundosParaCruzar(jugadorX: Float, aspecto: Float, intensidad: Float, factorDeVelocidad: Float): Float {
        if (fase == FaseDelSeguidor.AUSENTE || fase == FaseDelSeguidor.SALIENDO) return Float.POSITIVE_INFINITY
        val rapidez = if (fase == FaseDelSeguidor.SIGUIENDO) rapidezPara(intensidad, factorDeVelocidad) else rapidezFija
        val dx = (jugadorX - x) * aspecto
        val vx = cos(angulo) * rapidez
        if (dx * vx <= 0f) return Float.POSITIVE_INFINITY
        val restoDelAviso = when (fase) {
            FaseDelSeguidor.SIGUIENDO -> SEGUNDOS_DE_AVISO
            FaseDelSeguidor.AVISO -> (SEGUNDOS_DE_AVISO - segundosEnLaFase).coerceAtLeast(0f)
            else -> 0f
        }
        val recorridoEnElAviso = vx * 0.5f * restoDelAviso
        if (abs(dx) <= abs(recorridoEnElAviso)) return abs(dx) / (abs(vx) * 0.5f)
        return restoDelAviso + (abs(dx) - abs(recorridoEnElAviso)) / abs(vx)
    }

    fun golpeo(jugadorX: Float, jugadorY: Float, aspecto: Float, radioDelJugador: Float): Boolean {
        if (!peligroso) return false
        return hypot(x * aspecto - jugadorX * aspecto, y - jugadorY) < RADIO + radioDelJugador
    }

    private fun smooth(t: Float): Float = t * t * (3f - 2f * t)

    private fun avanzarRecto(segundos: Float, rapidez: Float, aspecto: Float) {
        x += cos(angulo) * rapidez * segundos / aspecto
        y += sin(angulo) * rapidez * segundos
    }

    private fun actualizarVisual(segundos: Float) {
        var d = angulo - rumboVisual
        while (d > PI) d -= (2 * PI).toFloat()
        while (d < -PI) d += (2 * PI).toFloat()
        rumboVisual += d * (1f - exp(-segundos * SUAVIZADO_DE_RUMBO))
        inclinacion = (d * 0.5f).coerceIn(-INCLINACION_MAXIMA, INCLINACION_MAXIMA)
        val aceleracion = (rapidezActual - rapidezPrevia) / segundos
        rapidezPrevia = rapidezActual
        aceleracionSuave += (aceleracion - aceleracionSuave) * (1f - exp(-segundos * SUAVIZADO_DE_ACELERACION))
        estiramiento = (1f + aceleracionSuave * 0.2f).coerceIn(1f - ESTIRAMIENTO_MAXIMO, 1f + ESTIRAMIENTO_MAXIMO)
        faseDeNado += segundos * (FRECUENCIA_DE_NADO + 6f * rapidezActual)
        if (faseDeNado > VUELTA_DE_NADO) faseDeNado -= VUELTA_DE_NADO
        segundosDelRastro += segundos
        if (segundosDelRastro >= SEGUNDOS_ENTRE_PUNTOS) {
            segundosDelRastro = if (segundosDelRastro > 3f * SEGUNDOS_ENTRE_PUNTOS) 0f else segundosDelRastro - SEGUNDOS_ENTRE_PUNTOS
            empujarRastro()
        }
    }

    private var rapidezPrevia = 0f

    private fun empujarRastro() {
        cabezaDelRastro = (cabezaDelRastro + 1) % PUNTOS_DE_RASTRO
        rastroEnX[cabezaDelRastro] = x
        rastroEnY[cabezaDelRastro] = y
        if (cantidadDeRastro < PUNTOS_DE_RASTRO) cantidadDeRastro++
    }

    private fun elegirBorde(desdeAtras: Boolean): Int {
        val r = azar()
        return if (desdeAtras) {
            if (r < 0.45f) 2 else if (r < 0.65f) 0 else if (r < 0.85f) 1 else 3
        } else {
            if (r < 0.3f) 3 else if (r < 0.55f) 0 else if (r < 0.8f) 1 else 2
        }
    }

    private fun elegirEntrada(aspecto: Float, jugadorX: Float, jugadorY: Float, desdeAtras: Boolean) {
        var intentos = 0
        while (true) {
            val b = elegirBorde(desdeAtras)
            val a = -0.05f + 1.1f * azar()
            val ex: Float
            val ey: Float
            when (b) {
                0 -> { ex = a; ey = 1f + MARGEN_DE_ENTRADA }
                1 -> { ex = a; ey = -MARGEN_DE_ENTRADA }
                2 -> { ex = -MARGEN_DE_ENTRADA / aspecto; ey = a }
                else -> { ex = 1f + MARGEN_DE_ENTRADA / aspecto; ey = a }
            }
            val ddx = (jugadorX - ex) * aspecto
            val ddy = jugadorY - ey
            val d = hypot(ddx, ddy)
            val coseno = if (d > 0f) abs(ddx) / d else 0f
            if ((d >= DISTANCIA_MINIMA_AL_APARECER && coseno >= COSENO_MINIMO_AL_APARECER) || intentos >= 8) {
                if (intentos >= 8 && !(d >= DISTANCIA_MINIMA_AL_APARECER && coseno >= COSENO_MINIMO_AL_APARECER)) {
                    borde = 3
                    entradaX = 1f + MARGEN_DE_ENTRADA / aspecto
                    entradaY = 0.5f
                } else {
                    borde = b
                    entradaX = ex
                    entradaY = ey
                }
                break
            }
            intentos++
        }
        entradaLista = true
    }

    private fun aparecer(aspecto: Float, jugadorX: Float, jugadorY: Float, desdeAtras: Boolean) {
        if (!entradaLista) elegirEntrada(aspecto, jugadorX, jugadorY, desdeAtras)
        if (hypot((entradaX - jugadorX) * aspecto, entradaY - jugadorY) < DISTANCIA_MINIMA_AL_APARECER) elegirEntrada(aspecto, jugadorX, jugadorY, desdeAtras)
        x = entradaX
        y = entradaY
        entradaLista = false
        llamado = false
        val apuntado = atan2(jugadorY - y, (jugadorX - x) * aspecto)
        var desvio = (azar() * 2f - 1f) * DESVIO_AL_APARECER
        val nx = if (borde == 2) 1f else if (borde == 3) -1f else 0f
        val ny = if (borde == 0) -1f else if (borde == 1) 1f else 0f
        if (cos(apuntado + desvio) * nx + sin(apuntado + desvio) * ny < 0.25f) desvio = 0f
        angulo = apuntado + desvio
        rumboVisual = angulo
        inclinacion = 0f
        modelo = (azar() * MODELOS).toInt().coerceAtMost(MODELOS - 1)
        travieso = azar() < PROBABILIDAD_DE_TRAVESURA
        segundosParaParar = 0.5f + 0.7f * azar()
        segundosQuieto = 0f
        yaParo = false
        variacion = 0.94f + 0.12f * azar()
        faseDeNado = azar() * 2f * PI.toFloat()
        rapidezActual = 0f
        rapidezPrevia = 0f
        aceleracionSuave = 0f
        estiramiento = 1f
        segundosDelRastro = 0f
        cantidadDeRastro = 0
        cabezaDelRastro = 0
        rastroEnX[0] = x
        rastroEnY[0] = y
        cantidadDeRastro = 1
        fase = FaseDelSeguidor.SIGUIENDO
        segundosEnLaFase = 0f
    }

    private fun azar(): Float {
        semilla = semilla xor (semilla shl 13)
        semilla = semilla xor (semilla ushr 17)
        semilla = semilla xor (semilla shl 5)
        return (semilla ushr 8) / 16777216f
    }

    fun dentroDePantalla() = x in 0f..1f && y in 0f..1f

    fun debeVerseDeLejos() = abs(x - 0.5f) > 0.3f

    companion object {
        const val MODELOS = 3
        const val RADIO = 0.035f
        const val MARGEN_DE_SALIDA = 0.25f
        const val PROBABILIDAD_DE_TRAVESURA = 0.3f
        const val SEGUNDOS_QUIETO = 0.7f
        const val GIRO_MAXIMO = 1.5f
        const val SEGUNDOS_PARA_FIJAR = 1.7f
        const val DISTANCIA_PARA_FIJAR = 0.55f
        const val DISTANCIA_MINIMA_PARA_FIJAR = 0.3f
        const val SEGUNDOS_DE_AVISO = 0.4f
        const val DISTANCIA_MINIMA_AL_APARECER = 0.45f
        const val COSENO_MINIMO_AL_APARECER = 0.45f
        const val COSENO_MINIMO_PARA_FIJAR = 0.3f
        const val SEGUNDOS_PARA_RENDIRSE = 3.5f
        const val GIRO_AL_SALIR = 1.2f
        const val RAPIDEZ_AL_SALIR = 1.3f
        const val SUAVIZADO_AL_SALIR = 3f
        const val LIMITE_VISIBLE_MIN = -0.05f
        const val LIMITE_VISIBLE_MAX_X = 1.05f
        const val LIMITE_VISIBLE_MAX_Y = 1.05f
        const val RAPIDEZ_SUAVE = 0.42f
        const val RAPIDEZ_DURA = 0.8f
        const val RAPIDEZ_MINIMA = 0.3f
        const val RAPIDEZ_MAXIMA = 1.25f
        const val ESPERA_SUAVE = 1.4f
        const val ESPERA_DURA = 0.6f
        const val MARGEN_DE_ENTRADA = 0.12f
        const val AVISO_DE_ENTRADA = 0.45f
        const val DESVIO_AL_APARECER = 0.7f
        const val SEGUNDOS_DE_ARRANQUE = 0.6f
        const val SUAVIZADO_DE_RAPIDEZ = 7f
        const val SUAVIZADO_DE_RUMBO = 9f
        const val SUAVIZADO_DE_ACELERACION = 6f
        const val INCLINACION_MAXIMA = 0.25f
        const val ESTIRAMIENTO_MAXIMO = 0.15f
        const val FRECUENCIA_DE_NADO = 5f
        const val PUNTOS_DE_RASTRO = 6
        const val VUELTA_DE_NADO = 628.31854f
        const val SEGUNDOS_ENTRE_PUNTOS = 0.04f
        const val MARGEN_DE_RETIRO = RADIO + PUNTOS_DE_RASTRO * SEGUNDOS_ENTRE_PUNTOS * RAPIDEZ_MAXIMA + 0.1f
    }
}

class Seguidores(semilla: Int = 0x7A3C5E91) {
    val lista: Array<Seguidor> = Array(MAXIMO) { Seguidor(semilla xor ((it + 1) * 0x2545F491), it == 0) }
    val primero: Seguidor
        get() = lista[0]

    private var semillaPropia = if (semilla == 0) 1 else semilla
    private var refractario = 0f
    var factorDeRefractario = 1f

    fun reiniciar(esperaInicial: Float) {
        for (s in lista) s.reiniciar(esperaInicial)
        refractario = 0f
    }

    fun avanzarTiempo(segundos: Float) {
        if (refractario > 0f) refractario = max(0f, refractario - segundos)
    }

    fun deshacerTodos(intensidad: Float) {
        for (s in lista) if (s.fase != FaseDelSeguidor.AUSENTE) s.deshacerse(intensidad) else s.cancelarLlamada()
    }

    fun despedirTodos(intensidad: Float) {
        for (s in lista) if (s.fase != FaseDelSeguidor.AUSENTE) s.pedirSalida(intensidad) else s.cancelarLlamada()
    }

    fun cancelarPendientes() {
        for (s in lista) s.cancelarLlamada()
    }

    fun todosAusentes(): Boolean {
        for (s in lista) if (s.fase != FaseDelSeguidor.AUSENTE) return false
        return true
    }

    fun vivos(): Int {
        var n = 0
        for (s in lista) if (s.fase != FaseDelSeguidor.AUSENTE) n++
        return n
    }

    fun cuantosPorPico(fuerza: Float): Int = if (fuerza < UMBRAL_DE_DOS) 1 else if (fuerza < UMBRAL_DE_TRES) 2 else 3

    fun llamarPorPico(fuerza: Float): Int {
        if (refractario > 0f) return 0
        val f = fuerza.coerceIn(0f, 1f)
        var quedan = cuantosPorPico(f)
        var llamados = 0
        for (s in lista) {
            if (quedan <= 0) break
            if (!s.disponible) continue
            val retraso = JITTER_MAXIMO_S * azar()
            val individual = (f * (0.9f + 0.2f * azar())).coerceIn(0f, 1f)
            s.llamar(individual, retraso)
            quedan--
            llamados++
        }
        if (llamados > 0) refractario = REFRACTARIO_S * factorDeRefractario
        return llamados
    }

    private fun azar(): Float {
        semillaPropia = semillaPropia xor (semillaPropia shl 13)
        semillaPropia = semillaPropia xor (semillaPropia ushr 17)
        semillaPropia = semillaPropia xor (semillaPropia shl 5)
        return (semillaPropia ushr 8) / 16777216f
    }

    companion object {
        const val MAXIMO = 4
        const val UMBRAL_DE_DOS = 0.5f
        const val UMBRAL_DE_TRES = 0.8f
        const val JITTER_MAXIMO_S = 0.25f
        const val REFRACTARIO_S = 0.9f
    }
}
