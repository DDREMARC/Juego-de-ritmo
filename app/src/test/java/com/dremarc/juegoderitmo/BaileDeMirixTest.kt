package com.dremarc.juegoderitmo

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

private class LienzoContador : LienzoDeMirix {
    var triangulos = 0
    var minX = Float.MAX_VALUE
    var maxX = -Float.MAX_VALUE
    var minY = Float.MAX_VALUE
    var maxY = -Float.MAX_VALUE
    var finito = true

    fun reiniciar() {
        triangulos = 0
        minX = Float.MAX_VALUE
        maxX = -Float.MAX_VALUE
        minY = Float.MAX_VALUE
        maxY = -Float.MAX_VALUE
    }

    override fun color(rgb: Int) {}

    override fun triangulo(x1: Float, y1: Float, x2: Float, y2: Float, x3: Float, y3: Float) {
        triangulos++
        if (!(x1 + y1 + x2 + y2 + x3 + y3).isFinite()) finito = false
        minX = min(minX, min(x1, min(x2, x3)))
        maxX = max(maxX, max(x1, max(x2, x3)))
        minY = min(minY, min(y1, min(y2, y3)))
        maxY = max(maxY, max(y1, max(y2, y3)))
    }
}

private class LienzoMudo : LienzoDeMirix {
    var cuenta = 0

    override fun color(rgb: Int) {}

    override fun triangulo(x1: Float, y1: Float, x2: Float, y2: Float, x3: Float, y3: Float) {
        cuenta++
    }
}

class BaileDeMirixTest {
    @Test
    fun elBaileSigueAlGrupoDeRitmo() {
        assertEquals(BaileDeMirix.CALMA, BaileDeMirix.baileDelGrupo(GrupoDeRitmo.SIN_DATOS))
        assertEquals(BaileDeMirix.CALMA, BaileDeMirix.baileDelGrupo(GrupoDeRitmo.TRANQUILA))
        assertEquals(BaileDeMirix.SALSA, BaileDeMirix.baileDelGrupo(GrupoDeRitmo.MEDIA))
        assertEquals(BaileDeMirix.ELECTRO, BaileDeMirix.baileDelGrupo(GrupoDeRitmo.RAPIDA))
        assertEquals(BaileDeMirix.ELECTRO, BaileDeMirix.baileDelGrupo(GrupoDeRitmo.MUY_RAPIDA))
        assertEquals(BaileDeMirix.CALMA, BaileDeMirix.baileDelGrupo(99))
    }

    @Test
    fun laVelocidadSeAjustaAlTempoYSeLimita() {
        for (b in 0 until BaileDeMirix.BAILES_DE_GRUPO) {
            assertEquals(1f, BaileDeMirix.velocidad(b, 0f), 0f)
            assertEquals(1f, BaileDeMirix.velocidad(b, -5f), 0f)
            assertEquals(1f, BaileDeMirix.velocidad(b, Float.NaN), 0f)
            assertEquals(1f, BaileDeMirix.velocidad(b, BaileDeMirix.PULSOS_POR_MINUTO_DE_REFERENCIA[b]), 1e-5f)
            assertEquals(BaileDeMirix.VELOCIDAD_MINIMA, BaileDeMirix.velocidad(b, 1f), 0f)
            assertEquals(BaileDeMirix.VELOCIDAD_MAXIMA, BaileDeMirix.velocidad(b, 1000f), 0f)
            var antes = 0f
            var bpm = 1f
            while (bpm < 400f) {
                val v = BaileDeMirix.velocidad(b, bpm)
                assertTrue(v in BaileDeMirix.VELOCIDAD_MINIMA..BaileDeMirix.VELOCIDAD_MAXIMA)
                assertTrue(v >= antes)
                antes = v
                bpm += 1f
            }
        }
        for (periodo in floatArrayOf(300f, 428f, 500f, 600f, 750f, 857f, 1000f, 1500f)) {
            val bpm = GrupoDeRitmo.pulsosPorMinuto(periodo)
            for (b in 0 until BaileDeMirix.BAILES_DE_GRUPO) {
                val v = BaileDeMirix.velocidad(b, bpm)
                assertTrue("b$b bpm$bpm v$v", v >= 0.6f && v <= 1.6f)
            }
        }
    }

