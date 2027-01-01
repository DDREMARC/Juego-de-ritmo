package com.dremarc.juegoderitmo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RecordsDeCancionesTest {

    private class Memoria(var texto: String = "") : AlmacenDeRecords {
        var escrituras = 0

        override fun leer(): String = texto

        override fun escribir(texto: String) {
            this.texto = texto
            escrituras++
        }
    }

    private fun nuevo(m: Memoria = Memoria()): RecordsDeCanciones = RecordsDeCanciones(m).also { it.cargar() }

    @Test
    fun primeraVezGuardaSinSerNuevo() {
        val r = nuevo()
        val res = r.registrar(7L, 200000, 0, 500, 12)
        assertFalse(res.hayPrevio)
        assertFalse(res.nuevo)
        assertEquals(500, r.puntosDe(7L, 200000, 0))
        assertEquals(12, r.rachaDe(7L, 200000, 0))
    }

    @Test
    fun puntosYRachaSeCompararSeparados() {
        val r = nuevo()
        r.registrar(7L, 200000, 0, 500, 12)
        val a = r.registrar(7L, 200000, 0, 600, 5)
        assertTrue(a.puntosNuevos)
        assertFalse(a.rachaNueva)
        assertEquals(500, a.previoPuntos)
        assertEquals(600, a.puntos)
        assertEquals(12, a.racha)
        val b = r.registrar(7L, 200000, 0, 100, 20)
        assertFalse(b.puntosNuevos)
        assertTrue(b.rachaNueva)
        assertEquals(600, b.puntos)
        assertEquals(20, b.racha)
        val c = r.registrar(7L, 200000, 0, 700, 30)
        assertTrue(c.puntosNuevos && c.rachaNueva)
    }

    @Test
    fun igualarNoEsNuevo() {
        val r = nuevo()
        r.registrar(7L, 200000, 0, 500, 12)
        assertFalse(r.registrar(7L, 200000, 0, 500, 12).nuevo)
    }

    @Test
    fun toleranciaDeDuracion() {
        val r = nuevo()
        r.registrar(7L, 200000, 0, 500, 12)
        assertEquals(500, r.puntosDe(7L, 201999, 0))
        assertEquals(500, r.puntosDe(7L, 198000, 0))
        assertEquals(0, r.puntosDe(7L, 202001, 0))
        assertEquals(0, r.puntosDe(8L, 200000, 0))
        r.registrar(7L, 201500, 0, 900, 3)
        assertEquals(1, r.cantidad)
    }

    @Test
    fun cadaModoTieneSuRecord() {
        val r = nuevo()
        r.registrar(7L, 200000, ColaDeModos.ORBE, 500, 12)
        r.registrar(7L, 200000, ColaDeModos.PIANO, 9000, 40)
        assertEquals(500, r.puntosDe(7L, 200000, ColaDeModos.ORBE))
        assertEquals(9000, r.puntosDe(7L, 200000, ColaDeModos.PIANO))
        assertEquals(0, r.puntosDe(7L, 200000, ColaDeModos.NAVE))
        assertFalse(r.registrar(7L, 200000, ColaDeModos.NAVE, 10, 1).hayPrevio)
        assertEquals(3, r.cantidad)
    }

    @Test
    fun codificaYDecodifica() {
        val m = Memoria()
        val r = nuevo(m)
        r.registrar(-5L, 123456, 3, 77, 4)
        r.registrar(0x7fffffffffffL, 99000, 1, 1234, 56)
        r.guardar()
        assertEquals(1, m.escrituras)
        val otro = nuevo(m)
        assertEquals(2, otro.cantidad)
        assertEquals(77, otro.puntosDe(-5L, 123456, 3))
        assertEquals(4, otro.rachaDe(-5L, 123456, 3))
        assertEquals(1234, otro.puntosDe(0x7fffffffffffL, 99000, 1))
        assertEquals(r.codificar(), otro.codificar())
    }

    @Test
    fun textoCorruptoSeIgnoraPorEntrada() {
        val m = Memoria("basura;;a:b:c;1f:100:9=1,2;1f:100:0=-1,2;1f:0:0=1,2;1f:100:0=1;zz:100:0=1,2;1f:100:2=10,3;::;;;\u0000;1f:100:1=x,y")
        val r = nuevo(m)
        assertEquals(1, r.cantidad)
        assertEquals(10, r.puntosDe(0x1fL, 100, 2))
        assertEquals(3, r.rachaDe(0x1fL, 100, 2))
    }

    @Test
    fun textoVacioOEnormeNoRompe() {
        assertEquals(0, nuevo(Memoria("")).cantidad)
        assertEquals(0, nuevo(Memoria("x".repeat(RecordsDeCanciones.MAXIMO_DE_TEXTO + 1))).cantidad)
    }

    @Test
    fun leerQueFallaDejaVacio() {
        val r = RecordsDeCanciones(object : AlmacenDeRecords {
            override fun leer(): String = throw IllegalStateException()

            override fun escribir(texto: String) = throw IllegalStateException()
        })
        r.cargar()
        r.registrar(1L, 1000, 0, 1, 1)
        r.guardar()
        assertEquals(1, r.cantidad)
    }

    @Test
    fun alEstarLlenoExpulsaElPuntajeMasBajo() {
        val r = nuevo()
        for (i in 0 until RecordsDeCanciones.MAXIMO) r.registrar(i.toLong(), 100000, 0, i + 1, 1)
        assertEquals(RecordsDeCanciones.MAXIMO, r.cantidad)
        r.registrar(0L, 100000, 0, 5000, 1)
        r.registrar(9999L, 100000, 0, 1, 1)
        assertEquals(RecordsDeCanciones.MAXIMO, r.cantidad)
        assertEquals(5000, r.puntosDe(0L, 100000, 0))
        assertEquals(0, r.puntosDe(1L, 100000, 0))
        assertEquals(3, r.puntosDe(2L, 100000, 0))
        assertEquals(1, r.puntosDe(9999L, 100000, 0))
    }

    @Test
    fun textoConMasDelMaximoConservaLosUltimos() {
        val s = StringBuilder()
        for (i in 0 until 450) {
            if (i > 0) s.append(';')
            s.append(Integer.toHexString(i + 1)).append(":100000:0=").append(i + 1).append(",1")
        }
        val r = nuevo(Memoria(s.toString()))
        assertEquals(RecordsDeCanciones.MAXIMO, r.cantidad)
        assertEquals(0, r.puntosDe(1L, 100000, 0))
        assertEquals(450, r.puntosDe(450L, 100000, 0))
    }

    @Test
    fun borrarQuitaTodosLosModosYRespetaOtras() {
        val r = nuevo()
        r.registrar(7L, 200000, 0, 5, 1)
        r.registrar(7L, 200500, 1, 5, 1)
        r.registrar(8L, 200000, 0, 5, 1)
        assertTrue(r.borrar(7L, 201000))
        assertEquals(1, r.cantidad)
        assertEquals(5, r.puntosDe(8L, 200000, 0))
        assertFalse(r.borrar(7L, 200000))
    }

    @Test
    fun textosEnEspanol() {
        val r = nuevo()
        r.registrar(1L, 100000, 0, 500, 12)
        val a = r.registrar(1L, 100000, 0, 600, 5)
        assertEquals("Récord: 600 puntos · racha 12", TextosDeRecord.linea(a))
        assertEquals("¡Récord nuevo! Puntos, antes 500", TextosDeRecord.nuevo(a))
        val b = r.registrar(1L, 100000, 0, 100, 20)
        assertEquals("¡Récord nuevo! Racha, antes 12", TextosDeRecord.nuevo(b))
        val c = r.registrar(1L, 100000, 0, 700, 30)
        assertEquals("¡Récord nuevo! Antes: 600 puntos · racha 20", TextosDeRecord.nuevo(c))
        assertEquals("", TextosDeRecord.nuevo(r.registrar(1L, 100000, 0, 1, 1)))
    }

    @Test
    fun avisoDeRecordDuraComoMaximoCuatroSegundos() {
        val a = DuracionDeAvisos()
        var visible = 0f
        var t = 0f
        while (t < 10f) {
            if (a.avanzar(DuracionDeAvisos.RECORD, 0.05f) > 0f) visible += 0.05f
            t += 0.05f
        }
        assertTrue(visible <= 4.1f)
        assertTrue(a.agotado(DuracionDeAvisos.RECORD))
    }

    @Test
    fun cargaFusionaDuplicadosConMaximoDePuntosYRacha() {
        val r = nuevo(Memoria("1:100000:0=900,3;1:101000:0=400,20"))
        assertEquals(1, r.cantidad)
        assertEquals(900, r.puntosDe(1L, 100000, 0))
        assertEquals(20, r.rachaDe(1L, 100000, 0))
    }

    @Test
    fun cargaFusionaDuplicadosEnOtroOrden() {
        val r = nuevo(Memoria("1:100000:0=100,30;1:100500:0=800,2"))
        assertEquals(1, r.cantidad)
        assertEquals(800, r.puntosDe(1L, 100000, 0))
        assertEquals(30, r.rachaDe(1L, 100000, 0))
    }

    @Test
    fun llenoNuncaExpulsaElMejorPuntajeAunqueSeaElMasAntiguo() {
        val r = nuevo()
        r.registrar(1L, 100000, 0, 900000, 50)
        for (i in 2..RecordsDeCanciones.MAXIMO) r.registrar(i.toLong(), 100000, 0, 100 + i, 1)
        assertEquals(RecordsDeCanciones.MAXIMO, r.cantidad)
        for (k in 0 until 50) r.registrar(5000L + k, 100000, 1, 1000 + k, 1)
        assertEquals(RecordsDeCanciones.MAXIMO, r.cantidad)
        assertEquals(900000, r.puntosDe(1L, 100000, 0))
        for (k in 0 until 50) assertEquals(1000 + k, r.puntosDe(5000L + k, 100000, 1))
        assertEquals(0, r.puntosDe(2L, 100000, 0))
        assertEquals(0, r.puntosDe(51L, 100000, 0))
        assertEquals(152, r.puntosDe(52L, 100000, 0))
    }

    @Test
    fun conPuntajesIgualesExpulsaElQueLlevaMasSinActualizar() {
        val r = nuevo()
        for (i in 0 until RecordsDeCanciones.MAXIMO) r.registrar(i.toLong(), 100000, 0, 10, 1)
        r.registrar(0L, 100000, 0, 10, 1)
        r.registrar(9999L, 100000, 0, 500, 1)
        assertEquals(0, r.puntosDe(1L, 100000, 0))
        assertEquals(10, r.puntosDe(0L, 100000, 0))
        assertEquals(10, r.puntosDe(2L, 100000, 0))
        assertEquals(500, r.puntosDe(9999L, 100000, 0))
    }

    @Test
    fun elFormatoGuardadoNoCambiaYSeRecargaIgual() {
        val m = Memoria()
        val r = nuevo(m)
        r.registrar(0xabcL, 123456, 2, 4321, 17)
        r.registrar(0x1L, 99000, 0, 5, 1)
        r.guardar()
        assertEquals("abc:123456:2=4321,17;1:99000:0=5,1", m.texto)
        val otra = nuevo(Memoria(m.texto))
        assertEquals(2, otra.cantidad)
        assertEquals(4321, otra.puntosDe(0xabcL, 123456, 2))
    }

    @Test
    fun laVersionCambiaSoloSiCambiaElContenido() {
        val r = nuevo()
        val v0 = r.version
        r.registrar(1L, 100000, 0, 10, 1)
        val v1 = r.version
        assertTrue(v1 != v0)
        r.puntosDe(1L, 100000, 0)
        r.buscar(1L, 100000, 0)
        assertEquals(v1, r.version)
        r.borrar(1L, 100000)
        assertTrue(r.version != v1)
    }

    @Test
    fun losAccesoresPorPosicionDevuelvenLoGuardado() {
        val r = nuevo()
        r.registrar(0xfL, 200000, 3, 777, 9)
        assertEquals(0xfL, r.hashEn(0))
        assertEquals(200000, r.duracionEn(0))
        assertEquals(3, r.modoEn(0))
        assertEquals(777, r.puntosEn(0))
        assertEquals(9, r.rachaEn(0))
    }
}
