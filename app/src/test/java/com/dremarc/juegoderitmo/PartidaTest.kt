package com.dremarc.juegoderitmo

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private const val CUADRO = 1f / 60f
private val PLANO = FloatArray(DetectorDeGolpes.PUNTOS_DE_ESPECTRO) { 0.5f }
private val LLENO = FloatArray(DetectorDeGolpes.PUNTOS_DE_ESPECTRO) { 1f }
private val RALO = FloatArray(DetectorDeGolpes.PUNTOS_DE_ESPECTRO) { if (it == 3) 1f else 0.05f }

private class Banco(val bpm: Int = 120, conRitmo: Boolean = true, val espectro: FloatArray = PLANO, val gravesCada: Int = 1, val bandasDeLosGolpes: IntArray = intArrayOf(0, 2), val todasLasBandas: Boolean = false, val generador: ((Double) -> BooleanArray)? = null) {
    val mundo = MundoLateral()
    val partida = Partida(mundo).also {
        it.conPortal = false
        it.orbes.habilitados = false
    }
    val periodo = 60000.0 / bpm
    private val ritmo = conRitmo
    private var proximoPulso = 0.0
    private var pulsos = 0
    private val golpesDeBanda = BooleanArray(3)
    var cuadros = 0
    val llegadasPorOnda = HashMap<Int, Double>()
    val obstaculosPorOnda = HashMap<Int, MutableList<Pair<Float, Float>>>()
    val creacionPorOnda = HashMap<Int, Double>()

    fun cuadro(activo: Boolean = true, golpeExtra: Boolean = false) {
        var subida = 0f
        var golpe = golpeExtra
        if (activo && ritmo && partida.tiempoMs >= proximoPulso) {
            subida = 1f
            golpe = true
            proximoPulso += periodo
            pulsos++
            golpesDeBanda[bandasDeLosGolpes[pulsos % bandasDeLosGolpes.size]] = true
            if (todasLasBandas) for (k in golpesDeBanda.indices) golpesDeBanda[k] = true
        }
        if (generador != null) {
            val propios = generador.invoke(partida.tiempoMs)
            for (k in 0 until 3) if (propios[k]) golpesDeBanda[k] = true
            if (propios.any { it }) golpe = true
        }
        cuadros++
        mundo.avanzar(CUADRO, activo, 40f, espectro[0], espectro[espectro.size - 1] - 0.04f, espectro, golpe, 0.7f)
        partida.avanzar(CUADRO, activo, subida, golpe, espectro, 0f, golpe && pulsos % gravesCada == 0 && espectro[0] >= 0.5f, golpesDeBanda)
        for (k in golpesDeBanda.indices) golpesDeBanda[k] = false
        val p = partida
        for (i in 0 until p.cantidadDeObstaculos) {
            val onda = p.ondaDelObstaculo(i)
            if (onda !in creacionPorOnda) creacionPorOnda[onda] = p.tiempoMs
            if (p.resueltoElObstaculo(i)) llegadasPorOnda.putIfAbsent(onda, p.llegadaDelObstaculo(i))
        }
        for (i in 0 until p.cantidadDeObstaculos) {
            val onda = p.ondaDelObstaculo(i)
            val lista = obstaculosPorOnda.getOrPut(onda) { ArrayList() }
            val par = p.yDelObstaculo(i) to p.radioDelObstaculo(i)
            if (par !in lista) lista.add(par)
        }
    }

    fun correr(segundos: Float, alCuadro: (Banco) -> Unit = {}) {
        repeat((segundos * 60).toInt()) {
            cuadro()
            alCuadro(this)
        }
    }

    val llegadas: List<Double> get() = llegadasPorOnda.entries.sortedBy { it.key }.map { it.value }
}

private fun pedirCambio(m: ModoDeVista) {
    m.pedirCambio()
}

private fun libreDelSeguidor(p: Partida, y: Float): Boolean {
    for (s in p.seguidores.lista) if (!libreDe(p, s, y)) return false
    return true
}

private fun libreDe(p: Partida, s: Seguidor, y: Float): Boolean {
    if (s.fase == FaseDelSeguidor.AUSENTE) return true
    if (kotlin.math.hypot((s.x - MundoLateral.X_JUGADOR) * p.aspecto, s.y - y) < 0.22f) return false
    if (s.fase != FaseDelSeguidor.AVISO && s.fase != FaseDelSeguidor.FIJO) return true
    val c = kotlin.math.cos(s.angulo)
    val sn = kotlin.math.sin(s.angulo)
    val dx = MundoLateral.X_JUGADOR * p.aspecto - s.x * p.aspecto
    if (dx * c <= 0f) return true
    if (s.segundosParaCruzar(MundoLateral.X_JUGADOR, p.aspecto, p.nivelGraves, p.velocidadCancion.factor) > 0.6f) return true
    val distancia = abs(dx * sn - (y - s.y) * c)
    return distancia >= Seguidor.RADIO + Partida.R_JUGADOR + 0.04f
}

private fun centroDelPasillo(p: Partida, onda: Int): Float {
    var mejorCentro = 0.5f
    var mejorAncho = -1f
    var desde = 0.04f
    val bloqueos = ArrayList<Pair<Float, Float>>()
    for (i in 0 until p.cantidadDeObstaculos) {
        if (p.ondaDelObstaculo(i) != onda) continue
        val m = p.radioDelObstaculo(i) + Partida.R_JUGADOR
        bloqueos.add((p.yDelObstaculo(i) - m) to (p.yDelObstaculo(i) + m))
    }
    bloqueos.sortBy { it.first }
    for ((a, c) in bloqueos) {
        if (a - desde > mejorAncho) {
            mejorAncho = a - desde
            mejorCentro = (a + desde) / 2f
        }
        desde = maxOf(desde, c)
    }
    if (0.96f - desde > mejorAncho) mejorCentro = (0.96f + desde) / 2f
    return mejorCentro
}

private fun objetivoDelBot(p: Partida, actual: Float, velocidad: Float = 0.9f): Float {
    val bins = 43
    val pasos = 36
    val dt = 0.05f
    val maxSalto = maxOf(1, (velocidad * dt / 0.02f).toInt())
    val bloqueado = Array(pasos + 1) { BooleanArray(bins) }
    val sxs = FloatArray(Seguidores.MAXIMO)
    val sys = FloatArray(Seguidores.MAXIMO)
    for (k in 0..pasos) {
        val tk = k * dt
        for ((n, s) in p.seguidores.lista.withIndex()) {
            if (s.fase == FaseDelSeguidor.AUSENTE) {
                sxs[n] = Float.NaN
                continue
            }
            val rapidez = if (s.fase == FaseDelSeguidor.SIGUIENDO) s.rapidezPara(p.nivelGraves, p.velocidadCancion.factor) else s.rapidezFijada
            val avance = if (s.fase == FaseDelSeguidor.AVISO) 0.5f * rapidez * minOf(tk, 0.4f - s.segundosEnLaFase).coerceAtLeast(0f) + rapidez * (tk - minOf(tk, 0.4f - s.segundosEnLaFase).coerceAtLeast(0f)) else rapidez * tk
            sxs[n] = s.x + kotlin.math.cos(s.angulo) * avance / p.aspecto
            sys[n] = s.y + kotlin.math.sin(s.angulo) * avance
        }
        for (j in 0 until bins) {
            val y = 0.08f + 0.02f * j
            var malo = false
            for (n in 0 until Seguidores.MAXIMO) {
                if (!sxs[n].isNaN() && kotlin.math.hypot((sxs[n] - MundoLateral.X_JUGADOR) * p.aspecto, sys[n] - y) < Seguidor.RADIO + Partida.R_JUGADOR + 0.035f) malo = true
            }
            if (!malo) {
                for (i in 0 until p.cantidadDeObstaculos) {
                    if (p.resueltoElObstaculo(i)) continue
                    val restante = p.segundosParaLlegar(i) - tk
                    if (restante > 0.05f || restante < -0.05f) continue
                    if (abs(p.yDelObstaculo(i) - y) < p.radioDelObstaculo(i) + Partida.R_JUGADOR + 0.03f) { malo = true; break }
                }
            }
            bloqueado[k][j] = malo
        }
    }
    val alcanzable = Array(pasos + 1) { BooleanArray(bins) }
    val padre = Array(pasos + 1) { IntArray(bins) { -1 } }
    val inicio = ((actual - 0.08f) / 0.02f).toInt().coerceIn(0, bins - 1)
    alcanzable[0][inicio] = true
    for (k in 1..pasos) {
        for (j in 0 until bins) {
            if (bloqueado[k][j]) continue
            for (d in -maxSalto..maxSalto) {
                val i = j + d
                if (i in 0 until bins && alcanzable[k - 1][i]) {
                    if (padre[k][j] < 0 || abs(d) < abs(padre[k][j] - j)) padre[k][j] = i
                    alcanzable[k][j] = true
                }
            }
        }
    }
    var ultimo = pasos
    while (ultimo > 0 && alcanzable[ultimo].none { it }) ultimo--
    if (ultimo == 0) return actual
    var mejor = -1
    var mejorMargen = -1
    for (j in 0 until bins) {
        if (!alcanzable[ultimo][j]) continue
        var margen = 0
        while (j - margen - 1 >= 0 && !bloqueado[ultimo][j - margen - 1]) margen++
        var der = 0
        while (j + der + 1 < bins && !bloqueado[ultimo][j + der + 1]) der++
        val m = minOf(margen, der)
        if (m > mejorMargen) {
            mejorMargen = m
            mejor = j
        }
    }
    var j = mejor
    var k = ultimo
    while (k > 1) {
        j = padre[k][j]
        k--
    }
    return 0.08f + 0.02f * j
}

private fun esquivador(b: Banco) {
    val p = b.partida
    if (p.modo.enOla && !p.modo.transitando) {
        seguirElPasillo(b)
        return
    }
    p.mover(objetivoDelBot(p, p.jugadorY, 1.2f))
}

private fun seguirElCentro(b: Banco) {
    val p = b.partida
    val xMira = MundoLateral.X_JUGADOR + 0.03f
    val objetivo = (b.mundo.perfil.sueloEn(xMira) + b.mundo.perfil.techoEn(xMira)) / 2f
    p.sostenido = (p.ola.y < objetivo) != (p.ola.invertida != p.caja.invertida)
}

private fun seguirElPasillo(b: Banco) {
    val p = b.partida
    val xMira = MundoLateral.X_JUGADOR + 0.03f
    val delCentro = (b.mundo.perfil.sueloEn(xMira) + b.mundo.perfil.techoEn(xMira)) / 2f
    val delHueco = p.balas.objetivoY(MundoLateral.X_JUGADOR)
    val bajo = max(b.mundo.perfil.sueloEn(MundoLateral.X_JUGADOR), b.mundo.perfil.sueloEn(xMira + 0.03f)) + Ola.RADIO_GRANDE + 0.015f
    val alto = min(b.mundo.perfil.techoEn(MundoLateral.X_JUGADOR), b.mundo.perfil.techoEn(xMira + 0.03f)) - Ola.RADIO_GRANDE - 0.015f
    val objetivo = if (delHueco.isNaN()) delCentro else if (alto > bajo) delHueco.coerceIn(bajo, alto) else delCentro
    val proyectada = p.ola.y + p.ola.velocidadVertical * 0.12f
    p.sostenido = (proyectada < objetivo) != (p.ola.invertida != p.caja.invertida)
}

class PartidaTest {

    @Test fun `empieza en calma y sin obstaculos mientras busca el ritmo`() {
        val b = Banco()
        b.correr(3f)
        assertEquals(FaseDePartida.CALMA, b.partida.fase)
        assertEquals(0, b.partida.cantidadDeObstaculos)
        assertEquals(Partida.VERTICES_INICIALES, b.partida.vertices)
    }

    @Test fun `con ritmo claro sale de la calma y crea ondas de obstaculos`() {
        val b = Banco()
        b.correr(15f, ::esquivador)
        assertEquals(FaseDePartida.JUGANDO, b.partida.fase)
        assertTrue(b.llegadas.isNotEmpty())
    }

    @Test fun `el jugador se mueve libre y suave por la altura`() {
        val b = Banco()
        b.partida.mover(0.9f)
        val camino = ArrayList<Float>()
        repeat(30) {
            b.cuadro()
            camino.add(b.partida.jugadorY)
        }
        for (i in 1 until camino.size) assertTrue(camino[i] >= camino[i - 1])
        assertTrue(camino.first() > 0.5f && camino.first() < 0.9f)
        assertEquals(0.9f, camino.last(), 0.02f)
        b.partida.mover(0.3f)
        repeat(60) { b.cuadro() }
        assertEquals(0.3f, b.partida.jugadorY, 0.01f)
    }

    @Test fun `no se sale del area de juego`() {
        val b = Banco()
        b.partida.mover(5f)
        repeat(120) { b.cuadro() }
        assertEquals(1f - Partida.MARGEN_Y, b.partida.jugadorY, 0.01f)
        b.partida.mover(-5f)
        repeat(120) { b.cuadro() }
        assertEquals(Partida.MARGEN_Y, b.partida.jugadorY, 0.01f)
    }

    @Test fun `cada onda llega encima de un golpe del ritmo`() {
        val b = Banco(bpm = 120)
        b.correr(40f, ::esquivador)
        assertTrue(b.llegadas.size >= 8)
        for (l in b.llegadas) {
            val resto = ((l - 5.0) % b.periodo + b.periodo) % b.periodo
            val distancia = minOf(resto, b.periodo - resto)
            assertTrue("la onda en $l cae a $distancia ms del golpe", distancia < 45.0)
        }
    }

    @Test fun `nunca dos ondas en el mismo tiempo ni a menos de 300 ms`() {
        for (bpm in listOf(90, 120, 174)) {
            val b = Banco(bpm = bpm)
            b.correr(60f, ::esquivador)
            val ll = b.llegadas.sorted()
            assertTrue("bpm=$bpm ondas ${ll.size}", ll.size >= 6)
            for (i in 1 until ll.size) {
                assertTrue("bpm=$bpm dif ${ll[i] - ll[i - 1]}", ll[i] - ll[i - 1] >= 300.0)
                assertTrue("bpm=$bpm dif ${ll[i] - ll[i - 1]}", ll[i] - ll[i - 1] >= b.periodo * 0.95)
            }
        }
    }