    @Test
    fun laMezclaEsSuavizadaYCambiaLoDiscretoEnElMedio() {
        val a = PoseDeMirix()
        val b = PoseDeMirix()
        for (i in a.v.indices) {
            a.v[i] = i.toFloat()
            b.v[i] = 100f + 2f * i
        }
        a.cara = 1
        b.cara = 3
        a.detras = true
        val r = PoseDeMirix()
        r.mezclar(a, b, 0f)
        for (i in 0 until CanalesDeMirix.C1) assertEquals(a.v[i], r.v[i], 1e-5f)
        assertEquals(1, r.cara)
        assertTrue(r.detras)
        r.mezclar(a, b, 1f)
        for (i in 0 until CanalesDeMirix.C1) assertEquals(b.v[i], r.v[i], 1e-5f)
        assertEquals(3, r.cara)
        assertFalse(r.detras)
        r.mezclar(a, b, 0.5f)
        for (i in 0 until CanalesDeMirix.C1) assertEquals((a.v[i] + b.v[i]) / 2f, r.v[i], 1e-4f)
        r.mezclar(a, b, 0.49f)
        assertEquals(1, r.cara)
        r.mezclar(a, b, 0.5f)
        assertEquals(3, r.cara)
        r.mezclar(a, b, 0.1f)
        assertTrue(r.v[5] - a.v[5] < 0.1f * (b.v[5] - a.v[5]))
        var antes = -1f
        for (k in 0..20) {
            r.mezclar(a, b, k / 20f)
            assertTrue(r.v[3] >= antes)
            antes = r.v[3]
        }
    }

    @Test
    fun lasTablasTienenElTamanoYLosLimitesEsperados() {
        val t = BaileDeMirix.tablas
        val esperado = intArrayOf(TablasDeMirix.MUESTRAS_CALMA, TablasDeMirix.MUESTRAS_SALSA, TablasDeMirix.MUESTRAS_ELECTRO)
        val segundos = floatArrayOf(4f, 8f / 3f, 8f)
        val orden = intArrayOf(BaileDeMirix.CALMA, BaileDeMirix.SALSA, BaileDeMirix.ELECTRO)
        for (k in 0 until 3) {
            val tabla = t[orden[k]]
            assertEquals(esperado[k], tabla.muestras)
            assertEquals(segundos[k], tabla.periodo, 1e-4f)
            for (c in 0 until CanalesDeMirix.CANTIDAD) {
                var mn = Float.MAX_VALUE
                var mx = -Float.MAX_VALUE
                for (i in 0 until tabla.muestras) {
                    val v = tabla.valor(c, i / TablasDeMirix.MUESTRAS_POR_SEGUNDO.toFloat())
                    assertFalse(v.isNaN() || v.isInfinite())
                    mn = min(mn, v)
                    mx = max(mx, v)
                }
                val holgura = 0.1f * (mx - mn) + 0.01f
                var t0 = 0f
                while (t0 < tabla.periodo * 2.5f) {
                    val v = tabla.valor(c, t0)
                    assertTrue("baile $k canal $c t $t0 v $v fuera de $mn..$mx", v >= mn - holgura && v <= mx + holgura)
                    assertEquals(v, tabla.valor(c, t0 + tabla.periodo), 0.02f * (mx - mn) + 0.01f)
                    t0 += 0.0137f
                }
            }
        }
    }

