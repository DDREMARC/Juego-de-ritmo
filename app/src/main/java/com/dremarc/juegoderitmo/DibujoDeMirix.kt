package com.dremarc.juegoderitmo

import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

interface LienzoDeMirix {
    fun color(rgb: Int)

    fun triangulo(x1: Float, y1: Float, x2: Float, y2: Float, x3: Float, y3: Float)
}

class DibujoDeMirix(private val lienzo: LienzoDeMirix) {
    private val m = FloatArray(6 * PROFUNDIDAD)
    private var nivel = 0
    private val px = FloatArray(MAXIMO)
    private val py = FloatArray(MAXIMO)
    private val jx = FloatArray(MAXIMO)
    private val jy = FloatArray(MAXIMO)
    private val orden = IntArray(MAXIMO)
    private val triangulos = IntArray(3 * MAXIMO)
    private var semilla = 1
    private var rx = 0f
    private var ry = 0f
    private val torX = FloatArray(10)
    private val torY = FloatArray(10)
    private val qb = Array(2) { FloatArray(12) }
    private val ql = Array(2) { FloatArray(12) }
    private val munecaX = FloatArray(2)
    private val munecaY = FloatArray(2)
    private val codoX = FloatArray(2)
    private val codoY = FloatArray(2)
    private var ikX = 0f
    private var ikY = 0f
    private var fc1 = 0f
    private var fc2 = 0f
    private var fc3 = 0f
    private val ex = FloatArray(48)
    private val ey = FloatArray(48)
    private var bx = 0f
    private var by = 0f

    fun dibujar(p: PoseDeMirix, cuadroDeLapiz: Int, origenX: Float, origenY: Float, escala: Float) {
        semilla = cuadroDeLapiz * 2654435 + 12345
        if (semilla == 0) semilla = 1
        nivel = 0
        m[0] = escala
        m[1] = 0f
        m[2] = 0f
        m[3] = -escala
        m[4] = origenX
        m[5] = origenY
        figura(p)
    }

    private fun azar(a: Float, b: Float): Float {
        var x = semilla
        x = x xor (x shl 13)
        x = x xor (x ushr 17)
        x = x xor (x shl 5)
        semilla = x
        return a + (b - a) * ((x ushr 8) / 16777216f)
    }

    private fun empujar() {
        val o = nivel * 6
        nivel++
        val n = nivel * 6
        for (i in 0 until 6) m[n + i] = m[o + i]
    }

    private fun sacar() {
        nivel--
    }

    private fun trasladar(x: Float, y: Float) {
        val o = nivel * 6
        m[o + 4] = m[o] * x + m[o + 2] * y + m[o + 4]
        m[o + 5] = m[o + 1] * x + m[o + 3] * y + m[o + 5]
    }

    private fun rotar(grados: Float) {
        val r = grados * RADIANES
        val c = cos(r)
        val s = sin(r)
        val o = nivel * 6
        val a = m[o]
        val b = m[o + 1]
        val cc = m[o + 2]
        val d = m[o + 3]
        m[o] = a * c + cc * s
        m[o + 1] = b * c + d * s
        m[o + 2] = -a * s + cc * c
        m[o + 3] = -b * s + d * c
    }

    private fun escalar(sx: Float, sy: Float) {
        val o = nivel * 6
        m[o] *= sx
        m[o + 1] *= sx
        m[o + 2] *= sy
        m[o + 3] *= sy
    }

    private fun tamanoDelMundo(): Float {
        val o = nivel * 6
        return sqrt(abs(m[o] * m[o + 3] - m[o + 1] * m[o + 2]))
    }

    private fun tx(x: Float, y: Float): Float {
        val o = nivel * 6
        return m[o] * x + m[o + 2] * y + m[o + 4]
    }

    private fun ty(x: Float, y: Float): Float {
        val o = nivel * 6
        return m[o + 1] * x + m[o + 3] * y + m[o + 5]
    }

    private fun tri(ax: Float, ay: Float, bx: Float, by: Float, cx: Float, cy: Float) {
        lienzo.triangulo(tx(ax, ay), ty(ax, ay), tx(bx, by), ty(bx, by), tx(cx, cy), ty(cx, cy))
    }

    private fun segmento(x1: Float, y1: Float, x2: Float, y2: Float, w: Float) {
        val dx = x2 - x1
        val dy = y2 - y1
        val l = hypot(dx, dy)
        if (l < 1e-4f) return
        val nx = -dy / l * w / 2f
        val ny = dx / l * w / 2f
        tri(x1 + nx, y1 + ny, x1 - nx, y1 - ny, x2 + nx, y2 + ny)
        tri(x1 - nx, y1 - ny, x2 - nx, y2 - ny, x2 + nx, y2 + ny)
    }

    private fun punto(x: Float, y: Float, w: Float) {
        val r = w / 2f
        val rw = r * tamanoDelMundo()
        if (rw < 1.6f) return
        val c = if (rw < 7f) COS8 else COS12
        val sn = if (rw < 7f) SEN8 else SEN12
        val n = c.size - 1
        var a0x = x + r
        var a0y = y
        for (i in 1..n) {
            val a1x = x + r * c[i]
            val a1y = y + r * sn[i]
            tri(x, y, a0x, a0y, a1x, a1y)
            a0x = a1x
            a0y = a1y
        }
    }

