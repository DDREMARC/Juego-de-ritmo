package com.dremarc.juegoderitmo

import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

private const val TASA_R = 44100
private const val CUADRO_R = 1000.0 / 60.0

private class AlmacenDeReparto : AlmacenDeBytes {
    var datos: ByteArray? = null
    override fun leer(): ByteArray? = datos
    override fun escribir(datos: ByteArray): Boolean {
        this.datos = datos.copyOf()
        return true
    }
}

private fun tonos(detector: DetectorDeGolpes, hz: DoubleArray, amplitudes: DoubleArray, segundos: Int, horaInicial: Double = 100.0, alCuadro: (() -> Unit)? = null): Double {
    val ventana = IntArray(1024)
    var hora = horaInicial
    var fase = 0
    val cuadros = (segundos * 1000 / CUADRO_R).toInt()
    for (c in 0 until cuadros) {
        for (i in 0 until 1024) {
            var x = 0.0
            for (k in hz.indices) x += amplitudes[k] * sin(2 * PI * hz[k] * (fase + i) / TASA_R)
            ventana[i] = x.roundToInt().coerceIn(-128, 127)
        }
        fase += 735
        detector.procesar(ventana, hora)
        alCuadro?.invoke()
        hora += CUADRO_R
    }
    return hora
}

private val CALMA_HZ = doubleArrayOf(400.0, 700.0, 1100.0, 1800.0, 3000.0, 4500.0, 7000.0)
private val CALMA_A = doubleArrayOf(6.0, 8.0, 8.0, 8.0, 8.0, 7.0, 6.0)
private val BAJOS_HZ = doubleArrayOf(50.0, 70.0, 100.0, 150.0, 250.0, 900.0, 3000.0)
private val BAJOS_A = doubleArrayOf(14.0, 14.0, 12.0, 10.0, 8.0, 4.0, 3.0)

class RepartoPorCancionTest {
    @Test fun `por defecto los bordes son los de siempre y no se mueven`() {
        val d = DetectorDeGolpes(TASA_R)
        tonos(d, CALMA_HZ, CALMA_A, 12)
        assertEquals(220.0, d.bordeDeGravesHz, 1e-9)
        assertEquals(2200.0, d.bordeDeAgudosHz, 1e-9)
    }

    @Test fun `una cancion sin graves sube el borde de graves`() {
        val d = DetectorDeGolpes(TASA_R).also { it.repartoAdaptativo = true }
        tonos(d, CALMA_HZ, CALMA_A, 25)
        assertTrue("${d.bordeDeGravesHz}", d.bordeDeGravesHz > 300.0)
    }

    @Test fun `una cancion con muchos graves baja los bordes`() {
        val calma = DetectorDeGolpes(TASA_R).also { it.repartoAdaptativo = true }
        val bajos = DetectorDeGolpes(TASA_R).also { it.repartoAdaptativo = true }
        tonos(calma, CALMA_HZ, CALMA_A, 25)
        tonos(bajos, BAJOS_HZ, BAJOS_A, 25)
        assertTrue("${bajos.bordeDeGravesHz} vs ${calma.bordeDeGravesHz}", bajos.bordeDeGravesHz < calma.bordeDeGravesHz - 80.0)
        assertTrue("${bajos.bordeDeAgudosHz} vs ${calma.bordeDeAgudosHz}", bajos.bordeDeAgudosHz < calma.bordeDeAgudosHz)
    }

    @Test fun `los bordes respetan topes y orden`() {
        for ((hz, a) in listOf(CALMA_HZ to CALMA_A, BAJOS_HZ to BAJOS_A)) {
            val d = DetectorDeGolpes(TASA_R).also { it.repartoAdaptativo = true }
            tonos(d, hz, a, 30)
            assertTrue(d.bordeDeGravesHz in DetectorDeGolpes.CORTE_MINIMO_A_HZ..DetectorDeGolpes.CORTE_MAXIMO_A_HZ)
            assertTrue(d.bordeDeAgudosHz in DetectorDeGolpes.CORTE_MINIMO_B_HZ..DetectorDeGolpes.CORTE_MAXIMO_B_HZ)
            assertTrue(d.bordeDeAgudosHz >= d.bordeDeGravesHz * 2.4)
        }
    }

    @Test fun `con musica estable los bordes casi no cambian y nunca saltan`() {
        val d = DetectorDeGolpes(TASA_R).also { it.repartoAdaptativo = true }
        var hora = tonos(d, CALMA_HZ, CALMA_A, 20)
        var anteriorA = d.bordeDeGravesHz
        var anteriorB = d.bordeDeAgudosHz
        var cambios = 0
        var mayorSalto = 0.0
        tonos(d, CALMA_HZ, CALMA_A, 20, hora) {
            val a = d.bordeDeGravesHz
            val b = d.bordeDeAgudosHz
            if (a != anteriorA || b != anteriorB) cambios++
            mayorSalto = maxOf(mayorSalto, Math.abs(Math.log(a / anteriorA)), Math.abs(Math.log(b / anteriorB)))
            anteriorA = a
            anteriorB = b
        }
        assertTrue("cambios $cambios", cambios <= 3)
        assertTrue("salto $mayorSalto", mayorSalto < 0.2)
    }

