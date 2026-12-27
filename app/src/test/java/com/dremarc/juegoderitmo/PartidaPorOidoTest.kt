package com.dremarc.juegoderitmo

import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private class AlmacenDePrueba : AlmacenDeBytes {
    var datos: ByteArray? = null
    override fun leer(): ByteArray? = datos
    override fun escribir(datos: ByteArray): Boolean {
        this.datos = datos.copyOf()
        return true
    }
}

private class ResultadoDeOido(
    val cuadros: Int,
    val dosTeclasPendientes: Int,
    val paresCercanos: Int,
    val separacionMinimaMs: Double,
    val toques: Int,
    val aciertos: Int,
    val fallosAhora: Int,
    val vidasPerdidas: Int,
    val grietas: Int,
    val tocadasSinNota: Int,
)

class PartidaPorOidoTest {
    private val dt = 1f / 60f
    private var ultimaPartida: Partida? = null

    private fun correr(
        conMemoria: Boolean,
        almacen: AlmacenDePrueba,
        retraso: Double,
        cambioDeLiderS: Double,
        patron: Int,
        jugador: Boolean,
        segundos: Int,
        retrasoDelToqueMs: Double = -8.0,
        grabar: Boolean = false,
        soloLider: Boolean = false,
    ): ResultadoDeOido {
        val espectro = FloatArray(DetectorDeGolpes.PUNTOS_DE_ESPECTRO) { 0.5f }
        val mundo = MundoLateral()
        val p = Partida(mundo).also {
            it.conPortal = false
            it.retrasoMs = retraso
            it.modo.empezarEn(Escena.PRIMERA_PERSONA)
        }
        val m = MemoriaDeLaCancion({ MemoriaDeCanciones(almacen) }, { it.run() })
        p.guardadas = m
        val g = BooleanArray(3)
        var pos = 0.0
        var cuadros = 0
        var dos = 0
        var cercanos = 0
        var separacion = 1e9
        val vistos = HashSet<String>()
        var toques = 0
        var ultimoToque = -1e9
        var sinNota = 0
        val verticesAlInicio = Partida.VERTICES_INICIALES
        var mediaDeVidas = verticesAlInicio
        var medidos = 0
        repeat(segundos * 60) {
            pos += 1000.0 * dt
            g.fill(false)
            val lider = if (((pos / 1000 / cambioDeLiderS).toInt()) % 2 == 0) 0 else 2
            val mitad = (pos / 250.0).toInt()
            val enPulso = mitad % 2 == 0
            if (mitad != ultimaMitad(pos - 1000.0 * dt)) {
                when (patron) {
                    0 -> if (enPulso) g[lider] = true
                    1 -> if (enPulso) g[0] = true else g[2] = true
                    3 -> {
                        if (enPulso) g[lider] = true
                        if (mitad % 4 == 1) g[2 - lider] = true
                    }
                    2 -> if (enPulso) {
                        g[0] = true
                        g[2] = true
                    } else g[2] = true
                }
            }
            espectro[0] = if (lider == 0) 0.9f else 0.05f
            espectro[espectro.size - 1] = if (lider == 2) 0.9f else 0.05f
            val alguno = g[0] || g[2]
            mundo.avanzar(dt, true, 40f, espectro[0], espectro[espectro.size - 1], espectro, alguno, 0.7f)
            p.posicionDeLaCancionMs = if (conMemoria) pos.toLong() else -1L
            p.avanzar(dt, true, if (alguno) 1f else 0f, alguno, espectro, 0f, g[0], g)
            if (conMemoria) m.avanzar(FichaDeMusica("c", "a", "x", 120000, pos.toLong(), true), pos.toLong(), true, true, 0f, g, true, p.tiempoMs)
            if (p.fase != FaseDePartida.JUGANDO || !p.modo.enPrimeraPersona) return@repeat
            cuadros++
            val nn = p.notas
            val pendientes = (0 until nn.cantidad).filter { nn.estado(it) == JuegoDeNotas.PENDIENTE }
            if (pendientes.map { nn.carril(it) }.toSet().size > 1) dos++
            for (a in pendientes) for (b in pendientes) {
                if (a >= b || nn.carril(a) == nn.carril(b)) continue
                val d = abs(nn.tiempo(a) - nn.tiempo(b))
                if (d < 250 && vistos.add("${nn.carril(a)} ${(nn.tiempo(a) / 40).toInt()} ${nn.carril(b)}")) cercanos++
                if (d < separacion) separacion = d
            }
            if (jugador) {
                for (a in pendientes) {
                    if (soloLider && nn.carril(a) != (if (p.bandaLider == 1) -1 else p.bandaLider)) continue
                    if (p.tiempoMs >= nn.tiempo(a) + retrasoDelToqueMs && p.tiempoMs >= ultimoToque + 60) {
                        val r = p.tocarNota(nn.carril(a))
                        ultimoToque = p.tiempoMs
                        toques++
                        if (r == Acierto.NADA) sinNota++
                        break
                    }
                }
            }
            mediaDeVidas = p.vertices
            medidos++
        }
        if (grabar) m.alPausar()
        ultimaPartida = p
        return ResultadoDeOido(cuadros, dos, cercanos, separacion, toques, p.notas.aciertos, 0, Partida.VERTICES_INICIALES - mediaDeVidas, p.grietas, sinNota)
    }

