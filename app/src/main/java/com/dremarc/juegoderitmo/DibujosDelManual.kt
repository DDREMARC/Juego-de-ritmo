package com.dremarc.juegoderitmo

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

interface LapizDelManual {
    fun color(c: Int)
    fun linea(xa: Float, ya: Float, xb: Float, yb: Float, semilla: Int)
    fun elipse(cx: Float, cy: Float, rx: Float, ry: Float, semilla: Int, progreso: Float)
    fun disco(cx: Float, cy: Float, r: Float)
}

class DibujosDelManual {
    private var lapiz: LapizDelManual = SIN_LAPIZ
    private var bx = 0f
    private var by = 0f
    private var bw = 1f
    private var bh = 1f
    private var asp = 1f
    private var sem = 0
    private var px = 0f
    private var py = 0f

    fun dibujar(l: LapizDelManual, p: Pictograma, xa: Float, ya: Float, xb: Float, yb: Float) {
        lapiz = l
        bx = xa
        by = ya
        bw = xb - xa
        bh = yb - ya
        asp = if (bh > 0f) bw / bh else 1f
        sem = p.ordinal * 64 + 11
        if (bw <= 0f || bh <= 0f) return
        when (p) {
            Pictograma.TELEFONO_CON_MUSICA -> telefonoConMusica()
            Pictograma.FLECHAS_DE_JUGAR -> flechasDeJugar()
            Pictograma.EL_JUEGO_ESCUCHA -> elJuegoEscucha()
            Pictograma.ORBE_Y_DEDO -> orbeYDedo()
            Pictograma.ANILLO_CON_HUECO -> anilloConHueco()
            Pictograma.DARDO_Y_ABANICO -> dardoYAbanico()
            Pictograma.TRES_TECLAS -> tresTeclas()
            Pictograma.NOTA_QUE_LLEGA -> notaQueLlega()
            Pictograma.NOTA_LARGA -> notaLarga()
            Pictograma.TRES_DEDOS -> tresDedos()
            Pictograma.TECLA_QUE_SE_DIVIDE -> teclaQueSeDivide()
            Pictograma.DOS_DEDOS_ABIERTOS -> dosDedosAbiertos()
            Pictograma.NAVE_SUBE_Y_BAJA -> naveSubeYBaja()
            Pictograma.NAVE_CON_PUERTA -> naveConPuerta()
            Pictograma.NAVE_GOLPEADA -> naveGolpeada()
            Pictograma.OLA_SUBE_Y_BAJA -> olaSubeYBaja()
            Pictograma.OLA_CON_OBSTACULOS -> olaConObstaculos()
            Pictograma.OLA_AL_RITMO -> olaAlRitmo()
            Pictograma.MONIGOTE_SALTA -> monigoteSalta()
            Pictograma.MONIGOTE_CON_MOCHILA -> monigoteConMochila()
            Pictograma.PAR_DE_CIRCULOS -> parDeCirculos()
            Pictograma.MONIGOTE_VUELCA -> monigoteVuelca()
            Pictograma.MONIGOTE_PLANEA -> monigotePlanea()
            Pictograma.MONIGOTE_EMBISTE -> monigoteEmbiste()
            Pictograma.PUNTERIA -> punteria()
            Pictograma.VIDA_Y_RACHA -> vidaYRacha()
            Pictograma.COPA -> copa()
            Pictograma.BOTON_VOLVER -> botonVolver()
            Pictograma.BOTON_CAMBIAR -> botonCambiar()
            Pictograma.BOTON_FIJAR -> botonFijar()
            Pictograma.CANCION_APRENDIDA -> cancionAprendida()
            Pictograma.LISTA_CON_RECORD -> listaConRecord()
            Pictograma.RECAPTURAR_Y_BORRAR -> recapturarYBorrar()
        }
    }

    private fun x(u: Float) = bx + u * bw

    private fun y(v: Float) = by + v * bh

    private fun color(c: Int) = lapiz.color(c)

    private fun ln(ua: Float, va: Float, ub: Float, vb: Float) {
        lapiz.linea(x(ua), y(va), x(ub), y(vb), sem++)
    }