    private fun trazoDe(x: FloatArray, y: FloatArray, n: Int, cerrado: Boolean, w: Float, conPuntos: Boolean) {
        val lados = if (cerrado) n else n - 1
        for (i in 0 until lados) {
            val j = if (i + 1 == n) 0 else i + 1
            segmento(x[i], y[i], x[j], y[j], w)
        }
        if (conPuntos) for (i in 0 until n) punto(x[i], y[i], w)
    }

    private fun triangular(n: Int): Int {
        if (n < 3) return 0
        var area = 0f
        for (i in 0 until n) {
            val j = if (i + 1 == n) 0 else i + 1
            area += px[i] * py[j] - px[j] * py[i]
        }
        for (i in 0 until n) orden[i] = if (area < 0f) n - 1 - i else i
        var restantes = n
        var escritos = 0
        var intentos = 0
        var i = 0
        while (restantes > 3 && intentos < restantes * restantes + 8) {
            val a = orden[(i + restantes - 1) % restantes]
            val b = orden[i % restantes]
            val c = orden[(i + 1) % restantes]
            if (esOreja(restantes, a, b, c)) {
                triangulos[escritos++] = a
                triangulos[escritos++] = b
                triangulos[escritos++] = c
                for (k in i % restantes until restantes - 1) orden[k] = orden[k + 1]
                restantes--
                intentos = 0
            } else {
                i++
                intentos++
            }
        }
        if (restantes == 3) {
            triangulos[escritos++] = orden[0]
            triangulos[escritos++] = orden[1]
            triangulos[escritos++] = orden[2]
        } else {
            for (k in 1 until restantes - 1) {
                triangulos[escritos++] = orden[0]
                triangulos[escritos++] = orden[k]
                triangulos[escritos++] = orden[k + 1]
            }
        }
        return escritos
    }

    private fun cruz(a: Int, b: Int, c: Int): Float = (px[b] - px[a]) * (py[c] - py[a]) - (py[b] - py[a]) * (px[c] - px[a])

    private fun esOreja(restantes: Int, a: Int, b: Int, c: Int): Boolean {
        if (cruz(a, b, c) <= 1e-6f) return false
        for (k in 0 until restantes) {
            val p = orden[k]
            if (p == a || p == b || p == c) continue
            if (cruz(a, b, p) >= 0f && cruz(b, c, p) >= 0f && cruz(c, a, p) >= 0f) return false
        }
        return true
    }

    private fun rellenar(n: Int, rgb: Int) {
        lienzo.color(rgb)
        val t = triangular(n)
        var i = 0
        while (i < t) {
            tri(px[triangulos[i]], py[triangulos[i]], px[triangulos[i + 1]], py[triangulos[i + 1]], px[triangulos[i + 2]], py[triangulos[i + 2]])
            i += 3
        }
    }

    private fun raw(n: Int, trazo: Int, w: Float, cerrado: Boolean, relleno: Int = SIN_COLOR) {
        if (relleno != SIN_COLOR) rellenar(n, relleno)
        lienzo.color(trazo)
        trazoDe(px, py, n, cerrado, w, true)
    }

    private fun re(n: Int, relleno: Int) {
        rellenar(n, relleno)
        trazoDe(px, py, n, true, 1.5f, false)
    }

    private fun tr(n: Int, c: Int, w: Float, cerrado: Boolean, amplitud: Float, pasadas: Int) {
        lienzo.color(c)
        trazoDe(px, py, n, cerrado, w, true)
        for (q in 0 until pasadas) {
            for (i in 0 until n) {
                jx[i] = px[i] + azar(-amplitud, amplitud)
                jy[i] = py[i] + azar(-amplitud, amplitud)
            }
            val lados = if (cerrado) n else n - 1
            for (i in 0 until lados) {
                val j = if (i + 1 == n) 0 else i + 1
                val ax = jx[i]
                val ay = jy[i]
                val cx = jx[j]
                val cy = jy[j]
                var l = hypot(cx - ax, cy - ay)
                if (l == 0f) l = 1f
                val e = azar(1f, 5f) / l
                val dx = (cx - ax) * e
                val dy = (cy - ay) * e
                segmento(ax - dx, ay - dy, cx + dx, cy + dy, 1.5f)
            }
        }
    }

    private fun sh(n: Int, relleno: Int, c: Int, w: Float, cerrado: Boolean = true, amplitud: Float = 5f, pasadas: Int = 2) {
        re(n, relleno)
        tr(n, c, w, cerrado, amplitud, pasadas)
    }

    private fun cargar(a: FloatArray, espejo: Boolean = false): Int {
        val n = a.size / 2
        for (i in 0 until n) {
            px[i] = if (espejo) -a[2 * i] else a[2 * i]
            py[i] = a[2 * i + 1]
        }
        return n
    }

