package com.dremarc.juegoderitmo

import com.badlogic.gdx.ApplicationListener
import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.OrthographicCamera
import com.badlogic.gdx.graphics.Pixmap
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.g2d.BitmapFont
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.glutils.PixmapTextureData
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.badlogic.gdx.utils.Align
import com.badlogic.gdx.utils.TimeUtils
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

class JuegoGdx(
    private val oido: FuenteDeAudio,
    private val hayMusica: () -> Boolean,
    private val volumen: () -> Int,
) : ApplicationListener {

    private lateinit var camara: OrthographicCamera
    private lateinit var formas: ShapeRenderer
    private lateinit var lote: SpriteBatch
    private lateinit var fuente: BitmapFont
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
        fuente = BitmapFont()
        fuente.region.texture.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear)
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
        atenderToque()
        ciclo.avanzar(segundos, TimeUtils.nanoTime() / 1_000_000.0)
        reaccionar()
        particulas.avanzar(segundos)
        actualizarTextos()

        Gdx.gl.glClearColor(0f, 0f, 0f, 1f)
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT)
        Gdx.gl.glEnable(GL20.GL_BLEND)

        dibujarLineas()
        dibujarObstaculos()
        dibujarBrillos()
        dibujarTextos()
    }

    private fun atenderToque() {
        if (!Gdx.input.justTouched()) return
        if (partida.fase == FaseDePartida.TERMINADA) {
            if (partida.segundosDesdeElFinal > 0.8f) partida.reiniciar()
        } else {
            partida.saltar()
        }
    }

    private fun reaccionar() {
        val d = Gdx.graphics.density
        if (ciclo.golpeAhora) soltarChispas(d)
        if (partida.choqueAhora) {
            Gdx.input.vibrate(80)
            particulas.emitir(24, ancho * MundoLateral.X_JUGADOR, partida.alturaDelJugador() * alto, 320f * d)
        }
        if (partida.esquivaAhora) {
            particulas.emitir(8, ancho * MundoLateral.X_JUGADOR, partida.alturaDelJugador() * alto, 200f * d)
        }
    }

    private fun soltarChispas(d: Float) {
        particulas.emitir(
            10, ancho * MundoLateral.X_JUGADOR, partida.alturaDelJugador() * alto, 180f * d,
        )
        val inferior = ciclo.mundo.inferior
        val superior = ciclo.mundo.superior
        if (inferior.cantidad > 0) {
            val i = inferior.cantidad - 1
            particulas.emitir(4, inferior.x(i) * ancho, inferior.y(i) * alto, 140f * d)
        }
        if (superior.cantidad > 0) {
            val i = superior.cantidad - 1
            particulas.emitir(4, superior.x(i) * ancho, superior.y(i) * alto, 140f * d)
        }
    }

    private fun actualizarTextos() {
        if (partida.esquivadas != esquivadasMostradas || partida.rachaActual != rachaMostrada) {
            esquivadasMostradas = partida.esquivadas
            rachaMostrada = partida.rachaActual
            textoDeRacha = "esquivadas $esquivadasMostradas  ·  racha $rachaMostrada"
        }
        if (partida.fase == FaseDePartida.TERMINADA && faseAnterior != FaseDePartida.TERMINADA) {
            val total = partida.segundosJugados.toInt()
            textoDeTiempo = "Tiempo: ${total / 60}:${(total % 60).toString().padStart(2, '0')}"
            textoFinal = "Esquivadas: ${partida.esquivadas}\nMejor racha: ${partida.mejorRacha}"
        }
        faseAnterior = partida.fase
    }

    private fun centroX() = ancho * MundoLateral.X_JUGADOR

    private fun dibujarLineas() {
        val mundo = ciclo.mundo
        val d = Gdx.graphics.density
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE)
        formas.begin(ShapeRenderer.ShapeType.Filled)

        val fase = mundo.desplazamiento % SEPARACION_DE_REJILLA
        var k = 0
        while (k * SEPARACION_DE_REJILLA - fase < 1f) {
            val x = (k * SEPARACION_DE_REJILLA - fase) * ancho
            formas.setColor(VERDE_R, VERDE_G, VERDE_B, 0.07f)
            formas.rectLine(x, 0f, x, alto, d)
            k++
        }
        for (j in 1..3) {
            formas.setColor(VERDE_R, VERDE_G, VERDE_B, 0.07f)
            formas.rectLine(0f, alto * j / 4f, ancho, alto * j / 4f, d)
        }

        fondo(mundo.medio, d)
        hilo(mundo.inferior, VERDE_R, VERDE_G, VERDE_B, 1f, d)
        hilo(mundo.superior, CIAN_R, CIAN_G, CIAN_B, 1f, d)

        val n = partida.vertices
        val centroX = centroX()
        val centroY = partida.alturaDelJugador() * alto
        val tamano = alto * TAMANO_DEL_JUGADOR
        val alfa = alfaDelJugador()
        for (i in 0 until n) {
            val j = (i + 1) % n
            val ri = mundo.radio(i * ciclo.mundo.puntosDelPoligono / n) * tamano
            val rj = mundo.radio(j * ciclo.mundo.puntosDelPoligono / n) * tamano
            val xi = centroX + cosenos[n][i] * ri
            val yi = centroY + senos[n][i] * ri
            val xj = centroX + cosenos[n][j] * rj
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

    private fun fondo(hilo: Hilo, d: Float) {
        formas.setColor(VIOLETA_R, VIOLETA_G, VIOLETA_B, 0.30f)
        for (i in 0 until hilo.cantidad - 1) {
            formas.rectLine(hilo.x(i) * ancho, hilo.y(i) * alto, hilo.x(i + 1) * ancho, hilo.y(i + 1) * alto, 1.2f * d)
        }
    }

    private fun alfaDelJugador(): Float =
        if (partida.invulnerable && ((partida.tiempoMs / 100.0).toInt() % 2 == 0)) 0.3f else 1f

    private fun hilo(hilo: Hilo, r: Float, g: Float, b: Float, a: Float, d: Float) {
        for (i in 0 until hilo.cantidad - 1) {
            segmento(
                hilo.x(i) * ancho, hilo.y(i) * alto,
                hilo.x(i + 1) * ancho, hilo.y(i + 1) * alto,
                r, g, b, a, d,
            )
        }
    }

    private fun segmento(x1: Float, y1: Float, x2: Float, y2: Float, r: Float, g: Float, b: Float, a: Float, d: Float) {
        formas.setColor(r, g, b, 0.16f * a)
        formas.rectLine(x1, y1, x2, y2, 9f * d)
        formas.setColor(r, g, b, a)
        formas.rectLine(x1, y1, x2, y2, 1.6f * d)
    }

    private fun dibujarObstaculos() {
        if (partida.cantidadDeObstaculos == 0) return
        val d = Gdx.graphics.density
        val lado = alto * TAMANO_DE_OBSTACULO
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA)
        formas.begin(ShapeRenderer.ShapeType.Filled)
        for (i in 0 until partida.cantidadDeObstaculos) {
            val xn = partida.xDelObstaculo(i)
            if (xn > 1.1f) continue
            val x = xn * ancho
            val corte = partida.hiloDelObstaculo(i) == 0
            val hilo = if (corte) ciclo.mundo.inferior else ciclo.mundo.superior
            val y = hilo.alturaEn(xn) * alto
            val desvanecer = if (partida.resueltoElObstaculo(i)) 0.35f else 1f
            if (corte) {
                formas.setColor(0f, 0f, 0f, 1f)
                formas.rect(x - lado * 0.7f, y - lado * 0.6f, lado * 1.4f, lado * 1.2f)
                formas.setColor(ROJO_R, ROJO_G, ROJO_B, desvanecer)
                formas.rectLine(x - lado * 0.7f, y - lado * 0.6f, x - lado * 0.7f, y + lado * 0.6f, 3f * d)
                formas.rectLine(x + lado * 0.7f, y - lado * 0.6f, x + lado * 0.7f, y + lado * 0.6f, 3f * d)
                formas.rectLine(x - lado * 0.5f, y - lado * 0.4f, x + lado * 0.5f, y + lado * 0.4f, 3f * d)
                formas.rectLine(x - lado * 0.5f, y + lado * 0.4f, x + lado * 0.5f, y - lado * 0.4f, 3f * d)
            } else {
                formas.setColor(ROJO_R, ROJO_G, ROJO_B, 0.9f * desvanecer)
                formas.triangle(x, y + lado, x - lado * 0.8f, y, x + lado * 0.8f, y)
                formas.triangle(x, y - lado, x - lado * 0.8f, y, x + lado * 0.8f, y)
                formas.setColor(0f, 0f, 0f, desvanecer)
                formas.triangle(x, y + lado * 0.45f, x - lado * 0.35f, y, x + lado * 0.35f, y)
                formas.triangle(x, y - lado * 0.45f, x - lado * 0.35f, y, x + lado * 0.35f, y)
            }
        }
        formas.end()
    }

    private fun dibujarBrillos() {
        val mundo = ciclo.mundo
        val d = Gdx.graphics.density
        lote.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE)
        lote.begin()

        puntos(mundo.inferior, VERDE_R, VERDE_G, VERDE_B, d)
        puntos(mundo.superior, CIAN_R, CIAN_G, CIAN_B, d)

        val n = partida.vertices
        val centroX = centroX()
        val centroY = partida.alturaDelJugador() * alto
        val tamano = alto * TAMANO_DEL_JUGADOR
        val alfa = alfaDelJugador()
        for (i in 0 until n) {
            val r = mundo.radio(i * mundo.puntosDelPoligono / n) * tamano
            lote.setColor(1f, 1f, 1f, 0.9f * alfa)
            lote.draw(
                brillo,
                centroX + cosenos[n][i] * r - 9f * d,
                centroY + senos[n][i] * r - 9f * d,
                18f * d, 18f * d,
            )
        }
        val aura = tamano * (3f + 2f * mundo.pulso)
        lote.setColor(VERDE_R, VERDE_G, VERDE_B, (0.10f + 0.25f * mundo.pulso) * alfa)
        lote.draw(brillo, centroX - aura, centroY - aura, aura * 2f, aura * 2f)

        for (i in 0 until partida.cantidadDeObstaculos) {
            val xn = partida.xDelObstaculo(i)
            if (xn > 1.1f || partida.resueltoElObstaculo(i)) continue
            val hilo = if (partida.hiloDelObstaculo(i) == 0) mundo.inferior else mundo.superior
            val pulso = 1f - min(1f, (partida.llegadaDelObstaculo(i) - partida.tiempoMs).toFloat() / 1500f)
            val aureola = tamano * (1.2f + 0.8f * pulso)
            lote.setColor(ROJO_R, ROJO_G, ROJO_B, 0.18f + 0.3f * pulso)
            lote.draw(brillo, xn * ancho - aureola, hilo.alturaEn(xn) * alto - aureola, aureola * 2f, aureola * 2f)
        }

        for (i in 0 until particulas.cantidad) {
            val vida = particulas.vida(i)
            val lado = (10f + 22f * vida) * d
            lote.setColor(VERDE_R, VERDE_G, VERDE_B, vida)
            lote.draw(brillo, particulas.x(i) - lado / 2f, particulas.y(i) - lado / 2f, lado, lado)
        }
        lote.end()
    }

    private fun puntos(hilo: Hilo, r: Float, g: Float, b: Float, d: Float) {
        lote.setColor(r, g, b, 0.9f)
        for (i in 0 until hilo.cantidad) {
            lote.draw(brillo, hilo.x(i) * ancho - 8f * d, hilo.y(i) * alto - 8f * d, 16f * d, 16f * d)
        }
    }

    private fun dibujarTextos() {
        val d = Gdx.graphics.density
        val terminada = partida.fase == FaseDePartida.TERMINADA
        if (terminada) {
            Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA)
            formas.begin(ShapeRenderer.ShapeType.Filled)
            formas.setColor(0f, 0f, 0f, 0.65f)
            formas.rect(0f, 0f, ancho, alto)
            formas.end()
        }
        lote.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA)
        lote.begin()
        fuente.data.setScale(CUERPO * d)
        fuente.setColor(1f, 1f, 1f, 1f)
        val aviso = if (ciclo.estado == Estado.OYENDO && partida.fase == FaseDePartida.CALMA) {
            TEXTO_BUSCANDO
        } else {
            mensaje(ciclo.estado)
        }
        if (!terminada) fuente.draw(lote, aviso, margenIzquierdo + 32f * d, alto - margenSuperior - 24f * d, ancho - margenIzquierdo - margenDerecho - 64f * d, Align.center, true)
        fuente.data.setScale(PEQUENO * d)
        fuente.setColor(VERDE_R, VERDE_G, VERDE_B, 0.85f)
        if (!terminada) fuente.draw(lote, textoDeRacha, 0f, alto - margenSuperior - 12f * d, ancho - margenDerecho - 24f * d, Align.right, false)
        fuente.data.setScale(PEQUENO * d)
        fuente.setColor(VERDE_R, VERDE_G, VERDE_B, 0.7f)
        fuente.draw(lote, ciclo.datos, 0f, 36f * d, ancho, Align.center, false)
        if (terminada) {
            fuente.data.setScale(TITULO * d)
            fuente.setColor(1f, 1f, 1f, 1f)
            fuente.draw(lote, "Se acabó", 0f, alto * 0.84f, ancho, Align.center, false)
            fuente.data.setScale(CUERPO * d)
            fuente.draw(lote, textoDeTiempo, 0f, alto * 0.66f, ancho, Align.center, false)
            fuente.draw(lote, textoFinal, 0f, alto * 0.58f, ancho, Align.center, false)
            fuente.setColor(VERDE_R, VERDE_G, VERDE_B, 1f)
            fuente.data.setScale(TITULO * d)
            fuente.draw(lote, "Otra vez", 0f, alto * 0.28f, ancho, Align.center, false)
        }
        lote.end()
    }

    override fun pause() {}

    override fun resume() {}

    override fun dispose() {
        formas.dispose()
        lote.dispose()
        fuente.dispose()
        brillo.dispose()
        pixmapDelBrillo.dispose()
    }

    private companion object {
        const val TITULO = 2f
        const val CUERPO = 1.3f
        const val PEQUENO = 0.85f
        const val TEXTO_BUSCANDO = "Buscando el ritmo…"
        const val SEPARACION_DE_REJILLA = 0.1f
        const val TAMANO_DEL_JUGADOR = 0.075f
        const val TAMANO_DE_OBSTACULO = 0.07f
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
