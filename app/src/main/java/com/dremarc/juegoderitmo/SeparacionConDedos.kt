package com.dremarc.juegoderitmo

import kotlin.math.abs
import kotlin.math.max

class SeparacionConDedos {
    enum class Fase { LIBRE, UNO, EVALUANDO, COMPLETA }

    var fase = Fase.LIBRE
        private set
    var progreso = 0f
        private set
    var completadaAhora = false
        private set
    var canceladaAhora = false
        private set

    private var dedoA = -1
    private var dedoB = -1
    private var xA = 0f
    private var yA = 0f
    private var xB = 0f
    private var yB = 0f
    private var tA = 0.0
    private var inicioEvaluacion = 0.0
    private var anchoInicial = 0f
    private var ultimoUsoMs = Double.NEGATIVE_INFINITY
    private var ancho = 1f

    val ocupada: Boolean get() = fase == Fase.UNO || fase == Fase.EVALUANDO

    val evaluando: Boolean get() = fase == Fase.EVALUANDO

    fun reiniciar() {
        fase = Fase.LIBRE
        progreso = 0f
        completadaAhora = false
        canceladaAhora = false
        dedoA = -1
        dedoB = -1
        ultimoUsoMs = Double.NEGATIVE_INFINITY
    }

    fun consumirCompletada(): Boolean {
        val c = completadaAhora
        completadaAhora = false
        return c
    }

    fun consumirCancelada(): Boolean {
        val c = canceladaAhora
        canceladaAhora = false
        return c
    }

    fun alTocar(dedo: Int, x: Float, y: Float, ms: Double, ancho: Float, alto: Float, permitida: Boolean, juzgada: Boolean) {
        this.ancho = ancho
        if (!permitida) {
            abandonar()
            return
        }
        if (fase == Fase.COMPLETA) return
        val sobreLosMedios = enLosMedios(x, y, ancho, alto)
        if (fase == Fase.LIBRE) {
            if (!sobreLosMedios || juzgada || ms - ultimoUsoMs < ENFRIAMIENTO_MS) return
            fase = Fase.UNO
            dedoA = dedo
            xA = x
            yA = y
            tA = ms
            return
        }
        if (dedo == dedoA || dedo == dedoB) return
        if (fase == Fase.UNO) {
            if (!sobreLosMedios || juzgada || ms - tA > VENTANA_DE_PAR_MS) return
            fase = Fase.EVALUANDO
            dedoB = dedo
            xB = x
            yB = y
            inicioEvaluacion = ms
            anchoInicial = abs(xB - xA)
            progreso = 0f
            return
        }
        if (juzgada) cancelar()
    }

    fun alMover(dedo: Int, x: Float, y: Float, ms: Double) {
        if (fase != Fase.UNO && fase != Fase.EVALUANDO) return
        if (dedo == dedoA) {
            xA = x
            yA = y
        } else if (dedo == dedoB) {
            xB = x
            yB = y
        } else {
            return
        }
        if (fase != Fase.EVALUANDO) return
        val crecio = abs(xB - xA) - anchoInicial
        val umbral = UMBRAL_DE_ANCHO * ancho
        progreso = (crecio / umbral).coerceIn(0f, 1f)
        if (ms - inicioEvaluacion > VENTANA_DE_GESTO_MS) {
            cancelar()
            return
        }
        if (crecio >= umbral && abs(xB - xA) >= DOMINIO_HORIZONTAL * abs(yB - yA)) completar(ms)
    }

    fun alSoltar(dedo: Int, ms: Double) {
        if (dedo != dedoA && dedo != dedoB) return
        when (fase) {
            Fase.UNO -> soltarTodo()
            Fase.EVALUANDO -> cancelar()
            else -> {
                if (dedo == dedoA) dedoA = -1
                if (dedo == dedoB) dedoB = -1
                if (dedoA < 0 && dedoB < 0) fase = Fase.LIBRE
            }
        }
    }

    fun avanzar(ms: Double, permitida: Boolean) {
        if (!permitida) {
            if (fase != Fase.COMPLETA) abandonar()
            return
        }
        when (fase) {
            Fase.UNO -> if (ms - tA > VENTANA_DE_PAR_MS) soltarTodo()
            Fase.EVALUANDO -> if (ms - inicioEvaluacion > VENTANA_DE_GESTO_MS) cancelar()
            else -> {}
        }
    }

    private fun completar(ms: Double) {
        fase = Fase.COMPLETA
        progreso = 1f
        completadaAhora = true
        ultimoUsoMs = ms
    }

    private fun cancelar() {
        if (fase != Fase.EVALUANDO) return
        canceladaAhora = true
        soltarTodo()
    }

    private fun abandonar() {
        if (fase == Fase.EVALUANDO) canceladaAhora = true
        soltarTodo()
    }

    private fun soltarTodo() {
        fase = Fase.LIBRE
        dedoA = -1
        dedoB = -1
        progreso = 0f
    }

    companion object {
        const val GESTO_ABRIR_DEDOS_ACTIVO = true
        const val SEGUNDOS_MINIMOS_DE_PIANO = 5f
        const val VENTANA_DE_PAR_MS = 300.0
        const val VENTANA_DE_GESTO_MS = 800.0
        const val UMBRAL_DE_ANCHO = 0.08f
        const val DOMINIO_HORIZONTAL = 1.5f
        const val ENFRIAMIENTO_MS = 10_000.0
        const val MARGEN_HORIZONTAL = 1.3f
        const val MARGEN_VERTICAL = 1f
        const val CARRIL_DE_LOS_MEDIOS = 1

        fun enLosMedios(x: Float, y: Float, ancho: Float, alto: Float): Boolean {
            val centro = RutaDeToques.centroDeCarril(CARRIL_DE_LOS_MEDIOS, ancho, RutaDeToques.CARRILES_DEL_PIANO)
            val rx = RutaDeToques.mediaAnchoDeTecla(ancho, RutaDeToques.CARRILES_DEL_PIANO) * MARGEN_HORIZONTAL
            val ry = RutaDeToques.mediaAltoDeTecla(alto) * MARGEN_VERTICAL
            return abs(x - centro) <= rx && abs(y - RutaDeToques.yCentroDeTecla(alto)) <= max(ry, 1f)
        }
    }
}