    @Test fun `una onda a un tiempo de llegar ya no se mueve`() {
        val b = Banco(bpm = 90)
        val fijas = HashMap<Int, Double>()
        var movidas = 0
        var vigiladas = 0
        b.correr(60f) { banco ->
            val p = banco.partida
            for (i in 0 until p.cantidadDeObstaculos) {
                if (p.resueltoElObstaculo(i)) continue
                if (p.llegadaDelObstaculo(i) - p.tiempoMs <= banco.periodo) {
                    val antes = fijas.putIfAbsent(p.idDelObstaculo(i), p.llegadaDelObstaculo(i))
                    if (antes == null) vigiladas++
                    if (antes != null && abs(antes - p.llegadaDelObstaculo(i)) > 0.001) movidas++
                }
            }
            esquivador(banco)
        }
        assertTrue("vigiladas $vigiladas", vigiladas >= 8)
        assertEquals(0, movidas)
    }

    @Test fun `en cada onda queda un pasillo libre y se llega a el desde la onda anterior`() {
        val b = Banco(bpm = 120)
        b.correr(90f, ::esquivador)
        val ondas = b.obstaculosPorOnda.keys.sorted()
        assertTrue(ondas.size >= 10)
        var libresAnteriores: List<Float>? = null
        var llegadaAnterior = 0.0
        for (onda in ondas) {
            val obstaculos = b.obstaculosPorOnda.getValue(onda)
            val libres = ArrayList<Float>()
            var y = 0.08f
            while (y <= 0.92f) {
                if (obstaculos.none { abs(it.first - y) < it.second + Partida.R_JUGADOR + 0.03f }) libres.add(y)
                y += 0.01f
            }
            assertTrue("la onda $onda no deja pasillo", libres.isNotEmpty())
            val llegada = b.llegadasPorOnda[onda] ?: continue
            val anterior = libresAnteriores
            if (anterior != null) {
                val dt = (llegada - llegadaAnterior) / 1000.0
                var mejor = Float.MAX_VALUE
                for (a in anterior) for (c in libres) mejor = minOf(mejor, abs(a - c))
                assertTrue("onda $onda: hay que moverse ${mejor} en $dt s", mejor <= 1.15 * dt + 0.02)
            }
            libresAnteriores = libres
            llegadaAnterior = llegada
        }
    }

    @Test fun `un obstaculo puede salir a cualquier altura`() {
        val b = Banco(bpm = 120)
        val alturas = ArrayList<Float>()
        b.correr(90f) { banco ->
            esquivador(banco)
            val p = banco.partida
            for (i in 0 until p.cantidadDeObstaculos) if (p.ondaDelObstaculo(i) >= 0) alturas.add(p.yDelObstaculo(i))
        }
        assertTrue(alturas.minOrNull()!! < 0.3f)
        assertTrue(alturas.maxOrNull()!! > 0.7f)
    }

    @Test fun `un obstaculo avisa antes de ser solido`() {
        val b = Banco(bpm = 120)
        var vistoEnAviso = false
        var vistoSolido = false
        b.correr(30f) { banco ->
            esquivador(banco)
            val p = banco.partida
            for (i in 0 until p.cantidadDeObstaculos) {
                if (p.resueltoElObstaculo(i)) continue
                if (!p.solidoElObstaculo(i)) {
                    vistoEnAviso = true
                    assertTrue(p.progresoDelAviso(i) in 0f..1f)
                } else {
                    vistoSolido = true
                }
            }
        }
        assertTrue(vistoEnAviso && vistoSolido)
    }

    @Test fun `si no se hace nada hacen falta tres choques para perder`() {
        val b = Banco()
        var choques = 0
        var terminadaTrasUnChoque = false
        b.correr(120f) {
            if (it.partida.choqueAhora) {
                choques++
                if (choques == 1) terminadaTrasUnChoque = it.partida.fase == FaseDePartida.TERMINADA
            }
        }
        assertFalse(terminadaTrasUnChoque)
        assertEquals(FaseDePartida.TERMINADA, b.partida.fase)
        assertEquals(3, choques)
        assertEquals(2, b.partida.vertices)
    }

    @Test fun `esquivar suma esquivadas y racha y moverse a tiempo da un vertice`() {
        val b = Banco(bpm = 120)
        var tope = 0
        b.correr(90f) { banco ->
            esquivador(banco)
            tope = maxOf(tope, banco.partida.vertices)
        }
        val p = b.partida
        assertEquals(FaseDePartida.JUGANDO, p.fase)
        assertTrue("esquivadas ${p.esquivadas}", p.esquivadas >= 10)
        assertTrue("racha ${p.mejorRacha} de ${p.esquivadas}", p.mejorRacha >= p.esquivadas / 2)
        assertTrue("tope $tope", tope > Partida.VERTICES_INICIALES)
        assertTrue(tope <= Partida.MAXIMO_DE_VERTICES)
    }

    @Test fun `los vertices tienen tope`() {
        val b = Banco(bpm = 174)
        b.correr(240f, ::esquivador)
        assertTrue(b.partida.vertices <= Partida.MAXIMO_DE_VERTICES)
    }

    @Test fun `tras un choque hay invulnerabilidad que se acaba`() {
        val b = Banco(bpm = 120)
        var cuadros = 0
        while (b.partida.vertices < 7 && cuadros < 60 * 600) {
            b.cuadro()
            esquivador(b)
            cuadros++
        }
        assertTrue("vertices ${b.partida.vertices}", b.partida.vertices >= 7)
        var segundos = 0f
        var choco = false
        var extra = 0
        while (extra < 60 * 30) {
            b.cuadro()
            extra++
            val p = b.partida
            if (p.choqueAhora) {
                choco = true
                assertTrue(p.invulnerable)
            }
            if (choco) {
                if (!p.invulnerable) break
                segundos += CUADRO
            }
        }
        assertTrue(choco)
        assertTrue("invulnerable $segundos s", segundos in 1.3f..1.7f)
        assertTrue(b.partida.vertices >= 6)
    }

    @Test fun `en el cambio de vista nada puede hacer dano`() {
        val b = Banco(bpm = 120)
        var cuadros = 0
        while (cuadros < 60 * 60 && b.partida.cantidadDeObstaculos == 0) {
            b.cuadro()
            cuadros++
        }
        assertTrue(b.partida.cantidadDeObstaculos > 0)
        val vertices = b.partida.vertices
        val esquivadas = b.partida.esquivadas
        b.partida.modo.forzarCambio()
        var cambioVisto = false
        var enTransicion = 0
        while (b.partida.modo.transitando && enTransicion < 60 * 5) {
            b.cuadro()
            enTransicion++
            cambioVisto = true
            assertFalse(b.partida.choqueAhora)
        }
        assertTrue(cambioVisto)
        assertEquals(vertices, b.partida.vertices)
        assertEquals(esquivadas, b.partida.esquivadas)
        assertEquals(1f, b.partida.modo.mezcla, 0f)
    }

    @Test fun `un cambio pendiente deja resolver las ondas que ya estaban y recien despues cambia`() {
        val b = Banco(bpm = 120)
        b.correr(14f, ::esquivador)
        val esquivadas = b.partida.esquivadas
        val ondasAntes = b.obstaculosPorOnda.size
        var espera = 0
        while (espera < 60 * 6 && (0 until b.partida.cantidadDeObstaculos).none { !b.partida.resueltoElObstaculo(it) }) {
            b.cuadro()
            esquivador(b)
            espera++
        }
        val enVuelo = (0 until b.partida.cantidadDeObstaculos).count { !b.partida.resueltoElObstaculo(it) }
        assertTrue("en vuelo $enVuelo", enVuelo > 0)
        pedirCambio(b.partida.modo)
        var cuadros = 0
        var empezoElCambio = false
        while (cuadros < 60 * 10 && !empezoElCambio) {
            b.cuadro()
            esquivador(b)
            cuadros++
            if (b.partida.modo.transitando) empezoElCambio = true
        }
        assertTrue(empezoElCambio)
        assertTrue("esquivadas ${b.partida.esquivadas} vs $esquivadas", b.partida.esquivadas > esquivadas)
        assertTrue(b.obstaculosPorOnda.size - ondasAntes <= 1)
    }

    @Test fun `con un dedo que va a velocidad limitada tambien se esquiva todo`() {
        val b = Banco(bpm = 120)
        var objetivo = 0.5f
        b.correr(120f) { banco ->
            val p = banco.partida
            val mejor = objetivoDelBot(p, objetivo)
            val paso = 0.9f * CUADRO
            objetivo += (mejor - objetivo).coerceIn(-paso, paso)
            p.mover(objetivo)
        }
        assertEquals(FaseDePartida.JUGANDO, b.partida.fase)
        assertEquals(Partida.VERTICES_INICIALES, minOf(b.partida.vertices, Partida.VERTICES_INICIALES))
        assertTrue(b.partida.esquivadas >= 15)
    }

    @Test fun `reiniciar en pleno cambio de vista limpia las ondas y se queda en el modo de destino`() {
        val b = Banco(bpm = 120)
        b.correr(14f, ::esquivador)
        b.partida.modo.forzarCambio()
        repeat(40) { b.cuadro() }
        b.partida.reiniciar()
        assertEquals(0, b.partida.cantidadDeObstaculos)
        assertFalse(b.partida.modo.transitando)
        assertTrue(b.partida.modo.enPrimeraPersona)
        assertEquals(1f, b.partida.modo.mezcla, 0f)
    }

    @Test fun `tras perder en primera persona al reiniciar no quedan obstaculos y se sigue en el mismo modo`() {
        val b = Banco()
        b.partida.modo.forzarCambio()
        var cuadros = 0
        while (b.partida.fase != FaseDePartida.TERMINADA && cuadros < 60 * 400) {
            b.cuadro()
            cuadros++
        }
        assertEquals(FaseDePartida.TERMINADA, b.partida.fase)
        assertEquals(1f, b.partida.modo.mezcla, 0f)
        b.partida.reiniciar()
        assertEquals(0, b.partida.cantidadDeObstaculos)
        assertEquals(FaseDePartida.CALMA, b.partida.fase)
        assertFalse(b.partida.modo.transitando)
        assertEquals(Escena.PRIMERA_PERSONA, b.partida.modo.escena)
        assertEquals(1f, b.partida.modo.mezcla, 0f)
    }

    @Test fun `mientras la vista cambia no nacen ondas nuevas`() {
        val b = Banco(bpm = 120)
        b.correr(14f, ::esquivador)
        val antes = b.obstaculosPorOnda.size
        b.partida.modo.forzarCambio()
        var cuadros = 0
        while (b.partida.modo.transitando && cuadros < 60 * 3) {
            b.cuadro()
            esquivador(b)
            cuadros++
            if (b.partida.modo.transitando) assertEquals(antes, b.obstaculosPorOnda.size)
        }
        assertTrue(cuadros > 60)
    }

    @Test fun `una cancion pesada pone mas obstaculos mas grandes y mas seguidos`() {
        val suave = Banco(bpm = 80, espectro = RALO)
        suave.correr(80f, ::esquivador)
        val pesada = Banco(bpm = 174, espectro = LLENO)
        pesada.correr(80f, ::esquivador)
        fun promedio(b: Banco): Triple<Double, Double, Double> {
            val ondas = b.obstaculosPorOnda.filter { it.key in b.llegadasPorOnda.keys }
            val cantidad = ondas.values.map { it.size }.average()
            val radio = ondas.values.flatten().map { it.second.toDouble() }.average()
            val porMinuto = b.llegadasPorOnda.size / 80.0 * 60.0
            return Triple(cantidad, radio, porMinuto)
        }
        val s = promedio(suave)
        val p = promedio(pesada)
        assertTrue("obstaculos por onda ${s.first} vs ${p.first}", p.first > s.first + 0.5)
        assertTrue("radio ${s.second} vs ${p.second}", p.second > s.second)
        assertTrue("ondas por minuto ${s.third} vs ${p.third}", p.third > s.third)
        assertTrue(pesada.partida.intensidad.valor > suave.partida.intensidad.valor + 0.2f)
    }

    @Test fun `con silencio el mundo se pausa y no mata`() {
        val b = Banco(bpm = 120)
        b.correr(10f, ::esquivador)
        val tiempo = b.partida.tiempoMs
        val obstaculos = b.partida.cantidadDeObstaculos
        val vertices = b.partida.vertices
        repeat(60 * 20) { b.cuadro(activo = false) }
        assertEquals(tiempo, b.partida.tiempoMs, 0.0)
        assertEquals(obstaculos, b.partida.cantidadDeObstaculos)
        assertEquals(vertices, b.partida.vertices)
        assertFalse(b.partida.choqueAhora)
        assertEquals(FaseDePartida.JUGANDO, b.partida.fase)
    }

    @Test fun `sin ritmo claro cada golpe saca una onda y se pueden pasar todas`() {
        val b = Banco(conRitmo = false)
        var cuadros = 0
        repeat(60 * 60) {
            cuadros++
            b.cuadro(golpeExtra = cuadros % 45 == 0)
            if (b.partida.fase == FaseDePartida.JUGANDO) esquivador(b)
        }
        assertEquals(FaseDePartida.JUGANDO, b.partida.fase)
        val ll = b.llegadas.sorted()
        assertTrue("ondas ${ll.size}", ll.size >= 30)
        for (i in 1 until ll.size) assertTrue(ll[i] - ll[i - 1] >= 400.0)
        assertEquals(Partida.VERTICES_INICIALES, minOf(b.partida.vertices, Partida.VERTICES_INICIALES))
    }

