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
            val a = (1f - d) * (1f - d)
            pixmapDelBrillo.drawPixel(x, y, Color.rgba8888(1f, 1f, 1f, a))
        }
        brillo = Texture(PixmapTextureData(pixmapDelBrillo, null, false, false, true))
        brillo.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear)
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
        construirBotones()
        atenderToque()
        ciclo.avanzar(segundos, TimeUtils.nanoTime() / 1_000_000.0)
        reaccionar()
        particulas.avanzar(segundos)
        actualizarTextos()

        Gdx.gl.glClearColor(FONDO, FONDO, FONDO, 1f)
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT)
        Gdx.gl.glEnable(GL20.GL_BLEND)

        dibujarLineas()
        dibujarObstaculos()
        dibujarBrillos()
        dibujarPanel()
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
        val d = ((xLado - MundoLateral.X_JUGADOR) / (1f - MundoLateral.X_JUGADOR)).coerceIn(-0.2f, 1.6f)
        val s = 1f / (1f + PROFUNDIDAD * d)
        val fx = ancho * (0.5f + (y - 0.5f) * CARRETERA * s)
        val fy = alto * (HORIZONTE + (PISO - HORIZONTE) * s)
        px = xs + (fx - xs) * e
        py = ys + (fy - ys) * e
        pesc = 1f + (s - 1f) * e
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

    private fun atenderToque() {
        val enJuego = (menu.pantalla == Pantalla.JUEGO || menu.pantalla == Pantalla.SALIENDO) &&
            partida.fase != FaseDePartida.TERMINADA
        if (Gdx.input.justTouched()) {
            if (menu.aceptaToques) {
                tocarBoton(Gdx.input.x.toFloat(), GeometriaDeBotones.yDePantalla(Gdx.input.y, alto))
                tocando = false
                return
            }
            if (enJuego) {
                tocando = true
                xPrevio = Gdx.input.x.toFloat()
                yPrevio = Gdx.input.y.toFloat()
                objetivoDelDedo = partida.jugadorY
            }
        }
        if (tocando && Gdx.input.isTouched && enJuego) {
            val e = partida.modo.mezcla
            val dx = Gdx.input.x - xPrevio
            val dy = yPrevio - Gdx.input.y
            xPrevio = Gdx.input.x.toFloat()
            yPrevio = Gdx.input.y.toFloat()
            objetivoDelDedo = (objetivoDelDedo + GANANCIA_DEL_DEDO * ((1f - e) * dy / alto + e * dx / (ancho * CARRETERA))).coerceIn(0f, 1f)
            partida.mover(objetivoDelDedo)
        } else {
            tocando = false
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
        proyectar(MundoLateral.X_JUGADOR, partida.jugadorY, e)
        val jx = px
        val jy = py
        if (ciclo.golpeAhora) particulas.emitir(10, jx, jy, 180f * d)
        if (partida.choqueAhora) {
            Gdx.input.vibrate(80)
            particulas.emitir(24, jx, jy, 320f * d)
        }
        if (partida.esquivaAhora) particulas.emitir(8, jx, jy, 200f * d)
    }

    private fun actualizarTextos() {
        if (textoDeVersion.isEmpty()) textoDeVersion = "Versión ${puente.versionActual}"
        if (partida.esquivadas != esquivadasMostradas || partida.rachaActual != rachaMostrada) {
            esquivadasMostradas = partida.esquivadas
            rachaMostrada = partida.rachaActual
            textoDeRacha = "esquivadas $esquivadasMostradas  ·  racha $rachaMostrada"
        }
        if (partida.fase == FaseDePartida.TERMINADA && faseAnterior != FaseDePartida.TERMINADA) {
            val total = partida.segundosJugados.toInt()
            textoDeTiempo = "Tiempo: ${total / 60}:${(total % 60).toString().padStart(2, '0')}"
            textoFinal = "Esquivadas: ${partida.esquivadas}   ·   Mejor racha: ${partida.mejorRacha}"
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
        formas.begin(ShapeRenderer.ShapeType.Filled)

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
            val y = j / 4f
            proyectar(-0.05f, y, e)
            val ax = px
            val ay = py
            proyectar(1.05f, y, e)
            formas.setColor(VERDE_R, VERDE_G, VERDE_B, 0.07f + 0.05f * e)
            formas.rectLine(ax, ay, px, py, d)
        }
        if (e > 0f) {
            formas.setColor(CIAN_R, CIAN_G, CIAN_B, 0.35f * e)
            formas.rectLine(0f, alto * HORIZONTE, ancho, alto * HORIZONTE, 1.5f * d)
        }

        fondo(mundo.medio, d, e)
        hilo(mundo.inferior, VERDE_R, VERDE_G, VERDE_B, d, e)
        hilo(mundo.superior, CIAN_R, CIAN_G, CIAN_B, d, e)

        val n = partida.vertices
        proyectar(MundoLateral.X_JUGADOR, partida.jugadorY, e)
        val centroX = px
        val centroY = py + e * alto * 0.03f
        val tamano = alto * TAMANO_DEL_JUGADOR
        val ancha = 1f + (R_JUGADOR_X_FP * ancho / (alto * TAMANO_DEL_JUGADOR * 0.8f) - 1f) * e
        val alfa = alfaDelJugador()
        for (i in 0 until n) {
            val j = (i + 1) % n
            val ri = mundo.radio(i * mundo.puntosDelPoligono / n) * tamano
            val rj = mundo.radio(j * mundo.puntosDelPoligono / n) * tamano
            val xi = centroX + cosenos[n][i] * ri * ancha
            val yi = centroY + senos[n][i] * ri
            val xj = centroX + cosenos[n][j] * rj * ancha
            val yj = centroY + senos[n][j] * rj
            formas.setColor(VERDE_R, VERDE_G, VERDE_B, (0.25f + 0.2f * mundo.pulso) * alfa)
            formas.rectLine(xi, yi, xj, yj, 10f * d)
            formas.setColor(1f, 1f, 1f, alfa)
            formas.rectLine(xi, yi, xj, yj, 2.2f * d)
            formas.setColor(1f, 1f, 1f, 0.18f * alfa)
            formas.rectLine(centroX, centroY, xi, yi, d)
        }
        formas.end()
    }

    private fun alfaDelJugador(): Float =
        if (partida.invulnerable && ((partida.tiempoMs / 100.0).toInt() % 2 == 0)) 0.3f else 1f

    private fun fondo(hilo: Hilo, d: Float, e: Float) {
        formas.setColor(VIOLETA_R, VIOLETA_G, VIOLETA_B, 0.30f)
        if (hilo.cantidad < 2) return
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

    private fun hilo(hilo: Hilo, r: Float, g: Float, b: Float, d: Float, e: Float) {
        if (hilo.cantidad < 2) return
        proyectar(hilo.x(0), hilo.y(0), e)
        var ax = px
        var ay = py
        var sa = pesc
        for (i in 1 until hilo.cantidad) {
            proyectar(hilo.x(i), hilo.y(i), e)
            val escala = 0.5f * (sa + pesc)
            formas.setColor(r, g, b, 0.16f)
            formas.rectLine(ax, ay, px, py, 9f * d * escala)
            formas.setColor(r, g, b, 1f)
            formas.rectLine(ax, ay, px, py, max(0.9f, 1.6f * d * escala))
            ax = px
            ay = py
            sa = pesc
        }
    }

    private fun dibujarObstaculos() {
        if (partida.cantidadDeObstaculos == 0) return
        val d = Gdx.graphics.density
        val e = partida.modo.mezcla
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE)
        formas.begin(ShapeRenderer.ShapeType.Filled)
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
                aro(cx, cy, rx * escala, ry * escala, ROJO_R, ROJO_G, ROJO_B, (0.25f + 0.6f * p) * desvanecer, 2f * d * pesc)
                aro(cx, cy, rx, ry, ROJO_R, ROJO_G, ROJO_B, 0.18f * desvanecer, 1.2f * d * pesc)
            } else {
                aro(cx, cy, rx * 1.25f, ry * 1.25f, ROJO_R, ROJO_G, ROJO_B, 0.2f * desvanecer, 8f * d * pesc)
                formas.setColor(ROJO_R, ROJO_G, ROJO_B, 0.9f * desvanecer)
                formas.triangle(cx, cy + ry, cx - rx, cy, cx + rx, cy)
                formas.triangle(cx, cy - ry, cx - rx, cy, cx + rx, cy)
                formas.setColor(1f, 0.85f, 0.75f, 0.9f * desvanecer)
                formas.triangle(cx, cy + ry * 0.45f, cx - rx * 0.45f, cy, cx + rx * 0.45f, cy)
                formas.triangle(cx, cy - ry * 0.45f, cx - rx * 0.45f, cy, cx + rx * 0.45f, cy)
                aro(cx, cy, rx, ry, 1f, 0.7f, 0.6f, 0.9f * desvanecer, 1.6f * d * pesc)
            }
        }
        formas.end()
    }

    private fun aro(cx: Float, cy: Float, rx: Float, ry: Float, r: Float, g: Float, b: Float, a: Float, grosor: Float) {
        formas.setColor(r, g, b, a)
        for (k in 0 until PUNTOS_DEL_CIRCULO) {
            formas.rectLine(
                cx + cosenosDelCirculo[k] * rx, cy + senosDelCirculo[k] * ry,
                cx + cosenosDelCirculo[k + 1] * rx, cy + senosDelCirculo[k + 1] * ry,
                max(0.8f, grosor),
            )
        }
    }

    private fun dibujarBrillos() {
        val mundo = ciclo.mundo
        val d = Gdx.graphics.density
        val e = partida.modo.mezcla
        lote.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE)
        lote.begin()

        puntos(mundo.inferior, VERDE_R, VERDE_G, VERDE_B, d, e)
        puntos(mundo.superior, CIAN_R, CIAN_G, CIAN_B, d, e)

        val n = partida.vertices
        proyectar(MundoLateral.X_JUGADOR, partida.jugadorY, e)
        val centroX = px
        val centroY = py + e * alto * 0.03f
        val tamano = alto * TAMANO_DEL_JUGADOR
        val ancha = 1f + (R_JUGADOR_X_FP * ancho / (alto * TAMANO_DEL_JUGADOR * 0.8f) - 1f) * e
        val alfa = alfaDelJugador()
        for (i in 0 until n) {
            val r = mundo.radio(i * mundo.puntosDelPoligono / n) * tamano
            lote.setColor(1f, 1f, 1f, 0.9f * alfa)
            lote.draw(
                brillo,
                centroX + cosenos[n][i] * r * ancha - 9f * d,
                centroY + senos[n][i] * r - 9f * d,
                18f * d, 18f * d,
            )
        }
        val aura = tamano * (3f + 2f * mundo.pulso)
        lote.setColor(VERDE_R, VERDE_G, VERDE_B, (0.10f + 0.25f * mundo.pulso) * alfa)
        lote.draw(brillo, centroX - aura * ancha, centroY - aura, aura * 2f * ancha, aura * 2f)

        for (i in 0 until partida.cantidadDeObstaculos) {
            val xn = partida.xDelObstaculo(i)
            if (xn > 1.15f || partida.resueltoElObstaculo(i)) continue
            proyectar(xn, partida.yDelObstaculo(i), e)
            val rx = partida.radioDelObstaculo(i) * (alto + (CARRETERA * ancho - alto) * e) * pesc
            val ry = partida.radioDelObstaculo(i) * alto * pesc
            val cercania = if (partida.solidoElObstaculo(i)) 1f else partida.progresoDelAviso(i)
            lote.setColor(ROJO_R, ROJO_G, ROJO_B, 0.12f + 0.3f * cercania)
            lote.draw(brillo, px - rx * 2f, py - ry * 2f, rx * 4f, ry * 4f)
        }

        for (i in 0 until particulas.cantidad) {
            val vida = particulas.vida(i)
            val lado = (10f + 22f * vida) * d
            lote.setColor(VERDE_R, VERDE_G, VERDE_B, vida)
            lote.draw(brillo, particulas.x(i) - lado / 2f, particulas.y(i) - lado / 2f, lado, lado)
        }
        lote.end()
    }

    private fun puntos(hilo: Hilo, r: Float, g: Float, b: Float, d: Float, e: Float) {
        lote.setColor(r, g, b, 0.9f)
        for (i in 0 until hilo.cantidad) {
            proyectar(hilo.x(i), hilo.y(i), e)
            val lado = 16f * d * pesc
            lote.draw(brillo, px - lado / 2f, py - lado / 2f, lado, lado)
        }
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
        formas.begin(ShapeRenderer.ShapeType.Filled)
        if (enPanel && v > 0f) {
            formas.setColor(FONDO, FONDO, FONDO, (if (enFin) 0.6f else 0.38f) * v)
            formas.rect(0f, 0f, ancho, alto)
        }
        if (enPanel) {
            lineaOndulada(centro - ancho * 0.22f, centro + ancho * 0.22f, alto * 0.775f + subida, 11, TINTA_R, TINTA_G, TINTA_B, 0.8f * v, d)
            for (i in 0 until cantidadDeBotones) {
                val principal = botonId[i] == B_JUGAR || botonId[i] == B_OTRA_VEZ || botonId[i] == B_PERMISO || botonId[i] == B_AJUSTES || botonId[i] == B_REINTENTAR
                val a = (if (botonOcupado[i]) 0.45f else 1f) * v
                if (principal) elipseAMano(botonX[i], botonY[i], botonRx[i], botonRy[i], botonId[i] * 17 + 3, VERDE_R, VERDE_G, VERDE_B, a, d)
                else elipseAMano(botonX[i], botonY[i], botonRx[i], botonRy[i], botonId[i] * 17 + 3, TINTA_R, TINTA_G, TINTA_B, a, d)
            }
        }
        if (hud > 0f) {
            lineaOndulada(ancho - margenDerecho - 24f * d - 230f * d, ancho - margenDerecho - 24f * d, alto - margenSuperior - 34f * d, 5, VERDE_R, VERDE_G, VERDE_B, 0.6f * hud, d)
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
            val aviso = if (ciclo.estado == Estado.OYENDO && partida.fase == FaseDePartida.CALMA) TEXTO_BUSCANDO else mensaje(ciclo.estado)
            fuenteCuerpo.setColor(TINTA_R, TINTA_G, TINTA_B, hud)
            fuenteCuerpo.draw(lote, aviso, margenIzquierdo + 32f * d, alto - margenSuperior - 24f * d, ancho - margenIzquierdo - margenDerecho - 64f * d, Align.center, true)
            fuentePequena.setColor(VERDE_R, VERDE_G, VERDE_B, 0.95f * hud)
            fuentePequena.draw(lote, textoDeRacha, 0f, alto - margenSuperior - 12f * d, ancho - margenDerecho - 24f * d, Align.right, false)
        }
        fuentePequena.setColor(VERDE_R, VERDE_G, VERDE_B, 0.6f)
        fuentePequena.draw(lote, ciclo.datos, 0f, 30f * d, ancho, Align.center, false)
        lote.end()
    }

    private fun elipseAMano(cx: Float, cy: Float, rx: Float, ry: Float, semilla: Int, r: Float, g: Float, b: Float, a: Float, d: Float) {
        val barrido = 2f * PI.toFloat() + TrazoAMano.SOLAPE_EN_RADIANES
        var ax = 0f
        var ay = 0f
        for (k in 0..TrazoAMano.PUNTOS) {
            val t = k.toFloat() / TrazoAMano.PUNTOS
            val angulo = INICIO_DEL_TRAZO + t * barrido
            val f = TrazoAMano.radio(angulo, semilla) * TrazoAMano.cierre(t)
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
        var ay = y + TrazoAMano.ondulacion(x / ancho * 3f, semilla) * 3f * d
        formas.setColor(r, g, b, a)
        while (x < x2) {
            val siguiente = min(x2, x + paso)
            val by = y + TrazoAMano.ondulacion(siguiente / ancho * 3f, semilla) * 3f * d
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
    }

    private companion object {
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
        const val CARACTERES_EXTRA = "áéíóúüñÁÉÍÓÚÜÑ¿¡…·–—«»"
        const val TITULO_SP = 46f
        const val CUERPO_SP = 24f
        const val PEQUENO_SP = 16f
        const val PUNTOS_DEL_CIRCULO = 14
        const val SEPARACION_DE_REJILLA = 0.1f
        const val TAMANO_DEL_JUGADOR = 0.06f
        const val GANANCIA_DEL_DEDO = 1.4f
        const val PROFUNDIDAD = 3f
        const val HORIZONTE = 0.64f
        const val PISO = 0.14f
        const val CARRETERA = 0.9f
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
        const val ROJO_R = 1f
        const val ROJO_G = 0.3f
        const val ROJO_B = 0.22f
    }
}
