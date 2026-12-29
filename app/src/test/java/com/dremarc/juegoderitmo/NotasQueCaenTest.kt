package com.dremarc.juegoderitmo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

internal const val DT = 1f / 60f
internal val ESPECTRO = FloatArray(DetectorDeGolpes.PUNTOS_DE_ESPECTRO) { 0.5f }

internal class AlmacenEnMemoria : AlmacenDeBytes {
    var datos: ByteArray? = null
    var escrituras = 0
    override fun leer(): ByteArray? = datos
    override fun escribir(datos: ByteArray): Boolean {
        this.datos = datos.copyOf()
        escrituras++
        return true
    }
}

internal class PuenteFalso : PuenteConLaApp {
    val pistasVistas = HashSet<String>()
    override fun pistaVista(clave: String) = clave in pistasVistas
    override fun marcarPistaVista(clave: String) {
        pistasVistas.add(clave)
    }
    override val tienePermiso = true
    override val permisoDenegado = false
    override val oidoDisponible = true
    override val versionActual = "t"
    override val estadoDeActualizacion: EstadoDeActualizacion = EstadoDeActualizacion.Nada
    override val avisoDeActualizacion = ""
    override val latenciaDeSalidaMs = 100
    override var etiquetaDeSincronia = ""
    var fijadas = ArrayList<Int>()
    var vibraciones = 0
    var alPausar: (() -> Unit)? = null
    override fun fijarSincronia(ms: Int) {
        fijadas.add(ms)
    }
    override fun vibrar(ms: Int) {
        vibraciones++
    }
    override fun registrarAlPausar(accion: () -> Unit) {
        alPausar = accion
    }
    override fun pedirPermiso() {}
    override fun abrirAjustes() {}
    override fun reintentarOido() {}
    override fun buscarActualizacion() {}
    override fun descargar() {}
    override fun instalar() {}
    override fun alEmpezarAJugar() {}
    override fun controlDeMusica(boton: Int) {}
    override fun ajustarSincronia(deltaMs: Int) {}
}