    @Test fun `terminada no avanza ni deja moverse y reiniciar la deja como nueva`() {
        val b = Banco()
        b.correr(120f)
        assertEquals(FaseDePartida.TERMINADA, b.partida.fase)
        val tiempo = b.partida.tiempoMs
        val y = b.partida.jugadorY
        b.partida.mover(0.9f)
        b.correr(2f)
        assertEquals(tiempo, b.partida.tiempoMs, 0.0)
        assertEquals(y, b.partida.jugadorY, 0f)
        assertTrue(b.partida.segundosDesdeElFinal > 1f)
        b.partida.reiniciar()
        assertEquals(FaseDePartida.CALMA, b.partida.fase)
        assertEquals(Partida.VERTICES_INICIALES, b.partida.vertices)
        assertEquals(0, b.partida.esquivadas)
        assertEquals(0, b.partida.cantidadDeObstaculos)
        assertEquals(0f, b.partida.intensidad.valor, 0f)
        assertFalse(b.partida.modo.enPrimeraPersona)
    }

    private fun irAEscena(b: Banco, escena: Escena) {
        var vueltas = 0
        while (b.partida.modo.escena != escena && vueltas < 4) {
            b.partida.modo.forzarCambio()
            var c = 0
            while (b.partida.modo.transitando && c < 60 * 4) {
                b.cuadro()
                esquivador(b)
                c++
            }
            vueltas++
        }
        assertEquals(escena, b.partida.modo.escena)
    }

    private fun jugarHastaEstarJugando(b: Banco) {
        var c = 0
        while (b.partida.fase != FaseDePartida.JUGANDO && c < 60 * 30) {
            b.cuadro()
            c++
        }
        assertEquals(FaseDePartida.JUGANDO, b.partida.fase)
    }

    @Test fun `el seguidor casi siempre esta en escena y entra desde fuera de la pantalla`() {
        val b = Banco(bpm = 120)
        jugarHastaEstarJugando(b)
        var presentes = 0
        var cuadros = 0
        var desdeFuera = true
        b.correr(120f) { banco ->
            esquivador(banco)
            val s = banco.partida.seguidor
            cuadros++
            if (s.fase != FaseDelSeguidor.AUSENTE) presentes++
            if (s.fase == FaseDelSeguidor.SIGUIENDO && s.segundosEnLaFase < 0.05f && s.dentroDePantalla()) desdeFuera = false
        }
        assertTrue("presente ${presentes.toDouble() / cuadros}", presentes.toDouble() / cuadros >= 0.45)
        assertTrue(desdeFuera)
        assertEquals(FaseDePartida.JUGANDO, b.partida.fase)
    }

    @Test fun `en la ola no hay obstaculos ni seguidor y el terreno se puede seguir`() {
        val b = Banco(bpm = 120)
        jugarHastaEstarJugando(b)
        irAEscena(b, Escena.OLA)
        val vertices = b.partida.vertices
        var obstaculos = 0
        var seguidores = 0
        b.correr(90f) { banco ->
            esquivador(banco)
            obstaculos += banco.partida.cantidadDeObstaculos
            if (banco.partida.seguidores.vivos() > 0) seguidores++
        }
        assertEquals(0, obstaculos)
        assertEquals(0, seguidores)
        assertEquals(vertices, b.partida.vertices)
        assertEquals(FaseDePartida.JUGANDO, b.partida.fase)
        assertTrue(b.partida.modo.enOla)
    }

    @Test fun `en la ola cada choque con el terreno quita el doble de vida que el anterior y no rebota`() {
        val b = Banco(bpm = 120)
        jugarHastaEstarJugando(b)
        irAEscena(b, Escena.OLA)
        val costos = ArrayList<Int>()
        var antes = b.partida.vertices
        var enElMuro = 0
        repeat(60 * 40) {
            if (b.partida.fase == FaseDePartida.JUGANDO) {
                b.partida.sostenido = true
                b.cuadro()
                val suelo = b.mundo.perfil.sueloEn(MundoLateral.X_JUGADOR)
                val techo = b.mundo.perfil.techoEn(MundoLateral.X_JUGADOR)
                if (b.partida.ola.y + Ola.RADIO > techo) enElMuro++
                if (b.partida.choqueAhora) {
                    costos.add(antes - b.partida.vertices)
                    antes = b.partida.vertices
                }
            }
        }
        assertTrue("costos $costos", costos.size >= 2)
        assertEquals(1, costos[0])
        assertEquals(2, costos[1])
        assertTrue(enElMuro > 30)
        assertEquals(FaseDePartida.TERMINADA, b.partida.fase)
    }

    @Test fun `en la ola un toque sobre un golpe da Great y suma puntos sin tocar la vida`() {
        val b = Banco(bpm = 120, conRitmo = false)
        jugarHastaEstarJugando(b)
        irAEscena(b, Escena.OLA)
        seguirElPasillo(b)
        b.cuadro(golpeExtra = true)
        val vidas = b.partida.vertices
        val puntos = b.partida.puntos
        assertEquals(Acierto.BIEN, b.partida.tocarEnLaOla())
        seguirElPasillo(b)
        b.cuadro()
        assertEquals(Acierto.BIEN, b.partida.aciertoDeNotaAhora)
        assertTrue(b.partida.puntos > puntos)
        assertEquals(vidas, b.partida.vertices)
    }

    @Test fun `en la ola un toque lejos del ritmo no da nada y no cuesta vida`() {
        val b = Banco(bpm = 120, conRitmo = false)
        jugarHastaEstarJugando(b)
        irAEscena(b, Escena.OLA)
        seguirElCentro(b)
        b.cuadro(golpeExtra = true)
        repeat(30) {
            seguirElCentro(b)
            b.cuadro()
        }
        val vidas = b.partida.vertices
        val puntos = b.partida.puntos
        assertEquals(Acierto.NADA, b.partida.tocarEnLaOla())
        seguirElCentro(b)
        b.cuadro()
        assertEquals(Acierto.NADA, b.partida.aciertoDeNotaAhora)
        assertEquals(puntos, b.partida.puntos)
        assertEquals(vidas, b.partida.vertices)
    }

    @Test fun `fuera de la ola tocarEnLaOla no hace nada`() {
        val b = Banco(bpm = 120, conRitmo = false)
        jugarHastaEstarJugando(b)
        b.cuadro(golpeExtra = true)
        if (!b.partida.modo.enOla) assertEquals(Acierto.NADA, b.partida.tocarEnLaOla())
    }

    @Test fun `en la ola los choques se olvidan tras seis segundos sin tocar el muro`() {
        val b = Banco(bpm = 120)
        jugarHastaEstarJugando(b)
        irAEscena(b, Escena.OLA)
        repeat(60 * 3) {
            seguirElPasillo(b)
            b.cuadro()
        }
        var cuadros = 0
        while (b.partida.golpesDeMuro == 0 && cuadros < 60 * 30) {
            b.partida.sostenido = true
            b.cuadro()
            cuadros++
        }
        assertTrue(b.partida.golpesDeMuro >= 1)
        var libres = 0
        while (b.partida.golpesDeMuro > 0 && libres < 60 * 20 && b.partida.fase == FaseDePartida.JUGANDO) {
            seguirElPasillo(b)
            b.cuadro()
            libres++
        }
        assertEquals(0, b.partida.golpesDeMuro)
        assertTrue(libres >= 60 * 5)
    }

    @Test fun `al crecer la ola pegada al muro se mete dentro del pasillo`() {
        val b = Banco(bpm = 120)
        jugarHastaEstarJugando(b)
        irAEscena(b, Escena.OLA)
        repeat(60 * 2) {
            seguirElPasillo(b)
            b.cuadro()
        }
        val suelo = b.mundo.perfil.sueloEn(MundoLateral.X_JUGADOR)
        val techo = b.mundo.perfil.techoEn(MundoLateral.X_JUGADOR)
        assertTrue(techo - suelo > 2f * Ola.RADIO_GRANDE)
        b.partida.ola.tamano.avanzar(10f)
        val chico = b.partida.ola.radio
        b.partida.ola.y = techo - chico
        b.partida.sostenido = false
        b.cuadro()
        b.partida.ola.tamano.agrandar(10f)
        b.partida.ola.tamano.avanzar(1f)
        b.partida.ola.y = techo - chico
        val vidas = b.partida.vertices
        b.cuadro()
        val s2 = b.mundo.perfil.sueloEn(MundoLateral.X_JUGADOR)
        val t2 = b.mundo.perfil.techoEn(MundoLateral.X_JUGADOR)
        val r = b.partida.ola.radio
        assertTrue(b.partida.ola.y - r >= s2 - 0.0001f)
        assertTrue(b.partida.ola.y + r <= t2 + 0.0001f)
        assertEquals(vidas, b.partida.vertices)
    }

    @Test fun `al entrar a la ola la ola nace dentro del pasillo y hay un momento de gracia`() {
        val b = Banco(bpm = 120)
        jugarHastaEstarJugando(b)
        b.partida.mover(0.92f)
        repeat(60) { b.cuadro() }
        irAEscena(b, Escena.OLA)
        val suelo = b.mundo.perfil.sueloEn(MundoLateral.X_JUGADOR)
        val techo = b.mundo.perfil.techoEn(MundoLateral.X_JUGADOR)
        assertTrue(b.partida.ola.y in suelo..techo)
        assertEquals(Partida.VERTICES_INICIALES, b.partida.vertices.coerceAtMost(Partida.VERTICES_INICIALES))
    }

    @Test fun `al salir de la ola el orbe sigue desde la altura de la ola`() {
        val b = Banco(bpm = 120)
        jugarHastaEstarJugando(b)
        irAEscena(b, Escena.OLA)
        repeat(60 * 5) {
            b.cuadro()
            esquivador(b)
        }
        val yOla = b.partida.ola.y
        b.partida.modo.pedirCambio(Escena.ORBE)
        b.partida.modo.comenzarCambio()
        b.cuadro()
        assertEquals(Escena.ORBE, b.partida.modo.escena)
        assertEquals(yOla, b.partida.jugadorY, 0.05f)
    }

    @Test fun `las notas solo cuentan en primera persona y un toque justo acierta`() {
        val b = Banco(bpm = 120)
        jugarHastaEstarJugando(b)
        assertEquals(Acierto.NADA, b.partida.tocarNota(0))
        irAEscena(b, Escena.PRIMERA_PERSONA)
        var aciertos = 0
        var notasVistas = 0
        val vertices = b.partida.vertices
        b.correr(40f) { banco ->
            esquivador(banco)
            val n = banco.partida.notas
            for (i in 0 until n.cantidad) {
                if (n.estado(i) == JuegoDeNotas.PENDIENTE && abs(n.tiempo(i) - banco.partida.tiempoMs) < 8.0) {
                    notasVistas++
                    if (banco.partida.tocarNota(n.carril(i)) != Acierto.NADA) aciertos++
                }
            }
        }
        assertTrue("notas vistas $notasVistas", notasVistas >= 10)
        assertTrue("aciertos $aciertos de $notasVistas", aciertos >= notasVistas * 0.8)
        assertEquals(aciertos, b.partida.notas.aciertos)
        assertTrue(b.partida.vertices >= vertices)
    }

    @Test fun `cada golpe oido que el jugador no toca es un Bad que agrieta tras la gracia y el tercero cuesta un vertice`() {
        val b = Banco(bpm = 120)
        b.partida.conPortal = false
        jugarHastaEstarJugando(b)
        irAEscena(b, Escena.PRIMERA_PERSONA)
        var c = 0
        while (b.partida.tiempoMs < 0 || (b.partida.modo.segundosEnElModo < 8f && c < 60 * 20)) {
            b.cuadro()
            c++
        }
        val grietasAntes = b.partida.grietas
        val vistas = ArrayList<Int>()
        var dano = false
        var previas = grietasAntes
        c = 0
        while (vistas.size < Partida.GRIETAS_POR_VERTICE && c < 60 * 60 && b.partida.fase == FaseDePartida.JUGANDO) {
            b.cuadro()
            if (b.partida.falloDeNotaAhora && b.partida.grietas != previas) {
                vistas.add(b.partida.grietas)
                if (b.partida.choqueAhora) dano = true
            }
            previas = b.partida.grietas
            c++
        }
        assertEquals(Partida.GRIETAS_POR_VERTICE, vistas.size)
        assertEquals(listOf((grietasAntes + 1) % Partida.GRIETAS_POR_VERTICE, (grietasAntes + 2) % Partida.GRIETAS_POR_VERTICE, (grietasAntes + 3) % Partida.GRIETAS_POR_VERTICE), vistas)
        assertTrue(dano)
    }

    @Test fun `en la gracia del piano los fallos se muestran pero no cuestan vida`() {
        val b = Banco(bpm = 120)
        b.partida.conPortal = false
        jugarHastaEstarJugando(b)
        irAEscena(b, Escena.PRIMERA_PERSONA)
        val vidas = b.partida.vertices
        var fallos = 0
        var c = 0
        while (c < 60 * 7) {
            b.cuadro()
            if (b.partida.falloDeNotaAhora) fallos++
            c++
        }
        assertTrue("fallos $fallos", fallos >= 1)
        assertEquals(vidas, b.partida.vertices)
        assertEquals(0, b.partida.grietas)
    }

    @Test fun `una nota acertada no agrieta`() {
        val b = Banco(bpm = 120)
        jugarHastaEstarJugando(b)
        irAEscena(b, Escena.PRIMERA_PERSONA)
        b.correr(30f) { banco ->
            esquivador(banco)
            val n = banco.partida.notas
            for (i in 0 until n.cantidad) {
                if (n.estado(i) == JuegoDeNotas.PENDIENTE && abs(n.tiempo(i) - banco.partida.tiempoMs) < 8.0) banco.partida.tocarNota(n.carril(i))
            }
        }
        assertTrue(b.partida.notas.aciertos >= 8)
        assertEquals(b.partida.notas.fallos % Partida.GRIETAS_POR_VERTICE, b.partida.grietas)
        assertTrue(b.partida.notas.fallos <= 2)
    }

    @Test fun `al salir de primera persona las notas desaparecen`() {
        val b = Banco(bpm = 120)
        jugarHastaEstarJugando(b)
        irAEscena(b, Escena.PRIMERA_PERSONA)
        b.correr(10f) { esquivador(it) }
        assertTrue(b.partida.notas.cantidad > 0)
        irAEscena(b, Escena.ORBE)
        assertEquals(0, b.partida.notas.cantidad)
    }