    private fun limite(ax: Float, ay: Float, bx: Float, by: Float, cx: Float, cy: Float, w0: Float, w1: Float, w2: Float, q: FloatArray) {
        var l1 = hypot(bx - ax, by - ay)
        if (l1 == 0f) l1 = 1f
        val n1x = -(by - ay) / l1
        val n1y = (bx - ax) / l1
        var l2 = hypot(cx - bx, cy - by)
        if (l2 == 0f) l2 = 1f
        val n2x = -(cy - by) / l2
        val n2y = (cx - bx) / l2
        var mx = n1x + n2x
        var my = n1y + n2y
        var l = hypot(mx, my)
        if (l == 0f) l = 1f
        mx /= l
        my /= l
        val k = min(1.25f, 1f / max(0.5f, mx * n1x + my * n1y)) * w1
        q[0] = ax + n1x * w0
        q[1] = ay + n1y * w0
        q[2] = bx + mx * k
        q[3] = by + my * k
        q[4] = cx + n2x * w2
        q[5] = cy + n2y * w2
        q[6] = cx - n2x * w2
        q[7] = cy - n2y * w2
        q[8] = bx - mx * k
        q[9] = by - my * k
        q[10] = ax - n1x * w0
        q[11] = ay - n1y * w0
    }

    private fun cinematica(ax: Float, ay: Float, bx0: Float, by0: Float, l1: Float, l2: Float, s: Float, ky: Float) {
        var cx = bx0
        var cy = by0
        var dx = cx - ax
        var dy = cy - ay
        var d = hypot(dx, dy)
        if (d == 0f) d = 1f
        val mm = (l1 + l2) * 0.998f
        if (d > mm) {
            cx = ax + dx / d * mm
            cy = ay + dy / d * mm
            dx = cx - ax
            dy = cy - ay
            d = mm
        }
        d = max(d, abs(l1 - l2) + 4f)
        val u = (l1 * l1 - l2 * l2 + d * d) / (2f * d)
        val h = sqrt(max(0f, l1 * l1 - u * u))
        val ex = dx / d
        val ey = dy / d
        val c1x = ax + ex * u - ey * h
        val c1y = ay + ey * u + ex * h
        val c2x = ax + ex * u + ey * h
        val c2y = ay + ey * u - ex * h
        if (s * c1x + ky * c1y >= s * c2x + ky * c2y) {
            ikX = c1x
            ikY = c1y
        } else {
            ikX = c2x
            ikY = c2y
        }
        bx = cx
        by = cy
    }

    private fun girar(x: Float, y: Float, cx: Float, cy: Float, a: Float) {
        val c = cos(a)
        val s = sin(a)
        rx = cx + (x - cx) * c - (y - cy) * s
        ry = cy + (x - cx) * s + (y - cy) * c
    }

    private fun zapa(x: Float, y: Float, a: Float, s: Float) {
        val c = if (s > 0f) VERDE else CREMA
        empujar()
        trasladar(x, y)
        rotar(a)
        escalar(s, 1f)
        var n = cargar(ZAPA)
        sh(n, if (s > 0f) ZAPA_D else ZAPA_I, c, 7f, true, 6f, 3)
        n = cargar(ZAPA_L1)
        tr(n, c, 4f, false, 3f, 1)
        n = cargar(ZAPA_L2)
        tr(n, c, 3.5f, false, 3f, 1)
        sacar()
    }

    private fun trazoAbierto(a: FloatArray, rgb: Int, w: Float, espejo: Boolean = false) {
        val n = cargar(a, espejo)
        raw(n, rgb, w, false)
    }

    private fun cara(e: Int) {
        for (ii in 0 until 2) {
            val x = (2 * ii - 1) * 39f
            if (e == FELIZ) {
                px[0] = x - 21f; py[0] = 30f
                px[1] = x - 8f; py[1] = 12f
                px[2] = x + 8f; py[2] = 12f
                px[3] = x + 21f; py[3] = 30f
                raw(4, CREMA, 7.5f, false)
            } else {
                px[0] = x - 21f; py[0] = 22f
                px[1] = x - 8f; py[1] = 35f
                px[2] = x + 8f; py[2] = 35f
                px[3] = x + 21f; py[3] = 22f
                raw(4, CREMA, 7f, false)
            }
        }
        if (e == CALMA) {
            px[0] = -10f; py[0] = 70f
            px[1] = 0f; py[1] = 76f
            px[2] = 10f; py[2] = 70f
            raw(3, CREMA, 5f, false)
        } else {
            px[0] = -15f; py[0] = 65f
            px[1] = 15f; py[1] = 65f
            px[2] = 8f; py[2] = 82f
            px[3] = -8f; py[3] = 82f
            raw(4, CREMA, 5f, true, BOCA)
        }
    }

    private fun elipseRecortada(cx: Float, cy: Float, rx: Float, ry: Float, yMinimo: Float, rgb: Int) {
        lienzo.color(rgb)
        var n = 0
        val c = COS20
        val sn = SEN20
        for (i in 0 until 20) {
            val x1 = cx + rx * c[i]
            val y1 = cy + ry * sn[i]
            val j = if (i == 19) 0 else i + 1
            val x2 = cx + rx * c[j]
            val y2 = cy + ry * sn[j]
            val d1 = y1 >= yMinimo
            val d2 = y2 >= yMinimo
            if (d1) {
                ex[n] = x1
                ey[n] = y1
                n++
            }
            if (d1 != d2) {
                val k = (yMinimo - y1) / (y2 - y1)
                ex[n] = x1 + (x2 - x1) * k
                ey[n] = yMinimo
                n++
            }
        }
        for (i in 1 until n - 1) tri(ex[0], ey[0], ex[i], ey[i], ex[i + 1], ey[i + 1])
    }