internal class Escena2(
    val periodoMs: Double = 500.0,
    val retraso: Double = 0.0,
    val almacen: AlmacenEnMemoria = AlmacenEnMemoria(),
    val titulo: String = "Cancion",
    val duracionMs: Long = 120_000L,
    val inicioDeCancionMs: Double = 0.0,
    val irregular: Boolean = false,
    val espectro: FloatArray = ESPECTRO,
) {
    val mundo = MundoLateral()
    val partida = Partida(mundo).also {
        it.conPortal = false
        it.retrasoMs = retraso
        it.modo.empezarEn(Escena.PRIMERA_PERSONA)
    }
    val memoria = MemoriaDeLaCancion({ MemoriaDeCanciones(almacen) }, { it.run() })
    private val golpes = BooleanArray(3)
    var posicion = inicioDeCancionMs
    private var siguiente = if (inicioDeCancionMs % periodoMs == 0.0) inicioDeCancionMs else (Math.floor(inicioDeCancionMs / periodoMs) + 1) * periodoMs
    private var azar = 12345
    var golpesActivos = true
    var activo = true
    var conMemoria = false
    var toques = 0
    var ultimoToque = -1e9
    var tocando = true
    var tocarFallidas = false
    var separacionDeToqueMs = 250.0
    var mejorFuente = 0
    var bandaDeGolpes = 0
    var segundaBanda = -1
    var desfaseDeSegundaBanda = 250.0
    private var siguienteDeSegunda = 0.0
    var notasVistas = 0
    var vistoFallida = false
    var falloDeNota = 0
    val hora get() = partida.tiempoMs

    init {
        partida.guardadas = memoria
    }

    private fun proximo(): Double {
        if (!irregular) return periodoMs
        azar = azar * 1103515245 + 12345
        return 280.0 + ((azar ushr 8) % 900)
    }

    fun cuadro() {
        posicion += 1000.0 * DT
        var golpe = false
        golpes.fill(false)
        if (posicion >= siguiente) {
            if (golpesActivos && activo) {
                golpes[bandaDeGolpes] = true
                golpe = true
            }
            siguiente += proximo()
        }
        if (segundaBanda >= 0 && activo && golpesActivos) {
            if (siguienteDeSegunda == 0.0) siguienteDeSegunda = Math.ceil(posicion / periodoMs) * periodoMs + desfaseDeSegundaBanda
            if (posicion >= siguienteDeSegunda) {
                golpes[segundaBanda] = true
                golpe = true
                siguienteDeSegunda += periodoMs
            }
        }
        mundo.avanzar(DT, activo, 40f, espectro[0], espectro[espectro.size - 1] - 0.04f, espectro, golpe, 0.7f)
        partida.posicionDeLaCancionMs = if (conMemoria) posicion.toLong() else -1L
        partida.avanzar(DT, activo, if (golpe) 1f else 0f, golpe, espectro, 0f, golpe && bandaDeGolpes == 0, golpes)
        if (conMemoria) {
            val ficha = FichaDeMusica(titulo, "Artista", "App", duracionMs, posicion.toLong(), true)
            memoria.avanzar(ficha, posicion.toLong(), true, true, 0f, golpes, true, hora)
        }
        if (partida.falloDeNotaAhora) falloDeNota++
        if (partida.fuenteDeLasCaidas > mejorFuente) mejorFuente = partida.fuenteDeLasCaidas
        if (partida.cantidadDeNotasCayendo > 0) notasVistas++
        for (i in 0 until partida.cantidadDeNotasCayendo) {
            if (partida.estadoDeNotaCayendo(i) == NotaPredicha.FALLIDA) vistoFallida = true
            if (tocando && partida.progresoDeNotaCayendo(i) >= 0.995f && (tocarFallidas || partida.estadoDeNotaCayendo(i) != NotaPredicha.FALLIDA) &&
                hora - ultimoToque > separacionDeToqueMs
            ) {
                ultimoToque = hora
                toques++
                partida.tocarNota(partida.teclaDeNotaCayendo(i))
            }
        }
    }

    fun reanudarDesfasado(desfaseMs: Double) {
        activo = true
        siguiente = (Math.floor(posicion / periodoMs) + 1) * periodoMs + desfaseMs
    }

    fun correr(segundos: Float) {
        repeat((segundos * 60).toInt()) { cuadro() }
    }

    fun hastaJugando() {
        var c = 0
        while (partida.fase != FaseDePartida.JUGANDO && c < 60 * 30) {
            cuadro()
            c++
        }
        assertEquals(FaseDePartida.JUGANDO, partida.fase)
    }
}

class NotasQueCaenTest {
    @Test fun `un ritmo estable en el piano hace caer notas en la tecla guia`() {
        val e = Escena2()
        e.tocando = false
        e.hastaJugando()
        assertTrue(e.partida.modo.enPrimeraPersona)
        var teclasOk = true
        var maximo = 0
        var anterior = -1f
        var monotona = true
        e.correr(25f)
        repeat(60 * 10) {
            e.cuadro()
            val n = e.partida.cantidadDeNotasCayendo
            if (n > maximo) maximo = n
            for (i in 0 until n) {
                if (e.partida.teclaDeNotaCayendo(i) != 0) teclasOk = false
                val p = e.partida.progresoDeNotaCayendo(i)
                assertTrue(p in 0f..1f)
            }
            if (n == 1) {
                val p = e.partida.progresoDeNotaCayendo(0)
                if (anterior >= 0f && p < anterior - 0.5f) anterior = -1f else if (anterior >= 0f && p < anterior) monotona = false
                anterior = p
            } else {
                anterior = -1f
            }
        }
        assertTrue("maximo $maximo", maximo >= 1)
        assertTrue(teclasOk)
        assertTrue(monotona)
        assertEquals(Partida.FUENTE_PREDICHAS, e.partida.fuenteDeLasCaidas)
        assertTrue(e.partida.caidas.emitidas >= 10)
        assertTrue(e.partida.factorDeCaida in 0.8f..1.25f)
    }