    @Test fun `cambiar de musica mueve los bordes poco a poco`() {
        val d = DetectorDeGolpes(TASA_R).also { it.repartoAdaptativo = true }
        val hora = tonos(d, BAJOS_HZ, BAJOS_A, 20)
        var anterior = d.bordeDeGravesHz
        var mayorSalto = 0.0
        tonos(d, CALMA_HZ, CALMA_A, 20, hora) {
            mayorSalto = maxOf(mayorSalto, Math.abs(Math.log(d.bordeDeGravesHz / anterior)))
            anterior = d.bordeDeGravesHz
        }
        assertTrue("salto $mayorSalto", mayorSalto < 0.2)
    }

    @Test fun `apagar el reparto o reiniciarlo devuelve los bordes de siempre`() {
        val d = DetectorDeGolpes(TASA_R).also { it.repartoAdaptativo = true }
        tonos(d, CALMA_HZ, CALMA_A, 25)
        assertTrue(d.bordeDeGravesHz != 220.0)
        d.repartoAdaptativo = false
        assertEquals(220.0, d.bordeDeGravesHz, 1e-9)
        assertEquals(2200.0, d.bordeDeAgudosHz, 1e-9)
        d.repartoAdaptativo = true
        tonos(d, CALMA_HZ, CALMA_A, 25)
        d.reiniciarReparto()
        assertEquals(220.0, d.bordeDeGravesHz, 1e-9)
        assertEquals(2200.0, d.bordeDeAgudosHz, 1e-9)
    }

    @Test fun `la cancion tranquila marca poco grave y la de bajos no`() {
        val calma = DetectorDeGolpes(TASA_R)
        val bajos = DetectorDeGolpes(TASA_R)
        tonos(calma, CALMA_HZ, CALMA_A, 25)
        tonos(bajos, BAJOS_HZ, BAJOS_A, 25)
        assertTrue("${calma.pocoGrave}", calma.pocoGrave > 0.6f)
        assertTrue("${bajos.pocoGrave}", bajos.pocoGrave < 0.2f)
    }

    @Test fun `la caida es mas lenta en una cancion tranquila y nunca mas rapida`() {
        val normal = NotasPredichas()
        val tranquila = NotasPredichas().also { it.pocoGrave = 1f }
        assertEquals(NotasPredichas.DURACION_NEUTRA, normal.duracionDeCaidaS, 1e-9)
        assertEquals(1.25, NotasPredichas.DURACION_NEUTRA * (1.0 + NotasPredichas.EXTRA_DE_CAIDA_EN_CALMA), 1e-9)
        assertTrue(tranquila.pocoGrave == 1f)
    }

    private fun notasFalsas(): NotasGuardadas {
        val r = RegistroDeNotas()
        r.iniciar(60000)
        var t = 500L
        while (t < 59000) {
            r.alPosicion(t)
            r.onHit(t, (t / 500 % 3).toInt())
            t += 500
        }
        return r.aNotas()
    }

    private fun mascaraLlena(): ByteArray = ByteArray(16) { 0xFF.toByte() }

    @Test fun `una cancion vieja sigue ahi y se ofrece recapturarla sin tocar el archivo`() {
        val principal = AlmacenDeReparto()
        val h = MemoriaDeCanciones.clave("Vieja", "Alguien")
        MemoriaDeCanciones(principal).also {
            it.put(h, 60000, notasFalsas(), mascaraLlena(), true, "Vieja", "Alguien")
            it.save()
        }
        val bytesAntes = principal.datos!!.copyOf()
        val reparto = AlmacenDeReparto()
        val mem = MemoriaDeCanciones(principal, almacenDeReparto = reparto)
        assertEquals(1, mem.instantanea().cantidad)
        assertTrue(mem.instantanea().conRepartoViejo(0))
        assertFalse(mem.tieneRepartoNuevo(h))
        val recuerdo = mem.abrir(h, 60000, "Vieja", "Alguien")!!
        assertFalse(recuerdo.repartoNuevo)
        assertTrue(recuerdo.notas!!.cantidad > 0)
        mem.save()
        assertEquals(null, reparto.datos)
        assertEquals(1, mem.instantanea().cantidad)
        assertTrue(mem.instantanea().conRepartoViejo(0))
        assertTrue(bytesAntes.size > 0)
    }