    private fun chuparElPortal(b: Banco) {
        val p = b.partida
        if (!p.hayPortal || p.xDelPortal() - MundoLateral.X_JUGADOR >= 0.25f) return
        if (p.modo.enOla) {
            p.sostenido = (p.ola.y < p.yDelPortal) != (p.ola.invertida != p.caja.invertida)
        } else if (p.modo.enMonigote) {
            val restante = (p.xDelPortal() - MundoLateral.X_JUGADOR) / b.mundo.velocidad
            if (restante < 0.40f && restante > 0.30f) p.saltar()
        } else {
            p.mover(p.yDelPortal)
        }
    }

    @Test fun `sin portal el modo no cambia por mucho que suene la cancion`() {
        val b = Banco(bpm = 174, espectro = LLENO)
        b.partida.conPortal = false
        b.correr(90f, ::esquivador)
        assertEquals(Escena.ORBE, b.partida.modo.escena)
        assertFalse(b.partida.hayPortal)
    }

    @Test fun `el portal aparece y recogerlo cambia de modo`() {
        val b = Banco(bpm = 120)
        b.partida.conPortal = true
        jugarHastaEstarJugando(b)
        var visto = false
        var recogido = false
        var destino = Escena.ORBE
        var c = 0
        while (c < 60 * 90 && b.partida.modo.escena == Escena.ORBE && b.partida.fase == FaseDePartida.JUGANDO) {
            b.cuadro()
            esquivador(b)
            if (b.partida.hayPortal) {
                visto = true
                destino = b.partida.destinoDelPortal
            }
            chuparElPortal(b)
            if (b.partida.portalRecogidoAhora) recogido = true
            c++
        }
        assertTrue(visto)
        assertTrue(recogido)
        assertEquals(destino, b.partida.modo.escena)
        assertTrue(destino != Escena.ORBE)
    }

    @Test fun `un portal perdido sigue moviendose sin poder recogerse hasta salir entero de la pantalla`() {
        val b = Banco(bpm = 120)
        b.partida.conPortal = true
        jugarHastaEstarJugando(b)
        var c = 0
        while (c < 60 * 120 && !b.partida.portalPerdido) {
            b.cuadro()
            esquivador(b)
            val p = b.partida
            if (p.hayPortal && p.xDelPortal() - MundoLateral.X_JUGADOR < 0.25f && abs(p.yDelPortal - p.jugadorY) < 0.2f) {
                p.mover(if (p.yDelPortal > 0.5f) 0.1f else 0.9f)
            }
            c++
        }
        assertTrue(b.partida.portalPerdido)
        assertTrue(b.partida.hayPortal)
        val escena = b.partida.modo.escena
        var xPrevia = b.partida.xDelPortal()
        var visibleEnElBorde = false
        var d = 0
        while (b.partida.hayPortal && d < 60 * 20) {
            b.cuadro()
            if (!b.partida.hayPortal) break
            val x = b.partida.xDelPortal()
            assertTrue(x < xPrevia)
            assertFalse(b.partida.portalRecogidoAhora)
            if (x < 0f) visibleEnElBorde = true
            xPrevia = x
            d++
        }
        assertTrue(visibleEnElBorde)
        assertTrue(xPrevia < 0f)
        assertFalse(b.partida.hayPortal)
        assertFalse(b.partida.portalPerdido)
        assertEquals(escena, b.partida.modo.escena)
    }

    @Test fun `la ola nace arriba y la caja no cambia el tamano por la intensidad`() {
        val b = Banco(bpm = 120)
        jugarHastaEstarJugando(b)
        irAEscena(b, Escena.OLA)
        assertTrue(b.partida.ola.y > 0.6f)
        repeat(120) { b.cuadro() }
        assertFalse(b.partida.ola.tamano.grande)
        assertEquals(Ola.RADIO, b.partida.ola.radio, 1e-4f)
    }

    @Test fun `un portal que se deja pasar no cambia el modo y vuelve a salir otro`() {
        val b = Banco(bpm = 120)
        b.partida.conPortal = true
        jugarHastaEstarJugando(b)
        var apariciones = 0
        var habia = false
        b.correr(100f) { banco ->
            val p = banco.partida
            esquivador(banco)
            if (p.hayPortal && !habia) apariciones++
            habia = p.hayPortal
            if (p.hayPortal && p.xDelPortal() - MundoLateral.X_JUGADOR < 0.25f && abs(p.yDelPortal - p.jugadorY) < 0.2f) {
                p.mover(if (p.yDelPortal > 0.5f) 0.1f else 0.9f)
            }
        }
        assertTrue("apariciones $apariciones", apariciones >= 2)
        assertEquals(Escena.ORBE, b.partida.modo.escena)
    }

    @Test fun `el portal lleva a un modo distinto del actual y no aparece durante una transicion`() {
        val b = Banco(bpm = 120)
        b.partida.conPortal = true
        jugarHastaEstarJugando(b)
        val destinos = HashSet<Escena>()
        var c = 0
        while (c < 60 * 1500 && b.partida.fase == FaseDePartida.JUGANDO && destinos.size < 2) {
            val antes = b.partida.modo.escena
            var destino: Escena? = null
            var d = 0
            while (d < 60 * 90 && b.partida.modo.escena == antes && b.partida.fase == FaseDePartida.JUGANDO) {
                b.cuadro()
                esquivador(b)
                saltador(b)
                if (b.partida.hayPortal) destino = b.partida.destinoDelPortal
                chuparElPortal(b)
                d++
                c++
            }
            if (destino != null && b.partida.modo.escena != antes) {
                assertEquals(destino, b.partida.modo.escena)
                destinos.add(destino)
            }
            while (b.partida.modo.transitando) {
                b.cuadro()
                esquivador(b)
                assertFalse(b.partida.hayPortal)
            }
        }
        assertEquals("destinos $destinos c=$c fase=${b.partida.fase} esc=${b.partida.modo.escena} vert=${b.partida.vertices}", 2, destinos.size)
    }

    @Test fun `esquivar suma puntos y la salud baja con el dano`() {
        val b = Banco(bpm = 120)
        jugarHastaEstarJugando(b)
        assertEquals(0.5f, b.partida.salud, 1e-4f)
        b.correr(40f, ::esquivador)
        assertTrue(b.partida.puntos >= b.partida.esquivadas * Partida.PUNTOS_POR_ESQUIVAR)
        assertTrue(b.partida.puntos > 0)
        val c = Banco(bpm = 120)
        jugarHastaEstarJugando(c)
        var inicio = c.partida.salud
        var c0 = 0
        while (c.partida.vertices >= Partida.VERTICES_INICIALES && c0 < 60 * 120) {
            c.cuadro()
            c0++
        }
        assertTrue(c.partida.salud < inicio)
    }

    @Test fun `los obstaculos obligan a moverse aunque el jugador se quede quieto`() {
        val b = Banco(bpm = 120)
        jugarHastaEstarJugando(b)
        var c = 0
        while (b.partida.vertices >= Partida.VERTICES_INICIALES && b.partida.fase == FaseDePartida.JUGANDO && c < 60 * 40) {
            b.cuadro()
            c++
        }
        assertTrue("quieto no es seguro", b.partida.vertices < Partida.VERTICES_INICIALES || b.partida.fase == FaseDePartida.TERMINADA)
    }

    @Test fun `los graves fuertes suben el nivel de graves y los agudos el de agudos`() {
        val mundo = MundoLateral()
        val partida = Partida(mundo)
        repeat(60 * 6) {
            mundo.avanzar(CUADRO, true, 40f, 1f, 0.01f, PLANO, false, 0.3f)
            partida.avanzar(CUADRO, true, 0f, false, PLANO)
        }
        assertTrue(partida.nivelGraves > 0.7f)
        assertTrue(partida.nivelAgudos < 0.3f)
    }

    @Test fun `el piano empieza con dos teclas y suma la de medios con una buena racha`() {
        val b = Banco(bpm = 120, espectro = LLENO)
        jugarHastaEstarJugando(b)
        irAEscena(b, Escena.PRIMERA_PERSONA)
        assertEquals(2, b.partida.carrilesActivos)
        var subio = false
        var c = 0
        while (c < 60 * 120 && b.partida.carrilesActivos == 2 && b.partida.fase == FaseDePartida.JUGANDO) {
            b.cuadro()
            esquivador(b)
            val notasAhora = b.partida.notas
            for (i in 0 until notasAhora.cantidad) {
                if (notasAhora.estado(i) == JuegoDeNotas.PENDIENTE && abs(notasAhora.tiempo(i) - b.partida.tiempoMs) < 8.0) b.partida.tocarNota(notasAhora.carril(i))
            }
            for (i in 0 until b.partida.notas.cantidad) assertTrue(b.partida.notas.carril(i) != 1 || b.partida.carrilesActivos >= 3)
            if (b.partida.subioDeNivelAhora) subio = true
            c++
        }
        assertTrue("subio $subio c=$c fase=${b.partida.fase} niv=${b.partida.nivelGraves} seg=${b.partida.modo.segundosEnElModo}", subio)
        assertEquals(RutaDeToques.CARRILES_DEL_PIANO, b.partida.carrilesActivos)
        irAEscena(b, Escena.ORBE)
        irAEscena(b, Escena.PRIMERA_PERSONA)
        assertEquals(2, b.partida.carrilesActivos)
    }

    @Test fun `en la ola o la nave la gravedad se invierte avisando y siguiendo el pasillo no cuesta vidas`() {
        val b = Banco(bpm = 120)
        jugarHastaEstarJugando(b)
        irAEscena(b, Escena.PRIMERA_PERSONA)
        irAEscena(b, Escena.OLA)
        val vidas = b.partida.vertices
        var giros = 0
        var avisos = 0
        var antes = b.partida.ola.invertida
        b.correr(70f) { banco ->
            esquivador(banco)
            if (banco.partida.giroProximo) avisos++
            if (banco.partida.ola.invertida != antes) giros++
            antes = banco.partida.ola.invertida
        }
        assertTrue("giros $giros", giros >= 2)
        assertTrue(avisos > 0)
        assertTrue(b.partida.vertices >= vidas)
    }

    @Test fun `con agudos fuertes el seguidor igual llega a fijarse`() {
        val b = Banco(bpm = 120, espectro = LLENO)
        b.partida.conPortal = false
        jugarHastaEstarJugando(b)
        var fijados = 0
        var antes = FaseDelSeguidor.AUSENTE
        b.correr(120f) { banco ->
            esquivador(banco)
            val fase = banco.partida.seguidor.fase
            if (fase == FaseDelSeguidor.AVISO && antes != FaseDelSeguidor.AVISO) fijados++
            antes = fase
        }
        assertTrue("fijados $fijados", fijados >= 3)
    }

    @Test fun `ningun obstaculo llega cerca del portal`() {
        val b = Banco(bpm = 120, espectro = LLENO)
        b.partida.conPortal = true
        jugarHastaEstarJugando(b)
        var cerca = 0
        b.correr(200f) { banco ->
            val p = banco.partida
            esquivador(banco)
            if (p.hayPortal) {
                val llegada = p.tiempoMs + (p.xDelPortal() - MundoLateral.X_JUGADOR) / banco.mundo.velocidad * 1000.0
                for (i in 0 until p.cantidadDeObstaculos) {
                    if (!p.resueltoElObstaculo(i) && abs(p.llegadaDelObstaculo(i) - llegada) < 600.0) cerca++
                }
            }
        }
        assertEquals(0, cerca)
    }

    @Test fun `con dos carriles ninguna nota repite carril en menos de 280 ms`() {
        val b = Banco(bpm = 120, espectro = LLENO)
        b.partida.conPortal = false
        jugarHastaEstarJugando(b)
        irAEscena(b, Escena.PRIMERA_PERSONA)
        var revisadas = 0
        b.correr(25f) { banco ->
            esquivador(banco)
            val n = banco.partida.notas
            if (banco.partida.carrilesActivos == 2) {
                for (i in 0 until n.cantidad) for (j in i + 1 until n.cantidad) {
                    if (n.carril(i) == n.carril(j)) assertTrue(abs(n.tiempo(i) - n.tiempo(j)) >= 280.0)
                }
                revisadas += n.cantidad
            }
        }
        assertTrue(revisadas > 0)
    }

    @Test fun `la ola y la nave se pasan sin dano con la gravedad invertida`() {
        val vistas = HashSet<Boolean>()
        var entradas = 0
        val b = Banco(bpm = 120)
        b.partida.conPortal = false
        jugarHastaEstarJugando(b)
        while (vistas.size < 2 && entradas < 12) {
            irAEscena(b, Escena.OLA)
            vistas.add(b.partida.nave)
            val vidas = b.partida.vertices
            b.correr(25f) { esquivador(it) }
            assertTrue(b.partida.vertices >= vidas)
            irAEscena(b, Escena.ORBE)
            entradas++
        }
        assertEquals(2, vistas.size)
    }

    private fun entrarEnLaNave(b: Banco) {
        var intentos = 0
        while (!(b.partida.modo.escena == Escena.OLA && b.partida.nave) && intentos < 20) {
            if (b.partida.modo.escena == Escena.OLA) irAEscena(b, Escena.ORBE)
            irAEscena(b, Escena.OLA)
            intentos++
        }
        assertTrue(b.partida.nave)
    }