    @Test fun `un toque en el objetivo de una nota que cae es Great y no da reflejo`() {
        val e = Escena2()
        e.hastaJugando()
        e.correr(20f)
        assertTrue("toques ${e.toques}", e.toques >= 8)
        assertTrue("aciertos ${e.partida.notas.aciertos}", e.partida.notas.aciertos >= 8)
        assertEquals(0, e.partida.notas.fallos)
        assertEquals(0, e.partida.grietas)
        assertEquals(0, e.partida.reflejo.cantidad)
        assertTrue(e.partida.puntos > 0)
        assertTrue(e.partida.notas.racha >= 8)
    }

    @Test fun `la latencia de salida no desplaza el objetivo del toque`() {
        val e = Escena2(retraso = 150.0)
        e.hastaJugando()
        e.correr(20f)
        assertTrue("aciertos ${e.partida.notas.aciertos}", e.partida.notas.aciertos >= 8)
        assertEquals(0, e.partida.notas.fallos)
    }

    @Test fun `una nota confirmada que no se toca cuenta como fallo y hace destello`() {
        val e = Escena2()
        e.tocando = false
        e.hastaJugando()
        var destellos = 0
        repeat(60 * 25) {
            e.cuadro()
            destellos += e.partida.cantidadDeDestellos
        }
        assertTrue("destellos $destellos", destellos >= 10)
        assertTrue("fallos ${e.partida.notas.fallos}", e.partida.notas.fallos >= 8)
    }

    @Test fun `un toque suelto sin nota es Bad como antes`() {
        val e = Escena2()
        e.tocando = false
        e.hastaJugando()
        e.correr(12f)
        var bad = false
        e.partida.tocarNota(2)
        repeat(30) {
            e.cuadro()
            if (e.partida.falloDeNotaAhora && e.partida.carrilDelFalloAhora == 2) bad = true
        }
        assertTrue(bad)
    }

    @Test fun `una nota que falla porque el ritmo se corta se apaga sin castigo`() {
        val e = Escena2()
        e.hastaJugando()
        e.correr(20f)
        e.golpesActivos = false
        e.tocando = false
        e.correr(1.5f)
        val fallosAntes = e.partida.notas.fallos
        val vidaAntes = e.partida.vertices
        e.correr(3f)
        assertTrue("falladas ${e.partida.caidas.falladas}", e.partida.caidas.falladas >= 1)
        assertTrue(e.vistoFallida)
        assertEquals(fallosAntes, e.partida.notas.fallos)
        assertEquals(vidaAntes, e.partida.vertices)
    }

    @Test fun `sin ritmo claro no caen notas y se piden de oido como siempre`() {
        val e = Escena2(irregular = true)
        e.tocando = false
        e.hastaJugando()
        var deOido = 0
        repeat(60 * 25) {
            e.cuadro()
            deOido = maxOf(deOido, e.partida.notas.cantidad)
        }
        assertEquals(0, e.notasVistas)
        assertTrue("deOido $deOido", deOido >= 1)
        assertEquals(0, e.partida.cantidadDeNotasCayendo)
    }

    @Test fun `una nota pedida de oido sigue dando el bono de reflejo`() {
        val e = Escena2(irregular = true)
        e.tocando = false
        e.hastaJugando()
        var tocadas = 0
        val vistas = HashMap<Long, Double>()
        repeat(60 * 25) {
            e.cuadro()
            val n = e.partida.notas
            for (i in 0 until n.cantidad) {
                if (n.estado(i) != JuegoDeNotas.PENDIENTE) continue
                val clave = n.carril(i) * 10_000_000L + (n.tiempo(i) * 10).toLong()
                val vista = vistas.getOrPut(clave) { e.partida.tiempoMs }
                if (e.partida.tiempoMs - vista >= 130.0 && e.partida.tocarNota(n.carril(i)) != Acierto.NADA) tocadas++
            }
        }
        assertTrue("tocadas $tocadas", tocadas >= 3)
        assertTrue(e.partida.reflejo.cantidad >= 1)
    }

