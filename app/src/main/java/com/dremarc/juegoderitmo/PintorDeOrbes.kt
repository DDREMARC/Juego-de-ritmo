package com.dremarc.juegoderitmo

import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

fun interface DestelloDeOrbes {
    fun encolar(x: Float, y: Float, ancho: Float, alto: Float, r: Float, g: Float, b: Float, a: Float)
}

class FormaSuave(puntos: FloatArray, suavizada: Boolean) {
    val x: FloatArray
    val y: FloatArray
    val cantidad: Int

    init {
        val n = puntos.size / 2
        if (!suavizada) {
            cantidad = n
            x = FloatArray(n) { puntos[it * 2] }
            y = FloatArray(n) { puntos[it * 2 + 1] }
        } else {
            cantidad = n * SUBDIVISIONES
            x = FloatArray(cantidad)
            y = FloatArray(cantidad)
            for (i in 0 until n) {
                val i0 = (i + n - 1) % n
                val i1 = i
                val i2 = (i + 1) % n
                val i3 = (i + 2) % n
                for (s in 0 until SUBDIVISIONES) {
                    val t = s.toFloat() / SUBDIVISIONES
                    val t2 = t * t
                    val t3 = t2 * t
                    x[i * SUBDIVISIONES + s] = 0.5f * (2f * puntos[i1 * 2] + (-puntos[i0 * 2] + puntos[i2 * 2]) * t +
                        (2f * puntos[i0 * 2] - 5f * puntos[i1 * 2] + 4f * puntos[i2 * 2] - puntos[i3 * 2]) * t2 +
                        (-puntos[i0 * 2] + 3f * puntos[i1 * 2] - 3f * puntos[i2 * 2] + puntos[i3 * 2]) * t3)
                    y[i * SUBDIVISIONES + s] = 0.5f * (2f * puntos[i1 * 2 + 1] + (-puntos[i0 * 2 + 1] + puntos[i2 * 2 + 1]) * t +
                        (2f * puntos[i0 * 2 + 1] - 5f * puntos[i1 * 2 + 1] + 4f * puntos[i2 * 2 + 1] - puntos[i3 * 2 + 1]) * t2 +
                        (-puntos[i0 * 2 + 1] + 3f * puntos[i1 * 2 + 1] - 3f * puntos[i2 * 2 + 1] + puntos[i3 * 2 + 1]) * t3)
                }
            }
        }
    }

    companion object {
        const val SUBDIVISIONES = 6
    }
}

object SuavizadoDeOrbes {
    fun suave(t: Float): Float {
        val k = t.coerceIn(0f, 1f)
        return k * k * (3f - 2f * k)
    }

    fun salida(t: Float): Float {
        val k = 1f - t.coerceIn(0f, 1f)
        return 1f - k * k * k
    }

    fun entradaDelDisparo(edad: Float): Float = salida(edad / SEGUNDOS_DE_ENTRADA)

    const val SEGUNDOS_DE_ENTRADA = 0.12f
}

class PintorDeOrbes(private val formas: ShapeRenderer, private val destello: DestelloDeOrbes) {
    private val bola = FormaSuave(
        floatArrayOf(34f, 0f, 24f, -24f, 0f, -34f, -30f, -28f, -62f, -36f, -52f, -16f, -100f, -6f, -60f, 8f, -76f, 30f, -34f, 27f, 0f, 34f, 24f, 24f),
        true,
    )
    private val nucleoDeLaBola = FormaSuave(floatArrayOf(22f, 0f, 4f, -18f, -28f, -8f, -44f, 0f, -28f, 10f, 4f, 18f), true)
    private val cristal = FormaSuave(floatArrayOf(56f, 0f, 12f, -19f, -32f, -13f, -42f, 0f, -32f, 13f, 12f, 19f), false)
    private val faceta = FormaSuave(floatArrayOf(12f, -19f, 6f, 0f, 12f, 19f), false)

