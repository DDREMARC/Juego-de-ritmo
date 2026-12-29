package com.dremarc.juegoderitmo

import kotlin.math.abs
import kotlin.math.hypot

private const val PASO = 0.05f
private const val PASOS = 34
private const val HORIZONTE_DE_ACCIONES = 10

private class Accion(val paso: Int, val voltear: Boolean)

private fun choca(p: Partida, sim: Monigote, t: Float): Boolean {
    val tMs = p.tiempoMs + t * 1000.0
    for (i in 0 until p.pinchos.cantidad) {
        if (p.pinchos.resuelto(i)) continue
        if (abs(p.pinchos.llegada(i) - tMs) > Pinchos.MEDIO_ANCHO_MS + 25.0) continue
        if (p.pinchos.esPar(i)) {
            if (ParesDeCirculos.toca(p.pinchos.centro(i), p.pinchos.extension(i), sim.y, sim.invertido)) return true
            continue
        }
        val alturaSobreElPincho = if (p.pinchos.enElTecho(i)) Monigote.TECHO_Y - sim.y else sim.y - Monigote.SUELO_Y
        if (alturaSobreElPincho < Pinchos.ALTURA * 0.85f + 0.02f) return true
    }
    for (s in p.seguidores.lista) {
        if (s.fase != FaseDelSeguidor.AVISO && s.fase != FaseDelSeguidor.FIJO) continue
        val cruce = s.segundosParaCruzar(MundoLateral.X_JUGADOR, p.aspecto, p.nivelGraves, p.velocidadCancion.factor)
        if (!cruce.isInfinite() && abs(cruce - t) < 0.14f) {
            val dx = (MundoLateral.X_JUGADOR - s.x) * p.aspecto
            val yc = s.y + kotlin.math.tan(s.angulo) * dx
            if (abs(yc - sim.y) < Seguidor.RADIO + Partida.R_JUGADOR + 0.04f) return true
        }
    }
    return false
}

private fun simular(p: Partida, acciones: List<Accion>): Boolean {
    val sim = Monigote()
    sim.copiarDe(p.monigote)
    var ultimoVuelco = if (p.puedeVoltear) -10f else 10f
    for (k in 0..PASOS) {
        val t = k * PASO
        for (a in acciones) {
            if (a.paso != k) continue
            if (a.voltear) {
                if (t - ultimoVuelco >= 0.7f && !sim.cayendoAlOtroLado) {
                    sim.invertir()
                    ultimoVuelco = t
                }
            } else {
                sim.saltar()
            }
        }
        if (choca(p, sim, t)) return false
        sim.avanzar(PASO)
    }
    return true
}

fun botDelMonigote(p: Partida) {
    if (!p.modo.enMonigote || p.modo.transitando) return
    val candidatas = ArrayList<List<Accion>>()
    candidatas.add(emptyList())
    val pasosPosibles = 0..HORIZONTE_DE_ACCIONES * 2 step 2
    for (k in pasosPosibles) {
        for (v in listOf(false, true)) candidatas.add(listOf(Accion(k, v)))
    }
    for (k in pasosPosibles) for (v in listOf(false, true)) for (k2 in pasosPosibles) {
        if (k2 < k) continue
        for (v2 in listOf(false, true)) {
            if (k2 == k && v == v2) continue
            candidatas.add(listOf(Accion(k, v), Accion(k2, v2)))
        }
    }
    for (c in candidatas) {
        if (!simular(p, c)) continue
        val primera = c.firstOrNull { it.paso == 0 } ?: return
        if (primera.voltear) p.fijarGravedad(!p.monigote.invertido) else p.saltar()
        return
    }
}