    @Test fun `la primera vez graba y la segunda usa las notas guardadas aunque no se oigan`() {
        val almacen = AlmacenEnMemoria()
        val primera = Escena2(almacen = almacen)
        primera.conMemoria = true
        primera.tocando = false
        primera.correr(70f)
        assertEquals(0, almacen.escrituras)
        assertEquals(MemoriaDeLaCancion.GRABANDO, primera.memoria.estado)
        primera.memoria.alPausar()
        assertEquals(1, almacen.escrituras)
        val guardada = MemoriaDeCanciones(almacen).get(MemoriaDeCanciones.clave("Cancion", "Artista"), 120_000L)
        assertNotNull(guardada)
        assertTrue(guardada!!.cantidad >= 100)

        val segunda = Escena2(almacen = almacen, inicioDeCancionMs = 0.0)
        segunda.conMemoria = true
        segunda.hastaJugando()
        segunda.correr(15f)
        assertEquals(MemoriaDeLaCancion.USANDO, segunda.memoria.estado)
        assertTrue(segunda.memoria.confianza >= 0.4f)
        segunda.golpesActivos = false
        segunda.tocando = false
        var desdeGuardadas = 0
        repeat(60 * 6) {
            segunda.cuadro()
            if (segunda.partida.fuenteDeLasCaidas == Partida.FUENTE_GUARDADAS && segunda.partida.cantidadDeNotasCayendo > 0) desdeGuardadas++
        }
        assertTrue("desdeGuardadas $desdeGuardadas", desdeGuardadas >= 60)
    }

    @Test fun `con las notas guardadas un toque en su hora es Great`() {
        val almacen = AlmacenEnMemoria()
        val primera = Escena2(almacen = almacen)
        primera.conMemoria = true
        primera.tocando = false
        primera.correr(70f)
        primera.memoria.alPausar()
        val segunda = Escena2(almacen = almacen, retraso = 80.0)
        segunda.conMemoria = true
        segunda.hastaJugando()
        segunda.correr(15f)
        assertEquals(MemoriaDeLaCancion.USANDO, segunda.memoria.estado)
        segunda.golpesActivos = false
        val antes = segunda.partida.notas.aciertos
        val fallosAntes = segunda.partida.notas.fallos
        segunda.correr(8f)
        assertTrue("aciertos ${segunda.partida.notas.aciertos - antes}", segunda.partida.notas.aciertos - antes >= 5)
        assertEquals(fallosAntes, segunda.partida.notas.fallos)
    }

    @Test fun `si la cancion no coincide la confianza es baja y se vuelve a las predicciones`() {
        val almacen = AlmacenEnMemoria()
        val primera = Escena2(almacen = almacen)
        primera.conMemoria = true
        primera.tocando = false
        primera.correr(70f)
        primera.memoria.alPausar()
        val otra = Escena2(almacen = almacen, periodoMs = 430.0)
        otra.conMemoria = true
        otra.tocando = false
        otra.hastaJugando()
        otra.correr(20f)
        assertTrue("confianza ${otra.memoria.confianza}", otra.memoria.confianza < MemoriaDeLaCancion.UMBRAL_DE_CONFIANZA)
        assertFalse(otra.memoria.activa)
        assertEquals(Partida.FUENTE_PREDICHAS, otra.partida.fuenteDeLasCaidas)
        assertTrue(otra.notasVistas > 0)
    }