    fun orbe(tipo: Int, cx: Float, cy: Float, radio: Float, alfa: Float, carga: Float, cargando: Boolean, apuntaX: Float, apuntaY: Float, reloj: Float, d: Float) {
        val prisa = if (cargando) SuavizadoDeOrbes.suave(carga) else 0f
        val x = cx - apuntaX * radio * RETROCESO_AL_CARGAR * prisa
        val y = cy - apuntaY * radio * RETROCESO_AL_CARGAR * prisa
        val latido = 1f + 0.06f * sin(reloj * 6f) + 0.2f * prisa
        val r = radio * latido
        when (tipo) {
            OrbesAtacantes.TIPO_MEDIO -> orbeDeFuego(x, y, r, alfa, reloj, d)
            OrbesAtacantes.TIPO_AGUDO -> orbeDeHielo(x, y, r, alfa, reloj, d)
            else -> orbeMorado(x, y, r, alfa, reloj, d)
        }
        if (cargando) {
            formas.setColor(1f, 1f, 1f, 0.5f * (1f - prisa) * alfa)
            aro(x, y, r * (1.3f + 1.8f * (1f - SuavizadoDeOrbes.salida(carga))), 2f * d)
        }
        val cr = if (tipo == OrbesAtacantes.TIPO_MEDIO) 1f else if (tipo == OrbesAtacantes.TIPO_AGUDO) 0.239f else 0.62f
        val cg = if (tipo == OrbesAtacantes.TIPO_MEDIO) 0.62f else if (tipo == OrbesAtacantes.TIPO_AGUDO) 0.85f else 0.35f
        val cb = if (tipo == OrbesAtacantes.TIPO_MEDIO) 0.15f else if (tipo == OrbesAtacantes.TIPO_AGUDO) 1f else 1f
        destello.encolar(x - r * 3f, y - r * 3f, r * 6f, r * 6f, cr, cg, cb, (0.28f + 0.25f * prisa) * alfa)
    }

    fun miraDelSeguidor(
        jx: Float, jy: Float, radioDelJugador: Float, escala: Float, alfa: Float,
        narizX: Float, narizY: Float, rumboX: Float, rumboY: Float, largo: Float, alfaDeLaLinea: Float,
        reloj: Float, r: Float, g: Float, b: Float, d: Float,
    ) {
        if (alfa > 0.01f) {
            val rc = radioDelJugador * escala
            formas.setColor(r, g, b, 0.9f * alfa)
            val grosor = max(1.8f * d, 2f)
            for (m in 0 until 4) {
                val centro = 0.7853982f + m * 1.5707964f
                var ax = jx + cos(centro - ABERTURA_DE_LA_MIRA) * rc
                var ay = jy + sin(centro - ABERTURA_DE_LA_MIRA) * rc
                for (k in 1..PASOS_DEL_ARCO_DE_LA_MIRA) {
                    val ang = centro - ABERTURA_DE_LA_MIRA + k * 2f * ABERTURA_DE_LA_MIRA / PASOS_DEL_ARCO_DE_LA_MIRA
                    val x = jx + cos(ang) * rc
                    val y = jy + sin(ang) * rc
                    formas.rectLine(ax, ay, x, y, grosor)
                    ax = x
                    ay = y
                }
                val tick = m * 1.5707964f
                formas.rectLine(jx + cos(tick) * rc * 0.72f, jy + sin(tick) * rc * 0.72f, jx + cos(tick) * rc * 1.12f, jy + sin(tick) * rc * 1.12f, grosor)
            }
        }
        if (alfaDeLaLinea > 0.01f && largo > 2f) {
            formas.setColor(r, g, b, 0.85f * alfaDeLaLinea)
            val raya = 10f * d
            val hueco = 7f * d
            val ciclo = raya + hueco
            val corrimiento = (reloj * 40f * d) % ciclo
            var desde = -corrimiento
            while (desde < largo) {
                val a0 = max(0f, desde)
                val a1 = min(largo, desde + raya)
                if (a1 > a0) formas.rectLine(narizX + rumboX * a0, narizY + rumboY * a0, narizX + rumboX * a1, narizY + rumboY * a1, max(2f * d, 2f))
                desde += ciclo
            }
        }
    }