    private fun mv(u: Float, v: Float) {
        px = u
        py = v
    }

    private fun to(u: Float, v: Float) {
        ln(px, py, u, v)
        px = u
        py = v
    }

    private fun ci(u: Float, v: Float, r: Float) {
        lapiz.elipse(x(u), y(v), r * bh, r * bh, sem++, 1f)
    }

    private fun di(u: Float, v: Float, r: Float) {
        lapiz.disco(x(u), y(v), r * bh)
    }

    private fun el(u: Float, v: Float, ru: Float, rv: Float, progreso: Float) {
        lapiz.elipse(x(u), y(v), ru * bw, rv * bh, sem++, progreso)
    }

    private fun rect(ua: Float, va: Float, ub: Float, vb: Float) {
        ln(ua, va, ub, va)
        ln(ub, va, ub, vb)
        ln(ub, vb, ua, vb)
        ln(ua, vb, ua, va)
    }

    private fun fl(ua: Float, va: Float, ub: Float, vb: Float) {
        ln(ua, va, ub, vb)
        val xa = x(ua)
        val ya = y(va)
        val xb = x(ub)
        val yb = y(vb)
        val n = hypot(xb - xa, yb - ya)
        if (n < 0.001f) return
        val ux = (xb - xa) / n
        val uy = (yb - ya) / n
        val h = 0.1f * bh
        lapiz.linea(xb, yb, xb - h * (ux * 0.88f - uy * 0.47f), yb - h * (uy * 0.88f + ux * 0.47f), sem++)
        lapiz.linea(xb, yb, xb - h * (ux * 0.88f + uy * 0.47f), yb - h * (uy * 0.88f - ux * 0.47f), sem++)
    }

    private fun pu(u: Float, ang: Float, largo: Float) = u + largo * cos(ang) / asp

    private fun pv(v: Float, ang: Float, largo: Float) = v + largo * sin(ang)

    private fun grados(g: Float) = g * PI.toFloat() / 180f

    private fun dedo(u: Float, v: Float) {
        color(TINTA)
        ci(u, v, 0.06f)
        ln(u - 0.055f / asp, v - 0.03f, u + 0.05f / asp, v - 0.22f)
        ln(u + 0.055f / asp, v - 0.04f, u + 0.16f / asp, v - 0.23f)
    }

    private fun nota(u: Float, v: Float) {
        ci(u, v, 0.07f)
        ln(u + 0.07f / asp, v, u + 0.07f / asp, v + 0.28f)
    }

    private fun tecla(u: Float, ancho: Float, arriba: Float, abajo: Float) {
        rect(u - ancho / 2f, abajo, u + ancho / 2f, arriba)
    }

    private fun monigote(u: Float, v: Float, s: Float, brazos: Int) {
        ci(u, v + s * 0.285f, 0.055f)
        ln(u, v + s * 0.23f, u, v + s * 0.11f)
        when (brazos) {
            0 -> {
                ln(u, v + s * 0.2f, u - 0.09f / asp, v + s * 0.13f)
                ln(u, v + s * 0.2f, u + 0.09f / asp, v + s * 0.13f)
            }
            1 -> ln(u - 0.16f / asp, v + s * 0.2f, u + 0.16f / asp, v + s * 0.2f)
            else -> {
                ln(u, v + s * 0.2f, u - 0.08f / asp, v + s * 0.3f)
                ln(u, v + s * 0.2f, u + 0.08f / asp, v + s * 0.3f)
            }
        }
        ln(u, v + s * 0.11f, u - 0.07f / asp, v)
        ln(u, v + s * 0.11f, u + 0.07f / asp, v)
    }

    private fun nave(u: Float, v: Float) {
        mv(u + 0.17f / asp, v)
        to(u - 0.12f / asp, v + 0.1f)
        to(u - 0.06f / asp, v)
        to(u - 0.12f / asp, v - 0.1f)
        to(u + 0.17f / asp, v)
        di(u + 0.02f / asp, v, 0.025f)
    }

    private fun pincho(u: Float, suelo: Float) {
        mv(u - 0.07f / asp, suelo)
        to(u, suelo + 0.15f)
        to(u + 0.07f / asp, suelo)
    }

