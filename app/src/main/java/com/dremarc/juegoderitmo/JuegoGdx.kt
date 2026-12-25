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
    private val particulas = Particulas()

    private var ancho = 1f
    private var alto = 1f
    private var cosenos = FloatArray(0)
    private var senos = FloatArray(0)

    override fun create() {
        camara = OrthographicCamera()
        formas = ShapeRenderer()
        lote = SpriteBatch()
        fuente = BitmapFont()
        fuente.region.texture.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear)
        crearBrillo()
        ciclo = CicloDelMundo(oido, hayMusica, volumen)
        val n = ciclo.mundo.puntosDelPoligono
        cosenos = FloatArray(n) { cos(-PI / 2 + 2 * PI * it / n).toFloat() }
        senos = FloatArray(n) { sin(-PI / 2 + 2 * PI * it / n).toFloat() }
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
        ciclo.avanzar(segundos, TimeUtils.nanoTime() / 1_000_000.0)
        if (ciclo.golpeAhora) soltarChispas()
        particulas.avanzar(segundos)

        Gdx.gl.glClearColor(0f, 0f, 0f, 1f)
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT)
        Gdx.gl.glEnable(GL20.GL_BLEND)

        dibujarLineas()
        dibujarBrillos()
        dibujarTextos()
    }

    private fun soltarChispas() {
        val d = Gdx.graphics.density
        particulas.emitir(14, ancho * CENTRO_X, alto * 0.5f, 220f * d)
        val inferior = ciclo.mundo.inferior
        val superior = ciclo.mundo.superior
        if (inferior.cantidad > 0) {
            val i = inferior.cantidad - 1
            particulas.emitir(5, inferior.x(i) * ancho, inferior.y(i) * alto, 140f * d)
        }
        if (superior.cantidad > 0) {
            val i = superior.cantidad - 1
            particulas.emitir(5, superior.x(i) * ancho, superior.y(i) * alto, 140f * d)
        }
    }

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

        hilo(mundo.inferior, VERDE_R, VERDE_G, VERDE_B, 1f, d)
        hilo(mundo.superior, CIAN_R, CIAN_G, CIAN_B, 1f, d)

        val centroX = ancho * CENTRO_X
        val centroY = alto * 0.5f
        val tamano = min(ancho, alto) * 0.09f
        val n = mundo.puntosDelPoligono
        for (i in 0 until n) {
            val j = (i + 1) % n
            val xi = centroX + cosenos[i] * mundo.radio(i) * tamano
            val yi = centroY + senos[i] * mundo.radio(i) * tamano
            val xj = centroX + cosenos[j] * mundo.radio(j) * tamano
            val yj = centroY + senos[j] * mundo.radio(j) * tamano
            segmento(xi, yi, xj, yj, VERDE_R, VERDE_G, VERDE_B, 0.6f + 0.4f * mundo.pulso, d)
            formas.setColor(VERDE_R, VERDE_G, VERDE_B, 0.25f)
            formas.rectLine(centroX, centroY, xi, yi, d)
        }
        formas.end()
    }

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
        formas.setColor(r, g, b, 0.10f * a)
        formas.rectLine(x1, y1, x2, y2, 12f * d)
        formas.setColor(r, g, b, 0.22f * a)
        formas.rectLine(x1, y1, x2, y2, 5f * d)
        formas.setColor(r, g, b, a)
        formas.rectLine(x1, y1, x2, y2, 1.6f * d)
    }

    private fun dibujarBrillos() {
        val mundo = ciclo.mundo
        val d = Gdx.graphics.density
        lote.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE)
        lote.begin()

        puntos(mundo.inferior, VERDE_R, VERDE_G, VERDE_B, d)
        puntos(mundo.superior, CIAN_R, CIAN_G, CIAN_B, d)

        val centroX = ancho * CENTRO_X
        val centroY = alto * 0.5f
        val tamano = min(ancho, alto) * 0.09f
        for (i in 0 until mundo.puntosDelPoligono) {
            lote.setColor(1f, 1f, 1f, 0.9f)
            lote.draw(
                brillo,
                centroX + cosenos[i] * mundo.radio(i) * tamano - 9f * d,
                centroY + senos[i] * mundo.radio(i) * tamano - 9f * d,
                18f * d, 18f * d,
            )
        }
        val aura = tamano * (3f + 2f * mundo.pulso)
        lote.setColor(VERDE_R, VERDE_G, VERDE_B, 0.10f + 0.25f * mundo.pulso)
        lote.draw(brillo, centroX - aura, centroY - aura, aura * 2f, aura * 2f)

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
        lote.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA)
        lote.begin()
        fuente.data.setScale(1.3f * d)
        fuente.setColor(1f, 1f, 1f, 1f)
        fuente.draw(lote, mensaje(ciclo.estado), 32f * d, alto - 96f * d, ancho - 64f * d, Align.center, true)
        fuente.data.setScale(0.8f * d)
        fuente.setColor(VERDE_R, VERDE_G, VERDE_B, 0.7f)
        fuente.draw(lote, ciclo.datos, 0f, 56f * d, ancho, Align.center, false)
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
        const val CENTRO_X = 0.22f
        const val SEPARACION_DE_REJILLA = 0.1f
        const val VERDE_R = 0.239f
        const val VERDE_G = 1f
        const val VERDE_B = 0.635f
        const val CIAN_R = 0.239f
        const val CIAN_G = 0.851f
        const val CIAN_B = 1f
    }
}