    fun estelasDelSeguidor(colaX: Float, colaY: Float, rumboX: Float, rumboY: Float, ancho: Float, largo: Float, intensidad: Float, r: Float, g: Float, b: Float, d: Float) {
        if (intensidad < 0.02f) return
        for (k in -1..1) {
            val lado = k * ancho
            val corto = 1f - 0.3f * abs(k)
            val x0 = colaX - rumboY * lado
            val y0 = colaY + rumboX * lado
            formas.setColor(r, g, b, 0.55f * intensidad * corto)
            formas.rectLine(x0, y0, x0 - rumboX * largo * corto * intensidad, y0 - rumboY * largo * corto * intensidad, max(1.6f * d, 1.6f))
        }
    }

    private fun orbeDeFuego(cx: Float, cy: Float, r: Float, a: Float, t: Float, d: Float) {
        formas.setColor(1f, 0.45f, 0.08f, 0.35f * a)
        formas.circle(cx, cy, r * 0.92f, 20)
        for (capa in 0 until 2) {
            val escala = if (capa == 0) 1f else 0.58f
            for (k in 0 until LENGUAS_DEL_ORBE) {
                val base = k * 6.2831855f / LENGUAS_DEL_ORBE + t * (if (capa == 0) 0.3f else -0.4f)
                val largo = r * escala * (0.5f + 0.22f * sin(t * 7f + k * 1.7f + capa))
                val ladeo = 0.22f * sin(t * 5f + k * 2.3f)
                val b1 = base - 0.33f
                val b2 = base + 0.33f
                val rb = r * escala * 0.93f
                val tx = cx + cos(base + ladeo) * (rb + largo)
                val ty = cy + sin(base + ladeo) * (rb + largo) + largo * 0.4f
                val x1 = cx + cos(b1) * rb
                val y1 = cy + sin(b1) * rb
                val x2 = cx + cos(b2) * rb
                val y2 = cy + sin(b2) * rb
                if (capa == 0) formas.setColor(1f, 0.5f, 0.1f, 0.85f * a) else formas.setColor(1f, 0.92f, 0.5f, 0.9f * a)
                formas.triangle(x1, y1, tx, ty, x2, y2)
                if (capa == 0) {
                    formas.setColor(1f, 0.82f, 0.3f, 0.9f * a)
                    formas.rectLine(x1, y1, tx, ty, 1.6f * d)
                    formas.rectLine(tx, ty, x2, y2, 1.6f * d)
                }
            }
        }
        rayado(cx, cy, r * 0.8f, 1f, 0.8f, 0.4f, 0.4f * a, d)
        formas.setColor(1f, 1f, 1f, 0.95f * a)
        formas.circle(cx, cy, r * 0.2f, 10)
    }