    @Test fun `una cancion aprendida de cero queda marcada y sobrevive al reiniciar la app`() {
        val principal = AlmacenDeReparto()
        val reparto = AlmacenDeReparto()
        val mem = MemoriaDeCanciones(principal, almacenDeReparto = reparto)
        val h = MemoriaDeCanciones.clave("Nueva", "Alguien")
        mem.put(h, 60000, notasFalsas(), mascaraLlena(), true, "Nueva", "Alguien")
        mem.save()
        assertTrue(mem.tieneRepartoNuevo(h))
        assertFalse(mem.instantanea().conRepartoViejo(0))
        val otra = MemoriaDeCanciones(principal, almacenDeReparto = reparto)
        assertTrue(otra.tieneRepartoNuevo(h))
        assertFalse(otra.instantanea().conRepartoViejo(0))
        assertTrue(otra.abrir(h, 60000, "Nueva", "Alguien")!!.repartoNuevo)
    }

    @Test fun `recapturar una vieja la deja nueva y borrar quita la marca`() {
        val principal = AlmacenDeReparto()
        val reparto = AlmacenDeReparto()
        val h = MemoriaDeCanciones.clave("Vieja", "Alguien")
        MemoriaDeCanciones(principal).also {
            it.put(h, 60000, notasFalsas(), mascaraLlena(), true, "Vieja", "Alguien")
            it.save()
        }
        val mem = MemoriaDeCanciones(principal, almacenDeReparto = reparto)
        assertTrue(mem.instantanea().conRepartoViejo(0))
        assertTrue(mem.reiniciarCancion(h, 60000))
        assertEquals(1, mem.instantanea().cantidad)
        assertFalse(mem.instantanea().conRepartoViejo(0))
        mem.put(h, 60000, notasFalsas(), mascaraLlena(), true, "Vieja", "Alguien")
        assertTrue(mem.tieneRepartoNuevo(h))
        assertFalse(mem.instantanea().conRepartoViejo(0))
        assertTrue(mem.borrar(h, 60000))
        assertFalse(mem.tieneRepartoNuevo(h))
    }

    @Test fun `al reforzar una vieja no se marca como nueva`() {
        val principal = AlmacenDeReparto()
        val reparto = AlmacenDeReparto()
        val h = MemoriaDeCanciones.clave("Vieja", "Alguien")
        MemoriaDeCanciones(principal).also {
            it.put(h, 60000, notasFalsas(), mascaraLlena(), true, "Vieja", "Alguien")
            it.save()
        }
        val mem = MemoriaDeCanciones(principal, almacenDeReparto = reparto)
        mem.put(h, 60000, notasFalsas(), mascaraLlena(), true, "Vieja", "Alguien")
        assertFalse(mem.tieneRepartoNuevo(h))
        assertTrue(mem.instantanea().conRepartoViejo(0))
        mem.save()
        assertEquals(1, MemoriaDeCanciones(principal, almacenDeReparto = reparto).instantanea().cantidad)
    }

    @Test fun `la cancion que suena usa los bordes de siempre si es vieja y los propios si es nueva`() {
        val principal = AlmacenDeReparto()
        val reparto = AlmacenDeReparto()
        val clave = MemoriaDeCanciones.clave("Tema", "Artista")
        val almacen = MemoriaDeCanciones(principal, almacenDeReparto = reparto)
        almacen.put(clave, 200_000, notasFalsas(), mascaraLlena(), true, "Tema", "Artista")
        almacen.save()
        val ficha = FichaDeMusica("Tema", "Artista", "Spotify", 200_000L, 0L, true)

        fun correr(memoria: MemoriaDeLaCancion) {
            var hora = 10_000.0
            for (i in 0 until 120) {
                hora += 1000.0 / 60
                memoria.avanzar(ficha, i * 1000L / 60, true, true, 0f, BooleanArray(3), false, hora)
            }
        }

        val nueva = MemoriaDeLaCancion({ almacen }, { it.run() })
        assertTrue(nueva.repartoAdaptativo)
        correr(nueva)
        assertTrue(nueva.cancionConocida)
        assertTrue(nueva.repartoAdaptativo)

        val viejoAlmacen = MemoriaDeCanciones(principal, almacenDeReparto = AlmacenDeReparto())
        val vieja = MemoriaDeLaCancion({ viejoAlmacen }, { it.run() })
        correr(vieja)
        assertTrue(vieja.cancionConocida)
        assertFalse(vieja.repartoAdaptativo)

        val desconocida = MemoriaDeLaCancion({ MemoriaDeCanciones(AlmacenDeReparto(), almacenDeReparto = AlmacenDeReparto()) }, { it.run() })
        correr(desconocida)
        assertFalse(desconocida.cancionConocida)
        assertTrue(desconocida.repartoAdaptativo)
    }

    @Test fun `el texto de la lista ofrece recapturar solo a las viejas`() {
        assertEquals("Artista · hoy", TextosDeLaLista.linea("Artista", "hoy", false))
        assertEquals("Artista · hoy · Recapturar para mejor reparto", TextosDeLaLista.linea("Artista", "hoy", true))
        assertEquals("hoy · Recapturar para mejor reparto", TextosDeLaLista.linea("", "hoy", true))
    }
}