    private fun elipseRaw(cx: Float, cy: Float, rx: Float, ry: Float, relleno: Int) {
        for (i in 0 until 16) {
            px[i] = cx + rx * COS16[i]
            py[i] = cy + ry * SEN16[i]
        }
        raw(16, CREMA, 5f, true, relleno)
    }

    private fun caraAburrida() {
        val lid = fc2
        val y = 8f + 34f * lid
        for (ii in 0 until 2) {
            val s = 2 * ii - 1
            val x = s * 39f
            if (lid > 0.9f) {
                px[0] = x - 21f; py[0] = 36f
                px[1] = x; py[1] = 40f
                px[2] = x + 21f; py[2] = 36f
                raw(3, CREMA, 7f, false)
            } else {
                elipseRecortada(x, 28f, 19f, 26f, y, 0xf7f5ea)
                elipseRecortada(x + fc1, 31f, 14f, 20f, y, 0x16a268)
                elipseRecortada(x + fc1 * 1.2f, 31f, 7.5f, 11f, y, 0x08130e)
                elipseRecortada(x + fc1 - 6f, 27f, 4f, 4f, y, 0xffffff)
                px[0] = x - 22f; py[0] = y
                px[1] = x + 22f; py[1] = y
                raw(2, CREMA, 7f, false)
            }
            px[0] = x - s * 15f; py[0] = -10f
            px[1] = x + s * 17f; py[1] = -4f
            raw(2, CREMA, 5f, false)
        }
        if (fc3 > 0.15f) {
            elipseRaw(4f, 74f, 5f + 4f * fc3, 2f + 6f * fc3, BOCA)
        } else {
            px[0] = -15f; py[0] = 76f
            px[1] = 2f; py[1] = 71f
            px[2] = 18f; py[2] = 75f
            raw(3, CREMA, 5f, false)
        }
    }

    private fun caraSorprendida() {
        val ab = fc1
        val ry = 10f + 21f * ab
        for (ii in 0 until 2) {
            val s = 2 * ii - 1
            val x = s * 39f
            val eje = if (ry - 2f < 17f) ry - 2f else 17f
            lienzo.color(0xf7f5ea)
            relleno16(x, 24f, 21f, ry)
            lienzo.color(0x16a268)
            relleno16(x, 25f, 13f, eje)
            lienzo.color(0x08130e)
            relleno16(x, 25f, 6.5f, 9f)
            lienzo.color(0xffffff)
            relleno16(x - 6f, 16f, 5.5f, 5.5f)
            px[0] = x - 20f; py[0] = 23f - ry
            px[1] = x - 7f; py[1] = 18f - ry
            px[2] = x + 8f; py[2] = 18f - ry
            px[3] = x + 20f; py[3] = 23f - ry
            raw(4, CREMA, 6f, false)
            px[0] = x - s * 14f; py[0] = -19f - 11f * fc3
            px[1] = x + s * 15f; py[1] = -15f - 9f * fc3
            raw(2, CREMA, 5f, false)
        }
        elipseRaw(2f, 74f, 5f + 5f * fc2, 3f + 8f * fc2, BOCA)
    }

    private fun relleno16(cx: Float, cy: Float, rx: Float, ry: Float) {
        for (i in 0 until 16) {
            val j = if (i == 15) 0 else i + 1
            tri(cx, cy, cx + rx * COS16[i], cy + ry * SEN16[i], cx + rx * COS16[j], cy + ry * SEN16[j])
        }
    }

    private fun cara3(e: Int) {
        if (e == FELIZ || e == CALMA) {
            cara(e)
            return
        }
        if (e == ABURRIDA) {
            caraAburrida()
            return
        }
        if (e == SORPRENDIDA) {
            caraSorprendida()
            return
        }
        for (ii in 0 until 2) {
            val s = 2 * ii - 1
            val x = s * 39f
            if (e == GUINO && s > 0) {
                px[0] = x - 20f; py[0] = 20f
                px[1] = x; py[1] = 30f
                px[2] = x + 20f; py[2] = 18f
                raw(3, CREMA, 8f, false)
                continue
            }
            elipseRecortada(x, 26f, 19f, 26f, 13f, 0xf7f5ea)
            elipseRecortada(x + 4f, 28f, 15f, 22f, 13f, 0x16a268)
            elipseRecortada(x + 5f, 27f, 8f, 12f, 13f, 0x08130e)
            elipseRecortada(x - 2f, 20f, 5f, 5f, 13f, 0xffffff)
            px[0] = x - s * 20f; py[0] = 11f
            px[1] = x + s * 18f; py[1] = 11f
            px[2] = x + s * 27f; py[2] = 16f
            raw(3, CREMA, 7f, false)
            px[0] = x - s * 14f; py[0] = if (s < 0) -12f else -20f
            px[1] = x + s * 16f; py[1] = if (s < 0) -10f else -24f
            raw(2, CREMA, 5f, false)
        }
        if (e == PICARA) {
            px[0] = -16f; py[0] = 70f
            px[1] = 4f; py[1] = 75f
            px[2] = 20f; py[2] = 64f
            raw(3, CREMA, 5f, false)
        } else {
            px[0] = -14f; py[0] = 66f
            px[1] = 18f; py[1] = 60f
            px[2] = 12f; py[2] = 80f
            px[3] = -4f; py[3] = 82f
            raw(4, CREMA, 5f, true, BOCA)
        }
    }