    private fun orbeDeHielo(cx: Float, cy: Float, r: Float, a: Float, t: Float, d: Float) {
        val giro = t * 0.4f
        formas.setColor(0.239f, 0.85f, 1f, 0.28f * a)
        for (k in 0 until 8) {
            val a0 = giro + k * 0.7853982f
            formas.triangle(cx, cy, cx + cos(a0) * r, cy + sin(a0) * r, cx + cos(a0 + 0.7853982f) * r, cy + sin(a0 + 0.7853982f) * r)
        }
        formas.setColor(0.8f, 0.97f, 1f, 0.95f * a)
        for (k in 0 until 8) {
            val a0 = giro + k * 0.7853982f
            formas.rectLine(cx + cos(a0) * r, cy + sin(a0) * r, cx + cos(a0 + 0.7853982f) * r, cy + sin(a0 + 0.7853982f) * r, 2.4f * d)
        }
        for (k in 0 until ESQUIRLAS_DEL_ORBE) {
            val base = giro * 0.7f + k * 6.2831855f / ESQUIRLAS_DEL_ORBE
            val punta = r * (1.55f + 0.2f * (k % 2))
            val ax = cx + cos(base - 0.2f) * r * 0.95f
            val ay = cy + sin(base - 0.2f) * r * 0.95f
            val bx = cx + cos(base + 0.2f) * r * 0.95f
            val by = cy + sin(base + 0.2f) * r * 0.95f
            val tx = cx + cos(base) * punta
            val ty = cy + sin(base) * punta
            formas.setColor(0.45f, 0.9f, 1f, 0.8f * a)
            formas.triangle(ax, ay, tx, ty, bx, by)
            formas.setColor(0.9f, 1f, 1f, 0.95f * a)
            formas.rectLine(ax, ay, tx, ty, 1.4f * d)
            formas.rectLine(tx, ty, bx, by, 1.4f * d)
        }
        rayado(cx, cy, r * 0.8f, 0.8f, 0.97f, 1f, 0.4f * a, d)
        formas.setColor(1f, 1f, 1f, 0.95f * a)
        formas.circle(cx, cy, r * 0.2f, 10)
    }

    private fun orbeMorado(cx: Float, cy: Float, r: Float, a: Float, t: Float, d: Float) {
        val pasos = 28
        formas.setColor(0.62f, 0.35f, 1f, 0.3f * a)
        var ax = cx + r * (1f + 0.05f * sin(t * 2f))
        var ay = cy
        val k0 = 6.2831855f / pasos
        for (k in 1..pasos) {
            val ang = k * k0
            val rr = r * (1f + 0.05f * sin(3f * ang + t * 2f))
            val x = cx + cos(ang) * rr
            val y = cy + sin(ang) * rr
            formas.triangle(cx, cy, ax, ay, x, y)
            ax = x
            ay = y
        }
        formas.setColor(0.78f, 0.6f, 1f, 0.95f * a)
        ax = cx + r * (1f + 0.05f * sin(t * 2f))
        ay = cy
        for (k in 1..pasos) {
            val ang = k * k0
            val rr = r * (1f + 0.05f * sin(3f * ang + t * 2f))
            val x = cx + cos(ang) * rr
            val y = cy + sin(ang) * rr
            formas.rectLine(ax, ay, x, y, 2.6f * d)
            ax = x
            ay = y
        }
        for (k in 0 until GOTAS_DEL_ORBE) {
            val ang = 3.5f + k * 2.4f / (GOTAS_DEL_ORBE - 1)
            val ciclo = t * 0.6f + k * 0.37f
            val fase = ciclo - floor(ciclo)
            val bx = cx + cos(ang) * r
            val by = cy + sin(ang) * r
            val largo = r * (0.25f + 0.45f * SuavizadoDeOrbes.suave(fase))
            val ancho = r * 0.1f * (1f - 0.6f * fase)
            formas.setColor(0.7f, 0.5f, 1f, 0.9f * a)
            formas.triangle(bx - ancho, by, bx + ancho, by, bx, by - largo)
            if (fase > 0.6f) {
                val caida = (fase - 0.6f) / 0.4f
                formas.setColor(0.85f, 0.7f, 1f, 0.9f * (1f - caida) * a)
                formas.circle(bx, by - largo - r * 0.5f * caida, r * 0.08f, 6)
            } else {
                formas.circle(bx, by - largo, r * 0.07f, 6)
            }
        }
        rayado(cx, cy, r * 0.8f, 0.85f, 0.7f, 1f, 0.4f * a, d)
        formas.setColor(1f, 1f, 1f, 0.95f * a)
        formas.circle(cx, cy, r * 0.2f, 10)
    }