    @Test fun `con poca cobertura o pocas notas no se guarda nada`() {
        val almacen = AlmacenEnMemoria()
        val corta = Escena2(almacen = almacen)
        corta.conMemoria = true
        corta.tocando = false
        corta.correr(20f)
        corta.memoria.alPausar()
        assertEquals(0, almacen.escrituras)
        val pocas = Escena2(almacen = almacen, periodoMs = 4000.0, duracionMs = 60_000L)
        pocas.conMemoria = true
        pocas.tocando = false
        pocas.correr(58f)
        pocas.memoria.alPausar()
        assertTrue(almacen.escrituras <= 1)
        assertEquals(0, MemoriaDeCanciones(almacen).instantanea().escuchas.sum())
    }

    @Test fun `sin acceso a la musica no se graba ni se reconoce`() {
        val almacen = AlmacenEnMemoria()
        val m = MemoriaDeLaCancion({ MemoriaDeCanciones(almacen) }, { it.run() })
        val golpes = BooleanArray(3)
        for (i in 0 until 60 * 70) {
            val pos = (i * 1000L) / 60
            golpes[0] = i % 30 == 0
            m.avanzar(FichaDeMusica("Cancion", "Artista", "App", 120_000L, pos, true), pos, false, true, 0f, golpes, true, i * 16.7)
        }
        m.alPausar()
        assertEquals(MemoriaDeLaCancion.SIN_MEMORIA, m.estado)
        assertEquals(0, almacen.escrituras)
    }

    @Test fun `al cambiar de cancion se guarda la anterior`() {
        val almacen = AlmacenEnMemoria()
        val m = MemoriaDeLaCancion({ MemoriaDeCanciones(almacen) }, { it.run() })
        val golpes = BooleanArray(3)
        for (i in 0 until 60 * 70) {
            val pos = (i * 1000L) / 60
            golpes[0] = i % 30 == 0
            m.avanzar(FichaDeMusica("Uno", "A", "App", 120_000L, pos, true), pos, true, true, 0f, golpes, true, i * 16.7)
        }
        assertEquals(0, almacen.escrituras)
        golpes[0] = false
        m.avanzar(FichaDeMusica("Dos", "A", "App", 100_000L, 0L, true), 0L, true, true, 0f, golpes, true, 99999.0)
        assertEquals(1, almacen.escrituras)
        assertNotNull(MemoriaDeCanciones(almacen).get(MemoriaDeCanciones.clave("Uno", "A"), 120_000L))
    }

    private fun conPuente(): Pair<Escena2, PuenteFalso> {
        val e = Escena2()
        val p = PuenteFalso()
        e.partida.puente = p
        return e to p
    }

    private fun calibrar(e: Escena2, desfaseEnCuadros: Int, toques: Int = 16, conGolpes: Boolean = true) {
        var cuadro = 0
        val pendientes = ArrayList<Int>()
        var hechos = 0
        while (hechos < toques && cuadro < 60 * 40) {
            cuadro++
            val golpe = conGolpes && cuadro % 30 == 0
            if (golpe) pendientes.add(cuadro + desfaseEnCuadros)
            if (pendientes.isNotEmpty() && pendientes[0] == cuadro) {
                pendientes.removeAt(0)
                e.partida.tocarCalibracion()
                hechos++
            } else if (!conGolpes && cuadro % 30 == 7) {
                e.partida.tocarCalibracion()
                hechos++
            }
            e.partida.avanzarCalibracion(DT, true, golpe, 0f)
        }
    }

    @Test fun `dieciseis toques con un desfase conocido fijan la sincronia`() {
        val (e, p) = conPuente()
        e.partida.retrasoMs = 100.0
        repeat(120) { e.partida.avanzarCalibracion(DT, true, it % 30 == 0, 0f) }
        assertTrue(e.partida.iniciarCalibracion())
        assertTrue(e.partida.calibrando)
        calibrar(e, 12)
        assertEquals("${e.partida.motivoDeCalibracion}", CalibradorDeSincronia.Estado.DONE, e.partida.estadoDeCalibracion)
        assertEquals(16, e.partida.toquesDeCalibracion)
        assertEquals(16, p.vibraciones)
        val esperado = 11.5 * 1000.0 / 60.0
        assertEquals(esperado, e.partida.resultadoDeCalibracionMs.toDouble(), 12.0)
        assertTrue(e.partida.aceptarCalibracion())
        assertEquals(1, p.fijadas.size)
        assertEquals(e.partida.retrasoMs.toInt(), p.fijadas[0])
        assertEquals(esperado, p.fijadas[0].toDouble(), 12.0)
        assertEquals(CalibradorDeSincronia.Estado.IDLE, e.partida.estadoDeCalibracion)
    }