    private fun mano(i: Int, tipo: Int, ab: Float, mu: Float, s: Float) {
        val wx = munecaX[i]
        val wy = munecaY[i]
        val a = atan2(wy - codoY[i], wx - codoX[i]) * GRADOS + mu
        empujar()
        trasladar(wx, wy)
        rotar(a)
        escalar(1f, s)
        if (tipo == ABIERTA) {
            val n = cargar(MANO_ABIERTA)
            sh(n, PIEL, CREMA, 5f, true, 2f, 1)
        } else if (tipo == CHAS) {
            val n = cargar(MANO_CHAS)
            py[2] = -22f + 6f * ab
            py[3] = -12f + 6f * ab
            sh(n, PIEL, CREMA, 5f, true, 2f, 1)
        } else {
            val n = cargar(MANO_PUNO)
            sh(n, PIEL, CREMA, 5f, true, 3f, 1)
        }
        sacar()
        if (tipo == CHAS && ab > 0.05f) {
            val x = wx + 30f * cos(a * RADIANES)
            val y = wy + 30f * sin(a * RADIANES)
            lienzo.color(NARANJA)
            for (k in 0 until 5) {
                val r = (a - 80f + 40f * k) * RADIANES
                val r0 = 20f + 16f * ab
                val r1 = 28f + 30f * ab
                segmento(x + r0 * cos(r), y + r0 * sin(r), x + r1 * cos(r), y + r1 * sin(r), 5f)
                punto(x + r0 * cos(r), y + r0 * sin(r), 5f)
                punto(x + r1 * cos(r), y + r1 * sin(r), 5f)
            }
        }
    }