    @Test
    fun laInterpolacionPasaPorLasMuestrasYDaLaVueltaSinSalto() {
        val m = floatArrayOf(0f, 5f, -3f, 8f, 2f)
        for (i in m.indices) assertEquals(m[i], TablaDeBaile.interpolar(m, i.toFloat()), 1e-5f)
        assertEquals(m[1], TablaDeBaile.interpolar(m, 6f), 1e-5f)
        assertEquals(m[4], TablaDeBaile.interpolar(m, -1f), 1e-5f)
        assertEquals(TablaDeBaile.interpolar(m, 4.999f), TablaDeBaile.interpolar(m, 5.001f), 0.05f)
        val cte = floatArrayOf(3f, 3f, 3f)
        assertEquals(3f, TablaDeBaile.interpolar(cte, 1.37f), 1e-5f)
        val d = TablaDeBaile.decodificar("1,-2.5,0")
        assertEquals(3, d.size)
        assertEquals(-2.5f, d[1], 0f)
    }

    @Test
    fun laTablaSiguePegadaALaReferenciaEnLosInstantesDeMuestra() {
        val salsa = BaileDeMirix.tablas[BaileDeMirix.SALSA]
        assertEquals(-38f, salsa.valor(CanalesDeMirix.LX, 0f), 0.01f)
        assertEquals(392f, salsa.valor(CanalesDeMirix.LY, 0f), 0.01f)
        val pose = PoseDeMirix()
        salsa.rellenar(pose, 1.58f)
        assertEquals(BaileDeMirix.tablas[BaileDeMirix.SALSA].valor(CanalesDeMirix.H, 1.58f), pose.v[CanalesDeMirix.H], 1e-5f)
        assertEquals(DibujoDeMirix.FELIZ, pose.cara)
        assertEquals(DibujoDeMirix.ABIERTA, pose.manoIzquierda)
        assertFalse(pose.detras)
        val calma = PoseDeMirix()
        BaileDeMirix.tablas[BaileDeMirix.CALMA].rellenar(calma, 1.5f)
        assertTrue(calma.detras)
        assertEquals(DibujoDeMirix.CALMA, calma.cara)
    }

    @Test
    fun elBailarinCambiaDeBaileSinCortesEnMediosSegundo() {
        val b = BailarinDeMirix()
        val dt = 1f / 60f
        for (i in 0 until 90) b.avanzar(dt, BaileDeMirix.CALMA, 0f)
        assertEquals(1f, b.mezcla, 0f)
        val previa = FloatArray(CanalesDeMirix.CANTIDAD)
        for (i in previa.indices) previa[i] = b.pose.v[i]
        var maximoSalto = 0f
        var cuadros = 0
        b.avanzar(dt, BaileDeMirix.ELECTRO, 120f)
        assertTrue(b.mezcla > 0f && b.mezcla < 0.1f)
        while (b.mezcla < 1f) {
            for (i in previa.indices) {
                val salto = abs(b.pose.v[i] - previa[i])
                val rango = if (i == CanalesDeMirix.LX || i == CanalesDeMirix.RX) 120f else 60f
                maximoSalto = max(maximoSalto, salto / rango)
                previa[i] = b.pose.v[i]
            }
            b.avanzar(dt, BaileDeMirix.ELECTRO, 120f)
            cuadros++
            assertTrue(cuadros < 100)
        }
        assertEquals(BaileDeMirix.SEGUNDOS_DE_MEZCLA, cuadros * dt, 0.05f)
        assertTrue("salto $maximoSalto", maximoSalto < 0.2f)
        assertEquals(BaileDeMirix.ELECTRO, b.baile)
    }

    @Test
    fun siSeCambiaDeBaileEnMitadDeLaMezclaNoHaySalto() {
        val b = BailarinDeMirix()
        val dt = 1f / 60f
        for (i in 0 until 30) b.avanzar(dt, BaileDeMirix.SALSA, 90f)
        for (i in 0 until 10) b.avanzar(dt, BaileDeMirix.ELECTRO, 120f)
        val antes = FloatArray(CanalesDeMirix.CANTIDAD) { b.pose.v[it] }
        b.avanzar(dt, BaileDeMirix.CALMA, 70f)
        for (i in antes.indices) assertTrue("canal $i", abs(b.pose.v[i] - antes[i]) < 12f)
        assertEquals(BaileDeMirix.CALMA, b.baile)
        for (i in 0 until 60) b.avanzar(dt, BaileDeMirix.CALMA, 70f)
        assertEquals(1f, b.mezcla, 0f)
    }