    private fun relojito(u: Float, v: Float) {
        ci(u, v, 0.09f)
        ln(u, v, u, v + 0.06f)
        ln(u, v, u + 0.045f / asp, v - 0.02f)
    }

    private fun telefonoConMusica() {
        color(TINTA)
        rect(0.14f, 0.12f, 0.38f, 0.88f)
        ln(0.21f, 0.8f, 0.31f, 0.8f)
        di(0.26f, 0.19f, 0.02f)
        color(GRIS)
        mv(0.45f, 0.4f)
        to(0.48f, 0.5f)
        to(0.45f, 0.6f)
        mv(0.53f, 0.34f)
        to(0.57f, 0.5f)
        to(0.53f, 0.66f)
        color(VERDE)
        nota(0.66f, 0.36f)
        nota(0.82f, 0.5f)
        ln(0.66f + 0.07f / asp, 0.64f, 0.82f + 0.07f / asp, 0.78f)
    }

    private fun flechasDeJugar() {
        color(VERDE)
        mv(0.16f, 0.5f)
        to(0.16f, 0.8f)
        to(0.44f, 0.65f)
        to(0.16f, 0.5f)
        mv(0.46f, 0.5f)
        to(0.46f, 0.8f)
        to(0.74f, 0.65f)
        to(0.46f, 0.5f)
        dedo(0.62f, 0.4f)
    }

    private fun elJuegoEscucha() {
        color(TINTA)
        rect(0.12f, 0.28f, 0.28f, 0.72f)
        di(0.2f, 0.34f, 0.015f)
        color(GRIS)
        fl(0.34f, 0.5f, 0.5f, 0.5f)
        ln(0.34f, 0.62f, 0.46f, 0.68f)
        ln(0.34f, 0.38f, 0.46f, 0.32f)
        color(TINTA)
        ci(0.72f, 0.5f, 0.2f)
        color(VERDE)
        ci(0.72f, 0.5f, 0.09f)
        di(0.72f, 0.5f, 0.03f)
    }

    private fun orbeYDedo() {
        color(TINTA)
        ci(0.5f, 0.55f, 0.15f)
        color(VERDE)
        ci(0.5f, 0.55f, 0.07f)
        color(GRIS)
        fl(0.3f, 0.55f, 0.16f, 0.55f)
        fl(0.7f, 0.55f, 0.84f, 0.55f)
        fl(0.5f, 0.76f, 0.5f, 0.88f)
        fl(0.5f, 0.34f, 0.5f, 0.22f)
        dedo(0.76f, 0.4f)
    }

    private fun anilloConHueco() {
        val cx = 0.36f
        val cy = 0.5f
        color(AMBAR)
        var a = 24f
        mv(pu(cx, grados(a), 0.32f), pv(cy, grados(a), 0.32f))
        while (a < 336f) {
            a += 24f
            to(pu(cx, grados(a), 0.32f), pv(cy, grados(a), 0.32f))
        }
        color(ROJO)
        ci(cx, cy, 0.06f)
        di(cx, cy, 0.025f)
        color(VERDE)
        di(pu(cx, 0f, 0.32f), cy, 0.055f)
        color(GRIS)
        fl(0.7f, 0.5f, 0.84f, 0.5f)
    }

    private fun dardoYAbanico() {
        color(ROJO)
        ci(0.2f, 0.5f, 0.07f)
        di(0.2f, 0.5f, 0.025f)
        color(AMBAR)
        var a = -45f
        while (a <= 45f) {
            if (a < -20f || a > 20f) ln(pu(0.2f, grados(a), 0.1f), pv(0.5f, grados(a), 0.1f), pu(0.2f, grados(a), 0.55f), pv(0.5f, grados(a), 0.55f))
            a += 15f
        }
        color(VERDE)
        di(0.84f, 0.5f, 0.055f)
        color(GRIS)
        mv(0.34f, 0.16f)
        to(0.5f, 0.2f)
        to(0.62f, 0.3f)
        fl(0.62f, 0.3f, 0.7f, 0.4f)
    }