    private fun figura(p: PoseDeMirix) {
        val v = p.v
        val h0 = v[CanalesDeMirix.H] * 0.72f
        val sxv = v[CanalesDeMirix.SX] * 0.72f
        val mid = v[CanalesDeMirix.MID] * 0.72f
        val cxv = v[CanalesDeMirix.CX] * 0.72f
        var hd = v[CanalesDeMirix.HD] * 0.62f
        val sdv = v[CanalesDeMirix.SD] * 0.62f
        val cyv = v[CanalesDeMirix.CY] * 0.62f
        val pix = v[CanalesDeMirix.LX] * 0.86f + 11f
        val piy = 268f + (v[CanalesDeMirix.LY] - 392f) * 0.8f
        val pir = v[CanalesDeMirix.LR]
        val pdx = v[CanalesDeMirix.RX] * 0.86f - 11f
        val pdy = 268f + (v[CanalesDeMirix.RY] - 392f) * 0.8f
        val pdr = v[CanalesDeMirix.RR]
        val ro = v[CanalesDeMirix.RO] * RADIANES
        val hr = v[CanalesDeMirix.HR] * RADIANES
        val sw = v[CanalesDeMirix.SW]
        val det = p.detras
        val lp = 36f
        for (ii in 0 until 2) {
            val lado = 2 * ii - 1
            val fx = if (lado < 0) pix else pdx
            val fy = if (lado < 0) piy else pdy
            val dx = min(150f, abs(fx - (h0 + lado * 22f)))
            val q = fy - 25f - 174f - lado * 22f * sin(hr) - sqrt(max(0f, (2f * lp) * (2f * lp) - dx * dx))
            hd = 0.5f * (hd + q + sqrt((hd - q) * (hd - q) + 16f))
        }
        val hy = 188f + hd
        val sx = h0 + sxv
        val yy = hd + sdv
        val x0 = sx + cxv
        val y0 = yy + cyv
        val a = v[CanalesDeMirix.A]

        empujar()
        trasladar(x0, y0)
        girarGrupo(a)
        trasladar(0f, -16.8f)
        escalar(1.16f, 1.16f)
        atras(sw)
        sacar()

        for (i in 0 until 2) {
            val s = if (i == 0) -1f else 1f
            val th = if (i == 0) v[CanalesDeMirix.BI1] else v[CanalesDeMirix.BD1]
            val ph = if (i == 0) v[CanalesDeMirix.BI2] else v[CanalesDeMirix.BD2]
            girar(sx + s * 36f, 134f + yy - 9f * max(0f, min(1f, (th - 50f) / 70f)), sx, 138f + yy, ro)
            val sxx = rx
            val syy = ry
            val a1 = th * RADIANES
            val a2 = (th + ph) * RADIANES
            val ex = sxx + s * 43f * sin(a1)
            val ey = syy + 43f * cos(a1)
            val mx = ex + s * 54f * sin(a2)
            val my = ey + 54f * cos(a2)
            val wx = mx - (mx - ex) * 0.22f
            val wy = my - (my - ey) * 0.22f
            limite(sxx, syy, ex, ey, wx, wy, 19f, 18f, 22f, qb[i])
            munecaX[i] = wx
            munecaY[i] = wy
            codoX[i] = ex
            codoY[i] = ey
        }
        val tipoI = p.manoIzquierda
        val tipoD = p.manoDerecha
        if (det) {
            for (i in 0 until 2) {
                mano(i, if (i == 0) tipoI else tipoD, if (i == 0) v[CanalesDeMirix.AB_I] else v[CanalesDeMirix.AB_D], if (i == 0) v[CanalesDeMirix.WI] else v[CanalesDeMirix.WD], if (i == 0) -1f else 1f)
                cargarLimite(qb[i], 0)
                tr(6, if (i == 0) CREMA else VERDE, 12f, true, 8f, 2)
                re(6, TINTA_DE_LA_ROPA)
            }
        }
        for (i in 0 until 2) {
            val s = if (i == 0) -1f else 1f
            val fx = if (i == 0) pix else pdx
            val fy = if (i == 0) piy else pdy
            val fr = if (i == 0) pir else pdr
            empujar()
            trasladar(fx, fy)
            escalar(0.84f, 0.84f)
            trasladar(-fx, -fy)
            zapa(fx, fy, fr, s)
            sacar()
            girar(h0 + s * 22f, hy - 12f, h0, hy, hr)
            val ax = rx
            val ay = ry
            val fa = fr * RADIANES * 0.35f
            cinematica(ax, ay, fx + 25f * sin(fa), fy - 25f * cos(fa), lp, lp, s, -0.15f)
            val mx = (ax + bx) / 2f
            val my = (ay + by) / 2f
            val tx = fx + 13f * sin(fa)
            val ty = fy - 13f * cos(fa)
            val nx = ax + (tx - ax) * 0.6f
            val ny = ay + (ty - ay) * 0.6f
            val kx = nx + (ikX - mx) * 0.4f
            val ky = ny + (ikY - my) * 0.3f
            bx = tx
            by = ty
            limite(ax, ay, kx, ky, bx, by, 24f, 22.5f, 22.5f, ql[i])
        }
        cargarPelvis(h0, hy, hr)
        tr(6, CREMA, 12f, true, 8f, 2)
        for (i in 0 until 2) {
            cargarLimite(ql[i], 0)
            tr(6, CREMA, 12f, true, 8f, 2)
        }
        cargarPelvis(h0, hy, hr)
        re(6, PANTALON)
        for (i in 0 until 2) {
            cargarLimite(ql[i], 0)
            re(6, PANTALON)
        }
        val c1x = sx
        val c1y = 138f + yy
        val c2x = h0
        val c2y = hy
        val mxm = (sx + h0) / 2f + mid
        val cym = 166f + (yy + hd) / 2f
        girar(sx - 30f, 108f + yy, c1x, c1y, ro); torX[0] = rx; torY[0] = ry
        girar(sx - 54f, 124f + yy, c1x, c1y, ro); torX[1] = rx; torY[1] = ry
        girar(sx - 50f, 148f + yy, c1x, c1y, ro); torX[2] = rx; torY[2] = ry
        torX[3] = mxm - 55f; torY[3] = cym
        girar(h0 - 60f, hy + 14f, c2x, c2y, hr); torX[4] = rx; torY[4] = ry
        girar(h0 + 60f, hy + 14f, c2x, c2y, hr); torX[5] = rx; torY[5] = ry
        torX[6] = mxm + 55f; torY[6] = cym
        girar(sx + 50f, 148f + yy, c1x, c1y, ro); torX[7] = rx; torY[7] = ry
        girar(sx + 54f, 124f + yy, c1x, c1y, ro); torX[8] = rx; torY[8] = ry
        girar(sx + 30f, 108f + yy, c1x, c1y, ro); torX[9] = rx; torY[9] = ry
        if (!det) {
            for (i in 0 until 2) {
                val n = cargarMangaSuperior(i)
                tr(n, if (i == 0) CREMA else VERDE, 12f, true, 8f, 2)
            }
        }
        for (i in 0 until 10) {
            px[i] = torX[i]
            py[i] = torY[i]
        }
        tr(10, CREMA, 12f, true, 8f, 2)
        re(10, TINTA_DE_LA_ROPA)
        for (i in 0 until 2) {
            val n = cargarMangaSuperior(i)
            re(n, TINTA_DE_LA_ROPA)
        }
        val lx = (sx + h0) / 2f + mid * 0.7f - 1f
        val ly = 160f + yy * 0.6f + hd * 0.4f
        empujar()
        trasladar(lx, ly)
        rotar((v[CanalesDeMirix.RO] + v[CanalesDeMirix.HR]) / 2f)
        trasladar(-lx, -ly)
        trasladar(lx * 0.16f, ly * 0.16f)
        escalar(0.84f, 0.84f)
        px[0] = lx - 46f; py[0] = ly + 4f
        px[1] = lx - 37f; py[1] = ly
        px[2] = lx - 29f; py[2] = ly + 20f
        px[3] = lx - 21f; py[3] = ly - 26f
        px[4] = lx - 4f; py[4] = ly + 2f
        px[5] = lx + 14f; py[5] = ly - 26f
        px[6] = lx + 14f; py[6] = ly + 20f
        raw(7, CREMA, 6f, false)
        px[0] = lx + 14f; py[0] = ly - 26f
        px[1] = lx + 46f; py[1] = ly - 3f
        px[2] = lx + 14f; py[2] = ly + 20f
        raw(3, VERDE, 6f, true, 0x1b7650)
        sacar()
        if (!det) {
            for (i in 0 until 2) {
                mano(i, if (i == 0) tipoI else tipoD, if (i == 0) v[CanalesDeMirix.AB_I] else v[CanalesDeMirix.AB_D], if (i == 0) v[CanalesDeMirix.WI] else v[CanalesDeMirix.WD], if (i == 0) -1f else 1f)
                val c = if (i == 0) CREMA else VERDE
                val n = cargarAntebrazo(i)
                tr(n, c, 12f, true, 8f, 2)
                re(n, TINTA_DE_LA_ROPA)
                cargarCodo(i)
                re(4, TINTA_DE_LA_ROPA)
            }
        }
        empujar()
        trasladar(x0, y0)
        girarGrupo(a)
        trasladar(0f, -16.8f)
        escalar(1.16f, 1.16f)
        fc1 = v[CanalesDeMirix.C1]
        fc2 = v[CanalesDeMirix.C2]
        fc3 = v[CanalesDeMirix.C3]
        cabeza(p.cara, sw)
        sacar()
    }