    @Test
    fun laVelocidadDelBailarinSeAcercaSinSaltos() {
        val b = BailarinDeMirix()
        val dt = 1f / 60f
        b.avanzar(dt, BaileDeMirix.ELECTRO, 120f)
        assertEquals(1f, b.velocidad, 1e-4f)
        var antes = b.velocidad
        for (i in 0 until 600) {
            b.avanzar(dt, BaileDeMirix.ELECTRO, 140f)
            assertTrue(b.velocidad >= antes - 1e-6f)
            assertTrue(b.velocidad - antes < 0.01f)
            antes = b.velocidad
        }
        assertEquals(140f / 120f, b.velocidad, 0.01f)
        b.avanzar(10f, BaileDeMirix.ELECTRO, 140f)
        assertTrue(b.segundosDelBaile(BaileDeMirix.ELECTRO) < BaileDeMirix.tablas[BaileDeMirix.ELECTRO].periodo)
    }

    @Test
    fun sinAnimacionesSeVeUnaPoseQuieta() {
        val b = BailarinDeMirix(true)
        b.avanzar(0.016f, BaileDeMirix.SALSA, 90f)
        val a = FloatArray(CanalesDeMirix.CANTIDAD) { b.pose.v[it] }
        for (i in 0 until 200) b.avanzar(0.016f, BaileDeMirix.SALSA, 150f)
        for (i in a.indices) assertEquals(a[i], b.pose.v[i], 0f)
        assertEquals(1f, b.mezcla, 0f)
        b.avanzar(0.016f, BaileDeMirix.CALMA, 0f)
        assertEquals(BaileDeMirix.CALMA, b.baile)
        assertTrue(b.pose.detras)
        assertEquals(1f, b.mezcla, 0f)
    }

    @Test
    fun laCancionQueSuenaSeBuscaPorClaveYDuracion() {
        val h = longArrayOf(5L, 7L, 9L)
        val d = intArrayOf(200000, 180000, 181000)
        assertEquals(1, BaileDeMirix.indiceSonando(h, d, 3, 7L, 180500, true, 2000L))
        assertEquals(-1, BaileDeMirix.indiceSonando(h, d, 3, 7L, 180500, false, 2000L))
        assertEquals(-1, BaileDeMirix.indiceSonando(h, d, 3, 7L, 190000, true, 2000L))
        assertEquals(-1, BaileDeMirix.indiceSonando(h, d, 3, 11L, 180000, true, 2000L))
        assertEquals(-1, BaileDeMirix.indiceSonando(h, d, 0, 7L, 180000, true, 2000L))
    }

    @Test
    fun laInstantaneaGuardaLosPulsosPorMinuto() {
        val s = InstantaneaDeCanciones.crear(arrayOf("a", "b"), arrayOf("x", "y"), longArrayOf(0L, 0L), 0L, periodos = floatArrayOf(500f, 0f))
        assertEquals(120f, s.pulsosPorMinuto(0), 0.01f)
        assertEquals(0f, s.pulsosPorMinuto(1), 0f)
        assertEquals(0f, s.pulsosPorMinuto(7), 0f)
        assertEquals(0f, InstantaneaDeCanciones.VACIA.pulsosPorMinuto(0), 0f)
    }

    private fun menu(ancho: Float, alto: Float, d: Float, margen: Float, factor: Float, info: Boolean, act: Boolean): Pair<DisposicionDelMenu, RutaDeToques> {
        val lay = DisposicionDelMenu()
        val ruta = RutaDeToques()
        ruta.configurarPanel(ancho, alto, margen, 0f, d)
        lay.configurar(ancho, alto, d, margen, 0f, margen, ruta.panelIzquierda, ruta.panelAbajo, 0.7f * 46f * d, 0.7f * 24f * d, 0.7f * 16f * d, 224f / 384f)
        for (s in 0 until DisposicionDelMenu.CANTIDAD) lay.natural[s] = factor * lay.maximoDeTexto(s)
        lay.hayInfo = info
        lay.hayActualizacion = act
        lay.principal()
        return Pair(lay, ruta)
    }