    @Test fun `si la calibracion falla la sincronia no cambia`() {
        val (e, p) = conPuente()
        repeat(120) { e.partida.avanzarCalibracion(DT, true, it % 30 == 0, 0f) }
        assertTrue(e.partida.iniciarCalibracion())
        calibrar(e, 6, conGolpes = false)
        assertEquals(CalibradorDeSincronia.Estado.FAILED, e.partida.estadoDeCalibracion)
        assertFalse(e.partida.aceptarCalibracion())
        assertTrue(p.fijadas.isEmpty())
    }

    @Test fun `no se puede calibrar sin audio y cancelar vuelve al reposo`() {
        val (e, _) = conPuente()
        assertFalse(e.partida.iniciarCalibracion())
        e.partida.avanzarCalibracion(DT, true, false, 0f)
        assertTrue(e.partida.iniciarCalibracion())
        e.partida.cancelarCalibracion()
        assertFalse(e.partida.calibrando)
        assertEquals(CalibradorDeSincronia.Estado.IDLE, e.partida.estadoDeCalibracion)
    }

    @Test fun `mientras se calibra el juego se pausa y los toques no puntuan`() {
        val e = Escena2()
        e.tocando = false
        e.hastaJugando()
        e.correr(12f)
        val tiempo = e.partida.tiempoMs
        val puntos = e.partida.puntos
        val fallos = e.partida.notas.fallos
        val grietas = e.partida.grietas
        val vidas = e.partida.vertices
        assertTrue(e.partida.iniciarCalibracion())
        repeat(60 * 6) {
            e.cuadro()
            if (it % 40 == 0) e.partida.tocarNota(0)
        }
        assertEquals(tiempo, e.partida.tiempoMs, 0.0)
        assertEquals(puntos, e.partida.puntos)
        assertEquals(fallos, e.partida.notas.fallos)
        assertEquals(grietas, e.partida.grietas)
        assertEquals(vidas, e.partida.vertices)
        assertTrue(e.partida.toquesDeCalibracion > 0)
    }

    private fun tocarSoloLasQueCaen(periodo: Double, segundos: Float = 25f): Escena2 {
        val e = Escena2(periodoMs = periodo)
        e.separacionDeToqueMs = 100.0
        e.hastaJugando()
        e.correr(segundos)
        return e
    }

    @Test fun `con un golpe cada 250 ms tocar solo las notas que caen no falla`() {
        val e = tocarSoloLasQueCaen(250.0)
        assertTrue("toques ${e.toques}", e.toques >= 10)
        assertEquals(0, e.partida.notas.fallos)
        assertEquals(0, e.partida.grietas)
        assertEquals(FaseDePartida.JUGANDO, e.partida.fase)
    }

    @Test fun `con un golpe cada 280 ms tocar solo las notas que caen no falla`() {
        val e = tocarSoloLasQueCaen(280.0)
        assertTrue("toques ${e.toques}", e.toques >= 10)
        assertEquals(0, e.partida.notas.fallos)
        assertEquals(0, e.partida.grietas)
        assertEquals(FaseDePartida.JUGANDO, e.partida.fase)
    }