    private fun rayado(cx: Float, cy: Float, r: Float, cr: Float, cg: Float, cb: Float, a: Float, d: Float) {
        formas.setColor(cr, cg, cb, a)
        for (k in -1..1) {
            val o = k * 0.4f * r
            val mitad = sqrt(max(0f, r * r - o * o)) * 0.8f
            val ox = -o * 0.7071f
            val oy = o * 0.7071f
            formas.rectLine(cx + ox - mitad * 0.7071f, cy + oy - mitad * 0.7071f, cx + ox + mitad * 0.7071f, cy + oy + mitad * 0.7071f, 1.1f * d)
        }
    }

    private fun aro(cx: Float, cy: Float, r: Float, grosor: Float) {
        val pasos = 20
        var ax = cx + r
        var ay = cy
        for (k in 1..pasos) {
            val ang = k * 6.2831855f / pasos
            val x = cx + cos(ang) * r
            val y = cy + sin(ang) * r
            formas.rectLine(ax, ay, x, y, grosor)
            ax = x
            ay = y
        }
    }

    private fun contorno(f: FormaSuave, cx: Float, cy: Float, ca: Float, sa: Float, esc: Float, grosor: Float) {
        var ax = cx + (f.x[0] * ca - f.y[0] * sa) * esc
        var ay = cy + (f.x[0] * sa + f.y[0] * ca) * esc
        val primeroX = ax
        val primeroY = ay
        for (i in 1..f.cantidad) {
            val j = if (i == f.cantidad) 0 else i
            val x = if (j == 0) primeroX else cx + (f.x[j] * ca - f.y[j] * sa) * esc
            val y = if (j == 0) primeroY else cy + (f.x[j] * sa + f.y[j] * ca) * esc
            formas.rectLine(ax, ay, x, y, grosor)
            ax = x
            ay = y
        }
    }

    private fun relleno(f: FormaSuave, cx: Float, cy: Float, ca: Float, sa: Float, esc: Float) {
        var ax = cx + (f.x[0] * ca - f.y[0] * sa) * esc
        var ay = cy + (f.x[0] * sa + f.y[0] * ca) * esc
        val primeroX = ax
        val primeroY = ay
        for (i in 1..f.cantidad) {
            val j = if (i == f.cantidad) 0 else i
            val x = if (j == 0) primeroX else cx + (f.x[j] * ca - f.y[j] * sa) * esc
            val y = if (j == 0) primeroY else cy + (f.x[j] * sa + f.y[j] * ca) * esc
            formas.triangle(cx, cy, ax, ay, x, y)
            ax = x
            ay = y
        }
    }

    fun bolaDeFuego(cx: Float, cy: Float, angulo: Float, escala: Float, edad: Float, alfaBase: Float, alto: Float, d: Float) {
        val a = alfaBase * SuavizadoDeOrbes.entradaDelDisparo(edad)
        val u = ProyectilesDeOrbes.UNIDAD_DE_LA_BOLA * escala * alto
        val ca = cos(angulo)
        val sa = sin(angulo)
        formas.setColor(1f, 0.45f, 0.08f, 0.5f * a)
        relleno(bola, cx, cy, ca, sa, u)
        formas.setColor(1f, 0.8f, 0.3f, 0.95f * a)
        contorno(bola, cx, cy, ca, sa, u, max(1.6f * d, 2f))
        formas.setColor(1f, 0.97f, 0.7f, 0.95f * a)
        relleno(nucleoDeLaBola, cx, cy, ca, sa, u)
        destello.encolar(cx - 60f * u, cy - 60f * u, 120f * u, 120f * u, 1f, 0.55f, 0.15f, 0.4f * a)
    }

