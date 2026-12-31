package com.dremarc.juegoderitmo

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sin

class Trazo(val grosor: Float, val xs: FloatArray, val ys: FloatArray, val cerrado: Boolean = false, val relleno: Float = 0f) {
    val triangulos: IntArray = if (cerrado && relleno > 0f) Triangulacion.orejas(xs, ys) else IntArray(0)
}

class Dibujo(val nombre: String, val ancho: Float, val alto: Float, val trazos: Array<Trazo>) {
    val radioMaximo: Float = run {
        var m = 0f
        for (t in trazos) {
            for (i in t.xs.indices) {
                val nx = (t.xs[i] - ancho / 2f) / ancho
                val ny = (t.ys[i] - alto / 2f) / alto
                m = max(m, hypot(nx, ny))
            }
        }
        m
    }
}

object Dibujos {
    val todos: Map<String, Dibujo> by lazy {
        val mapa = LinkedHashMap(leer(TEXTO))
        mapa["orb_spiral"] = portal()
        mapa
    }

    fun portal(): Dibujo {
        val ancho = 133f
        val alto = 137f
        val cx = ancho / 2f
        val cy = alto / 2f
        val pasosDelCirculo = 48
        val cxs = FloatArray(pasosDelCirculo) { cx + (ancho / 2f - 3f) * cos(it * 2f * PI.toFloat() / pasosDelCirculo) }
        val cys = FloatArray(pasosDelCirculo) { cy + (alto / 2f - 3f) * sin(it * 2f * PI.toFloat() / pasosDelCirculo) }
        val vueltas = 2.5f
        val pasosDeLaEspiral = 70
        val sxs = FloatArray(pasosDeLaEspiral + 1)
        val sys = FloatArray(pasosDeLaEspiral + 1)
        for (i in 0..pasosDeLaEspiral) {
            val u = i.toFloat() / pasosDeLaEspiral
            val ang = u * vueltas * 2f * PI.toFloat()
            val f = 0.07f + 0.8f * u
            sxs[i] = cx + (ancho / 2f - 3f) * f * cos(ang)
            sys[i] = cy + (alto / 2f - 3f) * f * sin(ang)
        }
        return Dibujo("orb_spiral", ancho, alto, arrayOf(Trazo(5f, cxs, cys, true, 0f), Trazo(4f, sxs, sys)))
    }

    fun de(nombre: String): Dibujo = todos.getValue(nombre)

    fun leer(texto: String): Map<String, Dibujo> {
        val salida = LinkedHashMap<String, Dibujo>()
        var nombre = ""
        var ancho = 0f
        var alto = 0f
        var trazos = ArrayList<Trazo>()
        fun cerrar() {
            if (nombre.isNotEmpty()) salida[nombre] = Dibujo(nombre, ancho, alto, trazos.toTypedArray())
        }
        for (cruda in texto.lines()) {
            val linea = cruda.trim()
            if (linea.isEmpty()) continue
            val partes = linea.split(' ', limit = 2)
            if (partes.size == 2 && partes[1].contains('x') && !partes[1].contains('M')) {
                cerrar()
                nombre = partes[0]
                val medidas = partes[1].split('x')
                ancho = medidas[0].toFloat()
                alto = medidas[1].toFloat()
                trazos = ArrayList()
            } else {
                val grosor = partes[0].toFloat()
                var resto = partes[1]
                var cerrado = false
                var relleno = 0f
                if (resto.startsWith("C")) {
                    val fin = resto.indexOf(' ')
                    cerrado = true
                    relleno = resto.substring(1, fin).toFloat()
                    resto = resto.substring(fin + 1)
                }
                val puntos = resto.removePrefix("M").trim().split(' ').filter { it.isNotEmpty() }
                val xs = FloatArray(puntos.size)
                val ys = FloatArray(puntos.size)
                for ((i, p) in puntos.withIndex()) {
                    val c = p.split(',')
                    xs[i] = c[0].toFloat()
                    ys[i] = c[1].toFloat()
                }
                if (cerrado) {
                    trazos.add(Trazo(grosor, xs, ys, true, relleno))
                } else if (nombre.startsWith("obstacle_")) {
                    val simple = simplificar(grosor, xs, ys, 0.018f * max(ancho, alto))
                    trazos.add(suavizar(simple))
                } else {
                    trazos.add(simplificar(grosor, xs, ys, 0.018f * max(ancho, alto)))
                }
            }
        }
        cerrar()
        return salida
    }