    private fun tresTeclas() {
        color(TINTA)
        tecla(0.22f, 0.22f, 0.34f, 0.12f)
        tecla(0.78f, 0.22f, 0.34f, 0.12f)
        color(GRIS)
        tecla(0.5f, 0.22f, 0.34f, 0.12f)
        ln(0.22f, 0.4f, 0.22f, 0.88f)
        ln(0.5f, 0.4f, 0.5f, 0.88f)
        ln(0.78f, 0.4f, 0.78f, 0.88f)
        color(VERDE)
        ci(0.22f, 0.7f, 0.06f)
        ci(0.78f, 0.55f, 0.06f)
    }

    private fun notaQueLlega() {
        color(GRIS)
        ln(0.5f, 0.88f, 0.5f, 0.46f)
        color(TINTA)
        tecla(0.5f, 0.22f, 0.3f, 0.12f)
        color(VERDE)
        ln(0.2f, 0.36f, 0.8f, 0.36f)
        ci(0.5f, 0.7f, 0.06f)
        fl(0.5f, 0.86f, 0.5f, 0.78f)
        color(AMBAR)
        ci(0.5f, 0.46f, 0.045f)
        dedo(0.76f, 0.4f)
    }

    private fun notaLarga() {
        color(VERDE)
        ci(0.5f, 0.82f, 0.06f)
        ln(0.5f - 0.05f / asp, 0.8f, 0.5f - 0.05f / asp, 0.4f)
        ln(0.5f + 0.05f / asp, 0.8f, 0.5f + 0.05f / asp, 0.4f)
        color(TINTA)
        tecla(0.5f, 0.2f, 0.34f, 0.14f)
        color(VERDE)
        el(0.5f, 0.24f, 0.16f, 0.17f, 0.75f)
        dedo(0.78f, 0.4f)
    }

    private fun tresDedos() {
        color(TINTA)
        tecla(0.22f, 0.22f, 0.36f, 0.12f)
        tecla(0.5f, 0.22f, 0.36f, 0.12f)
        tecla(0.78f, 0.22f, 0.36f, 0.12f)
        color(VERDE)
        ci(0.22f, 0.24f, 0.055f)
        ci(0.5f, 0.24f, 0.055f)
        ci(0.78f, 0.24f, 0.055f)
        ln(0.4f, 0.5f, 0.4f, 0.62f)
        ln(0.5f, 0.5f, 0.5f, 0.72f)
        ln(0.6f, 0.5f, 0.6f, 0.82f)
        color(GRIS)
        ln(0.36f, 0.5f, 0.64f, 0.5f)
    }

    private fun teclaQueSeDivide() {
        color(TINTA)
        tecla(0.25f, 0.2f, 0.86f, 0.62f)
        tecla(0.75f, 0.2f, 0.86f, 0.62f)
        color(GRIS)
        tecla(0.5f, 0.2f, 0.86f, 0.62f)
        fl(0.5f, 0.56f, 0.5f, 0.44f)
        color(TINTA)
        tecla(0.2f, 0.17f, 0.38f, 0.12f)
        tecla(0.8f, 0.17f, 0.38f, 0.12f)
        color(VERDE)
        tecla(0.4f, 0.17f, 0.38f, 0.12f)
        tecla(0.6f, 0.17f, 0.38f, 0.12f)
    }

    private fun dosDedosAbiertos() {
        color(TINTA)
        tecla(0.5f, 0.4f, 0.4f, 0.12f)
        color(VERDE)
        ci(0.44f, 0.56f, 0.055f)
        ci(0.56f, 0.56f, 0.055f)
        fl(0.37f, 0.56f, 0.18f, 0.56f)
        fl(0.63f, 0.56f, 0.82f, 0.56f)
        color(GRIS)
        ln(0.44f, 0.64f, 0.44f, 0.8f)
        ln(0.56f, 0.64f, 0.56f, 0.8f)
    }

    private fun naveSubeYBaja() {
        color(TINTA)
        nave(0.55f, 0.5f)
        color(VERDE)
        fl(0.55f, 0.64f, 0.55f, 0.86f)
        color(GRIS)
        fl(0.55f, 0.36f, 0.55f, 0.14f)
        color(VERDE)
        ci(0.2f, 0.5f, 0.06f)
        el(0.2f, 0.5f, 0.1f, 0.12f, 0.75f)
    }