    private fun cortarElRitmoTocandoTodo(retraso: Double) {
        val e = Escena2(retraso = retraso, espectro = FloatArray(DetectorDeGolpes.PUNTOS_DE_ESPECTRO) { 0.2f })
        e.hastaJugando()
        e.correr(20f)
        e.golpesActivos = false
        e.tocarFallidas = true
        e.separacionDeToqueMs = 450.0
        val fallosAntes = e.partida.notas.fallos
        val grietasAntes = e.partida.grietas
        val vidasAntes = e.partida.vertices
        val malosAntes = e.falloDeNota
        e.correr(1.3f)
        assertTrue("falladas ${e.partida.caidas.falladas}", e.partida.caidas.falladas >= 1)
        assertEquals("retraso $retraso", malosAntes, e.falloDeNota)
        assertEquals(fallosAntes, e.partida.notas.fallos)
        assertEquals(grietasAntes, e.partida.grietas)
        assertEquals(vidasAntes, e.partida.vertices)
    }

    @Test fun `con retraso de 180 ms tocar a tiempo una nota mal predicha no es Bad`() {
        cortarElRitmoTocandoTodo(180.0)
    }

    @Test fun `con retraso de 250 ms tocar a tiempo una nota mal predicha no es Bad`() {
        cortarElRitmoTocandoTodo(250.0)
    }

    @Test fun `con retraso de 400 ms tocar a tiempo una nota mal predicha no es Bad`() {
        cortarElRitmoTocandoTodo(400.0)
    }

    @Test fun `tras una pausa de la musica reanudar desfasado no da notas falladas`() {
        val e = Escena2()
        e.hastaJugando()
        e.correr(20f)
        e.activo = false
        e.correr(1.5f)
        val falladasAntes = e.partida.caidas.falladas
        e.vistoFallida = false
        e.reanudarDesfasado(230.0)
        e.correr(10f)
        assertEquals(falladasAntes, e.partida.caidas.falladas)
        assertFalse(e.vistoFallida)
    }

    private fun calibrarHastaListo(): Pair<Escena2, PuenteFalso> {
        val (e, p) = conPuente()
        e.partida.retrasoMs = 100.0
        repeat(120) { e.partida.avanzarCalibracion(DT, true, it % 30 == 0, 0f) }
        assertTrue(e.partida.iniciarCalibracion())
        calibrar(e, 12)
        assertEquals("${e.partida.motivoDeCalibracion}", CalibradorDeSincronia.Estado.DONE, e.partida.estadoDeCalibracion)
        return e to p
    }

    @Test fun `si la salida de audio cambia antes de aplicar no se guarda nada`() {
        val (e, p) = calibrarHastaListo()
        p.etiquetaDeSincronia = "Sincronía 250 ms (Bluetooth)"
        e.partida.avanzarCalibracion(DT, true, false, 0f)
        assertEquals(CalibradorDeSincronia.Estado.FAILED, e.partida.estadoDeCalibracion)
        assertEquals(CalibradorDeSincronia.Motivo.CHANGED, e.partida.motivoDeCalibracion)
        assertTrue(e.partida.calibracionInvalidada)
        assertFalse(e.partida.aceptarCalibracion())
        assertTrue(p.fijadas.isEmpty())
    }

    @Test fun `si el retraso cambia antes de aplicar no se guarda nada`() {
        val (e, p) = calibrarHastaListo()
        e.partida.retrasoMs = 220.0
        assertFalse(e.partida.aceptarCalibracion())
        assertTrue(e.partida.calibracionInvalidada)
        assertTrue(p.fijadas.isEmpty())
        assertEquals(220.0, e.partida.retrasoMs, 0.0)
    }

    @Test fun `si la salida cambia mientras se reunen toques la calibracion falla`() {
        val (e, p) = conPuente()
        e.partida.retrasoMs = 100.0
        repeat(120) { e.partida.avanzarCalibracion(DT, true, it % 30 == 0, 0f) }
        assertTrue(e.partida.iniciarCalibracion())
        e.partida.tocarCalibracion()
        p.etiquetaDeSincronia = "otra"
        e.partida.avanzarCalibracion(DT, true, false, 0f)
        assertFalse(e.partida.calibrando)
        assertTrue(e.partida.calibracionInvalidada)
    }