    @Test fun `la nave recibe compuertas de balas al ritmo y se pasan sin dano siguiendo el hueco`() {
        val b = Banco(bpm = 120)
        jugarHastaEstarJugando(b)
        entrarEnLaNave(b)
        val vidas = b.partida.vertices
        val esquivadasAntes = b.partida.esquivadas
        val llegadas = ArrayList<Double>()
        var ultimaId = -1
        var c = 0
        while (c < 60 * 70 && b.partida.modo.escena == Escena.OLA && b.partida.nave) {
            b.cuadro()
            esquivador(b)
            val balas = b.partida.balas
            for (i in 0 until balas.cantidad) {
                if (balas.id(i) > ultimaId) {
                    ultimaId = balas.id(i)
                    llegadas.add(balas.llegada(i))
                }
            }
            c++
        }
        assertTrue("colocadas ${b.partida.balas.colocadas}", b.partida.balas.colocadas >= 5)
        assertEquals(vidas, b.partida.vertices)
        assertTrue(b.partida.esquivadas - esquivadasAntes >= 3)
        var alRitmo = 0
        for (k in 1 until llegadas.size) {
            val pasos = (llegadas[k] - llegadas[k - 1]) / b.periodo
            if (abs(pasos - Math.round(pasos)) * b.periodo < 45.0) alRitmo++
        }
        assertTrue("al ritmo $alRitmo de ${llegadas.size - 1}", llegadas.size >= 4 && alRitmo >= (llegadas.size - 1) * 0.7)
    }

    @Test fun `la nave y la ola no llevan balas fuera de la nave ni al cambiar de escena`() {
        val b = Banco(bpm = 120)
        jugarHastaEstarJugando(b)
        entrarEnLaNave(b)
        b.correr(30f) { esquivador(it) }
        irAEscena(b, Escena.ORBE)
        assertEquals(0, b.partida.balas.cantidad)
    }

    @Test fun `en el orbe los orbes atacantes aparecen con sus tres ataques y respetan los topes`() {
        val b = Banco(bpm = 120, espectro = LLENO, todasLasBandas = true)
        b.partida.orbes.habilitados = true
        jugarHastaEstarJugando(b)
        val tipos = HashSet<Int>()
        var maxOrbes = 0
        b.correr(150f) { banco ->
            esquivador(banco)
            val o = banco.partida.orbes
            maxOrbes = max(maxOrbes, o.cantidadDeOrbes)
            for (i in 0 until o.cantidadDeOrbes) tipos.add(o.tipoDelOrbe(i))
            assertTrue(o.cantidadDeDisparos <= OrbesAtacantes.CAPACIDAD_DE_DISPAROS)
            if (banco.partida.modo.escena != Escena.ORBE && banco.partida.modo.escena != Escena.OLA) assertEquals(0, o.cantidadDeOrbes)
        }
        assertTrue("disparos ${b.partida.orbes.disparosTotales}", b.partida.orbes.disparosTotales > 0)
        assertTrue(maxOrbes in 1..OrbesAtacantes.MAXIMO_DE_ORBES)
        assertTrue(tipos.size >= 2)
    }

    private fun irAMonigote(b: Banco) {
        b.partida.modo.pedirCambio(Escena.MONIGOTE)
        var c = 0
        while ((b.partida.modo.escena != Escena.MONIGOTE || b.partida.modo.transitando) && c < 60 * 30) {
            b.cuadro()
            esquivador(b)
            c++
        }
        assertEquals(Escena.MONIGOTE, b.partida.modo.escena)
        assertFalse(b.partida.modo.transitando)
    }

    private fun saltador(b: Banco) {
        botDelMonigote(b.partida)
    }

    @Test fun `el monigote se pasa saltando y doble saltando sin recibir dano a distintos ritmos`() {
        for ((bpm, espectro) in listOf(80 to RALO, 120 to PLANO, 174 to LLENO)) {
            val b = Banco(bpm = bpm, espectro = espectro)
            jugarHastaEstarJugando(b)
            irAMonigote(b)
            val vidas = b.partida.vertices
            var pares = 0
            var vueltas = 0
            var antes = b.partida.monigote.invertido
            var info = ""
            b.correr(150f) { banco ->
                saltador(banco)
                if (banco.partida.choqueAhora && info.isEmpty()) {
                    val p = banco.partida
                    val m = p.monigote
                    info = "t=${p.tiempoMs} y=${m.alturaSobreLaSuperficie} vy=${m.vy} saltos=${m.saltos} inv=${m.invertido} cae=${m.cayendoAlOtroLado} pinchos=" + (0 until p.pinchos.cantidad).joinToString { "${(p.pinchos.llegada(it) - p.tiempoMs).toInt()}/${p.pinchos.resuelto(it)}/${p.pinchos.enElTecho(it)}" }
                }
                if (banco.partida.monigote.invertido != antes) vueltas++
                antes = banco.partida.monigote.invertido
                val p = banco.partida
                for (i in 0 until p.pinchos.cantidad) {
                    for (j in i + 1 until p.pinchos.cantidad) {
                        if (kotlin.math.abs(p.pinchos.llegada(i) - p.pinchos.llegada(j)) in 600.0..700.0) pares++
                    }
                }
            }
            assertEquals("bpm $bpm $info", FaseDePartida.JUGANDO, b.partida.fase)
            assertTrue("bpm $bpm vidas ${b.partida.vertices} de $vidas", b.partida.vertices >= vidas)
            assertTrue("bpm $bpm esquivadas ${b.partida.esquivadas}", b.partida.esquivadas >= 10)
            if (bpm == 174) assertTrue("vueltas $vueltas", vueltas >= 1)
            if (bpm == 174) assertTrue("pares $pares", pares > 0)
        }
    }

    @Test fun `en el monigote salen pares de circulos pasables y mas pinchos que antes`() {
        val b = Banco(bpm = 140, espectro = LLENO, gravesCada = 2)
        b.partida.conPortal = false
        jugarHastaEstarJugando(b)
        irAMonigote(b)
        val vidas = b.partida.vertices
        val vistos = HashSet<Double>()
        var pares = 0
        var pinchos = 0
        b.correr(120f) { banco ->
            botDelMonigote(banco.partida)
            val p = banco.partida
            for (i in 0 until p.pinchos.cantidad) {
                if (vistos.add(p.pinchos.llegada(i))) {
                    if (p.pinchos.esPar(i)) pares++ else pinchos++
                }
            }
        }
        assertTrue("pares $pares", pares >= 5)
        assertTrue("pinchos $pinchos", pinchos >= 25)
        assertTrue("vidas ${b.partida.vertices} de $vidas", b.partida.vertices >= vidas - 1 && b.partida.fase == FaseDePartida.JUGANDO)
    }

    @Test fun `mantener el empuje sube al monigote y suelta notas`() {
        val b = Banco(bpm = 120)
        b.partida.conPortal = false
        jugarHastaEstarJugando(b)
        irAMonigote(b)
        b.partida.empujePedido = true
        var maximo = 0f
        var notas = 0
        var tonos = HashSet<Int>()
        b.correr(1.0f) { banco ->
            val p = banco.partida
            maximo = maxOf(maximo, p.monigote.alturaSobreLaSuperficie)
            notas = maxOf(notas, p.lluvia.cantidadViva())
            for (i in 0 until NotasDelMonigote.CAPACIDAD) if (p.lluvia.viva(i)) tonos.add(p.lluvia.indice(i))
        }
        assertTrue("subio $maximo", maximo > 0.15f)
        assertTrue("notas $notas", notas >= 2)
        assertTrue(tonos.all { it in 0 until NotasDelMonigote.CANTIDAD_DE_TONOS })
    }

    @Test fun `sin mantener no hay notas ni empuje`() {
        val b = Banco(bpm = 120)
        b.partida.conPortal = false
        jugarHastaEstarJugando(b)
        irAMonigote(b)
        b.partida.empujePedido = false
        var notas = 0
        b.correr(2f) { banco -> notas = maxOf(notas, banco.partida.lluvia.cantidadViva()) }
        assertEquals(0, notas)
    }

    @Test fun `la embestida solo va en el monigote y tiene enfriamiento`() {
        val b = Banco(bpm = 120)
        b.partida.conPortal = false
        jugarHastaEstarJugando(b)
        assertFalse("fuera del modo", b.partida.embestir())
        irAMonigote(b)
        assertTrue(b.partida.embestir())
        assertFalse("enfriamiento", b.partida.embestir())
        b.correr(0.3f)
        assertTrue(b.partida.embestida.x > 0.05f)
        assertFalse(b.partida.embestida.puede)
    }

    @Test fun `el planeo del monigote ya no depende de sostener sino del gesto`() {
        val b = Banco(bpm = 120)
        b.partida.conPortal = false
        jugarHastaEstarJugando(b)
        irAMonigote(b)
        b.partida.sostenido = true
        b.partida.planeoPedido = false
        b.correr(0.1f)
        assertFalse(b.partida.monigote.planeando)
        b.partida.planeoPedido = true
        b.correr(0.1f)
        assertTrue(b.partida.monigote.planeando)
    }

    @Test fun `el monigote no recibe dano si no hay pinchos en su lado y quedarse quieto si lo cuesta`() {
        val b = Banco(bpm = 120)
        jugarHastaEstarJugando(b)
        irAMonigote(b)
        val vidas = b.partida.vertices
        b.correr(60f)
        assertTrue(b.partida.vertices < vidas || b.partida.fase == FaseDePartida.TERMINADA)
    }

    @Test fun `no hay pinchos en el modo normal ni al salir del monigote`() {
        val b = Banco(bpm = 120)
        jugarHastaEstarJugando(b)
        assertEquals(0, b.partida.pinchos.cantidad)
        irAMonigote(b)
        b.correr(10f) { saltador(it) }
        b.partida.modo.pedirCambio(Escena.ORBE)
        var c = 0
        while (b.partida.modo.escena == Escena.MONIGOTE && c < 60 * 10) {
            b.cuadro()
            saltador(b)
            c++
        }
        b.correr(3f) { esquivador(it) }
        assertEquals(0, b.partida.pinchos.cantidad)
        assertEquals(Escena.ORBE, b.partida.modo.escena)
    }

    @Test fun `en el monigote el portal queda al centro y se alcanza con un salto desde cualquier lado`() {
        val b = Banco(bpm = 100, espectro = LLENO)
        jugarHastaEstarJugando(b)
        irAMonigote(b)
        b.partida.conPortal = true
        var recogidos = 0
        var malLado = 0
        var llegadas = 0
        var habia = false
        var yAnterior = 0f
        var c = 0
        while (c < 60 * 400 && b.partida.modo.escena == Escena.MONIGOTE && b.partida.fase == FaseDePartida.JUGANDO) {
            b.cuadro()
            saltador(b)
            val p = b.partida
            if (p.hayPortal) {
                val restante = (p.xDelPortal() - MundoLateral.X_JUGADOR) / b.mundo.velocidad
                if (restante in 0.05f..0.45f && p.monigote.enSuelo && abs(p.yDelPortal - Monigote.SUELO_Y) < 0.4f && !p.monigote.invertido) {
                    if (restante < 0.40f && restante > 0.30f) p.saltar()
                }
                if (restante in 0.05f..0.45f && p.monigote.enSuelo && p.monigote.invertido) {
                    if (restante < 0.40f && restante > 0.30f) p.saltar()
                }
                yAnterior = p.yDelPortal
            }
            if (habia && !p.hayPortal) llegadas++
            habia = p.hayPortal
            if (p.portalRecogidoAhora) recogidos++
            c++
        }
        assertTrue("llegadas $llegadas recogidos $recogidos", recogidos >= 1)
    }

    @Test fun `con graves fuertes salen mas seguidores que con graves suaves`() {
        fun apariciones(espectro: FloatArray): Int {
            val b = Banco(bpm = 120, espectro = espectro)
            b.partida.conPortal = false
            jugarHastaEstarJugando(b)
            var cuenta = 0
            val antes = Array(Seguidores.MAXIMO) { FaseDelSeguidor.AUSENTE }
            b.correr(120f) { banco ->
                esquivador(banco)
                for ((n, sg) in banco.partida.seguidores.lista.withIndex()) {
                    if (antes[n] == FaseDelSeguidor.AUSENTE && sg.fase != FaseDelSeguidor.AUSENTE) cuenta++
                    antes[n] = sg.fase
                }
            }
            return cuenta
        }
        val fuerte = apariciones(LLENO)
        val suave = apariciones(RALO)
        assertTrue("fuerte $fuerte suave $suave", fuerte > suave)
        assertTrue("fuerte $fuerte", fuerte >= 20)
    }

    @Test fun `con agudos fuertes hay mas ondas por minuto que con agudos suaves`() {
        fun ondas(espectro: FloatArray): Int {
            val b = Banco(bpm = 120, espectro = espectro)
            b.partida.conPortal = false
            jugarHastaEstarJugando(b)
            b.correr(100f, ::esquivador)
            return b.llegadasPorOnda.size
        }
        val fuerte = ondas(LLENO)
        val suave = ondas(RALO)
        assertTrue("fuerte $fuerte suave $suave", fuerte > suave)
    }

    @Test fun `cada golpe de graves separado cuenta y llama a un orbe o saca un obstaculo`() {
        val b = Banco(bpm = 120, espectro = LLENO, gravesCada = 2)
        b.partida.conPortal = false
        jugarHastaEstarJugando(b)
        b.correr(120f, ::esquivador)
        val p = b.partida
        assertTrue("recibidos ${p.golpesDeGravesRecibidos}", p.golpesDeGravesRecibidos >= 90)
        assertTrue("contados ${p.golpesDeGravesContados} de ${p.golpesDeGravesRecibidos}", p.golpesDeGravesContados >= p.golpesDeGravesRecibidos * 0.75)
        assertTrue(p.seguidoresLlamados >= 15)
        assertEquals(FaseDePartida.JUGANDO, p.fase)
    }

    @Test fun `con graves densos la mayoria de golpes cuenta y se pasa siempre`() {
        val b = Banco(bpm = 120, espectro = LLENO, gravesCada = 1)
        b.partida.conPortal = false
        jugarHastaEstarJugando(b)
        b.correr(120f, ::esquivador)
        val p = b.partida
        assertTrue("contados ${p.golpesDeGravesContados} de ${p.golpesDeGravesRecibidos}", p.golpesDeGravesContados >= p.golpesDeGravesRecibidos * 0.5)
        assertEquals(FaseDePartida.JUGANDO, p.fase)
    }