    private fun naveConPuerta() {
        color(TINTA)
        nave(0.2f, 0.5f)
        color(AMBAR)
        for (k in 0 until 3) {
            ci(0.7f, 0.84f - 0.11f * k, 0.045f)
            ci(0.7f, 0.16f + 0.11f * k, 0.045f)
        }
        color(VERDE)
        fl(0.36f, 0.5f, 0.86f, 0.5f)
    }

    private fun naveGolpeada() {
        color(TINTA)
        nave(0.3f, 0.45f)
        color(AMBAR)
        ci(0.74f, 0.45f, 0.06f)
        ln(0.8f, 0.4f, 0.88f, 0.4f)
        ln(0.8f, 0.5f, 0.88f, 0.5f)
        color(ROJO)
        ln(0.5f, 0.45f, 0.58f, 0.45f)
        ln(0.54f, 0.58f, 0.58f, 0.52f)
        ln(0.54f, 0.32f, 0.58f, 0.38f)
        color(GRIS)
        rect(0.2f, 0.76f, 0.8f, 0.88f)
        color(VERDE)
        ln(0.25f, 0.78f, 0.25f, 0.86f)
        ln(0.32f, 0.78f, 0.32f, 0.86f)
        ln(0.39f, 0.78f, 0.39f, 0.86f)
    }

    private fun olaSubeYBaja() {
        color(VERDE)
        mv(0.34f, 0.28f)
        to(0.46f, 0.28f)
        to(0.58f, 0.7f)
        to(0.7f, 0.7f)
        to(0.84f, 0.28f)
        dedo(0.16f, 0.46f)
    }

    private fun olaConObstaculos() {
        color(ROJO)
        ci(0.45f, 0.78f, 0.1f)
        ci(0.72f, 0.22f, 0.1f)
        color(VERDE)
        mv(0.12f, 0.5f)
        to(0.28f, 0.58f)
        to(0.44f, 0.5f)
        to(0.6f, 0.42f)
        to(0.76f, 0.5f)
        to(0.88f, 0.55f)
    }

    private fun olaAlRitmo() {
        color(VERDE)
        mv(0.12f, 0.3f)
        to(0.3f, 0.3f)
        to(0.45f, 0.68f)
        to(0.6f, 0.3f)
        to(0.88f, 0.3f)
        color(AMBAR)
        di(0.45f, 0.68f, 0.035f)
        ci(0.45f, 0.68f, 0.1f)
        el(0.45f, 0.68f, 0.14f, 0.18f, 0.7f)
        dedo(0.74f, 0.45f)
    }

    private fun monigoteSalta() {
        color(GRIS)
        ln(0.1f, 0.14f, 0.9f, 0.14f)
        color(AMBAR)
        pincho(0.5f, 0.14f)
        color(TINTA)
        monigote(0.5f, 0.48f, 1f, 0)
        color(GRIS)
        mv(0.14f, 0.2f)
        to(0.22f, 0.46f)
        to(0.32f, 0.6f)
        color(VERDE)
        el(0.8f, 0.56f, 0.07f, 0.1f, 1f)
        dedo(0.8f, 0.56f)
    }

    private fun monigoteConMochila() {
        color(GRIS)
        ln(0.1f, 0.12f, 0.9f, 0.12f)
        color(AMBAR)
        pincho(0.74f, 0.12f)
        color(TINTA)
        monigote(0.42f, 0.4f, 1f, 0)
        rect(0.42f - 0.12f / asp, 0.56f, 0.42f - 0.04f / asp, 0.7f)
        color(AMBAR)
        ln(0.42f - 0.1f / asp, 0.53f, 0.42f - 0.1f / asp, 0.4f)
        ln(0.42f - 0.06f / asp, 0.53f, 0.42f - 0.06f / asp, 0.42f)
        color(VERDE)
        ci(0.62f, 0.44f, 0.04f)
        ci(0.68f, 0.3f, 0.04f)
        dedo(0.2f, 0.48f)
    }