    private fun girarGrupo(a: Float) {
        trasladar(0f, 105f)
        rotar(a)
        trasladar(0f, -105f)
    }

    private fun cargarPelvis(h0: Float, hy: Float, hr: Float) {
        for (i in 0 until 6) {
            girar(h0 + PELVIS[2 * i], hy + PELVIS[2 * i + 1], h0, hy, hr)
            px[i] = rx
            py[i] = ry
        }
    }

    private fun cargarLimite(q: FloatArray, desde: Int) {
        for (i in 0 until 6) {
            px[i] = q[desde + 2 * i]
            py[i] = q[desde + 2 * i + 1]
        }
    }

    private fun cargarMangaSuperior(i: Int): Int {
        val q = qb[i]
        px[0] = q[0]; py[0] = q[1]
        px[1] = q[2]; py[1] = q[3]
        px[2] = q[8]; py[2] = q[9]
        px[3] = q[10]; py[3] = q[11]
        return 4
    }

    private fun cargarAntebrazo(i: Int): Int {
        val q = qb[i]
        px[0] = q[2]; py[0] = q[3]
        px[1] = q[4]; py[1] = q[5]
        px[2] = q[6]; py[2] = q[7]
        px[3] = q[8]; py[3] = q[9]
        return 4
    }

    private fun cargarCodo(i: Int) {
        val q = qb[i]
        px[0] = q[0] + (q[2] - q[0]) * 0.66f; py[0] = q[1] + (q[3] - q[1]) * 0.66f
        px[1] = q[2]; py[1] = q[3]
        px[2] = q[8]; py[2] = q[9]
        px[3] = q[10] + (q[8] - q[10]) * 0.66f; py[3] = q[11] + (q[9] - q[11]) * 0.66f
    }

    private fun pt(i: Int, x: Float, y: Float) {
        px[i] = x
        py[i] = y
    }

    private fun atras(sw: Float) {
        var k = -sw
        pt(0, 0f, -112f); pt(1, 62f, -102f); pt(2, 112f, -50f); pt(3, 122f, 18f)
        pt(4, 118f + k * 0.3f, 60f); pt(5, 132f + k * 0.8f, 82f); pt(6, 104f + k * 0.6f, 86f)
        pt(7, 100f + k * 0.7f, 112f); pt(8, 72f + k * 0.4f, 94f); pt(9, 50f + k * 0.3f, 110f); pt(10, 0f, 90f)
        for (i in 0 until 11) px[i] = -px[i]
        sh(11, 0x85837a, CREMA, 6.5f)
        k = sw
        pt(0, 0f, -112f); pt(1, 62f, -102f); pt(2, 112f, -50f); pt(3, 122f, 18f)
        pt(4, 114f + k * 0.3f, 54f); pt(5, 126f + k * 0.8f, 90f); pt(6, 100f + k * 0.6f, 82f)
        pt(7, 92f + k * 0.7f, 110f); pt(8, 68f + k * 0.4f, 92f); pt(9, 44f + k * 0.3f, 108f); pt(10, 0f, 90f)
        sh(11, 0x14593c, VERDE, 6.5f)
    }