    @Test fun `siguen saliendo ondas mientras un orbe esta afuera`() {
        val b = Banco(bpm = 120, espectro = LLENO, gravesCada = 2)
        b.partida.conPortal = false
        jugarHastaEstarJugando(b)
        val vistas = HashSet<Int>()
        var conOrbe = 0
        var total = 0
        b.correr(120f) { banco ->
            esquivador(banco)
            val p = banco.partida
            for (i in 0 until p.cantidadDeObstaculos) {
                if (vistas.add(p.ondaDelObstaculo(i))) {
                    total++
                    if (p.seguidor.fase != FaseDelSeguidor.AUSENTE) conOrbe++
                }
            }
        }
        assertTrue("con orbe $conOrbe de $total", conOrbe >= total * 0.3)
    }

    @Test fun `un orbe que persigue no hace dano hasta fijar su camino`() {
        val s = Seguidor()
        s.reiniciar(0f)
        var siguiendoCerca = 0
        repeat(60 * 4) {
            s.avanzar(CUADRO, 2.2f, 0.2f, 0.5f, 0.5f, false, true, puedeFijar = false)
            if (s.fase == FaseDelSeguidor.SIGUIENDO) {
                assertFalse(s.peligroso)
                siguiendoCerca++
            }
        }
        assertTrue(siguiendoCerca > 0)
    }

    @Test fun `reiniciar deja en cero las cuentas de los golpes de graves`() {
        val b = Banco(bpm = 120, espectro = LLENO)
        b.partida.conPortal = false
        jugarHastaEstarJugando(b)
        b.correr(20f, ::esquivador)
        assertTrue(b.partida.golpesDeGravesRecibidos > 0)
        b.partida.reiniciar()
        assertEquals(0, b.partida.golpesDeGravesRecibidos)
        assertEquals(0, b.partida.golpesDeGravesContados)
        assertEquals(0, b.partida.golpesDeGravesPerdidos)
        assertEquals(0, b.partida.seguidoresLlamados)
    }

    @Test fun `cuando el orbe fija su camino no hay ondas cerca de su cruce ni una que acaba de pasar`() {
        val b = Banco(bpm = 120, espectro = LLENO, gravesCada = 2)
        b.partida.conPortal = false
        jugarHastaEstarJugando(b)
        var antes = FaseDelSeguidor.AUSENTE
        var revisados = 0
        var ultimaResuelta = Double.NEGATIVE_INFINITY
        b.correr(180f) { banco ->
            esquivador(banco)
            val p = banco.partida
            for (i in 0 until p.cantidadDeObstaculos) if (p.resueltoElObstaculo(i)) ultimaResuelta = maxOf(ultimaResuelta, minOf(p.llegadaDelObstaculo(i), p.tiempoMs))
            if (antes == FaseDelSeguidor.SIGUIENDO && p.seguidor.fase == FaseDelSeguidor.AVISO) {
                val cruce = p.tiempoMs + p.seguidor.segundosParaCruzar(MundoLateral.X_JUGADOR, p.aspecto, p.nivelGraves, p.velocidadCancion.factor) * 1000.0
                if (!cruce.isInfinite()) {
                    revisados++
                    for (i in 0 until p.cantidadDeObstaculos) {
                        if (!p.resueltoElObstaculo(i)) assertTrue("onda a ${p.llegadaDelObstaculo(i) - cruce} ms del cruce", abs(p.llegadaDelObstaculo(i) - cruce) >= 600.0)
                    }
                    assertTrue("pasada hace ${cruce - ultimaResuelta} ms", cruce - ultimaResuelta >= 600.0)
                }
            }
            antes = p.seguidor.fase
        }
        assertTrue("fijados $revisados", revisados >= 3)
    }

    @Test fun `arrastrar cambia la gravedad con una pausa entre cambios y solo en el monigote`() {
        val b = Banco(bpm = 120)
        b.partida.conPortal = false
        jugarHastaEstarJugando(b)
        assertFalse("fuera del modo", b.partida.fijarGravedad(true))
        irAMonigote(b)
        assertTrue("primer cambio", b.partida.fijarGravedad(true))
        assertTrue(b.partida.monigote.invertido)
        assertFalse("mismo lado", b.partida.fijarGravedad(true))
        assertFalse("en caida", b.partida.fijarGravedad(false))
        var c = 0
        while (b.partida.monigote.cayendoAlOtroLado && c < 60 * 3) {
            b.cuadro()
            botDelMonigote(b.partida)
            c++
        }
        assertTrue("aterrizo c=$c", b.partida.monigote.enSuelo)
        repeat(30) {
            b.cuadro()
            botDelMonigote(b.partida)
        }
        assertEquals(FaseDePartida.JUGANDO, b.partida.fase)
    }

    @Test fun `en el monigote salen pinchos de los dos lados y orbes que persiguen sin dano para el bot`() {
        val b = Banco(bpm = 140, espectro = LLENO, gravesCada = 2)
        b.partida.conPortal = false
        jugarHastaEstarJugando(b)
        irAMonigote(b)
        val vidas = b.partida.vertices
        var arriba = 0
        var abajo = 0
        val vistos = HashSet<Double>()
        var orbes = 0
        var antes = FaseDelSeguidor.AUSENTE
        b.correr(120f) { banco ->
            botDelMonigote(banco.partida)
            val p = banco.partida
            for (i in 0 until p.pinchos.cantidad) {
                if (vistos.add(p.pinchos.llegada(i))) if (p.pinchos.enElTecho(i)) arriba++ else abajo++
            }
            if (antes == FaseDelSeguidor.AUSENTE && p.seguidor.fase != FaseDelSeguidor.AUSENTE) orbes++
            antes = p.seguidor.fase
        }
        assertTrue("arriba $arriba abajo $abajo", arriba >= 10 && abajo >= 10)
        assertTrue("orbes $orbes", orbes >= 8)
        assertTrue("vidas ${b.partida.vertices} de $vidas", b.partida.vertices >= vidas - 1 && b.partida.fase == FaseDePartida.JUGANDO)
    }

    private fun entrarAlPianoSinGolpes(): Banco {
        val b = Banco(bpm = 120, conRitmo = false, espectro = LLENO)
        b.partida.conPortal = false
        var c = 0
        while (b.partida.fase != FaseDePartida.JUGANDO && c < 60 * 30) {
            b.cuadro()
            c++
        }
        irAEscena(b, Escena.PRIMERA_PERSONA)
        return b
    }

    @Test fun `un sonido sostenido pide mantener la tecla y mantenerla da Great`() {
        val b = entrarAlPianoSinGolpes()
        var grande = false
        var malo = false
        repeat(60 * 12) {
            b.partida.teclaAbajo(0, true)
            b.partida.teclaAbajo(2, true)
            b.cuadro()
            if (b.partida.aciertoDeNotaAhora != Acierto.NADA) grande = true
            if (b.partida.falloDeNotaAhora) malo = true
        }
        assertTrue(grande)
        assertFalse(malo)
        assertTrue(b.partida.puntos > 0)
    }

    @Test fun `un sonido sostenido y la tecla suelta da Bad una sola vez por sonido`() {
        val b = entrarAlPianoSinGolpes()
        var fallos = 0
        repeat(60 * 12) {
            b.partida.teclaAbajo(0, false)
            b.partida.teclaAbajo(1, false)
            b.cuadro()
            if (b.partida.falloDeNotaAhora) fallos++
        }
        assertTrue("fallos $fallos", fallos in 1..4)
    }

    @Test fun `tocar una tecla cuando no se oye nada da Bad y tocar la tecla del golpe da Great`() {
        val b = Banco(bpm = 120, espectro = RALO, bandasDeLosGolpes = intArrayOf(0))
        b.partida.conPortal = false
        jugarHastaEstarJugando(b)
        irAEscena(b, Escena.PRIMERA_PERSONA)
        var c = 0
        while (b.partida.modo.segundosEnElModo < 8f && c < 60 * 20) {
            b.cuadro()
            c++
        }
        var great = 0
        var bad = 0
        repeat(60 * 10) {
            b.cuadro()
            val n = b.partida.notas
            for (i in 0 until n.cantidad) {
                if (n.estado(i) == JuegoDeNotas.PENDIENTE && abs(n.tiempo(i) - b.partida.tiempoMs) < 8.0) b.partida.tocarNota(n.carril(i))
            }
            if (it % 77 == 0) b.partida.tocarNota(2)
            if (b.partida.aciertoDeNotaAhora != Acierto.NADA) great++
            if (b.partida.falloDeNotaAhora) bad++
        }
        assertTrue("great $great", great >= 10)
        assertTrue("bad $bad", bad >= 3)
    }

    @Test fun `un bombo que suena en todas las bandas pide solo la tecla de graves`() {
        val b = Banco(bpm = 120, espectro = RALO, todasLasBandas = true)
        b.partida.conPortal = false
        jugarHastaEstarJugando(b)
        irAEscena(b, Escena.PRIMERA_PERSONA)
        var vistas = 0
        repeat(60 * 15) {
            b.cuadro()
            val n = b.partida.notas
            for (i in 0 until n.cantidad) {
                assertEquals(0, n.carril(i))
                vistas++
            }
        }
        assertTrue(vistas > 0)
    }

    @Test fun `un toque unos 30 ms antes del golpe cuenta como acierto y no como Bad`() {
        val b = Banco(bpm = 120, espectro = RALO, bandasDeLosGolpes = intArrayOf(0))
        b.partida.conPortal = false
        jugarHastaEstarJugando(b)
        irAEscena(b, Escena.PRIMERA_PERSONA)
        var c = 0
        while (b.partida.modo.segundosEnElModo < 8f && c < 60 * 20) {
            b.cuadro()
            c++
        }
        var great = 0
        var bad = 0
        repeat(60 * 10) {
            b.cuadro()
            val fase = b.partida.tiempoMs % 500.0
            if (fase in 462.0..478.0) b.partida.tocarNota(0)
            if (b.partida.aciertoDeNotaAhora != Acierto.NADA) great++
            if (b.partida.falloDeNotaAhora) bad++
        }
        assertTrue("great $great", great >= 12)
        assertTrue("bad $bad", bad <= 2)
    }

    private fun cadaMs(periodo: Double, desfase: Double, t: Double): Boolean {
        val f = (t - desfase) % periodo
        return t >= desfase && f >= 0 && f < 17.0
    }

    private fun cancionOcupada(t: Double) = booleanArrayOf(cadaMs(260.0, 0.0, t), cadaMs(310.0, 50.0, t), cadaMs(170.0, 20.0, t))

    @Test fun `una tecla inactiva nunca crea notas ni castiga el toque`() {
        val b = Banco(bpm = 120, conRitmo = false, espectro = RALO, generador = { t -> booleanArrayOf(false, cadaMs(300.0, 0.0, t), false) })
        b.partida.conPortal = false
        jugarHastaEstarJugando(b)
        irAEscena(b, Escena.PRIMERA_PERSONA)
        assertEquals(2, b.partida.carrilesActivos)
        var c = 0
        while (c < 60 * 12 && b.partida.carrilesActivos == 2) {
            b.cuadro()
            esquivador(b)
            if (c % 9 == 0) assertEquals(Acierto.NADA, b.partida.tocarNota(1))
            assertEquals(0, b.partida.notas.cantidad)
            assertFalse(b.partida.falloDeNotaAhora)
            assertEquals(0, b.partida.grietas)
            c++
        }
        assertEquals(0, b.partida.notas.fallos)
    }

    @Test fun `fallar notas del piano no rompe la racha de esquivar`() {
        val b = Banco(bpm = 120)
        b.partida.conPortal = false
        jugarHastaEstarJugando(b)
        b.correr(30f) { esquivador(it) }
        val racha = b.partida.rachaActual
        assertTrue("racha $racha", racha >= 3)
        irAEscena(b, Escena.PRIMERA_PERSONA)
        val vidas = b.partida.vertices
        var c = 0
        while (c < 60 * 40 && b.partida.vertices >= vidas && b.partida.fase == FaseDePartida.JUGANDO && b.partida.modo.escena == Escena.PRIMERA_PERSONA) {
            b.cuadro()
            assertTrue(b.partida.rachaActual >= racha)
            c++
        }
        assertTrue("sin dano en ${c / 60} s", b.partida.vertices < vidas)
        assertTrue(b.partida.rachaActual >= racha)
    }

    @Test fun `no hay notas en los primeros cinco segundos del piano`() {
        val b = Banco(bpm = 120, espectro = RALO)
        b.partida.conPortal = false
        jugarHastaEstarJugando(b)
        irAEscena(b, Escena.PRIMERA_PERSONA)
        var vistas = 0
        var c = 0
        while (b.partida.modo.segundosEnElModo < 4.9f && c < 60 * 10) {
            b.cuadro()
            vistas += b.partida.notas.cantidad
            c++
        }
        assertEquals(0, vistas)
        var luego = 0
        while (b.partida.modo.segundosEnElModo < 9f && c < 60 * 20) {
            b.cuadro()
            luego += b.partida.notas.cantidad
            c++
        }
        assertTrue(luego > 0)
    }

    @Test fun `tras abrir la tecla de medios pasan cuatro segundos sin notas de medios`() {
        val b = Banco(bpm = 120, conRitmo = false, espectro = LLENO, generador = { t -> booleanArrayOf(cadaMs(500.0, 0.0, t), cadaMs(250.0, 100.0, t), false) })
        b.partida.conPortal = false
        jugarHastaEstarJugando(b)
        irAEscena(b, Escena.PRIMERA_PERSONA)
        var c = 0
        while (c < 60 * 60 && b.partida.carrilesActivos == 2 && b.partida.fase == FaseDePartida.JUGANDO) {
            b.cuadro()
            val n = b.partida.notas
            for (i in 0 until n.cantidad) if (n.estado(i) == JuegoDeNotas.PENDIENTE && abs(n.tiempo(i) - b.partida.tiempoMs) < 8.0) b.partida.tocarNota(n.carril(i))
            c++
        }
        assertEquals(3, b.partida.carrilesActivos)
        val desde = b.partida.tiempoMs
        var medios = 0
        var despues = 0
        while (b.partida.tiempoMs < desde + 8000.0 && b.partida.modo.escena == Escena.PRIMERA_PERSONA && b.partida.fase == FaseDePartida.JUGANDO) {
            b.cuadro()
            val n = b.partida.notas
            for (i in 0 until n.cantidad) if (n.carril(i) == 1) {
                if (b.partida.tiempoMs < desde + 3900.0) medios++ else despues++
            }
        }
        assertEquals(0, medios)
        assertTrue("despues $despues", despues > 0)
    }