    fun cristalDeHielo(cx: Float, cy: Float, angulo: Float, escala: Float, edad: Float, alfaBase: Float, alto: Float, d: Float) {
        val a = alfaBase * SuavizadoDeOrbes.entradaDelDisparo(edad)
        val u = ProyectilesDeOrbes.UNIDAD_DEL_CRISTAL * escala * alto
        val ca = cos(angulo)
        val sa = sin(angulo)
        val estela = ProyectilesDeOrbes.impulsoDeLanzamiento(edad)
        for (k in -1..1) {
            val ly = k * 8f
            val largo = (26f + 14f * (estela - 1f)) * (1f - 0.25f * abs(k))
            formas.setColor(0.6f, 0.92f, 1f, 0.45f * a)
            formas.rectLine(
                cx + (-50f * ca - ly * sa) * u, cy + (-50f * sa + ly * ca) * u,
                cx + ((-50f - largo) * ca - ly * sa) * u, cy + ((-50f - largo) * sa + ly * ca) * u, max(1.2f * d, 1.5f),
            )
        }
        formas.setColor(0.35f, 0.85f, 1f, 0.55f * a)
        relleno(cristal, cx, cy, ca, sa, u)
        formas.setColor(0.8f, 0.97f, 1f, 0.95f * a)
        contorno(cristal, cx, cy, ca, sa, u, max(1.6f * d, 2f))
        formas.setColor(0.9f, 1f, 1f, 0.8f * a)
        contorno(faceta, cx, cy, ca, sa, u, max(1.1f * d, 1.4f))
        formas.setColor(1f, 1f, 1f, 0.95f * a)
        formas.rectLine(
            cx + 56f * ca * u, cy + 56f * sa * u, cx - 42f * ca * u, cy - 42f * sa * u, max(1.3f * d, 1.6f),
        )
        destello.encolar(cx - 50f * u, cy - 50f * u, 100f * u, 100f * u, 0.239f, 0.85f, 1f, 0.35f * a)
    }

    fun anilloMorado(ox: Float, oy: Float, radio: Float, centro: Float, hueco: Float, escala: Float, edad: Float, alfaBase: Float, alto: Float, reloj: Float, d: Float) {
        if (radio < 1f) return
        val a = alfaBase * SuavizadoDeOrbes.entradaDelDisparo(edad)
        val u = ProyectilesDeOrbes.UNIDAD_DEL_ANILLO * escala * alto
        val abertura = ProyectilesDeOrbes.abertura(hueco * alto, radio)
        val desde = centro + abertura
        val total = 6.2831855f - 2f * abertura
        if (total <= 0.01f) return
        val pasos = max(8, ceil(total / 6.2831855f * ANILLO_PASOS).toInt())
        val paso = total / pasos
        val grosor = max(2f * d, 2.4f)
        for (capa in 0 until 2) {
            val desfase = if (capa == 0) 11f else -13f
            var ax = 0f
            var ay = 0f
            for (k in 0..pasos) {
                val ang = desde + k * paso
                val onda = ProyectilesDeOrbes.AMPLITUD_DE_LA_ONDA * sin(ProyectilesDeOrbes.ONDAS_DEL_ANILLO * (ang - centro) + reloj * 4f * (if (capa == 0) 1f else -1f))
                val rr = radio + (desfase + onda) * u
                val x = ox + cos(ang) * rr
                val y = oy + sin(ang) * rr
                if (k > 0) {
                    formas.setColor(0.62f, 0.35f, 1f, 0.22f * a)
                    formas.rectLine(ax, ay, x, y, grosor * 3.2f)
                    formas.setColor(if (capa == 0) 0.85f else 0.72f, if (capa == 0) 0.8f else 0.55f, 1f, 0.95f * a)
                    formas.rectLine(ax, ay, x, y, grosor)
                }
                ax = x
                ay = y
            }
        }
        formas.setColor(1f, 1f, 1f, 0.9f * a)
        val punto = max(3.6f * d, 4f)
        val medio = radio - 1f * u
        formas.circle(ox + cos(desde) * medio, oy + sin(desde) * medio, punto, 8)
        formas.circle(ox + cos(desde + total) * medio, oy + sin(desde + total) * medio, punto, 8)
    }

