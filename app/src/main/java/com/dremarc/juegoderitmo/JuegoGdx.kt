package com.dremarc.juegoderitmo

import com.badlogic.gdx.ApplicationListener
import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.OrthographicCamera
import com.badlogic.gdx.graphics.Pixmap
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.g2d.BitmapFont
import com.badlogic.gdx.graphics.g2d.GlyphLayout
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.glutils.PixmapTextureData
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.badlogic.gdx.graphics.g2d.freetype.FreeTypeFontGenerator
import com.badlogic.gdx.utils.Align
import com.badlogic.gdx.utils.TimeUtils
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

class JuegoGdx(
    private val puente: PuenteConLaApp,
    private val oido: FuenteDeAudio,
    private val hayMusica: () -> Boolean,
    private val volumen: () -> Int,
) : ApplicationListener {

    private lateinit var camara: OrthographicCamera
    private val zoomAlRitmo = ZoomAlRitmo()
    private val barras = BarrasDeEcualizador(CANTIDAD_DE_BARRAS)
    private val nivelesDeBarras = FloatArray(3)
    private val espectroDeBarras = FloatArray(DetectorDeGolpes.PUNTOS_DE_ESPECTRO)
    private val nivelesDelZoom = FloatArray(3)
    private lateinit var formas: ShapeRenderer
    private lateinit var lote: SpriteBatch
    private lateinit var fuenteTitulo: BitmapFont
    private lateinit var fuenteCuerpo: BitmapFont
    private lateinit var fuentePequena: BitmapFont
    private val medida = GlyphLayout()
    private val menu = EstadoDeMenu()
    private lateinit var pixmapDelBrillo: Pixmap
    private lateinit var brillo: Texture
    private lateinit var ciclo: CicloDelMundo
    private lateinit var partida: Partida
    private val particulas = Particulas()

    private var ancho = 1f
    private var alto = 1f

    @Volatile private var margenIzquierdo = 0f
    @Volatile private var margenDerecho = 0f
    @Volatile private var margenSuperior = 0f

    private var cosenos = Array(0) { FloatArray(0) }
    private var senos = Array(0) { FloatArray(0) }
    private val cosenosDelCirculo = FloatArray(PUNTOS_DEL_CIRCULO + 1) { cos(2 * PI * it / PUNTOS_DEL_CIRCULO).toFloat() }
    private val senosDelCirculo = FloatArray(PUNTOS_DEL_CIRCULO + 1) { sin(2 * PI * it / PUNTOS_DEL_CIRCULO).toFloat() }

    private var px = 0f
    private var py = 0f
    private var pesc = 1f

    private var primerResume = true
    private val ruta = RutaDeToques()
    private val dedoAntes = BooleanArray(MAXIMO_DE_DEDOS)
    private var dedoDeArrastre = -1
    private val centroAux = FloatArray(2)
    private val destelloDelCarril = FloatArray(RutaDeToques.CARRILES)
    private val anilloDelCarril = FloatArray(RutaDeToques.CARRILES)
    private val teclaPulsada = BooleanArray(RutaDeToques.CARRILES)
    private val gestoInicioY = FloatArray(MAXIMO_DE_DEDOS)
    private val tintesDelPiano = arrayOf(
        floatArrayOf(VERDE_R, VERDE_G, VERDE_B),
        floatArrayOf(0.78f, 0.5f, 1f),
        floatArrayOf(NARANJA_R, NARANJA_G, NARANJA_B),
    )
    private val dibujosDeObstaculos by lazy { Array(6) { Dibujos.de("obstacle_${it + 1}") } }
    private val dibujosDeSeguidores by lazy { arrayOf(Dibujos.de("homing_fish"), Dibujos.de("homing_dart"), Dibujos.de("homing_triangle")) }
    private val gestoHecho = BooleanArray(MAXIMO_DE_DEDOS)
    private val tinteDeCarril = arrayOf(
        floatArrayOf(VERDE_R, VERDE_G, VERDE_B),
        floatArrayOf(CIAN_R, CIAN_G, CIAN_B),
        floatArrayOf(VIOLETA_R, VIOLETA_G, VIOLETA_B),
        floatArrayOf(1f, 0.8f, 0.3f),
    )
    private val rastro = FloatArray(PUNTOS_DEL_RASTRO)
    private var rastroListo = 0
    private var relojDelRastro = 0f
    private lateinit var destello: Texture
    private lateinit var pixmapDelDestello: Pixmap
    private var textoDeNotas = ""
    private var reloj = 0f
    private var tiempoMano = 0f
    private var amplitud = 1f
    private var apretado = 0f
    private var gradoTexto = ""
    private var gradoTiempo = 0f
    private var gradoX = 0f
    private var gradoColor = 0
    private var sincroX = 0f
    private var sincroY = 0f
    private var notasMostradas = -1
    private var rachaDeNotasMostrada = -1
    private var tocando = false
    private var xPrevio = 0f
    private var yPrevio = 0f
    private var objetivoDelDedo = 0.5f

    private val botonId = IntArray(MAXIMO_DE_BOTONES)
    private val botonX = FloatArray(MAXIMO_DE_BOTONES)
    private val botonY = FloatArray(MAXIMO_DE_BOTONES)
    private val botonRx = FloatArray(MAXIMO_DE_BOTONES)
    private val botonRy = FloatArray(MAXIMO_DE_BOTONES)
    private val botonTexto = Array(MAXIMO_DE_BOTONES) { "" }
    private val botonGrande = BooleanArray(MAXIMO_DE_BOTONES)
    private val botonOcupado = BooleanArray(MAXIMO_DE_BOTONES)
    private var cantidadDeBotones = 0
    private val anchoPorTexto = HashMap<String, Float>()
    private val anchoPorTextoGrande = HashMap<String, Float>()
    private var textoDeVersion = ""
    private var estadoMostrado: EstadoDeActualizacion? = null
    private var textoDeEstado = ""

    private var faseAnterior = FaseDePartida.CALMA
    private var esquivadasMostradas = -1
    private var rachaMostrada = -1
    private var textoDeRacha = ""
    private var textoDePuntos = ""
    private var puntosMostrados = -1
    private var segundoDeLaFicha = -1L
    private var tituloDeLaFicha = ""
    private var textoDeLaPosicion = ""
    private var textoDeLaCancion = ""
    private var segundosParaTextoDePuntos = 0f
    private var textoFinal = ""
    private var textoDeTiempo = ""

    override fun create() {
        camara = OrthographicCamera()
        formas = ShapeRenderer()
        lote = SpriteBatch()
        crearFuentes()
        crearBrillo()
        ciclo = CicloDelMundo(oido, hayMusica, volumen)
        partida = ciclo.partida
        partida.alCambiarElHistorial = { puente.guardarHistorialDeModos(it) }
        partida.entrar(puente.historialDeModos)
        cosenos = Array(Partida.MAXIMO_DE_VERTICES + 1) { n -> FloatArray(n) { cos(-PI / 2 + 2 * PI * it / n).toFloat() } }
        senos = Array(Partida.MAXIMO_DE_VERTICES + 1) { n -> FloatArray(n) { sin(-PI / 2 + 2 * PI * it / n).toFloat() } }
    }

    fun margenes(izquierdo: Float, superior: Float, derecho: Float) {
        margenIzquierdo = izquierdo
        margenSuperior = superior
        margenDerecho = derecho
    }

    private fun crearFuentes() {
        val d = Gdx.graphics.density
        val titulos = FreeTypeFontGenerator(Gdx.files.internal("fuentes/GochiHand-Regular.ttf"))
        fuenteTitulo = generar(titulos, TITULO_SP * d)
        titulos.dispose()
        val cuerpo = FreeTypeFontGenerator(Gdx.files.internal("fuentes/PatrickHand-Regular.ttf"))
        fuenteCuerpo = generar(cuerpo, CUERPO_SP * d)
        fuentePequena = generar(cuerpo, PEQUENO_SP * d)
        cuerpo.dispose()
    }

    private fun generar(generador: FreeTypeFontGenerator, pixeles: Float): BitmapFont {
        val parametros = FreeTypeFontGenerator.FreeTypeFontParameter()
        parametros.size = pixeles.roundToInt()
        parametros.characters = FreeTypeFontGenerator.DEFAULT_CHARS + CARACTERES_EXTRA
        parametros.minFilter = Texture.TextureFilter.Linear
        parametros.magFilter = Texture.TextureFilter.Linear
        parametros.hinting = FreeTypeFontGenerator.Hinting.Slight
        parametros.kerning = true
        return generador.generateFont(parametros)
    }

    private fun crearBrillo() {
        val lado = 64
        pixmapDelBrillo = Pixmap(lado, lado, Pixmap.Format.RGBA8888)
        pixmapDelBrillo.setBlending(Pixmap.Blending.None)
        val centro = (lado - 1) / 2f
        for (y in 0 until lado) for (x in 0 until lado) {
            val d = min(1f, sqrt((x - centro) * (x - centro) + (y - centro) * (y - centro)) / centro)
            val a = NITIDEZ_DEL_BRILLO * (1f - d) * (1f - d) * (1f - d)
            pixmapDelBrillo.drawPixel(x, y, Color.rgba8888(1f, 1f, 1f, a))
        }
        brillo = Texture(PixmapTextureData(pixmapDelBrillo, null, false, false, true))
        brillo.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear)

        pixmapDelDestello = Pixmap(lado, lado, Pixmap.Format.RGBA8888)
        pixmapDelDestello.setBlending(Pixmap.Blending.None)
        for (y in 0 until lado) for (x in 0 until lado) {
            val nx = (x - centro) / centro
            val ny = (y - centro) / centro
            val r = min(1f, sqrt(nx * nx + ny * ny))
            val nucleo = (1f - r) * (1f - r)
            val cruz = max(
                kotlin.math.exp(-nx * nx * 60f) * max(0f, 1f - abs(ny)),
                kotlin.math.exp(-ny * ny * 60f) * max(0f, 1f - abs(nx)),
            )
            val a = NITIDEZ_DEL_DESTELLO * min(1f, nucleo + 0.85f * cruz * (1f - 0.3f * r))
            pixmapDelDestello.drawPixel(x, y, Color.rgba8888(1f, 1f, 1f, a))
        }
        destello = Texture(PixmapTextureData(pixmapDelDestello, null, false, false, true))
        destello.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear)
    }

    override fun resize(width: Int, height: Int) {
        ancho = width.toFloat()
        alto = height.toFloat()
        camara.setToOrtho(false, ancho, alto)
        camara.update()
        formas.projectionMatrix = camara.combined
        lote.projectionMatrix = camara.combined
    }

    override fun render() {
        val segundos = min(Gdx.graphics.deltaTime, 0.1f)
        menu.avanzar(segundos, partida.fase)
        ciclo.jugando = menu.jugando
        partida.aspecto = ancho / alto
        partida.retrasoMs = puente.latenciaDeSalidaMs.toDouble()
        reloj += segundos
        tiempoMano += segundos
        if (tiempoMano > 4096f) tiempoMano -= 4096f
        amplitud = 1f + 0.6f * ciclo.mundo.pulso
        apretado = max(0f, apretado - segundos / 0.3f)
        for (c in 0 until RutaDeToques.CARRILES) {
            destelloDelCarril[c] = max(0f, destelloDelCarril[c] - segundos / DESTELLO_SEGUNDOS)
            anilloDelCarril[c] = max(0f, anilloDelCarril[c] - segundos / ANILLO_SEGUNDOS)
        }
        gradoTiempo = max(0f, gradoTiempo - segundos)
        construirBotones()
        atenderToques()
        ciclo.avanzar(segundos, TimeUtils.nanoTime() / 1_000_000.0)
        reaccionar()
        particulas.avanzar(segundos)
        actualizarRastro(segundos)
        actualizarTextos()

        Gdx.gl.glClearColor(FONDO, FONDO, FONDO, 1f)
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT)
        Gdx.gl.glEnable(GL20.GL_BLEND)

        nivelesDelZoom[0] = partida.nivelGraves
        nivelesDelZoom[1] = ciclo.mundo.alturaMedios
        nivelesDelZoom[2] = partida.nivelAgudos
        actualizarBarras(segundos)
        val zoom = zoomAlRitmo.avanzar(segundos, ciclo.golpesDeBandaAhora, nivelesDelZoom)
        aplicarZoom(zoom)
        dibujarLineas()
        dibujarRastro()
        dibujarObstaculos()
        dibujarPistaDelMonigote()
        dibujarPortal()
        dibujarSeguidor()
        aplicarZoom(1f)
        dibujarNotas()
        aplicarZoom(zoom)
        dibujarJugador()
        dibujarBrillos()
        aplicarZoom(1f)
        dibujarPanel()
        dibujarMusica()
    }

    private fun actualizarBarras(segundos: Float) {
        val mundo = ciclo.mundo
        nivelesDeBarras[0] = mundo.alturaGraves
        nivelesDeBarras[1] = mundo.alturaMedios
        nivelesDeBarras[2] = mundo.alturaAgudos
        val n = min(mundo.puntosDelPoligono, espectroDeBarras.size)
        for (i in 0 until n) espectroDeBarras[i] = ((mundo.radio(i) - RADIO_BASE_DEL_ESPECTRO) / (1f - RADIO_BASE_DEL_ESPECTRO)).coerceIn(0f, 1f)
        barras.avanzar(segundos, nivelesDeBarras, espectroDeBarras, n)
    }

    private fun dibujarBarras(hud: Float, d: Float) {
        val x0 = margenIzquierdo + 24f * d
        val ancho0 = 230f * d
        val cy = alto - margenSuperior - 28f * d
        val mitad = 15f * d
        val paso = ancho0 / barras.cantidad
        val grosor = max(2f, paso * 0.45f)
        for (i in 0 until barras.cantidad) {
            val h = mitad * (0.12f + 0.88f * barras.altura(i))
            val cx = x0 + (i + 0.5f) * paso + TrazoAMano.ondulacion(i * 0.9f, 31 + i, tiempoMano) * 0.8f * d * amplitud
            val tope = h + TrazoAMano.ondulacion(i * 0.9f + 4f, 57 + i, tiempoMano) * 0.8f * d * amplitud
            formas.setColor(VERDE_R, VERDE_G, VERDE_B, (0.45f + 0.5f * barras.altura(i)) * hud)
            formas.rectLine(cx, cy - tope, cx, cy + tope, grosor)
            formas.circle(cx, cy - tope, grosor / 2f, 6)
            formas.circle(cx, cy + tope, grosor / 2f, 6)
        }
    }

    private fun aplicarZoom(zoom: Float) {
        camara.zoom = 1f / zoom
        camara.update()
        formas.projectionMatrix = camara.combined
        lote.projectionMatrix = camara.combined
    }

    private fun lineaCurva(y: Float, desde: Float, hasta: Float, grosor: Float, e: Float) {
        val pasos = if (e > 0f) 12 else 1
        proyectar(desde, y, e)
        var ax = px
        var ay = py
        for (k in 1..pasos) {
            proyectar(desde + (hasta - desde) * k / pasos, y, e)
            formas.rectLine(ax, ay, px, py, grosor)
            ax = px
            ay = py
        }
    }

    private fun dibujarDibujo(
        dib: Dibujo, cx: Float, cy: Float, anchoDestino: Float, altoDestino: Float, angulo: Float, volteado: Boolean,
        r: Float, g: Float, b: Float, a: Float, grosorPx: Float, semilla: Int, vibra: Boolean = false,
    ) {
        val respira = TrazoAMano.respiracion(tiempoMano, semilla, 0.025f)
        val sx = anchoDestino / dib.ancho * respira
        val sy = altoDestino / dib.alto * (2f - respira)
        val anguloVivo = angulo + TrazoAMano.balanceo(tiempoMano, semilla, 0.03f)
        val ca = cos(anguloVivo)
        val sa = sin(anguloVivo)
        val temblor = min(anchoDestino, altoDestino) * 0.012f * amplitud
        val signo = if (volteado) -1f else 1f
        val pulsoVivo = ciclo.mundo.pulso
        val agudosVivos = partida.nivelAgudos
        formas.setColor(r, g, b, a)
        for (k in dib.trazos.indices) {
            val t = dib.trazos[k]
            val grosor = max(1f, t.grosor * grosorPx)
            var ax = 0f
            var ay = 0f
            for (i in t.xs.indices) {
                val viva = if (vibra) 1f + VibracionDeObstaculos.desplazamiento(ciclo.onda.amplitud(VibracionDeObstaculos.indice(i + k * 5, semilla, ciclo.onda.puntos)), pulsoVivo, agudosVivos) else 1f
                val lx = (t.xs[i] - dib.ancho / 2f) * sx * viva + TrazoAMano.ondulacion(i * 0.8f + k * 3f, semilla + k, tiempoMano) * temblor
                val ly = -(t.ys[i] - dib.alto / 2f) * sy * signo * viva + TrazoAMano.ondulacion(i * 0.8f + k * 3f + 9f, semilla + k + 40, tiempoMano) * temblor
                val x = cx + lx * ca - ly * sa
                val y = cy + lx * sa + ly * ca
                if (i > 0) formas.rectLine(ax, ay, x, y, grosor) else if (t.xs.size == 1) formas.circle(x, y, grosor / 2f, 5)
                ax = x
                ay = y
            }
        }
    }

    private fun trazo(x1: Float, y1: Float, x2: Float, y2: Float, grosor: Float) {
        formas.rectLine(x1, y1, x2, y2, grosor)
        if (grosor < 1.5f || formas.color.a < 0.6f) return
        formas.circle(x1, y1, grosor / 2f, 6)
        formas.circle(x2, y2, grosor / 2f, 6)
    }

    private fun empezarFormas() {
        Gdx.gl.glEnable(GL20.GL_BLEND)
        formas.begin(ShapeRenderer.ShapeType.Filled)
    }

    private fun proyectar(xLado: Float, y: Float, e: Float) {
        val xs = xLado * ancho
        val ys = y * alto
        if (e <= 0f) {
            px = xs
            py = ys
            pesc = 1f
            return
        }
        val d = ((xLado - MundoLateral.X_JUGADOR) / (1f - MundoLateral.X_JUGADOR)).coerceIn(CascadaDelPiano.D_MINIMA, 1.6f)
        val fs = CascadaDelPiano.escala(d)
        val fx = ancho * (0.5f + (y - 0.5f) * CARRETERA * fs)
        val fy = alto * (PISO + (CIMA - PISO) * CascadaDelPiano.altura(d))
        px = xs + (fx - xs) * e
        py = ys + (fy - ys) * e
        pesc = 1f + (fs - 1f) * e
    }

    private fun empezar() {
        ciclo.empezarPartida()
        menu.jugar()
        ciclo.jugando = true
        tocando = false
        puente.alEmpezarAJugar()
    }

    private fun volverAlMenu() {
        if (!menu.irAlMenu()) return
        ciclo.empezarPartida()
        ciclo.jugando = false
        tocando = false
    }

    private fun atenderToques() {
        val enJuego = (menu.pantalla == Pantalla.JUEGO || menu.pantalla == Pantalla.SALIENDO) &&
            partida.fase != FaseDePartida.TERMINADA
        ruta.configurarPanel(ancho, alto, margenDerecho, margenSuperior, Gdx.graphics.density)
        val modo = partida.modo
        if (!enJuego) dedoDeArrastre = -1
        if (modo.enOla || modo.enMonigote || !enJuego || dedoDeArrastre < 0) objetivoDelDedo = partida.jugadorY
        if (enJuego && !modo.enMonigote && dedoDeArrastre < 0 && !menu.aceptaToques) {
            for (otro in 0 until MAXIMO_DE_DEDOS) {
                if (ruta.zonaDe(otro) == Zona.ARRASTRE && Gdx.input.isTouched(otro) && dedoAntes[otro]) {
                    dedoDeArrastre = otro
                    xPrevio = Gdx.input.getX(otro).toFloat()
                    yPrevio = Gdx.input.getY(otro).toFloat()
                    objetivoDelDedo = partida.jugadorY
                    break
                }
            }
        }
        val conNotas = enJuego && modo.enPrimeraPersona && !modo.transitando && modo.mezcla > 0.6f &&
            partida.fase == FaseDePartida.JUGANDO
        for (dedo in 0 until MAXIMO_DE_DEDOS) {
            val tocado = Gdx.input.isTouched(dedo)
            val xPantalla = Gdx.input.getX(dedo).toFloat()
            val yPantalla = Gdx.input.getY(dedo).toFloat()
            if (tocado && !dedoAntes[dedo]) {
                val y = GeometriaDeBotones.yDePantalla(yPantalla.toInt(), alto)
                when (ruta.alTocar(dedo, xPantalla, y, ancho, alto, conNotas, CARRILES_DEL_PIANO_FIJOS, !modo.enPrimeraPersona)) {
                    Zona.MUSICA -> puente.controlDeMusica(ruta.botonDe(dedo))
                    Zona.NOTA -> tocarUnaNota(ruta.carrilDe(dedo))
                    Zona.ARRASTRE -> {
                        if (menu.aceptaToques) {
                            tocarBoton(xPantalla, y)
                        } else if (enJuego && modo.enMonigote) {
                            partida.saltar()
                            gestoInicioY[dedo] = yPantalla
                            gestoHecho[dedo] = false
                        } else if (enJuego && dedoDeArrastre < 0) {
                            dedoDeArrastre = dedo
                            xPrevio = xPantalla
                            yPrevio = yPantalla
                            objetivoDelDedo = partida.jugadorY
                        }
                    }
                    Zona.PANEL, Zona.NINGUNA -> {}
                }
            }
            if (tocado && !modo.enMonigote) {
                gestoInicioY[dedo] = yPantalla
                gestoHecho[dedo] = false
            }
            if (tocado && enJuego && modo.enMonigote && ruta.zonaDe(dedo) == Zona.ARRASTRE && !gestoHecho[dedo]) {
                val arriba = gestoInicioY[dedo] - yPantalla
                if (abs(arriba) >= UMBRAL_DEL_GESTO * alto) {
                    val quiereArriba = arriba > 0f
                    if (partida.fijarGravedad(quiereArriba) || partida.monigote.invertido == quiereArriba) gestoHecho[dedo] = true
                }
            }
            if (tocado && dedo == dedoDeArrastre && enJuego) {
                val e = modo.mezcla
                val dx = xPantalla - xPrevio
                val dy = yPrevio - yPantalla
                xPrevio = xPantalla
                yPrevio = yPantalla
                objetivoDelDedo = (objetivoDelDedo + GANANCIA_DEL_DEDO * ((1f - e) * dy / alto + e * dx / (ancho * CARRETERA))).coerceIn(0f, 1f)
                if (!modo.enOla && !modo.enMonigote) partida.mover(objetivoDelDedo)
            }
            if (!tocado && dedoAntes[dedo]) {
                ruta.alSoltar(dedo)
                if (dedo == dedoDeArrastre) {
                    dedoDeArrastre = -1
                    for (otro in 0 until MAXIMO_DE_DEDOS) {
                        if (otro != dedo && ruta.zonaDe(otro) == Zona.ARRASTRE && Gdx.input.isTouched(otro)) {
                            dedoDeArrastre = otro
                            xPrevio = Gdx.input.getX(otro).toFloat()
                            yPrevio = Gdx.input.getY(otro).toFloat()
                            break
                        }
                    }
                }
            }
            dedoAntes[dedo] = tocado
        }
        partida.sostenido = enJuego && ruta.hayDedoEnArrastre()
        for (k in 0 until 3) {
            var teclaAbajo = false
            for (dedo in 0 until MAXIMO_DE_DEDOS) {
                if (ruta.zonaDe(dedo) == Zona.NOTA && ruta.carrilDe(dedo) == k && Gdx.input.isTouched(dedo)) teclaAbajo = true
            }
            partida.teclaAbajo(k, enJuego && teclaAbajo)
            val abierta = k != 1 || partida.carrilesActivos >= 3
            teclaPulsada[k] = teclaAbajo && abierta
            if (teclaAbajo && abierta) destelloDelCarril[k] = max(destelloDelCarril[k], 0.55f)
        }
    }

    private fun tocarUnaNota(carril: Int) {
        if (carril != 1 || partida.carrilesActivos >= 3) destelloDelCarril[carril] = 1f
        val resultado = partida.tocarNota(carril)
        if (resultado != Acierto.NADA) {
            val d = Gdx.graphics.density
            particulas.emitir(if (resultado == Acierto.PERFECTO) 10 else 5, RutaDeToques.centroDeCarril(carril, ancho, CARRILES_DEL_PIANO_FIJOS), alto * 0.18f, 170f * d)
        }
    }

    private fun tocarBoton(x: Float, y: Float) {
        for (i in 0 until cantidadDeBotones) {
            if (!GeometriaDeBotones.contiene(x, y, botonX[i], botonY[i], botonRx[i], botonRy[i])) continue
            when (botonId[i]) {
                B_JUGAR, B_OTRA_VEZ -> empezar()
                B_PERMISO -> puente.pedirPermiso()
                B_AJUSTES -> puente.abrirAjustes()
                B_REINTENTAR -> puente.reintentarOido()
                B_BUSCAR -> puente.buscarActualizacion()
                B_DESCARGAR -> puente.descargar()
                B_INSTALAR -> puente.instalar()
                B_MENU -> volverAlMenu()
                B_SINCRO_MENOS -> puente.ajustarSincronia(-10)
                B_SINCRO_MAS -> puente.ajustarSincronia(10)
                B_MUSICA -> puente.pedirAccesoALaMusica()
            }
            return
        }
    }

    private fun agregarBoton(id: Int, texto: String, x: Float, y: Float, grande: Boolean, ocupado: Boolean = false) {
        if (cantidadDeBotones >= MAXIMO_DE_BOTONES) return
        val fuente = if (grande) fuenteTitulo else fuenteCuerpo
        val d = Gdx.graphics.density
        val tabla = if (grande) anchoPorTextoGrande else anchoPorTexto
        var anchoDelTexto = tabla[texto]
        if (anchoDelTexto == null) {
            medida.setText(fuente, texto)
            anchoDelTexto = medida.width
            tabla[texto] = anchoDelTexto
        }
        val i = cantidadDeBotones++
        botonId[i] = id
        botonTexto[i] = texto
        botonX[i] = x
        botonY[i] = y
        botonRx[i] = anchoDelTexto / 2f + (if (grande) 56f else 38f) * d
        botonRy[i] = fuente.capHeight * 0.5f + (if (grande) 26f else 18f) * d
        botonGrande[i] = grande
        botonOcupado[i] = ocupado
    }

    private fun agregarBotonExtra(id: Int, texto: String, y: Float): Int {
        val antes = cantidadDeBotones
        agregarBoton(id, texto, ancho / 2f, y, false)
        return if (cantidadDeBotones > antes) cantidadDeBotones - 1 else -1
    }

    private fun construirBotones() {
        cantidadDeBotones = 0
        val v = menu.visibilidad
        val subida = (1f - v) * alto * 0.5f
        val centro = ancho / 2f
        when (menu.pantalla) {
            Pantalla.MENU, Pantalla.SALIENDO -> {
                if (!puente.tienePermiso) {
                    if (puente.permisoDenegado) agregarBoton(B_AJUSTES, "Abrir ajustes", centro, alto * 0.54f + subida, true)
                    else agregarBoton(B_PERMISO, "Dar permiso", centro, alto * 0.54f + subida, true)
                } else if (!puente.oidoDisponible) {
                    agregarBoton(B_REINTENTAR, "Probar otra vez", centro, alto * 0.54f + subida, true)
                } else {
                    agregarBoton(B_JUGAR, "Jugar", centro, alto * 0.54f + subida, true)
                }
                val estado = puente.estadoDeActualizacion
                val ocupado = estado is EstadoDeActualizacion.Buscando || estado is EstadoDeActualizacion.Descargando ||
                    estado is EstadoDeActualizacion.Disponible || estado is EstadoDeActualizacion.ListoParaInstalar
                val filaY = alto * 0.31f + subida
                agregarBoton(B_BUSCAR, "Buscar actualización", centro, filaY, false, ocupado)
                val deBuscar = cantidadDeBotones - 1
                val extra = when (estado) {
                    is EstadoDeActualizacion.Disponible -> agregarBotonExtra(B_DESCARGAR, "Descargar", filaY)
                    is EstadoDeActualizacion.ListoParaInstalar -> agregarBotonExtra(B_INSTALAR, "Instalar", filaY)
                    else -> -1
                }
                if (extra >= 0) {
                    val hueco = 24f * Gdx.graphics.density
                    val total = 2f * botonRx[deBuscar] + hueco + 2f * botonRx[extra]
                    botonX[deBuscar] = centro - total / 2f + botonRx[deBuscar]
                    botonX[extra] = botonX[deBuscar] + botonRx[deBuscar] + hueco + botonRx[extra]
                }
                val etiqueta = puente.etiquetaDeSincronia
                if (etiqueta.isNotEmpty()) {
                    val d = Gdx.graphics.density
                    val ySincro = max(alto * 0.11f, 64f * d) + subida
                    agregarBoton(B_SINCRO_MENOS, "-", margenIzquierdo + 24f * d, ySincro, false)
                    val menos = cantidadDeBotones - 1
                    botonX[menos] = margenIzquierdo + 24f * d + botonRx[menos]
                    var anchoDeLaEtiqueta = anchoPorTexto[etiqueta]
                    if (anchoDeLaEtiqueta == null) {
                        medida.setText(fuentePequena, etiqueta)
                        anchoDeLaEtiqueta = medida.width
                        anchoPorTexto[etiqueta] = anchoDeLaEtiqueta
                    }
                    sincroX = botonX[menos] + botonRx[menos] + 14f * d
                    sincroY = ySincro
                    agregarBoton(B_SINCRO_MAS, "+", 0f, ySincro, false)
                    val mas = cantidadDeBotones - 1
                    botonX[mas] = sincroX + anchoDeLaEtiqueta + 14f * d + botonRx[mas]
                }
                if (!puente.accesoALaMusica) {
                    val d = Gdx.graphics.density
                    val yMusica = max(alto * 0.11f, 64f * d) + subida
                    agregarBoton(B_MUSICA, "Ver la canción", 0f, yMusica, false)
                    val musica = cantidadDeBotones - 1
                    botonX[musica] = ancho - margenDerecho - 24f * d - botonRx[musica]
                }
            }
            Pantalla.FIN -> {
                agregarBoton(B_OTRA_VEZ, "Otra vez", centro - ancho * 0.14f, alto * 0.26f + subida, true)
                agregarBoton(B_MENU, "Menú", centro + ancho * 0.16f, alto * 0.26f + subida, false)
            }
            Pantalla.JUEGO -> {}
        }
    }

    private fun reaccionar() {
        val d = Gdx.graphics.density
        val e = partida.modo.mezcla
        proyectar(MundoLateral.X_JUGADOR, partida.yDelJugador, e)
        val jx = px
        val jy = py
        if (ciclo.golpeAhora) particulas.emitir(10, jx, jy, 180f * d)
        if (partida.choqueAhora) {
            Gdx.input.vibrate(80)
            particulas.emitir(24, jx, jy, 320f * d)
        }
        if (partida.esquivaAhora) particulas.emitir(8, jx, jy, 200f * d)
        if (partida.portalRecogidoAhora) particulas.emitir(30, jx, jy, 300f * d)
        if (partida.saltoAhora) particulas.emitir(5, jx, jy, 130f * d)
        if (partida.choqueAhora || partida.esquivaAhora || partida.portalRecogidoAhora) apretado = 1f
        if (partida.aciertoDeNotaAhora != Acierto.NADA) {
            gradoTexto = if (partida.aciertoDeNotaAhora == Acierto.PERFECTO) TEXTO_PERFECTO else TEXTO_BIEN
            gradoColor = if (partida.aciertoDeNotaAhora == Acierto.PERFECTO) 0 else 1
            gradoX = RutaDeToques.centroDeCarril(partida.carrilDelAciertoAhora.coerceAtLeast(0), ancho, CARRILES_DEL_PIANO_FIJOS)
            gradoTiempo = GRADO_SEGUNDOS
            anilloDelCarril[partida.carrilDelAciertoAhora.coerceIn(0, 2)] = 1f
        } else if (partida.subioDeNivelAhora) {
            gradoTexto = TEXTO_NIVEL
            gradoColor = 0
            gradoX = ancho * 0.5f
            gradoTiempo = GRADO_SEGUNDOS * 1.4f
        } else if (partida.falloDeNotaAhora) {
            gradoTexto = TEXTO_FALLO
            gradoColor = 2
            val fallo = partida.carrilDelFalloAhora
            gradoX = if (fallo in 0..2) RutaDeToques.centroDeCarril(fallo, ancho, CARRILES_DEL_PIANO_FIJOS) else ancho * 0.5f
            gradoTiempo = GRADO_SEGUNDOS
        }
    }

    private fun actualizarTextos() {
        segundosParaTextoDePuntos -= Gdx.graphics.deltaTime
        if (partida.puntos != puntosMostrados && (segundosParaTextoDePuntos <= 0f || partida.fase == FaseDePartida.TERMINADA)) {
            puntosMostrados = partida.puntos
            textoDePuntos = "puntos $puntosMostrados"
            segundosParaTextoDePuntos = 0.1f
        }
        if (textoDeVersion.isEmpty()) textoDeVersion = "Versión ${puente.versionActual}"
        if (partida.esquivadas != esquivadasMostradas || partida.rachaActual != rachaMostrada) {
            esquivadasMostradas = partida.esquivadas
            rachaMostrada = partida.rachaActual
            textoDeRacha = "esquivadas $esquivadasMostradas  ·  racha $rachaMostrada"
        }
        if (partida.fase == FaseDePartida.TERMINADA && faseAnterior != FaseDePartida.TERMINADA) {
            val total = partida.segundosJugados.toInt()
            textoDeTiempo = "Tiempo: ${total / 60}:${(total % 60).toString().padStart(2, '0')}"
            textoFinal = "Puntos: ${partida.puntos}   ·   Esquivadas: ${partida.esquivadas}   ·   Mejor racha: ${partida.mejorRacha}" +
                (if (partida.notas.aciertos + partida.notas.fallos > 0) "   ·   Notas: ${partida.notas.aciertos}" else "")
        }
        val notas = partida.notas
        if (notas.aciertos != notasMostradas || notas.racha != rachaDeNotasMostrada) {
            notasMostradas = notas.aciertos
            rachaDeNotasMostrada = notas.racha
            textoDeNotas = "Great $notasMostradas  ·  racha $rachaDeNotasMostrada"
        }
        faseAnterior = partida.fase
        val estado = puente.estadoDeActualizacion
        if (estado !== estadoMostrado) {
            estadoMostrado = estado
            textoDeEstado = when (estado) {
                EstadoDeActualizacion.Nada -> ""
                EstadoDeActualizacion.Buscando -> "Buscando actualización…"
                EstadoDeActualizacion.AlDia -> "Ya tienes la última versión."
                is EstadoDeActualizacion.Disponible -> "Hay una versión nueva: ${estado.lanzamiento.version}"
                is EstadoDeActualizacion.Descargando -> "Descargando… ${estado.porcentaje} %"
                is EstadoDeActualizacion.ListoParaInstalar -> "Descargada y comprobada. Lista para instalar."
                is EstadoDeActualizacion.Fallo -> estado.mensaje
            }
        }
    }

    private fun dibujarLineas() {
        val mundo = ciclo.mundo
        val d = Gdx.graphics.density
        val e = partida.modo.mezcla
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE)
        empezarFormas()

        val fase = mundo.desplazamiento % SEPARACION_DE_REJILLA
        var k = 0
        while (k * SEPARACION_DE_REJILLA - fase < 1f) {
            val x = k * SEPARACION_DE_REJILLA - fase
            proyectar(x, 0f, e)
            val ax = px
            val ay = py
            val sa = pesc
            proyectar(x, 1f, e)
            formas.setColor(VERDE_R, VERDE_G, VERDE_B, 0.07f + 0.05f * e)
            formas.rectLine(ax, ay, px, py, max(1f, d * 0.5f * (sa + pesc)))
            k++
        }
        for (j in 0..4) {
            formas.setColor(VERDE_R, VERDE_G, VERDE_B, 0.07f + 0.05f * e)
            lineaCurva(j / 4f, -0.05f, 1.05f, d, e)
        }

        val m = partida.modo.mezclaOla
        fondo(mundo.medio, d, e, 1f - m)
        if (m > 0.02f && e < 0.5f) terreno(mundo, m, d)
        hilo(mundo.inferior, mundo.perfil, true, m, VERDE_R, VERDE_G, VERDE_B, d, e)
        hilo(mundo.superior, mundo.perfil, false, m, NARANJA_R, NARANJA_G, NARANJA_B, d, e)
        dibujarTrazoDelPiano(mundo, d, e)

        formas.end()
    }

    private fun dibujarTrazoDelPiano(mundo: MundoLateral, d: Float, e: Float) {
        val modo = partida.modo
        if (!modo.enPrimeraPersona || modo.mezcla <= 0.05f || e <= 0.05f) return
        val v = mundo.velocidad
        if (v <= 0f) return
        val a = modo.mezcla
        val alcanceMs = (1f - MundoLateral.X_JUGADOR) / v * 1000.0
        val ahora = partida.tiempoMs
        val trazo = partida.trazo
        val lider = partida.bandaLider
        for (k in 0 until 3) {
            if (k == 1 && partida.carrilesActivos < 3) continue
            val hilo = if (k == 0) mundo.inferior else if (k == 1) mundo.medio else mundo.superior
            if (hilo.cantidad < 2) continue
            val t = tinteDeTecla(k)
            val foco = if (k == lider) 1f else 0.5f
            val dir = if (k == 0) 1f else -1f
            var ax = 0f
            var ay = 0f
            var sa = 1f
            var ay2 = 0f
            var ax2 = 0f
            var sa2 = 1f
            for (i in 0..PASOS_DEL_TRAZO) {
                val u = i.toFloat() / PASOS_DEL_TRAZO
                val x = 1f - u * (1f - MundoLateral.X_JUGADOR)
                val tiempo = ahora - u * alcanceMs
                val base = hilo.alturaEn(x) + dir * SEPARACION_DEL_TRAZO + TrazoAMano.ondulacion(i * 0.8f + k * 3f, 90 + k, tiempoMano) * 0.003f * amplitud
                val sonido = max(0f, trazo.nivelSonido(k, tiempo) - PISO_DEL_SONIDO) / (1f - PISO_DEL_SONIDO)
                val jugador = trazo.altura(k, tiempo)
                val resultado = trazo.resultadoDeLaConsulta
                proyectar(x, (base + dir * ALTO_DEL_SONIDO * sonido).coerceIn(k / 3f, (k + 1) / 3f), e)
                val sx = px
                val sy = py
                val ss = pesc
                proyectar(x, (base + dir * ALTO_DEL_JUGADOR * jugador).coerceIn(k / 3f, (k + 1) / 3f), e)
                val jx = px
                val jy = py
                val js = pesc
                if (i > 0) {
                    formas.setColor(t[0], t[1], t[2], 0.55f * foco * a)
                    formas.rectLine(ax, ay, sx, sy, max(0.8f, 1.3f * d * 0.5f * (sa + ss)))
                    if (jugador > 0.01f) {
                        when (resultado) {
                            TrazoDelPiano.BIEN -> formas.setColor(0.85f, 1f, 0.9f, 0.95f * a)
                            TrazoDelPiano.MAL -> formas.setColor(ROJO_R, ROJO_G, ROJO_B, 0.9f * a)
                            else -> formas.setColor(AMBAR_R, AMBAR_G, AMBAR_B, 0.9f * a)
                        }
                    } else {
                        formas.setColor(AMBAR_R, AMBAR_G, AMBAR_B, 0.3f * foco * a)
                    }
                    val grosor = (1.4f + 4.2f * jugador) * d * 0.5f * (sa2 + js)
                    formas.rectLine(ax2, ay2, jx, jy, max(0.9f, grosor))
                }
                ax = sx
                ay = sy
                sa = ss
                ax2 = jx
                ay2 = jy
                sa2 = js
            }
        }
    }

    private fun alfaDelJugador(): Float =
        if (partida.invulnerable && ((partida.tiempoMs / 100.0).toInt() % 2 == 0)) 0.3f else 1f

    private fun fondo(hilo: Hilo, d: Float, e: Float, a: Float) {
        if (hilo.cantidad < 2 || a <= 0.01f) return
        formas.setColor(VIOLETA_R, VIOLETA_G, VIOLETA_B, 0.30f * a)
        proyectar(hilo.x(0), hilo.y(0), e)
        var ax = px
        var ay = py
        for (i in 1 until hilo.cantidad) {
            proyectar(hilo.x(i), hilo.y(i), e)
            formas.rectLine(ax, ay, px, py, max(0.8f, 1.2f * d * pesc))
            ax = px
            ay = py
        }
    }

    private fun yMezclada(hilo: Hilo, perfil: Perfil, i: Int, abajo: Boolean, m: Float): Float {
        if (m <= 0f || perfil.cantidad != hilo.cantidad) return hilo.y(i)
        val terreno = if (abajo) perfil.suelo(i) else perfil.techo(i)
        return hilo.y(i) + (terreno - hilo.y(i)) * m
    }

    private fun hilo(hilo: Hilo, perfil: Perfil, abajo: Boolean, m: Float, r: Float, g: Float, b: Float, d: Float, e: Float) {
        if (hilo.cantidad < 2) return
        proyectar(hilo.x(0), yMezclada(hilo, perfil, 0, abajo, m), e)
        var ax = px
        var ay = py
        var sa = pesc
        for (i in 1 until hilo.cantidad) {
            proyectar(hilo.x(i), yMezclada(hilo, perfil, i, abajo, m), e)
            val escala = 0.5f * (sa + pesc)
            formas.setColor(r, g, b, 0.09f)
            formas.rectLine(ax, ay, px, py, 7f * d * escala)
            formas.setColor(r, g, b, 1f)
            formas.rectLine(ax, ay, px, py, max(0.9f, 1.6f * d * escala))
            ax = px
            ay = py
            sa = pesc
        }
    }

    private fun terreno(mundo: MundoLateral, m: Float, d: Float) {
        val perfil = mundo.perfil
        if (perfil.cantidad < 2) return
        for (i in 0 until perfil.cantidad - 1) {
            val x0 = perfil.x(i) * ancho
            val x1 = perfil.x(i + 1) * ancho
            val s0 = perfil.suelo(i) * alto
            val s1 = perfil.suelo(i + 1) * alto
            val t0 = perfil.techo(i) * alto
            val t1 = perfil.techo(i + 1) * alto
            formas.setColor(VERDE_R, VERDE_G, VERDE_B, 0.10f * m)
            formas.triangle(x0, 0f, x1, 0f, x0, s0)
            formas.triangle(x1, 0f, x1, s1, x0, s0)
            formas.setColor(CIAN_R, CIAN_G, CIAN_B, 0.10f * m)
            formas.triangle(x0, alto, x1, alto, x0, t0)
            formas.triangle(x1, alto, x1, t1, x0, t0)
        }
        for (i in 1 until perfil.cantidad - 1) {
            if (perfil.espinaDeSuelo(i)) {
                formas.setColor(1f, 1f, 1f, 0.55f * m)
                formas.triangle(perfil.x(i - 1) * ancho, perfil.suelo(i - 1) * alto, perfil.x(i) * ancho, perfil.suelo(i) * alto, perfil.x(i + 1) * ancho, perfil.suelo(i + 1) * alto)
            }
            if (perfil.espinaDeTecho(i)) {
                formas.setColor(1f, 1f, 1f, 0.55f * m)
                formas.triangle(perfil.x(i - 1) * ancho, perfil.techo(i - 1) * alto, perfil.x(i) * ancho, perfil.techo(i) * alto, perfil.x(i + 1) * ancho, perfil.techo(i + 1) * alto)
            }
        }
    }

    private fun dibujarObstaculos() {
        if (partida.cantidadDeObstaculos == 0) return
        val d = Gdx.graphics.density
        val e = partida.modo.mezcla
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE)
        empezarFormas()
        for (i in partida.cantidadDeObstaculos - 1 downTo 0) {
            val xn = partida.xDelObstaculo(i)
            if (xn > 1.15f) continue
            proyectar(xn, partida.yDelObstaculo(i), e)
            val cx = px
            val cy = py
            val rx = partida.radioDelObstaculo(i) * (alto + (CARRETERA * ancho - alto) * e) * pesc
            val ry = partida.radioDelObstaculo(i) * alto * pesc
            val resuelto = partida.resueltoElObstaculo(i)
            val desvanecer = if (resuelto) 0.3f else 1f
            if (!partida.solidoElObstaculo(i)) {
                val p = partida.progresoDelAviso(i)
                val escala = 0.35f + 0.65f * p
                aro(cx, cy, rx * escala, ry * escala, NARANJA_R, NARANJA_G, NARANJA_B, (0.25f + 0.6f * p) * desvanecer, 2f * d * pesc, partida.idDelObstaculo(i))
                aro(cx, cy, rx, ry, NARANJA_R, NARANJA_G, NARANJA_B, 0.18f * desvanecer, 1.2f * d * pesc, partida.idDelObstaculo(i) + 50)
            } else {
                aro(cx, cy, rx, ry, NARANJA_R, NARANJA_G, NARANJA_B, 0.12f * desvanecer, 5f * d * pesc, partida.idDelObstaculo(i))
                val dibObstaculo = dibujosDeObstaculos[partida.idDelObstaculo(i) % dibujosDeObstaculos.size]
                val latido = VibracionDeObstaculos.escalaDeDibujo(dibObstaculo.radioMaximo, ciclo.mundo.pulso)
                dibujarDibujo(dibObstaculo, cx, cy, latido * rx, latido * ry, partida.idDelObstaculo(i) * 0.7f, false, NARANJA_R, NARANJA_G, NARANJA_B, 0.95f * desvanecer, 0.45f * d * pesc, partida.idDelObstaculo(i), true)
            }
        }
        formas.end()
    }

    private fun aro(cx: Float, cy: Float, rx: Float, ry: Float, r: Float, g: Float, b: Float, a: Float, grosor: Float, semilla: Int = 0) {
        formas.setColor(r, g, b, a)
        var ax = 0f
        var ay = 0f
        val tope = TrazoAMano.radioMaximo(amplitud)
        for (k in 0..PUNTOS_DEL_CIRCULO) {
            val f = TrazoAMano.radio(k * 6.2831855f / PUNTOS_DEL_CIRCULO, semilla, tiempoMano, amplitud) / tope
            val x = cx + cosenosDelCirculo[k] * rx * f
            val y = cy + senosDelCirculo[k] * ry * f
            if (k > 0) formas.rectLine(ax, ay, x, y, max(0.8f, grosor))
            ax = x
            ay = y
        }
    }

    private fun dibujarBrillos() {
        val mundo = ciclo.mundo
        val d = Gdx.graphics.density
        val e = partida.modo.mezcla
        val m = partida.modo.mezclaOla
        lote.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE)
        lote.begin()

        puntos(mundo.inferior, mundo.perfil, true, m, VERDE_R, VERDE_G, VERDE_B, d, e)
        puntos(mundo.superior, mundo.perfil, false, m, NARANJA_R, NARANJA_G, NARANJA_B, d, e)

        for (i in 0 until partida.cantidadDeObstaculos) {
            val xn = partida.xDelObstaculo(i)
            if (xn > 1.15f || partida.resueltoElObstaculo(i)) continue
            proyectar(xn, partida.yDelObstaculo(i), e)
            val rx = partida.radioDelObstaculo(i) * (alto + (CARRETERA * ancho - alto) * e) * pesc
            val ry = partida.radioDelObstaculo(i) * alto * pesc
            val cercania = if (partida.solidoElObstaculo(i)) 1f else partida.progresoDelAviso(i)
            lote.setColor(NARANJA_R, NARANJA_G, NARANJA_B, 0.12f + 0.3f * cercania)
            lote.draw(brillo, px - rx * 2f, py - ry * 2f, rx * 4f, ry * 4f)
        }

        for (i in 0 until particulas.cantidad) {
            val vida = particulas.vida(i)
            val lado = (10f + 22f * vida) * d
            lote.setColor(VERDE_R, VERDE_G, VERDE_B, vida)
            lote.draw(brillo, particulas.x(i) - lado / 2f, particulas.y(i) - lado / 2f, lado, lado)
            lote.setColor(1f, 1f, 1f, vida * 0.8f)
            lote.draw(destello, particulas.x(i) - lado * 0.7f, particulas.y(i) - lado * 0.7f, lado * 1.4f, lado * 1.4f)
        }
        lote.end()
    }

    private fun puntos(hilo: Hilo, perfil: Perfil, abajo: Boolean, m: Float, r: Float, g: Float, b: Float, d: Float, e: Float) {
        val pulso = ciclo.mundo.pulso
        for (i in 0 until hilo.cantidad) {
            proyectar(hilo.x(i), yMezclada(hilo, perfil, i, abajo, m), e)
            val lado = 22f * d * pesc
            lote.setColor(r, g, b, 0.22f)
            lote.draw(brillo, px - lado / 2f, py - lado / 2f, lado, lado)
            val centro = 7f * d * pesc
            lote.setColor(0.6f + 0.4f * r, 0.6f + 0.4f * g, 0.6f + 0.4f * b, 0.95f)
            lote.draw(brillo, px - centro / 2f, py - centro / 2f, centro, centro)
            val esEspina = m > 0.5f && perfil.cantidad == hilo.cantidad &&
                (if (abajo) perfil.espinaDeSuelo(i) else perfil.espinaDeTecho(i))
            if (esEspina) {
                val estrella = 44f * d * pesc
                lote.setColor(1f, 1f, 1f, 0.9f * m)
                lote.draw(destello, px - estrella / 2f, py - estrella / 2f, estrella, estrella)
            } else if (i == hilo.cantidad - 1 && pulso > 0.05f) {
                val estrella = (30f + 40f * pulso) * d * pesc
                lote.setColor(r, g, b, 0.9f * pulso)
                lote.draw(destello, px - estrella / 2f, py - estrella / 2f, estrella, estrella)
            }
        }
    }

    private fun actualizarRastro(segundos: Float) {
        if (partida.modo.mezclaOla <= 0.5f) {
            rastroListo = 0
            return
        }
        relojDelRastro += segundos
        if (relojDelRastro >= PASO_DEL_RASTRO) {
            relojDelRastro = 0f
            for (i in PUNTOS_DEL_RASTRO - 1 downTo 1) rastro[i] = rastro[i - 1]
            rastro[0] = partida.ola.y
            if (rastroListo < PUNTOS_DEL_RASTRO) rastroListo++
        }
    }

    private fun dibujarJugador() {
        val d = Gdx.graphics.density
        val e = partida.modo.mezcla
        val mo = partida.modo.mezclaOla
        val mm = partida.modo.mezclaMonigote
        proyectar(MundoLateral.X_JUGADOR, partida.yDelJugador, e)
        val cx = px
        val cy = py + e * alto * 0.03f
        val alfa = alfaDelJugador()
        val aOrbe = max(0f, 1f - mo - mm - e) * alfa
        val aOla = mo * alfa
        val aMonigote = mm * alfa
        if (aOrbe > 0.01f) dibujarPoligono(cx, cy, aOrbe, d, e)
        if (aOla > 0.01f) dibujarTriangulo(cx, cy, aOla, d)
        if (aMonigote > 0.01f) dibujarMonigote(cx, cy, aMonigote, d)
    }

    private fun dibujarPoligono(cx: Float, cy: Float, a: Float, d: Float, e: Float) {
        val mundo = ciclo.mundo
        val n = partida.vertices
        val tamano = alto * TAMANO_DEL_JUGADOR
        val aplastado = apretado * apretado
        val ancha = (1f + (R_JUGADOR_X_FP * ancho / (alto * TAMANO_DEL_JUGADOR * 0.8f) - 1f) * e) * (1f + 0.22f * aplastado)
        val alta = 1f - 0.18f * aplastado
        val temblor = tamano * 0.035f * amplitud
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE)
        empezarFormas()
        for (i in 0 until n) {
            val j = (i + 1) % n
            val ri = mundo.radio(i * mundo.puntosDelPoligono / n) * tamano
            val rj = mundo.radio(j * mundo.puntosDelPoligono / n) * tamano
            val xi = cx + cosenos[n][i] * ri * ancha + TrazoAMano.ondulacion(i * 0.9f, 31, tiempoMano) * temblor
            val yi = cy + senos[n][i] * ri * alta + TrazoAMano.ondulacion(i * 0.9f + 7f, 32, tiempoMano) * temblor
            val xj = cx + cosenos[n][j] * rj * ancha + TrazoAMano.ondulacion(j * 0.9f, 31, tiempoMano) * temblor
            val yj = cy + senos[n][j] * rj * alta + TrazoAMano.ondulacion(j * 0.9f + 7f, 32, tiempoMano) * temblor
            formas.setColor(VERDE_R, VERDE_G, VERDE_B, (0.14f + 0.12f * mundo.pulso) * a)
            trazo(xi, yi, xj, yj, 9f * d)
            formas.setColor(1f, 1f, 1f, a)
            trazo(xi, yi, xj, yj, 2.2f * d)
            formas.setColor(1f, 1f, 1f, 0.18f * a)
            formas.rectLine(cx, cy, xi, yi, d)
        }
        for (g in 0 until partida.grietas) {
            val angulo = 0.7f + g * 2.3f
            var ax = cx
            var ay = cy
            for (k in 1..3) {
                val radio = tamano * (0.35f * k)
                val desvio = (if ((g + k) % 2 == 0) 1f else -1f) * tamano * 0.14f
                val x = cx + cos(angulo) * radio * ancha - sin(angulo) * desvio
                val y = cy + sin(angulo) * radio + cos(angulo) * desvio
                formas.setColor(1f, 1f, 1f, 0.95f * a)
                formas.rectLine(ax, ay, x, y, 1.8f * d)
                formas.setColor(ROJO_R, ROJO_G, ROJO_B, 0.4f * a)
                formas.rectLine(ax, ay, x, y, 5f * d)
                ax = x
                ay = y
            }
        }
        formas.end()

        lote.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE)
        lote.begin()
        for (i in 0 until n) {
            val r = mundo.radio(i * mundo.puntosDelPoligono / n) * tamano
            val x = cx + cosenos[n][i] * r * ancha + TrazoAMano.ondulacion(i * 0.9f, 31, tiempoMano) * temblor
            val y = cy + senos[n][i] * r * alta + TrazoAMano.ondulacion(i * 0.9f + 7f, 32, tiempoMano) * temblor
            val halo = 28f * d
            lote.setColor(VERDE_R, VERDE_G, VERDE_B, 0.45f * a)
            lote.draw(brillo, x - halo / 2f, y - halo / 2f, halo, halo)
            val estrella = (22f + 10f * mundo.pulso) * d
            lote.setColor(1f, 1f, 1f, a)
            lote.draw(destello, x - estrella / 2f, y - estrella / 2f, estrella, estrella)
        }
        val aura = tamano * (3f + 2f * mundo.pulso)
        lote.setColor(VERDE_R, VERDE_G, VERDE_B, (0.10f + 0.25f * mundo.pulso) * a)
        lote.draw(brillo, cx - aura * ancha, cy - aura, aura * 2f * ancha, aura * 2f)
        lote.end()
    }

    private fun dibujarOrbeDeSonido(a: Float, d: Float) {
        val mundo = ciclo.mundo
        val onda = ciclo.onda
        val n = onda.puntos
        val cx = ruta.orbeX
        val cy = ruta.orbeY
        val radio = ruta.orbeR
        val nucleo = radio * 0.36f
        val anillo = radio * (0.66f + 0.05f * mundo.pulso)
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE)
        empezarFormas()
        var ax = 0f
        var ay = 0f
        for (i in 0..n) {
            val k = i % n
            val angulo = (2.0 * PI * k / n - PI / 2).toFloat()
            val r = anillo * (1f + 0.38f * onda.amplitud(k) + 0.025f * amplitud * TrazoAMano.ondulacion(k * 0.25f, 120, tiempoMano))
            val x = cx + cos(angulo) * r
            val y = cy + sin(angulo) * r
            if (i > 0) {
                formas.setColor(VERDE_R, VERDE_G, VERDE_B, 0.24f * a)
                formas.rectLine(ax, ay, x, y, 6f * d)
                formas.setColor(0.85f, 1f, 0.93f, a)
                formas.rectLine(ax, ay, x, y, 1.8f * d)
            }
            ax = x
            ay = y
        }
        formas.end()
        lote.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE)
        lote.begin()
        lote.setColor(VERDE_R, VERDE_G, VERDE_B, (0.45f + 0.3f * mundo.pulso) * a)
        lote.draw(brillo, cx - nucleo * 3f, cy - nucleo * 3f, nucleo * 6f, nucleo * 6f)
        lote.setColor(1f, 1f, 1f, 0.95f * a)
        lote.draw(brillo, cx - nucleo, cy - nucleo, nucleo * 2f, nucleo * 2f)
        lote.end()
    }

    private fun dibujarTriangulo(cx: Float, cy: Float, a: Float, d: Float) {
        val tam = alto * 0.04f
        val subiendo = partida.ola.subiendo
        val vertical = if (partida.nave) partida.ola.velocidadVertical else (if (subiendo) 1f else -1f) * partida.velocidadDeLaOla
        val angulo = atan2(vertical * alto, ciclo.mundo.velocidad * ancho)
        val ca = cos(angulo)
        val sa = sin(angulo)
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE)
        empezarFormas()
        var ax = cx
        var ay = cy
        val paso = PASO_DEL_RASTRO * ciclo.mundo.velocidad * ancho
        for (i in 0 until rastroListo) {
            val x = cx - (i + relojDelRastro / PASO_DEL_RASTRO) * paso
            val y = rastro[i] * alto
            val fade = 1f - i.toFloat() / PUNTOS_DEL_RASTRO
            formas.setColor(CIAN_R, CIAN_G, CIAN_B, 0.25f * fade * a)
            formas.rectLine(ax, ay, x, y, 9f * d)
            formas.setColor(0.8f, 1f, 1f, 0.95f * fade * a)
            formas.rectLine(ax, ay, x, y, 2.4f * d)
            ax = x
            ay = y
        }
        if (partida.nave) {
            val lado = tam * 0.95f
            val ux = ca * lado
            val uy = sa * lado
            val vx = -sa * lado
            val vy = ca * lado
            val dibNave = Dibujos.de("ship")
            val anchoNave = tam * 3.4f
            val altoNave = anchoNave * dibNave.alto / dibNave.ancho
            dibujarDibujo(dibNave, cx, cy, anchoNave, altoNave, angulo, partida.ola.invertida, CIAN_R, CIAN_G, CIAN_B, 0.14f * a, 3.2f * d, 17)
            dibujarDibujo(dibNave, cx, cy, anchoNave, altoNave, angulo, partida.ola.invertida, 1f, 1f, 1f, a, 1.0f * d, 17)
            if (subiendo) {
                formas.setColor(NARANJA_R, NARANJA_G, NARANJA_B, 0.8f * a)
                formas.triangle(cx - ux - vx * 0.5f, cy - uy - vy * 0.5f, cx - ux + vx * 0.5f, cy - uy + vy * 0.5f, cx - ux * 2.2f, cy - uy * 2.2f)
            }
            formas.end()
            lote.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE)
            lote.begin()
            val aura = tam * 4f
            lote.setColor(CIAN_R, CIAN_G, CIAN_B, 0.3f * a)
            lote.draw(brillo, cx - aura / 2f, cy - aura / 2f, aura, aura)
            lote.end()
            return
        }
        val dibOla = Dibujos.de("wave")
        val anchoOla = tam * 2.6f
        val altoOla = anchoOla * dibOla.alto / dibOla.ancho
        val invertida = partida.ola.invertida
        formas.setColor(CIAN_R, CIAN_G, CIAN_B, 0.1f * a)
        dibujarDibujo(dibOla, cx, cy, anchoOla, altoOla, angulo, invertida, CIAN_R, CIAN_G, CIAN_B, 0.12f * a, 3.5f * d, 11)
        dibujarDibujo(dibOla, cx, cy, anchoOla, altoOla, angulo, invertida, 1f, 1f, 1f, a, 1.0f * d, 11)
        formas.end()
        lote.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE)
        lote.begin()
        val halo = tam * 5f
        lote.setColor(CIAN_R, CIAN_G, CIAN_B, 0.4f * a)
        lote.draw(brillo, cx - halo / 2f, cy - halo / 2f, halo, halo)
        lote.end()
    }

    private fun dibujarSeguidor() {
        val s = partida.seguidor
        if (s.fase == FaseDelSeguidor.AUSENTE) return
        val d = Gdx.graphics.density
        val e = partida.modo.mezcla
        proyectar(s.x, s.y, e)
        val cx = px
        val cy = py
        val rx = Seguidor.RADIO * (alto + (CARRETERA * ancho - alto) * e) * pesc
        val ry = Seguidor.RADIO * alto * pesc
        val reloj = (partida.tiempoMs / 1000.0).toFloat()
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE)
        empezarFormas()
        if (s.fase == FaseDelSeguidor.AVISO || s.fase == FaseDelSeguidor.FIJO) {
            val largo = 0.7f
            val destinoX = s.x + cos(s.angulo) * largo / partida.aspecto
            val destinoY = s.y + sin(s.angulo) * largo
            val xi = cx
            val yi = cy
            proyectar(destinoX, destinoY, e)
            val a = if (s.fase == FaseDelSeguidor.AVISO) 0.35f + 0.3f * abs(sin(reloj * 18f)) else 0.18f
            formas.setColor(SEGUIDOR_R, SEGUIDOR_G, SEGUIDOR_B, a)
            trazo(xi, yi, px, py, 2f * d)
        }
        val pulso = if (s.fase == FaseDelSeguidor.AVISO) 1.4f + 0.4f * sin(reloj * 24f) else 1.2f
        val fantasma = if (s.fase == FaseDelSeguidor.SIGUIENDO) 0.45f else 1f
        aro(cx, cy, rx * pulso, ry * pulso, SEGUIDOR_R, SEGUIDOR_G, SEGUIDOR_B, 0.3f * fantasma, 2f * d * pesc)
        val dibSeguidor = dibujosDeSeguidores[s.modelo]
        val anchoSeguidor = 5.2f * rx
        val altoSeguidor = anchoSeguidor * dibSeguidor.alto / dibSeguidor.ancho
        dibujarDibujo(dibSeguidor, cx, cy, anchoSeguidor, altoSeguidor, s.angulo - PI.toFloat(), false, SEGUIDOR_R, SEGUIDOR_G, SEGUIDOR_B, 0.16f * fantasma, 3.4f * d * pesc, 23 + s.modelo)
        dibujarDibujo(dibSeguidor, cx, cy, anchoSeguidor, altoSeguidor, s.angulo - PI.toFloat(), false, 1f, 0.85f, 0.95f, 0.95f * fantasma, 0.5f * d * pesc, 23 + s.modelo)
        formas.end()
        lote.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE)
        lote.begin()
        lote.setColor(SEGUIDOR_R, SEGUIDOR_G, SEGUIDOR_B, 0.4f * fantasma)
        lote.draw(brillo, cx - rx * 3f, cy - ry * 3f, rx * 6f, ry * 6f)
        lote.end()
    }

    private fun tinteDeTecla(k: Int): FloatArray = tintesDelPiano[k]

    private fun etiquetaDeTecla(k: Int): String = ETIQUETAS_DEL_PIANO[k]

    private fun rectanguloAMano(x: Float, y: Float, w: Float, h: Float, semilla: Int, a: Float, grosor: Float) {
        val pasos = 8
        var k = 0
        while (k < 4) {
            val x0 = if (k == 0 || k == 3) x else x + w
            val y0 = if (k == 0 || k == 1) y else y + h
            val x1 = if (k == 0) x + w else if (k == 1) x + w else if (k == 2) x else x
            val y1 = if (k == 0) y else if (k == 1) y + h else if (k == 2) y + h else y
            var ax = x0
            var ay = y0
            for (i in 1..pasos) {
                val t = i.toFloat() / pasos
                val bx = x0 + (x1 - x0) * t + TrazoAMano.ondulacion(i * 0.9f + k * 5f, semilla, tiempoMano) * 2.2f * amplitud
                val by = y0 + (y1 - y0) * t + TrazoAMano.ondulacion(i * 0.9f + k * 5f + 9f, semilla + 3, tiempoMano) * 2.2f * amplitud
                formas.rectLine(ax, ay, bx, by, grosor)
                ax = bx
                ay = by
            }
            k++
        }
    }

    private fun dibujarNotas() {
        val modo = partida.modo
        val a = if (modo.enPrimeraPersona) modo.mezcla else 0f
        if (a <= 0.02f) return
        val d = Gdx.graphics.density
        val n = CARRILES_DEL_PIANO_FIJOS
        val anchoDeLaPista = ancho * RutaDeToques.ANCHO_DE_PISTA
        val x0 = ancho * 0.5f - anchoDeLaPista / 2f
        val ancha = anchoDeLaPista / n
        val abajo = alto * RutaDeToques.TECLA_ABAJO
        val altura = alto * RutaDeToques.TECLA_ALTO
        val lider = partida.bandaLider
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE)
        empezarFormas()
        for (k in 0 until n) {
            val t = tinteDeTecla(k)
            val activa = k != 1 || partida.carrilesActivos >= 3
            val kx = x0 + k * ancha + 6f * d
            val kw = ancha - 12f * d
            if (!activa) {
                formas.setColor(t[0], t[1], t[2], 0.3f * a)
                val trozo = 14f * d
                var u = 0f
                while (u < kw) {
                    val fin = min(u + trozo * 0.5f, kw)
                    formas.rectLine(kx + u, abajo, kx + fin, abajo, 1.2f * d)
                    formas.rectLine(kx + u, abajo + altura, kx + fin, abajo + altura, 1.2f * d)
                    u += trozo
                }
                var v = 0f
                while (v < altura) {
                    val fin = min(v + trozo * 0.5f, altura)
                    formas.rectLine(kx, abajo + v, kx, abajo + fin, 1.2f * d)
                    formas.rectLine(kx + kw, abajo + v, kx + kw, abajo + fin, 1.2f * d)
                    v += trozo
                }
                val lx = kx + kw / 2f
                val ly = abajo + altura * 0.5f - 22f * d
                formas.setColor(t[0], t[1], t[2], 0.5f * a)
                formas.rectLine(lx - 6f * d, ly, lx + 6f * d, ly, 1.6f * d)
                formas.rectLine(lx - 6f * d, ly - 9f * d, lx + 6f * d, ly - 9f * d, 1.6f * d)
                formas.rectLine(lx - 6f * d, ly, lx - 6f * d, ly - 9f * d, 1.6f * d)
                formas.rectLine(lx + 6f * d, ly, lx + 6f * d, ly - 9f * d, 1.6f * d)
                formas.rectLine(lx - 4f * d, ly, lx - 4f * d, ly + 5f * d, 1.4f * d)
                formas.rectLine(lx + 4f * d, ly, lx + 4f * d, ly + 5f * d, 1.4f * d)
                formas.rectLine(lx - 4f * d, ly + 5f * d, lx + 4f * d, ly + 5f * d, 1.4f * d)
                continue
            }
            val extra = destelloDelCarril[k]
            val foco = if (k == lider) 1f else 0.4f
            val abajoPulsada = if (teclaPulsada[k]) 1f else 0f
            val luz = max(extra, abajoPulsada)
            formas.setColor(t[0], t[1], t[2], (0.04f + 0.14f * foco + 0.34f * luz) * a)
            formas.rect(kx, abajo, kw, altura)
            formas.setColor(t[0], t[1], t[2], (0.8f + 0.2f * luz) * foco * a)
            rectanguloAMano(kx, abajo, kw, altura, 70 + k, 1f, (1.6f + 1.2f * foco + 1.8f * extra + 1.6f * abajoPulsada) * d)
            val anillo = anilloDelCarril[k]
            if (anillo > 0f) {
                val p = 1f - anillo
                val cx = x0 + (k + 0.5f) * ancha
                val cy = abajo + altura * 0.5f
                val rx = ancha * (0.2f + 0.45f * p)
                val ry = rx * 0.7f
                formas.setColor(1f, 1f, 1f, 0.85f * anillo * a)
                val pasos = 24
                var ax0 = cx + rx
                var ay0 = cy
                for (i in 1..pasos) {
                    val ang = (i.toFloat() / pasos) * 2f * PI.toFloat()
                    val bx = cx + cos(ang) * rx
                    val by = cy + sin(ang) * ry
                    formas.rectLine(ax0, ay0, bx, by, 2.4f * d)
                    ax0 = bx
                    ay0 = by
                }
            }
        }
        formas.end()
        lote.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA)
        lote.begin()
        for (k in 0 until n) {
            val t = tinteDeTecla(k)
            val activa = k != 1 || partida.carrilesActivos >= 3
            fuentePequena.setColor(t[0], t[1], t[2], a * (if (!activa) 0.55f else if (k == lider) 1f else 0.5f))
            val yTexto = abajo + altura * 0.5f + fuentePequena.capHeight / 2f + (if (activa) 0f else 6f * d)
            fuentePequena.draw(lote, etiquetaDeTecla(k), x0 + k * ancha, yTexto, ancha, Align.center, false)
        }
        lote.end()
    }

    private fun dibujarPistaDelMonigote() {
        val mm = partida.modo.mezclaMonigote
        if (mm <= 0.02f) return
        val d = Gdx.graphics.density
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE)
        empezarFormas()
        val ySuelo = (Monigote.SUELO_Y - Monigote.RADIO) * alto
        val yTecho = (Monigote.TECHO_Y + Monigote.RADIO) * alto
        formas.setColor(VERDE_R, VERDE_G, VERDE_B, 0.12f * mm)
        formas.rectLine(0f, ySuelo, ancho, ySuelo, 8f * d)
        formas.setColor(NARANJA_R, NARANJA_G, NARANJA_B, 0.12f * mm)
        formas.rectLine(0f, yTecho, ancho, yTecho, 8f * d)
        formas.setColor(VERDE_R, VERDE_G, VERDE_B, 0.95f * mm)
        trazo(0f, ySuelo, ancho, ySuelo, 2.4f * d)
        formas.setColor(NARANJA_R, NARANJA_G, NARANJA_B, 0.95f * mm)
        trazo(0f, yTecho, ancho, yTecho, 2.4f * d)
        val pinchos = partida.pinchos
        for (i in 0 until pinchos.cantidad) {
            val xn = partida.xDelPincho(i)
            if (xn > 1.12f || xn < -0.1f) continue
            val enElTecho = pinchos.enElTecho(i)
            val base = if (enElTecho) yTecho else ySuelo
            val signo = if (enElTecho) -1f else 1f
            val x = xn * ancho
            val mitad = ancho * 0.017f
            val altura = Pinchos.ALTURA * alto
            val atenuado = if (pinchos.resuelto(i)) 0.35f else 1f
            formas.setColor(NARANJA_R, NARANJA_G, NARANJA_B, 0.25f * mm * atenuado)
            formas.triangle(x - mitad, base, x + mitad, base, x, base + signo * altura)
            formas.setColor(NARANJA_R, NARANJA_G, NARANJA_B, 0.95f * mm * atenuado)
            trazo(x - mitad, base, x, base + signo * altura, 2.6f * d)
            trazo(x, base + signo * altura, x + mitad, base, 2.6f * d)
            trazo(x - mitad, base, x + mitad, base, 2.6f * d)
        }
        formas.end()
    }

    private fun dibujarMonigote(cx: Float, cy: Float, a: Float, d: Float) {
        val m = partida.monigote
        val signo = if (m.invertido) -1f else 1f
        val u = alto * 0.07f
        val fase = if (m.enSuelo) reloj * 11f else 0f
        val paso = if (m.enSuelo) sin(fase) else 0.9f
        val contrapaso = if (m.enSuelo) -paso else -0.5f
        val aplastado = apretado * apretado
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE)
        empezarFormas()
        val baseY = cy - signo * u * 0.55f
        val cabezaY = baseY + signo * u * 1.95f
        val rojo = 0.85f + 0.15f * aplastado
        val dibMonigote = Dibujos.de("stickman")
        val altoMonigote = alto * 0.125f * (1f - 0.2f * aplastado)
        val anchoMonigote = altoMonigote * dibMonigote.ancho / dibMonigote.alto * (1f + 0.3f * aplastado)
        val rebote = if (m.enSuelo) sin(reloj * 11f) * u * 0.05f else 0f
        val inclinacion = if (m.planeando && !m.enSuelo) 0.18f * signo else 0f
        val centroY = baseY + signo * altoMonigote / 2f + rebote
        dibujarDibujo(dibMonigote, cx, centroY, anchoMonigote, altoMonigote, inclinacion, m.invertido, VERDE_R, VERDE_G, VERDE_B, 0.14f * a, 3.4f * d, 31)
        dibujarDibujo(dibMonigote, cx, centroY, anchoMonigote, altoMonigote, inclinacion, m.invertido, 1f, rojo, rojo, a, 1.0f * d, 31)
        if (m.planeando && !m.enSuelo) {
            formas.setColor(1f, 1f, 1f, 0.5f * a)
            trazo(cx - anchoMonigote * 0.9f, centroY + signo * altoMonigote * 0.55f, cx + anchoMonigote * 0.9f, centroY + signo * altoMonigote * 0.55f, 1.8f * d)
        }
        formas.end()
        lote.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE)
        lote.begin()
        val aura = u * 3.2f
        lote.setColor(VERDE_R, VERDE_G, VERDE_B, 0.25f * a)
        lote.draw(brillo, cx - aura / 2f, centroDelAura(baseY, cabezaY) - aura / 2f, aura, aura)
        lote.end()
    }

    private fun centroDelAura(a: Float, b: Float): Float = (a + b) / 2f

    private fun dibujarPortal() {
        if (!partida.hayPortal) return
        val xn = partida.xDelPortal()
        if (xn > 1.15f) return
        val d = Gdx.graphics.density
        val e = partida.modo.mezcla
        proyectar(xn, partida.yDelPortal, e)
        val cx = px
        val cy = py
        val rx = Partida.PORTAL_RADIO * (alto + (CARRETERA * ancho - alto) * e) * pesc
        val ry = Partida.PORTAL_RADIO * alto * pesc
        val fase = reloj * 2.4f
        val r = 0.55f + 0.45f * sin(fase)
        val g = 0.55f + 0.45f * sin(fase + 2.094f)
        val b = 0.55f + 0.45f * sin(fase + 4.189f)
        val latido = 0.5f + 0.5f * sin(reloj * 6f)
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE)
        empezarFormas()
        formas.setColor(r, g, b, 0.22f + 0.12f * latido)
        formas.ellipse(cx - rx, cy - ry, 2f * rx, 2f * ry)
        val dibOrbe = Dibujos.de("orb_spiral")
        val lado = 2.5f * rx
        dibujarDibujo(dibOrbe, cx, cy, lado, lado * (ry / rx) * dibOrbe.alto / dibOrbe.ancho, reloj * 1.3f, false, r, g, b, 0.18f + 0.1f * latido, 3.2f * d * pesc, 200)
        dibujarDibujo(dibOrbe, cx, cy, lado, lado * (ry / rx) * dibOrbe.alto / dibOrbe.ancho, reloj * 1.3f, false, 1f, 1f, 1f, 0.92f, 0.5f * d * pesc, 200)
        formas.end()
    }

    private fun dibujarRastro() {
        val rastro = partida.rastro
        if (rastro.cantidad < 2) return
        val d = Gdx.graphics.density
        val e = partida.modo.mezcla
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE)
        empezarFormas()
        for (i in 1 until rastro.cantidad) {
            if (!rastro.enlazado(i)) continue
            proyectar(rastro.x(i - 1), rastro.y(i - 1), e)
            val ax = px
            val ay = py
            val sa = pesc
            proyectar(rastro.x(i), rastro.y(i), e)
            val grosor = max(1f, d * (1f + 0.5f * (sa + pesc)))
            formas.setColor(VIOLETA_R, VIOLETA_G, VIOLETA_B, 0.06f)
            formas.rectLine(ax, ay, px, py, grosor * 3f)
            formas.setColor(1f, 1f, 1f, 0.25f)
            formas.rectLine(ax, ay, px, py, grosor * 1f)
        }
        formas.end()
    }

    private fun dibujarBarraDeVida(hud: Float) {
        val d = Gdx.graphics.density
        val x0 = margenIzquierdo + 24f * d
        val y0 = alto - margenSuperior - 64f * d
        val largo = 180f * d
        val grueso = 9f * d
        val salud = partida.salud
        val tono = if (salud > 0.4f) 0f else if (salud > 0.2f) 0.5f else 1f
        formas.setColor(TINTA_R, TINTA_G, TINTA_B, 0.18f * hud)
        formas.rect(x0, y0, largo, grueso)
        formas.setColor(0.2f + 0.8f * tono, 0.9f - 0.55f * tono, 0.4f - 0.2f * tono, 0.9f * hud)
        formas.rect(x0, y0, largo * salud, grueso)
        formas.setColor(TINTA_R, TINTA_G, TINTA_B, 0.7f * hud)
        formas.rectLine(x0, y0, x0 + largo, y0, 1.2f * d)
        formas.rectLine(x0, y0 + grueso, x0 + largo, y0 + grueso, 1.2f * d)
        formas.rectLine(x0, y0, x0, y0 + grueso, 1.2f * d)
        formas.rectLine(x0 + largo, y0, x0 + largo, y0 + grueso, 1.2f * d)
    }

    private fun dibujarMusica() {
        val d = Gdx.graphics.density
        val enJuego = menu.pantalla == Pantalla.JUEGO
        val a = (if (enJuego) 0.55f else 0.9f) * (if (menu.pantalla == Pantalla.SALIENDO) 0.55f + 0.45f * menu.visibilidad else 1f)
        val radio = ruta.botonR
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA)
        empezarFormas()
        for (i in 0 until 3) {
            val cx = ruta.xDelBoton(i)
            val cy = ruta.yDelBoton()
            elipseAMano(cx, cy, radio * 1.05f, radio, 40 + i, TINTA_R, TINTA_G, TINTA_B, a, d * 0.8f)
            formas.setColor(TINTA_R, TINTA_G, TINTA_B, a)
            val t = radio * 0.42f
            when (i) {
                RutaDeToques.ANTERIOR -> {
                    formas.rect(cx - t * 1.1f, cy - t, t * 0.35f, t * 2f)
                    formas.triangle(cx + t * 1.1f, cy + t, cx + t * 1.1f, cy - t, cx - t * 0.6f, cy)
                }
                RutaDeToques.SIGUIENTE -> {
                    formas.rect(cx + t * 0.75f, cy - t, t * 0.35f, t * 2f)
                    formas.triangle(cx - t * 1.1f, cy + t, cx - t * 1.1f, cy - t, cx + t * 0.6f, cy)
                }
                else -> {
                    if (ciclo.suena) {
                        formas.rect(cx - t * 0.8f, cy - t, t * 0.55f, t * 2f)
                        formas.rect(cx + t * 0.25f, cy - t, t * 0.55f, t * 2f)
                    } else {
                        formas.triangle(cx - t * 0.7f, cy + t, cx - t * 0.7f, cy - t, cx + t * 1.1f, cy)
                    }
                }
            }
        }
        elipseAMano(ruta.orbeX, ruta.orbeY, ruta.orbeR * 1.1f, ruta.orbeR * 1.1f, 51, TINTA_R, TINTA_G, TINTA_B, a * 0.7f, d * 0.8f)
        formas.end()
        dibujarOrbeDeSonido(a, d)
    }

    private fun dibujarPanel() {
        val d = Gdx.graphics.density
        val v = menu.visibilidad
        val enPanel = menu.pantalla != Pantalla.JUEGO
        val hud = when (menu.pantalla) {
            Pantalla.JUEGO -> 1f
            Pantalla.SALIENDO -> 1f - v
            else -> 0f
        }
        val subida = (1f - v) * alto * 0.5f
        val centro = ancho / 2f
        val enFin = menu.pantalla == Pantalla.FIN

        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA)
        empezarFormas()
        if (enPanel && v > 0f) {
            formas.setColor(FONDO, FONDO, FONDO, (if (enFin) 0.6f else 0.38f) * v)
            formas.rect(0f, 0f, ancho, alto)
        }
        if (enPanel) {
            lineaOndulada(centro - ancho * 0.22f, centro + ancho * 0.22f, alto * 0.775f + subida, 11, TINTA_R, TINTA_G, TINTA_B, 0.8f * v, d)
            for (i in 0 until cantidadDeBotones) {
                val principal = botonId[i] == B_JUGAR || botonId[i] == B_OTRA_VEZ || botonId[i] == B_PERMISO || botonId[i] == B_AJUSTES || botonId[i] == B_REINTENTAR
                val a = (if (botonOcupado[i]) 0.45f else 1f) * v
                if (principal) elipseAMano(botonX[i], botonY[i], botonRx[i], botonRy[i], botonId[i] * 17 + 3, VERDE_R, VERDE_G, VERDE_B, a, d, v)
                else elipseAMano(botonX[i], botonY[i], botonRx[i], botonRy[i], botonId[i] * 17 + 3, TINTA_R, TINTA_G, TINTA_B, a, d, v)
            }
        }
        val ficha = if (hud > 0f) puente.musicaSonando else null
        if (ficha != null && ficha.duracionMs > 0L) {
            val x0 = margenIzquierdo + 24f * d + 92f * d
            val x1 = ancho * 0.5f - 12f * d
            val yBarra = 14f * d
            formas.setColor(TINTA_R, TINTA_G, TINTA_B, 0.22f * hud)
            formas.rectLine(x0, yBarra, x1, yBarra, 2f * d)
            formas.setColor(VERDE_R, VERDE_G, VERDE_B, 0.9f * hud)
            formas.rectLine(x0, yBarra, x0 + (x1 - x0) * ficha.progreso(), yBarra, 3f * d)
        }
        if (hud > 0f) {
            dibujarBarras(hud, d)
            dibujarBarraDeVida(hud)
        }
        formas.end()

        lote.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA)
        lote.begin()
        if (enPanel && !enFin) {
            fuenteTitulo.setColor(TINTA_R, TINTA_G, TINTA_B, v)
            fuenteTitulo.draw(lote, "Juego de ritmo", 0f, alto * 0.90f + subida, ancho, Align.center, false)
            fuentePequena.setColor(VERDE_R, VERDE_G, VERDE_B, 0.85f * v)
            fuentePequena.draw(lote, textoDeVersion, 0f, alto * 0.745f + subida, ancho, Align.center, false)
            fuenteCuerpo.setColor(TINTA_R, TINTA_G, TINTA_B, v)
            val aviso = puente.avisoDeActualizacion
            val sugerencia = if (puente.oidoDisponible && ciclo.estado != Estado.OYENDO) mensaje(ciclo.estado) else ""
            if (puente.etiquetaDeSincronia.isNotEmpty()) {
                fuentePequena.setColor(TINTA_R, TINTA_G, TINTA_B, 0.85f * v)
                fuentePequena.draw(lote, puente.etiquetaDeSincronia, sincroX, sincroY + fuentePequena.capHeight / 2f, ancho, Align.left, false)
            }
            val yDelTexto = alto * 0.20f
            fuenteCuerpo.draw(lote, textoDeEstado, 0f, yDelTexto + subida, ancho, Align.center, false)
            if (aviso.isNotEmpty()) fuentePequena.draw(lote, aviso, 0f, yDelTexto - alto * 0.07f + subida, ancho, Align.center, false)
            if (sugerencia.isNotEmpty() && textoDeEstado.isEmpty()) {
                fuentePequena.setColor(TINTA_R, TINTA_G, TINTA_B, 0.8f * v)
                fuentePequena.draw(lote, sugerencia, 0f, alto * 0.20f + subida, ancho, Align.center, false)
            }
        }
        if (enFin) {
            fuenteTitulo.setColor(TINTA_R, TINTA_G, TINTA_B, v)
            fuenteTitulo.draw(lote, "Se acabó", 0f, alto * 0.90f + subida, ancho, Align.center, false)
            fuenteCuerpo.setColor(TINTA_R, TINTA_G, TINTA_B, v)
            fuenteCuerpo.draw(lote, textoDeTiempo, 0f, alto * 0.68f + subida, ancho, Align.center, false)
            fuenteCuerpo.draw(lote, textoFinal, 0f, alto * 0.58f + subida, ancho, Align.center, false)
        }
        for (i in 0 until cantidadDeBotones) {
            val fuente = if (botonGrande[i]) fuenteTitulo else fuenteCuerpo
            val principal = botonId[i] == B_JUGAR || botonId[i] == B_OTRA_VEZ || botonId[i] == B_PERMISO || botonId[i] == B_AJUSTES || botonId[i] == B_REINTENTAR
            val a = (if (botonOcupado[i]) 0.45f else 1f) * v
            if (principal) fuente.setColor(VERDE_R, VERDE_G, VERDE_B, a) else fuente.setColor(TINTA_R, TINTA_G, TINTA_B, a)
            fuente.draw(lote, botonTexto[i], botonX[i] - botonRx[i], botonY[i] + fuente.capHeight / 2f, botonRx[i] * 2f, Align.center, false)
        }
        if (hud > 0f) {
            val modo = partida.modo
            val aviso = when {
                ciclo.estado != Estado.OYENDO -> mensaje(ciclo.estado)
                partida.giroProximo -> TEXTO_GIRO
                partida.fase == FaseDePartida.CALMA -> TEXTO_BUSCANDO
                modo.enOla && !modo.transitando && modo.segundosEnElModo < 6f -> if (partida.nave) TEXTO_NAVE else TEXTO_OLA
                modo.enMonigote && !modo.transitando && modo.segundosEnElModo < 6f -> TEXTO_MONIGOTE
                modo.enPrimeraPersona && !modo.transitando && partida.pistaDelPiano == Partida.PISTA_TECLA_NUEVA -> TEXTO_PIANO_NUEVA
                modo.enPrimeraPersona && !modo.transitando && partida.pistaDelPiano == Partida.PISTA_INICIAL ->
                    if (partida.carrilesActivos < 3) TEXTO_PIANO_BLOQUEADA else TEXTO_PIANO
                else -> ""
            }
            fuenteCuerpo.setColor(TINTA_R, TINTA_G, TINTA_B, hud)
            val anchoDelAviso = ruta.panelIzquierda - margenIzquierdo - 64f * d
            fuenteCuerpo.draw(lote, aviso, margenIzquierdo + 32f * d, alto - margenSuperior - 110f * d, anchoDelAviso, Align.center, true)
            fuentePequena.setColor(VERDE_R, VERDE_G, VERDE_B, 0.95f * hud)
            fuentePequena.draw(lote, textoDePuntos, margenIzquierdo + 24f * d, alto - margenSuperior - 38f * d, ancho, Align.left, false)
            if (!partida.modo.enOla && !partida.modo.enPrimeraPersona) fuentePequena.draw(lote, textoDeRacha, margenIzquierdo + 24f * d, alto - margenSuperior - 12f * d, ancho, Align.left, false)
            if (partida.modo.enPrimeraPersona) fuentePequena.draw(lote, textoDeNotas, margenIzquierdo + 24f * d, alto - margenSuperior - 12f * d, ancho, Align.left, false)
        }
        if (hud > 0f) {
            val ficha = puente.musicaSonando
            if (ficha != null) {
                val segundo = (ficha.posicionMs / 1000L)
                if (segundo != segundoDeLaFicha || ficha.titulo != tituloDeLaFicha) {
                    segundoDeLaFicha = segundo
                    tituloDeLaFicha = ficha.titulo
                    textoDeLaPosicion = FichaDeMusica.tiempoComoTexto(ficha.posicionMs) + if (ficha.duracionMs > 0L) " / " + FichaDeMusica.tiempoComoTexto(ficha.duracionMs) else ""
                    textoDeLaCancion = ficha.lineaDeTitulo() + if (ficha.aplicacion.isNotEmpty()) "  ·  " + ficha.aplicacion else ""
                }
                fuentePequena.setColor(TINTA_R, TINTA_G, TINTA_B, 0.85f * hud)
                fuentePequena.draw(lote, textoDeLaPosicion, margenIzquierdo + 24f * d, 14f * d + fuentePequena.capHeight / 2f, ancho, Align.left, false)
                fuentePequena.draw(lote, textoDeLaCancion, ancho * 0.5f, 14f * d + fuentePequena.capHeight / 2f, ancho * 0.5f - margenDerecho - 24f * d, Align.right, false)
            }
        }
        if (gradoTiempo > 0f) {
            val t = 1f - gradoTiempo / GRADO_SEGUNDOS
            when (gradoColor) {
                0 -> fuenteCuerpo.setColor(1f, 0.85f, 0.35f, min(1f, gradoTiempo / 0.3f))
                1 -> fuenteCuerpo.setColor(CIAN_R, CIAN_G, CIAN_B, min(1f, gradoTiempo / 0.3f))
                else -> fuenteCuerpo.setColor(ROJO_R, ROJO_G, ROJO_B, min(1f, gradoTiempo / 0.3f))
            }
            val ancho0 = 220f * d
            fuenteCuerpo.draw(lote, gradoTexto, gradoX - ancho0 / 2f, alto * 0.34f + t * alto * 0.14f, ancho0, Align.center, false)
        }
        fuentePequena.setColor(VERDE_R, VERDE_G, VERDE_B, 0.6f)
        lote.end()
    }

    private fun elipseAMano(cx: Float, cy: Float, rx: Float, ry: Float, semilla: Int, r: Float, g: Float, b: Float, a: Float, d: Float, progreso: Float = 1f) {
        val barrido = 2f * PI.toFloat() + TrazoAMano.SOLAPE_EN_RADIANES
        var ax = 0f
        var ay = 0f
        val hasta = (progreso.coerceIn(0f, 1f) * TrazoAMano.PUNTOS).toInt()
        for (k in 0..hasta) {
            val t = k.toFloat() / TrazoAMano.PUNTOS
            val angulo = INICIO_DEL_TRAZO + t * barrido
            val f = TrazoAMano.radio(angulo, semilla, tiempoMano, amplitud) * TrazoAMano.cierre(t)
            val x = cx + cos(angulo) * rx * f
            val y = cy + sin(angulo) * ry * f
            if (k > 0) {
                formas.setColor(r, g, b, a * 0.14f)
                formas.rectLine(ax, ay, x, y, 7f * d)
                formas.setColor(r, g, b, a)
                formas.rectLine(ax, ay, x, y, 2.4f * d)
            }
            ax = x
            ay = y
        }
    }

    private fun lineaOndulada(x1: Float, x2: Float, y: Float, semilla: Int, r: Float, g: Float, b: Float, a: Float, d: Float) {
        val paso = 20f * d
        var x = x1
        var ay = y + TrazoAMano.ondulacion(x / ancho * 3f, semilla, tiempoMano) * 3f * d * amplitud
        formas.setColor(r, g, b, a)
        while (x < x2) {
            val siguiente = min(x2, x + paso)
            val by = y + TrazoAMano.ondulacion(siguiente / ancho * 3f, semilla, tiempoMano) * 3f * d * amplitud
            formas.rectLine(x, ay, siguiente, by, 2.2f * d)
            x = siguiente
            ay = by
        }
    }

    override fun pause() {}

    override fun resume() {
        if (primerResume) {
            primerResume = false
            return
        }
        if (!::fuenteTitulo.isInitialized) return
        fuenteTitulo.dispose()
        fuenteCuerpo.dispose()
        fuentePequena.dispose()
        crearFuentes()
    }

    override fun dispose() {
        formas.dispose()
        lote.dispose()
        fuenteTitulo.dispose()
        fuenteCuerpo.dispose()
        fuentePequena.dispose()
        brillo.dispose()
        pixmapDelBrillo.dispose()
        destello.dispose()
        pixmapDelDestello.dispose()
    }

    private companion object {
        const val MAXIMO_DE_DEDOS = 6
        const val B_MUSICA = 12
        const val B_SINCRO_MENOS = 10
        const val B_SINCRO_MAS = 11
        const val TEXTO_PERFECTO = "Great"
        const val TEXTO_BIEN = "Great"
        const val TEXTO_FALLO = "Bad"
        val ETIQUETAS_DEL_PIANO = arrayOf("Graves", "Medios", "Agudos")
        const val GRADO_SEGUNDOS = 0.8f
        const val PUNTOS_DEL_RASTRO = 28
        const val PASO_DEL_RASTRO = 0.03f
        const val RADIO_DEL_NUCLEO = 0.042f
        const val SEGUIDOR_R = 1f
        const val SEGUIDOR_G = 0.35f
        const val SEGUIDOR_B = 0.72f
        const val MAXIMO_DE_BOTONES = 5
        const val B_JUGAR = 1
        const val B_PERMISO = 2
        const val B_AJUSTES = 3
        const val B_REINTENTAR = 4
        const val B_BUSCAR = 5
        const val B_DESCARGAR = 6
        const val B_INSTALAR = 7
        const val B_OTRA_VEZ = 8
        const val B_MENU = 9
        const val INICIO_DEL_TRAZO = 0.6f
        const val FONDO = 0.055f
        const val TINTA_R = 0.93f
        const val TINTA_G = 0.93f
        const val TINTA_B = 0.89f
        const val TEXTO_BUSCANDO = "Buscando el ritmo…\nArrastra el dedo para moverte"
        const val TEXTO_NIVEL = "¡Nueva tecla!"
        const val TEXTO_MONIGOTE = "Monigote: toca para saltar y otra vez para el doble salto, mantén para planear y arrastra arriba o abajo para cambiar la gravedad"
        const val TEXTO_GIRO = "¡La gravedad se invierte!"
        const val TEXTO_NAVE = "Nave: mantén el dedo para subir y suéltalo para caer"
        const val TEXTO_OLA = "Ola: mantén el dedo para subir y suéltalo para bajar"
        const val TEXTO_PIANO = "Piano de oído: bombo en Graves, platillos en Agudos, voz en Medios. Si el sonido dura, mantén la tecla"
        const val TEXTO_PIANO_BLOQUEADA = "Piano de oído: bombo en Graves, platillos en Agudos. Medios se desbloquea con buena racha"
        const val TEXTO_PIANO_NUEVA = "Medios desbloqueada: voces y guitarras. Tócala cuando las oigas"
        const val CARACTERES_EXTRA = "áéíóúüñÁÉÍÓÚÜÑ¿¡…·–—«»"
        const val TITULO_SP = 46f
        const val CUERPO_SP = 24f
        const val PEQUENO_SP = 16f
        const val PUNTOS_DEL_CIRCULO = 14
        const val SEPARACION_DE_REJILLA = 0.1f
        const val TAMANO_DEL_JUGADOR = 0.06f
        const val GANANCIA_DEL_DEDO = 1.4f
        const val PISO = 0.14f
        const val CIMA = 0.86f
        const val NITIDEZ_DEL_BRILLO = 0.45f
        const val NITIDEZ_DEL_DESTELLO = 0.6f
        const val UMBRAL_DEL_GESTO = 0.1f
        const val CARRILES_DEL_PIANO_FIJOS = 3
        const val RADIO_DE_NOTA = 0.085f
        const val DESTELLO_SEGUNDOS = 0.18f
        const val ANILLO_SEGUNDOS = 0.35f
        const val CARRETERA = RutaDeToques.ANCHO_DE_PISTA
        const val PASOS_DEL_TRAZO = 28
        const val CANTIDAD_DE_BARRAS = 15
        const val RADIO_BASE_DEL_ESPECTRO = 0.35f
        const val SEPARACION_DEL_TRAZO = 0.03f
        const val ALTO_DEL_SONIDO = 0.05f
        const val ALTO_DEL_JUGADOR = 0.11f
        const val PISO_DEL_SONIDO = 0.35f
        const val AMBAR_R = 1f
        const val AMBAR_G = 0.85f
        const val AMBAR_B = 0.35f
        const val R_JUGADOR_X_FP = Partida.R_JUGADOR * CARRETERA
        const val VIOLETA_R = 0.62f
        const val VIOLETA_G = 0.5f
        const val VIOLETA_B = 1f
        const val VERDE_R = 0.239f
        const val VERDE_G = 1f
        const val VERDE_B = 0.635f
        const val CIAN_R = 0.239f
        const val CIAN_G = 0.851f
        const val CIAN_B = 1f
        const val NARANJA_R = 1f
        const val NARANJA_G = 0.55f
        const val NARANJA_B = 0.08f
        const val ROJO_R = 1f
        const val ROJO_G = 0.3f
        const val ROJO_B = 0.22f
    }
}