    @Test fun `en una cancion muy ocupada el piano no pide mas de dos notas y media por segundo`() {
        val b = Banco(bpm = 120, conRitmo = false, espectro = RALO, generador = { t -> cancionOcupada(t) })
        b.partida.conPortal = false
        jugarHastaEstarJugando(b)
        irAEscena(b, Escena.PRIMERA_PERSONA)
        val vistas = HashSet<Long>()
        var c = 0
        var inicio = -1.0
        while (b.partida.modo.segundosEnElModo < 30f && b.partida.fase == FaseDePartida.JUGANDO && c < 60 * 40) {
            b.cuadro()
            val n = b.partida.notas
            for (i in 0 until n.cantidad) vistas.add(n.carril(i) * 1_000_000_000L + n.tiempo(i).toLong())
            c++
        }
        val segundos = b.partida.modo.segundosEnElModo - 5f
        val porSegundo = vistas.size / segundos
        assertTrue("notas por segundo $porSegundo", porSegundo <= 2.5f && vistas.size > 10)
    }

    private fun rasgosCalmos(c: Caracteristicas) {
        c.nivel = 0.15f
        c.flujo = 0.05f
        c.percusivo = 0.05f
        c.planitud = 0.2f
        c.centroideHz = 1500f
        c.golpes = 0
    }

    private fun rasgosFuertes(i: Int, c: Caracteristicas) {
        val golpe = i % 15 == 0
        c.nivel = 0.9f
        c.flujo = if (golpe) 0.6f else 0.35f
        c.percusivo = 0.9f
        c.planitud = 0.2f
        c.centroideHz = 3000f
        c.golpes = if (golpe) 1 else 0
    }

    private fun cancionCalma(): Pair<PerfilDeCancion, PartesDeLaCancion> {
        val perfil = PerfilDeCancion()
        val partes = PartesDeLaCancion()
        val c = Caracteristicas()
        repeat(60 * 12) {
            rasgosCalmos(c)
            perfil.avanzar(CUADRO, c)
            partes.avanzar(CUADRO, c)
        }
        assertEquals(PartesDeLaCancion.Parte.CALMA, partes.parte)
        return perfil to partes
    }

    private fun cancionClimax(): Pair<PerfilDeCancion, PartesDeLaCancion> {
        val perfil = PerfilDeCancion()
        val partes = PartesDeLaCancion()
        val c = Caracteristicas()
        repeat(60 * 10) {
            rasgosCalmos(c)
            perfil.avanzar(CUADRO, c)
            partes.avanzar(CUADRO, c)
        }
        var i = 0
        while (partes.parte != PartesDeLaCancion.Parte.CLIMAX && i < 60 * 40) {
            rasgosFuertes(i, c)
            perfil.avanzar(CUADRO, c)
            partes.avanzar(CUADRO, c)
            i++
        }
        assertEquals(PartesDeLaCancion.Parte.CLIMAX, partes.parte)
        return perfil to partes
    }

    private fun ondasEnOrbe(perfil: PerfilDeCancion?, partes: PartesDeLaCancion?): Int {
        val b = Banco(bpm = 120)
        b.partida.cancion = perfil
        b.partida.partesDeCancion = partes
        jugarHastaEstarJugando(b)
        var c = 0
        while (c < 60 * 60 && b.partida.fase == FaseDePartida.JUGANDO) {
            b.cuadro()
            esquivador(b)
            c++
        }
        return b.obstaculosPorOnda.values.sumOf { it.size }
    }

    @Test fun `sin cancion la partida se comporta como siempre`() {
        val a = ondasEnOrbe(null, null)
        val b = ondasEnOrbe(null, null)
        assertEquals(a, b)
        assertTrue(a > 5)
    }

    @Test fun `una cancion calma da menos ondas y un climax mas`() {
        val (pc, tc) = cancionCalma()
        val (pk, tk) = cancionClimax()
        val neutra = ondasEnOrbe(null, null)
        val calma = ondasEnOrbe(pc, tc)
        val climax = ondasEnOrbe(pk, tk)
        assertTrue("calma $calma neutra $neutra", calma < neutra)
        assertTrue("climax $climax neutra $neutra", climax > neutra)
        assertTrue("climax $climax calma $calma", climax > calma)
        assertTrue(climax <= neutra * 1.6)
        assertTrue(calma >= neutra * 0.5)
    }

    @Test fun `un piano que entra durante la calma conserva intro y gracia al empezar a jugar`() {
        val b = Banco(bpm = 120, espectro = RALO)
        b.partida.conPortal = false
        b.partida.modo.empezarEn(Escena.PRIMERA_PERSONA)
        var c = 0
        while (b.partida.fase != FaseDePartida.JUGANDO && c < 60 * 30) {
            b.cuadro()
            c++
        }
        assertEquals(FaseDePartida.JUGANDO, b.partida.fase)
        assertEquals(Escena.PRIMERA_PERSONA, b.partida.modo.escena)
        assertTrue(b.partida.modo.segundosEnElModo < 0.5f)
        b.cuadro()
        b.cuadro()
        assertTrue(b.partida.pistaDelPiano != 0)
    }

    private fun notasDelPiano(perfil: PerfilDeCancion?): Int {
        val b = Banco(bpm = 120, conRitmo = false, espectro = RALO, generador = { t -> booleanArrayOf(false, false, cadaMs(650.0, 0.0, t)) })
        b.partida.conPortal = false
        b.partida.cancion = perfil
        jugarHastaEstarJugando(b)
        irAEscena(b, Escena.PRIMERA_PERSONA)
        val vistas = HashSet<Long>()
        var c = 0
        while (b.partida.modo.segundosEnElModo < 40f && b.partida.fase == FaseDePartida.JUGANDO && c < 60 * 60) {
            b.cuadro()
            val n = b.partida.notas
            for (i in 0 until n.cantidad) vistas.add(n.carril(i) * 1_000_000_000L + n.tiempo(i).toLong())
            c++
        }
        return vistas.size
    }

    @Test fun `la separacion de notas del piano escala con el perfil`() {
        val (pc, _) = cancionCalma()
        val (pk, _) = cancionClimax()
        assertTrue(pk.separacionDeNotasMs() > pc.separacionDeNotasMs())
        assertTrue(pc.separacionDeNotasMs() < 480f)
        val neutro = notasDelPiano(null)
        val apretado = notasDelPiano(pc)
        assertTrue("neutro $neutro", neutro > 5)
        assertTrue("apretado $apretado neutro $neutro", apretado > neutro)
        assertTrue(apretado <= neutro * 2)
    }

    private fun apariciones(conPartes: Boolean, segundoFuerte: Double): List<Double> {
        val b = Banco(bpm = 120)
        b.partida.conPortal = true
        val perfil = PerfilDeCancion()
        val partes = PartesDeLaCancion()
        if (conPartes) {
            b.partida.cancion = null
            b.partida.partesDeCancion = partes
        }
        jugarHastaEstarJugando(b)
        val c = Caracteristicas()
        val lista = ArrayList<Double>()
        var habia = false
        var i = 0
        while (b.partida.tiempoMs < 60000.0 && b.partida.fase == FaseDePartida.JUGANDO && b.partida.modo.escena == Escena.ORBE) {
            if (b.partida.tiempoMs < segundoFuerte * 1000.0) rasgosCalmos(c) else rasgosFuertes(i, c)
            perfil.avanzar(CUADRO, c)
            partes.avanzar(CUADRO, c)
            b.cuadro()
            esquivador(b)
            val p = b.partida
            if (p.hayPortal && !habia) lista.add(p.tiempoMs)
            habia = p.hayPortal
            if (p.hayPortal && p.xDelPortal() - MundoLateral.X_JUGADOR < 0.25f) p.mover(if (p.yDelPortal > 0.5f) 0.1f else 0.9f)
            i++
        }
        return lista
    }

    @Test fun `el portal sale antes cuando la cancion sube al climax`() {
        val sin = apariciones(false, 24.0)
        val con = apariciones(true, 24.0)
        assertTrue(sin.size >= 2 && con.size >= 2)
        assertEquals(sin[0], con[0], 1e-6)
        assertTrue("sin $sin con $con", con[1] < sin[1] - 1000.0)
    }

    private class ResultadoDePatron(val fallos: Int, val aciertos: Int, val aciertosEnAgudos: Int, val rachaMaxima: Int, val carriles: Int, val momentos: String = "")

    private fun probarPatron(
        ciclo: Double,
        golpes: List<Pair<Int, Double>>,
        toques: List<Pair<Int, Double>>,
        segundosMax: Float,
        esperaSeg: Float,
        retraso: Double = 0.0,
    ): ResultadoDePatron {
        val b = Banco(bpm = 120, conRitmo = false, espectro = RALO, generador = { t -> BooleanArray(3) { k -> golpes.any { it.first == k && t >= it.second && (t - it.second) % ciclo < 15.0 } } })
        b.partida.conPortal = false
        b.partida.retrasoMs = retraso
        jugarHastaEstarJugando(b)
        irAEscena(b, Escena.PRIMERA_PERSONA)
        var fallos = 0
        var aciertos = 0
        var agudos = 0
        var racha = 0
        var momentos = ""
        while (b.partida.modo.segundosEnElModo < segundosMax && b.partida.fase == FaseDePartida.JUGANDO) {
            b.cuadro()
            if (b.partida.modo.segundosEnElModo >= esperaSeg) {
                for ((carril, desfase) in toques) {
                    val fase = b.partida.tiempoMs - desfase
                    if (fase >= 0 && fase % ciclo < 16.6) b.partida.tocarNota(carril)
                }
            }
            if (b.partida.falloDeNotaAhora) { fallos++; momentos += " ${b.partida.modo.segundosEnElModo}/${b.partida.carrilDelFalloAhora}" }
            if (b.partida.aciertoDeNotaAhora != Acierto.NADA) {
                aciertos++
                if (b.partida.carrilDelAciertoAhora == 2) agudos++
            }
            racha = max(racha, b.partida.notas.racha)
        }
        return ResultadoDePatron(fallos, aciertos, agudos, racha, b.partida.carrilesActivos, momentos)
    }

    @Test fun `tocar cada bombo rapido no frena la racha y abre la tecla de medios`() {
        val r = probarPatron(400.0, listOf(0 to 0.0), listOf(0 to 20.0), 40f, 0f)
        assertEquals("racha ${r.rachaMaxima}", 3, r.carriles)
    }

    @Test fun `un agudo desalojado por un bombo cercano se perdona al tocarlo`() {
        val r = probarPatron(2000.0, listOf(2 to 0.0, 0 to 100.0), listOf(2 to 110.0, 0 to 210.0), 20f, 5.3f)
        assertEquals(r.momentos, 0, r.fallos)
        assertTrue("aciertos ${r.aciertos}", r.aciertos >= 3)
    }

    @Test fun `un agudo pegado a un bombo se perdona al tocar las dos teclas`() {
        val r = probarPatron(2000.0, listOf(0 to 0.0, 2 to 50.0), listOf(0 to 110.0, 2 to 160.0), 20f, 5.3f)
        assertEquals(r.momentos, 0, r.fallos)
        assertTrue("aciertos ${r.aciertos}", r.aciertos >= 3)
    }

    @Test fun `con retraso de salida el toque tardio sobre un golpe desechado no da Bad`() {
        val r = probarPatron(2000.0, listOf(0 to 0.0, 0 to 400.0), listOf(0 to 330.0, 0 to 730.0), 13f, 5.3f, retraso = 200.0)
        assertEquals(r.momentos, 0, r.fallos)
        assertTrue("aciertos ${r.aciertos}", r.aciertos >= 3)
    }

    @Test fun `los golpes de los cinco segundos tranquilos del piano se perdonan al tocarlos`() {
        val r = probarPatron(1000.0, listOf(0 to 0.0), listOf(0 to 100.0), 4.8f, 0.2f)
        assertEquals(r.momentos, 0, r.fallos)
    }

    @Test fun `un bombo rechazado por la regla de una tecla no desaloja al agudo pendiente`() {
        val r = probarPatron(3000.0, listOf(0 to 0.0, 2 to 500.0, 0 to 550.0), listOf(0 to 110.0, 2 to 610.0, 0 to 660.0), 13f, 4f)
        assertTrue("agudos ${r.aciertosEnAgudos}", r.aciertosEnAgudos >= 2)
        assertEquals(r.momentos, 0, r.fallos)
    }

    @Test fun `un parpadeo corto del sonido sostenido no bloquea la retencion`() {
        val espectro = FloatArray(DetectorDeGolpes.PUNTOS_DE_ESPECTRO) { 1f }
        val b = Banco(bpm = 120, conRitmo = false, espectro = espectro)
        b.partida.conPortal = false
        jugarHastaEstarJugando(b)
        irAEscena(b, Escena.PRIMERA_PERSONA)
        var parpadeado = false
        var grande = -1f
        while (b.partida.modo.segundosEnElModo < 9f && grande < 0f && b.partida.fase == FaseDePartida.JUGANDO) {
            val parpadeo = !parpadeado && b.partida.modo.segundosEnElModo >= 5.4f
            if (parpadeo) parpadeado = true
            val guardado = espectro.copyOf()
            if (parpadeo) espectro.fill(0f)
            b.partida.teclaAbajo(0, true)
            b.partida.teclaAbajo(2, true)
            b.cuadro()
            if (parpadeo) guardado.copyInto(espectro)
            if (b.partida.aciertoDeNotaAhora != Acierto.NADA) grande = b.partida.modo.segundosEnElModo
        }
        assertTrue("grande $grande", grande in 0f..7.3f)
    }