    @Test
    fun elBailarinNuncaTapaLosBotonesEnNingunaPantalla() {
        val mirix = DisposicionDeMirix()
        var visibles = 0
        var total = 0
        val relaciones = floatArrayOf(1.33f, 1.5f, 1.7f, 1.78f, 1.9f, 2.0f, 2.17f, 2.22f, 2.4f, 2.6f, 3.0f)
        for (r in relaciones) for (dp in floatArrayOf(320f, 360f, 411f, 440f)) for (d in floatArrayOf(2f, 2.625f, 3f)) for (mm in floatArrayOf(0f, 48f)) for (f in floatArrayOf(0.1f, 0.3f, 0.6f, 1f)) for (info in booleanArrayOf(false, true)) for (act in booleanArrayOf(false, true)) {
            val alto = dp * d
            val ancho = alto * r
            val margen = mm * d
            val (lay, ruta) = menu(ancho, alto, d, margen, f, info, act)
            mirix.calcular(lay, margen, ruta.panelIzquierda, ruta.panelAbajo)
            total++
            if (!mirix.visible) continue
            visibles++
            val etiqueta = "r$r dp$dp d$d m$mm f$f i$info a$act"
            assertTrue(etiqueta, mirix.escala > 0f)
            assertTrue("$etiqueta izq ${mirix.izquierda}", mirix.izquierda >= margen - 0.01f)
            assertTrue(etiqueta, mirix.derecha <= ancho / 2f)
            assertTrue("$etiqueta arriba ${mirix.arriba} de $alto", mirix.arriba <= alto && mirix.sueloY >= 0f)
            assertTrue(etiqueta, mirix.sueloX0 >= mirix.izquierda - 0.01f && mirix.sueloX1 <= mirix.derecha + 0.01f)
            assertTrue(etiqueta, mirix.origenX > mirix.izquierda && mirix.origenX < mirix.derecha)
            for (s in DisposicionDelMenu.PRIMERO_DE_PRINCIPAL..DisposicionDelMenu.ULTIMO_DE_PRINCIPAL) {
                if (!lay.visible[s] || lay.x1[s] - lay.x0[s] < 1f) continue
                val solapa = lay.x0[s] < mirix.derecha && lay.x1[s] > mirix.izquierda && lay.y0[s] < mirix.arriba && lay.y1[s] > mirix.sueloY - 6f
                assertFalse("$etiqueta solapa con $s", solapa)
            }
            assertFalse(etiqueta, ancho > 0f && mirix.derecha > ruta.panelIzquierda && mirix.arriba > ruta.panelAbajo)
        }
        assertTrue("visibles $visibles de $total", visibles > total / 4)
    }

    @Test
    fun enLaPantallaDeReferenciaQuedaDondeSeDiseno() {
        val mirix = DisposicionDeMirix()
        val (lay, ruta) = menu(2400f, 1080f, 2.625f, 0f, 0.1f, false, false)
        lay.natural[DisposicionDelMenu.TITULO] = 500f
        lay.principal()
        mirix.calcular(lay, 0f, ruta.panelIzquierda, ruta.panelAbajo)
        assertTrue(mirix.visible)
        assertEquals(1.36f, mirix.escala, 0.001f)
        assertEquals(330f, mirix.origenX, 0.5f)
        assertEquals(1080f - 988f, mirix.sueloY, 0.5f)
        assertEquals(1080f - 601f, mirix.origenY, 0.6f)
        assertEquals(90f, mirix.sueloX0, 0.5f)
        assertEquals(570f, mirix.sueloX1, 0.5f)
    }