    private fun parDeCirculos() {
        color(GRIS)
        ln(0.1f, 0.12f, 0.9f, 0.12f)
        color(ROJO)
        ci(0.62f, 0.72f, 0.1f)
        ci(0.62f, 0.34f, 0.1f)
        color(AMBAR)
        ln(0.62f, 0.44f, 0.62f, 0.5f)
        ln(0.62f, 0.54f, 0.62f, 0.6f)
        color(TINTA)
        monigote(0.2f, 0.12f, 0.9f, 0)
        color(VERDE)
        fl(0.32f, 0.2f, 0.86f, 0.2f)
        fl(0.32f, 0.86f, 0.86f, 0.86f)
    }

    private fun monigoteVuelca() {
        color(GRIS)
        ln(0.1f, 0.12f, 0.9f, 0.12f)
        ln(0.1f, 0.88f, 0.9f, 0.88f)
        color(TINTA)
        monigote(0.28f, 0.12f, 1f, 0)
        monigote(0.72f, 0.88f, -1f, 0)
        color(VERDE)
        ln(0.5f, 0.3f, 0.5f, 0.7f)
        fl(0.5f, 0.4f, 0.5f, 0.28f)
        fl(0.5f, 0.6f, 0.5f, 0.72f)
    }

    private fun monigotePlanea() {
        color(GRIS)
        mv(0.16f, 0.82f)
        to(0.4f, 0.74f)
        to(0.62f, 0.62f)
        color(TINTA)
        monigote(0.66f, 0.38f, 1f, 1)
        color(VERDE)
        fl(0.14f, 0.22f, 0.5f, 0.22f)
        dedo(0.14f, 0.5f)
    }

    private fun monigoteEmbiste() {
        color(GRIS)
        ln(0.1f, 0.14f, 0.9f, 0.14f)
        ln(0.1f, 0.2f, 0.2f, 0.2f)
        ln(0.1f, 0.3f, 0.22f, 0.3f)
        ln(0.1f, 0.4f, 0.2f, 0.4f)
        color(TINTA)
        monigote(0.36f, 0.14f, 1f, 2)
        color(ROJO)
        ci(0.72f, 0.32f, 0.1f)
        ln(0.86f, 0.32f, 0.9f, 0.32f)
        color(VERDE)
        fl(0.3f, 0.82f, 0.82f, 0.82f)
        di(0.3f, 0.82f, 0.04f)
    }

    private fun punteria() {
        color(VERDE)
        ln(0.12f, 0.3f, 0.88f, 0.3f)
        di(0.2f, 0.3f, 0.055f)
        color(AMBAR)
        ci(0.5f, 0.46f, 0.055f)
        color(ROJO)
        ci(0.8f, 0.76f, 0.055f)
        color(GRIS)
        ln(0.2f, 0.4f, 0.2f, 0.7f)
        ln(0.5f, 0.56f, 0.5f, 0.7f)
        ln(0.8f, 0.4f, 0.8f, 0.6f)
    }

    private fun vidaYRacha() {
        color(GRIS)
        rect(0.12f, 0.64f, 0.88f, 0.84f)
        color(VERDE)
        var u = 0.16f
        while (u < 0.6f) {
            ln(u, 0.67f, u + 0.05f, 0.81f)
            u += 0.06f
        }
        color(GRIS)
        ln(0.2f, 0.3f, 0.8f, 0.3f)
        color(VERDE)
        for (k in 0 until 5) ci(0.2f + 0.15f * k, 0.3f, 0.04f + 0.01f * k)
    }

    private fun copa() {
        color(AMBAR)
        mv(0.32f, 0.84f)
        to(0.32f, 0.62f)
        to(0.4f, 0.48f)
        to(0.6f, 0.48f)
        to(0.68f, 0.62f)
        to(0.68f, 0.84f)
        to(0.32f, 0.84f)
        mv(0.32f, 0.76f)
        to(0.2f, 0.76f)
        to(0.2f, 0.64f)
        to(0.33f, 0.58f)
        mv(0.68f, 0.76f)
        to(0.8f, 0.76f)
        to(0.8f, 0.64f)
        to(0.67f, 0.58f)
        ln(0.5f, 0.48f, 0.5f, 0.3f)
        rect(0.38f, 0.14f, 0.62f, 0.3f)
        color(VERDE)
        ln(0.46f, 0.72f, 0.54f, 0.72f)
        ln(0.5f, 0.68f, 0.5f, 0.76f)
    }