    fun suavizar(t: Trazo): Trazo {
        val n = t.xs.size
        if (n < 3) return t
        val xs = FloatArray(2 * (n - 1) + 2)
        val ys = FloatArray(2 * (n - 1) + 2)
        var k = 0
        xs[k] = t.xs[0]
        ys[k++] = t.ys[0]
        for (i in 0 until n - 1) {
            xs[k] = 0.75f * t.xs[i] + 0.25f * t.xs[i + 1]
            ys[k++] = 0.75f * t.ys[i] + 0.25f * t.ys[i + 1]
            xs[k] = 0.25f * t.xs[i] + 0.75f * t.xs[i + 1]
            ys[k++] = 0.25f * t.ys[i] + 0.75f * t.ys[i + 1]
        }
        xs[k] = t.xs[n - 1]
        ys[k] = t.ys[n - 1]
        return Trazo(t.grosor, xs, ys)
    }

    fun simplificar(grosor: Float, xs: FloatArray, ys: FloatArray, tolerancia: Float): Trazo {
        val n = xs.size
        if (n <= 2) return Trazo(grosor, xs, ys)
        val conservar = BooleanArray(n)
        conservar[0] = true
        conservar[n - 1] = true
        val pila = ArrayList<IntArray>()
        pila.add(intArrayOf(0, n - 1))
        while (pila.isNotEmpty()) {
            val tramo = pila.removeAt(pila.size - 1)
            val a = tramo[0]
            val b = tramo[1]
            var peor = -1
            var distanciaPeor = tolerancia
            for (i in a + 1 until b) {
                val d = distanciaALaRecta(xs[i], ys[i], xs[a], ys[a], xs[b], ys[b])
                if (d > distanciaPeor) {
                    distanciaPeor = d
                    peor = i
                }
            }
            if (peor >= 0) {
                conservar[peor] = true
                pila.add(intArrayOf(a, peor))
                pila.add(intArrayOf(peor, b))
            }
        }
        var cuantos = 0
        for (c in conservar) if (c) cuantos++
        val sx = FloatArray(cuantos)
        val sy = FloatArray(cuantos)
        var k = 0
        for (i in 0 until n) if (conservar[i]) {
            sx[k] = xs[i]
            sy[k] = ys[i]
            k++
        }
        return Trazo(grosor, sx, sy)
    }

    private fun distanciaALaRecta(px: Float, py: Float, ax: Float, ay: Float, bx: Float, by: Float): Float {
        val largo = hypot(bx - ax, by - ay)
        if (largo < 1e-6f) return hypot(px - ax, py - ay)
        return abs((bx - ax) * (ay - py) - (ax - px) * (by - ay)) / largo
    }

