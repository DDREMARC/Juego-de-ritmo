package com.dremarc.juegoderitmo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CorridaPorCancionTest {
    private class Memoria(var texto: String = "") : AlmacenDeRecords {
        override fun leer(): String = texto

        override fun escribir(texto: String) {
            this.texto = texto
        }
    }

    private val records = RecordsDeCanciones(Memoria()).also { it.cargar() }

    private class Reloj(var t: Float = 0f, var puntos: Int = 0)

    private fun jugar(c: CorridaParaRecord, r: Reloj, hash: Long, duracion: Int, modo: Int, segundos: Float, puntosPorSegundo: Int = 10, racha: Int = 0, identificada: Boolean = true, titulo: String = "t$hash") {
        var restante = segundos
        while (restante > 0f) {
            val paso = minOf(0.5f, restante)
            restante -= paso
            r.t += paso
            c.avanzar(r.t, identificada, hash, duracion, modo, r.puntos, racha, titulo, records)
            r.puntos += (puntosPorSegundo * paso).toInt()
        }
    }

    @Test
    fun cadaCancionGuardaSusPropiosPuntos() {
        val c = CorridaParaRecord()
        val r = Reloj()
        jugar(c, r, 1L, 100000, 0, 40f, 10, 5)
        c.cerrarCancion(records, r.puntos)
        jugar(c, r, 2L, 150000, 0, 60f, 20, 9)
        c.cerrarCancion(records, r.puntos)
        assertEquals(400, records.puntosDe(1L, 100000, 0))
        assertEquals(1200, records.puntosDe(2L, 150000, 0))
        assertEquals(5, records.rachaDe(1L, 100000, 0))
        assertEquals(9, records.rachaDe(2L, 150000, 0))
        assertEquals(2, c.cancionesCerradas)
    }

    @Test
    fun alCambiarDeCancionSinAvisoSeCierraLaAnterior() {
        val c = CorridaParaRecord()
        val r = Reloj()
        jugar(c, r, 1L, 100000, 0, 30f, 10)
        jugar(c, r, 2L, 150000, 0, 30f, 10)
        assertEquals(300, records.puntosDe(1L, 100000, 0))
        assertEquals(0, records.puntosDe(2L, 150000, 0))
        assertEquals(1, c.cancionesCerradas)
        assertTrue(c.consumirCierre())
        assertFalse(c.consumirCierre())
    }

    @Test
    fun lasEscuchasPosterioresAlAvisoNoCuentanParaOtraCancion() {
        val c = CorridaParaRecord()
        val r = Reloj()
        jugar(c, r, 1L, 100000, 0, 30f, 10)
        c.cerrarCancion(records, r.puntos)
        jugar(c, r, 1L, 100000, 0, 5f, 100)
        assertEquals(300, records.puntosDe(1L, 100000, 0))
        assertEquals(1, c.cancionesCerradas)
        jugar(c, r, 2L, 150000, 0, 30f, 10)
        c.cerrarCancion(records, r.puntos)
        assertEquals(300, records.puntosDe(2L, 150000, 0))
        assertEquals(2, c.cancionesCerradas)
    }

    @Test
    fun repetirLaMismaCancionAbreOtraConReabrir() {
        val c = CorridaParaRecord()
        val r = Reloj()
        jugar(c, r, 1L, 100000, 0, 30f, 10)
        c.cerrarCancion(records, r.puntos)
        c.reabrirCancion()
        jugar(c, r, 1L, 100000, 0, 30f, 20)
        c.cerrarCancion(records, r.puntos)
        assertEquals(600, records.puntosDe(1L, 100000, 0))
        assertEquals(2, c.cancionesCerradas)
    }

    @Test
    fun alTerminarSeCierraLaCancionAbiertaYSeMuestraEsa() {
        val c = CorridaParaRecord()
        val r = Reloj()
        jugar(c, r, 1L, 100000, 0, 30f, 10)
        c.cerrarCancion(records, r.puntos)
        jugar(c, r, 2L, 150000, 0, 40f, 4, 7, titulo = "Dos")
        val res = c.cerrarAlTerminar(records, r.puntos)
        assertNotNull(res)
        assertTrue(c.hayUltima)
        assertEquals(160, c.ultimaPuntos)
        assertEquals(7, c.ultimaRacha)
        assertEquals("Dos", c.ultimaTitulo)
        assertEquals(2, c.cancionesCerradas)
        assertEquals(70f, c.segundosTotales, 0.01f)
    }

    @Test
    fun siLaUltimaCancionEsMuyCortaSeQuedaLaAnterior() {
        val c = CorridaParaRecord()
        val r = Reloj()
        jugar(c, r, 1L, 100000, 0, 30f, 10, 3, titulo = "Uno")
        c.cerrarCancion(records, r.puntos)
        jugar(c, r, 2L, 150000, 0, 8f, 10)
        c.cerrarAlTerminar(records, r.puntos)
        assertEquals("Uno", c.ultimaTitulo)
        assertEquals(300, c.ultimaPuntos)
        assertEquals(1, c.cancionesCerradas)
    }

    @Test
    fun cancionCortaNoCuenta() {
        val c = CorridaParaRecord()
        val r = Reloj()
        jugar(c, r, 7L, 200000, 0, 14f)
        assertNull(c.cerrarAlTerminar(records, r.puntos))
        assertEquals(0, records.cantidad)
        assertFalse(c.hayUltima)
        assertEquals(0, c.cancionesCerradas)
    }

    @Test
    fun sinFichaNoGuardaRecordPeroSiCuentaEnElTotal() {
        val c = CorridaParaRecord()
        val r = Reloj()
        jugar(c, r, 0L, 0, 0, 120f, identificada = false)
        assertNull(c.cerrarAlTerminar(records, r.puntos))
        assertEquals(0, records.cantidad)
        assertTrue(c.hayUltima)
        assertEquals(1200, c.ultimaPuntos)
        assertEquals(1, c.cancionesCerradas)
        assertEquals(120f, c.segundosTotales, 0.01f)
    }

    @Test
    fun laCancionSeIdentificaTardeSinPartirseEnDos() {
        val c = CorridaParaRecord()
        val r = Reloj()
        jugar(c, r, 0L, 0, 0, 10f, identificada = false)
        jugar(c, r, 5L, 100000, 0, 30f)
        c.cerrarCancion(records, r.puntos)
        assertEquals(400, records.puntosDe(5L, 100000, 0))
        assertEquals(1, c.cancionesCerradas)
    }

    @Test
    fun cadaCancionTomaSuModoDominante() {
        val c = CorridaParaRecord()
        val r = Reloj()
        jugar(c, r, 1L, 100000, ColaDeModos.ORBE, 10f)
        jugar(c, r, 1L, 100000, ColaDeModos.NAVE, 40f)
        c.cerrarCancion(records, r.puntos)
        jugar(c, r, 2L, 100000, ColaDeModos.PIANO, 30f)
        c.cerrarCancion(records, r.puntos)
        assertEquals(500, records.puntosDe(1L, 100000, ColaDeModos.NAVE))
        assertEquals(0, records.puntosDe(1L, 100000, ColaDeModos.ORBE))
        assertEquals(300, records.puntosDe(2L, 100000, ColaDeModos.PIANO))
    }

    @Test
    fun laRachaEsLaMejorDeLaCancionNoDeLaPartida() {
        val c = CorridaParaRecord()
        val r = Reloj()
        jugar(c, r, 1L, 100000, 0, 20f, racha = 40)
        c.cerrarCancion(records, r.puntos)
        jugar(c, r, 2L, 100000, 0, 20f, racha = 6)
        c.cerrarCancion(records, r.puntos)
        assertEquals(40, records.rachaDe(1L, 100000, 0))
        assertEquals(6, records.rachaDe(2L, 100000, 0))
    }

    @Test
    fun mismaCancionConDuracionCercanaEsLaMisma() {
        val c = CorridaParaRecord()
        val r = Reloj()
        jugar(c, r, 1L, 100000, 0, 20f)
        jugar(c, r, 1L, 101500, 0, 20f)
        assertEquals(0, c.cancionesCerradas)
        assertNotNull(c.cerrarCancion(records, r.puntos))
    }

    @Test
    fun superarElRecordAvisaUnaVezPorCancion() {
        records.registrar(1L, 100000, 0, 500, 5)
        val c = CorridaParaRecord()
        val r = Reloj()
        jugar(c, r, 1L, 100000, 0, 10f, 10)
        assertFalse(c.superoElRecord(records, r.puntos))
        jugar(c, r, 1L, 100000, 0, 25f, 10)
        assertFalse(c.superoElRecord(records, 500 + 0))
        r.puntos = 10 * 35 + 1000
        assertTrue(c.superoElRecord(records, r.puntos + 0))
        assertFalse(c.superoElRecord(records, r.puntos + 900))
    }

    @Test
    fun elRecordEnVivoSeCuentaDesdeElInicioDeLaCancionActual() {
        records.registrar(2L, 100000, 0, 300, 5)
        val c = CorridaParaRecord()
        val r = Reloj()
        jugar(c, r, 1L, 100000, 0, 40f, 100)
        jugar(c, r, 2L, 100000, 0, 40f, 5)
        assertFalse(c.superoElRecord(records, r.puntos))
        jugar(c, r, 2L, 100000, 0, 5f, 1000)
        assertTrue(c.superoElRecord(records, r.puntos))
    }

    @Test
    fun reiniciarOlvidaLaPartida() {
        val c = CorridaParaRecord()
        val r = Reloj()
        jugar(c, r, 1L, 100000, 0, 60f)
        c.cerrarCancion(records, r.puntos)
        c.reiniciar()
        assertEquals(0, c.cancionesCerradas)
        assertFalse(c.hayUltima)
        assertEquals(0f, c.segundosTotales, 0f)
        assertNull(c.cerrarAlTerminar(records, 1))
    }

    @Test
    fun saltoGrandeDeTiempoSeLimita() {
        val c = CorridaParaRecord()
        c.avanzar(500f, true, 1L, 100000, 0, 0, 0, "t", records)
        assertEquals(1f, c.segundosTotales, 0.01f)
        assertNull(c.cerrarAlTerminar(records, 1))
    }
}