    private fun ultimaMitad(t: Double): Int = (t / 250.0).toInt()

    @Test
    fun dosTeclasDeOidoNuncaQuedanPendientesAMenosDe250Ms() {
        for (patron in 1..2) {
            val r = correr(false, AlmacenDePrueba(), 0.0, 2.0, patron, true, 50)
            assertTrue("cuadros ${r.cuadros}", r.cuadros > 600)
            assertEquals("patron $patron pares cercanos", 0, r.paresCercanos)
            assertTrue("patron $patron separacion ${r.separacionMinimaMs}", r.separacionMinimaMs >= 250.0)
        }
    }

    @Test
    fun lasNotasGuardadasDeLaTeclaAnteriorSeConfirmanAunqueSeToquenTarde() {
        val almacen = AlmacenDePrueba()
        correr(true, almacen, 0.0, 2.0, 1, false, 70, grabar = true)
        val r = correr(true, almacen, 0.0, 2.0, 1, true, 50, retrasoDelToqueMs = 150.0)
        assertTrue("toques ${r.toques}", r.toques >= 70)
        assertEquals(0, ultimaPartida!!.notas.fallos)
        val almacen2 = AlmacenDePrueba()
        correr(true, almacen2, 250.0, 2.0, 1, false, 70, grabar = true)
        val r2 = correr(true, almacen2, 250.0, 2.0, 1, true, 50, retrasoDelToqueMs = 150.0)
        assertTrue("toques ${r2.toques}", r2.toques >= 80)
        assertEquals(0, ultimaPartida!!.notas.fallos)
    }

    @Test
    fun tocarSoloLaTeclaLiderConNotasGuardadasNoCuestaVidasPorLaTeclaAnterior() {
        for (patron in intArrayOf(0, 3)) for (tarde in doubleArrayOf(-8.0, 150.0)) for (retraso in doubleArrayOf(0.0, 250.0)) {
            val almacen = AlmacenDePrueba()
            correr(true, almacen, retraso, 2.0, patron, false, 70, grabar = true)
            val r = correr(true, almacen, retraso, 2.0, patron, true, 50, tarde, soloLider = true)
            assertTrue("patron $patron tarde $tarde retraso $retraso vidasPerdidas ${r.vidasPerdidas}", r.vidasPerdidas <= 0)
            assertTrue("cuadros ${r.cuadros}", r.cuadros > 2500)
        }
    }

    @Test
    fun alReiniciarSeBorranLasCaidasRetiradas() {
        val almacen = AlmacenDePrueba()
        correr(true, almacen, 0.0, 2.0, 1, false, 70, grabar = true)
        correr(true, almacen, 0.0, 2.0, 1, false, 30)
        val p = ultimaPartida!!
        assertTrue("retiradas ${p.caidasRetiradas}", p.caidasRetiradas > 0)
        p.reiniciar()
        assertEquals(0, p.caidasRetiradas)
    }

    @Test
    fun unGolpeDeGravesSinGolpeGlobalLlegaAlCalibrador() {
        val p = Partida(MundoLateral())
        for (i in 0 until 120) p.avanzarCalibracion(dt, true, false, 0f, i % 30 == 0)
        p.retrasoMs = 100.0
        assertTrue(p.iniciarCalibracion())
        var cuadro = 0
        var toques = 0
        val pendientes = ArrayList<Int>()
        while (toques < 16 && cuadro < 60 * 40) {
            cuadro++
            val grave = cuadro % 30 == 0
            if (grave) pendientes.add(cuadro + 12)
            if (pendientes.isNotEmpty() && pendientes[0] == cuadro) {
                pendientes.removeAt(0)
                p.tocarCalibracion()
                toques++
            }
            p.avanzarCalibracion(dt, true, false, 0f, grave)
        }
        assertEquals("${p.motivoDeCalibracion}", CalibradorDeSincronia.Estado.DONE, p.estadoDeCalibracion)
        assertEquals(11.5 * 1000.0 / 60.0, p.resultadoDeCalibracionMs.toDouble(), 15.0)
    }
}