    private fun botonVolver() {
        color(TINTA)
        relojito(0.2f, 0.78f)
        color(GRIS)
        el(0.5f, 0.5f, 0.3f, 0.12f, 1f)
        color(VERDE)
        el(0.5f, 0.5f, 0.35f, 0.16f, 0.6f)
        dedo(0.7f, 0.36f)
    }

    private fun botonCambiar() {
        color(GRIS)
        el(0.5f, 0.4f, 0.3f, 0.12f, 1f)
        color(VERDE)
        el(0.5f, 0.4f, 0.35f, 0.16f, 0.6f)
        fl(0.3f, 0.86f, 0.7f, 0.86f)
        fl(0.7f, 0.74f, 0.3f, 0.74f)
        dedo(0.72f, 0.3f)
    }

    private fun botonFijar() {
        color(VERDE)
        rect(0.36f, 0.16f, 0.64f, 0.46f)
        mv(0.42f, 0.46f)
        to(0.42f, 0.6f)
        to(0.5f, 0.7f)
        to(0.58f, 0.6f)
        to(0.58f, 0.46f)
        di(0.5f, 0.31f, 0.03f)
        color(TINTA)
        dedo(0.8f, 0.5f)
    }

    private fun cancionAprendida() {
        color(TINTA)
        nota(0.22f, 0.4f)
        color(GRIS)
        rect(0.4f, 0.4f, 0.88f, 0.62f)
        color(VERDE)
        var u = 0.43f
        while (u < 0.7f) {
            ln(u, 0.43f, u + 0.05f, 0.59f)
            u += 0.06f
        }
        ln(0.5f, 0.78f, 0.78f, 0.78f)
    }

    private fun listaConRecord() {
        for (k in 0 until 3) {
            val abajo = 0.14f + 0.26f * k
            color(GRIS)
            rect(0.12f, abajo, 0.88f, abajo + 0.2f)
            color(VERDE)
            ln(0.16f, abajo + 0.04f, 0.16f + 0.12f * (3 - k), abajo + 0.04f)
            ln(0.16f, abajo + 0.16f, 0.16f + 0.12f * (3 - k), abajo + 0.16f)
            color(AMBAR)
            ci(0.8f, abajo + 0.1f, 0.04f)
        }
    }

    private fun recapturarYBorrar() {
        color(VERDE)
        rect(0.12f, 0.3f, 0.46f, 0.7f)
        var a = 40f
        mv(pu(0.29f, grados(a), 0.14f), pv(0.5f, grados(a), 0.14f))
        while (a < 330f) {
            a += 40f
            to(pu(0.29f, grados(a), 0.14f), pv(0.5f, grados(a), 0.14f))
        }
        fl(pu(0.29f, grados(300f), 0.14f), pv(0.5f, grados(300f), 0.14f), pu(0.29f, grados(350f), 0.14f), pv(0.5f, grados(350f), 0.14f))
        color(ROJO)
        rect(0.54f, 0.3f, 0.88f, 0.7f)
        ln(0.62f, 0.38f, 0.8f, 0.62f)
        ln(0.62f, 0.62f, 0.8f, 0.38f)
    }

    companion object {
        const val TINTA = 0
        const val GRIS = 1
        const val VERDE = 2
        const val AMBAR = 3
        const val ROJO = 4
        const val COLORES = 5

        private val SIN_LAPIZ = object : LapizDelManual {
            override fun color(c: Int) {}
            override fun linea(xa: Float, ya: Float, xb: Float, yb: Float, semilla: Int) {}
            override fun elipse(cx: Float, cy: Float, rx: Float, ry: Float, semilla: Int, progreso: Float) {}
            override fun disco(cx: Float, cy: Float, r: Float) {}
        }
    }
}