class AvisoDeFinDeCancionTest {
    @Test
    fun avisaUnSegundoAntesDelFinalUnaSolaVez() {
        val a = AvisoDeFinDeCancion()
        assertEquals(AvisoDeFinDeCancion.NADA, a.actualizar(1L, 200000L, 100000L))
        assertEquals(AvisoDeFinDeCancion.NADA, a.actualizar(1L, 200000L, 198900L))
        assertEquals(AvisoDeFinDeCancion.FIN, a.actualizar(1L, 200000L, 199000L))
        assertEquals(AvisoDeFinDeCancion.NADA, a.actualizar(1L, 200000L, 199500L))
        assertEquals(AvisoDeFinDeCancion.NADA, a.actualizar(1L, 200000L, 200000L))
    }

    @Test
    fun alRepetirLaCancionAvisaElReinicio() {
        val a = AvisoDeFinDeCancion()
        a.actualizar(1L, 200000L, 199500L)
        assertEquals(AvisoDeFinDeCancion.NADA, a.actualizar(1L, 200000L, 196000L))
        assertEquals(AvisoDeFinDeCancion.REINICIO, a.actualizar(1L, 200000L, 2000L))
        assertEquals(AvisoDeFinDeCancion.FIN, a.actualizar(1L, 200000L, 199100L))
    }

    @Test
    fun otraCancionRearmaSinReinicio() {
        val a = AvisoDeFinDeCancion()
        a.actualizar(1L, 200000L, 199500L)
        assertEquals(AvisoDeFinDeCancion.NADA, a.actualizar(2L, 180000L, 1000L))
        assertEquals(AvisoDeFinDeCancion.FIN, a.actualizar(2L, 180000L, 179500L))
    }

    @Test
    fun sinDuracionOMuyCortaNoAvisa() {
        val a = AvisoDeFinDeCancion()
        assertEquals(AvisoDeFinDeCancion.NADA, a.actualizar(1L, 0L, 5000L))
        assertEquals(AvisoDeFinDeCancion.NADA, a.actualizar(1L, 10000L, 9500L))
    }

    @Test
    fun alEmpezarEnCeroNoAvisaElFinal() {
        val a = AvisoDeFinDeCancion()
        assertEquals(AvisoDeFinDeCancion.NADA, a.actualizar(1L, 30000L, 0L))
    }
}