    @Test
    fun enPantallasEstrechasSeEncogeOSeOculta() {
        val mirix = DisposicionDeMirix()
        var encogido = false
        var oculto = false
        for (r in floatArrayOf(1.0f, 1.2f, 1.33f, 1.6f, 1.78f, 2.0f)) {
            val d = 2.625f
            val alto = 400f * d
            val ancho = alto * r
            val (lay, ruta) = menu(ancho, alto, d, 0f, 0.5f, false, false)
            mirix.calcular(lay, 0f, ruta.panelIzquierda, ruta.panelAbajo)
            if (!mirix.visible) oculto = true
            else if (mirix.escala < 1.36f * min(alto / 1080f, ancho / 2400f) - 0.001f) encogido = true
        }
        assertTrue(encogido || oculto)
        val sinDatos = DisposicionDeMirix()
        sinDatos.calcular(DisposicionDelMenu(), 0f, 0f, 0f)
        assertFalse(sinDatos.visible)
    }

    @Test
    fun elDibujoQuedaDentroDeSuCajaYNoSeSaleDeLosNumerosFinitos() {
        val lienzo = LienzoContador()
        val dibujo = DibujoDeMirix(lienzo)
        val pose = PoseDeMirix()
        val escala = 1.36f
        var mayor = 0
        for (b in 0 until BaileDeMirix.CANTIDAD) {
            val tabla = BaileDeMirix.tablas[b]
            var t = 0f
            var cuadro = 0
            while (t < tabla.periodo) {
                tabla.rellenar(pose, t)
                lienzo.reiniciar()
                dibujo.dibujar(pose, cuadro++, 0f, 0f, escala)
                assertTrue(lienzo.finito)
                assertTrue("baile $b t $t x ${lienzo.minX}..${lienzo.maxX}", lienzo.minX >= -DisposicionDeMirix.EXTENSION_IZQUIERDA - 5f && lienzo.maxX <= DisposicionDeMirix.EXTENSION_DERECHA + 5f)
                assertTrue("baile $b t $t y ${lienzo.minY}..${lienzo.maxY}", lienzo.maxY <= DisposicionDeMirix.ALTO_SOBRE_SUELO * 1f - DisposicionDeMirix.SUELO_LOCAL * escala + 5f)
                assertTrue("baile $b t $t y ${lienzo.minY}", lienzo.minY >= -DisposicionDeMirix.SUELO_LOCAL * escala - 25f)
                mayor = max(mayor, lienzo.triangulos)
                t += 0.1f
            }
        }
        assertTrue("triangulos $mayor", mayor in 500..8000)
    }

    @Test
    fun dibujarNoPideMemoriaPorCuadro() {
        val lienzo = LienzoMudo()
        val dibujo = DibujoDeMirix(lienzo)
        val pose = PoseDeMirix()
        val bailarin = BailarinDeMirix()
        val r = Runtime.getRuntime()
        var mejor = Long.MAX_VALUE
        var f = 0
        val cuadro = { i: Int ->
            bailarin.avanzar(1f / 60f, (i / 300) % 3, 100f)
            pose.copiarDe(bailarin.pose)
            dibujo.dibujar(pose, BaileDeMirix.cuadroDeLapiz(i / 60f), 100f, 100f, 1f)
        }
        while (f < 2000) cuadro(f++)
        for (intento in 0 until 6) {
            val antes = r.totalMemory() - r.freeMemory()
            for (i in 0 until 3000) cuadro(f++)
            val despues = r.totalMemory() - r.freeMemory()
            if (despues >= antes) mejor = min(mejor, despues - antes)
        }
        assertTrue("bytes en 3000 cuadros = $mejor", mejor <= 400_000L)
    }

