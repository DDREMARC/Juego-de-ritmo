package com.dremarc.juegoderitmo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GrupoDeRitmoTest {
    @Test
    fun elPeriodoSePlegaAlRangoDePulsos() {
        assertEquals(120f, GrupoDeRitmo.pulsosPorMinuto(500f), 0.01f)
        assertEquals(120f, GrupoDeRitmo.pulsosPorMinuto(1000f), 0.01f)
        assertEquals(100f, GrupoDeRitmo.pulsosPorMinuto(300f), 0.01f)
        assertEquals(0f, GrupoDeRitmo.pulsosPorMinuto(0f), 0f)
        for (p in 200..2000 step 37) {
            val b = GrupoDeRitmo.pulsosPorMinuto(p.toFloat())
            assertTrue(b >= GrupoDeRitmo.BPM_MINIMO && b < GrupoDeRitmo.BPM_MAXIMO)
        }
    }

    @Test
    fun lasNotasPorSegundoUsanLoCapturado() {
        assertEquals(2f, GrupoDeRitmo.notasPorSegundo(400, 200000, 100), 0.001f)
        assertEquals(2f, GrupoDeRitmo.notasPorSegundo(200, 200000, 50), 0.001f)
        assertEquals(2f, GrupoDeRitmo.notasPorSegundo(400, 200000, -1), 0.001f)
        assertEquals(0f, GrupoDeRitmo.notasPorSegundo(5, 200000, 100), 0f)
        assertEquals(0f, GrupoDeRitmo.notasPorSegundo(400, 200000, 10), 0f)
        assertEquals(0f, GrupoDeRitmo.notasPorSegundo(400, 0, 100), 0f)
    }

    @Test
    fun cuatroGruposSegunPeriodoYNotas() {
        assertEquals(GrupoDeRitmo.TRANQUILA, GrupoDeRitmo.clasificar(700f, 600, 200000, 100))
        assertEquals(GrupoDeRitmo.MEDIA, GrupoDeRitmo.clasificar(570f, 1200, 200000, 100))
        assertEquals(GrupoDeRitmo.RAPIDA, GrupoDeRitmo.clasificar(480f, 1800, 200000, 100))
        assertEquals(GrupoDeRitmo.MUY_RAPIDA, GrupoDeRitmo.clasificar(430f, 2900, 200000, 100))
    }

    @Test
    fun unaCancionMelodicaConPocasNotasEsTranquilaAunqueElPulsoSeaAlto() {
        assertEquals(GrupoDeRitmo.TRANQUILA, GrupoDeRitmo.clasificar(430f, 150, 240000, 100))
    }

    @Test
    fun conUnSoloDatoSeClasificaConEse() {
        assertEquals(GrupoDeRitmo.MEDIA, GrupoDeRitmo.clasificar(570f, 0, 200000, 100))
        assertEquals(GrupoDeRitmo.MUY_RAPIDA, GrupoDeRitmo.clasificar(0f, 2800, 200000, 100))
        assertEquals(GrupoDeRitmo.SIN_DATOS, GrupoDeRitmo.clasificar(0f, 0, 200000, 100))
        assertEquals(GrupoDeRitmo.SIN_DATOS, GrupoDeRitmo.clasificar(0f, 5, 200000, 100))
    }

    @Test
    fun noDependeDeCuantoSeHayaCapturado() {
        val completa = GrupoDeRitmo.clasificar(500f, 1800, 200000, 100)
        val mitad = GrupoDeRitmo.clasificar(500f, 900, 200000, 50)
        assertEquals(completa, mitad)
    }

    @Test
    fun nombresEnEspanol() {
        assertEquals("Tranquila", GrupoDeRitmo.nombre(GrupoDeRitmo.TRANQUILA))
        assertEquals("Muy rápida", GrupoDeRitmo.nombre(GrupoDeRitmo.MUY_RAPIDA))
        assertEquals("", GrupoDeRitmo.nombre(GrupoDeRitmo.SIN_DATOS))
        assertEquals("", GrupoDeRitmo.nombre(9))
    }

    @Test
    fun elFiltroDaLaVueltaPorTodasYLosCuatroGrupos() {
        val f = FiltroDeRitmo()
        assertEquals("Ritmo: Todas", f.textoDelBoton)
        assertFalse(f.activo)
        assertTrue(f.acepta(GrupoDeRitmo.SIN_DATOS))
        assertTrue(f.acepta(GrupoDeRitmo.RAPIDA))
        f.alternar()
        assertEquals("Ritmo: Tranquilas", f.textoDelBoton)
        assertTrue(f.activo)
        assertTrue(f.acepta(GrupoDeRitmo.TRANQUILA))
        assertFalse(f.acepta(GrupoDeRitmo.MEDIA))
        assertFalse(f.acepta(GrupoDeRitmo.SIN_DATOS))
        f.alternar()
        assertEquals("Ritmo: Medias", f.textoDelBoton)
        f.alternar()
        assertEquals("Ritmo: Rápidas", f.textoDelBoton)
        f.alternar()
        assertEquals("Ritmo: Muy rápidas", f.textoDelBoton)
        assertTrue(f.acepta(GrupoDeRitmo.MUY_RAPIDA))
        f.alternar()
        assertEquals("Ritmo: Todas", f.textoDelBoton)
    }

    @Test
    fun laInstantaneaClasificaCadaCancion() {
        val s = InstantaneaDeCanciones.crear(
            arrayOf("A", "B", "C", "D"),
            arrayOf("a", "b", "c", "d"),
            longArrayOf(0L, 0L, 0L, 0L),
            0L,
            intArrayOf(100, 100, 100, 100),
            intArrayOf(1, 1, 1, 1),
            LongArray(4),
            intArrayOf(200000, 200000, 200000, 200000),
            floatArrayOf(700f, 570f, 480f, 0f),
            intArrayOf(600, 1200, 1800, 0),
        )
        assertEquals(GrupoDeRitmo.TRANQUILA, s.grupos[0])
        assertEquals(GrupoDeRitmo.MEDIA, s.grupos[1])
        assertEquals(GrupoDeRitmo.RAPIDA, s.grupos[2])
        assertEquals(GrupoDeRitmo.SIN_DATOS, s.grupos[3])
        val f = FiltroDeRitmo()
        assertEquals(4, s.contarDelGrupo(f))
        f.alternar()
        assertEquals(1, s.contarDelGrupo(f))
    }

    @Test
    fun elGrupoSeMuestraJuntoAlArtista() {
        assertEquals("Ana · Tranquila · hoy", TextosDeLaLista.linea("Ana", "hoy", GrupoDeRitmo.TRANQUILA))
        assertEquals("Muy rápida · hoy", TextosDeLaLista.linea("", "hoy", GrupoDeRitmo.MUY_RAPIDA))
        assertEquals("Ana · hoy", TextosDeLaLista.linea("Ana", "hoy", GrupoDeRitmo.SIN_DATOS))
        assertEquals("Sonando ahora · Spotify · Ana · Media", TextosDeLaLista.sonando("Spotify", "Ana", GrupoDeRitmo.MEDIA))
    }

    @Test
    fun elTotalDeLaPartida() {
        assertEquals("Puntos: 12 345   ·   Tiempo: 4:05   ·   3 canciones", TextosDeLaLista.total(12345, "4:05", 3))
        assertEquals("Puntos: 0   ·   Tiempo: 0:20   ·   1 canción", TextosDeLaLista.total(0, "0:20", 1))
    }

    @Test
    fun laBarraDeCapturaVaCentradaYDentroDeLoPermitido() {
        val d = 2.625f
        for (dp in floatArrayOf(360f, 400f, 440f)) for (r in floatArrayOf(1.5f, 2f, 2.4f)) {
            val alto = dp * d
            val ancho = alto * r
            val ruta = RutaDeToques()
            ruta.configurarPanel(ancho, alto, 0f, 0f, d)
            val w = UbicacionDeBotones.anchoDeLaBarraDeCaptura(ancho, 0f, ruta.panelIzquierda, d)
            assertTrue(w >= 0f)
            assertTrue(w <= UbicacionDeBotones.ANCHO_DE_LA_BARRA_DE_CAPTURA * ancho + 0.001f)
            val izquierda = UbicacionDeBotones.izquierdaDeLaCapturaEnJuego(ancho, 0f, d)
            val derecha = UbicacionDeBotones.derechaDeLaCapturaEnJuego(ruta.panelIzquierda, d)
            assertTrue(ancho * 0.5f - w / 2f >= izquierda - 0.01f)
            assertTrue(ancho * 0.5f + w / 2f <= derecha + 0.01f)
        }
    }

    @Test
    fun elEstadoDeCapturaDiceElPorcentajeUnaVez() {
        assertEquals("Aprendiendo · 42 %", EstadoDeCaptura.textoDeLaBarra(42))
        assertEquals("Capturada · 100 %", EstadoDeCaptura.textoDeLaBarra(100))
        assertEquals("", EstadoDeCaptura.textoDeLaBarra(-1))
    }

    private fun capturaReal(bpm: Float, bajos: Float, medios: Float, agudos: Float, duracionMs: Long = 200000L): IntArray {
        val r = RegistroDeNotas()
        r.iniciar(duracionMs)
        var semilla = 12345L
        fun azar(): Double {
            semilla = (semilla * 6364136223846793005L + 1442695040888963407L)
            return ((semilla ushr 33) and 0xFFFFF).toDouble() / 0x100000
        }
        val tasas = floatArrayOf(bajos, medios, agudos)
        for (t in 0 until 3) {
            val paso = 1000.0 / tasas[t]
            var x = azar() * paso
            while (x < duracionMs) {
                r.onHit((x + (azar() - 0.5) * 30.0).toLong().coerceAtLeast(0L), t)
                x += paso * (0.85 + 0.3 * azar())
            }
        }
        val n = r.aNotas()
        return intArrayOf(n.cantidad, (60000f / bpm).toInt())
    }

    private fun grupoDe(bpm: Float, bajos: Float, medios: Float, agudos: Float): Int {
        val c = capturaReal(bpm, bajos, medios, agudos)
        return GrupoDeRitmo.clasificar(c[1].toFloat(), c[0], 200000, 100)
    }

    @Test
    fun capturasRealesDensasSeSeparanEnLosCuatroGrupos() {
        assertEquals(GrupoDeRitmo.TRANQUILA, grupoDe(70f, 1.2f, 1.5f, 1.0f))
        assertEquals(GrupoDeRitmo.TRANQUILA, grupoDe(85f, 1.4f, 1.0f, 0.7f))
        assertEquals(GrupoDeRitmo.MEDIA, grupoDe(105f, 1.8f, 2.4f, 2.0f))
        assertEquals(GrupoDeRitmo.RAPIDA, grupoDe(125f, 2.1f, 3.4f, 3.4f))
        assertEquals(GrupoDeRitmo.MUY_RAPIDA, grupoDe(138f, 4.4f, 5.0f, 4.8f))
    }

    @Test
    fun lasCapturasDensasYaNoSonTodasMuyRapidas() {
        val g = HashSet<Int>()
        g.add(grupoDe(70f, 1.2f, 1.5f, 1.0f))
        g.add(grupoDe(105f, 1.8f, 2.4f, 2.0f))
        g.add(grupoDe(125f, 2.1f, 3.4f, 3.4f))
        g.add(grupoDe(138f, 4.4f, 5.0f, 4.8f))
        assertEquals(4, g.size)
    }
}
