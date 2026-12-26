package com.dremarc.juegoderitmo

import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max

class Trazo(val grosor: Float, val xs: FloatArray, val ys: FloatArray)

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
    val todos: Map<String, Dibujo> by lazy { leer(TEXTO) }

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
                val puntos = partes[1].removePrefix("M").trim().split(' ').filter { it.isNotEmpty() }
                val xs = FloatArray(puntos.size)
                val ys = FloatArray(puntos.size)
                for ((i, p) in puntos.withIndex()) {
                    val c = p.split(',')
                    xs[i] = c[0].toFloat()
                    ys[i] = c[1].toFloat()
                }
                trazos.add(simplificar(grosor, xs, ys, 0.018f * max(ancho, alto)))
            }
        }
        cerrar()
        return salida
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
 1.2 M1,2 0,21 1,34 4,37 14,44 3,68
 1.2 M2,66 2,92
 2.1 M67,46 58,38 39,24 3,0
 2.1 M67,51 50,59 33,71 17,84 5,93
 1.2 M37,14 37,27
 1.6 M39,65 40,78
 1.6 M37,13 61,22 80,35 96,44
 1.6 M99,49 82,58 61,74 40,86
 1.8 M93,42 97,46
ship 77x37
 2.4 M7.4,9.8 53.6,15.7 77.1,17.7
 2.4 M51.3,30.7 68.4,24.4 71.3,24.7
 2.4 M74.6,21.8
 1.9 M38.3,13.3 27.5,5.2 19.3,0.5 23.1,10.4 23.3,13.4
 1.9 M51.4,15 36.2,0.1 39.6,10.5
 1.9 M66.6,17.1 49.5,0 53.8,15.4
 1.4 M19.3,27.7 0.6,13.9
 1.4 M3.1,10.4 16.6,12.2
 1.4 M7.4,9.3 3.8,11 0,11.2
 1 M56.2,30.8 39.6,29.5 22,26.3 17,26.7 15.9,25.7
 1 M18.1,25.6 19,27.3 20.1,27.5 28.1,27.5 57.2,30.7
 1.2 M23.2,29.1 15,36.8
 1.2 M15.3,36.3 32.7,29.6
 1.2 M49.9,17.7 52.6,24.9 58.3,32
 1.2 M59.4,21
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
 2.9 M0,27 34,11 51,6 67,4 74,0
 2.9 M5,31 34,39 71,59
 2.9 M75,2 76,45 75,55 74,56
 2.9 M71,20 82,18 105,9
 2.9 M71,43 87,47 105,59
 2.9 M103,8 103,57
 2.9 M30,10 33,30 32,41
 2.9 M45,12 46,27 43,49
 2.9 M55,38 52,55
 2.9 M52,9 55,27
 1.8 M74,29 37,28 12,24
homing_dart 114x70
 2.2 M25,40 68,52
 2.2 M69,51 72,67
 2.2 M78,28 78,13
 2.2 M72,12 99,34
 2.2 M95,39 73,67
 1.3 M68,25 69,7
 1.3 M65,7 82,20 97,37
 1.3 M98,33 75,65
 1.3 M64,7 67,23
 1.3 M64,51 66,68
 1.3 M63,55 68,70 89,43
 1.3 M63,5 81,1 103,0
 1.3 M62,6 110,0
 1.3 M66,70 79,67 114,64
 1.3 M82,54 111,61
 1.3 M79,17 85,15 106,3
 1.6 M1,35 13,31 75,22
 1.6 M13,40 53,49 67,51
 1.6 M61,49 26,39
 1.6 M0,34 28,30 61,22 77,21
 2.2 M71,25 82,24
 2.2 M1,33 15,37
 1.6 M5,38 17,34
homing_triangle 176x79
 3.4 M7,57 35,46 93,16 121,4
 3.4 M0,61 31,57 92,58
 3.4 M87,62 76,65
 3.4 M60,29 50,21
 3.4 M42,15 137,17
 3.4 M49,59 55,78 57,79 60,79 111,45 135,23
 3.4 M116,6 131,23 148,51 158,61 78,60
 3.4 M45,39 44,23
 3.4 M129,30 141,27 155,21 163,12 170,0
 3.4 M138,37 150,36 159,37 164,40 170,48 176,60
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
orb_spiral 133x137
 5 M34,18 12,39 5,53 2,69 3,84 7,96 21,110 31,117 45,122 60,123 80,118 95,109 102,102 107,90 110,78 109,59 102,42 92,34 80,29 64,32 51,41 43,52 40,58 41,71 47,81 50,84 60,85 65,84 86,72 93,65 96,58 97,43 96,30 91,19 86,14 74,7 44,0 37,0 16,6 4,13 1,17 0,29 2,48 12,80 19,96 31,112 46,126 54,132 65,136 82,137 95,134 114,122 125,109 131,91 133,74 133,49 127,32 122,23 109,10 90,3 75,3 66,6 45,21 35,35 19,64 15,86 15,97 24,111 43,127 53,132 68,134 79,131 88,122 96,107 99,84 96,75 90,68 80,63 70,63 63,70 61,78 62,88 64,90 68,91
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