    private const val TEXTO = """
wave 99x93
 1.6 C0.24 M37,12 99,47 38,87 38,70 71,47 37,26
 1.2 C0.12 M1,1 71,47 2,93 15,46

ship 77x37
 1.6 C0.3 M20,0 39,13.5 24,11.5
 1.6 C0.3 M36,0 53,15.5 40,13.5
 1.6 C0.3 M50,0 67,17 54.5,15.5
 1.4 C0.3 M22,28 15,37 36,29.5
 2.0 C0.14 M0,10 8,9.5 77,18.5 58,31 20,27.5
 1.2 M51,16 53,24 58,31
 1.2 M9,15 36,18.5

stickman 41x55
 1.6 M33.3,2.4 24.1,1.7 20.5,2.5 17,4.4 15,7.4 14.4,13.1 15.3,15.2 19.3,17.5 27.5,19.9 34.9,19.6 38.6,18.3 40,16.8 41.2,12.5 40.1,6.7 36.1,2.3 30.2,0.3 24.9,0.2 19,2.2
 1.6 M25,21.4 24.2,36.5
 1.6 M22.1,39.1 15.7,52.8
 1.6 M22.6,38.2 27.2,44.4 32.4,54.7
 1.6 M20.1,17.7 15.5,23.3 3.9,33.6 2,34.1
 1.6 M0,31.7 14.2,49.6
 1.6 M14.1,47.6 26.7,41.6 28.1,39.8
 1.6 M28.1,40.2 27.7,18.1
 1.6 M22,27.3 17,34.8
 1.6 M25.7,28.9 36.6,40.6 41,47.8
homing_fish 105x59
 2.4 C0.2 M76,19 104,7 97,33 104,59 76,43
 2.8 C0.12 M0,28 34,11 54,5 75,1 78,29 75,57 53,49 33,40
 1.8 M0,28 78,29
 1.8 M31,12.5 34,27 32,39.5
 1.8 M46,7.5 49,27 46,45.5
 1.8 M60,4 63,28 60,51.5

homing_dart 114x70
 2.0 C0.24 M63,6 113,0 80,18
 2.0 C0.24 M71,69 113,64 84,52
 2.2 C0.12 M0,34 74,22 63,6 99,34 71,69 68,51
 1.4 M0,34 99,34

homing_triangle 176x79
 3.0 C0.22 M136,28 173,1 152,35 176,61 140,42
 3.2 C0.12 M0,61 121,4 158,61
 3.0 C0.12 M44,16 138,17 58,79

obstacle_1 85x77
 4.6 M6,75 21,55 29,37 38,10 49,32 56,52 36,60 33,59 6,35 38,26 66,14 52,30 17,65 14,60 12,38 13,14 15,2 26,5 56,20 85,40 57,63 44,77 0,47 22,30 45,0 58,7 69,18 34,51
obstacle_2 91x91
 4 M8,91 6,75 8,63 13,63 19,66 35,78 41,78 42,75 41,61 31,43 33,39 38,37 46,40 52,46 61,58 66,60 69,57 69,48 62,34 55,24 81,36 89,33 91,23 89,15 84,4 81,1 76,1 60,32 54,39 19,74 4,85 4,46 0,17 2,16 16,22 57,46 88,69 85,59 71,35 46,10 38,53 35,83
obstacle_3 96x119
 4.7 M26,63 28,64 33,63 55,44 58,45 78,80 53,97 60,107 72,117 82,105 95,95 96,85 94,67 90,57 39,83 13,54 8,46 7,41 14,33 34,18 45,5 47,5 50,8 86,55 72,58 29,78
 4.7 M9,1 33,28 89,107
 4.7 M91,0 72,44 40,103 36,119
 4.7 M0,1 14,33 29,78 36,103 36,115
 4.7 M61,1 52,34 24,107
obstacle_4 67x71
 4.6 M13,64 21,53 24,45 28,22 25,8 19,2 14,0 14,2 26,30 33,38 45,40 58,36 65,31 65,23 59,10 54,6 44,6 43,18 43,30 46,39 50,45 56,48 59,48 63,44 63,41 61,39 50,38 44,40 33,45 28,54 28,71 18,66 10,56 7,50 8,42 17,34 24,33 32,36 53,55 60,56 64,51 67,33 67,25 63,12 54,5 47,6 41,16 26,46 15,55 10,56 5,53 2,48 0,39 1,20 5,13 8,12 13,14 24,26 45,56 53,63
obstacle_5 115x104
 4.3 M67,38 61,63 50,81 35,91 30,91 26,88 27,76 30,71 34,71 53,79 58,77 60,74 60,55 58,48 47,46 30,51 26,48 29,40 37,32 41,31 45,32 60,52 63,55 75,56 83,53 88,49 90,37 88,28 83,21 76,16 70,16 65,17 63,21 64,26 71,37 86,51 95,75 95,87 93,94 88,99 82,103 71,104 64,99 58,89 50,69 44,60 37,55 22,50 7,50 1,57 0,66 1,77 7,91 15,99 26,103 34,101 41,92 52,61 58,52 64,48 76,46 86,46 94,48 111,60 115,61 115,51 112,36 107,28 93,13 80,4 71,1 55,1 37,5 36,8 66,85
obstacle_6 121x126
 4.9 M23,105 31,90 41,48 43,48 52,58 64,79 66,80 65,71 78,85 83,88 85,71 82,31 99,55 108,64 118,70 120,69 121,66 120,53 117,40 114,33 106,28 97,26 84,28 72,32 64,37 63,43 67,49 73,52 79,52 85,47 88,36 87,20 84,8 81,2 78,0 76,0 77,12 84,28 91,38 77,29 63,23 46,20 46,24 55,44 84,103 84,105 74,101 83,111 94,116 76,118 25,126 67,123 114,113 111,110 95,101 74,94 24,90 29,86 48,80 115,63 99,52 82,47 26,42 14,39 29,82 40,104 15,61 0,38 45,72 79,89 97,94 100,70 101,9 63,73 27,119
box 95x148
 5 M19,47 26,135
 5 M7,43 38,55 50,61 59,67
 5 M92,23 58,61
 5 M0,52 8,46 40,10 40,5
 5 M29,0 63,17 95,39
 5 M88,27 91,115
 5 M10,131 39,148
 5 M89,101 52,137 43,148
 5 M49,63 49,138
"""
}