    @Test
    fun sinMusicaAburridaYAlEmpezarReaccionaYLuegoBaila() {
        val b = BailarinDeMirix()
        val dt = 1f / 60f
        for (i in 0 until 120) b.avanzar(dt, BaileDeMirix.ELECTRO, 120f, false)
        assertEquals(BaileDeMirix.ABURRIDA, b.baile)
        assertEquals(DibujoDeMirix.ABURRIDA, b.pose.cara)
        val antes = FloatArray(CanalesDeMirix.CANTIDAD) { b.pose.v[it] }
        b.avanzar(dt, BaileDeMirix.ELECTRO, 120f, true)
        assertEquals(BaileDeMirix.REACCION, b.baile)
        for (c in 0..CanalesDeMirix.WD) assertEquals("canal $c", antes[c], b.pose.v[c], 1.5f)
        var t = 0f
        var viSorpresa = false
        while (b.baile == BaileDeMirix.REACCION) {
            val previa = FloatArray(CanalesDeMirix.CANTIDAD) { b.pose.v[it] }
            b.avanzar(dt, BaileDeMirix.ELECTRO, 120f, true)
            for (c in 0..CanalesDeMirix.WD) assertTrue("canal $c t $t", abs(b.pose.v[c] - previa[c]) < 25f)
            if (b.pose.cara == DibujoDeMirix.SORPRENDIDA) viSorpresa = true
            t += dt
            assertTrue(t < 5f)
        }
        assertTrue(viSorpresa)
        assertEquals(BaileDeMirix.SEGUNDOS_DE_REACCION, t, 0.1f)
        assertEquals(BaileDeMirix.ELECTRO, b.baile)
        var n = 0
        while (b.mezcla < 1f) {
            b.avanzar(dt, BaileDeMirix.ELECTRO, 120f, true)
            n++
        }
        assertEquals(BaileDeMirix.SEGUNDOS_DE_MEZCLA_LARGA, n * dt, 0.06f)
    }

    @Test
    fun alCallarLaMusicaVuelveAburrirseConMezclaLarga() {
        val b = BailarinDeMirix()
        val dt = 1f / 60f
        b.avanzar(dt, BaileDeMirix.SALSA, 90f, false)
        for (i in 0 until 60) b.avanzar(dt, BaileDeMirix.SALSA, 90f, true)
        assertEquals(BaileDeMirix.REACCION, b.baile)
        b.avanzar(dt, BaileDeMirix.SALSA, 90f, false)
        assertEquals(BaileDeMirix.ABURRIDA, b.baile)
        var n = 0
        while (b.mezcla < 1f) {
            b.avanzar(dt, BaileDeMirix.SALSA, 90f, false)
            n++
        }
        assertEquals(0.6f, n * dt, 0.06f)
        for (i in 0 until 400) b.avanzar(dt, BaileDeMirix.SALSA, 90f, true)
        assertEquals(BaileDeMirix.SALSA, b.baile)
        b.avanzar(dt, BaileDeMirix.SALSA, 90f, false)
        assertEquals(BaileDeMirix.ABURRIDA, b.baile)
        assertEquals(0f, b.mezcla, 0.05f)
    }

    @Test
    fun laReaccionNoSeSalePorElFinalDeLaTabla() {
        val r = BaileDeMirix.tablas[BaileDeMirix.REACCION]
        assertEquals(r.valor(CanalesDeMirix.H, 2.95f), r.valor(CanalesDeMirix.H, 10f), 0.5f)
        assertEquals(r.valor(CanalesDeMirix.H, 0f), r.valor(CanalesDeMirix.H, -3f), 1e-4f)
        val p = PoseDeMirix()
        r.rellenar(p, 1f)
        assertEquals(DibujoDeMirix.SORPRENDIDA, p.cara)
    }

    @Test
    fun elLapizRetiembla7ycincoVecesPorSegundo() {
        assertEquals(0, BaileDeMirix.cuadroDeLapiz(0f))
        assertEquals(0, BaileDeMirix.cuadroDeLapiz(0.13f))
        assertEquals(1, BaileDeMirix.cuadroDeLapiz(0.14f))
        assertEquals(7, BaileDeMirix.cuadroDeLapiz(1f))
        assertEquals(0, BaileDeMirix.cuadroDeLapiz(-3f))
    }
}