    fun estadoDelJugador(efectos: EfectosDeEstado, cx: Float, cy: Float, radio: Float, reloj: Float, alfa: Float, d: Float) {
        if (efectos.congelado) {
            val k = (efectos.segundosCongelado / EfectosDeEstado.SEGUNDOS_CONGELADO).coerceIn(0f, 1f)
            formas.setColor(0.45f, 0.9f, 1f, 0.3f * alfa)
            formas.circle(cx, cy, radio * 1.35f, 18)
            for (m in 0 until 9) {
                val ang = m * 6.2831855f / 9f + 0.3f
                val punta = radio * (1.6f + 0.2f * (m % 2)) * (0.6f + 0.4f * k)
                val x1 = cx + cos(ang - 0.18f) * radio * 1.1f
                val y1 = cy + sin(ang - 0.18f) * radio * 1.1f
                val x2 = cx + cos(ang + 0.18f) * radio * 1.1f
                val y2 = cy + sin(ang + 0.18f) * radio * 1.1f
                formas.setColor(0.8f, 0.97f, 1f, 0.8f * alfa)
                formas.triangle(x1, y1, cx + cos(ang) * punta, cy + sin(ang) * punta, x2, y2)
            }
        }
        if (efectos.quemando) {
            for (m in 0 until 6) {
                val ang = m * 1.0471976f + reloj * 0.8f
                val base = radio * 1.0f
                val largo = radio * (0.45f + 0.25f * sin(reloj * 9f + m * 1.9f))
                val x1 = cx + cos(ang - 0.28f) * base
                val y1 = cy + sin(ang - 0.28f) * base
                val x2 = cx + cos(ang + 0.28f) * base
                val y2 = cy + sin(ang + 0.28f) * base
                formas.setColor(1f, 0.5f, 0.1f, 0.85f * alfa)
                formas.triangle(x1, y1, cx + cos(ang) * (base + largo), cy + sin(ang) * (base + largo) + largo * 0.4f, x2, y2)
                formas.setColor(1f, 0.9f, 0.45f, 0.8f * alfa)
                formas.triangle(x1 * 0.5f + cx * 0.5f, y1 * 0.5f + cy * 0.5f, cx + cos(ang) * (base + largo * 0.5f), cy + sin(ang) * (base + largo * 0.5f) + largo * 0.2f, x2 * 0.5f + cx * 0.5f, y2 * 0.5f + cy * 0.5f)
            }
        }
        if (efectos.ralentizado) {
            for (m in 0 until 4) {
                val ciclo = reloj * 1.5f + m * 0.25f
                val f = ciclo - floor(ciclo)
                formas.setColor(0.62f, 0.35f, 1f, 0.5f * (1f - f) * alfa)
                formas.rectLine(cx - radio * (0.6f + 1.8f * f), cy + radio * (m - 1.5f) * 0.5f, cx - radio * (1.2f + 2.4f * f), cy + radio * (m - 1.5f) * 0.5f - radio * 0.3f * f, max(1.6f * d, 2f))
            }
            formas.setColor(0.62f, 0.35f, 1f, 0.2f * alfa)
            formas.circle(cx, cy, radio * 1.25f, 16)
        }
    }

    fun ondasDeZen(cx: Float, cy: Float, radio: Float, reloj: Float, alfa: Float, d: Float) {
        for (m in 0 until 3) {
            val ciclo = reloj * 0.25f + m / 3f
            val f = ciclo - floor(ciclo)
            formas.setColor(0.7f, 0.9f, 1f, 0.22f * (1f - f) * alfa)
            aro(cx, cy, radio * (1.4f + 3.2f * SuavizadoDeOrbes.salida(f)), max(1.5f * d, 1.5f))
        }
    }

    companion object {
        const val RETROCESO_AL_CARGAR = 0.45f
        const val LENGUAS_DEL_ORBE = 9
        const val ESQUIRLAS_DEL_ORBE = 9
        const val GOTAS_DEL_ORBE = 5
        const val ANILLO_PASOS = 120
        const val ABERTURA_DE_LA_MIRA = 0.45f
        const val PASOS_DEL_ARCO_DE_LA_MIRA = 6
    }
}
