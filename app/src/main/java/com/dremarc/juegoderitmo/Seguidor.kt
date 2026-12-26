package com.dremarc.juegoderitmo

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sin

enum class FaseDelSeguidor { AUSENTE, SIGUIENDO, AVISO, FIJO }

class Seguidor {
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

    val peligroso: Boolean
        get() = (fase == FaseDelSeguidor.AVISO || fase == FaseDelSeguidor.FIJO) && y <= 1.0f && x >= -0.02f && x <= 1.02f

    private var espera = 0.6f
    private var rapidezFija = 0f
    private var travieso = false
    private var segundosParaParar = 0f
    private var segundosQuieto = 0f
    private var yaParo = false

    val quieto: Boolean
        get() = segundosQuieto > 0f
    private var semilla = 0x5EED1234

    fun llamar() {
        if (fase == FaseDelSeguidor.AUSENTE) espera = 0f
    }

    fun reiniciar(esperaInicial: Float = 0.6f) {
        fase = FaseDelSeguidor.AUSENTE
        segundosQuieto = 0f
        espera = esperaInicial
        segundosEnLaFase = 0f
    }

    fun deshacerse(intensidad: Float) {
        segundosQuieto = 0f
        fase = FaseDelSeguidor.AUSENTE
        espera = ESPERA_SUAVE + (ESPERA_DURA - ESPERA_SUAVE) * intensidad
        segundosEnLaFase = 0f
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
            if (espera <= 0f) aparecer(aspecto, jugadorX, jugadorY, desdeAtras)
            return
        }
        segundosEnLaFase += segundos
        val dureza = intensidad.coerceIn(0f, 1f)
        val rapidez = (RAPIDEZ_SUAVE + (RAPIDEZ_DURA - RAPIDEZ_SUAVE) * dureza) * factorDeVelocidad.coerceIn(0.5f, 1.5f)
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
                if (segundosQuieto > 0f) {
                    segundosQuieto = max(0f, segundosQuieto - segundos)
                } else {
                    avanzarRecto(segundos, rapidez * freno, aspecto)
                }
                val listo = segundosEnLaFase >= SEGUNDOS_PARA_FIJAR || distancia <= DISTANCIA_PARA_FIJAR
                if (puedeFijar && segundosQuieto <= 0f && y <= 1f && listo && distancia >= DISTANCIA_MINIMA_PARA_FIJAR && abs(cos(angulo)) >= cosenoMinimoParaFijar) {
                    fase = FaseDelSeguidor.AVISO
                    segundosEnLaFase = 0f
                    rapidezFija = rapidez
                } else if (segundosEnLaFase >= SEGUNDOS_PARA_RENDIRSE) {
                    deshacerse(dureza)
                }
            }
            FaseDelSeguidor.AVISO -> {
                avanzarRecto(segundos, rapidezFija * 0.5f, aspecto)
                if (segundosEnLaFase >= SEGUNDOS_DE_AVISO) {
                    fase = FaseDelSeguidor.FIJO
                    segundosEnLaFase = 0f
                }
            }
            FaseDelSeguidor.FIJO -> {
                avanzarRecto(segundos, rapidezFija, aspecto)
                val xa = x * aspecto
                if (xa < -0.3f || xa > aspecto + 0.3f || y < -0.3f || y > 1.4f) deshacerse(dureza)
            }
            FaseDelSeguidor.AUSENTE -> {}
        }
    }

    fun segundosParaCruzar(jugadorX: Float, aspecto: Float, intensidad: Float, factorDeVelocidad: Float): Float {
        if (fase == FaseDelSeguidor.AUSENTE) return Float.POSITIVE_INFINITY
        val dureza = intensidad.coerceIn(0f, 1f)
        val rapidez = if (fase == FaseDelSeguidor.SIGUIENDO) {
            (RAPIDEZ_SUAVE + (RAPIDEZ_DURA - RAPIDEZ_SUAVE) * dureza) * factorDeVelocidad.coerceIn(0.5f, 1.5f)
        } else {
            rapidezFija
        }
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

    private fun avanzarRecto(segundos: Float, rapidez: Float, aspecto: Float) {
        x += cos(angulo) * rapidez * segundos / aspecto
        y += sin(angulo) * rapidez * segundos
    }

    private fun aparecer(aspecto: Float, jugadorX: Float, jugadorY: Float, desdeAtras: Boolean) {
        var atras = desdeAtras
        var intentos = 0
        while (true) {
            x = if (atras) 0.03f + 0.07f * azar() else 0.88f + 0.10f * azar()
            y = 1.12f
            if (hypot((x - jugadorX) * aspecto, y - jugadorY) >= DISTANCIA_MINIMA_AL_APARECER || intentos > 0) break
            atras = !atras
            intentos++
        }
        angulo = (-PI / 2).toFloat()
        modelo = (azar() * MODELOS).toInt().coerceAtMost(MODELOS - 1)
        travieso = azar() < PROBABILIDAD_DE_TRAVESURA
        segundosParaParar = 0.5f + 0.7f * azar()
        segundosQuieto = 0f
        yaParo = false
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
        const val PROBABILIDAD_DE_TRAVESURA = 0.3f
        const val SEGUNDOS_QUIETO = 0.7f
        const val GIRO_MAXIMO = 1.5f
        const val SEGUNDOS_PARA_FIJAR = 1.7f
        const val DISTANCIA_PARA_FIJAR = 0.55f
        const val DISTANCIA_MINIMA_PARA_FIJAR = 0.3f
        const val SEGUNDOS_DE_AVISO = 0.4f
        const val DISTANCIA_MINIMA_AL_APARECER = 0.45f
        const val COSENO_MINIMO_PARA_FIJAR = 0.3f
        const val SEGUNDOS_PARA_RENDIRSE = 3.5f
        const val RAPIDEZ_SUAVE = 0.42f
        const val RAPIDEZ_DURA = 0.8f
        const val ESPERA_SUAVE = 1.4f
        const val ESPERA_DURA = 0.6f
    }
}