    @Test fun `al entrar el modo inicial respeta la memoria guardada y la anota`() {
        repeat(40) {
            val b = Banco()
            val guardados = ArrayList<String>()
            b.partida.alCambiarElHistorial = { guardados.add(it) }
            b.partida.entrar("123")
            val e = b.partida.modo.escena
            assertTrue(e == Escena.ORBE || e == Escena.MONIGOTE)
            assertEquals(1, guardados.size)
            assertTrue(guardados[0].endsWith("12"))
            assertTrue(guardados[0][0] == '0' || guardados[0][0] == '4')
        }
    }

    @Test fun `al entrar con memoria vacia o rota arranca en cualquiera de los cinco`() {
        val vistos = HashSet<String>()
        repeat(200) {
            val b = Banco()
            b.partida.entrar(if (it % 2 == 0) null else "zz")
            vistos.add(b.partida.modo.escena.name + b.partida.nave)
        }
        assertEquals(5, vistos.size)
    }

    @Test fun `reintentar tras perder se queda en el mismo modo y no cuenta en la memoria`() {
        repeat(20) {
            val b = Banco()
            val guardados = ArrayList<String>()
            b.partida.alCambiarElHistorial = { guardados.add(it) }
            b.partida.entrar("---")
            val escena = b.partida.modo.escena
            val nave = b.partida.nave
            repeat(3) {
                b.partida.reiniciar()
                b.correr(1f, ::esquivador)
                assertEquals(escena, b.partida.modo.escena)
                assertEquals(nave, b.partida.nave)
                assertFalse(b.partida.modo.transitando)
            }
            assertEquals(1, guardados.size)
        }
    }

    @Test fun `los cambios por portal nunca repiten uno de los tres ultimos modos`() {
        val b = Banco(bpm = 120)
        b.partida.conPortal = true
        val guardados = ArrayList<String>()
        b.partida.alCambiarElHistorial = { guardados.add(it) }
        b.partida.entrar("---")
        jugarHastaEstarJugando(b)
        var cambios = 0
        var cuadros = 0
        var ultimo = 0
        val forzados = HashSet<Int>()
        while (cambios < 10 && cuadros < 60 * 60 * 30) {
            b.cuadro()
            esquivador(b)
            cuadros++
            if (cuadros - ultimo > 60 * 60 && b.partida.modo.escena != Escena.ORBE && !b.partida.modo.transitando) {
                forzados.add(guardados.size)
                b.partida.modo.pedirCambio(Escena.ORBE)
                b.partida.modo.comenzarCambio()
                b.cuadro()
                ultimo = cuadros
            }
            if (b.partida.fase == FaseDePartida.TERMINADA) {
                b.partida.reiniciar()
                jugarHastaEstarJugando(b)
            }
            if (b.partida.hayPortal && b.partida.modo.segundosEnElModo > 1f && !b.partida.modo.transitando && !b.partida.modo.pendiente) {
                val antes = guardados.size
                b.partida.irAlDestinoDelPortal()
                if (b.partida.modo.pendiente) b.partida.modo.comenzarCambio()
                var c = 0
                while ((b.partida.modo.transitando || guardados.size == antes) && c < 60 * 4) {
                    b.cuadro()
                    esquivador(b)
                    if (b.partida.fase == FaseDePartida.TERMINADA) break
                    c++
                }
                if (guardados.size > antes) {
                    cambios++
                    ultimo = cuadros
                }
            }
        }
        assertTrue("cambios=$cambios hist=$guardados", cambios >= 8)
        for (i in 1 until guardados.size) {
            if (i in forzados) continue
            val nuevo = guardados[i][0]
            val previos = guardados[i - 1]
            assertFalse("$nuevo en $previos i=$i forz=$forzados hist=$guardados", previos.indexOf(nuevo) >= 0)
        }
    }
    private fun jugarPianoConDemora(demoraMs: Double, retrasoMs: Double = 0.0, segundos: Float = 30f): Banco {
        val b = Banco(bpm = 120)
        jugarHastaEstarJugando(b)
        irAEscena(b, Escena.PRIMERA_PERSONA)
        b.partida.notasQueCaen = false
        b.partida.retrasoMs = retrasoMs
        val vistas = HashMap<Long, Double>()
        b.correr(segundos) { banco ->
            esquivador(banco)
            val n = banco.partida.notas
            for (i in 0 until n.cantidad) {
                if (n.estado(i) != JuegoDeNotas.PENDIENTE) continue
                val clave = n.carril(i) * 10_000_000L + (n.tiempo(i) * 10).toLong()
                val vista = vistas.getOrPut(clave) { banco.partida.tiempoMs }
                if (banco.partida.tiempoMs - vista >= demoraMs) banco.partida.tocarNota(n.carril(i))
            }
        }
        return b
    }

    @Test fun `un toque rapido sobre una nota pedida da puntos extra de reflejo`() {
        val b = jugarPianoConDemora(130.0)
        val r = b.partida.reflejo
        assertTrue("cantidad ${r.cantidad}", r.cantidad >= 8)
        assertEquals(r.cantidad * ReflejoDelPiano.BONO_RAPIDO, r.puntosExtra)
        assertTrue("promedio ${r.promedioMs}", r.promedioMs in 120.0..160.0)
        assertTrue(b.partida.puntos >= r.puntosExtra)
    }

    @Test fun `un toque lento pero a tiempo da menos extra que uno rapido`() {
        val rapido = jugarPianoConDemora(130.0).partida.reflejo
        val lento = jugarPianoConDemora(320.0).partida.reflejo
        assertTrue(lento.cantidad >= 8)
        assertEquals(lento.cantidad * ReflejoDelPiano.BONO_NORMAL, lento.puntosExtra)
        assertTrue(rapido.puntosExtra / rapido.cantidad > lento.puntosExtra / lento.cantidad)
    }

    @Test fun `un toque demasiado tarde no acierta y no da nada`() {
        val b = jugarPianoConDemora(420.0)
        assertEquals(0, b.partida.notas.aciertos)
        assertEquals(0, b.partida.reflejo.cantidad)
        assertEquals(0, b.partida.reflejo.puntosExtra)
    }

    @Test fun `un toque que se adelanta a la nota acierta pero no da extra`() {
        val b = jugarPianoConDemora(100.0, retrasoMs = 200.0)
        assertTrue(b.partida.notas.aciertos >= 8)
        assertEquals(0, b.partida.reflejo.cantidad)
        assertEquals(0, b.partida.reflejo.puntosExtra)
    }

    @Test fun `la latencia de salida se descuenta de la reaccion`() {
        val b = jugarPianoConDemora(330.0, retrasoMs = 200.0)
        val r = b.partida.reflejo
        assertTrue(r.cantidad >= 8)
        assertTrue("promedio ${r.promedioMs}", r.promedioMs in 110.0..150.0)
        assertEquals(r.cantidad * ReflejoDelPiano.BONO_RAPIDO, r.puntosExtra)
    }

    @Test fun `tocar al azar teclas sin nota pedida no da extra de reflejo`() {
        val b = Banco(bpm = 120)
        jugarHastaEstarJugando(b)
        irAEscena(b, Escena.PRIMERA_PERSONA)
        var toques = 0
        b.correr(30f) { banco ->
            esquivador(banco)
            if (banco.cuadros % 4 != 0) return@correr
            val n = banco.partida.notas
            val carril = (banco.cuadros / 4) % 3
            var pendiente = false
            for (i in 0 until n.cantidad) if (n.estado(i) == JuegoDeNotas.PENDIENTE && n.carril(i) == carril) pendiente = true
            if (!pendiente) {
                banco.partida.tocarNota(carril)
                toques++
            }
        }
        assertTrue("toques $toques", toques >= 50)
        assertEquals(0, b.partida.reflejo.cantidad)
        assertEquals(0, b.partida.reflejo.puntosExtra)
    }

    @Test fun `dos aciertos en un cuadro dan cada uno su bono en su carril`() {
        val b = Banco(bpm = 120)
        jugarHastaEstarJugando(b)
        irAEscena(b, Escena.PRIMERA_PERSONA)
        val ahora = b.partida.tiempoMs
        assertTrue(b.partida.notas.agregar(0, ahora + 100.0, 100.0, ahora - 100.0))
        assertTrue(b.partida.notas.agregar(2, ahora + 100.0, 100.0, ahora - 200.0))
        assertNotEquals(Acierto.NADA, b.partida.tocarNota(0))
        assertNotEquals(Acierto.NADA, b.partida.tocarNota(2))
        b.cuadro()
        val a = b.partida.bonoDeReflejoAhora
        assertEquals(ReflejoDelPiano.BONO_RAPIDO, a[0])
        assertEquals(ReflejoDelPiano.BONO_BUENO, a[2])
        assertEquals(0, a[1])
        b.cuadro()
        assertEquals(0, a[0])
        assertEquals(0, a[2])
    }

    @Test fun `reiniciar borra el reflejo`() {
        val b = jugarPianoConDemora(130.0)
        assertTrue(b.partida.reflejo.cantidad > 0)
        b.partida.reiniciar()
        assertEquals(0, b.partida.reflejo.cantidad)
        assertEquals(0, b.partida.reflejo.puntosExtra)
    }

    @Test fun `en silencio un toque del piano no acierta ni puntua ni cura`() {
        val b = Banco(bpm = 120)
        jugarHastaEstarJugando(b)
        irAEscena(b, Escena.PRIMERA_PERSONA)
        var carril = -1
        var c = 0
        while (carril < 0 && c < 60 * 40) {
            b.cuadro()
            esquivador(b)
            val n = b.partida.notas
            for (i in 0 until n.cantidad) {
                if (n.estado(i) == JuegoDeNotas.PENDIENTE && abs(n.tiempo(i) - b.partida.tiempoMs) < 100.0) carril = n.carril(i)
            }
            c++
        }
        assertTrue(carril >= 0)
        repeat(3) { b.cuadro(activo = false) }
        val aciertos = b.partida.notas.aciertos
        val puntos = b.partida.puntos
        val salud = b.partida.salud
        val racha = b.partida.notas.racha
        val pendientes = (0 until b.partida.notas.cantidad).count { b.partida.notas.estado(it) == JuegoDeNotas.PENDIENTE }
        for (k in 0 until 3) assertEquals(Acierto.NADA, b.partida.tocarNota(k))
        assertEquals(pendientes, (0 until b.partida.notas.cantidad).count { b.partida.notas.estado(it) == JuegoDeNotas.PENDIENTE })
        assertEquals(aciertos, b.partida.notas.aciertos)
        assertEquals(puntos, b.partida.puntos)
        assertEquals(salud, b.partida.salud, 0f)
        assertEquals(racha, b.partida.notas.racha)
        b.cuadro(activo = false)
        assertEquals(Acierto.NADA, b.partida.aciertoDeNotaAhora)
        assertEquals(-1, b.partida.carrilDelAciertoAhora)
    }

    @Test fun `entrar con un modo elegido arranca en el y con el modo fijo`() {
        val escenas = mapOf(
            ColaDeModos.ORBE to Escena.ORBE, ColaDeModos.PIANO to Escena.PRIMERA_PERSONA, ColaDeModos.OLA to Escena.OLA,
            ColaDeModos.NAVE to Escena.OLA, ColaDeModos.MONIGOTE to Escena.MONIGOTE,
        )
        for ((m, e) in escenas) repeat(10) {
            val b = Banco()
            val guardados = ArrayList<String>()
            b.partida.alCambiarElHistorial = { guardados.add(it) }
            b.partida.entrar("0123", m)
            assertEquals(e, b.partida.modo.escena)
            assertEquals(m == ColaDeModos.NAVE, b.partida.nave)
            assertEquals(m, b.partida.modoParaRecord)
            assertTrue(b.partida.modoFijo)
            assertEquals(1, guardados.size)
            assertEquals(('0' + m), guardados[0][0])
        }
    }

    @Test fun `entrar sin eleccion sigue siendo al azar y sin modo fijo`() {
        repeat(20) {
            val b = Banco()
            b.partida.entrar("---", Partida.SIN_ELECCION)
            assertFalse(b.partida.modoFijo)
        }
    }

    @Test fun `aplicar la eleccion al repetir conserva el modo aunque se haya soltado el candado`() {
        val b = Banco()
        b.partida.entrar(null, ColaDeModos.PIANO)
        b.partida.alternarModoFijo()
        assertFalse(b.partida.modoFijo)
        b.partida.reiniciar()
        b.partida.aplicarEleccion(ColaDeModos.PIANO)
        assertEquals(Escena.PRIMERA_PERSONA, b.partida.modo.escena)
        assertTrue(b.partida.modoFijo)
        b.correr(5f, ::esquivador)
        assertEquals(Escena.PRIMERA_PERSONA, b.partida.modo.escena)
    }

    @Test fun `el candado del jugador sobrevive a elegir un modo y despues al azar`() {
        val b = Banco()
        b.partida.entrar(null, Partida.SIN_ELECCION)
        b.partida.alternarModoFijo()
        assertTrue(b.partida.modoFijo)
        b.partida.aplicarEleccion(ColaDeModos.PIANO)
        b.partida.aplicarEleccion(Partida.SIN_ELECCION)
        assertTrue(b.partida.modoFijo)
    }

    @Test fun `si el jugador vuelve a poner el candado sobre una eleccion es suyo`() {
        val b = Banco()
        b.partida.entrar(null, ColaDeModos.OLA)
        b.partida.alternarModoFijo()
        b.partida.alternarModoFijo()
        assertTrue(b.partida.modoFijo)
        b.partida.aplicarEleccion(Partida.SIN_ELECCION)
        assertTrue(b.partida.modoFijo)
    }

    @Test fun `cambiar de una eleccion a al azar suelta el modo fijo pero no el que puso el jugador`() {
        val b = Banco()
        b.partida.entrar(null, ColaDeModos.OLA)
        b.partida.aplicarEleccion(Partida.SIN_ELECCION)
        assertFalse(b.partida.modoFijo)
        b.partida.alternarModoFijo()
        assertTrue(b.partida.modoFijo)
        b.partida.aplicarEleccion(Partida.SIN_ELECCION)
        assertTrue(b.partida.modoFijo)
    }
}