    private fun cabeza(e: Int, sw: Float) {
        var n = cargar(CABEZA)
        sh(n, PIEL, CREMA, 6f)
        val ancho = if (e == FELIZ || e == CALMA) 1.14f else 1.28f
        empujar()
        trasladar(0f, 31f)
        escalar(ancho, 1.27f)
        trasladar(0f, -30f)
        cara3(e)
        sacar()
        pt(0, 0f, -112f); pt(1, 62f, -100f); pt(2, 106f, -46f); pt(3, 106f, 22f)
        pt(4, 100f - sw * 0.2f, 62f); pt(5, 85f, 30f); pt(6, 82f, -6f); pt(7, 70f - sw * 0.1f, 4f)
        pt(8, 56f, -28f); pt(9, 37f - sw * 0.1f, -3f); pt(10, 20f, -34f); pt(11, -3f, 20f)
        for (i in 0 until 12) px[i] = -px[i]
        sh(12, 0xb3b1a5, CREMA, 6.5f)
        pt(0, 0f, -112f); pt(1, 62f, -100f); pt(2, 106f, -46f); pt(3, 106f, 22f)
        pt(4, 97f + sw * 0.2f, 70f); pt(5, 83f, 34f); pt(6, 80f, -2f); pt(7, 66f, -20f)
        pt(8, 58f + sw * 0.1f, 2f); pt(9, 40f, -34f); pt(10, 25f + sw * 0.1f, -4f); pt(11, 14f, -24f); pt(12, 3f, 20f)
        sh(13, 0x1b7650, VERDE, 6.5f)
        n = cargar(BANDA)
        raw(n, 0x0d0e0e, 22f, false)
        tr(n, NARANJA, 11f, false, 7f, 2)
        for (ii in 0 until 2) {
            val s = 2 * ii - 1
            for (i in 0 until 8) {
                px[i] = s * (113f + OREJA[2 * i])
                py[i] = 14f + OREJA[2 * i + 1]
            }
            sh(8, 0x6b4a1a, NARANJA, 7f)
        }
    }

    companion object {
        const val PROFUNDIDAD = 8
        const val MAXIMO = 24
        const val SIN_COLOR = -1
        const val CREMA = 0xf0eee1
        const val VERDE = 0x3effa0
        const val NARANJA = 0xffb03c
        const val PIEL = 0x6a5a50
        const val TINTA_DE_LA_ROPA = 0x1d2b26
        const val PANTALON = 0x23272a
        const val BOCA = 0xa33a44
        const val ZAPA_D = 0x174a33
        const val ZAPA_I = 0x4b4b46
        const val FELIZ = 0
        const val GUINO = 1
        const val RISA = 2
        const val PICARA = 3
        const val CALMA = 4
        const val ABURRIDA = 5
        const val SORPRENDIDA = 6
        const val PUNO = 0
        const val ABIERTA = 1
        const val CHAS = 2
        private const val RADIANES = 0.017453292f
        private const val GRADOS = 57.29578f
        private const val DOS_PI = 6.2831855f

        private val COS16 = FloatArray(17) { cos(it * DOS_PI / 16f) }
        private val SEN16 = FloatArray(17) { sin(it * DOS_PI / 16f) }
        private val COS20 = FloatArray(20) { cos(it * DOS_PI / 20f) }
        private val SEN20 = FloatArray(20) { sin(it * DOS_PI / 20f) }
        private val COS8 = FloatArray(9) { cos(it * DOS_PI / 8f) }
        private val SEN8 = FloatArray(9) { sin(it * DOS_PI / 8f) }
        private val COS12 = FloatArray(13) { cos(it * DOS_PI / 12f) }
        private val SEN12 = FloatArray(13) { sin(it * DOS_PI / 12f) }
        private val PELVIS = floatArrayOf(-47f, -6f, 47f, -6f, 44f, 18f, 5f, 34f, -5f, 34f, -44f, 18f)
        private val ZAPA = floatArrayOf(-22f, -30f, 14f, -32f, 26f, -8f, 56f, 2f, 60f, 20f, -28f, 20f)
        private val ZAPA_L1 = floatArrayOf(-27f, 7f, 58f, 8f)
        private val ZAPA_L2 = floatArrayOf(14f, -32f, -2f, 7f)
        private val MANO_ABIERTA = floatArrayOf(-6f, -12f, 8f, -16f, 14f, -34f, 24f, -31f, 25f, -16f, 42f, -24f, 48f, -14f, 33f, -2f, 50f, 4f, 47f, 14f, 30f, 12f, 34f, 27f, 24f, 30f, 8f, 14f, -6f, 12f)
        private val MANO_CHAS = floatArrayOf(-6f, -12f, 14f, -15f, 34f, -22f, 40f, -12f, 28f, -3f, 33f, 8f, 14f, 15f, -6f, 12f)
        private val MANO_PUNO = floatArrayOf(-6f, -12f, 12f, -17f, 28f, -8f, 29f, 8f, 12f, 16f, -6f, 12f)
        private val CABEZA = floatArrayOf(-90f, -20f, -92f, 44f, -70f, 82f, -28f, 103f, 28f, 103f, 70f, 82f, 92f, 44f, 90f, -20f, 50f, -80f, -50f, -80f)
        private val BANDA = floatArrayOf(-112f, -6f, -104f, -66f, -62f, -116f, 0f, -130f, 62f, -116f, 104f, -66f, 112f, -6f)
        private val OREJA = floatArrayOf(-14f, -36f, 14f, -36f, 25f, -14f, 25f, 16f, 14f, 38f, -14f, 38f, -25f, 16f, -25f, -14f)
    }
}