    private fun distanciaMinimaEntreTeclasDistintas(e: Escena2): Double {
        var minimo = Double.MAX_VALUE
        val n = e.partida.cantidadDeNotasCayendo
        for (a in 0 until n) {
            if (e.partida.estadoDeNotaCayendo(a) != NotaPredicha.PENDIENTE) continue
            for (b in a + 1 until n) {
                if (e.partida.estadoDeNotaCayendo(b) != NotaPredicha.PENDIENTE) continue
                if (e.partida.teclaDeNotaCayendo(a) == e.partida.teclaDeNotaCayendo(b)) continue
                val d = Math.abs(e.partida.objetivoDeNotaCayendoMs(a) - e.partida.objetivoDeNotaCayendoMs(b))
                if (d < minimo) minimo = d
            }
        }
        return minimo
    }

    private fun cambiarDeBanda(e: Escena2, banda: Int) {
        e.bandaDeGolpes = banda
        e.espectro[0] = if (banda == 0) 0.9f else 0.02f
        e.espectro[e.espectro.size - 1] = if (banda == 2) 0.9f else 0.02f
    }

    @Test fun `un cambio de lider no retira las notas que ya caen y se pueden tocar`() {
        val e = Escena2(espectro = FloatArray(DetectorDeGolpes.PUNTOS_DE_ESPECTRO) { 0.5f })
        e.hastaJugando()
        e.correr(25f)
        cambiarDeBanda(e, 2)
        var cambio = false
        var seguiaCayendo = false
        var cuadros = 0
        while (!cambio && cuadros < 60 * 6) {
            e.cuadro()
            cuadros++
            if (e.partida.bandaLider == 2) cambio = true
        }
        assertTrue("cambio", cambio)
        var antiguas = 0
        for (i in 0 until e.partida.cantidadDeNotasCayendo) {
            if (e.partida.teclaDeNotaCayendo(i) == 0 && e.partida.estadoDeNotaCayendo(i) == NotaPredicha.PENDIENTE) antiguas++
        }
        assertTrue("antiguas $antiguas", antiguas >= 1)
        val aciertosAntes = e.partida.notas.aciertos
        val retiradasAntes = e.partida.caidasRetiradas
        var fallosEnLaAntigua = 0
        repeat(30) {
            e.cuadro()
            if (e.partida.falloDeNotaAhora && e.partida.carrilDelFalloAhora == 0) fallosEnLaAntigua++
            for (i in 0 until e.partida.cantidadDeNotasCayendo) {
                if (e.partida.teclaDeNotaCayendo(i) == 0 && e.partida.progresoDeNotaCayendo(i) in 0.3f..0.95f) seguiaCayendo = true
            }
        }
        assertTrue("seguiaCayendo", seguiaCayendo)
        assertTrue("aciertos ${e.partida.notas.aciertos - aciertosAntes}", e.partida.notas.aciertos > aciertosAntes)
        assertEquals(0, fallosEnLaAntigua)
        assertEquals(retiradasAntes, e.partida.caidasRetiradas)
    }

    @Test fun `con cambios de lider nunca hay dos objetivos de teclas distintas a menos de 250 ms`() {
        val e = Escena2(espectro = FloatArray(DetectorDeGolpes.PUNTOS_DE_ESPECTRO) { 0.5f })
        e.hastaJugando()
        e.correr(20f)
        var minimo = Double.MAX_VALUE
        var vistas = 0
        for (ciclo in 0 until 24) {
            cambiarDeBanda(e, if (ciclo % 2 == 0) 2 else 0)
            e.reanudarDesfasado(100.0)
            repeat(60 * 2) {
                e.cuadro()
                val d = distanciaMinimaEntreTeclasDistintas(e)
                if (d < minimo) minimo = d
                if (e.partida.cantidadDeNotasCayendo > 0) vistas++
            }
        }
        assertTrue("vistas $vistas", vistas > 30)
        assertTrue("minimo $minimo", minimo >= 250.0)
    }
}
