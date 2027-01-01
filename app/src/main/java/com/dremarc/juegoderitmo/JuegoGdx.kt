package com.dremarc.juegoderitmo

import com.badlogic.gdx.ApplicationListener
import com.badlogic.gdx.Gdx
import com.badlogic.gdx.Input
import com.badlogic.gdx.InputAdapter
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.OrthographicCamera
import com.badlogic.gdx.graphics.Pixmap
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.g2d.BitmapFont
import com.badlogic.gdx.graphics.g2d.GlyphLayout
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.g2d.TextureRegion
import com.badlogic.gdx.graphics.glutils.PixmapTextureData
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.badlogic.gdx.graphics.g2d.freetype.FreeTypeFontGenerator
import com.badlogic.gdx.utils.Align
import com.badlogic.gdx.utils.TimeUtils
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

class JuegoGdx(
    private val puente: PuenteConLaApp,
    private val oido: FuenteDeAudio,
    private val hayMusica: () -> Boolean,
    private val volumen: () -> Int,
) : ApplicationListener {

    private lateinit var camara: OrthographicCamera
    private val zoomAlRitmo = ZoomAlRitmo()
    private var zoomDelCuadro = 1f
    private var segundosDelResultadoDeCalibracion = 0f
    private var segundosDelAvisoDeAudio = 0f
    private var segundosDelAvisoDeSilencio = 0f
    private val textoDelAvisoDeAudio = TextoEnCache()
    private val lay = DisposicionDelMenu()
    private val layM = DisposicionDelManual()
    private val navegacionDelManual = NavegacionDelManual(ContenidoDelManual.paginas.size)
    private val dibujosDelManual = DibujosDelManual()
    private val cachesDelManual = Array(DisposicionDelManual.CANTIDAD) { TextoEnCache() }
    private var textoDelContadorDelManual = ""
    private var paginaDelContadorDelManual = -1
    private var dedoDelManual = -1
    private var xInicialDelManual = 0f
    private var yInicialDelManual = 0f
    private var rLapiz = 1f
    private var gLapiz = 1f
    private var bLapiz = 1f
    private var aLapiz = 1f
    private var dLapiz = 1f
    private var grosorDeLapiz = 2f
    private val medidorDelManual = object : MedidorDeTexto {
        override fun ancho(texto: String, nivel: Int): Float {
            medida.setText(if (nivel == DisposicionDelManual.NIVEL_TITULO) fuenteTitulo else if (nivel == DisposicionDelManual.NIVEL_CUERPO) fuenteCuerpo else fuentePequena, texto)
            return medida.width
        }
    }
    private val lapizDelManual = object : LapizDelManual {
        override fun color(c: Int) {
            val k = COLORES_DEL_MANUAL[c]
            rLapiz = k[0]
            gLapiz = k[1]
            bLapiz = k[2]
            formas.setColor(rLapiz, gLapiz, bLapiz, aLapiz)
        }

        override fun linea(xa: Float, ya: Float, xb: Float, yb: Float, semilla: Int) {
            ladoAMano(xa, ya, xb, yb, semilla, grosorDeLapiz, dLapiz)
        }

        override fun elipse(cx: Float, cy: Float, rx: Float, ry: Float, semilla: Int, progreso: Float) {
            elipseAMano(cx, cy, rx, ry, semilla, rLapiz, gLapiz, bLapiz, aLapiz, dLapiz, progreso)
        }

        override fun disco(cx: Float, cy: Float, r: Float) {
            formas.setColor(rLapiz, gLapiz, bLapiz, aLapiz)
            formas.circle(cx, cy, r, 10)
        }
    }
    private val textoDelSlot = Array(DisposicionDelMenu.CANTIDAD) { "" }
    private val fuenteDelSlot = arrayOfNulls<BitmapFont>(DisposicionDelMenu.CANTIDAD)
    private val cachesDelSlot = Array(DisposicionDelMenu.CANTIDAD) { TextoEnCache() }
    private val anchoPorTextoPequena = HashMap<String, Float>()
    private val botonFila = BooleanArray(MAXIMO_DE_BOTONES)
    private val botonFuente = arrayOfNulls<BitmapFont>(MAXIMO_DE_BOTONES)
    private val cachesDelBoton = Array(MAXIMO_DE_BOTONES) { TextoEnCache() }
    private var atenuacionDelMenu = 1f
    private lateinit var simbolo: Texture
    private val ocupadoDelSlot = BooleanArray(DisposicionDelMenu.CANTIDAD)
    private var infoEsVivo = false
    private var textoDeAyudaDeActualizacion = ""
    private var avisoDelMenuVerde = false
    private var textoDelAvisoDelMenu = ""
    private val barras = BarrasDeEcualizador(CANTIDAD_DE_BARRAS)
    private val nivelesDeBarras = FloatArray(3)
    private val espectroDeBarras = FloatArray(DetectorDeGolpes.PUNTOS_DE_ESPECTRO)
    private val nivelesDelZoom = FloatArray(3)
    private lateinit var formas: ShapeRenderer
    private lateinit var pintorDeOrbes: PintorDeOrbes
    private var zen = false
    private lateinit var lote: SpriteBatch
    private lateinit var fuenteTitulo: BitmapFont
    private lateinit var fuenteCuerpo: BitmapFont
    private lateinit var fuentePequena: BitmapFont
    private val medida = GlyphLayout()
    private val menu = EstadoDeMenu()
    private lateinit var pixmapDelBrillo: Pixmap
    private lateinit var brillo: Texture
    private lateinit var ciclo: CicloDelMundo
    private lateinit var partida: Partida
    private val particulas = Particulas()
    private val calidad = CalidadAdaptativa()
    private var nivelDeCalidad = 0
    private val textoDelAviso = TextoEnCache()
    private val textoDelGesto = TextoEnCache()
    private val subtextoDelGesto = TextoEnCache()
    private val pistas = PistasDeModo(puente)
    private val duracionDeAvisos = DuracionDeAvisos()
    private val records = RecordsDeCanciones(
        object : AlmacenDeRecords {
            override fun leer(): String = puente.textoDeRecords

            override fun escribir(texto: String) = puente.guardarRecords(texto)
        },
    )
    private val corridaParaRecord = CorridaParaRecord()
    private val avisoDeFinDeCancion = AvisoDeFinDeCancion()
    private val pideRepetir = PideRepetir()
    private val textoDeRepetir = TextoEnCache()
    private var tituloParaRecord = ""
    private var grupoSonando = GrupoDeRitmo.SIN_DATOS
    private var textoDelFinalDeLaCancion = ""
    private var textoDelFinalDePuntos = ""
    private var textoDelTotal = ""
    private var segundosParaLeerMemoria = 0f
    private var identificadaParaRecord = false
    private var claveParaRecord = 0L
    private var duracionParaRecord = 0
    private var recordSuperado = false
    private var textoDeRecord = ""
    private var textoDeRecordNuevo = ""
    private val textoDeRecordEnCache = TextoEnCache()
    private val textoDeRecordNuevoEnCache = TextoEnCache()
    private val columnaDeAvisos = ColumnaDeAvisos()
    private val textoDelAvisoLateral = TextoEnCache()
    private val textoDeMemoriaEnCache = TextoEnCache()
    private val textoDeCalibracionTitulo = TextoEnCache()
    private val textoDeCalibracionAyuda = TextoEnCache()
    private val textoDeCalibracionMotivo = TextoEnCache()
    private val textoDePuntosEnCache = TextoEnCache()
    private val textoDeRachaEnCache = TextoEnCache()
    private val textoDeNotasEnCache = TextoEnCache()
    private val textoDeReflejoEnCache = TextoEnCache()
    private val textoDeVidaEnCache = TextoEnCache()
    private val textoDeLaPosicionEnCache = TextoEnCache()
    private val textoDeLaCancionEnCache = TextoEnCache()
    private val textosDelGrado = Array(RutaDeToques.CARRILES) { TextoEnCache() }
    private val textosDeBono = Array(RutaDeToques.CARRILES) { TextoEnCache() }
    private var anchoDeLaPosicion = 0f
    private val brilloX = FloatArray(MAXIMO_DE_BRILLOS)
    private val brilloY = FloatArray(MAXIMO_DE_BRILLOS)
    private val brilloAncho = FloatArray(MAXIMO_DE_BRILLOS)
    private val brilloAlto = FloatArray(MAXIMO_DE_BRILLOS)
    private val brilloColor = Array(MAXIMO_DE_BRILLOS) { FloatArray(4) }
    private val brilloEsDestello = BooleanArray(MAXIMO_DE_BRILLOS)
    private var cantidadDeBrillos = 0
    private val verticesDelPoligonoX = FloatArray(Partida.MAXIMO_DE_VERTICES + 1)
    private val verticesDelPoligonoY = FloatArray(Partida.MAXIMO_DE_VERTICES + 1)
    private var verticesX = FloatArray(64)
    private var verticesY = FloatArray(64)
    private val cosenosDeLaElipse = FloatArray(TrazoAMano.PUNTOS + 1) { cos(INICIO_DEL_TRAZO + it.toFloat() / TrazoAMano.PUNTOS * (2f * PI.toFloat() + TrazoAMano.SOLAPE_EN_RADIANES)) }
    private val senosDeLaElipse = FloatArray(TrazoAMano.PUNTOS + 1) { sin(INICIO_DEL_TRAZO + it.toFloat() / TrazoAMano.PUNTOS * (2f * PI.toFloat() + TrazoAMano.SOLAPE_EN_RADIANES)) }
    private var cosenosDelOrbe = FloatArray(0)
    private var senosDelOrbe = FloatArray(0)

    private var ancho = 1f
    private var alto = 1f

    @Volatile private var margenIzquierdo = 0f
    @Volatile private var margenDerecho = 0f
    @Volatile private var margenSuperior = 0f

    private var cosenos = Array(0) { FloatArray(0) }
    private var senos = Array(0) { FloatArray(0) }
    private val cosenosDelCirculo = FloatArray(PUNTOS_DEL_CIRCULO + 1) { cos(2 * PI * it / PUNTOS_DEL_CIRCULO).toFloat() }
    private val senosDelCirculo = FloatArray(PUNTOS_DEL_CIRCULO + 1) { sin(2 * PI * it / PUNTOS_DEL_CIRCULO).toFloat() }

    private var px = 0f
    private var py = 0f
    private var pesc = 1f

    private var primerResume = true
    private val ruta = RutaDeToques()
    private val dedoAntes = BooleanArray(MAXIMO_DE_DEDOS)
    private var dedoDeArrastre = -1
    private val centroAux = FloatArray(2)
    private val anilloDelCarril = FloatArray(RutaDeToques.CARRILES)
    private val anilloDeIris = FloatArray(RutaDeToques.CARRILES)
    private val anilloNeutro = FloatArray(RutaDeToques.CARRILES)
    private val colorDeIris = FloatArray(3)
    private val toqueNanos = LongArray(MAXIMO_DE_DEDOS)
    private var marcaDelCuadroNanos = 0L
    private var marcaDelCuadroMs = 0.0
    private val excelenteTiempo = FloatArray(RutaDeToques.CARRILES)
    private val excelenteX = FloatArray(RutaDeToques.CARRILES)
    private var saludAnterior = 1f
    private var vidaBrillo = 0f
    private val teclaPulsada = BooleanArray(RutaDeToques.CARRILES)
    private val cercaniaDeNota = FloatArray(RutaDeToques.CARRILES)
    private val tintesDelPiano = arrayOf(
        floatArrayOf(VERDE_R, VERDE_G, VERDE_B),
        floatArrayOf(0.78f, 0.5f, 1f),
        floatArrayOf(NARANJA_R, NARANJA_G, NARANJA_B),
        floatArrayOf(0.45f, 0.72f, 1f),
    )
    private val tintesEnUso = Array(RutaDeToques.CARRILES) { FloatArray(3) }
    private val esquinasDelCarril = FloatArray(10)
    private var segundosDelAvisoSubiendo = 0f
    private val luzDeTecla = FloatArray(RutaDeToques.CARRILES)
    private val golpeDeTecla = FloatArray(RutaDeToques.CARRILES)
    private val colorDelSemicirculo = FloatArray(3)
    private val cosenosDelSemicirculo = FloatArray(PUNTOS_DEL_SEMICIRCULO + 1) { cos(PI.toFloat() * it / PUNTOS_DEL_SEMICIRCULO) }
    private val senosDelSemicirculo = FloatArray(PUNTOS_DEL_SEMICIRCULO + 1) { sin(PI.toFloat() * it / PUNTOS_DEL_SEMICIRCULO) }
    private var golpeDelSemicirculo = 0f
    private var vivoDelSonido = 0f
    private var tinteDelSemicirculo = 0f
    private val teclaPulsadaAntes = BooleanArray(RutaDeToques.CARRILES)
    private val dibujosDeObstaculos by lazy { Array(6) { Dibujos.de("obstacle_${it + 1}") } }
    private val dibujosDeSeguidores by lazy { arrayOf(Dibujos.de("homing_fish"), Dibujos.de("homing_dart"), Dibujos.de("homing_triangle")) }
    private val arbitro = ArbitroDeGestos(MAXIMO_DE_DEDOS)
    private val xPrevioDelDedo = FloatArray(MAXIMO_DE_DEDOS)
    private val yPrevioDelDedo = FloatArray(MAXIMO_DE_DEDOS)
    private val tinteDeCarril = arrayOf(
        floatArrayOf(VERDE_R, VERDE_G, VERDE_B),
        floatArrayOf(CIAN_R, CIAN_G, CIAN_B),
        floatArrayOf(VIOLETA_R, VIOLETA_G, VIOLETA_B),
        floatArrayOf(1f, 0.8f, 0.3f),
    )
    private val rastro = FloatArray(PUNTOS_DEL_RASTRO)
    private var rastroListo = 0
    private var anguloDeLaOla = 0f
    private var relojDelRastro = 0f
    private var aperturaDeLaCapa = 0f
    private val figuraX = FloatArray(FiguraDelMonigote.PUNTOS_DE_LA_CAPA)
    private val figuraY = FloatArray(FiguraDelMonigote.PUNTOS_DE_LA_CAPA)
    private lateinit var destello: Texture
    private lateinit var pixmapDelDestello: Pixmap
    private var textoDeNotas = ""
    private var textoDeReflejo = ""
    private var reflejosMostrados = 0
    private var columnaFijaDeRacha = 0f
    private var columnaFijaDelPiano = 0f
    private var reloj = 0f
    private val ritmoVisual = RitmoVisual()
    private var tiempoMano = 0f
    private val anim = AnimacionDelMenu()
    private val disposicionDeMirix = DisposicionDeMirix()
    private val bailarinDeMirix = BailarinDeMirix()
    private val lienzoDeMirix = LienzoDeMirixGdx()
    private val dibujoDeMirix = DibujoDeMirix(lienzoDeMirix)
    private val poseDePuntajes = PoseDeMirix()
    private var instantaneaDeMirix: InstantaneaDeCanciones? = null
    private var claveDeMirix = 0L
    private var duracionDeMirix = 0
    private var hayAppDeMirix = false
    private var baileDeMirix = BaileDeMirix.CALMA
    private var pulsosDeMirix = 0f
    private var tiempoDeTrazo = 0f
    private var esperandoLaListaNueva = false
    private val botonSlot = IntArray(MAXIMO_DE_BOTONES)
    private val apretadoDelSlot = FloatArray(DisposicionDelMenu.CANTIDAD)
    private val objetivoDelSlot = FloatArray(DisposicionDelMenu.CANTIDAD)
    private val apretadoPorId = FloatArray(64)
    private val objetivoPorId = FloatArray(64)
    private val franjasDelSimbolo = arrayOfNulls<TextureRegion>(FRANJAS_DEL_SIMBOLO)
    private val nivelesDeLista = FloatArray(3)
    private var amplitud = 1f
    private var apretado = 0f
    private val gradoTexto = Array(RutaDeToques.CARRILES) { "" }
    private val gradoTiempo = FloatArray(RutaDeToques.CARRILES)
    private val gradoX = FloatArray(RutaDeToques.CARRILES)
    private val gradoColor = IntArray(RutaDeToques.CARRILES)
    private val reflejoTiempoDelCarril = FloatArray(RutaDeToques.CARRILES)
    private val reflejoBonoDelCarril = IntArray(RutaDeToques.CARRILES)
    private var notasMostradas = -1
    private var rachaDeNotasMostrada = -1
    private var tocando = false
    private var xPrevio = 0f
    private var yPrevio = 0f
    private var objetivoDelDedo = 0.5f

    private val botonId = IntArray(MAXIMO_DE_BOTONES)
    private val botonX = FloatArray(MAXIMO_DE_BOTONES)
    private val botonY = FloatArray(MAXIMO_DE_BOTONES)
    private val botonRx = FloatArray(MAXIMO_DE_BOTONES)
    private val botonRy = FloatArray(MAXIMO_DE_BOTONES)
    private val botonTexto = Array(MAXIMO_DE_BOTONES) { "" }
    private val botonGrande = BooleanArray(MAXIMO_DE_BOTONES)
    private val botonAnchoDeTexto = FloatArray(MAXIMO_DE_BOTONES)
    private val botonAltoDeTexto = FloatArray(MAXIMO_DE_BOTONES)
    private val botonOcupado = BooleanArray(MAXIMO_DE_BOTONES)
    private var cantidadDeBotones = 0
    private val anchoPorTexto = HashMap<String, Float>()
    private val anchoPorTextoGrande = HashMap<String, Float>()
    private var textoDeVersion = ""
    private var estadoMostrado: EstadoDeActualizacion? = null
    private var textoDeEstado = ""
    private var calibracionActiva = false
    private var retrasoDeCalibracionMostrado = Int.MIN_VALUE
    private var textoDelRetraso = ""

    private var faseAnterior = FaseDePartida.CALMA
    private var esquivadasMostradas = -1
    private var rachaMostrada = -1
    private var multiplicadorMostrado = 1
    private var textoDeRacha = ""
    private var textoDePuntos = ""
    private var puntosMostrados = -1
    private var segundoDeLaFicha = -1L
    private var tituloDeLaFicha = ""
    private var grupoDeLaFicha = GrupoDeRitmo.SIN_DATOS
    private var textoDeLaPosicion = ""
    private var textoDeLaCancion = ""
    private val lineaDeCaptura = LineaDeCaptura()
    private val appDeLaFila = AppDeLaFila()
    private val ritmoDeLaLinea = RitmoDeMuestreo(0.25f)
    private val textoDeCapturaDelHud = TextoEnCache()
    private val textoDeEtiquetaDeCancionEnCache = TextoEnCache()
    private val textoDelFinalDeLaCancionEnCache = TextoEnCache()
    private val textoDelFinalDePuntosEnCache = TextoEnCache()
    private val textoDeEtiquetaDelTotalEnCache = TextoEnCache()
    private val textoDelTotalEnCache = TextoEnCache()
    private val textoDelDetalleDelTotalEnCache = TextoEnCache()
    private var segundosParaTextoDePuntos = 0f
    private var textoFinal = ""
    private var listaAbierta = false
    private var atrasCapturado = false
    private val textoCentralDeLaLista = TextoEnCache()
    private val titulosDeLaLista = Array(FILAS_EN_CACHE) { TextoEnCache() }
    private val artistasDeLaLista = Array(FILAS_EN_CACHE) { TextoEnCache() }
    private val ordenDeLaLista = OrdenDeLaLista()
    private val filtroDeRitmo = FiltroDeRitmo()
    private var filasMostradas = 0
    private var filtroCacheado = -1
    private var selectorDeCaducidad: SelectorDeCaducidad? = null
    private val confirmacionDeBorrado = ConfirmacionDeBorrado()
    private val textoDeLaCajaTitulo = TextoEnCache()
    private val textosDeLaCajaModo = Array(DisposicionDeLaLista.MODOS_DE_LA_CAJA) { TextoEnCache() }
    private val textoDeLaCajaRecord = TextoEnCache()
    private val textoDeLaCajaPorcentaje = TextoEnCache()
    private val textoDeLaCajaArtista = TextoEnCache()
    private val textoDeLaCajaPregunta = TextoEnCache()
    private val textoDeLaCajaAviso = TextoEnCache()
    private val textoDeLaCajaBorrar = TextoEnCache()
    private val textoDeLaCajaCancelar = TextoEnCache()
    private val textoDeLaCajaRecapturar = TextoEnCache()
    private val layL = DisposicionDeLaLista()
    private val textoL = Array(DisposicionDeLaLista.CANTIDAD) { "" }
    private val fuenteL = arrayOfNulls<BitmapFont>(DisposicionDeLaLista.CANTIDAD)
    private val cachesL = Array(DisposicionDeLaLista.CANTIDAD) { TextoEnCache() }
    private val pctsDeLaLista = Array(FILAS_EN_CACHE) { TextoEnCache() }
    private val vecesDeLaLista = Array(FILAS_EN_CACHE) { TextoEnCache() }
    private val recordsDeLaLista = Array(FILAS_EN_CACHE) { TextoEnCache() }
    private val modosDeLaLista = Array(FILAS_EN_CACHE) { TextoEnCache() }
    private var cacheDeInstantanea: InstantaneaDeCanciones? = null
    private var ordenMostrado = IntArray(0)
    private var lineasDeArtista: Array<String> = emptyArray()
    private var textosDePorcentaje: Array<String> = emptyArray()
    private var textosDeVeces: Array<String> = emptyArray()
    private var textosDeRecord: Array<String> = emptyArray()
    private var textosDeModoDeRecord: Array<String> = emptyArray()
    private var recordModo = IntArray(0)
    private var recordPuntos = IntArray(0)
    private var recordRacha = IntArray(0)
    private var textoDelPie = ""
    private var recordsSucios = true
    private val puntajes = ListaDePuntajes(records)
    private val layP = DisposicionDePuntajes()
    private val numerosDePuntajes = Array(FILAS_DE_PUNTAJES_EN_CACHE) { TextoEnCache() }
    private val nombresDePuntajes = Array(FILAS_DE_PUNTAJES_EN_CACHE) { TextoEnCache() }
    private val detallesDePuntajes = Array(FILAS_DE_PUNTAJES_EN_CACHE) { TextoEnCache() }
    private val valoresDePuntajes = Array(FILAS_DE_PUNTAJES_EN_CACHE) { TextoEnCache() }
    private val filtrosDePuntajes = Array(DisposicionDePuntajes.FILTROS) { TextoEnCache() }
    private val tituloDePuntajes = TextoEnCache()
    private val etiquetaDelMejor = TextoEnCache()
    private val valorDelMejor = TextoEnCache()
    private val avisoDePuntajes = TextoEnCache()
    private val selectorDeModo = SelectorDeModo()
    private val laySel = DisposicionDelSelector()
    private val etiquetaDelSelector = TextoEnCache()
    private val nombreDelSelector = TextoEnCache()
    private var desplazamientoDePuntajes = 0f
    private var dedoDePuntajes = -1
    private var yPrevioDePuntajes = 0f
    private var avisoDeLaListaEsAmbar = false
    private var ordenCacheadoPorNombre = false
    private var claveCacheada = 0L
    private var duracionCacheada = -1
    private var aplicacionCacheada = ""
    private var filaSonando = -1
    private var textoDeSonando = ""
    private var filaDelTextoDeSonando = -1
    private val salidaDeRecord = IntArray(3)
    private var cajaFila = -1
    private var cajaPorcentaje = -1
    private var cajaTextoPorcentaje = ""
    private var cajaTextoRecord = ""
    private val cajaTextosDeModo = Array(DisposicionDeLaLista.MODOS_DE_LA_CAJA) { "" }
    private var cajaCantidadDeModos = 0
    private val textosDeBorrar = Array(CaducidadDeCanciones.ETIQUETAS.size) { TextosDeLaLista.borrarDe(it) }
    private var yInicialDeLaLista = 0f
    private var seMovioLaLista = false
    private var desplazamientoDeLaLista = 0f
    private var dedoDeLaLista = -1
    private var yPrevioDeLaLista = 0f
    private var arribaDeLaLista = 0f
    private var abajoDeLaLista = 0f
    private val botonDeVolver = BotonDeVolver()
    private var dedoDelBoton = -1
    private var volverX = 0f
    private var volverY = 0f
    private var volverRx = 0f
    private var volverRy = 0f
    private var anchoDelTextoDeVolver = 0f
    private val textoDeVolverEnCache = TextoEnCache()
    private val botonDeCambiarModo = BotonDeCambiarModo()
    private var dedoDelCambio = -1
    private var cambiarX = 0f
    private var cambiarY = 0f
    private var cambiarRx = 0f
    private var cambiarRy = 0f
    private var fijarX = 0f
    private var fijarY = 0f
    private var fijarRx = 0f
    private val colocacionDeBotones = ColocacionDeBotones()
    private var anchoDelTextoDeCambiar = 0f
    private var anchoDelTextoDeFijar = 0f
    private val textoDeCambiarEnCache = TextoEnCache()
    private val textoDeFijarEnCache = TextoEnCache()

    override fun create() {
        camara = OrthographicCamera()
        formas = ShapeRenderer()
        pintorDeOrbes = PintorDeOrbes(formas) { x, y, w, h, r, g, b, a -> encolarBrillo(false, x, y, w, h, r, g, b, a) }
        lote = SpriteBatch()
        crearFuentes()
        crearBrillo()
        simbolo = Texture(Gdx.files.internal("simbolo.png"))
        simbolo.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear)
        val anchoDeFranja = simbolo.width / FRANJAS_DEL_SIMBOLO
        for (k in 0 until FRANJAS_DEL_SIMBOLO) franjasDelSimbolo[k] = TextureRegion(simbolo, k * anchoDeFranja, 0, anchoDeFranja, simbolo.height)
        anim.reducido = puente.sinAnimaciones
        BaileDeMirix.tablas
        ciclo = CicloDelMundo(oido, hayMusica, volumen)
        ciclo.puente = puente
        partida = ciclo.partida
        zen = Gdx.app.getPreferences(PREFERENCIAS_DEL_JUEGO).getBoolean(CLAVE_DEL_ZEN, false)
        partida.zen = zen
        partida.alCambiarElHistorial = { puente.guardarHistorialDeModos(it) }
        selectorDeModo.ir(Gdx.app.getPreferences(PREFERENCIAS_DEL_JUEGO).getInteger(SelectorDeModo.CLAVE, SelectorDeModo.AL_AZAR))
        partida.entrar(puente.historialDeModos, selectorDeModo.modoElegido)
        records.cargar()
        Gdx.input.inputProcessor = object : InputAdapter() {
            override fun touchDown(screenX: Int, screenY: Int, pointer: Int, button: Int): Boolean {
                if (pointer in 0 until MAXIMO_DE_DEDOS) toqueNanos[pointer] = Gdx.input.currentEventTime
                return false
            }

            override fun keyUp(keycode: Int): Boolean {
                if (keycode != Input.Keys.BACK) return false
                if (calibracionActiva) {
                    partida.cancelarCalibracion()
                    return true
                }
                if (listaAbierta) {
                    cerrarLaLista()
                    return true
                }
                if (menu.enPuntajes) {
                    cerrarPuntajes()
                    return true
                }
                if (menu.enManual) {
                    menu.cerrarManual()
                    dedoDelManual = -1
                    return true
                }
                if (menu.enAjustes) {
                    menu.cerrarAjustes()
                    return true
                }
                return false
            }
        }
        cosenos = Array(Partida.MAXIMO_DE_VERTICES + 1) { n -> FloatArray(n) { cos(-PI / 2 + 2 * PI * it / n).toFloat() } }
        senos = Array(Partida.MAXIMO_DE_VERTICES + 1) { n -> FloatArray(n) { sin(-PI / 2 + 2 * PI * it / n).toFloat() } }
    }

    fun margenes(izquierdo: Float, superior: Float, derecho: Float) {
        margenIzquierdo = izquierdo
        margenSuperior = superior
        margenDerecho = derecho
    }

    private fun crearFuentes() {
        val d = Gdx.graphics.density
        val titulos = FreeTypeFontGenerator(Gdx.files.internal("fuentes/GochiHand-Regular.ttf"))
        fuenteTitulo = generar(titulos, TITULO_SP * d)
        titulos.dispose()
        val cuerpo = FreeTypeFontGenerator(Gdx.files.internal("fuentes/PatrickHand-Regular.ttf"))
        fuenteCuerpo = generar(cuerpo, CUERPO_SP * d)
        fuentePequena = generar(cuerpo, PEQUENO_SP * d)
        cuerpo.dispose()
        columnaFijaDeRacha = 0f
        columnaFijaDelPiano = 0f
        layM.invalidar()
    }

    private fun generar(generador: FreeTypeFontGenerator, pixeles: Float): BitmapFont {
        val parametros = FreeTypeFontGenerator.FreeTypeFontParameter()
        parametros.size = pixeles.roundToInt()
        parametros.characters = FreeTypeFontGenerator.DEFAULT_CHARS + CARACTERES_EXTRA
        parametros.minFilter = Texture.TextureFilter.Linear
        parametros.magFilter = Texture.TextureFilter.Linear
        parametros.hinting = FreeTypeFontGenerator.Hinting.Slight
        parametros.kerning = true
        return generador.generateFont(parametros)
    }

    private fun crearBrillo() {
        val lado = 64
        pixmapDelBrillo = Pixmap(lado, lado, Pixmap.Format.RGBA8888)
        pixmapDelBrillo.setBlending(Pixmap.Blending.None)
        val centro = (lado - 1) / 2f
        for (y in 0 until lado) for (x in 0 until lado) {
            val d = min(1f, sqrt((x - centro) * (x - centro) + (y - centro) * (y - centro)) / centro)
            val a = NITIDEZ_DEL_BRILLO * (1f - d) * (1f - d) * (1f - d)
            pixmapDelBrillo.drawPixel(x, y, Color.rgba8888(1f, 1f, 1f, a))
        }
        brillo = Texture(PixmapTextureData(pixmapDelBrillo, null, false, false, true))
        brillo.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear)

        pixmapDelDestello = Pixmap(lado, lado, Pixmap.Format.RGBA8888)
        pixmapDelDestello.setBlending(Pixmap.Blending.None)
        for (y in 0 until lado) for (x in 0 until lado) {
            val nx = (x - centro) / centro
            val ny = (y - centro) / centro
            val r = min(1f, sqrt(nx * nx + ny * ny))
            val nucleo = (1f - r) * (1f - r)
            val cruz = max(
                kotlin.math.exp(-nx * nx * 60f) * max(0f, 1f - abs(ny)),
                kotlin.math.exp(-ny * ny * 60f) * max(0f, 1f - abs(nx)),
            )
            val a = NITIDEZ_DEL_DESTELLO * min(1f, nucleo + 0.85f * cruz * (1f - 0.3f * r))
            pixmapDelDestello.drawPixel(x, y, Color.rgba8888(1f, 1f, 1f, a))
        }
        destello = Texture(PixmapTextureData(pixmapDelDestello, null, false, false, true))
        destello.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear)
    }

    override fun resize(width: Int, height: Int) {
        ancho = width.toFloat()
        alto = height.toFloat()
        camara.setToOrtho(false, ancho, alto)
        camara.update()
        formas.projectionMatrix = camara.combined
        lote.projectionMatrix = camara.combined
    }

    override fun render() {
        val nanosDelCuadro = TimeUtils.nanoTime()
        nivelDeCalidad = calidad.avanzar(Gdx.graphics.deltaTime)
        val segundos = min(Gdx.graphics.deltaTime, 0.1f)
        menu.avanzar(segundos, partida.fase)
        atenuacionDelMenu = if (menu.pantalla == Pantalla.MENU || menu.pantalla == Pantalla.SALIENDO) 1f - (1f - ALFA_DEL_FONDO_EN_EL_MENU) * menu.visibilidad else 1f
        ciclo.jugando = menu.jugando
        partida.aspecto = ancho / alto
        partida.retrasoMs = puente.latenciaDeSalidaMs.toDouble()
        reloj += segundos
        tiempoMano += segundos
        if (tiempoMano > 4096f) tiempoMano -= 4096f
        amplitud = 1f + 0.6f * ciclo.mundo.pulso
        apretado = max(0f, apretado - segundos / 0.3f)
        for (c in 0 until RutaDeToques.CARRILES) {
            anilloDelCarril[c] = max(0f, anilloDelCarril[c] - segundos / ANILLO_SEGUNDOS)
            anilloDeIris[c] = max(0f, anilloDeIris[c] - segundos / ANILLO_SEGUNDOS)
            anilloNeutro[c] = max(0f, anilloNeutro[c] - segundos / ANILLO_SEGUNDOS)
            gradoTiempo[c] = max(0f, gradoTiempo[c] - segundos)
            excelenteTiempo[c] = max(0f, excelenteTiempo[c] - segundos)
        }
        vidaBrillo = max(0f, vidaBrillo - segundos / VIDA_BRILLO_SEGUNDOS)
        for (c in 0 until RutaDeToques.CARRILES) reflejoTiempoDelCarril[c] = max(0f, reflejoTiempoDelCarril[c] - segundos)
        val estadoDeCalibracion = partida.estadoDeCalibracion
        calibracionActiva = estadoDeCalibracion != CalibradorDeSincronia.Estado.IDLE
        val atrasHaceFalta = calibracionActiva || listaAbierta || menu.enAjustes || menu.enManual || menu.enPuntajes
        if (atrasHaceFalta != atrasCapturado) {
            atrasCapturado = atrasHaceFalta
            Gdx.input.setCatchKey(Input.Keys.BACK, atrasHaceFalta)
        }
        if (estadoDeCalibracion == CalibradorDeSincronia.Estado.IDLE || estadoDeCalibracion == CalibradorDeSincronia.Estado.COLLECTING) {
            segundosDelResultadoDeCalibracion = 0f
        } else {
            segundosDelResultadoDeCalibracion += segundos
        }
        segundosDelAvisoDeAudio = max(0f, segundosDelAvisoDeAudio - segundos)
        segundosDelAvisoDeSilencio = max(0f, segundosDelAvisoDeSilencio - segundos)
        construirBotones()
        actualizarApretados(segundos)
        actualizarBotonDeVolver(segundos)
        actualizarBotonDeCambiarModo()
        colocarBotonesDelJuego()
        actualizarElPedidoDeRepetir(segundos)
        atenderToques()
        animarTeclas(segundos)
        ciclo.avanzar(segundos, TimeUtils.nanoTime() / 1_000_000.0)
        if (partida.fase != FaseDePartida.CALMA) {
            val memoriaViva = ciclo.memoria
            segundosParaLeerMemoria -= segundos
            if (segundosParaLeerMemoria <= 0f) {
                segundosParaLeerMemoria = 0.25f
                tituloParaRecord = memoriaViva.tituloDeLaCancion
                identificadaParaRecord = tituloParaRecord.isNotEmpty()
                claveParaRecord = memoriaViva.claveSonando
                duracionParaRecord = memoriaViva.duracionSonando
                grupoSonando = memoriaViva.grupoDeRitmo
                val fichaDeFin = if (partida.fase == FaseDePartida.JUGANDO) puente.musicaSonando else null
                if (!zen && fichaDeFin != null) {
                    val clave = fichaDeFin.titulo.hashCode() * 31L + fichaDeFin.artista.hashCode()
                    when (avisoDeFinDeCancion.actualizar(clave, fichaDeFin.duracionMs, fichaDeFin.posicionMs)) {
                        AvisoDeFinDeCancion.FIN -> corridaParaRecord.cerrarCancion(records, partida.puntos)
                        AvisoDeFinDeCancion.REINICIO -> corridaParaRecord.reabrirCancion()
                    }
                    pideRepetir.actualizar(clave, fichaDeFin.duracionMs, fichaDeFin.posicionMs, fichaDeFin.reproduciendo)
                } else {
                    pideRepetir.ocultar()
                }
            }
            if (!zen) {
                corridaParaRecord.avanzar(partida.segundosJugados, identificadaParaRecord, claveParaRecord, duracionParaRecord, partida.modoParaRecord, partida.puntos, max(partida.rachaActual, partida.notas.racha), tituloParaRecord, records)
                if (corridaParaRecord.consumirCierre()) {
                    records.guardar()
                    recordsSucios = true
                }
            }
            if (!zen && partida.fase == FaseDePartida.JUGANDO && corridaParaRecord.superoElRecord(records, partida.puntos)) recordSuperado = true
        }
        avanzarElRitmoVisual(segundos)
        marcaDelCuadroNanos = nanosDelCuadro
        marcaDelCuadroMs = partida.tiempoMs
        reaccionar()
        particulas.avanzar(segundos)
        actualizarRastro(segundos)
        actualizarTextos()

        Gdx.gl.glClearColor(FONDO, FONDO, FONDO, 1f)
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT)
        Gdx.gl.glEnable(GL20.GL_BLEND)

        nivelesDelZoom[0] = partida.nivelGraves
        nivelesDelZoom[1] = ciclo.mundo.alturaMedios
        nivelesDelZoom[2] = partida.nivelAgudos
        actualizarBarras(segundos)
        for (k in 0 until 3) nivelesDeLista[k] = AnimacionDelMenu.suavizarNivel(nivelesDeLista[k], nivelesDeBarras[k].coerceIn(0f, 1f), segundos)
        anim.avanzar(segundos, ciclo.mundo.pulso, (nivelesDeBarras[0] + nivelesDeBarras[1] + nivelesDeBarras[2]) / 3f)
        avanzarAMirix(segundos)
        tiempoDeTrazo = if (menu.pantalla == Pantalla.JUEGO) tiempoMano else AnimacionDelMenu.tiempoDeVariante(anim.variante(reloj))
        val zoom = zoomAlRitmo.avanzar(segundos, ciclo.golpesDeBandaAhora, nivelesDelZoom)
        zoomDelCuadro = zoom
        aplicarZoom(1f)
        dibujarNotas()
        aplicarZoom(zoom)
        cantidadDeBrillos = 0
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE)
        empezarFormas()
        dibujarLineas()
        dibujarRastro()
        dibujarObstaculos()
        dibujarBalasDeLaNave()
        dibujarPistaDelMonigote()
        dibujarPortal()
        dibujarSeguidor()
        dibujarOrbesAtacantes()
        dibujarNotasDeLaCaja()
        dibujarJugador()
        formas.end()
        dibujarBrillos()
        aplicarZoom(1f)
        dibujarPanel()
        dibujarRepetir()
        dibujarMusica()
        dibujarCalibracion()
    }

    private fun actualizarApretados(segundos: Float) {
        java.util.Arrays.fill(objetivoDelSlot, 0f)
        java.util.Arrays.fill(objetivoPorId, 0f)
        if (menu.aceptaToques && !listaAbierta && !menu.enManual && !menu.enPuntajes && !calibracionActiva) {
            for (dedo in 0 until MAXIMO_DE_DEDOS) {
                if (!Gdx.input.isTouched(dedo)) continue
                val x = Gdx.input.getX(dedo).toFloat()
                val y = GeometriaDeBotones.yDePantalla(Gdx.input.getY(dedo), alto)
                for (i in 0 until cantidadDeBotones) {
                    if (botonOcupado[i] || !GeometriaDeBotones.contiene(x, y, botonX[i], botonY[i], botonRx[i], botonRy[i])) continue
                    if (botonSlot[i] >= 0) objetivoDelSlot[botonSlot[i]] = 1f else objetivoPorId[botonId[i] and 63] = 1f
                }
            }
        }
        for (k in apretadoDelSlot.indices) apretadoDelSlot[k] = AnimacionDelMenu.acercar(apretadoDelSlot[k], objetivoDelSlot[k], segundos, 0.05f)
        for (k in apretadoPorId.indices) apretadoPorId[k] = AnimacionDelMenu.acercar(apretadoPorId[k], objetivoPorId[k], segundos, 0.05f)
    }

    private fun avanzarElRitmoVisual(segundos: Float) {
        val predictor = partida.predictor
        val periodo = predictor.periodoMs
        val sonando = ciclo.jugando && partida.segundosSinAudio < RitmoVisual.SEGUNDOS_DE_SILENCIO
        val conocido = periodo > 0.0 && (predictor.confianza >= RitmoVisual.CONFIANZA_MINIMA || partida.ritmoConocido)
        var fraccion = Float.NaN
        if (conocido && sonando && predictor.confianza >= RitmoVisual.CONFIANZA_MINIMA) {
            val t = (partida.tiempoMs - partida.retrasoMs - predictor.faseMs) / periodo
            fraccion = (t - floor(t)).toFloat()
        }
        ritmoVisual.avanzar(segundos, predictor.bpm, conocido, partida.intensidad.valor, sonando, fraccion)
    }

    private fun actualizarBarras(segundos: Float) {
        val mundo = ciclo.mundo
        nivelesDeBarras[0] = mundo.alturaGraves
        nivelesDeBarras[1] = mundo.alturaMedios
        nivelesDeBarras[2] = mundo.alturaAgudos
        val n = min(mundo.puntosDelPoligono, espectroDeBarras.size)
        for (i in 0 until n) espectroDeBarras[i] = ((mundo.radio(i) - RADIO_BASE_DEL_ESPECTRO) / (1f - RADIO_BASE_DEL_ESPECTRO)).coerceIn(0f, 1f)
        barras.avanzar(segundos, nivelesDeBarras, espectroDeBarras, n)
    }

    private fun dibujarBarras(hud: Float, d: Float) {
        val modo = partida.modo
        if (columnaFijaDeRacha == 0f) {
            medida.setText(fuentePequena, "esquivadas 9999  ·  racha 9999")
            columnaFijaDeRacha = medida.width
            medida.setText(fuentePequena, "Great 9999  ·  racha 9999")
            val notasMaximo = medida.width
            medida.setText(fuentePequena, "reflejo 1500 ms  ·  mejor 1500 ms")
            columnaFijaDelPiano = max(notasMaximo, medida.width)
        }
        val columna = columnaFijaDelPiano
        val x0 = margenIzquierdo + 24f * d + max(columna, 110f * d) + 28f * d
        val ancho0 = min(200f * d, ruta.panelIzquierda - 16f * d - x0)
        if (ancho0 < 45f * d) return
        val cy = alto - margenSuperior - 30f * d
        val mitad = 17f * d
        val paso = ancho0 / barras.cantidad
        val grosor = max(1.5f * d, paso * 0.26f)
        for (i in 0 until barras.cantidad) {
            val h = barras.altura(i)
            val cx = x0 + (i + 0.5f) * paso
            if (barras.esPunto(i)) {
                formas.setColor(VERDE_R, VERDE_G, VERDE_B, 0.4f * hud)
                formas.circle(cx, cy, max(grosor * 0.6f, 1.5f * d), 8)
                continue
            }
            val tope = BarrasDeEcualizador.mitadDeBarra(h, mitad)
            formas.setColor(VERDE_R, VERDE_G, VERDE_B, (0.55f + 0.45f * h) * hud)
            formas.rectLine(cx, cy - tope, cx, cy + tope, grosor)
            formas.circle(cx, cy - tope, grosor / 2f, 6)
            formas.circle(cx, cy + tope, grosor / 2f, 6)
        }
    }

    private fun aplicarZoom(zoom: Float) {
        camara.zoom = 1f / zoom
        camara.update()
        formas.projectionMatrix = camara.combined
        lote.projectionMatrix = camara.combined
    }

    private fun lineaCurva(y: Float, desde: Float, hasta: Float, grosor: Float, e: Float) {
        val pasos = if (e > 0f) (if (nivelDeCalidad >= 1) 6 else 12) else 1
        proyectar(desde, y, e)
        var ax = px
        var ay = py
        for (k in 1..pasos) {
            proyectar(desde + (hasta - desde) * k / pasos, y, e)
            formas.rectLine(ax, ay, px, py, grosor)
            ax = px
            ay = py
        }
    }

    private fun dibujarDibujo(
        dib: Dibujo, cx: Float, cy: Float, anchoDestino: Float, altoDestino: Float, angulo: Float, volteado: Boolean, semilla: Int, vibra: Boolean,
        r: Float, g: Float, b: Float, a: Float, grosorPx: Float,
        r2: Float = 0f, g2: Float = 0f, b2: Float = 0f, a2: Float = 0f, grosor2Px: Float = 0f,
        escalaLargo: Float = 1f, escalaAncho: Float = 1f, ondaFase: Float = 0f, ondaAmplitud: Float = 0f,
        tiempo: Float = tiempoMano, balanceoDeLimbos: Float = 0f,
    ) {
        val conSegunda = a2 > 0f
        val respira = TrazoAMano.respiracion(tiempo, semilla, 0.025f)
        val sx = anchoDestino / dib.ancho * respira * escalaLargo
        val sy = altoDestino / dib.alto * (2f - respira) * escalaAncho
        val ondaPx = ondaAmplitud * altoDestino
        val anguloVivo = angulo + TrazoAMano.balanceo(tiempo, semilla, 0.03f)
        val ca = cos(anguloVivo)
        val sa = sin(anguloVivo)
        val temblor = if (nivelDeCalidad >= 2) 0f else min(anchoDestino, altoDestino) * 0.012f * amplitud
        val signo = if (volteado) -1f else 1f
        val pulsoVivo = ciclo.mundo.pulso
        val agudosVivos = partida.nivelAgudos
        val dibujarPrimera = !conSegunda || nivelDeCalidad < 2
        for (k in dib.trazos.indices) {
            val t = dib.trazos[k]
            val cantidad = t.xs.size
            if (verticesX.size < cantidad) {
                verticesX = FloatArray(cantidad)
                verticesY = FloatArray(cantidad)
            }
            for (i in 0 until cantidad) {
                val viva = if (vibra) 1f + VibracionDeObstaculos.desplazamiento(ciclo.onda.amplitud(VibracionDeObstaculos.indice(i + k * 5, semilla, ciclo.onda.puntos)), pulsoVivo, agudosVivos) else 1f
                var lx = (t.xs[i] - dib.ancho / 2f) * sx * viva
                var ly = -(t.ys[i] - dib.alto / 2f) * sy * signo * viva
                if (temblor > 0f) {
                    lx += TrazoAMano.ondulacion(i * 0.8f + k * 3f, semilla + k, tiempo) * temblor
                    ly += TrazoAMano.ondulacion(i * 0.8f + k * 3f + 9f, semilla + k + 40, tiempo) * temblor
                }
                if (balanceoDeLimbos != 0f) {
                    val lado = ((t.xs[i] - dib.ancho * 0.6f) / (dib.ancho * 0.15f)).coerceIn(-1f, 1f)
                    val piernas = ((t.ys[i] / dib.alto - 0.68f) / 0.2f).coerceIn(0f, 1f)
                    val brazos = ((t.ys[i] / dib.alto - 0.3f) / 0.2f).coerceIn(0f, 1f) * (1f - piernas)
                    lx += balanceoDeLimbos * lado * (piernas - 0.5f * brazos) * dib.ancho * 0.16f * sx
                }
                if (ondaPx > 0f) {
                    val cola = t.xs[i] / dib.ancho
                    ly += ondaPx * cola * cola * sin(ondaFase - cola * 5.5f)
                }
                verticesX[i] = cx + lx * ca - ly * sa
                verticesY[i] = cy + lx * sa + ly * ca
            }
            if (t.relleno > 0f) {
                formas.setColor(r, g, b, t.relleno * (if (conSegunda) a2 else a))
                val tri = t.triangulos
                var q = 0
                while (q + 2 < tri.size) {
                    formas.triangle(verticesX[tri[q]], verticesY[tri[q]], verticesX[tri[q + 1]], verticesY[tri[q + 1]], verticesX[tri[q + 2]], verticesY[tri[q + 2]])
                    q += 3
                }
            }
            if (dibujarPrimera) trazarVertices(cantidad, max(1f, t.grosor * grosorPx), r, g, b, a, t.cerrado)
            if (conSegunda) trazarVertices(cantidad, max(1f, t.grosor * grosor2Px), r2, g2, b2, a2, t.cerrado)
        }
    }

    private fun trazarVertices(cantidad: Int, grosor: Float, r: Float, g: Float, b: Float, a: Float, cerrado: Boolean = false) {
        formas.setColor(r, g, b, a)
        if (cantidad == 1) {
            formas.circle(verticesX[0], verticesY[0], grosor / 2f, 5)
            return
        }
        for (i in 1 until cantidad) formas.rectLine(verticesX[i - 1], verticesY[i - 1], verticesX[i], verticesY[i], grosor)
        if (cerrado) formas.rectLine(verticesX[cantidad - 1], verticesY[cantidad - 1], verticesX[0], verticesY[0], grosor)
        if (a >= 0.6f && grosor >= 1.5f) for (i in 0 until cantidad) formas.circle(verticesX[i], verticesY[i], grosor / 2f, 5)
    }

    private fun trazo(x1: Float, y1: Float, x2: Float, y2: Float, grosor: Float) {
        formas.rectLine(x1, y1, x2, y2, grosor)
        if (grosor < 1.5f || formas.color.a < 0.6f) return
        formas.circle(x1, y1, grosor / 2f, 6)
        formas.circle(x2, y2, grosor / 2f, 6)
    }

    private fun empezarFormas() {
        Gdx.gl.glEnable(GL20.GL_BLEND)
        formas.begin(ShapeRenderer.ShapeType.Filled)
    }

    private fun proyectar(xLado: Float, y: Float, e: Float) {
        val xs = xLado * ancho
        val ys = y * alto
        if (e <= 0f) {
            px = xs
            py = ys
            pesc = 1f
            return
        }
        val d = ((xLado - MundoLateral.X_JUGADOR) / (1f - MundoLateral.X_JUGADOR)).coerceIn(CascadaDelPiano.D_MINIMA, CascadaDelPiano.PROFUNDIDAD_MAXIMA)
        val h = CascadaDelPiano.altura(d)
        val fs = CascadaDelPiano.escalaDeAltura(h)
        val fx = ancho * (0.5f + (y - 0.5f) * CARRETERA * fs)
        val fy = alto * (PISO + (CIMA - PISO) * h)
        px = xs + (fx - xs) * e
        py = ys + (fy - ys) * e
        pesc = 1f + (fs - 1f) * e
    }

    private fun abrirLaLista() {
        if (!menu.aceptaToques || menu.pantalla != Pantalla.MENU) return
        listaAbierta = true
        esperandoLaListaNueva = true
        anim.reiniciarLaLista()
        recordsSucios = true
        desplazamientoDeLaLista = 0f
        dedoDeLaLista = -1
        confirmacionDeBorrado.cancelar()
        selectorDeCaducidad = SelectorDeCaducidad(puente.caducidadDeCanciones) { indice ->
            puente.fijarCaducidadDeCanciones(indice)
            ciclo.canciones.abrir()
        }
        ciclo.canciones.abrir()
    }

    private fun cerrarLaLista() {
        listaAbierta = false
        dedoDeLaLista = -1
        confirmacionDeBorrado.cancelar()
        selectorDeCaducidad?.cerrar()
        selectorDeCaducidad = null
        ciclo.canciones.cerrar()
    }

    private fun moverElSelectorDeModo(paso: Int) {
        if (paso < 0) selectorDeModo.anterior() else selectorDeModo.siguiente()
        val preferencias = Gdx.app.getPreferences(PREFERENCIAS_DEL_JUEGO)
        preferencias.putInteger(SelectorDeModo.CLAVE, selectorDeModo.indice)
        preferencias.flush()
    }

    private fun abrirPuntajes() {
        if (!menu.aceptaToques || !menu.abrirPuntajes()) return
        desplazamientoDePuntajes = 0f
        dedoDePuntajes = -1
        puntajes.fijarFiltro(ListaDePuntajes.TODOS)
        ciclo.canciones.abrir()
    }

    private fun cerrarPuntajes() {
        if (!menu.cerrarPuntajes()) return
        dedoDePuntajes = -1
        ciclo.canciones.cerrar()
    }

    private fun empezar() {
        if (listaAbierta) cerrarLaLista()
        calidad.reiniciar()
        val hercios = Gdx.graphics.displayMode.refreshRate
        calidad.ajustarPeriodo(if (hercios >= 20) 1f / hercios else CalidadAdaptativa.PERIODO_MINIMO)
        ciclo.empezarPartida()
        partida.aplicarEleccion(selectorDeModo.modoElegido)
        duracionDeAvisos.reiniciar()
        corridaParaRecord.reiniciar()
        avisoDeFinDeCancion.reiniciar()
        pideRepetir.reiniciar()
        recordSuperado = false
        menu.jugar()
        ciclo.jugando = true
        tocando = false
        puente.alEmpezarAJugar()
    }

    private fun volverAlMenu() {
        if (!menu.irAlMenu()) return
        anim.reiniciarElDibujo()
        ciclo.empezarPartida()
        duracionDeAvisos.reiniciar()
        corridaParaRecord.reiniciar()
        avisoDeFinDeCancion.reiniciar()
        pideRepetir.reiniciar()
        recordSuperado = false
        ciclo.jugando = false
        tocando = false
    }

    private fun medirBotonesDelJuego() {
        if (anchoDelTextoDeVolver > 0f) return
        medida.setText(fuentePequena, BotonDeVolver.TEXTO)
        anchoDelTextoDeVolver = medida.width
        medida.setText(fuentePequena, BotonDeCambiarModo.TEXTO)
        anchoDelTextoDeCambiar = medida.width
        medida.setText(fuentePequena, BotonDeCambiarModo.TEXTO_FIJAR)
        val a = medida.width
        medida.setText(fuentePequena, BotonDeCambiarModo.TEXTO_FIJO)
        anchoDelTextoDeFijar = max(a, medida.width)
    }

    private fun actualizarBotonDeVolver(segundos: Float) {
        val enJuego = menu.pantalla == Pantalla.JUEGO && partida.fase != FaseDePartida.TERMINADA &&
            partida.estadoDeCalibracion == CalibradorDeSincronia.Estado.IDLE && !listaAbierta
        botonDeVolver.avanzar(segundos, enJuego, !ciclo.suena || ciclo.estado != Estado.OYENDO)
    }

    private fun actualizarBotonDeCambiarModo() {
        val enJuego = menu.pantalla == Pantalla.JUEGO && partida.fase == FaseDePartida.JUGANDO &&
            partida.estadoDeCalibracion == CalibradorDeSincronia.Estado.IDLE && !listaAbierta
        botonDeCambiarModo.avanzar(partida.modo.segundosEnElModo, enJuego, partida.modo.transitando, partida.modoFijo)
    }

    private fun colocarBotonesDelJuego() {
        if (!botonDeVolver.visible && !botonDeCambiarModo.visible) return
        medirBotonesDelJuego()
        val d = Gdx.graphics.density
        val relleno = UbicacionDeBotones.RELLENO_X_DEL_BOTON_DP * d
        val ry = fuentePequena.capHeight * 0.5f + UbicacionDeBotones.RELLENO_Y_DEL_BOTON_DP * d
        volverRx = anchoDelTextoDeVolver / 2f + relleno
        volverRy = ry
        cambiarRx = anchoDelTextoDeCambiar / 2f + relleno
        cambiarRy = ry
        fijarRx = anchoDelTextoDeFijar / 2f + UbicacionDeBotones.RELLENO_X_DEL_BOTON_FIJO_DP * d
        val derechaDeLaVida = margenIzquierdo + ancho * VIDA_X + max(8f * d, ancho * VIDA_ANCHO)
        val c = colocacionDeBotones
        UbicacionDeBotones.colocar(c, ancho, alto, margenSuperior, d, derechaDeLaVida + UbicacionDeBotones.HUECO_DE_LA_VIDA_DP * d, volverRx, volverRy, cambiarRx, cambiarRy, fijarRx, ry)
        volverX = c.volverX
        volverY = c.volverY
        cambiarX = c.cambiarX
        cambiarY = c.cambiarY
        fijarX = c.fijarX
        fijarY = c.fijarY
    }

    private fun volverDesdeElJuego() {
        if (!menu.salirDelJuego()) return
        anim.reiniciarElDibujo()
        ciclo.empezarPartida()
        duracionDeAvisos.reiniciar()
        corridaParaRecord.reiniciar()
        avisoDeFinDeCancion.reiniciar()
        recordSuperado = false
        ciclo.jugando = false
        tocando = false
        dedoDeArrastre = -1
        ruta.reiniciar()
    }

    private fun animarTeclas(segundos: Float) {
        for (c in 0 until RutaDeToques.CARRILES) {
            val abajo = teclaPulsada[c]
            if (abajo && !teclaPulsadaAntes[c]) {
                golpeDeTecla[c] = 1f
                val tinte = tinteDeTecla(c)
                colorDelSemicirculo[0] = tinte[0]
                colorDelSemicirculo[1] = tinte[1]
                colorDelSemicirculo[2] = tinte[2]
                tinteDelSemicirculo = 1f
            }
            teclaPulsadaAntes[c] = abajo
            luzDeTecla[c] = if (abajo) 1f else max(0f, luzDeTecla[c] - segundos / SEGUNDOS_DE_APAGADO_DE_TECLA)
            golpeDeTecla[c] = max(0f, golpeDeTecla[c] - segundos / SEGUNDOS_DEL_GOLPE_DE_TECLA)
        }
        vivoDelSonido += ((if (ciclo.suena) 1f else 0f) - vivoDelSonido) * (1f - exp(-segundos / SEGUNDOS_DE_SUAVIZADO_DEL_SONIDO))
        golpeDelSemicirculo = if (ciclo.golpeAhora) 1f else golpeDelSemicirculo * exp(-RITMO_DE_CAIDA_DEL_SEMICIRCULO * segundos)
        tinteDelSemicirculo = max(0f, tinteDelSemicirculo - segundos / SEGUNDOS_DEL_TINTE_DEL_SEMICIRCULO)
        if (partida.modo.enPrimeraPersona && (partida.teclas.pidiendoElGesto || segundosDelAvisoSubiendo > 0f)) {
            val pulso = 0.45f + 0.35f * sin(tiempoMano * 6f)
            for (c in 0 until NivelDeTeclas.TECLAS_DE_LA_SENAL) if (luzDeTecla[c] < pulso) luzDeTecla[c] = pulso
        }
    }

    private fun xDeTecla(k: Int): Float = RutaDeToques.centroDeCarrilDividido(k, ancho, partida.divisionDeTeclas)

    private fun carrilesVisibles(): Int = if (partida.divisionDeTeclas > 0.001f) RutaDeToques.CARRILES else CARRILES_DEL_PIANO_FIJOS

    private fun ranurasDelPiano(): Int = if (partida.hayCuatroTeclas) CARRILES_DEL_PIANO_FIJOS + 1 else CARRILES_DEL_PIANO_FIJOS

    private fun atenderToques() {
        val enJuego = (menu.pantalla == Pantalla.JUEGO || menu.pantalla == Pantalla.SALIENDO) &&
            partida.fase != FaseDePartida.TERMINADA
        ruta.configurarPanel(ancho, alto, margenDerecho, margenSuperior, Gdx.graphics.density)
        arbitro.configurar(ancho, alto)
        val ahoraMs = TimeUtils.millis()
        if (!enJuego || !partida.modo.enMonigote) arbitro.reiniciar()
        if (listaAbierta) {
            atenderToquesDeLaLista()
            return
        }
        if (menu.enManual) {
            atenderToquesDelManual()
            return
        }
        if (menu.enPuntajes) {
            atenderToquesDePuntajes()
            return
        }
        val modo = partida.modo
        if (!enJuego) dedoDeArrastre = -1
        if (modo.enOla || modo.enMonigote || !enJuego || dedoDeArrastre < 0) objetivoDelDedo = partida.jugadorY
        if (enJuego && !modo.enMonigote && dedoDeArrastre < 0 && !menu.aceptaToques) {
            for (otro in 0 until MAXIMO_DE_DEDOS) {
                if (ruta.zonaDe(otro) == Zona.ARRASTRE && Gdx.input.isTouched(otro) && dedoAntes[otro]) {
                    dedoDeArrastre = otro
                    xPrevio = Gdx.input.getX(otro).toFloat()
                    yPrevio = Gdx.input.getY(otro).toFloat()
                    objetivoDelDedo = partida.jugadorY
                    break
                }
            }
        }
        val conNotas = enJuego && modo.enPrimeraPersona && !modo.transitando && modo.mezcla > 0.6f &&
            partida.fase == FaseDePartida.JUGANDO
        for (dedo in 0 until MAXIMO_DE_DEDOS) {
            val tocado = Gdx.input.isTouched(dedo)
            val xPantalla = Gdx.input.getX(dedo).toFloat()
            val yPantalla = Gdx.input.getY(dedo).toFloat()
            if (tocado && !dedoAntes[dedo] && partida.estadoDeCalibracion != CalibradorDeSincronia.Estado.IDLE) {
                atenderToqueDeCalibracion(xPantalla, GeometriaDeBotones.yDePantalla(yPantalla.toInt(), alto))
                dedoAntes[dedo] = true
                continue
            }
            if (dedo == dedoDelCambio) {
                if (!tocado || !botonDeCambiarModo.visible) {
                    dedoDelCambio = -1
                    botonDeCambiarModo.soltar()
                    dedoAntes[dedo] = tocado
                    continue
                }
                if (botonDeCambiarModo.mantener(Gdx.graphics.deltaTime)) {
                    dedoDelCambio = -1
                    botonDeCambiarModo.soltar()
                    partida.cambiarDeModoYa()
                }
                dedoAntes[dedo] = true
                continue
            }
            if (tocado && !dedoAntes[dedo] && dedoDelCambio < 0) {
                val yb = GeometriaDeBotones.yDePantalla(yPantalla.toInt(), alto)
                if (botonDeCambiarModo.consumeElToque(xPantalla, yb, cambiarX, cambiarY, cambiarRx, cambiarRy)) {
                    dedoDelCambio = dedo
                    dedoAntes[dedo] = true
                    continue
                }
                if (botonDeCambiarModo.consumeElToque(xPantalla, yb, fijarX, fijarY, fijarRx, cambiarRy)) {
                    partida.alternarModoFijo()
                    dedoAntes[dedo] = true
                    continue
                }
            }
            if (dedo == dedoDelBoton) {
                if (!tocado || !botonDeVolver.visible) {
                    dedoDelBoton = -1
                    botonDeVolver.soltar()
                    dedoAntes[dedo] = tocado
                    continue
                }
                if (botonDeVolver.mantener(Gdx.graphics.deltaTime)) {
                    dedoDelBoton = -1
                    botonDeVolver.soltar()
                    volverDesdeElJuego()
                    return
                }
                dedoAntes[dedo] = true
                continue
            }
            if (tocado && !dedoAntes[dedo] && dedoDelBoton < 0 && botonDeVolver.consumeElToque(xPantalla, GeometriaDeBotones.yDePantalla(yPantalla.toInt(), alto), volverX, volverY, volverRx, volverRy)) {
                dedoDelBoton = dedo
                dedoAntes[dedo] = true
                continue
            }
            if (tocado && !dedoAntes[dedo] && pideRepetir.activo) {
                val yr = GeometriaDeBotones.yDePantalla(yPantalla.toInt(), alto)
                val escala = escalaX()
                val dentro = PideRepetir.enCirculo(xPantalla, yr, ancho / 2f, alto * (1f - PideRepetir.CENTRO_Y / 1080f), PideRepetir.RADIO_DE_TOQUE * escala)
                var hayNota = false
                if (dentro && conNotas) {
                    val ranura = RutaDeToques.carrilDeNota(xPantalla, yr, ancho, alto, ruta.hayDedoEnArrastre(), ranurasDelPiano())
                    if (ranura >= 0) hayNota = partida.hayNotaAlAlcance(NivelDeTeclas.carrilDeRanura(ranura, partida.hayCuatroTeclas))
                }
                if (pideRepetir.enrutar(dentro, hayNota) == PideRepetir.Destino.BOTON) {
                    pideRepetir.tocado()
                    puente.controlDeMusica(RutaDeToques.REPETIR)
                    dedoAntes[dedo] = true
                    continue
                }
            }
            if (tocado && !dedoAntes[dedo]) {
                val y = GeometriaDeBotones.yDePantalla(yPantalla.toInt(), alto)
                when (ruta.alTocar(dedo, xPantalla, y, ancho, alto, conNotas, ranurasDelPiano(), !modo.enPrimeraPersona)) {
                    Zona.MUSICA -> puente.controlDeMusica(ruta.botonDe(dedo))
                    Zona.NOTA -> {
                        val carrilTocado = NivelDeTeclas.carrilDeRanura(ruta.carrilDe(dedo), partida.hayCuatroTeclas)
                        val juzgado = tocarUnaNota(carrilTocado, milisegundosDelToque(dedo))
                        if (carrilTocado == NivelDeTeclas.CARRIL_DE_LOS_MEDIOS && !partida.hayCuatroTeclas) {
                            partida.separacionAlTocar(dedo, xPantalla, y, ancho, alto, juzgado != Acierto.NADA)
                        }
                    }
                    Zona.ARRASTRE -> {
                        if (enJuego && modo.enOla && !menu.aceptaToques) partida.tocarEnLaOla(milisegundosDelToque(dedo))
                        if (menu.aceptaToques) {
                            tocarBoton(xPantalla, y)
                        } else if (enJuego && modo.enMonigote) {
                            arbitro.alTocar(dedo, xPantalla, yPantalla, ahoraMs, partida.monigote.enSuelo)
                        } else if (enJuego && dedoDeArrastre < 0) {
                            dedoDeArrastre = dedo
                            xPrevio = xPantalla
                            yPrevio = yPantalla
                            objetivoDelDedo = partida.jugadorY
                        }
                    }
                    Zona.PANEL, Zona.NINGUNA -> {}
                }
            }
            if (tocado && enJuego && ruta.zonaDe(dedo) == Zona.NOTA && partida.separacion.ocupada) {
                partida.separacionAlMover(dedo, xPantalla, GeometriaDeBotones.yDePantalla(yPantalla.toInt(), alto))
            }
            if (tocado && enJuego && modo.enMonigote && ruta.zonaDe(dedo) == Zona.ARRASTRE) {
                aplicarGesto(dedo, arbitro.alMover(dedo, xPantalla, yPantalla, ahoraMs))
            }
            if (tocado && dedo == dedoDeArrastre && enJuego) {
                val e = modo.mezcla
                val dx = xPantalla - xPrevio
                val dy = yPrevio - yPantalla
                xPrevio = xPantalla
                yPrevio = yPantalla
                objetivoDelDedo = (objetivoDelDedo + GANANCIA_DEL_DEDO * ((1f - e) * dy / alto + e * dx / (ancho * CARRETERA))).coerceIn(0f, 1f)
                if (!modo.enOla && !modo.enMonigote) partida.mover(objetivoDelDedo)
            }
            if (!tocado && dedoAntes[dedo]) {
                if (enJuego && modo.enMonigote) aplicarGesto(dedo, arbitro.alSoltar(dedo, xPrevioDelDedo[dedo], yPrevioDelDedo[dedo], ahoraMs))
                if (ruta.zonaDe(dedo) == Zona.NOTA) partida.separacionAlSoltar(dedo)
                ruta.alSoltar(dedo)
                if (dedo == dedoDeArrastre) {
                    dedoDeArrastre = -1
                    for (otro in 0 until MAXIMO_DE_DEDOS) {
                        if (otro != dedo && ruta.zonaDe(otro) == Zona.ARRASTRE && Gdx.input.isTouched(otro)) {
                            dedoDeArrastre = otro
                            xPrevio = Gdx.input.getX(otro).toFloat()
                            yPrevio = Gdx.input.getY(otro).toFloat()
                            break
                        }
                    }
                }
            }
            if (tocado) {
                xPrevioDelDedo[dedo] = xPantalla
                yPrevioDelDedo[dedo] = yPantalla
            }
            dedoAntes[dedo] = tocado
        }
        partida.sostenido = enJuego && ruta.hayDedoEnArrastre()
        partida.empujePedido = enJuego && modo.enMonigote && arbitro.empujando
        partida.planeoPedido = enJuego && modo.enMonigote && arbitro.planeando
        val cuatro = partida.hayCuatroTeclas
        for (k in 0 until RutaDeToques.CARRILES) {
            var teclaAbajo = false
            val ranura = NivelDeTeclas.ranuraDeCarril(k, cuatro)
            for (dedo in 0 until MAXIMO_DE_DEDOS) {
                if (ruta.zonaDe(dedo) == Zona.NOTA && ruta.carrilDe(dedo) == ranura && Gdx.input.isTouched(dedo)) teclaAbajo = true
            }
            partida.teclaAbajo(k, enJuego && teclaAbajo)
            val abierta = (k != 1 || partida.carrilesActivos >= 3) && (k != NivelDeTeclas.CARRIL_DIVIDIDO || cuatro)
            teclaPulsada[k] = teclaAbajo && abierta
        }
    }

    private fun aplicarGesto(dedo: Int, gesto: Gesto) {
        when (gesto) {
            Gesto.SALTO -> partida.saltar()
            Gesto.EMBESTIDA -> partida.embestir()
            Gesto.VUELCO_ARRIBA, Gesto.VUELCO_ABAJO -> {
                val quiereArriba = gesto == Gesto.VUELCO_ARRIBA
                if (partida.fijarGravedad(quiereArriba) || partida.monigote.invertido == quiereArriba) arbitro.vuelcoAplicado(dedo) else arbitro.vuelcoRechazado(dedo)
            }
            Gesto.NINGUNO -> {}
        }
    }

    private fun atenderToquesDeLaLista() {
        val d = Gdx.graphics.density
        for (dedo in 0 until MAXIMO_DE_DEDOS) {
            val tocado = Gdx.input.isTouched(dedo)
            val yPantalla = Gdx.input.getY(dedo).toFloat()
            if (tocado && !dedoAntes[dedo]) {
                val x = Gdx.input.getX(dedo).toFloat()
                val y = GeometriaDeBotones.yDePantalla(yPantalla.toInt(), alto)
                when (ruta.alTocar(dedo, x, y, ancho, alto, false, CARRILES_DEL_PIANO_FIJOS, false)) {
                    Zona.MUSICA -> puente.controlDeMusica(ruta.botonDe(dedo))
                    Zona.ARRASTRE -> {
                        if (confirmacionDeBorrado.abierta) {
                            tocarConLaCajaAbierta(x, y)
                        } else if (menu.aceptaToques && tocarBotonDeLaLista(x, y)) {
                        } else if (dedoDeLaLista < 0 && y <= arribaDeLaLista && y >= abajoDeLaLista) {
                            dedoDeLaLista = dedo
                            yPrevioDeLaLista = yPantalla
                            yInicialDeLaLista = yPantalla
                            seMovioLaLista = false
                        }
                    }
                    else -> {}
                }
            } else if (tocado && dedo == dedoDeLaLista) {
                val total = filasMostradas
                val maximo = layL.maximoDelDesplazamiento(total)
                desplazamientoDeLaLista = (desplazamientoDeLaLista + yPrevioDeLaLista - yPantalla).coerceIn(0f, maximo)
                yPrevioDeLaLista = yPantalla
                if (Math.abs(yPantalla - yInicialDeLaLista) > 10f * d) seMovioLaLista = true
            }
            if (!tocado && dedoAntes[dedo]) {
                ruta.alSoltar(dedo)
                if (dedo == dedoDeLaLista) {
                    dedoDeLaLista = -1
                    if (!seMovioLaLista) tocarFilaDeLaLista(GeometriaDeBotones.yDePantalla(yInicialDeLaLista.toInt(), alto))
                }
            }
            dedoAntes[dedo] = tocado
        }
    }

    private fun atenderToquesDePuntajes() {
        for (dedo in 0 until MAXIMO_DE_DEDOS) {
            val tocado = Gdx.input.isTouched(dedo)
            val yPantalla = Gdx.input.getY(dedo).toFloat()
            if (tocado && !dedoAntes[dedo]) {
                val x = Gdx.input.getX(dedo).toFloat()
                val y = GeometriaDeBotones.yDePantalla(yPantalla.toInt(), alto)
                when (ruta.alTocar(dedo, x, y, ancho, alto, false, CARRILES_DEL_PIANO_FIJOS, false)) {
                    Zona.MUSICA -> puente.controlDeMusica(ruta.botonDe(dedo))
                    Zona.ARRASTRE -> if (menu.aceptaToques) {
                        val filtro = layP.filtroEn(x, y)
                        if (layP.atrasEn(x, y)) {
                            cerrarPuntajes()
                        } else if (filtro >= 0) {
                            if (puntajes.fijarFiltro(filtro)) desplazamientoDePuntajes = 0f
                        } else if (dedoDePuntajes < 0 && layP.enLaLista(x, y)) {
                            dedoDePuntajes = dedo
                            yPrevioDePuntajes = yPantalla
                        }
                    }
                    else -> {}
                }
            } else if (tocado && dedo == dedoDePuntajes) {
                val maximo = layP.maximoDelDesplazamiento(puntajes.cantidad)
                desplazamientoDePuntajes = (desplazamientoDePuntajes + yPrevioDePuntajes - yPantalla).coerceIn(0f, maximo)
                yPrevioDePuntajes = yPantalla
            }
            if (!tocado && dedoAntes[dedo]) {
                ruta.alSoltar(dedo)
                if (dedo == dedoDePuntajes) dedoDePuntajes = -1
            }
            dedoAntes[dedo] = tocado
        }
    }

    private fun atenderToquesDelManual() {
        val d = Gdx.graphics.density
        val L = DisposicionDelManual
        for (dedo in 0 until MAXIMO_DE_DEDOS) {
            val tocado = Gdx.input.isTouched(dedo)
            val xPantalla = Gdx.input.getX(dedo).toFloat()
            val yPantalla = Gdx.input.getY(dedo).toFloat()
            if (tocado && !dedoAntes[dedo]) {
                val y = GeometriaDeBotones.yDePantalla(yPantalla.toInt(), alto)
                when (ruta.alTocar(dedo, xPantalla, y, ancho, alto, false, CARRILES_DEL_PIANO_FIJOS, false)) {
                    Zona.MUSICA -> puente.controlDeMusica(ruta.botonDe(dedo))
                    Zona.ARRASTRE -> if (menu.aceptaToques) {
                        if (layM.contiene(L.ATRAS, xPantalla, y)) {
                            menu.cerrarManual()
                            dedoDelManual = -1
                        } else if (layM.contiene(L.FLECHA_IZQ, xPantalla, y)) {
                            navegacionDelManual.anterior()
                        } else if (layM.contiene(L.FLECHA_DER, xPantalla, y)) {
                            navegacionDelManual.siguiente()
                        } else if (layM.puntoEn(xPantalla, y) >= 0) {
                            navegacionDelManual.ir(layM.puntoEn(xPantalla, y))
                        } else if (dedoDelManual < 0) {
                            dedoDelManual = dedo
                            xInicialDelManual = xPantalla
                            yInicialDelManual = yPantalla
                        }
                    }
                    else -> {}
                }
            }
            if (tocado) {
                xPrevioDelDedo[dedo] = xPantalla
                yPrevioDelDedo[dedo] = yPantalla
            }
            if (!tocado && dedoAntes[dedo]) {
                ruta.alSoltar(dedo)
                if (dedo == dedoDelManual) {
                    dedoDelManual = -1
                    if (menu.enManual) navegacionDelManual.deslizar(xPrevioDelDedo[dedo] - xInicialDelManual, yPrevioDelDedo[dedo] - yInicialDelManual, ancho, d)
                }
            }
            dedoAntes[dedo] = tocado
        }
    }

    private fun tocarFilaDeLaLista(y: Float) {
        if (confirmacionDeBorrado.abierta) return
        val snap = ciclo.canciones.instantanea ?: return
        if (cacheDeInstantanea !== snap) return
        val i = layL.filaEn(y, desplazamientoDeLaLista, filasMostradas)
        if (i < 0) return
        val r = ordenMostrado[i]
        confirmacionDeBorrado.preguntar(snap.hashes[r], snap.duraciones[r], snap.titulos[r], snap.artistas[r])
        prepararLaCaja(snap, r)
    }

    private fun prepararLaCaja(snap: InstantaneaDeCanciones, r: Int) {
        cajaFila = r
        cajaPorcentaje = snap.porcentajes[r]
        cajaTextoPorcentaje = TextosDeLaLista.porcentaje(cajaPorcentaje)
        cajaCantidadDeModos = 0
        var mejorP = 0
        var mejorR = 0
        for (m in 0 until ColaDeModos.TOTAL) {
            val p = records.puntosDe(snap.hashes[r], snap.duraciones[r], m)
            if (p <= 0) continue
            val ra = records.rachaDe(snap.hashes[r], snap.duraciones[r], m)
            if (p > mejorP) mejorP = p
            if (ra > mejorR) mejorR = ra
            if (cajaCantidadDeModos < cajaTextosDeModo.size) cajaTextosDeModo[cajaCantidadDeModos++] = TextosDeLaLista.detalleDeModo(m, p, ra)
        }
        cajaTextoRecord = if (mejorP > 0) TextosDeLaLista.recordDeLaCaja(mejorP, mejorR) else TextosDeLaLista.SIN_RECORD
    }

    private fun tocarConLaCajaAbierta(x: Float, y: Float) {
        val L = DisposicionDeLaLista
        if (x >= layL.x0[L.CAJA] && x <= layL.x1[L.CAJA] && y >= layL.y0[L.CAJA] && y <= layL.y1[L.CAJA]) {
            for (i in 0 until cantidadDeBotones) {
                if (!esBotonDeCaja(botonId[i])) continue
                if (!GeometriaDeBotones.contiene(x, y, botonX[i], botonY[i], botonRx[i], botonRy[i])) continue
                val c = confirmacionDeBorrado
                if (botonId[i] == B_BORRAR_SI) {
                    if (!c.borrando) {
                        c.pedirBorrado()
                    } else if (c.confirmar()) {
                        ciclo.canciones.borrar(c.hash, c.duracion)
                        if (records.borrar(c.hash, c.duracion)) records.guardar()
                        recordsSucios = true
                    }
                } else if (botonId[i] == B_RECAPTURAR) {
                    if (!c.recapturando) {
                        c.pedirRecaptura()
                    } else {
                        val h = c.hash
                        val du = c.duracion
                        if (c.confirmar()) ciclo.memoria.olvidarLoAprendido(h, du) { ciclo.canciones.reiniciar(h, du) }
                    }
                } else if (c.confirmando) {
                    c.volver()
                } else {
                    c.cancelar()
                }
                return
            }
            return
        }
        if (!tocarBotonDeLaLista(x, y)) confirmacionDeBorrado.cancelar()
    }

    private fun tocarBotonDeLaLista(x: Float, y: Float): Boolean {
        for (i in 0 until cantidadDeBotones) {
            if (esBotonDeCaja(botonId[i])) continue
            if (!GeometriaDeBotones.contiene(x, y, botonX[i], botonY[i], botonRx[i], botonRy[i])) continue
            when (botonId[i]) {
                B_LISTA_ATRAS -> cerrarLaLista()
                B_CADUCIDAD -> {
                    confirmacionDeBorrado.cancelar()
                    selectorDeCaducidad?.tocar(ciclo.canciones.instantanea, System.currentTimeMillis())
                }
                B_ORDEN -> {
                    confirmacionDeBorrado.cancelar()
                    ordenDeLaLista.alternar()
                    desplazamientoDeLaLista = 0f
                }
                B_FILTRO -> {
                    confirmacionDeBorrado.cancelar()
                    filtroDeRitmo.alternar()
                    desplazamientoDeLaLista = 0f
                }
            }
            return true
        }
        return false
    }

    private fun milisegundosDelToque(dedo: Int): Double {
        val registrado = toqueNanos[dedo]
        toqueNanos[dedo] = 0L
        if (marcaDelCuadroNanos == 0L) return Double.NaN
        val nanos = if (registrado == 0L) TimeUtils.nanoTime() else registrado
        val edadMs = (TimeUtils.nanoTime() - nanos) / 1_000_000.0
        if (edadMs < 0.0 || edadMs > MS_MAXIMOS_DE_EDAD_DEL_TOQUE) return Double.NaN
        return marcaDelCuadroMs + (nanos - marcaDelCuadroNanos) / 1_000_000.0
    }

    private fun tocarUnaNota(carril: Int, tapMs: Double): Acierto {
        return partida.tocarNota(carril, tapMs)
    }

    private fun tocarBoton(x: Float, y: Float) {
        for (i in 0 until cantidadDeBotones) {
            if (!GeometriaDeBotones.contiene(x, y, botonX[i], botonY[i], botonRx[i], botonRy[i])) continue
            when (botonId[i]) {
                B_JUGAR, B_OTRA_VEZ -> empezar()
                B_PERMISO -> puente.pedirPermiso()
                B_AJUSTES -> puente.abrirAjustes()
                B_REINTENTAR -> puente.reintentarOido()
                B_BUSCAR -> puente.buscarActualizacion()
                B_DESCARGAR -> puente.descargar()
                B_INSTALAR -> puente.instalar()
                B_MENU -> volverAlMenu()
                B_CANCIONES -> abrirLaLista()
                B_PUNTAJES -> abrirPuntajes()
                B_MODO_ANTERIOR -> moverElSelectorDeModo(-1)
                B_MODO_SIGUIENTE -> moverElSelectorDeModo(1)
                B_AJUSTES_DEL_MENU, B_ACTUALIZACION -> menu.abrirAjustes()
                B_ATRAS_DE_AJUSTES -> menu.cerrarAjustes()
                B_MANUAL -> {
                    navegacionDelManual.reiniciar()
                    layM.invalidar()
                    dedoDelManual = -1
                    menu.abrirManual()
                }
                B_SINCRO_MENOS -> puente.ajustarSincronia(-10)
                B_SINCRO_MAS -> puente.ajustarSincronia(10)
                B_MUSICA -> puente.pedirAccesoALaMusica()
                B_CAPTURADOR -> puente.fijarModoCapturador(!puente.modoCapturador)
                B_ZEN -> alternarElZen()
                B_SILENCIO -> {
                    val nuevo = !puente.silencioJugando
                    puente.fijarSilencioJugando(nuevo)
                    segundosDelAvisoDeSilencio = if (nuevo) SEGUNDOS_DEL_AVISO_DE_SILENCIO else 0f
                }
                B_CALIBRAR -> if (!partida.iniciarCalibracion()) segundosDelAvisoDeAudio = SEGUNDOS_DEL_AVISO_DE_AUDIO
            }
            return
        }
    }

    private fun atenderToqueDeCalibracion(x: Float, y: Float) {
        val enResultado = partida.estadoDeCalibracion != CalibradorDeSincronia.Estado.COLLECTING
        if (enResultado && segundosDelResultadoDeCalibracion < SEGUNDOS_SIN_BOTONES_TRAS_MEDIR) return
        for (i in 0 until cantidadDeBotones) {
            if (!GeometriaDeBotones.contiene(x, y, botonX[i], botonY[i], botonRx[i], botonRy[i])) continue
            when (botonId[i]) {
                B_CAL_CANCELAR, B_CAL_CERRAR -> partida.cancelarCalibracion()
                B_CAL_APLICAR -> partida.aceptarCalibracion()
                B_CAL_REPETIR, B_CAL_REINTENTAR -> if (!partida.iniciarCalibracion()) segundosDelAvisoDeAudio = SEGUNDOS_DEL_AVISO_DE_AUDIO
            }
            return
        }
        if (partida.calibrando) partida.tocarCalibracion()
    }

    private fun agregarBoton(id: Int, texto: String, x: Float, y: Float, grande: Boolean, ocupado: Boolean = false, relleno: Float = -1f) {
        if (cantidadDeBotones >= MAXIMO_DE_BOTONES) return
        val fuente = if (grande) fuenteTitulo else fuenteCuerpo
        val d = Gdx.graphics.density
        val tabla = if (grande) anchoPorTextoGrande else anchoPorTexto
        var anchoDelTexto = tabla[texto]
        if (anchoDelTexto == null) {
            medida.setText(fuente, texto)
            anchoDelTexto = medida.width
            tabla[texto] = anchoDelTexto
        }
        val i = cantidadDeBotones++
        botonId[i] = id
        botonTexto[i] = texto
        botonX[i] = x
        botonY[i] = y
        botonRx[i] = anchoDelTexto / 2f + (if (relleno >= 0f) relleno else if (grande) 56f else 38f) * d
        botonRy[i] = fuente.capHeight * 0.5f + (if (grande) 26f else 18f) * d
        botonGrande[i] = grande
        botonAnchoDeTexto[i] = 0f
        botonOcupado[i] = ocupado
        botonFila[i] = false
        botonSlot[i] = -1
        botonFuente[i] = null
    }

    private fun anchoDe(f: BitmapFont, t: String): Float {
        val tabla = if (f === fuenteTitulo) anchoPorTextoGrande else if (f === fuenteCuerpo) anchoPorTexto else anchoPorTextoPequena
        var a = tabla[t]
        if (a == null) {
            medida.setText(f, t)
            a = medida.width
            tabla[t] = a
        }
        return a
    }

    private fun fijarTexto(slot: Int, t: String, f0: BitmapFont, f1: BitmapFont?) {
        textoDelSlot[slot] = t
        val a0 = anchoDe(f0, t)
        if (f1 != null && a0 > lay.maximoDeTexto(slot)) {
            fuenteDelSlot[slot] = f1
            lay.natural[slot] = anchoDe(f1, t)
        } else {
            fuenteDelSlot[slot] = f0
            lay.natural[slot] = a0
        }
    }

    private fun sinTexto(slot: Int) {
        textoDelSlot[slot] = ""
        fuenteDelSlot[slot] = fuentePequena
        lay.natural[slot] = 0f
    }

    private fun botonDeSlot(id: Int, slot: Int, subida: Float, ocupado: Boolean = false) {
        if (cantidadDeBotones >= MAXIMO_DE_BOTONES || !lay.visible[slot]) return
        val i = cantidadDeBotones++
        botonId[i] = id
        botonTexto[i] = textoDelSlot[slot]
        botonX[i] = (lay.x0[slot] + lay.x1[slot]) / 2f
        botonY[i] = (lay.y0[slot] + lay.y1[slot]) / 2f + subida
        botonRx[i] = (lay.x1[slot] - lay.x0[slot]) / 2f
        botonRy[i] = (lay.y1[slot] - lay.y0[slot]) / 2f
        botonGrande[i] = fuenteDelSlot[slot] === fuenteTitulo
        botonAnchoDeTexto[i] = lay.anchoDeTexto[slot]
        botonAltoDeTexto[i] = 0f
        botonOcupado[i] = ocupado
        botonFila[i] = true
        botonSlot[i] = slot
        botonFuente[i] = null
        ocupadoDelSlot[slot] = ocupado
    }

    private fun configurarElMenu() {
        val d = Gdx.graphics.density
        ruta.configurarPanel(ancho, alto, margenDerecho, margenSuperior, d)
        lay.configurar(ancho, alto, d, margenIzquierdo, margenSuperior, margenDerecho, ruta.panelIzquierda, ruta.panelAbajo, fuenteTitulo.capHeight, fuenteCuerpo.capHeight, fuentePequena.capHeight, ASPECTO_DEL_SIMBOLO)
    }

    private fun construirElMenuPrincipal(subida: Float) {
        configurarElMenu()
        val L = DisposicionDelMenu
        val estado = puente.estadoDeActualizacion
        val hayActualizacion = estado is EstadoDeActualizacion.Disponible || estado is EstadoDeActualizacion.ListoParaInstalar
        val textoVivo = lineaDeCaptura.texto
        val sugerencia = if (puente.oidoDisponible && ciclo.estado != Estado.OYENDO) mensaje(ciclo.estado) else ""
        val aviso = puente.avisoDeActualizacion.ifEmpty { sugerencia }
        infoEsVivo = aviso.isEmpty() && textoVivo.isNotEmpty()
        val info = if (aviso.isNotEmpty()) aviso else textoVivo
        lay.hayInfo = info.isNotEmpty()
        lay.hayActualizacion = hayActualizacion
        var idPrincipal = B_JUGAR
        var textoPrincipal = "Jugar"
        if (!puente.tienePermiso) {
            if (puente.permisoDenegado) {
                idPrincipal = B_AJUSTES
                textoPrincipal = "Abrir ajustes"
            } else {
                idPrincipal = B_PERMISO
                textoPrincipal = "Dar permiso"
            }
        } else if (!puente.oidoDisponible) {
            idPrincipal = B_REINTENTAR
            textoPrincipal = "Probar otra vez"
        }
        fijarTexto(L.TITULO, TEXTO_DEL_TITULO, fuenteTitulo, fuenteCuerpo)
        fijarTexto(L.JUGAR_TEXTO, textoPrincipal, fuenteCuerpo, fuentePequena)
        fijarTexto(L.CANCIONES, TEXTO_CANCIONES, fuenteCuerpo, fuentePequena)
        fijarTexto(L.PUNTAJES, TextosDeLaLista.BOTON_DE_PUNTAJES, fuenteCuerpo, fuentePequena)
        fijarTexto(L.AJUSTES, TEXTO_AJUSTES, fuenteCuerpo, fuentePequena)
        fijarTexto(L.VERSION, textoDeVersion, fuentePequena, null)
        if (hayActualizacion) fijarTexto(L.ACTUALIZACION, TEXTO_ACTUALIZACION_DISPONIBLE, fuentePequena, null)
        if (info.isNotEmpty()) fijarTexto(L.INFO, info, fuentePequena, null)
        lay.principal()
        disposicionDeMirix.calcular(lay, margenIzquierdo, ruta.panelIzquierda, ruta.panelAbajo)
        botonDeSlot(idPrincipal, L.JUGAR, subida)
        botonDeSlot(B_CANCIONES, L.CANCIONES, subida)
        botonDeSlot(B_PUNTAJES, L.PUNTAJES, subida)
        botonDeSlot(B_AJUSTES_DEL_MENU, L.AJUSTES, subida)
        if (hayActualizacion) botonDeSlot(B_ACTUALIZACION, L.ACTUALIZACION, subida)
        laySel.configurar(ancho, alto, Gdx.graphics.density, margenIzquierdo, margenDerecho, ruta.panelIzquierda, ruta.panelAbajo)
        if (laySel.visible) {
            botonRectangular(B_MODO_ANTERIOR, DisposicionDelSelector.FLECHA_IZQ, subida)
            botonRectangular(B_MODO_SIGUIENTE, DisposicionDelSelector.FLECHA_DER, subida)
        }
    }

    private fun botonRectangular(id: Int, s: Int, subida: Float) {
        if (cantidadDeBotones >= MAXIMO_DE_BOTONES) return
        val i = cantidadDeBotones++
        botonId[i] = id
        botonTexto[i] = ""
        botonX[i] = laySel.centroX(s)
        botonY[i] = laySel.centroY(s) + subida
        botonRx[i] = (laySel.x1[s] - laySel.x0[s]) / 2f
        botonRy[i] = (laySel.y1[s] - laySel.y0[s]) / 2f
        botonGrande[i] = false
        botonAnchoDeTexto[i] = 0f
        botonAltoDeTexto[i] = 0f
        botonOcupado[i] = false
        botonFila[i] = true
        botonSlot[i] = -1
        botonFuente[i] = null
    }

    private fun fijarFila(base: Int, nombre: String, ayuda: String, control: String) {
        fijarTexto(base + 1, nombre, fuenteCuerpo, fuentePequena)
        fijarTexto(base + 2, ayuda, fuentePequena, null)
        fijarTexto(base + 3, control, fuenteCuerpo, fuentePequena)
    }

    private fun alternarElZen() {
        zen = !zen
        partida.zen = zen
        val preferencias = Gdx.app.getPreferences(PREFERENCIAS_DEL_JUEGO)
        preferencias.putBoolean(CLAVE_DEL_ZEN, zen)
        preferencias.flush()
    }

    private fun construirLosAjustes(subida: Float) {
        configurarElMenu()
        val L = DisposicionDelMenu
        val capturador = puente.modoCapturador
        val silencio = puente.silencioJugando
        val etiqueta = puente.etiquetaDeSincronia
        val estado = puente.estadoDeActualizacion
        val ocupado = estado is EstadoDeActualizacion.Buscando || estado is EstadoDeActualizacion.Descargando ||
            estado is EstadoDeActualizacion.Disponible || estado is EstadoDeActualizacion.ListoParaInstalar
        val idDeAccion = when (estado) {
            is EstadoDeActualizacion.Disponible -> B_DESCARGAR
            is EstadoDeActualizacion.ListoParaInstalar -> B_INSTALAR
            else -> 0
        }
        lay.hayMusica = !puente.accesoALaMusica
        lay.hayEtiquetaDeSincronia = etiqueta.isNotEmpty()
        lay.hayAccionDeBusqueda = idDeAccion != 0
        avisoDelMenuVerde = false
        textoDelAvisoDelMenu = when {
            segundosDelAvisoDeAudio > 0f -> TEXTO_PON_MUSICA
            segundosDelAvisoDeSilencio > 0f && silencio && puente.avisoDeCaptura.isEmpty() -> {
                avisoDelMenuVerde = true
                TEXTO_AVISO_DE_SILENCIO
            }
            puente.avisoDeActualizacion.isNotEmpty() -> puente.avisoDeActualizacion
            else -> TextosDeCaptura.aviso(capturador, puente.accesoALaMusica, puente.avisoDeCaptura)
        }
        fijarTexto(L.A_TITULO, TEXTO_DE_AJUSTES, fuenteTitulo, fuenteCuerpo)
        fijarFila(L.FILA_MANUAL, TextosDelManual.FILA_NOMBRE, TextosDelManual.FILA_AYUDA, TextosDelManual.FILA_VER)
        fijarFila(L.FILA_SILENCIO, TEXTO_SILENCIO_JUGANDO, TEXTO_AYUDA_SILENCIO, if (silencio) TEXTO_ENCENDIDO else TEXTO_APAGADO)
        fijarFila(L.FILA_CAPTURADOR, TEXTO_MODO_CAPTURADOR, TEXTO_AYUDA_CAPTURADOR, if (capturador) TEXTO_ENCENDIDO else TEXTO_APAGADO)
        fijarFila(L.FILA_SINCRONIA, TEXTO_SINCRONIA, TEXTO_AYUDA_SINCRONIA, TEXTO_CALIBRAR_CORTO)
        if (etiqueta.isNotEmpty()) {
            fijarTexto(L.FILA_SINCRONIA + 4, "-", fuenteCuerpo, null)
            fijarTexto(L.FILA_SINCRONIA + 5, etiqueta, fuentePequena, null)
            fijarTexto(L.FILA_SINCRONIA + 6, "+", fuenteCuerpo, null)
        }
        if (!puente.accesoALaMusica) fijarFila(L.FILA_MUSICA, TEXTO_VER_LA_CANCION, TEXTO_AYUDA_MUSICA, TEXTO_ACTIVAR)
        fijarFila(L.FILA_ACTUALIZACION, TEXTO_ACTUALIZACION, textoDeAyudaDeActualizacion, TEXTO_BUSCAR)
        fijarTexto(L.FILA_ZEN + 1, TEXTO_MODO_ZEN, fuenteCuerpo, fuentePequena)
        fijarTexto(L.FILA_ZEN + 3, if (zen) TEXTO_ENCENDIDO else TEXTO_APAGADO, fuenteCuerpo, fuentePequena)
        if (idDeAccion != 0) fijarTexto(L.FILA_ACTUALIZACION + 4, if (idDeAccion == B_DESCARGAR) "Descargar" else "Instalar", fuenteCuerpo, fuentePequena)
        if (textoDelAvisoDelMenu.isNotEmpty()) fijarTexto(L.AVISO, textoDelAvisoDelMenu, fuentePequena, null) else sinTexto(L.AVISO)
        lay.ajustes()
        botonDeSlot(B_ATRAS_DE_AJUSTES, L.A_VOLVER, subida)
        botonDeSlot(B_MANUAL, L.FILA_MANUAL + 3, subida)
        botonDeSlot(B_SILENCIO, L.FILA_SILENCIO, subida)
        botonDeSlot(B_CAPTURADOR, L.FILA_CAPTURADOR, subida)
        botonDeSlot(B_CALIBRAR, L.FILA_SINCRONIA + 3, subida, !partida.audioActivo)
        if (etiqueta.isNotEmpty()) {
            botonDeSlot(B_SINCRO_MENOS, L.FILA_SINCRONIA + 4, subida)
            botonDeSlot(B_SINCRO_MAS, L.FILA_SINCRONIA + 6, subida)
        }
        if (!puente.accesoALaMusica) botonDeSlot(B_MUSICA, L.FILA_MUSICA + 3, subida)
        botonDeSlot(B_BUSCAR, L.FILA_ACTUALIZACION + 3, subida, ocupado)
        if (idDeAccion != 0) botonDeSlot(idDeAccion, L.FILA_ACTUALIZACION + 4, subida)
        botonDeSlot(B_ZEN, L.FILA_ZEN + 3, subida)
    }

    private fun construirElManual() {
        ruta.configurarPanel(ancho, alto, margenDerecho, margenSuperior, Gdx.graphics.density)
        layM.configurar(ancho, alto, Gdx.graphics.density, margenIzquierdo, margenSuperior, margenDerecho, ruta.panelIzquierda, ruta.panelAbajo, fuenteTitulo.capHeight, fuenteCuerpo.capHeight, fuentePequena.capHeight, fuentePequena.lineHeight)
        val i = navegacionDelManual.pagina
        if (i != paginaDelContadorDelManual) {
            paginaDelContadorDelManual = i
            textoDelContadorDelManual = "${i + 1} ${TextosDelManual.DE} ${navegacionDelManual.total}"
        }
        layM.preparar(ContenidoDelManual.paginas[i], i, navegacionDelManual.total, textoDelContadorDelManual, medidorDelManual)
    }

    private fun construirPuntajes() {
        ruta.configurarPanel(ancho, alto, margenDerecho, margenSuperior, Gdx.graphics.density)
        layP.configurar(ancho, alto, Gdx.graphics.density, margenIzquierdo, margenDerecho)
        puntajes.actualizar(ciclo.canciones.instantanea)
        desplazamientoDePuntajes = desplazamientoDePuntajes.coerceIn(0f, layP.maximoDelDesplazamiento(puntajes.cantidad))
        layP.calcularPulgar(desplazamientoDePuntajes, puntajes.cantidad)
    }

    private fun construirBotones() {
        cantidadDeBotones = 0
        val v = menu.visibilidad
        val subida = (1f - v) * alto * 0.5f
        val centro = ancho / 2f
        if (calibracionActiva) {
            construirBotonesDeCalibracion(centro)
            return
        }
        if (listaAbierta && menu.pantalla == Pantalla.MENU) {
            construirBotonesDeLaLista(centro)
            return
        }
        when (menu.pantalla) {
            Pantalla.MENU, Pantalla.SALIENDO -> when (menu.pagina) {
                PaginaDelMenu.AJUSTES -> construirLosAjustes(subida)
                PaginaDelMenu.MANUAL -> construirElManual()
                PaginaDelMenu.PUNTAJES -> construirPuntajes()
                else -> construirElMenuPrincipal(subida)
            }
            Pantalla.FIN -> {
                agregarBoton(B_OTRA_VEZ, "Otra vez", centro - ancho * 0.14f, alto * 0.15f + subida, true)
                agregarBoton(B_MENU, "Menú", centro + ancho * 0.16f, alto * 0.15f + subida, false)
            }
            Pantalla.JUEGO -> {}
        }
    }

    private fun fijarTextoL(slot: Int, t: String, f0: BitmapFont, f1: BitmapFont?, maximo: Float) {
        textoL[slot] = t
        val a0 = anchoDe(f0, t)
        if (f1 != null && a0 > maximo) {
            fuenteL[slot] = f1
            layL.natural[slot] = anchoDe(f1, t)
        } else {
            fuenteL[slot] = f0
            layL.natural[slot] = a0
        }
    }

    private fun botonDeLaLista(id: Int, slot: Int) {
        if (cantidadDeBotones >= MAXIMO_DE_BOTONES || !layL.visible[slot]) return
        val i = cantidadDeBotones++
        botonId[i] = id
        botonTexto[i] = ""
        botonX[i] = (layL.x0[slot] + layL.x1[slot]) / 2f
        botonY[i] = (layL.y0[slot] + layL.y1[slot]) / 2f
        botonRx[i] = (layL.x1[slot] - layL.x0[slot]) / 2f
        botonRy[i] = (layL.y1[slot] - layL.y0[slot]) / 2f
        botonGrande[i] = false
        botonAnchoDeTexto[i] = 0f
        botonAltoDeTexto[i] = 0f
        botonOcupado[i] = false
        botonFila[i] = true
        botonSlot[i] = -1
        botonFuente[i] = null
    }

    private fun construirBotonesDeLaLista(centro: Float) {
        val L = DisposicionDeLaLista
        val d = Gdx.graphics.density
        ruta.configurarPanel(ancho, alto, margenDerecho, margenSuperior, d)
        layL.configurar(ancho, alto, d, margenIzquierdo, margenSuperior, margenDerecho, ruta.panelIzquierda, ruta.panelAbajo, fuenteTitulo.capHeight, fuenteCuerpo.capHeight, fuentePequena.capHeight)
        val snap = ciclo.canciones.instantanea
        if (snap != null) prepararLaLista(snap)
        val aviso = (selectorDeCaducidad?.aviso ?: "").ifEmpty { ciclo.canciones.aviso }
        val textoVivo = lineaDeCaptura.texto
        val textoDeAviso = aviso.ifEmpty { textoVivo }
        avisoDeLaListaEsAmbar = aviso.isNotEmpty()
        layL.hayAviso = textoDeAviso.isNotEmpty()
        fijarTextoL(L.TITULO, TEXTO_TITULO_DE_LA_LISTA, fuenteTitulo, fuenteCuerpo, layL.maximoDeTexto(L.TITULO))
        val sel = selectorDeCaducidad
        val indiceBorrar = if (sel == null) 0 else if (sel.pendiente >= 0) sel.pendiente else sel.indice
        fijarTextoL(L.BORRAR, textosDeBorrar[CaducidadDeCanciones.valido(indiceBorrar)], fuenteCuerpo, fuentePequena, layL.maximoDeTexto(L.BORRAR))
        fijarTextoL(L.ORDEN_TEXTO, if (ordenDeLaLista.porNombre) TEXTO_DE_ORDEN_AZ else TEXTO_DE_ORDEN_RECIENTES, fuentePequena, null, 0f)
        fijarTextoL(L.FILTRO_TEXTO, filtroDeRitmo.textoDelBoton, fuentePequena, null, 0f)
        fijarTextoL(L.ETIQ_APRENDIDA, TextosDeLaLista.APRENDIDA, fuentePequena, null, 0f)
        fijarTextoL(L.ETIQ_RECORD, TextosDeLaLista.RECORD, fuentePequena, null, 0f)
        fijarTextoL(L.PIE, textoDelPie, fuentePequena, null, 0f)
        if (textoDeAviso.isNotEmpty()) fijarTextoL(L.AVISO, textoDeAviso, fuentePequena, null, 0f)
        layL.lista()
        arribaDeLaLista = layL.arribaDeLaLista()
        abajoDeLaLista = layL.abajoDeLaLista()
        val total = filasMostradas
        desplazamientoDeLaLista = desplazamientoDeLaLista.coerceIn(0f, layL.maximoDelDesplazamiento(total))
        layL.calcularPulgar(desplazamientoDeLaLista, total)
        botonDeLaLista(B_LISTA_ATRAS, L.ATRAS)
        botonDeLaLista(B_ORDEN, L.ORDEN)
        botonDeLaLista(B_FILTRO, L.FILTRO)
        botonDeLaLista(B_CADUCIDAD, L.BORRAR)
        if (confirmacionDeBorrado.abierta) construirCajaDeLaLista()
    }

    private fun construirCajaDeLaLista() {
        val L = DisposicionDeLaLista
        val c = confirmacionDeBorrado
        val snapTitulo = if (c.titulo.isEmpty()) TEXTO_SIN_NOMBRE else c.titulo
        fijarTextoL(L.CJ_NOMBRE, snapTitulo, fuenteCuerpo, null, 0f)
        fijarTextoL(L.CJ_ARTISTA, c.artista, fuentePequena, null, 0f)
        fijarTextoL(L.CJ_PCT, cajaTextoPorcentaje, fuentePequena, null, 0f)
        fijarTextoL(L.CJ_RECORD, cajaTextoRecord, fuenteCuerpo, null, 0f)
        for (k in 0 until cajaCantidadDeModos) fijarTextoL(L.CJ_MODO0 + k, cajaTextosDeModo[k], fuentePequena, null, 0f)
        fijarTextoL(L.CJ_PREGUNTA, if (c.recapturando) ConfirmacionDeBorrado.TEXTO_PREGUNTA_RECAPTURA else ConfirmacionDeBorrado.TEXTO_PREGUNTA, fuenteCuerpo, null, 0f)
        fijarTextoL(L.CJ_AVISO, if (c.recapturando) ConfirmacionDeBorrado.TEXTO_AVISO_RECAPTURA else TEXTO_AVISO_DE_BORRADO, fuentePequena, null, 0f)
        fijarTextoL(L.CJ_RECAPTURAR, ConfirmacionDeBorrado.TEXTO_RECAPTURAR, fuenteCuerpo, null, 0f)
        fijarTextoL(L.CJ_BORRAR, ConfirmacionDeBorrado.TEXTO_BORRAR, fuenteCuerpo, null, 0f)
        fijarTextoL(L.CJ_CERRAR, if (c.confirmando) ConfirmacionDeBorrado.TEXTO_CANCELAR else TextosDeLaLista.CERRAR, fuenteCuerpo, null, 0f)
        layL.caja(cajaCantidadDeModos, c.confirmando, !c.borrando, !c.recapturando)
        botonDeLaLista(B_RECAPTURAR, L.CJ_RECAPTURAR)
        botonDeLaLista(B_BORRAR_SI, L.CJ_BORRAR)
        botonDeLaLista(B_BORRAR_NO, L.CJ_CERRAR)
    }

    private fun prepararLaLista(snap: InstantaneaDeCanciones) {
        val n = snap.cantidad
        val nuevaInstantanea = cacheDeInstantanea !== snap
        if (nuevaInstantanea) {
            if (esperandoLaListaNueva) {
                esperandoLaListaNueva = false
                anim.reiniciarLaLista()
            }
            cacheDeInstantanea = snap
            ordenMostrado = IntArray(n)
            lineasDeArtista = Array(n) { TextosDeLaLista.linea(snap.artistas[it], snap.textosDeFecha[it], snap.grupos[it], snap.conRepartoViejo(it)) }
            textosDePorcentaje = Array(n) { TextosDeLaLista.porcentaje(snap.porcentajes[it]) }
            textosDeVeces = Array(n) { TextosDeLaLista.veces(snap.escuchas[it]) }
            textosDeRecord = Array(n) { "" }
            textosDeModoDeRecord = Array(n) { "" }
            recordModo = IntArray(n)
            recordPuntos = IntArray(n)
            recordRacha = IntArray(n)
            textoDelPie = TextosDeLaLista.pie(n)
            recordsSucios = true
            claveCacheada = -1L
            ordenCacheadoPorNombre = !ordenDeLaLista.porNombre
            filtroCacheado = -1
        }
        if (recordsSucios) {
            recordsSucios = false
            for (r in 0 until n) {
                if (records.mejorDe(snap.hashes[r], snap.duraciones[r], salidaDeRecord)) {
                    recordModo[r] = salidaDeRecord[0]
                    recordPuntos[r] = salidaDeRecord[1]
                    recordRacha[r] = salidaDeRecord[2]
                    textosDeRecord[r] = TextosDeLaLista.puntos(salidaDeRecord[1])
                    textosDeModoDeRecord[r] = TextosDeLaLista.recordEnFila(salidaDeRecord[0], salidaDeRecord[2])
                } else {
                    recordModo[r] = -1
                    textosDeRecord[r] = TextosDeLaLista.SIN_RECORD
                    textosDeModoDeRecord[r] = ""
                }
            }
        }
        val clave = appDeLaFila.claveActual
        val duracion = appDeLaFila.duracionActual
        val aplicacion = appDeLaFila.aplicacionActual
        if (nuevaInstantanea || ordenCacheadoPorNombre != ordenDeLaLista.porNombre || filtroCacheado != filtroDeRitmo.indice || clave != claveCacheada || duracion != duracionCacheada || aplicacion !== aplicacionCacheada) {
            ordenCacheadoPorNombre = ordenDeLaLista.porNombre
            filtroCacheado = filtroDeRitmo.indice
            claveCacheada = clave
            duracionCacheada = duracion
            aplicacionCacheada = aplicacion
            var sonando = -1
            if (aplicacion.isNotEmpty()) {
                for (r in 0 until n) {
                    if (snap.hashes[r] == clave && Math.abs(snap.duraciones[r] - duracion) <= MemoriaDeCanciones.TOLERANCIA_MS) {
                        sonando = r
                        break
                    }
                }
            }
            filaSonando = sonando
            var k = 0
            if (sonando >= 0 && filtroDeRitmo.acepta(snap.grupos[sonando])) {
                ordenMostrado[k++] = sonando
                textoDeSonando = TextosDeLaLista.sonando(aplicacion, snap.artistas[sonando], snap.grupos[sonando])
            }
            for (i in 0 until n) {
                val r = snap.indiceDeFila(i, ordenDeLaLista.porNombre)
                if (r != sonando && filtroDeRitmo.acepta(snap.grupos[r])) ordenMostrado[k++] = r
            }
            filasMostradas = k
        }
    }

    private fun esBotonDeCaja(id: Int): Boolean = id == B_BORRAR_SI || id == B_BORRAR_NO || id == B_RECAPTURAR

    private fun construirBotonesDeCalibracion(centro: Float) {
        val y = alto * Disposicion.Y_CAL_BOTONES
        val hueco = 24f * Gdx.graphics.density
        val bloqueado = partida.estadoDeCalibracion != CalibradorDeSincronia.Estado.COLLECTING &&
            segundosDelResultadoDeCalibracion < SEGUNDOS_SIN_BOTONES_TRAS_MEDIR
        val sinAudio = !partida.audioActivo
        when (partida.estadoDeCalibracion) {
            CalibradorDeSincronia.Estado.COLLECTING -> agregarBoton(B_CAL_CANCELAR, "Cancelar", centro, y, false)
            CalibradorDeSincronia.Estado.DONE -> {
                agregarBoton(B_CAL_APLICAR, "Aplicar", centro, y, false, bloqueado)
                agregarBoton(B_CAL_REPETIR, "Repetir", centro, y, false, bloqueado || sinAudio)
                agregarBoton(B_CAL_CANCELAR, "Cancelar", centro, y, false, bloqueado)
                GeometriaDeBotones.repartirEnFila(centro, hueco, botonRx, botonX, 0, cantidadDeBotones)
            }
            else -> {
                agregarBoton(B_CAL_REINTENTAR, "Reintentar", centro, y, false, bloqueado || sinAudio)
                agregarBoton(B_CAL_CERRAR, "Cerrar", centro, y, false, bloqueado)
                GeometriaDeBotones.repartirEnFila(centro, hueco, botonRx, botonX, 0, cantidadDeBotones)
            }
        }
    }

    private fun reaccionar() {
        val d = Gdx.graphics.density
        val e = partida.modo.mezcla
        proyectar(MundoLateral.X_JUGADOR, partida.yDelJugador, e)
        val jx = px
        val jy = py
        if (ciclo.golpeAhora && e < 0.5f) particulas.emitir(10, jx, jy, 180f * d)
        if (partida.choqueAhora) {
            Gdx.input.vibrate(80)
            particulas.emitir(24, jx, jy, 320f * d)
        }
        if (partida.esquivaAhora) particulas.emitir(8, jx, jy, 200f * d)
        if (partida.portalRecogidoAhora) particulas.emitir(30, jx, jy, 300f * d)
        if (partida.saltoAhora) particulas.emitir(5, jx, jy, 130f * d)
        if (partida.choqueAhora || partida.esquivaAhora || partida.portalRecogidoAhora) apretado = 1f
        for (c in 0 until RutaDeToques.CARRILES) {
            val bono = partida.bonoDeReflejoAhora[c]
            if (bono > 0) {
                reflejoBonoDelCarril[c] = ReflejoDelPiano.escalonDe(bono)
                reflejoTiempoDelCarril[c] = REFLEJO_SEGUNDOS
            }
        }
        val salud = partida.salud
        if (salud > saludAnterior + 0.0005f) vidaBrillo = 1f
        saludAnterior = salud
        if (partida.neutroDeNotaAhora) anilloNeutro[partida.carrilDelNeutroAhora.coerceIn(0, RutaDeToques.CARRILES - 1)] = 1f
        var hayAcierto = false
        for (c in 0 until RutaDeToques.CARRILES) {
            val acierto = partida.aciertoDelCarrilAhora[c]
            if (acierto != Acierto.NADA) {
                hayAcierto = true
                val x = xDeTecla(c)
                if (partida.aciertoDeOidoDelCarrilAhora[c]) {
                    excelenteX[c] = x
                    excelenteTiempo[c] = GRADO_SEGUNDOS
                    gradoTiempo[c] = 0f
                    anilloDeIris[c] = 1f
                } else {
                    gradoTexto[c] = if (acierto == Acierto.PERFECTO) TEXTO_PERFECTO else TEXTO_BIEN
                    gradoColor[c] = if (acierto == Acierto.PERFECTO) 0 else 1
                    gradoX[c] = x
                    gradoTiempo[c] = GRADO_SEGUNDOS
                    excelenteTiempo[c] = 0f
                    anilloDelCarril[c] = 1f
                }
            } else if (partida.falloDelCarrilAhora[c]) {
                gradoTexto[c] = TEXTO_FALLO
                gradoColor[c] = 2
                gradoX[c] = xDeTecla(c)
                gradoTiempo[c] = GRADO_SEGUNDOS
                excelenteTiempo[c] = 0f
            }
        }
        if (!hayAcierto && partida.subioDeNivelAhora) {
            gradoTexto[1] = TEXTO_NIVEL
            gradoColor[1] = 0
            gradoX[1] = ancho * 0.5f
            gradoTiempo[1] = GRADO_SEGUNDOS * 1.4f
            excelenteTiempo[1] = 0f
        }
    }

    private fun tiempoComoTexto(total: Int): String = "${total / 60}:${(total % 60).toString().padStart(2, '0')}"

    private fun actualizarTextos() {
        if (ritmoDeLaLinea.toca(Gdx.graphics.deltaTime)) {
            val m = ciclo.memoria
            lineaDeCaptura.actualizarDesde(JuegoALaVista.activo, m.tituloDeLaCancion, m.porcentajeCapturado, MarcadorDeCaptura.COMPARTIDO, TimeUtils.nanoTime() / 1_000_000.0)
            appDeLaFila.actualizarDesde(JuegoALaVista.activo, m.claveSonando, m.duracionSonando, m.aplicacionSonando, MarcadorDeCaptura.COMPARTIDO, TimeUtils.nanoTime() / 1_000_000.0)
        }
        segundosParaTextoDePuntos -= Gdx.graphics.deltaTime
        val multiplicadorActual = if (partida.modo.enPrimeraPersona) partida.multiplicadorDeRacha.nivel else 1
        if ((partida.puntos != puntosMostrados || multiplicadorActual != multiplicadorMostrado) && (segundosParaTextoDePuntos <= 0f || partida.fase == FaseDePartida.TERMINADA)) {
            puntosMostrados = partida.puntos
            multiplicadorMostrado = multiplicadorActual
            textoDePuntos = if (multiplicadorActual > 1) "puntos $puntosMostrados  x$multiplicadorActual" else "puntos $puntosMostrados"
            segundosParaTextoDePuntos = 0.1f
        }
        if (textoDeVersion.isEmpty()) {
            textoDeVersion = "Versión ${puente.versionActual}"
            textoDeAyudaDeActualizacion = textoDeVersion
        }
        if (partida.esquivadas != esquivadasMostradas || partida.rachaActual != rachaMostrada) {
            esquivadasMostradas = partida.esquivadas
            rachaMostrada = partida.rachaActual
            textoDeRacha = "esquivadas $esquivadasMostradas  ·  racha $rachaMostrada"
        }
        if (partida.fase == FaseDePartida.TERMINADA && faseAnterior != FaseDePartida.TERMINADA) {
            val total = partida.segundosJugados.toInt()
            textoFinal = "Esquivadas: ${partida.esquivadas}   ·   Mejor racha: ${partida.mejorRachaFinal}" +
                (if (partida.notas.aciertos + partida.notas.fallos > 0) "   ·   Notas: ${partida.notas.aciertos}" else "")
            val resultadoDeRecord = if (zen) null else corridaParaRecord.cerrarAlTerminar(records, partida.puntos)
            if (!zen && corridaParaRecord.consumirCierre()) records.guardar()
            val c = corridaParaRecord
            if (c.hayUltima) {
                textoDelFinalDeLaCancion = c.ultimaTitulo.ifEmpty { TEXTO_ESTA_CANCION }
                textoDelFinalDePuntos = "Puntos: ${c.ultimaPuntos}   ·   Racha: ${c.ultimaRacha}   ·   Tiempo: ${tiempoComoTexto(c.ultimaSegundos.toInt())}"
            } else {
                textoDelFinalDeLaCancion = ""
                textoDelFinalDePuntos = ""
            }
            textoDelTotal = TextosDeLaLista.total(partida.puntos, tiempoComoTexto(total), c.cancionesCerradas)
            if (resultadoDeRecord != null) {
                textoDeRecord = TextosDeRecord.linea(resultadoDeRecord)
                textoDeRecordNuevo = TextosDeRecord.nuevo(resultadoDeRecord)
                records.guardar()
            } else {
                textoDeRecord = ""
                textoDeRecordNuevo = ""
            }
        }
        val notas = partida.notas
        if (notas.aciertos != notasMostradas || notas.racha != rachaDeNotasMostrada || partida.reflejo.cantidad != reflejosMostrados) {
            reflejosMostrados = partida.reflejo.cantidad
            notasMostradas = notas.aciertos
            rachaDeNotasMostrada = notas.racha
            textoDeNotas = "Great $notasMostradas  ·  racha $rachaDeNotasMostrada"
            val reflejo = partida.reflejo
            textoDeReflejo = if (reflejo.cantidad > 0) "reflejo ${reflejo.promedioMs.toInt()} ms  ·  mejor ${reflejo.mejorMs.toInt()} ms" else ""
        }
        faseAnterior = partida.fase
        if (partida.estadoDeCalibracion == CalibradorDeSincronia.Estado.DONE && partida.resultadoDeCalibracionMs != retrasoDeCalibracionMostrado) {
            retrasoDeCalibracionMostrado = partida.resultadoDeCalibracionMs
            textoDelRetraso = "Tu retraso: $retrasoDeCalibracionMostrado ms"
        }
        val estado = puente.estadoDeActualizacion
        if (estado !== estadoMostrado) {
            estadoMostrado = estado
            textoDeEstado = when (estado) {
                EstadoDeActualizacion.Nada -> ""
                EstadoDeActualizacion.Buscando -> "Buscando actualización…"
                EstadoDeActualizacion.AlDia -> "Ya tienes la última versión."
                is EstadoDeActualizacion.Disponible -> "Hay una versión nueva: ${estado.lanzamiento.version}"
                is EstadoDeActualizacion.Descargando -> "Descargando… ${estado.porcentaje} %"
                is EstadoDeActualizacion.ListoParaInstalar -> "Descargada y comprobada. Lista para instalar."
                is EstadoDeActualizacion.Fallo -> estado.mensaje
            }
            textoDeAyudaDeActualizacion = if (textoDeEstado.isEmpty()) textoDeVersion else textoDeVersion + " · " + textoDeEstado
        }
    }

    private fun dibujarLineas() {
        val mundo = ciclo.mundo
        val d = Gdx.graphics.density
        val e = partida.modo.mezcla
        val fase = mundo.desplazamiento % SEPARACION_DE_REJILLA
        var k = 0
        while (k * SEPARACION_DE_REJILLA - fase < 1f) {
            val x = k * SEPARACION_DE_REJILLA - fase
            proyectar(x, 0f, e)
            val ax = px
            val ay = py
            val sa = pesc
            proyectar(x, 1f, e)
            formas.setColor(VERDE_R, VERDE_G, VERDE_B, (0.07f + 0.05f * e) * atenuacionDelMenu)
            formas.rectLine(ax, ay, px, py, max(1f, d * 0.5f * (sa + pesc)))
            k++
        }
        for (j in 0..4) {
            formas.setColor(VERDE_R, VERDE_G, VERDE_B, (0.07f + 0.05f * e) * atenuacionDelMenu)
            lineaCurva(j / 4f, -0.05f, 1.05f, d, e)
        }

        val m = partida.modo.mezclaOla
        fondo(mundo.medio, d, e, 1f - m)
        if (m > 0.02f && e < 0.5f) terreno(mundo, m, d)
        hilo(mundo.inferior, mundo.perfil, true, m, VERDE_R, VERDE_G, VERDE_B, d, e)
        hilo(mundo.superior, mundo.perfil, false, m, NARANJA_R, NARANJA_G, NARANJA_B, d, e)
        dibujarCarrilesDelPiano(d, e)
        dibujarSemicirculoDelPiano(d, e)
        dibujarTrazoDelPiano(mundo, d, e)
        dibujarPalabrasDeAcierto(d)
        dibujarNotasQueCaen(d, e)
    }

    private fun hayPalabrasDeAcierto(): Boolean {
        for (c in 0 until RutaDeToques.CARRILES) if (gradoTiempo[c] > 0f || excelenteTiempo[c] > 0f) return true
        return false
    }

    private fun hudActual(): Float = when (menu.pantalla) {
        Pantalla.JUEGO -> 1f
        Pantalla.SALIENDO -> 1f - menu.visibilidad
        else -> 0f
    }

    private fun dibujarPalabrasDeAcierto(d: Float) {
        if (hudActual() <= 0f || !hayPalabrasDeAcierto()) return
        formas.flush()
        aplicarZoom(1f)
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA)
        dibujarExcelente(d)
        formas.end()
        lote.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA)
        lote.begin()
        for (c in 0 until RutaDeToques.CARRILES) {
            val tiempoDelGrado = gradoTiempo[c]
            if (tiempoDelGrado <= 0f) continue
            val t = 1f - tiempoDelGrado / GRADO_SEGUNDOS
            val alfaDelGrado = min(1f, tiempoDelGrado / DESVANECE_DE_LA_PALABRA) * ALFA_DE_LA_PALABRA
            val color = gradoColor[c]
            val rg = if (color == 0) 1f else if (color == 1) CIAN_R else ROJO_R
            val gg = if (color == 0) 0.85f else if (color == 1) CIAN_G else ROJO_G
            val bg = if (color == 0) 0.35f else if (color == 1) CIAN_B else ROJO_B
            val ancho0 = 220f * d
            textosDelGrado[c].dibujar(lote, fuenteCuerpo, gradoTexto[c], rg, gg, bg, alfaDelGrado, gradoX[c] - ancho0 / 2f, alto * (Y_DE_LA_PALABRA + t * SUBIDA_DE_LA_PALABRA), ancho0, Align.center, false)
        }
        lote.end()
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE)
        empezarFormas()
        aplicarZoom(zoomDelCuadro)
    }

    private fun dibujarCarrilesDelPiano(d: Float, e: Float) {
        val modo = partida.modo
        if (!modo.enPrimeraPersona || modo.mezcla <= 0.05f || e <= 0.05f) return
        val a = modo.mezcla
        val division = partida.divisionDeTeclas
        val kx = ancho / PistaRecta.ANCHO
        val ky = alto / PistaRecta.ALTO
        val c = esquinasDelCarril
        val medioAnchoCanvas = RutaDeToques.mediaAnchoDeTeclaDividida(ancho, division) / kx
        for (k in 0 until carrilesVisibles()) {
            if (k == 1 && partida.carrilesActivos < 3) continue
            val alfaDeLaTecla = if (k == NivelDeTeclas.CARRIL_DIVIDIDO) division else 1f
            if (alfaDeLaTecla <= 0.01f) continue
            val t = tinteDeTecla(k)
            val xBase = xDeTecla(k) / kx
            PistaRecta.esquinasDelCarril(xBase, medioAnchoCanvas, c)
            for (i in 0 until 5) {
                c[2 * i] = c[2 * i] * kx
                c[2 * i + 1] = alto - c[2 * i + 1] * ky
            }
            val luz = luzDeTecla[k]
            formas.setColor(t[0], t[1], t[2], (ALFA_DEL_RELLENO_DEL_CARRIL + 0.1f * luz) * a * alfaDeLaTecla)
            formas.triangle(c[0], c[1], c[2], c[3], c[8], c[9])
            formas.triangle(c[2], c[3], c[4], c[5], c[8], c[9])
            formas.triangle(c[8], c[9], c[4], c[5], c[6], c[7])
            formas.setColor(t[0], t[1], t[2], (ALFA_DEL_BORDE_DEL_CARRIL + 0.3f * luz) * a * alfaDeLaTecla)
            val grosor = max(1f, 1.4f * d)
            formas.rectLine(c[0], c[1], c[2], c[3], grosor)
            formas.rectLine(c[2], c[3], c[4], c[5], grosor)
            formas.rectLine(c[4], c[5], c[6], c[7], grosor)
            formas.rectLine(c[6], c[7], c[8], c[9], grosor)
            formas.rectLine(c[8], c[9], c[0], c[1], grosor)
        }
    }

    private fun dibujarSemicirculoDelPiano(d: Float, e: Float) {
        val modo = partida.modo
        if (!modo.enPrimeraPersona || modo.mezcla <= 0.05f || e <= 0.05f) return
        val a = modo.mezcla
        val s = alto / PistaRecta.ALTO
        val cx = ancho * 0.5f
        val cy = alto - PistaRecta.CENTRO_DEL_SEMICIRCULO_Y * s
        val golpe = golpeDelSemicirculo
        val m = tinteDelSemicirculo
        val r = SEMICIRCULO_R + (colorDelSemicirculo[0] - SEMICIRCULO_R) * m
        val g = SEMICIRCULO_G + (colorDelSemicirculo[1] - SEMICIRCULO_G) * m
        val b = SEMICIRCULO_B + (colorDelSemicirculo[2] - SEMICIRCULO_B) * m
        val radioGris = (PistaRecta.RADIO_DEL_ARO_GRIS + (PistaRecta.RADIO_DEL_ARO_GRIS_AL_GOLPE - PistaRecta.RADIO_DEL_ARO_GRIS) * golpe) * s
        val radioVivo = PistaRecta.RADIO_DEL_ARO_VIVO * s
        val onda = ciclo.onda
        val n = onda.puntos
        val sacudida = (SACUDIDA_EN_REPOSO_PX + (SACUDIDA_AL_GOLPE_PX - SACUDIDA_EN_REPOSO_PX) * golpe) * s * vivoDelSonido
        val musica = SACUDIDA_DE_LA_MUSICA_PX * s * vivoDelSonido
        val conHalo = nivelDeCalidad < 2
        val gruesoGris = max(1.5f * d, 3f * s)
        formas.setColor(SEMICIRCULO_GRIS, SEMICIRCULO_GRIS, SEMICIRCULO_GRIS + 0.03f, 0.55f * a)
        var ax = cx + radioGris
        var ay = cy
        for (i in 1..PUNTOS_DEL_SEMICIRCULO) {
            val x = cx + cosenosDelSemicirculo[i] * radioGris
            val y = cy + senosDelSemicirculo[i] * radioGris
            formas.rectLine(ax, ay, x, y, gruesoGris)
            ax = x
            ay = y
        }
        formas.rectLine(cx - radioGris * 1.12f, cy, cx + radioGris * 1.12f, cy, gruesoGris)
        var vx = 0f
        var vy = 0f
        for (i in 0..PUNTOS_DEL_SEMICIRCULO) {
            val k = min(n - 1, i * n / 2 / PUNTOS_DEL_SEMICIRCULO)
            val extremo = sqrt(senosDelSemicirculo[i])
            val radio = radioVivo + extremo * (sacudida * TrazoAMano.ondulacion(i * 0.35f, 130, tiempoMano) + musica * onda.amplitud(k))
            val x = cx + cosenosDelSemicirculo[i] * radio
            val y = cy + senosDelSemicirculo[i] * radio
            if (i > 0) {
                if (conHalo) {
                    formas.setColor(r, g, b, (0.16f + 0.3f * golpe) * a)
                    formas.rectLine(vx, vy, x, y, (7f + 5f * golpe) * s)
                }
                formas.setColor(r + (1f - r) * 0.35f, g + (1f - g) * 0.35f, b + (1f - b) * 0.35f, 0.95f * a)
                formas.rectLine(vx, vy, x, y, max(1.5f * d, 3.5f * s))
            }
            vx = x
            vy = y
        }
        if (nivelDeCalidad < 2) {
            val lado = radioGris * 2.6f
            encolarBrillo(false, cx - lado / 2f, cy - lado / 2f, lado, lado, r, g, b, (0.12f + 0.28f * golpe + 0.2f * m) * a)
        }
    }

    private fun dibujarTrazoDelPiano(mundo: MundoLateral, d: Float, e: Float) {
        val modo = partida.modo
        if (!modo.enPrimeraPersona || modo.mezcla <= 0.05f || e <= 0.05f) return
        val v = mundo.velocidad
        if (v <= 0f) return
        val a = modo.mezcla
        val alcanceMs = (1f - MundoLateral.X_JUGADOR) / v * 1000.0
        val ahora = partida.tiempoMs
        val trazo = partida.trazo
        val pasosDelTrazo = if (nivelDeCalidad >= 1) PASOS_DEL_TRAZO / 2 else PASOS_DEL_TRAZO
        val division = partida.divisionDeTeclas
        val ryTecla = RutaDeToques.mediaAltoDeTecla(alto)
        val cyTecla = RutaDeToques.yCentroDeTecla(alto)
        for (k in 0 until carrilesVisibles()) {
            if (k == 1 && partida.carrilesActivos < 3) continue
            val hilo = if (k == 0) mundo.inferior else if (k == 2) mundo.superior else mundo.medio
            if (hilo.cantidad < 2) continue
            val alfaDeLaTecla = if (k == NivelDeTeclas.CARRIL_DIVIDIDO) division else 1f
            if (alfaDeLaTecla <= 0.01f) continue
            val t = tinteDeTecla(k)
            val foco = if (partida.carrilEnFoco(k)) 1f else 0.5f
            val dir = if (k == 0) 1f else -1f
            val bandaBaja = RutaDeToques.inicioDeBandaDividida(k, division)
            val bandaAlta = RutaDeToques.finDeBandaDividida(k, division)
            val recta = (bandaBaja + bandaAlta) * 0.5f
            val tope = (bandaAlta - bandaBaja) * 0.5f * (1f - (1f - PistaRecta.PROPORCION_DE_LA_LINEA) * e)
            val bajo = recta - tope
            val alto4 = recta + tope
            val rectaDeTres = (NivelDeTeclas.ranuraDeCarril(k, false) + 0.5f) / CARRILES_DEL_PIANO_FIJOS
            val desplazamiento = recta - rectaDeTres
            val curvatura = CURVATURA_DEL_TRAZO[k]
            val ondaEnS = ONDA_EN_S_DEL_TRAZO[k]
            val luz = luzDeTecla[k]
            val claroR = t[0] + (1f - t[0]) * 0.65f
            val claroG = t[1] + (1f - t[1]) * 0.65f
            val claroB = t[2] + (1f - t[2]) * 0.65f
            val teclaX = xDeTecla(k)
            val puntaY = cyTecla + ryTecla * PUNTA_DE_LA_COLA
            val puntaX = teclaX + ryTecla * PUNTA_DE_LA_COLA * RutaDeToques.inclinacionDeTecla(teclaX, ancho, alto)
            proyectar(MundoLateral.X_JUGADOR, recta, e)
            val aterrizajeX = px
            val aterrizajeY = py
            var ax = 0f
            var ay = 0f
            var sa = 1f
            var ay2 = 0f
            var ax2 = 0f
            var sa2 = 1f
            for (i in 0..pasosDelTrazo) {
                val u = i.toFloat() / pasosDelTrazo
                val x = 1f - u * (1f - MundoLateral.X_JUGADOR)
                val tiempo = ahora - u * alcanceMs
                val onda = TrazoAMano.ondulacion(i * 0.8f + k * 3f, 90 + k, tiempoMano) * 0.003f * amplitud * vivoDelSonido
                val forma = ((hilo.alturaEn(x) + desplazamiento + dir * SEPARACION_DEL_TRAZO - recta) * curvatura + onda * curvatura) * vivoDelSonido
                val sonido = max(0f, trazo.nivelSonido(k, tiempo) - PISO_DEL_SONIDO) / (1f - PISO_DEL_SONIDO)
                val jugador = trazo.altura(k, tiempo)
                val resultado = trazo.resultadoDeLaConsulta
                val serpiente = ondaEnS * sin(u * 2f * PI.toFloat()) * vivoDelSonido
                proyectar(x, (recta + forma + serpiente + dir * ALTO_DEL_SONIDO * sonido).coerceIn(bajo, alto4), e)
                val ajuste = e * u * u
                val sx = px + (puntaX - aterrizajeX) * ajuste
                val sy = py + (puntaY - aterrizajeY) * ajuste
                val ss = pesc
                proyectar(x, (recta + dir * ALTO_DEL_JUGADOR * jugador).coerceIn(bajo, alto4), e)
                val jx = px + (puntaX - aterrizajeX) * ajuste
                val jy = py + (puntaY - aterrizajeY) * ajuste
                val js = pesc
                if (i > 0) {
                    val brilloDeLaCola = luz * u * u
                    val rS = t[0] + (claroR - t[0]) * brilloDeLaCola
                    val gS = t[1] + (claroG - t[1]) * brilloDeLaCola
                    val bS = t[2] + (claroB - t[2]) * brilloDeLaCola
                    formas.setColor(rS, gS, bS, (ALFA_DEL_TRAZO * foco + ALFA_DEL_TRAZO_ENCENDIDO * brilloDeLaCola) * a * alfaDeLaTecla)
                    formas.rectLine(ax, ay, sx, sy, max(GROSOR_MINIMO_DEL_TRAZO * d, GROSOR_DEL_TRAZO * d * 0.5f * (sa + ss) * (1f + 0.5f * brilloDeLaCola)))
                    if (jugador > 0.01f) {
                        when (resultado) {
                            TrazoDelPiano.BIEN -> formas.setColor(0.85f, 1f, 0.9f, ALFA_DEL_TRAZO_ACTIVO * a * alfaDeLaTecla)
                            TrazoDelPiano.MAL -> formas.setColor(ROJO_R, ROJO_G, ROJO_B, ALFA_DEL_TRAZO_ACTIVO * a * alfaDeLaTecla)
                            else -> formas.setColor(rS, gS, bS, ALFA_DEL_TRAZO_ACTIVO * a * alfaDeLaTecla)
                        }
                    } else {
                        formas.setColor(t[0], t[1], t[2], ALFA_DEL_TRAZO_EN_REPOSO * foco * a * alfaDeLaTecla)
                    }
                    val grosor = (GROSOR_DEL_TRAZO_EN_REPOSO + GROSOR_DEL_TRAZO_ACTIVO * jugador) * d * 0.5f * (sa2 + js)
                    formas.rectLine(ax2, ay2, jx, jy, max(GROSOR_MINIMO_DEL_TRAZO * d, grosor))
                }
                ax = sx
                ay = sy
                sa = ss
                ax2 = jx
                ay2 = jy
                sa2 = js
            }
        }
    }

    private fun dibujarNotasQueCaen(d: Float, e: Float) {
        val modo = partida.modo
        if (!modo.enPrimeraPersona || modo.mezcla <= 0.05f || e <= 0.05f) return
        if (partida.fuenteDeLasCaidas == Partida.FUENTE_NINGUNA) return
        val n = partida.cantidadDeNotasCayendo
        if (n <= 0) return
        val a = modo.mezcla
        val division = partida.divisionDeTeclas
        val rxTecla = RutaDeToques.mediaAnchoDeTeclaDividida(ancho, division)
        val ryTecla = RutaDeToques.mediaAltoDeTecla(alto)
        val cyTecla = RutaDeToques.yCentroDeTecla(alto)
        val recorrido = 1f - MundoLateral.X_JUGADOR
        formas.flush()
        aplicarZoom(1f)
        for (i in 0 until n) {
            val k = partida.teclaDeNotaCayendo(i)
            if (k !in 0 until RutaDeToques.CARRILES || (k == 1 && partida.carrilesActivos < 3) || (k == NivelDeTeclas.CARRIL_DIVIDIDO && !partida.hayCuatroTeclas)) continue
            val p = partida.progresoDeNotaCayendo(i)
            val estado = partida.estadoDeNotaCayendo(i)
            val desvanece = partida.desvanecimientoDeNotaCayendo(i)
            val carril = RutaDeToques.yDeCarrilDividido(k, division)
            val teclaX = xDeTecla(k)
            val inclinacion = RutaDeToques.inclinacionDeTecla(teclaX, ancho, alto)
            proyectar(MundoLateral.X_JUGADOR, carril, e)
            val aterrizajeX = px
            val aterrizajeY = py
            proyectar(1f - p * recorrido, carril, e)
            val ajuste = e * p * p
            val x = px + (teclaX - aterrizajeX) * ajuste
            val y = py + (cyTecla - aterrizajeY) * ajuste
            val cerca = (pesc / CascadaDelPiano.ESCALA_CERCA).coerceIn(0.2f, 1.2f)
            val rx = max(2f * d, rxTecla * PistaRecta.PROPORCION_DE_NOTA * pesc)
            val ry = max(2f * d, ryTecla * PistaRecta.PROPORCION_DE_NOTA * pesc)
            val t = tinteDeTecla(k)
            var r = t[0]
            var g = t[1]
            var b = t[2]
            var alfa = min(1f, p * 6f) * 0.9f * a
            if (estado == NotaPredicha.CONFIRMADA) {
                r += (1f - r) * 0.5f
                g += (1f - g) * 0.5f
                b += (1f - b) * 0.5f
                alfa = a
            } else if (estado == NotaPredicha.FALLIDA) {
                r = r * 0.5f + 0.25f
                g = g * 0.5f + 0.25f
                b = b * 0.5f + 0.25f
                alfa *= (1f - desvanece) * 0.7f
            }
            if (alfa <= 0.01f) continue
            if (estado != NotaPredicha.FALLIDA) {
                val llegada = ((p - 0.6f) / 0.4f).coerceIn(0f, 1f)
                if (llegada > cercaniaDeNota[k]) cercaniaDeNota[k] = llegada
            }
            val largo = partida.largoDeNotaCayendo(i)
            if (largo > 0f && estado != NotaPredicha.FALLIDA) {
                val pf = max(0f, p - min(largo, LARGO_MAXIMO_DE_LA_COLA))
                proyectar(1f - pf * recorrido, carril, e)
                val ajusteF = e * pf * pf
                val xf = px + (teclaX - aterrizajeX) * ajusteF
                val yf = py + (cyTecla - aterrizajeY) * ajusteF
                formas.setColor(r, g, b, 0.32f * alfa)
                formas.rectLine(x, y, xf, yf, max(1.5f * d, 2f * PistaRecta.MEDIA_COLA * ancho / PistaRecta.ANCHO * pesc))
            }
            if (estado != NotaPredicha.FALLIDA) {
                val acerca = ((p - 0.7f) / 0.3f).coerceIn(0f, 1f)
                formas.setColor(1f, 1f, 1f, (0.12f + 0.7f * acerca) * a)
                romboAMano(teclaX, cyTecla, rxTecla * 1.1f, ryTecla * 1.1f, 90 + k, (1.2f + 1.8f * acerca) * d, 1f, ryTecla * 1.1f * inclinacion)
            }
            formas.setColor(r, g, b, 0.3f * alfa)
            rellenoDeRombo(x, y, rx, ry, ry * inclinacion)
            formas.setColor(r, g, b, alfa)
            romboAMano(x, y, rx, ry, 80 + k, (1.3f + 1.3f * cerca) * d, 1f, ry * inclinacion)
            formas.setColor(1f, 1f, 1f, 0.7f * alfa)
            formas.circle(x, y, max(1.5f * d, rx * 0.16f), 8)
            if (nivelDeCalidad < 2 && estado != NotaPredicha.FALLIDA) {
                val lado = rx * 2.2f
                encolarBrillo(false, x - lado, y - lado, lado * 2f, lado * 2f, r, g, b, (0.2f + 0.3f * p) * a)
            }
        }
        formas.flush()
        aplicarZoom(zoomDelCuadro)
    }

    private fun alfaDelJugador(): Float =
        if (partida.invulnerable && ((partida.tiempoMs / 100.0).toInt() % 2 == 0)) 0.3f else 1f

    private fun fondo(hilo: Hilo, d: Float, e: Float, a: Float) {
        if (hilo.cantidad < 2 || a <= 0.01f) return
        formas.setColor(VIOLETA_R, VIOLETA_G, VIOLETA_B, 0.30f * a * atenuacionDelMenu * luzDeLasLineas(e))
        proyectar(hilo.x(0), hilo.y(0), e)
        var ax = px
        var ay = py
        for (i in 1 until hilo.cantidad) {
            proyectar(hilo.x(i), hilo.y(i), e)
            formas.rectLine(ax, ay, px, py, max(0.8f, 1.2f * d * pesc))
            ax = px
            ay = py
        }
    }

    private fun yMezclada(hilo: Hilo, perfil: Perfil, i: Int, abajo: Boolean, m: Float): Float {
        if (m <= 0f || perfil.cantidad != hilo.cantidad) return hilo.y(i)
        val terreno = if (abajo) perfil.suelo(i) else perfil.techo(i)
        return hilo.y(i) + (terreno - hilo.y(i)) * m
    }

    private fun luzDeLasLineas(e: Float): Float = 1f - (1f - LUZ_DE_LAS_LINEAS) * (1f - e)

    private fun hilo(hilo: Hilo, perfil: Perfil, abajo: Boolean, m: Float, r: Float, g: Float, b: Float, d: Float, e: Float) {
        if (hilo.cantidad < 2) return
        proyectar(hilo.x(0), yMezclada(hilo, perfil, 0, abajo, m), e)
        var ax = px
        var ay = py
        var sa = pesc
        val luz = luzDeLasLineas(e)
        for (i in 1 until hilo.cantidad) {
            proyectar(hilo.x(i), yMezclada(hilo, perfil, i, abajo, m), e)
            val escala = 0.5f * (sa + pesc)
            if (nivelDeCalidad < 2) {
                formas.setColor(r, g, b, 0.09f * atenuacionDelMenu * luz)
                formas.rectLine(ax, ay, px, py, 7f * d * escala)
            }
            formas.setColor(r, g, b, atenuacionDelMenu * luz)
            formas.rectLine(ax, ay, px, py, max(0.9f, 1.6f * d * escala))
            ax = px
            ay = py
            sa = pesc
        }
    }

    private fun terreno(mundo: MundoLateral, m: Float, d: Float) {
        val perfil = mundo.perfil
        if (perfil.cantidad < 2) return
        for (i in 0 until perfil.cantidad - 1) {
            val x0 = perfil.x(i) * ancho
            val x1 = perfil.x(i + 1) * ancho
            val s0 = perfil.suelo(i) * alto
            val s1 = perfil.suelo(i + 1) * alto
            val t0 = perfil.techo(i) * alto
            val t1 = perfil.techo(i + 1) * alto
            formas.setColor(VERDE_R, VERDE_G, VERDE_B, 0.10f * m * atenuacionDelMenu)
            formas.triangle(x0, 0f, x1, 0f, x0, s0)
            formas.triangle(x1, 0f, x1, s1, x0, s0)
            formas.setColor(CIAN_R, CIAN_G, CIAN_B, 0.10f * m * atenuacionDelMenu)
            formas.triangle(x0, alto, x1, alto, x0, t0)
            formas.triangle(x1, alto, x1, t1, x0, t0)
        }
        for (i in 1 until perfil.cantidad - 1) {
            if (perfil.espinaDeSuelo(i)) {
                formas.setColor(1f, 1f, 1f, 0.55f * m * atenuacionDelMenu)
                formas.triangle(perfil.x(i - 1) * ancho, perfil.suelo(i - 1) * alto, perfil.x(i) * ancho, perfil.suelo(i) * alto, perfil.x(i + 1) * ancho, perfil.suelo(i + 1) * alto)
            }
            if (perfil.espinaDeTecho(i)) {
                formas.setColor(1f, 1f, 1f, 0.55f * m * atenuacionDelMenu)
                formas.triangle(perfil.x(i - 1) * ancho, perfil.techo(i - 1) * alto, perfil.x(i) * ancho, perfil.techo(i) * alto, perfil.x(i + 1) * ancho, perfil.techo(i + 1) * alto)
            }
        }
    }

    private fun dibujarObstaculos() {
        if (partida.cantidadDeObstaculos == 0) return
        val d = Gdx.graphics.density
        val e = partida.modo.mezcla
        for (i in partida.cantidadDeObstaculos - 1 downTo 0) {
            val xn = partida.xDelObstaculo(i)
            if (xn > 1.15f) continue
            proyectar(xn, partida.yDelObstaculo(i), e)
            val cx = px
            val cy = py
            val rx = partida.radioDelObstaculo(i) * (alto + (CARRETERA * ancho - alto) * e) * pesc
            val ry = partida.radioDelObstaculo(i) * alto * pesc
            val resuelto = partida.resueltoElObstaculo(i)
            val desvanecer = if (resuelto) 0.3f else 1f
            if (!partida.solidoElObstaculo(i)) {
                val p = partida.progresoDelAviso(i)
                val escala = 0.35f + 0.65f * p
                aro(cx, cy, rx * escala, ry * escala, NARANJA_R, NARANJA_G, NARANJA_B, (0.25f + 0.6f * p) * desvanecer, 2f * d * pesc, partida.idDelObstaculo(i))
                aro(cx, cy, rx, ry, NARANJA_R, NARANJA_G, NARANJA_B, 0.18f * desvanecer, 1.2f * d * pesc, partida.idDelObstaculo(i) + 50)
            } else {
                aro(cx, cy, rx, ry, NARANJA_R, NARANJA_G, NARANJA_B, 0.12f * desvanecer, 5f * d * pesc, partida.idDelObstaculo(i))
                val dibObstaculo = dibujosDeObstaculos[partida.idDelObstaculo(i) % dibujosDeObstaculos.size]
                val latido = VibracionDeObstaculos.escalaDeDibujo(dibObstaculo.radioMaximo, ciclo.mundo.pulso)
                dibujarDibujo(dibObstaculo, cx, cy, latido * rx, latido * ry, partida.idDelObstaculo(i) * 0.7f, false, partida.idDelObstaculo(i), true, NARANJA_R, NARANJA_G, NARANJA_B, 0.95f * desvanecer, 0.45f * d * pesc)
            }
        }
    }

    private fun aro(cx: Float, cy: Float, rx: Float, ry: Float, r: Float, g: Float, b: Float, a: Float, grosor: Float, semilla: Int = 0) {
        formas.setColor(r, g, b, a)
        var ax = 0f
        var ay = 0f
        val tope = TrazoAMano.radioMaximo(amplitud)
        for (k in 0..PUNTOS_DEL_CIRCULO) {
            val f = TrazoAMano.radio(k * 6.2831855f / PUNTOS_DEL_CIRCULO, semilla, tiempoMano, amplitud) / tope
            val x = cx + cosenosDelCirculo[k] * rx * f
            val y = cy + senosDelCirculo[k] * ry * f
            if (k > 0) formas.rectLine(ax, ay, x, y, max(0.8f, grosor))
            ax = x
            ay = y
        }
    }

    private fun dibujarBrillos() {
        val mundo = ciclo.mundo
        val d = Gdx.graphics.density
        val e = partida.modo.mezcla
        val m = partida.modo.mezclaOla
        lote.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE)
        lote.begin()

        for (i in 0 until cantidadDeBrillos) {
            val c = brilloColor[i]
            lote.setColor(c[0], c[1], c[2], c[3])
            lote.draw(if (brilloEsDestello[i]) destello else brillo, brilloX[i], brilloY[i], brilloAncho[i], brilloAlto[i])
        }
        cantidadDeBrillos = 0

        puntos(mundo.inferior, mundo.perfil, true, m, VERDE_R, VERDE_G, VERDE_B, d, e)
        puntos(mundo.superior, mundo.perfil, false, m, NARANJA_R, NARANJA_G, NARANJA_B, d, e)

        for (i in 0 until partida.cantidadDeObstaculos) {
            val xn = partida.xDelObstaculo(i)
            if (xn > 1.15f || partida.resueltoElObstaculo(i)) continue
            proyectar(xn, partida.yDelObstaculo(i), e)
            val rx = partida.radioDelObstaculo(i) * (alto + (CARRETERA * ancho - alto) * e) * pesc
            val ry = partida.radioDelObstaculo(i) * alto * pesc
            val cercania = if (partida.solidoElObstaculo(i)) 1f else partida.progresoDelAviso(i)
            lote.setColor(NARANJA_R, NARANJA_G, NARANJA_B, 0.12f + 0.3f * cercania)
            lote.draw(brillo, px - rx * 2f, py - ry * 2f, rx * 4f, ry * 4f)
        }

        for (i in 0 until particulas.cantidad) {
            val vida = particulas.vida(i)
            val lado = (10f + 22f * vida) * d
            lote.setColor(VERDE_R, VERDE_G, VERDE_B, vida)
            lote.draw(brillo, particulas.x(i) - lado / 2f, particulas.y(i) - lado / 2f, lado, lado)
            if (nivelDeCalidad >= 2 || e > 0.5f) continue
            lote.setColor(1f, 1f, 1f, vida * 0.8f)
            lote.draw(destello, particulas.x(i) - lado * 0.7f, particulas.y(i) - lado * 0.7f, lado * 1.4f, lado * 1.4f)
        }
        lote.end()
    }

    private fun puntos(hilo: Hilo, perfil: Perfil, abajo: Boolean, m: Float, r: Float, g: Float, b: Float, d: Float, e: Float) {
        val pulso = ciclo.mundo.pulso
        for (i in 0 until hilo.cantidad) {
            proyectar(hilo.x(i), yMezclada(hilo, perfil, i, abajo, m), e)
            val lado = 22f * d * pesc
            lote.setColor(r, g, b, 0.22f * atenuacionDelMenu)
            lote.draw(brillo, px - lado / 2f, py - lado / 2f, lado, lado)
            val centro = 7f * d * pesc
            lote.setColor(0.6f + 0.4f * r, 0.6f + 0.4f * g, 0.6f + 0.4f * b, 0.95f * atenuacionDelMenu)
            lote.draw(brillo, px - centro / 2f, py - centro / 2f, centro, centro)
            val esEspina = e < 0.5f && m > 0.5f && perfil.cantidad == hilo.cantidad &&
                (if (abajo) perfil.espinaDeSuelo(i) else perfil.espinaDeTecho(i))
            if (esEspina) {
                val estrella = 44f * d * pesc
                lote.setColor(1f, 1f, 1f, 0.9f * m * atenuacionDelMenu)
                lote.draw(destello, px - estrella / 2f, py - estrella / 2f, estrella, estrella)
            } else if (e < 0.5f && i == hilo.cantidad - 1 && pulso > 0.05f) {
                val estrella = (30f + 40f * pulso) * d * pesc
                lote.setColor(r, g, b, 0.9f * pulso * atenuacionDelMenu)
                lote.draw(destello, px - estrella / 2f, py - estrella / 2f, estrella, estrella)
            }
        }
    }

    private fun actualizarRastro(segundos: Float) {
        if (partida.modo.mezclaOla <= 0.5f) {
            rastroListo = 0
            return
        }
        relojDelRastro += segundos
        if (relojDelRastro >= PASO_DEL_RASTRO) {
            relojDelRastro = 0f
            for (i in PUNTOS_DEL_RASTRO - 1 downTo 1) rastro[i] = rastro[i - 1]
            rastro[0] = partida.ola.y
            if (rastroListo < PUNTOS_DEL_RASTRO) rastroListo++
        }
    }

    private fun dibujarJugador() {
        val d = Gdx.graphics.density
        val e = partida.modo.mezcla
        val mo = partida.modo.mezclaOla
        val mm = partida.modo.mezclaMonigote
        proyectar(MundoLateral.X_JUGADOR, partida.yDelJugador, e)
        val cx = px
        val cy = py + e * alto * 0.03f
        val alfa = alfaDelJugador() * atenuacionDelMenu
        val aOrbe = max(0f, 1f - mo - mm - e) * alfa
        val aOla = mo * alfa
        val aMonigote = mm * alfa
        if (aOrbe > 0.01f) dibujarPoligono(cx, cy, aOrbe, d, e)
        if (aOla > 0.01f) dibujarTriangulo(cx, cy, aOla, d)
        if (aMonigote > 0.01f) dibujarMonigote(cx, cy, aMonigote, d)
        val radioDelEstado = (if (mo > 0.5f) partida.ola.radio else Partida.R_JUGADOR) * alto
        if (partida.efectos.alguno) pintorDeOrbes.estadoDelJugador(partida.efectos, cx, cy, radioDelEstado, reloj, alfa, d)
        if (zen && alfa > 0.01f && e < 0.5f) pintorDeOrbes.ondasDeZen(cx, cy, radioDelEstado, reloj, alfa, d)
    }

    private fun encolarBrillo(destelloEnVezDeBrillo: Boolean, x: Float, y: Float, ancho: Float, alto: Float, r: Float, g: Float, b: Float, a: Float) {
        if (cantidadDeBrillos >= MAXIMO_DE_BRILLOS) return
        val i = cantidadDeBrillos++
        brilloEsDestello[i] = destelloEnVezDeBrillo
        brilloX[i] = x
        brilloY[i] = y
        brilloAncho[i] = ancho
        brilloAlto[i] = alto
        val c = brilloColor[i]
        c[0] = r
        c[1] = g
        c[2] = b
        c[3] = a
    }

    private fun dibujarPoligono(cx: Float, cy: Float, a: Float, d: Float, e: Float) {
        val mundo = ciclo.mundo
        val n = partida.vertices
        val tamano = alto * TAMANO_DEL_JUGADOR
        val aplastado = apretado * apretado
        val ancha = (1f + (R_JUGADOR_X_FP * ancho / (alto * TAMANO_DEL_JUGADOR * 0.8f) - 1f) * e) * (1f + 0.22f * aplastado)
        val alta = 1f - 0.18f * aplastado
        val temblor = tamano * 0.035f * amplitud
        val balanceo = 0.14f * sin(ritmoVisual.fase)
        val cb = cos(balanceo)
        val sb = sin(balanceo)
        for (i in 0 until n) {
            val ri = mundo.radio(i * mundo.puntosDelPoligono / n) * tamano
            val ux = cosenos[n][i] * cb - senos[n][i] * sb
            val uy = cosenos[n][i] * sb + senos[n][i] * cb
            verticesDelPoligonoX[i] = cx + ux * ri * ancha + TrazoAMano.ondulacion(i * 0.9f, 31, ritmoVisual.reloj) * temblor
            verticesDelPoligonoY[i] = cy + uy * ri * alta + TrazoAMano.ondulacion(i * 0.9f + 7f, 32, ritmoVisual.reloj) * temblor
        }
        val conHalo = nivelDeCalidad < 2
        for (i in 0 until n) {
            val j = (i + 1) % n
            val xi = verticesDelPoligonoX[i]
            val yi = verticesDelPoligonoY[i]
            val xj = verticesDelPoligonoX[j]
            val yj = verticesDelPoligonoY[j]
            if (conHalo) {
                formas.setColor(VERDE_R, VERDE_G, VERDE_B, (0.14f + 0.12f * mundo.pulso) * a)
                trazo(xi, yi, xj, yj, 9f * d)
            }
            formas.setColor(1f, 1f, 1f, a)
            trazo(xi, yi, xj, yj, 2.2f * d)
            formas.setColor(1f, 1f, 1f, 0.18f * a)
            formas.rectLine(cx, cy, xi, yi, d)
        }
        for (g in 0 until partida.grietas) {
            val angulo = 0.7f + g * 2.3f
            val coa = cos(angulo)
            val sia = sin(angulo)
            var ax = cx
            var ay = cy
            for (k in 1..3) {
                val radio = tamano * (0.35f * k)
                val desvio = (if ((g + k) % 2 == 0) 1f else -1f) * tamano * 0.14f
                val x = cx + coa * radio * ancha - sia * desvio
                val y = cy + sia * radio + coa * desvio
                formas.setColor(1f, 1f, 1f, 0.95f * a)
                formas.rectLine(ax, ay, x, y, 1.8f * d)
                if (conHalo) {
                    formas.setColor(ROJO_R, ROJO_G, ROJO_B, 0.4f * a)
                    formas.rectLine(ax, ay, x, y, 5f * d)
                }
                ax = x
                ay = y
            }
        }

        val halo = 28f * d
        val estrella = (22f + 10f * mundo.pulso) * d
        for (i in 0 until n) {
            val x = verticesDelPoligonoX[i]
            val y = verticesDelPoligonoY[i]
            encolarBrillo(false, x - halo / 2f, y - halo / 2f, halo, halo, VERDE_R, VERDE_G, VERDE_B, 0.45f * a)
            encolarBrillo(true, x - estrella / 2f, y - estrella / 2f, estrella, estrella, 1f, 1f, 1f, a)
        }
        if (conHalo) {
            val aura = tamano * (3f + 2f * mundo.pulso)
            encolarBrillo(false, cx - aura * ancha, cy - aura, aura * 2f * ancha, aura * 2f, VERDE_R, VERDE_G, VERDE_B, (0.10f + 0.25f * mundo.pulso + 0.03f * sin(ritmoVisual.reloj * 2.2f)) * a)
        }
    }

    private fun dibujarOrbeDeSonido(a: Float, d: Float) {
        val mundo = ciclo.mundo
        val onda = ciclo.onda
        val n = onda.puntos
        val cx = ruta.orbeX
        val cy = ruta.orbeY
        val radio = ruta.orbeR
        val nucleo = radio * 0.36f
        val anillo = radio * (0.66f + 0.05f * mundo.pulso)
        if (cosenosDelOrbe.size != n) {
            cosenosDelOrbe = FloatArray(n) { cos((2.0 * PI * it / n - PI / 2)).toFloat() }
            senosDelOrbe = FloatArray(n) { sin((2.0 * PI * it / n - PI / 2)).toFloat() }
        }
        val conHalo = nivelDeCalidad < 2
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE)
        empezarFormas()
        var ax = 0f
        var ay = 0f
        for (i in 0..n) {
            val k = i % n
            val r = anillo * (1f + 0.38f * onda.amplitud(k) + 0.025f * amplitud * TrazoAMano.ondulacion(k * 0.25f, 120, ritmoVisual.reloj))
            val x = cx + cosenosDelOrbe[k] * r
            val y = cy + senosDelOrbe[k] * r
            if (i > 0) {
                if (conHalo) {
                    formas.setColor(VERDE_R, VERDE_G, VERDE_B, 0.24f * a)
                    formas.rectLine(ax, ay, x, y, 6f * d)
                }
                formas.setColor(0.85f, 1f, 0.93f, a)
                formas.rectLine(ax, ay, x, y, 1.8f * d)
            }
            ax = x
            ay = y
        }
        formas.end()
        lote.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE)
        lote.begin()
        lote.setColor(VERDE_R, VERDE_G, VERDE_B, (0.45f + 0.3f * mundo.pulso) * a)
        lote.draw(brillo, cx - nucleo * 3f, cy - nucleo * 3f, nucleo * 6f, nucleo * 6f)
        lote.setColor(1f, 1f, 1f, 0.95f * a)
        lote.draw(brillo, cx - nucleo, cy - nucleo, nucleo * 2f, nucleo * 2f)
        lote.end()
    }

    private fun dibujarTriangulo(cx: Float, cy: Float, a: Float, d: Float) {
        val tam = alto * 0.04f * partida.ola.tamano.escala
        val subiendo = partida.ola.subiendo
        val vertical = if (partida.nave) partida.ola.velocidadVertical else (if (subiendo) 1f else -1f) * partida.velocidadDeLaOla
        val anguloMeta = atan2(vertical * alto, ciclo.mundo.velocidad * ancho)
        anguloDeLaOla += (anguloMeta - anguloDeLaOla) * (1f - exp(-min(Gdx.graphics.deltaTime, 0.1f) / SEGUNDOS_DE_GIRO_DE_LA_OLA))
        val angulo = anguloDeLaOla
        val visibleDelRastro = if (partida.nave) 0.22f else 1f
        val ca = cos(angulo)
        val sa = sin(angulo)
        val conHalo = nivelDeCalidad < 2
        val atras = if (partida.nave) tam * 1.6f else tam * 2.6f * 0.43f
        val colaX = cx - ca * atras
        val colaY = cy - sa * atras
        var ax = colaX
        var ay = colaY
        val paso = PASO_DEL_RASTRO * ciclo.mundo.velocidad * ancho
        for (i in 0 until rastroListo) {
            val x = cx - (i + relojDelRastro / PASO_DEL_RASTRO) * paso
            if (x >= colaX) continue
            val y = rastro[i] * alto
            val fade = 1f - i.toFloat() / PUNTOS_DEL_RASTRO
            if (conHalo) {
                formas.setColor(CIAN_R, CIAN_G, CIAN_B, 0.25f * fade * a * visibleDelRastro)
                formas.rectLine(ax, ay, x, y, 9f * d)
            }
            formas.setColor(0.8f, 1f, 1f, 0.95f * fade * a * visibleDelRastro)
            formas.rectLine(ax, ay, x, y, 2.4f * d)
            ax = x
            ay = y
        }
        if (partida.nave) {
            val lado = tam * 0.95f
            val ux = ca * lado
            val uy = sa * lado
            val vx = -sa * lado
            val vy = ca * lado
            val dibNave = Dibujos.de("ship")
            val anchoNave = tam * 3.4f
            val altoNave = anchoNave * dibNave.alto / dibNave.ancho
            dibujarDibujo(
                dibNave, cx, cy, anchoNave, altoNave, angulo, partida.ola.invertida, 17, false,
                CIAN_R, CIAN_G, CIAN_B, 0.14f * a, 3.2f * d,
                1f, 1f, 1f, a, 1.0f * d,
            )
            if (subiendo) {
                val titileo = 1f + 0.18f * sin(reloj * 55f)
                val bx = cx - ux * 1.28f
                val by = cy - uy * 1.28f
                val largo = lado * 0.95f * titileo
                val anchoLlama = lado * 0.3f
                formas.setColor(NARANJA_R, NARANJA_G, NARANJA_B, 0.85f * a)
                formas.triangle(bx + vx * anchoLlama / lado, by + vy * anchoLlama / lado, bx - vx * anchoLlama / lado, by - vy * anchoLlama / lado, bx - ux * largo / lado, by - uy * largo / lado)
                formas.setColor(1f, 0.95f, 0.55f, 0.9f * a)
                formas.triangle(bx + vx * anchoLlama * 0.5f / lado, by + vy * anchoLlama * 0.5f / lado, bx - vx * anchoLlama * 0.5f / lado, by - vy * anchoLlama * 0.5f / lado, bx - ux * largo * 0.55f / lado, by - uy * largo * 0.55f / lado)
            }
            val aura = tam * 4f
            encolarBrillo(false, cx - aura / 2f, cy - aura / 2f, aura, aura, CIAN_R, CIAN_G, CIAN_B, 0.3f * a)
            return
        }
        val dibOla = Dibujos.de("wave")
        val anchoOla = tam * 2.6f
        val altoOla = anchoOla * dibOla.alto / dibOla.ancho
        val invertida = partida.ola.invertida
        dibujarDibujo(
            dibOla, cx, cy, anchoOla, altoOla, angulo, invertida, 11, false,
            CIAN_R, CIAN_G, CIAN_B, 0.12f * a, 3.5f * d,
            1f, 1f, 1f, a, 1.0f * d,
        )
        val halo = tam * 5f
        encolarBrillo(false, cx - halo / 2f, cy - halo / 2f, halo, halo, CIAN_R, CIAN_G, CIAN_B, 0.4f * a)
    }

    private fun dibujarSeguidor() {
        val lista = partida.seguidores.lista
        for (n in lista.indices) dibujarUnSeguidor(lista[n], n)
    }

    private fun dibujarBalasDeLaNave() {
        val balas = partida.balas
        val m = partida.modo.mezclaOla
        if (!partida.nave || m < 0.01f || balas.cantidad == 0) return
        val d = Gdx.graphics.density
        val r = BalasDeLaNave.RADIO_BALA * alto
        for (i in 0 until balas.cantidad) {
            val x = balas.x(i) * ancho
            if (x > ancho * 1.1f) continue
            val a = (if (balas.resuelta(i)) 0.35f else 1f) * m
            formas.setColor(CIAN_R, CIAN_G, CIAN_B, 0.22f * a)
            formas.rectLine(x, balas.bandaBaja(i) * alto, x, balas.bandaAlta(i) * alto, 3f * d)
            if (balas.hayBajaEn(i)) dibujarUnaBala(x, balas.yBaja(i) * alto, r, a, d, balas.id(i))
            if (balas.hayAltaEn(i)) dibujarUnaBala(x, balas.yAlta(i) * alto, r, a, d, balas.id(i) + 1)
        }
    }

    private fun dibujarUnaBala(cx: Float, cy: Float, r: Float, a: Float, d: Float, semilla: Int) {
        formas.setColor(NARANJA_R, NARANJA_G, NARANJA_B, 0.16f * a)
        formas.circle(cx, cy, r * 1.6f, 14)
        val giro = reloj * 5f + semilla * 1.3f
        for (k in 0 until 4) {
            val ang = giro + k * 1.5707964f
            val ca = cos(ang)
            val sa = sin(ang)
            formas.setColor(1f, 0.72f, 0.28f, 0.95f * a)
            formas.triangle(
                cx + ca * r * 1.2f, cy + sa * r * 1.2f,
                cx + cos(ang + 1.2f) * r * 0.45f, cy + sin(ang + 1.2f) * r * 0.45f,
                cx + cos(ang - 1.2f) * r * 0.45f, cy + sin(ang - 1.2f) * r * 0.45f,
            )
        }
        formas.setColor(1f, 1f, 1f, 0.95f * a)
        formas.circle(cx, cy, r * 0.32f, 8)
        encolarBrillo(false, cx - r * 2.4f, cy - r * 2.4f, r * 4.8f, r * 4.8f, NARANJA_R, NARANJA_G, NARANJA_B, 0.35f * a)
    }

    private fun dibujarOrbesAtacantes() {
        val o = partida.orbes
        if (o.cantidadDeOrbes == 0 && o.cantidadDeDisparos == 0) return
        val v = max(0f, 1f - partida.modo.mezcla - partida.modo.mezclaMonigote)
        if (v < 0.01f) return
        val d = Gdx.graphics.density
        val jx = MundoLateral.X_JUGADOR * ancho
        val jy = partida.yDelJugador * alto
        val r = OrbesAtacantes.RADIO_DEL_ORBE * alto
        for (i in 0 until o.cantidadDeOrbes) {
            val tipo = o.tipoDelOrbe(i)
            val cx = o.xDelOrbe(i) * ancho
            val cy = o.yDelOrbe(i) * alto
            val a = o.visibilidadDelOrbe(i) * v
            val cargando = o.faseDelOrbe(i) == OrbesAtacantes.FASE_CARGANDO
            val hx = jx - cx
            val hy = jy - cy
            val hl = max(hypot(hx, hy), 1f)
            pintorDeOrbes.orbe(tipo, cx, cy, r, a, o.cargaDelOrbe(i), cargando, hx / hl, hy / hl, reloj, d)
        }
        for (i in 0 until o.cantidadDeDisparos) {
            val x = o.xDelDisparo(i) * ancho
            val y = o.yDelDisparo(i) * alto
            when (o.tipoDelDisparo(i)) {
                OrbesAtacantes.DISPARO_ANILLO -> pintorDeOrbes.anilloMorado(
                    o.origenXDelDisparo(i) * ancho, o.origenYDelDisparo(i) * alto, o.radioDelDisparo(i) * alto,
                    o.anguloDelDisparo(i), o.huecoDelDisparo(i), o.escalaDelDisparo(i), o.edadDelDisparo(i), v, alto, reloj, d,
                )
                OrbesAtacantes.DISPARO_DARDO -> pintorDeOrbes.bolaDeFuego(x, y, o.anguloDelDisparo(i), o.escalaDelDisparo(i), o.edadDelDisparo(i), v, alto, d)
                else -> pintorDeOrbes.cristalDeHielo(x, y, o.anguloDelDisparo(i), o.escalaDelDisparo(i), o.edadDelDisparo(i), v, alto, d)
            }
        }
    }

    private fun dibujarAvisoDeEntrada(s: Seguidor, d: Float, e: Float) {
        val k = s.avisoDeEntrada
        if (k <= 0f) return
        val aspecto = partida.aspecto
        val ex = s.entradaX.coerceIn(0.03f, 0.97f)
        val ey = s.entradaY.coerceIn(0.04f, 0.96f)
        val nx = if (s.borde == 2) 1f else if (s.borde == 3) -1f else 0f
        val ny = if (s.borde == 0) -1f else if (s.borde == 1) 1f else 0f
        proyectar(ex, ey, e)
        val x0 = px
        val y0 = py
        val escala = pesc
        proyectar(ex + nx * 0.1f / aspecto, ey + ny * 0.1f, e)
        val vx = px - x0
        val vy = py - y0
        val pulso = 0.55f + 0.45f * abs(sin((partida.tiempoMs / 1000.0).toFloat() * 20f))
        val a = (0.2f + 0.6f * k) * pulso
        formas.setColor(SEGUIDOR_R, SEGUIDOR_G, SEGUIDOR_B, a)
        trazo(x0, y0, px, py, 3f * d * escala)
        trazo(px, py, px - (vx * 0.8776f - vy * 0.4794f) * 0.5f, py - (vx * 0.4794f + vy * 0.8776f) * 0.5f, 3f * d * escala)
        trazo(px, py, px - (vx * 0.8776f + vy * 0.4794f) * 0.5f, py - (-vx * 0.4794f + vy * 0.8776f) * 0.5f, 3f * d * escala)
        val radio = Seguidor.RADIO * alto * escala * (2.4f - 1.0f * k)
        aro(x0, y0, radio, radio, SEGUIDOR_R, SEGUIDOR_G, SEGUIDOR_B, a, 2f * d * escala)
    }

    private fun dibujarRastroDelSeguidor(s: Seguidor, cx: Float, cy: Float, d: Float, e: Float, escala: Float, fantasma: Float, indice: Int) {
        val cantidad = s.cantidadDeRastro
        if (cantidad < 2) return
        var antesX = cx
        var antesY = cy
        for (i in 0 until cantidad) {
            val f = 1f - i / cantidad.toFloat()
            proyectar(s.rastroX(i), s.rastroY(i), e)
            val tx = px + TrazoAMano.ondulacion(i * 1.3f, 60 + indice, tiempoMano) * 1.5f * d
            val ty = py + TrazoAMano.ondulacion(i * 1.3f + 7f, 70 + indice, tiempoMano) * 1.5f * d
            formas.setColor(SEGUIDOR_R, 0.6f, SEGUIDOR_B, 0.32f * f * fantasma)
            trazo(antesX, antesY, tx, ty, 2.6f * f * d * escala)
            antesX = tx
            antesY = ty
        }
    }

    private fun dibujarUnSeguidor(s: Seguidor, indice: Int) {
        val d = Gdx.graphics.density
        val e = partida.modo.mezcla
        if (s.fase == FaseDelSeguidor.AUSENTE) {
            dibujarAvisoDeEntrada(s, d, e)
            return
        }
        proyectar(s.x, s.y, e)
        val cx = px
        val cy = py
        val escala = pesc
        val rx = Seguidor.RADIO * (alto + (CARRETERA * ancho - alto) * e) * escala
        val ry = Seguidor.RADIO * alto * escala
        val reloj = (partida.tiempoMs / 1000.0).toFloat()
        val fantasma = if (s.fase == FaseDelSeguidor.SIGUIENDO || s.fase == FaseDelSeguidor.SALIENDO) 0.45f else 1f
        dibujarRastroDelSeguidor(s, cx, cy, d, e, escala, fantasma, indice)
        val visibleLaMira = MiraDelSeguidor.visible(s.fase, s.segundosEnLaFase)
        var rumboX = cos(s.anguloVisual)
        var rumboY = sin(s.anguloVisual)
        if (visibleLaMira || MiraDelSeguidor.intensidadDeEstelas(s.fase, s.segundosEnLaFase) > 0f) {
            proyectar(s.x + cos(s.angulo) * 0.1f / partida.aspecto, s.y + sin(s.angulo) * 0.1f, e)
            val vx = px - cx
            val vy = py - cy
            val vl = hypot(vx, vy)
            if (vl > 1e-3f) {
                rumboX = vx / vl
                rumboY = vy / vl
            }
        }
        if (visibleLaMira) {
            val narizX = cx + rumboX * rx * 2.6f
            val narizY = cy + rumboY * rx * 2.6f
            proyectar(MundoLateral.X_JUGADOR, partida.yDelJugador, e)
            val jx = px
            val jy = py + e * alto * 0.03f
            val radioDelJugador = (if (partida.modo.mezclaOla > 0.5f) partida.ola.radio else Partida.R_JUGADOR) * alto * pesc
            val largo = MiraDelSeguidor.largoDeLaLinea(hypot(jx - narizX, jy - narizY), radioDelJugador, s.segundosEnLaFase)
            pintorDeOrbes.miraDelSeguidor(
                jx, jy, radioDelJugador, MiraDelSeguidor.escala(s.fase, s.segundosEnLaFase), MiraDelSeguidor.alfa(s.fase, s.segundosEnLaFase),
                narizX, narizY, rumboX, rumboY, largo, MiraDelSeguidor.alfaDeLaLinea(s.fase, s.segundosEnLaFase),
                reloj, SEGUIDOR_R, SEGUIDOR_G, SEGUIDOR_B, d,
            )
        }
        pintorDeOrbes.estelasDelSeguidor(
            cx - rumboX * rx * 2.2f, cy - rumboY * rx * 2.2f, rumboX, rumboY, ry * 0.7f, rx * 3.5f,
            MiraDelSeguidor.intensidadDeEstelas(s.fase, s.segundosEnLaFase), SEGUIDOR_R, 0.7f, SEGUIDOR_B, d,
        )
        proyectar(s.x, s.y, e)
        val pulso = if (s.fase == FaseDelSeguidor.AVISO) 1.4f + 0.4f * sin(reloj * 24f) else 1.2f
        if (s.fase != FaseDelSeguidor.SALIENDO) aro(cx, cy, rx * pulso, ry * pulso, SEGUIDOR_R, SEGUIDOR_G, SEGUIDOR_B, 0.3f * fantasma, 2f * d * escala)
        val dibSeguidor = dibujosDeSeguidores[s.modelo]
        val anchoSeguidor = 5.2f * rx
        val altoSeguidor = anchoSeguidor * dibSeguidor.alto / dibSeguidor.ancho
        val estira = s.estiramiento * MiraDelSeguidor.factorDeLanzamiento(s.fase, s.segundosEnLaFase)
        val aplasta = 1f - (estira - 1f) * 0.5f
        dibujarDibujo(
            dibSeguidor, cx, cy, anchoSeguidor, altoSeguidor, s.anguloVisual - PI.toFloat(), false, 23 + s.modelo + 3 * indice, false,
            SEGUIDOR_R, SEGUIDOR_G, SEGUIDOR_B, 0.16f * fantasma, 3.4f * d * escala,
            1f, 0.85f, 0.95f, 0.95f * fantasma, 0.5f * d * escala,
            estira, aplasta, s.faseDeNado, if (s.modelo == 0) SEGUIDOR_ONDA else 0f,
        )
        encolarBrillo(false, cx - rx * 3f, cy - ry * 3f, rx * 6f, ry * 6f, SEGUIDOR_R, SEGUIDOR_G, SEGUIDOR_B, 0.4f * fantasma)
    }

    private fun tinteDeTecla(k: Int): FloatArray {
        if (k != 1 && k != NivelDeTeclas.CARRIL_DIVIDIDO) return tintesDelPiano[k]
        val mitad = if (k == 1) MITAD_ROJA else MITAD_AZUL
        val m = partida.divisionDeTeclas
        val base = tintesDelPiano[1]
        val salida = tintesEnUso[k]
        for (i in 0 until 3) salida[i] = base[i] + (mitad[i] - base[i]) * m
        return salida
    }

    private fun dibujarNotas() {
        val modo = partida.modo
        val a = if (modo.enPrimeraPersona) modo.mezcla else 0f
        if (a <= 0.02f) return
        val d = Gdx.graphics.density
        val division = partida.divisionDeTeclas
        val cy = RutaDeToques.yCentroDeTecla(alto)
        val rx0 = RutaDeToques.mediaAnchoDeTeclaDividida(ancho, division)
        val ry0 = RutaDeToques.mediaAltoDeTecla(alto)
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE)
        empezarFormas()
        for (k in 0 until carrilesVisibles()) {
            val t = tinteDeTecla(k)
            val esDividida = k == NivelDeTeclas.CARRIL_DIVIDIDO
            val activa = (k != 1 || partida.carrilesActivos >= 3) && (!esDividida || partida.hayCuatroTeclas)
            val cx = xDeTecla(k)
            val incl = RutaDeToques.inclinacionDeTecla(cx, ancho, alto)
            val aTecla = if (esDividida) a * division else a
            if (aTecla <= 0.01f) continue
            if (!activa && !esDividida) {
                formas.setColor(t[0], t[1], t[2], 0.3f * a)
                romboPunteado(cx, cy, rx0, ry0, d, ry0 * incl)
                val ly = cy - 4f * d
                formas.setColor(t[0], t[1], t[2], 0.5f * a)
                formas.rectLine(cx - 6f * d, ly, cx + 6f * d, ly, 1.6f * d)
                formas.rectLine(cx - 6f * d, ly - 9f * d, cx + 6f * d, ly - 9f * d, 1.6f * d)
                formas.rectLine(cx - 6f * d, ly, cx - 6f * d, ly - 9f * d, 1.6f * d)
                formas.rectLine(cx + 6f * d, ly, cx + 6f * d, ly - 9f * d, 1.6f * d)
                formas.rectLine(cx - 4f * d, ly, cx - 4f * d, ly + 5f * d, 1.4f * d)
                formas.rectLine(cx + 4f * d, ly, cx + 4f * d, ly + 5f * d, 1.4f * d)
                formas.rectLine(cx - 4f * d, ly + 5f * d, cx + 4f * d, ly + 5f * d, 1.4f * d)
                continue
            }
            val foco = if (partida.carrilEnFoco(k)) 1f else 0.4f
            val luz = luzDeTecla[k]
            val golpe = golpeDeTecla[k]
            val salto = 1f + GOLPE_DE_TECLA * golpe + LUZ_AGRANDA_TECLA * luz
            val rx = rx0 * salto
            val ry = ry0 * salto
            val cerca = cercaniaDeNota[k]
            cercaniaDeNota[k] = 0f
            val claroR = t[0] + (1f - t[0]) * 0.6f
            val claroG = t[1] + (1f - t[1]) * 0.6f
            val claroB = t[2] + (1f - t[2]) * 0.6f
            val mitad = rx * 1.3f
            formas.setColor(claroR, claroG, claroB, (0.14f + 0.30f * cerca + 0.55f * luz) * aTecla)
            formas.rectLine(cx - mitad, cy, cx + mitad, cy, (1.4f + 1.4f * cerca + 1.2f * luz) * d)
            formas.rectLine(cx - mitad, cy - 5f * d, cx - mitad, cy + 5f * d, 1.4f * d)
            formas.rectLine(cx + mitad, cy - 5f * d, cx + mitad, cy + 5f * d, 1.4f * d)
            if (partida.carrilEnFoco(k)) {
                formas.setColor(t[0], t[1], t[2], 0.16f * aTecla)
                romboRecto(cx, cy, rx * 1.12f, ry * 1.12f, 4.5f * d, ry * 1.12f * incl)
            }
            formas.setColor(t[0], t[1], t[2], (0.04f + 0.14f * foco + 0.42f * luz + 0.2f * golpe) * aTecla)
            rellenoDeRombo(cx, cy, rx, ry, ry * incl)
            formas.setColor(t[0], t[1], t[2], min(1f, 0.8f * foco + 0.4f * luz) * aTecla)
            romboAMano(cx, cy, rx, ry, 70 + k, (1.6f + 1.2f * foco + 2.2f * luz) * d, ONDULACION_DE_TECLA[k], ry * incl)
            if (luz > 0f) {
                formas.setColor(claroR, claroG, claroB, 0.42f * luz * aTecla)
                rellenoDeRombo(cx, cy, rx * 0.7f, ry * 0.7f, ry * 0.7f * incl)
                formas.setColor(claroR, claroG, claroB, 0.95f * luz * aTecla)
                romboRecto(cx, cy, rx * 0.7f, ry * 0.7f, 2.2f * d, ry * 0.7f * incl)
                formas.setColor(1f, 1f, 1f, 0.8f * luz * aTecla)
                romboRecto(cx, cy, rx * 1.04f, ry * 1.04f, 1.4f * d, ry * 1.04f * incl)
            }
            val anillo = anilloDelCarril[k]
            if (anillo > 0f) {
                val p = 1f - anillo
                anilloDeTecla(cx, cy, rx * (0.4f + 0.9f * p), ry * (0.4f + 0.9f * p), 2.4f * d, false, 1f, 1f, 1f, 0.85f * anillo * aTecla)
            }
            val iris = anilloDeIris[k]
            if (iris > 0f) {
                val p = 1f - iris
                anilloDeTecla(cx, cy, rx * (0.5f + 1.3f * p), ry * (0.5f + 1.3f * p), 3.4f * d, true, 1f, 1f, 1f, 0.95f * iris * aTecla)
            }
            val neutro = anilloNeutro[k]
            if (neutro > 0f) {
                val p = 1f - neutro
                anilloDeTecla(cx, cy, rx * (0.4f + 0.7f * p), ry * (0.4f + 0.7f * p), 2.2f * d, false, AMBAR_R, AMBAR_G, AMBAR_B, 0.8f * neutro * aTecla)
            }
        }
        dibujarGrietaDelMedio(cy, rx0, ry0, d, a)
        formas.end()
    }

    private fun dibujarGrietaDelMedio(cy: Float, rx: Float, ry: Float, d: Float, a: Float) {
        val estado = partida.teclas.estado
        if (estado != NivelDeTeclas.Estado.SUBIENDO) return
        val progreso = partida.teclas.division
        if (progreso <= 0f || progreso >= 1f) return
        val centro = ancho * 0.5f
        val brillo = sin(progreso * PI.toFloat())
        val alto0 = ry * (1.4f + 0.8f * progreso)
        val pasos = 6
        var ax = centro
        var ay = cy + alto0
        for (i in 1..pasos) {
            val u = i.toFloat() / pasos
            val bx = centro + (if (i % 2 == 0) 1f else -1f) * rx * 0.18f * (1f - u * 0.4f) * brillo
            val by = cy + alto0 - 2f * alto0 * u
            formas.setColor(1f, 1f, 1f, 0.85f * brillo * a)
            formas.rectLine(ax, ay, bx, by, (1.6f + 2.2f * brillo) * d)
            formas.setColor(claroDeLaGrieta(0), claroDeLaGrieta(1), claroDeLaGrieta(2), 0.35f * brillo * a)
            formas.rectLine(ax, ay, bx, by, (5f + 6f * brillo) * d)
            ax = bx
            ay = by
        }
        anilloDeTecla(centro, cy, rx * (0.3f + 2.2f * progreso), ry * (0.3f + 2.2f * progreso), 2.6f * d, true, 1f, 1f, 1f, 0.9f * (1f - progreso) * a)
    }

    private fun claroDeLaGrieta(i: Int): Float = tintesDelPiano[1][i] + (1f - tintesDelPiano[1][i]) * 0.5f

    private fun anilloDeTecla(cx: Float, cy: Float, ex: Float, ey: Float, grosor: Float, iris: Boolean, r: Float, g: Float, b: Float, alfa: Float) {
        val pasos = 24
        var ax0 = cx + ex
        var ay0 = cy
        for (i in 1..pasos) {
            val ang = (i.toFloat() / pasos) * 2f * PI.toFloat()
            val bx = cx + cos(ang) * ex
            val by = cy + sin(ang) * ey
            if (iris) {
                tonoDeIris(i.toFloat() / pasos + tiempoMano * 0.6f)
                formas.setColor(colorDeIris[0], colorDeIris[1], colorDeIris[2], alfa)
            } else {
                formas.setColor(r, g, b, alfa)
            }
            formas.rectLine(ax0, ay0, bx, by, grosor)
            ax0 = bx
            ay0 = by
        }
    }

    private fun tonoDeIris(h: Float) {
        val x = (h - h.toInt()) * 6f
        val i = x.toInt()
        val f = x - i
        val q = 1f - f
        when (i) {
            0 -> { colorDeIris[0] = 1f; colorDeIris[1] = f; colorDeIris[2] = 0.1f }
            1 -> { colorDeIris[0] = q; colorDeIris[1] = 1f; colorDeIris[2] = 0.1f }
            2 -> { colorDeIris[0] = 0.1f; colorDeIris[1] = 1f; colorDeIris[2] = f }
            3 -> { colorDeIris[0] = 0.1f; colorDeIris[1] = q; colorDeIris[2] = 1f }
            4 -> { colorDeIris[0] = f; colorDeIris[1] = 0.1f; colorDeIris[2] = 1f }
            else -> { colorDeIris[0] = 1f; colorDeIris[1] = 0.1f; colorDeIris[2] = q }
        }
    }

    private fun dibujarExcelente(d: Float) {
        for (c in 0 until RutaDeToques.CARRILES) dibujarExcelenteDe(c, d)
    }

    private fun dibujarExcelenteDe(c: Int, d: Float) {
        val tiempo = excelenteTiempo[c]
        if (tiempo <= 0f) return
        val t = 1f - tiempo / GRADO_SEGUNDOS
        val alfa = min(1f, tiempo / DESVANECE_DE_LA_PALABRA) * ALFA_DE_LA_PALABRA
        val pop = 1f + 0.35f * max(0f, 1f - t * 6f)
        val celda = 19f * d * pop
        val altoLetra = 28f * d * pop
        val paso = celda * 1.28f
        val anchoMayor = TEXTO_EXCELENTE_A.length * paso
        val centro = excelenteX[c].coerceIn(margenIzquierdo + anchoMayor / 2f + 4f * d, max(margenIzquierdo + anchoMayor / 2f + 4f * d, ancho - margenDerecho - anchoMayor / 2f - 4f * d))
        val yBase = alto * (Y_DE_LA_PALABRA + t * SUBIDA_DE_LA_PALABRA)
        trazarPalabra(TEXTO_EXCELENTE_A, centro, yBase + altoLetra * 1.5f, celda, altoLetra, paso, 0, alfa, d)
        trazarPalabra(TEXTO_EXCELENTE_B, centro, yBase, celda, altoLetra, paso, TEXTO_EXCELENTE_A.length, alfa, d)
    }

    private fun trazarPalabra(palabra: String, centro: Float, y0: Float, celda: Float, altoLetra: Float, paso: Float, primero: Int, alfa: Float, d: Float) {
        val x0 = centro - palabra.length * paso / 2f
        for (c in 0 until palabra.length) {
            val trazos = letraAMano(palabra[c])
            val ox = x0 + c * paso
            val semilla = primero + c
            var ax = 0f
            var ay = 0f
            var pluma = false
            var i = 0
            while (i < trazos.size) {
                val tx = trazos[i]
                if (tx < 0f) {
                    pluma = false
                    i += 2
                    continue
                }
                val ty = trazos[i + 1]
                val x = ox + tx * celda + TrazoAMano.ondulacion(i * 0.7f + c, 91 + semilla, tiempoMano * 2f) * 1.2f * d
                val y = y0 + ty * altoLetra + TrazoAMano.ondulacion(i * 0.7f + c + 5f, 131 + semilla, tiempoMano * 2f) * 1.2f * d
                if (pluma) {
                    val h = (semilla.toFloat() / 14f + (i * 0.02f) + tiempoMano * 0.9f)
                    tonoDeIris(h)
                    formas.setColor(colorDeIris[0], colorDeIris[1], colorDeIris[2], 0.28f * alfa)
                    formas.rectLine(ax, ay, x, y, 7f * d)
                    formas.setColor(colorDeIris[0], colorDeIris[1], colorDeIris[2], alfa)
                    formas.rectLine(ax, ay, x, y, 3.2f * d)
                    formas.circle(x, y, 1.6f * d, 5)
                }
                ax = x
                ay = y
                pluma = true
                i += 2
            }
        }
    }

    private fun letraAMano(c: Char): FloatArray = when (c) {
        'E' -> LETRA_E
        'X' -> LETRA_X
        'C' -> LETRA_C
        'L' -> LETRA_L
        'N' -> LETRA_N
        'T' -> LETRA_T
        'P' -> LETRA_P
        'F' -> LETRA_F
        'R' -> LETRA_R
        else -> LETRA_A
    }

    private fun dibujarAvisoDelGesto(modo: ModoDeVista, hud: Float, d: Float, barraDeCaptura: Boolean) {
        val teclas = partida.teclas
        val delta = min(Gdx.graphics.deltaTime, 0.1f)
        if (modo.enPrimeraPersona && !modo.transitando && teclas.estado == NivelDeTeclas.Estado.SUBIENDO) segundosDelAvisoSubiendo = SEGUNDOS_DEL_AVISO_SUBIENDO
        else segundosDelAvisoSubiendo = max(0f, segundosDelAvisoSubiendo - delta)
        if (!modo.enPrimeraPersona || modo.transitando) return
        val pide = teclas.pidiendoElGesto
        if (!pide && segundosDelAvisoSubiendo <= 0f) return
        val desvanece = if (pide) 1f else min(1f, segundosDelAvisoSubiendo / 0.4f)
        val alfa = (min(1f, hud) * desvanece * 8f).toInt() / 8f
        if (alfa <= 0f) return
        val arribaBase = alto * (1f - GESTO_Y_ARRIBA / PistaRecta.ALTO)
        val arriba = if (barraDeCaptura) min(arribaBase, UbicacionDeBotones.yDeLaCapturaEnJuego(alto, margenSuperior, d) - fuentePequena.capHeight - (UbicacionDeBotones.HUECO_DE_LA_BARRA_DE_CAPTURA_DP + UbicacionDeBotones.ALTO_DE_LA_BARRA_DE_CAPTURA_DP + SEPARACION_DEL_GESTO_DP) * d) else arribaBase
        val texto = if (pide) TEXTO_TOCA_LAS_TRES else TEXTO_SUBIENDO_EL_VOLUMEN
        textoDelGesto.dibujar(lote, fuenteTitulo, texto, VERDE_R, VERDE_G, VERDE_B, alfa, 0f, arriba, ancho, Align.center, false)
        if (pide) {
            val abajo = min(arriba - fuenteTitulo.lineHeight * 1.05f, alto * (1f - PistaRecta.Y_LIBRE_BAJO_EL_SEMICIRCULO / PistaRecta.ALTO))
            subtextoDelGesto.dibujar(lote, fuenteCuerpo, TEXTO_O_SEPARA_DOS_DEDOS, TINTA_R, TINTA_G, TINTA_B, alfa, 0f, abajo, ancho, Align.center, false)
        }
    }

    private fun romboAMano(cx: Float, cy: Float, rx: Float, ry: Float, semilla: Int, grosor: Float, ondulacion: Float = 1f, sesgo: Float = 0f) {
        val pasos = if (nivelDeCalidad >= 1) 3 else 6
        for (k in 0 until 4) {
            val x0 = if (k == 0) cx - rx else if (k == 1) cx + sesgo else if (k == 2) cx + rx else cx - sesgo
            val y0 = if (k == 0) cy else if (k == 1) cy + ry else if (k == 2) cy else cy - ry
            val x1 = if (k == 0) cx + sesgo else if (k == 1) cx + rx else if (k == 2) cx - sesgo else cx - rx
            val y1 = if (k == 0) cy + ry else if (k == 1) cy else if (k == 2) cy - ry else cy
            var ax = x0
            var ay = y0
            for (i in 1..pasos) {
                val u = i.toFloat() / pasos
                val borde = if (i == pasos) 0f else 1f
                val bx = x0 + (x1 - x0) * u + TrazoAMano.ondulacion(i * 0.9f + k * 5f, semilla, tiempoMano) * 2f * amplitud * borde * ondulacion
                val by = y0 + (y1 - y0) * u + TrazoAMano.ondulacion(i * 0.9f + k * 5f + 9f, semilla + 3, tiempoMano) * 2f * amplitud * borde * ondulacion
                formas.rectLine(ax, ay, bx, by, grosor)
                ax = bx
                ay = by
            }
        }
    }

    private fun romboRecto(cx: Float, cy: Float, rx: Float, ry: Float, grosor: Float, sesgo: Float = 0f) {
        formas.rectLine(cx - rx, cy, cx + sesgo, cy + ry, grosor)
        formas.rectLine(cx + sesgo, cy + ry, cx + rx, cy, grosor)
        formas.rectLine(cx + rx, cy, cx - sesgo, cy - ry, grosor)
        formas.rectLine(cx - sesgo, cy - ry, cx - rx, cy, grosor)
    }

    private fun rellenoDeRombo(cx: Float, cy: Float, rx: Float, ry: Float, sesgo: Float) {
        formas.triangle(cx - rx, cy, cx + sesgo, cy + ry, cx + rx, cy)
        formas.triangle(cx - rx, cy, cx + rx, cy, cx - sesgo, cy - ry)
    }

    private fun romboPunteado(cx: Float, cy: Float, rx: Float, ry: Float, d: Float, sesgo: Float = 0f) {
        val largo = hypot(rx, ry)
        val trozos = max(2, (largo / (7f * d)).toInt())
        for (k in 0 until 4) {
            val x0 = if (k == 0) cx - rx else if (k == 1) cx + sesgo else if (k == 2) cx + rx else cx - sesgo
            val y0 = if (k == 0) cy else if (k == 1) cy + ry else if (k == 2) cy else cy - ry
            val x1 = if (k == 0) cx + sesgo else if (k == 1) cx + rx else if (k == 2) cx - sesgo else cx - rx
            val y1 = if (k == 0) cy + ry else if (k == 1) cy else if (k == 2) cy - ry else cy
            var i = 0
            while (i < trozos) {
                val u0 = i.toFloat() / trozos
                val u1 = (i + 1).toFloat() / trozos
                formas.rectLine(x0 + (x1 - x0) * u0, y0 + (y1 - y0) * u0, x0 + (x1 - x0) * u1, y0 + (y1 - y0) * u1, 1.2f * d)
                i += 2
            }
        }
    }

    private fun dibujarPistaDelMonigote() {
        val mm = partida.modo.mezclaMonigote
        if (mm <= 0.02f) return
        val d = Gdx.graphics.density
        val ySuelo = (Monigote.SUELO_Y - Monigote.RADIO) * alto
        val yTecho = (Monigote.TECHO_Y + Monigote.RADIO) * alto
        val latido = ciclo.mundo.pulso
        formas.setColor(VERDE_R, VERDE_G, VERDE_B, (0.12f + 0.1f * latido) * mm)
        formas.rectLine(0f, ySuelo, ancho, ySuelo, (8f + 6f * latido) * d)
        formas.setColor(NARANJA_R, NARANJA_G, NARANJA_B, (0.12f + 0.1f * latido) * mm)
        formas.rectLine(0f, yTecho, ancho, yTecho, (8f + 6f * latido) * d)
        formas.setColor(VERDE_R, VERDE_G, VERDE_B, 0.95f * mm)
        trazo(0f, ySuelo, ancho, ySuelo, (2.4f + 1.2f * latido) * d)
        formas.setColor(NARANJA_R, NARANJA_G, NARANJA_B, 0.95f * mm)
        trazo(0f, yTecho, ancho, yTecho, (2.4f + 1.2f * latido) * d)
        val pinchos = partida.pinchos
        for (i in 0 until pinchos.cantidad) {
            val xn = partida.xDelPincho(i)
            if (xn > 1.12f || xn < -0.1f) continue
            if (pinchos.roto(i)) continue
            if (pinchos.esPar(i)) {
                dibujarParDeCirculos(xn * ancho, pinchos.centro(i), pinchos.extension(i), if (pinchos.resuelto(i)) 0.35f else 1f, mm, latido, d)
                continue
            }
            val enElTecho = pinchos.enElTecho(i)
            val base = if (enElTecho) yTecho else ySuelo
            val signo = if (enElTecho) -1f else 1f
            val x = xn * ancho
            val mitad = ancho * 0.017f * (1f + 0.12f * latido)
            val altura = Pinchos.ALTURA * alto * (1f + 0.15f * latido)
            val atenuado = if (pinchos.resuelto(i)) 0.35f else 1f
            formas.setColor(NARANJA_R, NARANJA_G, NARANJA_B, 0.25f * mm * atenuado)
            formas.triangle(x - mitad, base, x + mitad, base, x, base + signo * altura)
            formas.setColor(NARANJA_R, NARANJA_G, NARANJA_B, 0.95f * mm * atenuado)
            trazo(x - mitad, base, x, base + signo * altura, 2.6f * d)
            trazo(x, base + signo * altura, x + mitad, base, 2.6f * d)
            trazo(x - mitad, base, x + mitad, base, 2.6f * d)
        }
    }

    private fun dibujarParDeCirculos(x: Float, centro: Float, extension: Float, atenuado: Float, mm: Float, latido: Float, d: Float) {
        val yBajo = ParesDeCirculos.yDelCirculoInferior(centro, extension) * alto
        val yAlto = ParesDeCirculos.yDelCirculoSuperior(centro, extension) * alto
        val radio = ParesDeCirculos.RADIO * alto * (1f + 0.22f * latido)
        val a = mm * atenuado
        formas.setColor(NARANJA_R, NARANJA_G, NARANJA_B, (0.18f + 0.12f * latido) * a)
        formas.circle(x, yBajo, radio, 14)
        formas.circle(x, yAlto, radio, 14)
        formas.setColor(NARANJA_R, NARANJA_G, NARANJA_B, 0.95f * a)
        anilloLimpio(x, yBajo, radio, 2.6f * d)
        anilloLimpio(x, yAlto, radio, 2.6f * d)
        val trozos = PUNTOS_DE_LA_ONDA_DEL_PAR
        val amplitud = ancho * 0.014f * (1f + 0.6f * latido)
        val tope = barras.cantidad - 1
        var ax = x
        var ay = yBajo + radio
        for (k in 1..trozos) {
            val u = k.toFloat() / trozos
            val nivel = barras.altura(min(tope, (u * tope).roundToInt()))
            val ey = yBajo + radio + (yAlto - yBajo - 2f * radio) * u
            val borde = if (k == trozos) 0f else 1f
            val ex = x + borde * nivel * amplitud * sin(k * 2.1f + reloj * 16f)
            formas.setColor(1f, 0.85f, 0.6f, 0.95f * a)
            trazo(ax, ay, ex, ey, 2.2f * d)
            ax = ex
            ay = ey
        }
    }

    private fun anilloLimpio(cx: Float, cy: Float, r: Float, grosor: Float) {
        var ax = cx + r
        var ay = cy
        for (k in 1..PUNTOS_DEL_CIRCULO) {
            val x = cx + cosenosDelCirculo[k] * r
            val y = cy + senosDelCirculo[k] * r
            formas.rectLine(ax, ay, x, y, grosor)
            ax = x
            ay = y
        }
    }

    private fun dibujarLluviaDeNotas(a: Float, d: Float) {
        val lluvia = partida.lluvia
        val latido = ciclo.mundo.pulso
        for (i in 0 until NotasDelMonigote.CAPACIDAD) {
            val estado = lluvia.estado(i)
            if (estado == NotasDelMonigote.LIBRE) continue
            val xn = partida.xDeLaNota(i)
            if (xn > 1.1f || xn < -0.1f) continue
            val x = xn * ancho
            val y = lluvia.y(i) * alto
            val tono = lluvia.indice(i)
            val rojo = 0.6f + 0.4f * sin(tono * 0.9f)
            val verde = 0.6f + 0.4f * sin(tono * 0.9f + 2.094f)
            val azul = 0.6f + 0.4f * sin(tono * 0.9f + 4.189f)
            val r = NotasDelMonigote.RADIO * alto
            if (estado == NotasDelMonigote.ESTALLANDO) {
                val e = (lluvia.edad(i) / NotasDelMonigote.SEGUNDOS_DE_ESTALLIDO).coerceIn(0f, 1f)
                formas.setColor(rojo, verde, azul, 0.9f * (1f - e) * a)
                anilloLimpio(x, y, r * (1f + 2.6f * e), 1.8f * d)
                continue
            }
            val signo = if (lluvia.haciaArriba(i)) -1f else 1f
            val cabezaAncha = r * (1.25f + 0.25f * latido)
            val cabezaAlta = r * (0.9f + 0.15f * latido)
            formas.setColor(rojo, verde, azul, 0.9f * a)
            formas.ellipse(x - cabezaAncha, y - cabezaAlta, cabezaAncha * 2f, cabezaAlta * 2f)
            val xPalo = x + cabezaAncha * 0.85f
            val yPunta = y + signo * r * 3.2f
            trazo(xPalo, y, xPalo, yPunta, 1.8f * d)
            trazo(xPalo, yPunta, xPalo + r * 1.3f, yPunta - signo * r * 1.1f, 1.8f * d)
        }
    }

    private fun dibujarMonigote(cx0: Float, cy: Float, a: Float, d: Float) {
        val m = partida.monigote
        val latido = ciclo.mundo.pulso
        val embestida = partida.embestida
        val cx = cx0 + embestida.x * ancho
        val signo = if (m.invertido) -1f else 1f
        val u = alto * 0.07f
        val faseDePaso = ritmoVisual.fase
        val paso = if (m.enSuelo) sin(faseDePaso) else 0f
        val aplastado = apretado * apretado
        val baseY = cy - signo * u * 0.55f
        val cabezaY = baseY + signo * u * 1.95f
        val rojo = 0.85f + 0.15f * aplastado
        val planeando = m.planeando && !m.enSuelo
        aperturaDeLaCapa = FiguraDelMonigote.avanzarApertura(aperturaDeLaCapa, planeando, Gdx.graphics.deltaTime.coerceAtMost(0.1f))
        val apertura = FiguraDelMonigote.suavizado(aperturaDeLaCapa)
        val altoMonigote = alto * 0.125f * (1f - 0.2f * aplastado) * (1f + 0.04f * latido)
        val anchoMonigote = alto * 0.125f * (1f + 0.3f * aplastado) * 0.75f
        val rebote = if (m.enSuelo) (abs(paso) - 0.64f) * u * 0.1f else 0f
        val inclinacion = FiguraDelMonigote.ANGULO_DEL_PLANEO * apertura * signo + (if (planeando) 0f else paso * 0.045f * signo) * (1f - apertura)
        val centroY = baseY + signo * altoMonigote / 2f + rebote
        val ky = altoMonigote / FiguraDelMonigote.ALTO_TOTAL
        val kx = ky * (1f + 0.3f * aplastado) / (1f - 0.2f * aplastado)
        val pechoY = centroY - signo * FiguraDelMonigote.CENTRO_Y * ky
        dibujarFiguraDelMonigote(cx, pechoY, kx, ky, inclinacion * signo, signo, apertura, paso, rojo, a, d)
        val xMochila = cx - anchoMonigote * 0.4f
        val yMochila = centroY + signo * altoMonigote * 0.1f
        val largoMochila = altoMonigote * 0.26f
        if (m.propulsando) {
            val sentido = -signo
            val pie = yMochila + sentido * largoMochila / 2f
            val llama = altoMonigote * (0.3f + 0.12f * latido + 0.06f * sin(reloj * 60f))
            val ancha = anchoMonigote * 0.11f
            formas.setColor(1f, 0.55f, 0.1f, 0.85f * a)
            formas.triangle(xMochila - ancha, pie, xMochila + ancha, pie, xMochila, pie + sentido * llama)
            formas.setColor(1f, 0.95f, 0.5f, 0.9f * a)
            formas.triangle(xMochila - ancha * 0.5f, pie, xMochila + ancha * 0.5f, pie, xMochila, pie + sentido * llama * 0.6f)
        }
        if (m.propulsando || m.combustible < 0.995f) {
            val x = xMochila - anchoMonigote * 0.28f
            val y0 = yMochila - largoMochila * 0.6f
            val y1 = yMochila + largoMochila * 0.6f
            formas.setColor(1f, 1f, 1f, 0.25f * a)
            trazo(x, y0, x, y1, 2.2f * d)
            formas.setColor(if (m.combustible < 0.25f) 1f else VERDE_R, if (m.combustible < 0.25f) 0.3f else VERDE_G, if (m.combustible < 0.25f) 0.2f else VERDE_B, 0.9f * a)
            trazo(x, y0, x, y0 + (y1 - y0) * m.combustible, 2.2f * d)
        }
        if (embestida.x > 0.004f) {
            val estela = embestida.x * ancho * 0.9f
            for (k in 0 until 3) {
                val yk = centroY + (k - 1) * altoMonigote * 0.28f
                formas.setColor(1f, 1f, 1f, (0.5f - 0.1f * k) * a)
                trazo(xMochila - anchoMonigote * 0.3f - estela, yk, xMochila - anchoMonigote * 0.3f, yk, 1.8f * d)
            }
        }
        dibujarLluviaDeNotas(a, d)
        val aura = u * 3.2f * (1f + 0.2f * latido)
        encolarBrillo(false, cx - aura / 2f, centroDelAura(baseY, cabezaY) - aura / 2f, aura, aura, VERDE_R, VERDE_G, VERDE_B, 0.25f * a)
    }

    private fun centroDelAura(a: Float, b: Float): Float = (a + b) / 2f

    private fun colocarFigura(xs: FloatArray, ys: FloatArray, n: Int, cx: Float, cy: Float, kx: Float, ky: Float, ca: Float, sa: Float, signo: Float) {
        if (verticesX.size < n) {
            verticesX = FloatArray(n)
            verticesY = FloatArray(n)
        }
        for (i in 0 until n) {
            val rx = xs[i] * ca - ys[i] * sa
            val ry = xs[i] * sa + ys[i] * ca
            verticesX[i] = cx + rx * kx
            verticesY[i] = cy - signo * ry * ky
        }
    }

    private fun dibujarFiguraDelMonigote(cx: Float, cy: Float, kx: Float, ky: Float, angulo: Float, signo: Float, apertura: Float, paso: Float, rojo: Float, a: Float, d: Float) {
        val ca = cos(angulo)
        val sa = sin(angulo)
        val n = FiguraDelMonigote.PUNTOS_DE_LA_CAPA
        FiguraDelMonigote.mezclar(apertura, FiguraDelMonigote.mochilaX, FiguraDelMonigote.capaX, figuraX, n)
        FiguraDelMonigote.mezclar(apertura, FiguraDelMonigote.mochilaY, FiguraDelMonigote.capaY, figuraY, n)
        if (apertura > 0.02f) {
            for (i in 0 until n) figuraY[i] += sin(reloj * 9f + figuraX[i] * 0.22f) * 1.6f * apertura * min(1f, -figuraX[i] / 30f).coerceAtLeast(0f)
        }
        colocarFigura(figuraX, figuraY, n, cx, cy, kx, ky, ca, sa, signo)
        var mx = 0f
        var my = 0f
        for (i in 0 until n) {
            mx += verticesX[i]
            my += verticesY[i]
        }
        mx /= n
        my /= n
        formas.setColor(NARANJA_R, NARANJA_G, NARANJA_B, 0.45f * a)
        for (i in 0 until n) {
            val j = if (i + 1 == n) 0 else i + 1
            formas.triangle(mx, my, verticesX[i], verticesY[i], verticesX[j], verticesY[j])
        }
        trazarVertices(n, 1.5f * d, NARANJA_R, 0.85f, 0.55f, 0.95f * a, true)
        if (apertura < 0.98f) {
            val f = 1f - apertura
            val ex = FiguraDelMonigote.solapaX
            val ey = FiguraDelMonigote.solapaY
            colocarFigura(ex, ey, 2, cx, cy, kx, ky, ca, sa, signo)
            trazarVertices(2, 1.2f * d, 1f, 0.9f, 0.7f, 0.8f * f * a)
            figuraX[0] = FiguraDelMonigote.broche[0]
            figuraX[1] = FiguraDelMonigote.broche[2]
            figuraY[0] = FiguraDelMonigote.broche[1]
            figuraY[1] = FiguraDelMonigote.broche[3]
            colocarFigura(figuraX, figuraY, 2, cx, cy, kx, ky, ca, sa, signo)
            trazarVertices(2, 1.2f * d, 1f, 0.9f, 0.7f, 0.8f * f * a)
        }
        if (apertura > 0.02f) {
            colocarFigura(FiguraDelMonigote.pliegueAX, FiguraDelMonigote.pliegueAY, 2, cx, cy, kx, ky, ca, sa, signo)
            trazarVertices(2, 1.1f * d, 1f, 0.9f, 0.7f, 0.6f * apertura * a)
            colocarFigura(FiguraDelMonigote.pliegueBX, FiguraDelMonigote.pliegueBY, 2, cx, cy, kx, ky, ca, sa, signo)
            trazarVertices(2, 1.1f * d, 1f, 0.9f, 0.7f, 0.6f * apertura * a)
        }
        for (pasada in 0 until 2) {
            val grosor = if (pasada == 0) 5.4f * d else 1.6f * d
            val r = if (pasada == 0) VERDE_R else 1f
            val g = if (pasada == 0) VERDE_G else rojo
            val b = if (pasada == 0) VERDE_B else rojo
            val alfa = (if (pasada == 0) 0.14f else 1f) * a
            colocarFigura(FiguraDelMonigote.cabezaX, FiguraDelMonigote.cabezaY, FiguraDelMonigote.PUNTOS_DE_LA_CABEZA, cx, cy, kx, ky, ca, sa, signo)
            trazarVertices(FiguraDelMonigote.PUNTOS_DE_LA_CABEZA, grosor, r, g, b, alfa, true)
            figuraX[0] = FiguraDelMonigote.cuerpoReposo[0]
            figuraY[0] = FiguraDelMonigote.cuerpoReposo[1]
            figuraX[1] = FiguraDelMonigote.cuerpoReposo[2]
            figuraY[1] = FiguraDelMonigote.cuerpoReposo[3]
            colocarFigura(figuraX, figuraY, 2, cx, cy, kx, ky, ca, sa, signo)
            trazarVertices(2, grosor, r, g, b, alfa)
            for (miembro in 0 until 4) {
                val balanceo = paso * 0.7f * (if (miembro == FiguraDelMonigote.PIERNA_A || miembro == FiguraDelMonigote.BRAZO_B) 1f else -1f)
                FiguraDelMonigote.mezclarMiembro(apertura, miembro, balanceo, figuraX, figuraY)
                colocarFigura(figuraX, figuraY, FiguraDelMonigote.MUESTRAS_DE_MIEMBRO, cx, cy, kx, ky, ca, sa, signo)
                trazarVertices(FiguraDelMonigote.MUESTRAS_DE_MIEMBRO, grosor, r, g, b, alfa)
            }
        }
    }

    private fun dibujarPortal() {
        if (!partida.hayPortal) return
        val xn = partida.xDelPortal()
        if (xn > 1.15f) return
        val d = Gdx.graphics.density
        val e = partida.modo.mezcla
        proyectar(xn, partida.yDelPortal, e)
        val cx = px
        val cy = py
        val rx = Partida.PORTAL_RADIO * (alto + (CARRETERA * ancho - alto) * e) * pesc
        val ry = Partida.PORTAL_RADIO * alto * pesc
        val fase = reloj * 2.4f
        val r = 0.55f + 0.45f * sin(fase)
        val g = 0.55f + 0.45f * sin(fase + 2.094f)
        val b = 0.55f + 0.45f * sin(fase + 4.189f)
        val latido = 0.5f + 0.5f * sin(reloj * 6f)
        val apagado = if (partida.portalPerdido) 0.45f else 1f
        formas.setColor(r, g, b, (0.22f + 0.12f * latido) * apagado)
        formas.ellipse(cx - rx, cy - ry, 2f * rx, 2f * ry)
        val dibOrbe = Dibujos.de("orb_spiral")
        val lado = 2.5f * rx
        dibujarDibujo(
            dibOrbe, cx, cy, lado, lado * (ry / rx) * dibOrbe.alto / dibOrbe.ancho, reloj * 1.3f, false, 200, false,
            r, g, b, (0.18f + 0.1f * latido) * apagado, 3.2f * d * pesc,
            1f, 1f, 1f, 0.92f * apagado, 0.5f * d * pesc,
        )
    }

    private fun dibujarNotasDeLaCaja() {
        val m = partida.modo.mezclaOla
        if (m < 0.01f) return
        val d = Gdx.graphics.density
        val lanzadas = partida.lanzadas
        val r = NotasLanzadas.RADIO * alto
        for (i in 0 until NotasLanzadas.CAPACIDAD) {
            if (!lanzadas.viva(i)) continue
            val tono = i * 1.7f
            dibujarNotaDeLaCaja(lanzadas.x(i) * ancho, lanzadas.y(i) * alto, r, 0.6f + 0.4f * sin(tono), 0.6f + 0.4f * sin(tono + 2.094f), 0.6f + 0.4f * sin(tono + 4.189f), 0.95f * m, d)
        }
        val ex = partida.expansivas
        if (!ex.activa) return
        val cx = ex.xOrigen * ancho
        val cy = ex.yOrigen * alto
        for (i in 0 until NotasExpansivas.CANTIDAD) {
            val radio = ex.radio(i)
            if (radio <= 0f) continue
            val desvanece = (1f - radio / NotasExpansivas.RADIO_QUE_CUBRE_TODO).coerceIn(0f, 1f)
            val tono = i * 1.3f
            val rojo = 0.6f + 0.4f * sin(tono)
            val verde = 0.6f + 0.4f * sin(tono + 2.094f)
            val azul = 0.6f + 0.4f * sin(tono + 4.189f)
            formas.setColor(rojo, verde, azul, 0.8f * desvanece * m)
            anilloLimpio(cx, cy, radio * alto, 2.2f * d)
            val ang = reloj * 3f + i * 1.26f
            dibujarNotaDeLaCaja(cx + cos(ang) * radio * alto, cy + sin(ang) * radio * alto, r * 1.2f, rojo, verde, azul, 0.9f * desvanece * m, d)
        }
    }

    private fun dibujarNotaDeLaCaja(x: Float, y: Float, r: Float, rojo: Float, verde: Float, azul: Float, a: Float, d: Float) {
        val cabezaAncha = r * 1.4f
        val cabezaAlta = r
        formas.setColor(rojo, verde, azul, a)
        formas.ellipse(x - cabezaAncha, y - cabezaAlta, cabezaAncha * 2f, cabezaAlta * 2f)
        val xPalo = x + cabezaAncha * 0.85f
        val yPunta = y + r * 3.2f
        trazo(xPalo, y, xPalo, yPunta, 1.8f * d)
        trazo(xPalo, yPunta, xPalo + r * 1.3f, yPunta - r * 1.1f, 1.8f * d)
    }

    private fun dibujarRastro() {
        val rastro = partida.rastro
        if (rastro.cantidad < 2) return
        val d = Gdx.graphics.density
        val e = partida.modo.mezcla
        for (i in 1 until rastro.cantidad) {
            if (!rastro.enlazado(i)) continue
            proyectar(rastro.x(i - 1), rastro.y(i - 1), e)
            val ax = px
            val ay = py
            val sa = pesc
            proyectar(rastro.x(i), rastro.y(i), e)
            val grosor = max(1f, d * (1f + 0.5f * (sa + pesc)))
            formas.setColor(VIOLETA_R, VIOLETA_G, VIOLETA_B, 0.06f * atenuacionDelMenu)
            formas.rectLine(ax, ay, px, py, grosor * 3f)
            formas.setColor(1f, 1f, 1f, 0.25f * atenuacionDelMenu)
            formas.rectLine(ax, ay, px, py, grosor * 1f)
        }
    }

    private fun dibujarBarraDeVida(hud: Float) {
        val d = Gdx.graphics.density
        val x0 = margenIzquierdo + ancho * VIDA_X
        val y0 = alto * VIDA_ABAJO
        val grueso = max(8f * d, ancho * VIDA_ANCHO)
        val largo = alto * VIDA_ALTO
        val salud = partida.salud
        val tono = if (salud > 0.4f) 0f else if (salud > 0.2f) 0.5f else 1f
        formas.setColor(TINTA_R, TINTA_G, TINTA_B, 0.18f * hud)
        formas.rect(x0, y0, grueso, largo)
        val brillo = 0.55f * vidaBrillo
        formas.setColor(0.2f + 0.8f * tono + (1f - 0.2f - 0.8f * tono) * brillo, 0.9f - 0.55f * tono + (1f - 0.9f + 0.55f * tono) * brillo, 0.4f - 0.2f * tono + (1f - 0.4f + 0.2f * tono) * brillo, 0.9f * hud)
        formas.rect(x0, y0, grueso, largo * salud)
        formas.setColor(TINTA_R, TINTA_G, TINTA_B, 0.7f * hud)
        formas.rectLine(x0, y0, x0 + grueso, y0, 1.2f * d)
        formas.rectLine(x0, y0 + largo, x0 + grueso, y0 + largo, 1.2f * d)
        formas.rectLine(x0, y0, x0, y0 + largo, 1.2f * d)
        formas.rectLine(x0 + grueso, y0, x0 + grueso, y0 + largo, 1.2f * d)
    }

    private fun actualizarElPedidoDeRepetir(segundos: Float) {
        val puedeVerse = !zen && menu.pantalla == Pantalla.JUEGO && partida.fase == FaseDePartida.JUGANDO &&
            partida.estadoDeCalibracion == CalibradorDeSincronia.Estado.IDLE && !listaAbierta && !menu.enManual
        pideRepetir.avanzar(segundos, puedeVerse)
    }

    private fun dibujarRepetir() {
        val a = pideRepetir.alfa
        if (a <= 0f) return
        val d = Gdx.graphics.density
        val s = escalaX()
        val cx = ancho / 2f
        val cy = alto * (1f - PideRepetir.CENTRO_Y / 1080f)
        val radio = PideRepetir.RADIO * s
        val grueso = PideRepetir.GROSOR * s
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA)
        empezarFormas()
        formas.setColor(FONDO, FONDO, FONDO, 0.45f * a)
        formas.rect(0f, 0f, ancho, alto)
        val barrido = ARCO_DE_REPETIR
        for (arco in 0 until 2) {
            val inicio = pideRepetir.angulo + arco * PI.toFloat() + SEPARACION_DE_FLECHAS
            var ax = 0f
            var ay = 0f
            for (k in 0..PASOS_DE_REPETIR) {
                val t = k.toFloat() / PASOS_DE_REPETIR
                val ang = inicio + t * barrido
                val r = radio + TrazoAMano.ondulacion(t * 2f + arco, 61 + arco, tiempoDeTrazo) * 2.5f * s * amplitud
                val x = cx + cos(ang) * r
                val y = cy + sin(ang) * r
                if (k > 0) {
                    if (nivelDeCalidad < 2) {
                        formas.setColor(VERDE_R, VERDE_G, VERDE_B, 0.14f * a)
                        formas.rectLine(ax, ay, x, y, grueso * 1.35f)
                    }
                    formas.setColor(VERDE_R, VERDE_G, VERDE_B, 0.95f * a)
                    formas.rectLine(ax, ay, x, y, grueso)
                    formas.circle(x, y, grueso / 2f, 8)
                }
                ax = x
                ay = y
            }
            val fin = inicio + barrido
            val tx = -sin(fin)
            val ty = cos(fin)
            val rx = cos(fin)
            val ry = sin(fin)
            val bx = cx + rx * radio
            val by = cy + ry * radio
            val ancho2 = grueso * 1.15f
            val largo = grueso * 1.35f
            formas.setColor(VERDE_R, VERDE_G, VERDE_B, 0.95f * a)
            formas.triangle(bx + rx * ancho2, by + ry * ancho2, bx - rx * ancho2, by - ry * ancho2, bx + tx * largo, by + ty * largo)
        }
        formas.end()
        lote.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA)
        lote.begin()
        textoDeRepetir.dibujar(lote, fuenteCuerpo, PideRepetir.TEXTO, REPETIR_GRIS_R, REPETIR_GRIS_G, REPETIR_GRIS_B, a, 0f, alto * (1f - PideRepetir.Y_DEL_TEXTO / 1080f) + fuenteCuerpo.capHeight / 2f, ancho, Align.center, false)
        lote.end()
    }

    private fun dibujarMusica() {
        val d = Gdx.graphics.density
        val enJuego = menu.pantalla == Pantalla.JUEGO
        val a = (if (enJuego) 0.55f else 0.9f) * (if (menu.pantalla == Pantalla.SALIENDO) 0.55f + 0.45f * menu.visibilidad else 1f)
        val radio = ruta.botonR
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA)
        empezarFormas()
        for (i in 0 until 3) {
            val cx = ruta.xDelBoton(i)
            val cy = ruta.yDelBoton()
            elipseAMano(cx, cy, radio * 1.05f, radio, 40 + i, TINTA_R, TINTA_G, TINTA_B, a, d * 0.8f)
            formas.setColor(TINTA_R, TINTA_G, TINTA_B, a)
            val t = radio * 0.42f
            when (i) {
                RutaDeToques.ANTERIOR -> {
                    formas.rect(cx - t * 1.1f, cy - t, t * 0.35f, t * 2f)
                    formas.triangle(cx + t * 1.1f, cy + t, cx + t * 1.1f, cy - t, cx - t * 0.6f, cy)
                }
                RutaDeToques.SIGUIENTE -> {
                    formas.rect(cx + t * 0.75f, cy - t, t * 0.35f, t * 2f)
                    formas.triangle(cx - t * 1.1f, cy + t, cx - t * 1.1f, cy - t, cx + t * 0.6f, cy)
                }
                else -> {
                    if (ciclo.suena) {
                        formas.rect(cx - t * 0.8f, cy - t, t * 0.55f, t * 2f)
                        formas.rect(cx + t * 0.25f, cy - t, t * 0.55f, t * 2f)
                    } else {
                        formas.triangle(cx - t * 0.7f, cy + t, cx - t * 0.7f, cy - t, cx + t * 1.1f, cy)
                    }
                }
            }
        }
        elipseAMano(ruta.orbeX, ruta.orbeY, ruta.orbeR * 1.1f, ruta.orbeR * 1.1f, 51, TINTA_R, TINTA_G, TINTA_B, a * 0.7f, d * 0.8f)
        formas.end()
        dibujarOrbeDeSonido(a, d)
    }

    private fun dibujarPanel() {
        val d = Gdx.graphics.density
        val v = menu.visibilidad
        val enPanel = menu.pantalla != Pantalla.JUEGO
        val hud = hudActual()
        val subida = (1f - v) * alto * 0.5f
        val centro = ancho / 2f
        val enFin = menu.pantalla == Pantalla.FIN

        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA)
        empezarFormas()
        if (enPanel && v > 0f) {
            formas.setColor(FONDO, FONDO, FONDO, (if (enFin) 0.6f else 0.38f) * v)
            formas.rect(0f, 0f, ancho, alto)
        }
        if (enPanel && !calibracionActiva) {
            if (!listaAbierta && enFin) lineaOndulada(centro - ancho * 0.22f, centro + ancho * 0.22f, alto * 0.775f + subida, 11, TINTA_R, TINTA_G, TINTA_B, 0.8f * v, d)
            if (!listaAbierta && !enFin) {
                if (menu.enManual) dibujarFormasDelManual(v, d) else if (menu.enPuntajes) dibujarFormasDePuntajes(v, d) else dibujarFormasDelMenu(v, d, subida)
            }
            for (i in 0 until cantidadDeBotones) {
                if (esBotonDeCaja(botonId[i]) || botonFila[i]) continue
                val principal = botonId[i] == B_JUGAR || botonId[i] == B_OTRA_VEZ || botonId[i] == B_PERMISO || botonId[i] == B_AJUSTES || botonId[i] == B_REINTENTAR
                val a = (if (botonOcupado[i]) 0.45f else 1f) * v
                val ap = apretadoPorId[botonId[i] and 63]
                val esc = AnimacionDelMenu.escalaAlApretar(ap)
                val br = AnimacionDelMenu.brilloAlApretar(ap)
                val aa = min(1f, a * (1f + br))
                if (enFin) {
                    val rx = botonRx[i] * esc
                    val ry = botonRy[i] * esc
                    rectanguloRaw(botonX[i] - rx, botonY[i] - ry, botonX[i] + rx, botonY[i] + ry, botonId[i] * 17 + 3, if (principal) COLORES_DE_LISTA[1] else GRIS_DE_BORDE, aa, max(1.6f * d, 5f * alto / 1080f), d)
                } else if (principal) elipseAMano(botonX[i], botonY[i], botonRx[i] * esc, botonRy[i] * esc, botonId[i] * 17 + 3, VERDE_R + (1f - VERDE_R) * br, VERDE_G + (1f - VERDE_G) * br, VERDE_B + (1f - VERDE_B) * br, aa, d, v)
                else elipseAMano(botonX[i], botonY[i], botonRx[i] * esc, botonRy[i] * esc, botonId[i] * 17 + 3, TINTA_R + (1f - TINTA_R) * br, TINTA_G + (1f - TINTA_G) * br, TINTA_B + (1f - TINTA_B) * br, aa, d, v)
            }
        }
        if (enPanel && listaAbierta && !calibracionActiva) dibujarFormasDeLaLista(v, d)
        val ficha = if (hud > 0f) puente.musicaSonando else null
        if (ficha != null) {
            val segundo = (ficha.posicionMs / 1000L)
            if (segundo != segundoDeLaFicha || ficha.titulo != tituloDeLaFicha || grupoSonando != grupoDeLaFicha) {
                segundoDeLaFicha = segundo
                tituloDeLaFicha = ficha.titulo
                grupoDeLaFicha = grupoSonando
                textoDeLaPosicion = FichaDeMusica.tiempoComoTexto(ficha.posicionMs) + if (ficha.duracionMs > 0L) " / " + FichaDeMusica.tiempoComoTexto(ficha.duracionMs) else ""
                textoDeLaCancion = ficha.lineaDeTitulo() + (if (ficha.aplicacion.isNotEmpty()) "  ·  " + ficha.aplicacion else "") + (if (grupoSonando >= 0) "  ·  " + GrupoDeRitmo.nombre(grupoSonando) else "")
                medida.setText(fuentePequena, textoDeLaPosicion)
                anchoDeLaPosicion = medida.width
            }
        }
        if (ficha != null && ficha.duracionMs > 0L) {
            val x0 = Disposicion.inicioDeLaBarraDeProgreso(margenIzquierdo, d, anchoDeLaPosicion)
            val x1 = ancho * 0.5f - 12f * d
            val yBarra = 14f * d
            formas.setColor(TINTA_R, TINTA_G, TINTA_B, 0.22f * hud)
            formas.rectLine(x0, yBarra, x1, yBarra, 2f * d)
            formas.setColor(VERDE_R, VERDE_G, VERDE_B, 0.9f * hud)
            formas.rectLine(x0, yBarra, x0 + (x1 - x0) * ficha.progreso(), yBarra, 3f * d)
        }
        if (ficha != null && lineaDeCaptura.textoDeLaBarra.isNotEmpty()) {
            val anchoBarra = UbicacionDeBotones.anchoDeLaBarraDeCaptura(ancho, margenIzquierdo, ruta.panelIzquierda, d)
            if (anchoBarra > 40f * d) {
                val yTexto = UbicacionDeBotones.yDeLaCapturaEnJuego(alto, margenSuperior, d)
                val altoBarra = UbicacionDeBotones.ALTO_DE_LA_BARRA_DE_CAPTURA_DP * d
                val yb = yTexto - fuentePequena.capHeight - UbicacionDeBotones.HUECO_DE_LA_BARRA_DE_CAPTURA_DP * d
                val xa = ancho * 0.5f - anchoBarra / 2f
                val colorDeBarra = if (lineaDeCaptura.porcentaje >= 100) COLORES_DE_LISTA[1] else COLORES_DE_LISTA[2]
                rectanguloRaw(xa, yb - altoBarra, xa + anchoBarra, yb, 801, colorDeBarra, 0.9f * hud, max(1.2f * d, 3f * alto / 1080f), d)
                if (lineaDeCaptura.porcentaje > 0) rellenoDeGarabato(xa + 2f * d, xa + (anchoBarra - 4f * d) * min(lineaDeCaptura.porcentaje, 100) / 100f, yb - altoBarra + 2f * d, yb - 2f * d, colorDeBarra, 0.85f * hud, d)
            }
        }
        if (hud > 0f) {
            dibujarBarras(hud, d)
            if (!zen) dibujarBarraDeVida(hud)
            if (botonDeCambiarModo.visible) {
                elipseAMano(cambiarX, cambiarY, cambiarRx, cambiarRy, 61, TINTA_R, TINTA_G, TINTA_B, 0.7f * hud, d)
                if (botonDeCambiarModo.progreso > 0f) elipseAMano(cambiarX, cambiarY, cambiarRx + UbicacionDeBotones.AURA_DEL_BOTON_DP * d, cambiarRy + UbicacionDeBotones.AURA_DEL_BOTON_DP * d, 63, VERDE_R, VERDE_G, VERDE_B, 0.95f * hud, d, botonDeCambiarModo.progreso)
                if (partida.modoFijo) {
                    elipseAMano(fijarX, fijarY, fijarRx, cambiarRy, 67, VERDE_R, VERDE_G, VERDE_B, 0.95f * hud, d)
                    elipseAMano(fijarX, fijarY, fijarRx - 5f * d, cambiarRy - 4f * d, 71, VERDE_R, VERDE_G, VERDE_B, 0.6f * hud, d)
                } else {
                    elipseAMano(fijarX, fijarY, fijarRx, cambiarRy, 67, TINTA_R, TINTA_G, TINTA_B, 0.7f * hud, d)
                }
                val cx = fijarX - fijarRx + 14f * d
                val cuerpoY = fijarY - 2f * d
                if (partida.modoFijo) formas.setColor(VERDE_R, VERDE_G, VERDE_B, 0.95f * hud) else formas.setColor(TINTA_R, TINTA_G, TINTA_B, 0.7f * hud)
                formas.rectLine(cx - 4f * d, cuerpoY - 4f * d, cx + 4f * d, cuerpoY - 4f * d, 1.6f * d)
                formas.rectLine(cx - 4f * d, cuerpoY + 2f * d, cx + 4f * d, cuerpoY + 2f * d, 1.6f * d)
                formas.rectLine(cx - 4f * d, cuerpoY - 4f * d, cx - 4f * d, cuerpoY + 2f * d, 1.6f * d)
                formas.rectLine(cx + 4f * d, cuerpoY - 4f * d, cx + 4f * d, cuerpoY + 2f * d, 1.6f * d)
                val arcoDer = if (partida.modoFijo) cx + 3f * d else cx + 7f * d
                formas.rectLine(cx - 3f * d, cuerpoY + 2f * d, cx - 3f * d, cuerpoY + 6f * d, 1.4f * d)
                formas.rectLine(cx - 3f * d, cuerpoY + 6f * d, arcoDer, cuerpoY + 6f * d, 1.4f * d)
                formas.rectLine(arcoDer, cuerpoY + 6f * d, arcoDer, cuerpoY + (if (partida.modoFijo) 2f else 4f) * d, 1.4f * d)
            }
            if (botonDeVolver.visible) {
                elipseAMano(volverX, volverY, volverRx, volverRy, 77, TINTA_R, TINTA_G, TINTA_B, 0.9f * hud, d)
                if (botonDeVolver.progreso > 0f) elipseAMano(volverX, volverY, volverRx + UbicacionDeBotones.AURA_DEL_BOTON_DP * d, volverRy + UbicacionDeBotones.AURA_DEL_BOTON_DP * d, 91, VERDE_R, VERDE_G, VERDE_B, 0.95f * hud, d, botonDeVolver.progreso)
            }
        }
        formas.end()

        lote.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA)
        lote.begin()
        if (enPanel && listaAbierta && !calibracionActiva) {
            dibujarLaLista(v, d)
            if (confirmacionDeBorrado.abierta) dibujarCajaDeBorrado(v, d)
        }
        if (enPanel && !enFin && !listaAbierta && !calibracionActiva) {
            if (menu.enManual) dibujarTextosDelManual(v) else if (menu.enPuntajes) dibujarTextosDePuntajes(v) else dibujarTextosDelMenu(v, d, subida)
        }
        if (enFin) {
            fuenteTitulo.setColor(TINTA_R, TINTA_G, TINTA_B, v)
            fuenteTitulo.draw(lote, "Se acabó", 0f, alto * 0.90f + subida, ancho, Align.center, false)
            fuenteCuerpo.setColor(TINTA_R, TINTA_G, TINTA_B, v)
            var yTotal = 0.58f
            if (textoDelFinalDePuntos.isNotEmpty()) {
                textoDeEtiquetaDeCancionEnCache.dibujar(lote, fuentePequena, TEXTO_ESTA_CANCION, GRIS_DE_TEXTO[0], GRIS_DE_TEXTO[1], GRIS_DE_TEXTO[2], v, ancho * 0.05f, alto * 0.725f + subida, ancho * 0.9f, Align.center, false)
                textoDelFinalDeLaCancionEnCache.dibujar(lote, fuenteCuerpo, textoDelFinalDeLaCancion, TINTA_R, TINTA_G, TINTA_B, v, ancho * 0.05f, alto * 0.675f + subida, ancho * 0.9f, Align.center, false, "…")
                textoDelFinalDePuntosEnCache.dibujar(lote, fuenteCuerpo, textoDelFinalDePuntos, VERDE_R, VERDE_G, VERDE_B, v, ancho * 0.05f, alto * 0.605f + subida, ancho * 0.9f, Align.center, false)
                if (textoDeRecord.isNotEmpty()) textoDeRecordEnCache.dibujar(lote, fuentePequena, textoDeRecord, TINTA_R, TINTA_G, TINTA_B, v, ancho * 0.05f, alto * 0.545f + subida, ancho * 0.9f, Align.center, true)
                if (textoDeRecordNuevo.isNotEmpty()) textoDeRecordNuevoEnCache.dibujar(lote, fuentePequena, textoDeRecordNuevo, VERDE_R, VERDE_G, VERDE_B, v, ancho * 0.05f, alto * 0.50f + subida, ancho * 0.9f, Align.center, true)
                yTotal = 0.40f
            }
            textoDeEtiquetaDelTotalEnCache.dibujar(lote, fuentePequena, TEXTO_TOTAL_DE_LA_PARTIDA, GRIS_DE_TEXTO[0], GRIS_DE_TEXTO[1], GRIS_DE_TEXTO[2], v, ancho * 0.05f, alto * (yTotal + 0.045f) + subida, ancho * 0.9f, Align.center, false)
            textoDelTotalEnCache.dibujar(lote, fuenteCuerpo, textoDelTotal, TINTA_R, TINTA_G, TINTA_B, v, ancho * 0.05f, alto * yTotal + subida, ancho * 0.9f, Align.center, false)
            textoDelDetalleDelTotalEnCache.dibujar(lote, fuentePequena, textoFinal, GRIS_DE_TEXTO[0], GRIS_DE_TEXTO[1], GRIS_DE_TEXTO[2], v, ancho * 0.05f, alto * (yTotal - 0.07f) + subida, ancho * 0.9f, Align.center, false)
        }
        if (!calibracionActiva) for (i in 0 until cantidadDeBotones) {
            if (esBotonDeCaja(botonId[i])) continue
            val fuente = if (botonGrande[i]) fuenteTitulo else fuenteCuerpo
            val principal = botonId[i] == B_JUGAR || botonId[i] == B_OTRA_VEZ || botonId[i] == B_PERMISO || botonId[i] == B_AJUSTES || botonId[i] == B_REINTENTAR
            val a = (if (botonOcupado[i]) 0.45f else 1f) * v
            val propia = botonFuente[i]
            if (botonFila[i]) continue
            if (propia != null) {
                if (principal) cachesDelBoton[i].dibujar(lote, propia, botonTexto[i], VERDE_R, VERDE_G, VERDE_B, a, botonX[i] - botonAnchoDeTexto[i] / 2f, botonY[i] + propia.capHeight / 2f, botonAnchoDeTexto[i], Align.center, false, "…")
                else cachesDelBoton[i].dibujar(lote, propia, botonTexto[i], TINTA_R, TINTA_G, TINTA_B, a, botonX[i] - botonAnchoDeTexto[i] / 2f, botonY[i] + propia.capHeight / 2f, botonAnchoDeTexto[i], Align.center, false, "…")
            } else {
                if (principal) fuente.setColor(VERDE_R, VERDE_G, VERDE_B, a) else fuente.setColor(TINTA_R, TINTA_G, TINTA_B, a)
                fuente.draw(lote, botonTexto[i], botonX[i] - botonRx[i], botonY[i] + fuente.capHeight / 2f, botonRx[i] * 2f, Align.center, false)
            }
        }
        if (hud > 0f) {
            val modo = partida.modo
            val oyendo = ciclo.estado == Estado.OYENDO
            val pistaDelModo: String? = when {
                !oyendo || partida.giroProximo || partida.textoDeLaCaja.isNotEmpty() || partida.fase == FaseDePartida.CALMA -> null
                modo.enOla && !modo.transitando && modo.segundosEnElModo < 6f -> if (partida.nave) ClavesDePista.NAVE else ClavesDePista.OLA
                modo.enMonigote && !modo.transitando && modo.segundosEnElModo < 6f -> ClavesDePista.MONIGOTE
                modo.enPrimeraPersona && !modo.transitando && partida.pistaDelPiano == Partida.PISTA_INICIAL -> ClavesDePista.PIANO
                else -> null
            }
            val verPista = pistas.mostrar(pistaDelModo, min(Gdx.graphics.deltaTime, 0.1f), hud >= 0.5f)
            val aviso = when {
                !oyendo -> mensaje(ciclo.estado)
                partida.giroProximo -> TEXTO_GIRO
                partida.textoDeLaCaja.isNotEmpty() && !zen -> partida.textoDeLaCaja
                partida.fase == FaseDePartida.CALMA -> textoDeCalma(modo.escena)
                else -> ""
            }
            val claveDeAviso = if (aviso.isNotEmpty()) 0 else when {
                recordSuperado && !duracionDeAvisos.agotado(DuracionDeAvisos.RECORD) -> DuracionDeAvisos.RECORD
                modo.enPrimeraPersona && !modo.transitando && partida.teclas.aviso == NivelDeTeclas.Aviso.PREGUNTA -> DuracionDeAvisos.PREGUNTA
                verPista && pistaDelModo == ClavesDePista.NAVE -> DuracionDeAvisos.NAVE
                verPista && pistaDelModo == ClavesDePista.OLA -> DuracionDeAvisos.OLA
                verPista && pistaDelModo == ClavesDePista.MONIGOTE -> DuracionDeAvisos.MONIGOTE
                modo.enPrimeraPersona && !modo.transitando && partida.pistaDelPiano == Partida.PISTA_TECLA_NUEVA -> DuracionDeAvisos.TECLA_NUEVA
                verPista && pistaDelModo == ClavesDePista.PIANO -> if (partida.carrilesActivos < 3) DuracionDeAvisos.PIANO_BLOQUEADO else DuracionDeAvisos.PIANO
                else -> 0
            }
            if (claveDeAviso != 0) UbicacionDeBotones.columnaDeAvisos(columnaDeAvisos, ancho, alto, margenDerecho, ruta.panelAbajo, fuentePequena.lineHeight, LINEAS_DEL_AVISO_LATERAL, d)
            val seDibuja = claveDeAviso != 0 && hud >= 0.99f && columnaDeAvisos.ancho > 60f * d
            val alfaDelAvisoLimitado = duracionDeAvisos.avanzar(claveDeAviso, min(Gdx.graphics.deltaTime, 0.1f), seDibuja)
            val avisoLimitado = when (claveDeAviso) {
                DuracionDeAvisos.SUBIENDO -> TEXTO_SUBIENDO
                DuracionDeAvisos.PREGUNTA -> TEXTO_PREGUNTA_CUATRO
                DuracionDeAvisos.OFRECER -> TEXTO_OFRECER_CUATRO
                DuracionDeAvisos.NAVE -> TEXTO_NAVE
                DuracionDeAvisos.OLA -> TEXTO_OLA
                DuracionDeAvisos.MONIGOTE -> TEXTO_MONIGOTE
                DuracionDeAvisos.TECLA_NUEVA -> TEXTO_PIANO_NUEVA
                DuracionDeAvisos.PIANO -> TEXTO_PIANO
                DuracionDeAvisos.PIANO_BLOQUEADO -> TEXTO_PIANO_BLOQUEADA
                DuracionDeAvisos.RECORD -> TextosDeRecord.SUPERADO
                else -> ""
            }
            val derechaDeLaVida = margenIzquierdo + ancho * VIDA_X + max(8f * d, ancho * VIDA_ANCHO)
            val botonesVisibles = botonDeVolver.visible || botonDeCambiarModo.visible
            val xDelAviso = Disposicion.inicioDelAvisoSobreBotones(Disposicion.inicioDelAviso(margenIzquierdo, d, derechaDeLaVida), colocacionDeBotones.derecha, botonesVisibles, d)
            val anchoDelAviso = ruta.panelIzquierda - xDelAviso - 32f * d
            val derechaDelAviso = ruta.panelIzquierda - 32f * d
            val xCentrado = Disposicion.inicioDelAvisoCentrado(ancho * 0.5f, xDelAviso, derechaDelAviso, 120f * d)
            val anchoCentrado = Disposicion.anchoDelAvisoCentrado(ancho * 0.5f, xDelAviso, derechaDelAviso, 120f * d)
            if (!zen && avisoLimitado.isNotEmpty() && alfaDelAvisoLimitado > 0f) {
                if (columnaDeAvisos.ancho > 60f * d) textoDelAvisoLateral.dibujar(lote, fuentePequena, avisoLimitado, TINTA_R, TINTA_G, TINTA_B, ALFA_DEL_AVISO * alfaDelAvisoLimitado * hud, columnaDeAvisos.x, columnaDeAvisos.arriba, columnaDeAvisos.ancho, Align.right, true)
            }
            if (!zen) dibujarAvisoDelGesto(modo, hud, d, ficha != null && lineaDeCaptura.textoDeLaBarra.isNotEmpty())
            if (!zen && aviso.isNotEmpty()) textoDelAviso.dibujar(lote, fuenteCuerpo, aviso, TINTA_R, TINTA_G, TINTA_B, ALFA_DEL_AVISO * hud, xCentrado, if (modo.enPrimeraPersona) min(alto - margenSuperior - Disposicion.Y_AVISO_DEL_PIANO_DP * d, alto * (1f - PistaRecta.Y_LIBRE_BAJO_EL_SEMICIRCULO / PistaRecta.ALTO)) else alto - margenSuperior - Disposicion.Y_AVISO_DEL_PIANO_DP * d, anchoCentrado, Align.center, true)
            val xDeTextos = margenIzquierdo + 24f * d
            if (!zen) textoDePuntosEnCache.dibujar(lote, fuentePequena, textoDePuntos, VERDE_R, VERDE_G, VERDE_B, 0.95f * hud, xDeTextos, alto - margenSuperior - 38f * d, ancho, Align.left, false)
            if (!zen && !partida.modo.enOla && !partida.modo.enPrimeraPersona) {
                textoDeRachaEnCache.dibujar(lote, fuentePequena, textoDeRacha, VERDE_R, VERDE_G, VERDE_B, 0.95f * hud, xDeTextos, alto - margenSuperior - 12f * d, ancho, Align.left, false)
            }
            if (partida.modo.enPrimeraPersona) {
                val memoria = ciclo.memoria.estado
                if (!zen && (memoria == MemoriaDeLaCancion.USANDO || memoria == MemoriaDeLaCancion.GRABANDO)) {
                    val textoDeMemoria = if (memoria == MemoriaDeLaCancion.USANDO) TEXTO_MEMORIA_USANDO else TEXTO_MEMORIA_GRABANDO
                    textoDeMemoriaEnCache.dibujar(lote, fuentePequena, textoDeMemoria, TINTA_R, TINTA_G, TINTA_B, 0.6f * hud, xDelAviso, alto - margenSuperior - Disposicion.Y_MEMORIA_DP * d, anchoDelAviso, Align.left, false)
                }
                if (!zen) textoDeNotasEnCache.dibujar(lote, fuentePequena, textoDeNotas, VERDE_R, VERDE_G, VERDE_B, 0.95f * hud, xDeTextos, alto - margenSuperior - 12f * d, ancho, Align.left, false)
                if (!zen && textoDeReflejo.isNotEmpty()) {
                    textoDeReflejoEnCache.dibujar(lote, fuentePequena, textoDeReflejo, VERDE_R, VERDE_G, VERDE_B, 0.95f * hud, xDeTextos, alto - margenSuperior - Disposicion.Y_REFLEJO_DP * d, ancho, Align.left, false)
                }
            }
            if (!zen) textoDeVidaEnCache.dibujar(lote, fuentePequena, TEXTO_VIDA, TINTA_R, TINTA_G, TINTA_B, 0.8f * hud, margenIzquierdo + ancho * VIDA_X - 4f * d, alto * VIDA_ABAJO - 6f * d, ancho, Align.left, false)
        }
        if (hud > 0f && botonDeVolver.visible) {
            textoDeVolverEnCache.dibujar(lote, fuentePequena, BotonDeVolver.TEXTO, TINTA_R, TINTA_G, TINTA_B, 0.95f * hud, volverX - volverRx, volverY + fuentePequena.capHeight / 2f, volverRx * 2f, Align.center, false)
        }
        if (hud > 0f && botonDeCambiarModo.visible) {
            textoDeCambiarEnCache.dibujar(lote, fuentePequena, BotonDeCambiarModo.TEXTO, TINTA_R, TINTA_G, TINTA_B, 0.9f * hud, cambiarX - cambiarRx, cambiarY + fuentePequena.capHeight / 2f, cambiarRx * 2f, Align.center, false)
            val d2 = Gdx.graphics.density
            textoDeFijarEnCache.dibujar(lote, fuentePequena, if (partida.modoFijo) BotonDeCambiarModo.TEXTO_FIJO else BotonDeCambiarModo.TEXTO_FIJAR, TINTA_R, TINTA_G, TINTA_B, 0.9f * hud, fijarX - fijarRx + 26f * d2, fijarY + fuentePequena.capHeight / 2f, fijarRx * 2f - 30f * d2, Align.center, false)
        }
        if (hud > 0f && ficha != null) {
            val yFila = 14f * d + fuentePequena.capHeight / 2f
            if (lineaDeCaptura.textoDeLaBarra.isNotEmpty()) {
                val anchoBarra = UbicacionDeBotones.anchoDeLaBarraDeCaptura(ancho, margenIzquierdo, ruta.panelIzquierda, d)
                if (anchoBarra > 40f * d) textoDeCapturaDelHud.dibujar(lote, fuentePequena, lineaDeCaptura.textoDeLaBarra, VERDE_R, VERDE_G, VERDE_B, ALFA_DE_LA_CAPTURA * hud, ancho * 0.5f - anchoBarra / 2f, UbicacionDeBotones.yDeLaCapturaEnJuego(alto, margenSuperior, d), anchoBarra, Align.center, false, "…")
            }
            textoDeLaPosicionEnCache.dibujar(lote, fuentePequena, textoDeLaPosicion, TINTA_R, TINTA_G, TINTA_B, 0.85f * hud, margenIzquierdo + 24f * d, yFila, ancho, Align.left, false)
            textoDeLaCancionEnCache.dibujar(lote, fuentePequena, textoDeLaCancion, TINTA_R, TINTA_G, TINTA_B, 0.85f * hud, ancho * 0.5f, yFila, ancho * 0.5f - margenDerecho - 24f * d, Align.right, false, "…")
        }
        if (partida.modo.enPrimeraPersona) {
            for (c in 0 until RutaDeToques.CARRILES) {
                val restante = reflejoTiempoDelCarril[c]
                if (restante <= 0f) continue
                val t = 1f - restante / REFLEJO_SEGUNDOS
                val ancho1 = 120f * d
                textosDeBono[c].dibujar(lote, fuentePequena, TEXTOS_DE_REFLEJO[reflejoBonoDelCarril[c]], AMBAR_R, AMBAR_G, AMBAR_B, min(1f, restante / 0.25f), xDeTecla(c) - ancho1 / 2f, alto * 0.285f + t * alto * 0.12f, ancho1, Align.center, false)
            }
        }
        fuentePequena.setColor(VERDE_R, VERDE_G, VERDE_B, 0.6f)
        lote.end()
    }

    private fun rectanguloAMano(s: Int, subida: Float, semilla: Int, c: FloatArray, a: Float, grosor: Float, d: Float) {
        val ap = apretadoDelSlot[s]
        val esc = AnimacionDelMenu.escalaAlApretar(ap)
        val br = AnimacionDelMenu.brilloAlApretar(ap)
        val mx = (lay.x0[s] + lay.x1[s]) / 2f
        val my = (lay.y0[s] + lay.y1[s]) / 2f + subida
        val xa = mx + (lay.x0[s] - mx) * esc
        val xb = mx + (lay.x1[s] - mx) * esc
        val ya = my + (lay.y0[s] + subida - my) * esc
        val yb = my + (lay.y1[s] + subida - my) * esc
        val sobra = 3f * d
        formas.setColor(c[0] + (1f - c[0]) * br, c[1] + (1f - c[1]) * br, c[2] + (1f - c[2]) * br, min(1f, a * (1f + br)))
        ladoAMano(xa - sobra, yb, xb + sobra, yb, semilla, grosor, d)
        ladoAMano(xb, yb + sobra, xb, ya - sobra, semilla + 1, grosor, d)
        ladoAMano(xb + sobra, ya, xa - sobra, ya, semilla + 2, grosor, d)
        ladoAMano(xa, ya - sobra, xa, yb + sobra, semilla + 3, grosor, d)
    }

    private fun ladoAMano(xa: Float, ya: Float, xb: Float, yb: Float, semilla: Int, grosor: Float, d: Float) {
        val dx = xb - xa
        val dy = yb - ya
        val largo = sqrt(dx * dx + dy * dy)
        if (largo < 1f) return
        val nx = -dy / largo
        val ny = dx / largo
        val pasos = max(2, (largo / (24f * d)).toInt())
        var ax = xa
        var ay = ya
        for (i in 1..pasos) {
            val t = i.toFloat() / pasos
            val px0 = xa + dx * t
            val py0 = ya + dy * t
            val o = if (i == pasos) 0f else TrazoAMano.ondulacion(px0 / ancho * 3f + py0 / alto * 3f, semilla, tiempoDeTrazo) * 1.8f * d * amplitud
            val bx = px0 + nx * o
            val by = py0 + ny * o
            formas.rectLine(ax, ay, bx, by, grosor)
            ax = bx
            ay = by
        }
    }

    private fun mirixActivo(): Boolean =
        (menu.pantalla == Pantalla.MENU || menu.pantalla == Pantalla.SALIENDO) && menu.pagina == PaginaDelMenu.PRINCIPAL &&
            !listaAbierta && !calibracionActiva && disposicionDeMirix.visible

    private fun elegirElBaileDeMirix() {
        val snap = ciclo.canciones.instantanea
        val clave = appDeLaFila.claveActual
        val duracion = appDeLaFila.duracionActual
        val hay = appDeLaFila.aplicacionActual.isNotEmpty()
        if (snap === instantaneaDeMirix && clave == claveDeMirix && duracion == duracionDeMirix && hay == hayAppDeMirix) return
        instantaneaDeMirix = snap
        claveDeMirix = clave
        duracionDeMirix = duracion
        hayAppDeMirix = hay
        val fila = if (snap == null) -1 else BaileDeMirix.indiceSonando(snap.hashes, snap.duraciones, snap.cantidad, clave, duracion, hay, MemoriaDeCanciones.TOLERANCIA_MS)
        baileDeMirix = BaileDeMirix.baileDelGrupo(if (snap != null && fila >= 0) snap.grupos[fila] else GrupoDeRitmo.SIN_DATOS)
        pulsosDeMirix = if (snap != null && fila >= 0) snap.pulsosPorMinuto(fila) else 0f
    }

    private fun avanzarAMirix(segundos: Float) {
        if (!mirixActivo()) return
        val vista = ciclo.canciones
        if (vista.instantanea == null && !vista.cargando) vista.abrir()
        elegirElBaileDeMirix()
        bailarinDeMirix.reducido = anim.reducido
        bailarinDeMirix.avanzar(segundos, baileDeMirix, pulsosDeMirix, ciclo.estado == Estado.OYENDO)
    }

    private fun dibujarAMirix(v: Float, d: Float, subida: Float) {
        if (!mirixActivo() || menu.enAjustes) return
        val l = disposicionDeMirix
        lienzoDeMirix.alfa = v
        val grosor = max(1.6f * d, 5f * alto / 1080f)
        formas.setColor(90f / 255f, 92f / 255f, 86f / 255f, v)
        ladoAMano(l.sueloX0, l.sueloY + subida, l.sueloX1, l.sueloY + subida, 81, grosor, d)
        val cuadro = if (anim.reducido) 0 else BaileDeMirix.cuadroDeLapiz(reloj)
        dibujoDeMirix.dibujar(bailarinDeMirix.pose, cuadro, l.origenX, l.origenY + subida, l.escala)
    }

    private inner class LienzoDeMirixGdx : LienzoDeMirix {
        var alfa = 1f

        override fun color(rgb: Int) {
            formas.setColor(((rgb shr 16) and 255) / 255f, ((rgb shr 8) and 255) / 255f, (rgb and 255) / 255f, alfa)
        }

        override fun triangulo(x1: Float, y1: Float, x2: Float, y2: Float, x3: Float, y3: Float) {
            formas.triangle(x1, y1, x2, y2, x3, y3)
        }
    }

    private fun dibujarFlechas(subida: Float, v: Float, d: Float) {
        val s = DisposicionDelMenu.FLECHAS
        if (!lay.visible[s]) return
        val saliendo = menu.pantalla == Pantalla.SALIENDO
        val disparo = if (saliendo) AnimacionDelMenu.disparoDeFlechas(v, anim.reducido) else 0f
        val a = if (saliendo) AnimacionDelMenu.alfaDeFlechas(v, anim.reducido) else v
        val ap = apretadoDelSlot[DisposicionDelMenu.JUGAR]
        val escala = anim.respiracion * AnimacionDelMenu.escalaAlApretar(ap)
        val br = AnimacionDelMenu.brilloAlApretar(ap)
        val dy = if (saliendo && !anim.reducido) 0f else subida
        val mx = (lay.x0[s] + lay.x1[s]) / 2f + disparo * ancho * 0.8f
        val my = (lay.y0[s] + lay.y1[s]) / 2f + dy
        val mitadX = (lay.x1[s] - lay.x0[s]) / 2f * escala * (1f + 0.5f * disparo)
        val mitadY = (lay.y1[s] - lay.y0[s]) / 2f * escala * (1f - 0.15f * disparo)
        val xa = mx - mitadX
        val xb = mx + mitadX
        val ya = my - mitadY
        val yb = my + mitadY
        val hueco = (xb - xa) * 0.04f
        val ancho1 = ((xb - xa) - hueco) / 2f
        val grosor = max(2f * d, 13f * alto / 1080f) * AnimacionDelMenu.escalaAlApretar(ap * 0.5f)
        val x2 = xa + ancho1 + hueco
        val ym = my
        formas.setColor(RELLENO_FLECHAS[0] + (1f - RELLENO_FLECHAS[0]) * br, RELLENO_FLECHAS[1] + (1f - RELLENO_FLECHAS[1]) * br, RELLENO_FLECHAS[2] + (1f - RELLENO_FLECHAS[2]) * br, a)
        formas.triangle(xa, ya, xa, yb, xa + ancho1, ym)
        formas.triangle(x2, ya, x2, yb, xb, ym)
        formas.setColor(CONTORNO_FLECHAS[0] + (1f - CONTORNO_FLECHAS[0]) * br, CONTORNO_FLECHAS[1] + (1f - CONTORNO_FLECHAS[1]) * br, CONTORNO_FLECHAS[2] + (1f - CONTORNO_FLECHAS[2]) * br, a)
        ladoAMano(xa, yb, xa, ya, 71, grosor, d)
        ladoAMano(xa, ya, xa + ancho1, ym, 72, grosor, d)
        ladoAMano(xa + ancho1, ym, xa, yb, 73, grosor, d)
        ladoAMano(x2, yb, x2, ya, 74, grosor, d)
        ladoAMano(x2, ya, xb, ym, 75, grosor, d)
        ladoAMano(xb, ym, x2, yb, 76, grosor, d)
    }

    private fun dibujarFormasDelMenu(v: Float, d: Float, subida: Float) {
        val primero = if (menu.enAjustes) DisposicionDelMenu.PRIMERO_DE_AJUSTES else DisposicionDelMenu.PRIMERO_DE_PRINCIPAL
        val ultimo = if (menu.enAjustes) DisposicionDelMenu.ULTIMO_DE_AJUSTES else DisposicionDelMenu.ULTIMO_DE_PRINCIPAL
        val grosor = max(1.6f * d, 5f * alto / 1080f)
        dibujarAMirix(v, d, subida)
        if (menu.enAjustes && lay.visible[DisposicionDelMenu.A_VOLVER]) {
            val av = DisposicionDelMenu.A_VOLVER
            dibujarRetroceso((lay.x0[av] + lay.x1[av]) / 2f, (lay.y0[av] + lay.y1[av]) / 2f + subida, 155f * horizontalDelMenu(), 100f * alto / 1080f, v, d)
        }
        if (!menu.enAjustes) {
            val u = DisposicionDelMenu.SUBRAYADO
            if (lay.visible[u]) lineaOndulada(lay.x0[u], lay.x1[u], (lay.y0[u] + lay.y1[u]) / 2f + subida, 11, TINTA_R, TINTA_G, TINTA_B, 0.8f * v, d)
            dibujarFlechas(subida, v, d)
            if (laySel.visible) dibujarSelectorDeModo(v, d, subida)
        }
        for (s in primero..ultimo) {
            if (!lay.visible[s]) continue
            if (lay.esRectangulo(s)) {
                val encendido = (s == DisposicionDelMenu.FILA_SILENCIO + 3 && puente.silencioJugando) || (s == DisposicionDelMenu.FILA_CAPTURADOR + 3 && puente.modoCapturador) || (s == DisposicionDelMenu.FILA_ZEN + 3 && zen) || s == DisposicionDelMenu.FILA_MANUAL + 3
                val a = (if (ocupadoDelSlot[s]) 0.45f else 1f) * v
                rectanguloAMano(s, subida, s * 5 + 3, if (encendido) CONTORNO_FLECHAS else GRIS_DE_BORDE, a, grosor, d)
            } else if ((s - DisposicionDelMenu.PRIMERA_FILA) % DisposicionDelMenu.TAMANO_DE_FILA == 0 && s >= DisposicionDelMenu.PRIMERA_FILA && s < DisposicionDelMenu.AVISO) {
                formas.setColor(GRIS_DE_BORDE[0], GRIS_DE_BORDE[1], GRIS_DE_BORDE[2], 0.4f * v)
                formas.rectLine(lay.x0[s], lay.y0[s] + subida - 2f * d, lay.x1[s], lay.y0[s] + subida - 2f * d, max(1f, d))
            }
        }
    }

    private fun codigoDeColor(s: Int): Int {
        val l = DisposicionDelMenu
        if (s == l.TITULO || s == l.A_TITULO || s == l.A_VOLVER) return COLOR_TINTA
        if (s == l.JUGAR_TEXTO) return COLOR_PLAY
        if (s == l.INFO) return if (infoEsVivo) COLOR_VERDE else COLOR_GRIS
        if (s == l.AVISO) return if (avisoDelMenuVerde) COLOR_VERDE else COLOR_GRIS
        if (s >= l.PRIMERA_FILA && s < l.AVISO) {
            val k = (s - l.PRIMERA_FILA) % l.TAMANO_DE_FILA
            if (k == 1) return COLOR_TINTA
            if (s == l.FILA_MANUAL + 3) return COLOR_VERDE
            if (s == l.FILA_SILENCIO + 3) return if (puente.silencioJugando) COLOR_VERDE else COLOR_GRIS
            if (s == l.FILA_CAPTURADOR + 3) return if (puente.modoCapturador) COLOR_VERDE else COLOR_GRIS
            if (s == l.FILA_ZEN + 3) return if (zen) COLOR_VERDE else COLOR_GRIS
            return COLOR_GRIS
        }
        return COLOR_GRIS
    }

    private fun dibujarTextosDelMenu(v: Float, d: Float, subida: Float) {
        val l = DisposicionDelMenu
        val primero = if (menu.enAjustes) l.PRIMERO_DE_AJUSTES else l.PRIMERO_DE_PRINCIPAL
        val ultimo = if (menu.enAjustes) l.ULTIMO_DE_AJUSTES else l.ULTIMO_DE_PRINCIPAL
        if (!menu.enAjustes && lay.visible[l.SIMBOLO]) {
            val sx = lay.x0[l.SIMBOLO]
            val sy = lay.y0[l.SIMBOLO] + subida
            val sw = lay.x1[l.SIMBOLO] - sx
            val sh = lay.y1[l.SIMBOLO] - lay.y0[l.SIMBOLO]
            if (anim.reducido) {
                lote.setColor(1f, 1f, 1f, v)
                lote.draw(simbolo, sx, sy, sw, sh)
            } else {
                val frente = AnimacionDelMenu.frenteDelDibujo(anim.progresoDelDibujo())
                val fw = sw / FRANJAS_DEL_SIMBOLO
                for (k in 0 until FRANJAS_DEL_SIMBOLO) {
                    val pos = (k + 0.5f) / FRANJAS_DEL_SIMBOLO
                    val local = AnimacionDelMenu.deformacionDeDibujo(frente, pos)
                    if (local <= 0f) continue
                    val izq = max(0f, 1f - pos / 0.2f)
                    val der = max(0f, (pos - 0.8f) / 0.2f)
                    val dy = (izq * izq * anim.ondaIzquierda + der * der * anim.ondaDerecha) * sh * 0.035f - (1f - local) * sh * 0.06f
                    lote.setColor(1f, 1f, 1f, v * local)
                    lote.draw(franjasDelSimbolo[k], sx + k * fw, sy + dy, fw, sh)
                }
            }
            lote.setColor(1f, 1f, 1f, 1f)
        }
        for (s in primero..ultimo) {
            if (!lay.visible[s] || NO_LLEVA_TEXTO[s]) continue
            val f = fuenteDelSlot[s] ?: continue
            val w = lay.anchoDeTexto[s]
            if (w <= 0f) continue
            val c = COLORES_DEL_MENU[codigoDeColor(s)]
            val alfa = (if (ocupadoDelSlot[s]) 0.45f else 1f) * v
            val x = (lay.x0[s] + lay.x1[s]) / 2f - w / 2f
            val y = (lay.y0[s] + lay.y1[s]) / 2f + subida + f.capHeight / 2f
            cachesDelSlot[s].dibujar(lote, f, textoDelSlot[s], c[0], c[1], c[2], alfa, x, y, w, Align.center, false, "…")
        }
        if (!menu.enAjustes && laySel.visible) dibujarTextosDelSelector(v, subida)
    }

    private fun escalaX(): Float = min(alto / 1080f, ancho / 2400f)

    private fun horizontalDelMenu(): Float = escalaX()

    private fun rectanguloRaw(xa: Float, ya: Float, xb: Float, yb: Float, semilla: Int, c: FloatArray, a: Float, grosor: Float, d: Float) {
        val sobra = 3f * d
        formas.setColor(c[0], c[1], c[2], a)
        ladoAMano(xa - sobra, yb, xb + sobra, yb, semilla, grosor, d)
        ladoAMano(xb, yb + sobra, xb, ya - sobra, semilla + 1, grosor, d)
        ladoAMano(xb + sobra, ya, xa - sobra, ya, semilla + 2, grosor, d)
        ladoAMano(xa, ya - sobra, xa, yb + sobra, semilla + 3, grosor, d)
    }

    private fun dibujarRetroceso(cx: Float, cy: Float, w: Float, h: Float, a: Float, d: Float) {
        val c = GRIS_DE_TEXTO
        val grosor = max(1.8f * d, 7f * alto / 1080f)
        val hueco = w * 0.05f
        val t = (w - hueco) / 2f
        val xa = cx - w / 2f
        val ya = cy - h / 2f
        val yb = cy + h / 2f
        formas.setColor(c[0], c[1], c[2], a)
        ladoAMano(xa + t, yb, xa, cy, 81, grosor, d)
        ladoAMano(xa, cy, xa + t, ya, 82, grosor, d)
        ladoAMano(xa + t, ya, xa + t, yb, 83, grosor, d)
        val x2 = xa + t + hueco
        ladoAMano(x2 + t, yb, x2, cy, 84, grosor, d)
        ladoAMano(x2, cy, x2 + t, ya, 85, grosor, d)
        ladoAMano(x2 + t, ya, x2 + t, yb, 86, grosor, d)
    }

    private fun dibujarBucle(cx: Float, cy: Float, r: Float, a: Float, d: Float) {
        val c = GRIS_DE_TEXTO
        val grosor = max(1.6f * d, 5f * alto / 1080f)
        formas.setColor(c[0], c[1], c[2], a)
        val pasos = 12
        val barrido = 150f
        for (arco in 0 until 2) {
            val inicio = if (arco == 0) 165f else 345f
            var ax = cx + r * cos(Math.toRadians(inicio.toDouble())).toFloat()
            var ay = cy + r * sin(Math.toRadians(inicio.toDouble())).toFloat()
            for (k in 1..pasos) {
                val ang = Math.toRadians((inicio - barrido * k / pasos).toDouble())
                val bx = cx + r * cos(ang).toFloat()
                val by = cy + r * sin(ang).toFloat()
                ladoAMano(ax, ay, bx, by, 87 + arco * 16 + k, grosor, d)
                ax = bx
                ay = by
            }
            val fin = Math.toRadians((inicio - barrido).toDouble())
            val ux = sin(fin).toFloat()
            val uy = -cos(fin).toFloat()
            val punta = r * 0.6f
            val c1 = 0.8660254f
            val s1 = 0.5f
            formas.rectLine(ax, ay, ax - punta * (ux * c1 - uy * s1), ay - punta * (uy * c1 + ux * s1), grosor)
            formas.rectLine(ax, ay, ax - punta * (ux * c1 + uy * s1), ay - punta * (uy * c1 - ux * s1), grosor)
        }
    }

    private fun rellenoDeGarabato(xa: Float, xb: Float, ya: Float, yb: Float, c: FloatArray, a: Float, d: Float) {
        if (xb - xa < 1f) return
        formas.setColor(c[0], c[1], c[2], a)
        val medio = max(4f * d, (yb - ya) * 0.8f)
        val g = max(1.2f, 1.5f * d)
        var ax = xa
        var ay = ya
        var arriba = true
        while (ax < xb) {
            val bx = min(xb, ax + medio)
            val by = if (arriba) yb else ya
            formas.rectLine(ax, ay, bx, by, g)
            ax = bx
            ay = by
            arriba = !arriba
        }
    }

    private fun dibujarFormasDePuntajes(v: Float, d: Float) {
        val L = DisposicionDePuntajes
        val grosor = max(1.6f * d, 5f * alto / 1080f)
        val verde = COLORES_DE_LISTA[1]
        val crema = COLORES_DE_LISTA[0]
        dibujarRetroceso((layP.x0[L.ATRAS] + layP.x1[L.ATRAS]) / 2f, (layP.y0[L.ATRAS] + layP.y1[L.ATRAS]) / 2f, 155f * layP.escalaHorizontal, 100f * alto / 1080f, v, d)
        lineaOndulada(layP.x0[L.SUBRAYADO], layP.x1[L.SUBRAYADO], (layP.y0[L.SUBRAYADO] + layP.y1[L.SUBRAYADO]) / 2f, 11, crema[0], crema[1], crema[2], 0.8f * v, d)
        for (k in 0 until L.FILTROS) {
            val s = L.FILTRO0 + k
            rectanguloRaw(layP.x0[s], layP.y0[s], layP.x1[s], layP.y1[s], 801 + 4 * k, if (k == puntajes.filtro) verde else GRIS_DE_BORDE, v, grosor, d)
        }
        lineaOndulada(layP.x0[L.SUELO], layP.x1[L.SUELO], layP.y0[L.SUELO], 19, GRIS_DE_BORDE[0], GRIS_DE_BORDE[1], GRIS_DE_BORDE[2], 0.8f * v, d)
        dibujarMirixDePuntajes(layP.mirixX, layP.mirixY, layP.mirixEscala, L.MIRIX_POSE, v, d)
        val total = puntajes.cantidad
        if (total == 0) return
        formas.flush()
        Gdx.gl.glEnable(GL20.GL_SCISSOR_TEST)
        Gdx.gl.glScissor(0, layP.y0[L.AREA].toInt(), ancho.toInt(), (layP.y1[L.AREA] - layP.y0[L.AREA]).toInt().coerceAtLeast(0))
        var i = layP.primeraFila(desplazamientoDePuntajes)
        while (i < total) {
            val arriba = layP.arribaDeLaFila(i, desplazamientoDePuntajes)
            if (arriba <= layP.y0[L.AREA]) break
            val y = layP.yDelDivisor(arriba)
            formas.setColor(GRIS_DE_BORDE[0], GRIS_DE_BORDE[1], GRIS_DE_BORDE[2], 0.35f * v)
            ladoAMano(layP.x0[L.AREA], y, layP.x1[L.AREA], y, 850 + (i and 7), max(1f, d), d)
            i++
        }
        formas.flush()
        Gdx.gl.glDisable(GL20.GL_SCISSOR_TEST)
        if (layP.pulgarArriba > layP.pulgarAbajo) {
            formas.setColor(GRIS_DE_BORDE[0], GRIS_DE_BORDE[1], GRIS_DE_BORDE[2], 0.7f * v)
            formas.rect(layP.x0[L.PISTA], layP.pulgarAbajo, layP.x1[L.PISTA] - layP.x0[L.PISTA], layP.pulgarArriba - layP.pulgarAbajo)
        }
    }

    private fun dibujarMirixDePuntajes(x: Float, y: Float, escala: Float, pose: Int, v: Float, d: Float) {
        val tabla = BaileDeMirix.tablas[BaileDeMirix.ELECTRO]
        tabla.rellenar(poseDePuntajes, INSTANTE_DE_FIESTA_DE_MIRIX)
        poseDePuntajes.cara = DibujoDeMirix.FELIZ
        lienzoDeMirix.alfa = v
        val cuadro = if (anim.reducido) 0 else BaileDeMirix.cuadroDeLapiz(reloj)
        val salto = if (anim.reducido) 0f else abs(sin(reloj * PI.toFloat() * SALTOS_DE_MIRIX_POR_SEGUNDO)) * SALTO_DE_MIRIX * escala
        dibujoDeMirix.dibujar(poseDePuntajes, cuadro, x, y + salto, escala)
    }

    private fun centroYDePuntajes(s: Int): Float = (layP.y0[s] + layP.y1[s]) / 2f

    private fun textoDePuntajes(cache: TextoEnCache, f: BitmapFont, tamano: Float, t: String, c: FloatArray, a: Float, x: Float, yCentro: Float, anchoMaximo: Float, alinear: Int) {
        textoConPixeles(cache, f, layP.tamano(tamano), t, c, a, x, yCentro, anchoMaximo, alinear)
    }

    private fun dibujarTextosDelSelector(v: Float, subida: Float) {
        val L = DisposicionDelSelector
        textoConPixeles(etiquetaDelSelector, fuenteCuerpo, laySel.tamano(56f), SelectorDeModo.ETIQUETA, GRIS_DE_TEXTO, v, laySel.x0[L.ETIQUETA], laySel.centroY(L.ETIQUETA) + subida, laySel.x1[L.ETIQUETA] - laySel.x0[L.ETIQUETA], Align.center)
        textoConPixeles(nombreDelSelector, fuenteTitulo, laySel.tamano(92f), selectorDeModo.nombre, COLORES_DE_LISTA[1], v, laySel.x0[L.NOMBRE], laySel.centroY(L.NOMBRE) + subida, laySel.x1[L.NOMBRE] - laySel.x0[L.NOMBRE], Align.center)
    }

    private fun dibujarSelectorDeModo(v: Float, d: Float, subida: Float) {
        val L = DisposicionDelSelector
        val crema = COLORES_DE_LISTA[0]
        val verde = COLORES_DE_LISTA[1]
        val trazo = max(2f * d, laySel.tamano(11f))
        formas.setColor(crema[0], crema[1], crema[2], 0.9f * v)
        for (lado in intArrayOf(-1, 1)) {
            val s = if (lado < 0) L.FLECHA_IZQ else L.FLECHA_DER
            val punta = if (lado < 0) laySel.x0[s] + (laySel.x1[s] - laySel.x0[s]) * 0.05f else laySel.x1[s] - (laySel.x1[s] - laySel.x0[s]) * 0.05f
            val base = if (lado < 0) laySel.x0[s] + (laySel.x1[s] - laySel.x0[s]) * 0.55f else laySel.x1[s] - (laySel.x1[s] - laySel.x0[s]) * 0.55f
            val cy = laySel.centroY(s) + subida
            val medio = laySel.tamano(45f)
            formas.rectLine(base, cy + medio, punta, cy, trazo)
            formas.rectLine(punta, cy, base, cy - medio, trazo)
        }
        for (k in 0 until L.PUNTOS) {
            val s = L.PUNTO0 + k
            val elegido = k == selectorDeModo.indice
            val c = if (elegido) verde else GRIS_DE_BORDE
            formas.setColor(c[0], c[1], c[2], v)
            formas.circle(laySel.centroX(s), laySel.centroY(s) + subida, laySel.tamano(if (elegido) 11f else 7f), 16)
        }
        dibujarIconoDelSelector(selectorDeModo.indice, laySel.centroX(L.ICONO), laySel.centroY(L.ICONO) + subida, laySel.tamano(300f), v, d)
    }

    private fun dibujarIconoDelSelector(indice: Int, cx: Float, cy: Float, lado: Float, a: Float, d: Float) {
        val crema = COLORES_DE_LISTA[0]
        val verde = COLORES_DE_LISTA[1]
        val grueso = max(1.8f * d, lado * 0.02f)
        when (indice) {
            SelectorDeModo.AL_AZAR -> {
                val r = lado * 0.32f
                val p = lado * 0.13f
                formas.setColor(crema[0], crema[1], crema[2], a)
                formas.rectLine(cx - r, cy - r, cx + r, cy + r, grueso * 1.6f)
                formas.rectLine(cx - r, cy + r, cx + r, cy - r, grueso * 1.6f)
                formas.triangle(cx + r + p * 0.5f, cy + r + p * 0.5f, cx + r - p, cy + r, cx + r, cy + r - p)
                formas.triangle(cx + r + p * 0.5f, cy - r - p * 0.5f, cx + r - p, cy - r, cx + r, cy - r + p)
            }
            ColaDeModos.ORBE + 1 -> {
                val r = lado * 0.22f
                val n = 5
                formas.setColor(verde[0], verde[1], verde[2], 0.2f * a)
                formas.circle(cx, cy, lado * 0.42f, 28)
                var ax = cx
                var ay = cy + r
                for (i in 1..n) {
                    val ang = (PI / 2.0 + 2.0 * PI * i / n).toFloat()
                    val x = cx + cos(ang) * r
                    val y = cy + sin(ang) * r
                    formas.setColor(1f, 1f, 1f, a)
                    formas.rectLine(ax, ay, x, y, grueso * 1.6f)
                    formas.setColor(verde[0], verde[1], verde[2], 0.9f * a)
                    formas.rectLine(x, y, cx + cos(ang) * r * 1.7f, cy + sin(ang) * r * 1.7f, grueso)
                    ax = x
                    ay = y
                }
            }
            ColaDeModos.PIANO + 1 -> {
                val w = lado * 0.22f
                val h = lado * 0.5f
                for (k in 0 until 3) {
                    val x = cx + (k - 1) * (w + lado * 0.04f) - w / 2f
                    if (k == 1) {
                        formas.setColor(verde[0], verde[1], verde[2], 0.35f * a)
                        formas.rect(x, cy - h / 2f, w, h)
                    }
                    rectanguloRaw(x, cy - h / 2f, x + w, cy + h / 2f, 900 + k * 4, if (k == 1) verde else crema, a, grueso, d)
                }
                formas.setColor(AMBAR_DE_LISTA[0], AMBAR_DE_LISTA[1], AMBAR_DE_LISTA[2], a)
                val nr = lado * 0.05f
                formas.circle(cx - nr, cy - h * 0.05f, nr, 14)
                formas.rectLine(cx, cy - h * 0.05f, cx, cy + h * 0.28f, grueso)
            }
            ColaDeModos.OLA + 1 -> {
                val dib = Dibujos.de("wave")
                val w = lado * 0.5f
                formas.setColor(CIAN_R, CIAN_G, CIAN_B, 0.6f * a)
                var ax = cx - lado * 0.5f
                var ay = cy
                for (i in 1..16) {
                    val x = cx - lado * 0.5f + lado * 0.3f * i / 16f
                    val y = cy + sin(i * 0.9f) * lado * 0.05f * i / 16f
                    formas.rectLine(ax, ay, x, y, grueso * (0.5f + i / 16f))
                    ax = x
                    ay = y
                }
                dibujarDibujo(dib, cx + lado * 0.08f, cy, w, w * dib.alto / dib.ancho, 0f, false, 11, false, CIAN_R, CIAN_G, CIAN_B, 0.12f * a, 3.5f * d, 1f, 1f, 1f, a, 1f * d)
            }
            ColaDeModos.NAVE + 1 -> {
                val dib = Dibujos.de("ship")
                val w = lado * 0.62f
                dibujarDibujo(dib, cx, cy, w, w * dib.alto / dib.ancho, 0f, false, 17, false, CIAN_R, CIAN_G, CIAN_B, 0.14f * a, 3.2f * d, 1f, 1f, 1f, a, 1f * d)
                val bx = cx - w * 0.5f
                formas.setColor(NARANJA_R, NARANJA_G, NARANJA_B, 0.85f * a)
                formas.triangle(bx, cy + lado * 0.04f, bx, cy - lado * 0.04f, bx - lado * 0.17f, cy)
                formas.setColor(1f, 0.95f, 0.55f, 0.9f * a)
                formas.triangle(bx, cy + lado * 0.02f, bx, cy - lado * 0.02f, bx - lado * 0.09f, cy)
            }
            else -> {
                val k = lado * 0.62f / FiguraDelMonigote.ALTO_TOTAL
                dibujarFiguraDelMonigote(cx, cy - FiguraDelMonigote.CENTRO_Y * k, k, k, 0f, 1f, 0f, 0f, 1f, a, d)
            }
        }
    }

    private fun textoConPixeles(cache: TextoEnCache, f: BitmapFont, pixeles: Float, t: String, c: FloatArray, a: Float, x: Float, yCentro: Float, anchoMaximo: Float, alinear: Int) {
        val base = if (f === fuenteTitulo) TITULO_SP else CUERPO_SP
        f.data.setScale(pixeles / (base * Gdx.graphics.density))
        cache.dibujar(lote, f, t, c[0], c[1], c[2], a, x, yCentro + f.capHeight / 2f, anchoMaximo, alinear, false, "…")
        f.data.setScale(1f)
    }

    private fun dibujarTextosDePuntajes(v: Float) {
        val L = DisposicionDePuntajes
        val crema = COLORES_DE_LISTA[0]
        val verde = COLORES_DE_LISTA[1]
        val gris = GRIS_DE_TEXTO
        textoDePuntajes(tituloDePuntajes, fuenteTitulo, 130f, TextosDeLaLista.TITULO_DE_PUNTAJES, crema, v, layP.x0[L.TITULO], centroYDePuntajes(L.TITULO), layP.x1[L.TITULO] - layP.x0[L.TITULO], Align.center)
        for (k in 0 until L.FILTROS) {
            val s = L.FILTRO0 + k
            textoDePuntajes(filtrosDePuntajes[k], fuenteCuerpo, 56f, TextosDeLaLista.FILTROS_DE_PUNTAJES[k], if (k == puntajes.filtro) verde else gris, v, layP.x0[s], centroYDePuntajes(s), layP.x1[s] - layP.x0[s], Align.center)
        }
        textoDePuntajes(etiquetaDelMejor, fuenteCuerpo, 56f, TextosDeLaLista.TU_MEJOR, gris, v, layP.x0[L.TU_MEJOR], centroYDePuntajes(L.TU_MEJOR), layP.x1[L.TU_MEJOR] - layP.x0[L.TU_MEJOR], Align.center)
        textoDePuntajes(valorDelMejor, fuenteTitulo, 110f, puntajes.textoDelMejor, EstiloDePuntajes.ORO, v, layP.x0[L.MEJOR], centroYDePuntajes(L.MEJOR), layP.x1[L.MEJOR] - layP.x0[L.MEJOR], Align.center)
        val total = puntajes.cantidad
        if (total == 0) {
            textoDePuntajes(avisoDePuntajes, fuenteCuerpo, 56f, puntajes.textoDelAviso(), crema, 0.8f * v, layP.x0[L.AVISO], centroYDePuntajes(L.AVISO), layP.x1[L.AVISO] - layP.x0[L.AVISO], Align.center)
            return
        }
        lote.flush()
        Gdx.gl.glEnable(GL20.GL_SCISSOR_TEST)
        Gdx.gl.glScissor(0, layP.y0[L.AREA].toInt(), ancho.toInt(), (layP.y1[L.AREA] - layP.y0[L.AREA]).toInt().coerceAtLeast(0))
        var i = layP.primeraFila(desplazamientoDePuntajes)
        while (i < total) {
            val arriba = layP.arribaDeLaFila(i, desplazamientoDePuntajes)
            if (arriba <= layP.y0[L.AREA]) break
            val c = i and (FILAS_DE_PUNTAJES_EN_CACHE - 1)
            val centro = layP.yDelCentro(arriba)
            val colorDelNumero = EstiloDePuntajes.colorDelNumero(i)
            val fuenteDelNumero = if (i == 0) fuenteTitulo else fuenteCuerpo
            textoDePuntajes(numerosDePuntajes[c], fuenteDelNumero, EstiloDePuntajes.tamanoDelNumero(i), puntajes.numero(i), colorDelNumero, v, layP.xDelNumero() - layP.anchoDelNumero() / 2f, centro, layP.anchoDelNumero(), Align.center)
            val colorDelNombre = if (EstiloDePuntajes.esVerde(i)) verde else crema
            val colorDelNombreFinal = if (puntajes.borradas[i]) GRIS_DE_BORDE else colorDelNombre
            textoDePuntajes(nombresDePuntajes[c], fuenteCuerpo, EstiloDePuntajes.NOMBRE, puntajes.titulos[i], colorDelNombreFinal, v, layP.xDelNombre(), layP.yDelNombre(arriba), layP.anchoDelTexto(), Align.left)
            textoDePuntajes(detallesDePuntajes[c], fuenteCuerpo, EstiloDePuntajes.DETALLE, puntajes.detalles[i], gris, v, layP.xDelNombre(), layP.yDelDetalle(arriba), layP.anchoDelTexto(), Align.left)
            textoDePuntajes(valoresDePuntajes[c], fuenteCuerpo, EstiloDePuntajes.tamanoDelPuntaje(i), puntajes.textosDePuntos[i], if (EstiloDePuntajes.esVerde(i)) verde else crema, v, layP.xDelPuntaje() - layP.anchoDelPuntaje(), centro, layP.anchoDelPuntaje(), Align.right)
            i++
        }
        lote.flush()
        Gdx.gl.glDisable(GL20.GL_SCISSOR_TEST)
    }

    private fun dibujarFormasDelManual(v: Float, d: Float) {
        val L = DisposicionDelManual
        val grosor = max(1.6f * d, 5f * alto / 1080f)
        val a = L.ATRAS
        if (layM.visible[a]) dibujarRetroceso((layM.x0[a] + layM.x1[a]) / 2f, (layM.y0[a] + layM.y1[a]) / 2f, 155f * escalaX(), 100f * alto / 1080f, v, d)
        if (layM.indiceDePagina < 0) return
        val pagina = ContenidoDelManual.paginas[layM.indiceDePagina]
        aLapiz = 0.95f * v
        dLapiz = d
        grosorDeLapiz = max(1.4f * d, 4f * alto / 1080f)
        for (k in 0 until layM.paneles) {
            val base = L.slot(k, 0)
            rectanguloRaw(layM.x0[base + L.PANEL], layM.y0[base + L.PANEL], layM.x1[base + L.PANEL], layM.y1[base + L.PANEL], 701 + 4 * k, GRIS_DE_BORDE, v, grosor, d)
            val s = base + L.DIBUJO
            dibujosDelManual.dibujar(lapizDelManual, pagina.paneles[k].dibujo, layM.x0[s], layM.y0[s], layM.x1[s], layM.y1[s])
        }
        val c = GRIS_DE_TEXTO
        val trazoDeFlecha = max(1.8f * d, 6f * alto / 1080f)
        for (lado in 0 until 2) {
            val s = if (lado == 0) L.FLECHA_IZQ else L.FLECHA_DER
            val hay = if (lado == 0) navegacionDelManual.hayAnterior else navegacionDelManual.haySiguiente
            val cx = (layM.x0[s] + layM.x1[s]) / 2f
            val cy = (layM.y0[s] + layM.y1[s]) / 2f
            val m = min(layM.x1[s] - layM.x0[s], layM.y1[s] - layM.y0[s]) * 0.2f
            val signo = if (lado == 0) 1f else -1f
            formas.setColor(c[0], c[1], c[2], (if (hay) 1f else 0.25f) * v)
            ladoAMano(cx + signo * m * 0.6f, cy + m * 1.3f, cx - signo * m * 0.6f, cy, 711 + lado * 2, trazoDeFlecha, d)
            ladoAMano(cx - signo * m * 0.6f, cy, cx + signo * m * 0.6f, cy - m * 1.3f, 712 + lado * 2, trazoDeFlecha, d)
        }
        val yp = (layM.y0[L.PUNTOS] + layM.y1[L.PUNTOS]) / 2f
        val verde = COLORES_DE_LISTA[1]
        for (i in 0 until layM.total) {
            if (i == navegacionDelManual.pagina) {
                formas.setColor(verde[0], verde[1], verde[2], v)
                formas.circle(layM.centroDelPunto(i), yp, 5.5f * d, 12)
            } else {
                formas.setColor(c[0], c[1], c[2], 0.7f * v)
                formas.circle(layM.centroDelPunto(i), yp, 3.3f * d, 10)
            }
        }
    }

    private fun dibujarTextosDelManual(v: Float) {
        val L = DisposicionDelManual
        if (layM.indiceDePagina < 0) return
        val pagina = ContenidoDelManual.paginas[layM.indiceDePagina]
        val tinta = COLORES_DE_LISTA[0]
        val gris = GRIS_DE_TEXTO
        val verde = COLORES_DE_LISTA[1]
        val t = L.TITULO
        if (layM.visible[t] && layM.anchoDeTexto[t] > 0f) {
            val f = fuenteDeNivel(layM.nivelDeTexto[t])
            cachesDelManual[t].dibujar(lote, f, pagina.titulo, tinta[0], tinta[1], tinta[2], v, layM.x0[t], (layM.y0[t] + layM.y1[t]) / 2f + f.capHeight / 2f, layM.anchoDeTexto[t], Align.center, false, "…")
        }
        val n = L.CONTADOR
        if (layM.visible[n] && layM.anchoDeTexto[n] > 0f) {
            cachesDelManual[n].dibujar(lote, fuentePequena, textoDelContadorDelManual, gris[0], gris[1], gris[2], v, layM.x0[n], (layM.y0[n] + layM.y1[n]) / 2f + fuentePequena.capHeight / 2f, layM.anchoDeTexto[n], Align.center, false, "…")
        }
        for (k in 0 until layM.paneles) {
            val nombre = L.slot(k, L.NOMBRE)
            if (layM.anchoDeTexto[nombre] > 0f) {
                val f = fuenteDeNivel(layM.nivelDeTexto[nombre])
                cachesDelManual[nombre].dibujar(lote, f, pagina.paneles[k].titulo, verde[0], verde[1], verde[2], v, layM.x0[nombre], (layM.y0[nombre] + layM.y1[nombre]) / 2f + f.capHeight / 2f, layM.anchoDeTexto[nombre], Align.center, false, "…")
            }
            val texto = L.slot(k, L.TEXTO)
            if (layM.lineas[k] > 0) {
                val arriba = layM.y1[texto] - (fuentePequena.lineHeight - fuentePequena.capHeight) / 2f
                cachesDelManual[texto].dibujar(lote, fuentePequena, layM.textos[k], tinta[0], tinta[1], tinta[2], v, layM.x0[texto], arriba, layM.anchoDeTexto[texto], Align.center, false)
            }
        }
    }

    private fun fuenteDeNivel(nivel: Int): BitmapFont =
        if (nivel == DisposicionDelManual.NIVEL_TITULO) fuenteTitulo else if (nivel == DisposicionDelManual.NIVEL_CUERPO) fuenteCuerpo else fuentePequena

    private fun dibujarFormasDeLaLista(v: Float, d: Float) {
        val L = DisposicionDeLaLista
        val sxx = escalaX()
        val grosor = max(1.6f * d, 5f * alto / 1080f)
        if (layL.visible[L.ATRAS]) dibujarRetroceso((layL.x0[L.ATRAS] + layL.x1[L.ATRAS]) / 2f, (layL.y0[L.ATRAS] + layL.y1[L.ATRAS]) / 2f, 155f * sxx, 100f * alto / 1080f, v, d)
        lineaOndulada(layL.x0[L.SUBRAYADO], layL.x1[L.SUBRAYADO], (layL.y0[L.SUBRAYADO] + layL.y1[L.SUBRAYADO]) / 2f, 11, COLORES_DE_LISTA[0][0], COLORES_DE_LISTA[0][1], COLORES_DE_LISTA[0][2], 0.8f * v, d)
        rectanguloRaw(layL.x0[L.ORDEN], layL.y0[L.ORDEN], layL.x1[L.ORDEN], layL.y1[L.ORDEN], 301, GRIS_DE_BORDE, v, grosor, d)
        if (layL.visible[L.FILTRO]) rectanguloRaw(layL.x0[L.FILTRO], layL.y0[L.FILTRO], layL.x1[L.FILTRO], layL.y1[L.FILTRO], 303, if (filtroDeRitmo.activo) COLORES_DE_LISTA[1] else GRIS_DE_BORDE, v, grosor, d)
        dibujarBucle((layL.x0[L.ORDEN_SIMBOLO] + layL.x1[L.ORDEN_SIMBOLO]) / 2f, (layL.y0[L.ORDEN_SIMBOLO] + layL.y1[L.ORDEN_SIMBOLO]) / 2f, (layL.x1[L.ORDEN_SIMBOLO] - layL.x0[L.ORDEN_SIMBOLO]) * 0.4f, v, d)
        rectanguloRaw(layL.x0[L.BORRAR], layL.y0[L.BORRAR], layL.x1[L.BORRAR], layL.y1[L.BORRAR], 305, GRIS_DE_BORDE, v, grosor, d)
        val snap = ciclo.canciones.instantanea
        if (snap == null || snap.cantidad == 0 || cacheDeInstantanea !== snap) return
        formas.flush()
        Gdx.gl.glEnable(GL20.GL_SCISSOR_TEST)
        Gdx.gl.glScissor(0, layL.abajoDeLaLista().toInt(), ancho.toInt(), (layL.arribaDeLaLista() - layL.abajoDeLaLista()).toInt().coerceAtLeast(0))
        val primera = layL.primeraFila(desplazamientoDeLaLista)
        var i = primera
        val x1 = layL.x1[L.AREA]
        val x0 = layL.x0[L.AREA]
        while (i < filasMostradas) {
            val arriba = layL.arribaDeLaFila(i, desplazamientoDeLaLista)
            if (arriba <= layL.abajoDeLaLista()) break
            val r = ordenMostrado[i]
            val barra = L.F_BARRA
            val ya = arriba - layL.fy1[barra]
            val yb = arriba - layL.fy0[barra]
            val sonando = r == filaSonando
            val sinNombre = snap.sinNombre(r)
            val p = snap.porcentajes[r]
            val colorDeBarra = if (p >= 100) COLORES_DE_LISTA[1] else COLORES_DE_LISTA[2]
            val xa = layL.fx0[barra]
            val xb = layL.fx1[barra]
            rectanguloRaw(xa, ya, xb, yb, 400 + (i and 7) * 4, if (sinNombre) GRIS_DE_BORDE else colorDeBarra, 0.9f * v, max(1.2f * d, 3f * alto / 1080f), d)
            if (p > 0) rellenoDeGarabato(xa + 2f * d, xa + (xb - xa) * min(p, 100) / 100f * anim.rellenoDeFila(i) - 2f * d, ya + 2f * d, yb - 2f * d, if (sinNombre) GRIS_DE_BORDE else colorDeBarra, 0.85f * v, d)
            val yLinea = arriba - layL.filaAlto + 1f * d
            formas.setColor(GRIS_DE_BORDE[0], GRIS_DE_BORDE[1], GRIS_DE_BORDE[2], 0.35f * v)
            ladoAMano(x0 + 20f * sxx, yLinea, x1 - 20f * sxx, yLinea, 500 + (i and 7), max(1f, d), d)
            if (sonando && !confirmacionDeBorrado.abierta) {
                val ox0 = layL.fx0[L.F_ONDAS]
                val oy0 = arriba - layL.fy1[L.F_ONDAS]
                val oy1 = arriba - layL.fy0[L.F_ONDAS]
                val ancho3 = (layL.fx1[L.F_ONDAS] - ox0) / 5f
                for (k in 0 until 3) {
                    val nivel = 0.25f + 0.75f * nivelesDeLista[k]
                    val bx = ox0 + ancho3 * (1f + 2f * k) - ancho3 / 2f
                    formas.setColor(COLORES_DE_LISTA[1][0], COLORES_DE_LISTA[1][1], COLORES_DE_LISTA[1][2], v)
                    formas.rect(bx, oy0, ancho3, (oy1 - oy0) * nivel)
                }
            }
            i++
        }
        formas.flush()
        Gdx.gl.glDisable(GL20.GL_SCISSOR_TEST)
        layL.calcularPulgar(desplazamientoDeLaLista, filasMostradas)
        if (layL.pulgarArriba > layL.pulgarAbajo) {
            val px1 = layL.x1[L.PISTA]
            val px0 = layL.x0[L.PISTA]
            formas.setColor(GRIS_DE_BORDE[0], GRIS_DE_BORDE[1], GRIS_DE_BORDE[2], 0.7f * v)
            formas.rect(px0, layL.pulgarAbajo, px1 - px0, layL.pulgarArriba - layL.pulgarAbajo)
        }
    }

    private fun textoDeLista(slot: Int, color: FloatArray, a: Float, alinear: Int) {
        val L = DisposicionDeLaLista
        if (!layL.visible[slot]) return
        val f = fuenteL[slot] ?: return
        val w = layL.anchoDeTexto[slot]
        if (w <= 0f) return
        val cy = (layL.y0[slot] + layL.y1[slot]) / 2f
        val x = if (alinear == Align.center) (layL.x0[slot] + layL.x1[slot]) / 2f - w / 2f else layL.x0[slot]
        cachesL[slot].dibujar(lote, f, textoL[slot], color[0], color[1], color[2], a, x, cy + f.capHeight / 2f, w, Align.left, false, "…")
    }

    private fun dibujarLaLista(v: Float, d: Float) {
        val L = DisposicionDeLaLista
        val blanco = COLORES_DE_LISTA[0]
        val gris = GRIS_DE_TEXTO
        textoDeLista(L.TITULO, blanco, v, Align.center)
        textoDeLista(L.ORDEN_TEXTO, gris, v, Align.left)
        textoDeLista(L.FILTRO_TEXTO, if (filtroDeRitmo.activo) COLORES_DE_LISTA[1] else gris, v, Align.center)
        textoDeLista(L.BORRAR, gris, v, Align.center)
        textoDeLista(L.ETIQ_APRENDIDA, GRIS_DE_BORDE, v, Align.left)
        textoDeLista(L.ETIQ_RECORD, GRIS_DE_BORDE, v, Align.left)
        textoDeLista(L.PIE, GRIS_DE_BORDE, v, Align.center)
        textoDeLista(L.AVISO, if (avisoDeLaListaEsAmbar) AMBAR_DE_LISTA else COLORES_DE_LISTA[1], v, Align.left)
        val snap = ciclo.canciones.instantanea
        val anchoCentral = layL.x1[L.AREA] - layL.x0[L.AREA]
        val yCentro = (layL.arribaDeLaLista() + layL.abajoDeLaLista()) / 2f + fuenteCuerpo.capHeight
        if (snap == null) {
            textoCentralDeLaLista.dibujar(lote, fuenteCuerpo, TEXTO_CARGANDO_LISTA, TINTA_R, TINTA_G, TINTA_B, 0.7f * v, layL.x0[L.AREA], yCentro, anchoCentral, Align.center, false)
            return
        }
        if (snap.cantidad == 0) {
            textoCentralDeLaLista.dibujar(lote, fuenteCuerpo, TEXTO_LISTA_VACIA, TINTA_R, TINTA_G, TINTA_B, 0.8f * v, layL.x0[L.AREA], yCentro + fuenteCuerpo.capHeight, anchoCentral, Align.center, true)
            return
        }
        if (cacheDeInstantanea !== snap) return
        if (filasMostradas == 0) {
            textoCentralDeLaLista.dibujar(lote, fuenteCuerpo, TextosDeLaLista.SIN_CANCIONES_DEL_RITMO, TINTA_R, TINTA_G, TINTA_B, 0.8f * v, layL.x0[L.AREA], yCentro + fuenteCuerpo.capHeight, anchoCentral, Align.center, true)
            return
        }
        lote.flush()
        Gdx.gl.glEnable(GL20.GL_SCISSOR_TEST)
        Gdx.gl.glScissor(0, layL.abajoDeLaLista().toInt(), ancho.toInt(), (layL.arribaDeLaLista() - layL.abajoDeLaLista()).toInt().coerceAtLeast(0))
        var i = layL.primeraFila(desplazamientoDeLaLista)
        while (i < filasMostradas) {
            val arriba = layL.arribaDeLaFila(i, desplazamientoDeLaLista)
            if (arriba <= layL.abajoDeLaLista()) break
            val c = i and (FILAS_EN_CACHE - 1)
            val r = ordenMostrado[i]
            val sonando = r == filaSonando
            val sinNombre = snap.sinNombre(r)
            val nombre = L.F_NOMBRE
            val yN = arriba - (layL.fy0[nombre] + layL.fy1[nombre]) / 2f + fuenteCuerpo.capHeight / 2f
            val wN = layL.fx1[nombre] - layL.fx0[nombre]
            if (sinNombre) {
                titulosDeLaLista[c].dibujar(lote, fuenteCuerpo, TEXTO_SIN_NOMBRE, GRIS_DE_BORDE[0], GRIS_DE_BORDE[1], GRIS_DE_BORDE[2], v, layL.fx0[nombre], yN, wN, Align.left, false, "…")
            } else {
                val col = if (sonando) COLORES_DE_LISTA[1] else blanco
                titulosDeLaLista[c].dibujar(lote, fuenteCuerpo, snap.titulos[r], col[0], col[1], col[2], v, layL.fx0[nombre], yN, wN, Align.left, false, "…")
            }
            val art = L.F_ARTISTA
            val yA = arriba - (layL.fy0[art] + layL.fy1[art]) / 2f + fuentePequena.capHeight / 2f
            if (sonando) {
                val dx = layL.ondasAncho + 8f * d
                artistasDeLaLista[c].dibujar(lote, fuentePequena, textoDeSonando, COLORES_DE_LISTA[1][0], COLORES_DE_LISTA[1][1], COLORES_DE_LISTA[1][2], v, layL.fx0[art] + dx, yA, layL.fx1[art] - layL.fx0[art] - dx, Align.left, false, "…")
            } else {
                artistasDeLaLista[c].dibujar(lote, fuentePequena, lineasDeArtista[r], gris[0], gris[1], gris[2], v, layL.fx0[art], yA, layL.fx1[art] - layL.fx0[art], Align.left, false, "…")
            }
            val pct = L.F_PCT
            val yP = arriba - (layL.fy0[pct] + layL.fy1[pct]) / 2f + fuentePequena.capHeight / 2f
            val completo = snap.porcentajes[r] >= 100
            val colP = if (completo) COLORES_DE_LISTA[1] else gris
            pctsDeLaLista[c].dibujar(lote, fuentePequena, textosDePorcentaje[r], colP[0], colP[1], colP[2], v, layL.fx0[pct], yP, layL.fx1[pct] - layL.fx0[pct], Align.left, false)
            val vec = L.F_VECES
            if (layL.fx1[vec] - layL.fx0[vec] > fuentePequena.capHeight * 3f && textosDeVeces[r].isNotEmpty()) {
                vecesDeLaLista[c].dibujar(lote, fuentePequena, textosDeVeces[r], GRIS_DE_BORDE[0], GRIS_DE_BORDE[1], GRIS_DE_BORDE[2], v, layL.fx0[vec], yP, layL.fx1[vec] - layL.fx0[vec], Align.left, false, "…")
            }
            val rec = L.F_RECORD
            val yR = arriba - (layL.fy0[rec] + layL.fy1[rec]) / 2f + fuenteCuerpo.capHeight / 2f
            val sinRecord = recordModo[r] < 0
            val colR = if (sinRecord) GRIS_DE_BORDE else blanco
            recordsDeLaLista[c].dibujar(lote, fuenteCuerpo, textosDeRecord[r], colR[0], colR[1], colR[2], v, layL.fx0[rec], yR, layL.fx1[rec] - layL.fx0[rec], Align.right, false, "…")
            if (!sinRecord) {
                val mo = L.F_MODO
                val yM = arriba - (layL.fy0[mo] + layL.fy1[mo]) / 2f + fuentePequena.capHeight / 2f
                if (anchoDe(fuentePequena, textosDeModoDeRecord[r]) <= layL.fx1[mo] - layL.fx0[mo]) {
                    modosDeLaLista[c].dibujar(lote, fuentePequena, textosDeModoDeRecord[r], gris[0], gris[1], gris[2], v, layL.fx0[mo], yM, layL.fx1[mo] - layL.fx0[mo], Align.right, false)
                }
            }
            i++
        }
        lote.flush()
        Gdx.gl.glDisable(GL20.GL_SCISSOR_TEST)
    }

    private fun textoDeCaja(slot: Int, color: FloatArray, a: Float, alinear: Int) {
        textoDeLista(slot, color, a, alinear)
    }

    private fun dibujarCajaDeBorrado(v: Float, d: Float) {
        val L = DisposicionDeLaLista
        val c = confirmacionDeBorrado
        lote.flush()
        lote.end()
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA)
        empezarFormas()
        formas.setColor(FONDO, FONDO, FONDO, ALFA_DEL_FONDO_DE_LA_CAJA * v)
        formas.rect(0f, 0f, ancho, alto)
        formas.setColor(FONDO, FONDO, FONDO, 0.99f * v)
        formas.rect(layL.x0[L.CAJA], layL.y0[L.CAJA], layL.x1[L.CAJA] - layL.x0[L.CAJA], layL.y1[L.CAJA] - layL.y0[L.CAJA])
        val grosor = max(1.6f * d, 5f * alto / 1080f)
        rectanguloRaw(layL.x0[L.CAJA], layL.y0[L.CAJA], layL.x1[L.CAJA], layL.y1[L.CAJA], 601, GRIS_DE_TEXTO, v, grosor, d)
        val ba = layL.y0[L.CJ_BARRA]
        val bb = layL.y1[L.CJ_BARRA]
        val sinNombre = c.titulo.isEmpty()
        val colorDeBarra = if (cajaPorcentaje >= 100) COLORES_DE_LISTA[1] else COLORES_DE_LISTA[2]
        rectanguloRaw(layL.x0[L.CJ_BARRA], ba, layL.x1[L.CJ_BARRA], bb, 611, if (sinNombre) GRIS_DE_BORDE else colorDeBarra, v, grosor * 0.7f, d)
        if (cajaPorcentaje > 0) rellenoDeGarabato(layL.x0[L.CJ_BARRA] + 2f * d, layL.x0[L.CJ_BARRA] + (layL.x1[L.CJ_BARRA] - layL.x0[L.CJ_BARRA]) * min(cajaPorcentaje, 100) / 100f - 2f * d, ba + 2f * d, bb - 2f * d, colorDeBarra, 0.85f * v, d)
        if (layL.visible[L.CJ_RECAPTURAR]) rectanguloRaw(layL.x0[L.CJ_RECAPTURAR], layL.y0[L.CJ_RECAPTURAR], layL.x1[L.CJ_RECAPTURAR], layL.y1[L.CJ_RECAPTURAR], 621, COLORES_DE_LISTA[1], v, grosor, d)
        if (layL.visible[L.CJ_BORRAR]) rectanguloRaw(layL.x0[L.CJ_BORRAR], layL.y0[L.CJ_BORRAR], layL.x1[L.CJ_BORRAR], layL.y1[L.CJ_BORRAR], 631, COLORES_DE_LISTA[5], v, grosor, d)
        rectanguloRaw(layL.x0[L.CJ_CERRAR], layL.y0[L.CJ_CERRAR], layL.x1[L.CJ_CERRAR], layL.y1[L.CJ_CERRAR], 641, GRIS_DE_BORDE, v, grosor, d)
        formas.end()
        lote.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA)
        lote.begin()
        textoDeCaja(L.CJ_NOMBRE, if (sinNombre) GRIS_DE_BORDE else COLORES_DE_LISTA[0], v, Align.center)
        textoDeCaja(L.CJ_ARTISTA, GRIS_DE_TEXTO, v, Align.center)
        textoDeCaja(L.CJ_PCT, GRIS_DE_TEXTO, v, Align.left)
        textoDeCaja(L.CJ_RECORD, if (cajaTextoRecord == TextosDeLaLista.SIN_RECORD) GRIS_DE_BORDE else COLORES_DE_LISTA[0], v, Align.left)
        for (k in 0 until DisposicionDeLaLista.MODOS_DE_LA_CAJA) textoDeCaja(L.CJ_MODO0 + k, GRIS_DE_TEXTO, v, Align.left)
        textoDeCaja(L.CJ_PREGUNTA, AMBAR_DE_LISTA, v, Align.center)
        textoDeCaja(L.CJ_AVISO, GRIS_DE_TEXTO, v, Align.center)
        textoDeCaja(L.CJ_RECAPTURAR, COLORES_DE_LISTA[1], v, Align.center)
        textoDeCaja(L.CJ_BORRAR, COLORES_DE_LISTA[5], v, Align.center)
        textoDeCaja(L.CJ_CERRAR, GRIS_DE_TEXTO, v, Align.center)
    }

    private fun lineaDeCaja(x1: Float, y1: Float, x2: Float, y2: Float, semilla: Int, r: Float, g: Float, b: Float, a: Float, d: Float) {
        val largo = hypot(x2 - x1, y2 - y1)
        val pasos = max(1, (largo / (20f * d)).toInt())
        val nx = -(y2 - y1) / largo
        val ny = (x2 - x1) / largo
        formas.setColor(r, g, b, a)
        var ax = x1 + nx * TrazoAMano.ondulacion(0f, semilla, tiempoDeTrazo) * 2.5f * d * amplitud
        var ay = y1 + ny * TrazoAMano.ondulacion(0f, semilla, tiempoDeTrazo) * 2.5f * d * amplitud
        for (k in 1..pasos) {
            val t = k.toFloat() / pasos
            val o = TrazoAMano.ondulacion(t * 3f, semilla, tiempoDeTrazo) * 2.5f * d * amplitud
            val bx = x1 + (x2 - x1) * t + nx * o
            val by = y1 + (y2 - y1) * t + ny * o
            formas.rectLine(ax, ay, bx, by, 2.6f * d)
            ax = bx
            ay = by
        }
    }

    private fun dibujarCalibracion() {
        val estado = partida.estadoDeCalibracion
        if (estado == CalibradorDeSincronia.Estado.IDLE) return
        val d = Gdx.graphics.density
        val centro = ancho / 2f
        val yTitulo = alto * Disposicion.Y_CAL_TITULO
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA)
        empezarFormas()
        formas.setColor(FONDO, FONDO, FONDO, 0.94f)
        formas.rect(0f, 0f, ancho, alto)
        lineaOndulada(centro - ancho * 0.22f, centro + ancho * 0.22f, yTitulo - fuenteTitulo.capHeight - Disposicion.SEPARACION_DE_LA_LINEA_DP * d, 21, TINTA_R, TINTA_G, TINTA_B, 0.8f, d)
        if (estado == CalibradorDeSincronia.Estado.COLLECTING) {
            val toques = partida.toquesDeCalibracion
            val yPuntos = alto * Disposicion.Y_CAL_PUNTOS
            val paso = Disposicion.PASO_DE_PUNTOS_DP * d
            val x0 = centro - paso * (CalibradorDeSincronia.TOQUES_NECESARIOS - 1) / 2f
            for (i in 0 until CalibradorDeSincronia.TOQUES_NECESARIOS) {
                if (i < toques) {
                    formas.setColor(VERDE_R, VERDE_G, VERDE_B, 1f)
                    formas.circle(x0 + i * paso, yPuntos, Disposicion.RADIO_DE_PUNTO_DP * d, 12)
                } else {
                    formas.setColor(TINTA_R, TINTA_G, TINTA_B, 0.3f)
                    formas.circle(x0 + i * paso, yPuntos, Disposicion.RADIO_DE_PUNTO_DP * 0.55f * d, 8)
                }
            }
        }
        for (i in 0 until cantidadDeBotones) {
            val principal = botonId[i] == B_CAL_APLICAR || botonId[i] == B_CAL_REINTENTAR
            val alfa = if (botonOcupado[i]) 0.45f else 1f
            if (principal) elipseAMano(botonX[i], botonY[i], botonRx[i], botonRy[i], botonId[i] * 17 + 3, VERDE_R, VERDE_G, VERDE_B, alfa, d)
            else elipseAMano(botonX[i], botonY[i], botonRx[i], botonRy[i], botonId[i] * 17 + 3, TINTA_R, TINTA_G, TINTA_B, alfa, d)
        }
        formas.end()

        lote.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA)
        lote.begin()
        val titulo = when (estado) {
            CalibradorDeSincronia.Estado.COLLECTING -> if (partida.toquesDeCalibracion >= CalibradorDeSincronia.TOQUES_NECESARIOS) TEXTO_CAL_SIGUE else TEXTO_CAL_TOCA
            CalibradorDeSincronia.Estado.DONE -> textoDelRetraso
            else -> TEXTO_CAL_FALLO
        }
        textoDeCalibracionTitulo.dibujar(lote, fuenteTitulo, titulo, TINTA_R, TINTA_G, TINTA_B, 1f, 0f, yTitulo, ancho, Align.center, false)
        if (estado == CalibradorDeSincronia.Estado.COLLECTING) {
            textoDeCalibracionAyuda.dibujar(lote, fuentePequena, TEXTO_CAL_AYUDA, TINTA_R, TINTA_G, TINTA_B, 0.85f, 0f, alto * Disposicion.Y_CAL_AYUDA, ancho, Align.center, false)
        } else if (estado == CalibradorDeSincronia.Estado.DONE) {
            if (segundosDelAvisoDeAudio <= 0f) textoDeCalibracionAyuda.dibujar(lote, fuentePequena, TEXTO_CAL_APLICAR, TINTA_R, TINTA_G, TINTA_B, 0.85f, 0f, alto * Disposicion.Y_CAL_AYUDA, ancho, Align.center, false)
        } else {
            val motivo = when (partida.motivoDeCalibracion) {
                CalibradorDeSincronia.Motivo.TOO_FEW -> TEXTO_CAL_POCOS
                CalibradorDeSincronia.Motivo.TOO_SPREAD -> TEXTO_CAL_DISPERSOS
                CalibradorDeSincronia.Motivo.AMBIGUOUS -> TEXTO_CAL_AMBIGUA
                CalibradorDeSincronia.Motivo.ALIAS_DE_PULSO -> TEXTO_CAL_ALIAS_DE_PULSO
                CalibradorDeSincronia.Motivo.SIN_CAMBIO -> TEXTO_CAL_SIN_CAMBIO
                CalibradorDeSincronia.Motivo.CANCION_RAPIDA -> TEXTO_CAL_CANCION_RAPIDA
                CalibradorDeSincronia.Motivo.OUT_OF_RANGE -> TEXTO_CAL_FUERA
                CalibradorDeSincronia.Motivo.CHANGED -> TEXTO_CAL_CAMBIO
                CalibradorDeSincronia.Motivo.INCONSISTENT -> TEXTO_CAL_INCONSISTENTE
                CalibradorDeSincronia.Motivo.OFF_BEAT -> TEXTO_CAL_FUERA_DE_TIEMPO
                else -> TEXTO_CAL_SIN_PULSO
            }
            textoDeCalibracionMotivo.dibujar(lote, fuenteCuerpo, motivo, ROJO_R, ROJO_G, ROJO_B, 1f, ancho * 0.05f, alto * Disposicion.Y_CAL_PUNTOS + fuenteCuerpo.capHeight / 2f, ancho * 0.9f, Align.center, true)
        }
        if (segundosDelAvisoDeAudio > 0f && estado != CalibradorDeSincronia.Estado.COLLECTING) {
            textoDelAvisoDeAudio.dibujar(lote, fuenteCuerpo, TEXTO_PON_MUSICA, ROJO_R, ROJO_G, ROJO_B, 1f, 0f, alto * Disposicion.Y_CAL_AYUDA, ancho, Align.center, false)
        }
        for (i in 0 until cantidadDeBotones) {
            val principal = botonId[i] == B_CAL_APLICAR || botonId[i] == B_CAL_REINTENTAR
            val alfa = if (botonOcupado[i]) 0.45f else 1f
            if (principal) fuenteCuerpo.setColor(VERDE_R, VERDE_G, VERDE_B, alfa) else fuenteCuerpo.setColor(TINTA_R, TINTA_G, TINTA_B, alfa)
            fuenteCuerpo.draw(lote, botonTexto[i], botonX[i] - botonRx[i], botonY[i] + fuenteCuerpo.capHeight / 2f, botonRx[i] * 2f, Align.center, false)
        }
        lote.end()
    }

    private fun elipseAMano(cx: Float, cy: Float, rx: Float, ry: Float, semilla: Int, r: Float, g: Float, b: Float, a: Float, d: Float, progreso: Float = 1f) {
        val barrido = 2f * PI.toFloat() + TrazoAMano.SOLAPE_EN_RADIANES
        var ax = 0f
        var ay = 0f
        val hasta = (progreso.coerceIn(0f, 1f) * TrazoAMano.PUNTOS).toInt()
        val paso = if (nivelDeCalidad >= 1) 2 else 1
        val conHalo = nivelDeCalidad < 2
        var k = 0
        while (k <= hasta) {
            val t = k.toFloat() / TrazoAMano.PUNTOS
            val angulo = INICIO_DEL_TRAZO + t * barrido
            val f = TrazoAMano.radio(angulo, semilla, tiempoDeTrazo, amplitud) * TrazoAMano.cierre(t)
            val x = cx + cosenosDeLaElipse[k] * rx * f
            val y = cy + senosDeLaElipse[k] * ry * f
            if (k > 0) {
                if (conHalo) {
                    formas.setColor(r, g, b, a * 0.14f)
                    formas.rectLine(ax, ay, x, y, 7f * d)
                }
                formas.setColor(r, g, b, a)
                formas.rectLine(ax, ay, x, y, 2.4f * d)
            }
            ax = x
            ay = y
            k = if (k < hasta && k + paso > hasta) hasta else k + paso
        }
    }

    private fun lineaOndulada(x1: Float, x2: Float, y: Float, semilla: Int, r: Float, g: Float, b: Float, a: Float, d: Float) {
        val paso = 20f * d
        var x = x1
        var ay = y + TrazoAMano.ondulacion(x / ancho * 3f, semilla, tiempoDeTrazo) * 3f * d * amplitud
        formas.setColor(r, g, b, a)
        while (x < x2) {
            val siguiente = min(x2, x + paso)
            val by = y + TrazoAMano.ondulacion(siguiente / ancho * 3f, semilla, tiempoDeTrazo) * 3f * d * amplitud
            formas.rectLine(x, ay, siguiente, by, 2.2f * d)
            x = siguiente
            ay = by
        }
    }

    override fun pause() {}

    override fun resume() {
        if (primerResume) {
            primerResume = false
            return
        }
        if (!::fuenteTitulo.isInitialized) return
        fuenteTitulo.dispose()
        fuenteCuerpo.dispose()
        fuentePequena.dispose()
        crearFuentes()
    }

    override fun dispose() {
        formas.dispose()
        lote.dispose()
        fuenteTitulo.dispose()
        fuenteCuerpo.dispose()
        fuentePequena.dispose()
        brillo.dispose()
        simbolo.dispose()
        pixmapDelBrillo.dispose()
        destello.dispose()
        pixmapDelDestello.dispose()
    }

    private companion object {
        const val INSTANTE_DE_FIESTA_DE_MIRIX = 6.62f
        const val SALTOS_DE_MIRIX_POR_SEGUNDO = 3.2f
        const val SALTO_DE_MIRIX = 16f
        const val MAXIMO_DE_DEDOS = 6
        const val FRANJAS_DEL_SIMBOLO = 24
        const val MAXIMO_DE_BRILLOS = 64
        const val B_MUSICA = 12
        const val B_SINCRO_MENOS = 10
        const val B_SINCRO_MAS = 11
        const val TEXTO_PERFECTO = "Perfecto"
        const val TEXTO_BIEN = "Great"
        const val TEXTO_FALLO = "Bad"
        const val TEXTO_VIDA = "Vida"
        const val VIDA_X = Disposicion.VIDA_X
        const val VIDA_ANCHO = Disposicion.VIDA_ANCHO
        const val VIDA_ABAJO = Disposicion.VIDA_ABAJO
        const val VIDA_ALTO = Disposicion.VIDA_ALTO
        val MITAD_ROJA = floatArrayOf(1f, 84f / 255f, 92f / 255f)
        val MITAD_AZUL = floatArrayOf(84f / 255f, 150f / 255f, 1f)
        const val GRADO_SEGUNDOS = 0.6f
        const val ALFA_DEL_TRAZO = 0.24f
        const val ALFA_DEL_TRAZO_ENCENDIDO = 0.15f
        const val ALFA_DEL_TRAZO_EN_REPOSO = 0.24f
        const val ALFA_DEL_TRAZO_ACTIVO = 0.4f
        const val ALFA_DEL_RELLENO_DEL_CARRIL = 0.07f
        const val ALFA_DEL_BORDE_DEL_CARRIL = 0.55f
        const val GROSOR_DEL_TRAZO = 0.8f
        const val GROSOR_DEL_TRAZO_EN_REPOSO = 0.9f
        const val GROSOR_DEL_TRAZO_ACTIVO = 2.2f
        const val GROSOR_MINIMO_DEL_TRAZO = 0.5f
        const val DESVANECE_DE_LA_PALABRA = 0.2f
        const val ALFA_DE_LA_PALABRA = 0.7f
        const val Y_DE_LA_PALABRA = 0.30f
        const val SUBIDA_DE_LA_PALABRA = 0.07f
        const val ALFA_DEL_AVISO = 0.75f
        const val LINEAS_DEL_AVISO_LATERAL = 5
        const val ALFA_DE_LA_CAPTURA = 0.6f
        const val ALFA_DEL_FONDO_DE_LA_CAJA = 0.94f
        const val VIDA_BRILLO_SEGUNDOS = 0.45f
        const val MS_MAXIMOS_DE_EDAD_DEL_TOQUE = 200.0
        const val TEXTO_EXCELENTE_A = "EXCELLENT"
        const val TEXTO_EXCELENTE_B = "PERFECT"
        val LETRA_E = floatArrayOf(0.85f, 1f, 0.1f, 1f, 0.12f, 0.5f, 0.1f, 0f, 0.85f, 0f, -1f, -1f, 0.12f, 0.5f, 0.7f, 0.52f)
        val LETRA_X = floatArrayOf(0.1f, 1f, 0.9f, 0f, -1f, -1f, 0.9f, 1f, 0.1f, 0f)
        val LETRA_C = floatArrayOf(0.9f, 0.85f, 0.6f, 1f, 0.3f, 0.98f, 0.1f, 0.75f, 0.1f, 0.25f, 0.3f, 0f, 0.6f, 0.02f, 0.9f, 0.15f)
        val LETRA_L = floatArrayOf(0.1f, 1f, 0.12f, 0f, 0.85f, 0.02f)
        val LETRA_N = floatArrayOf(0.1f, 0f, 0.1f, 1f, 0.9f, 0f, 0.9f, 1f)
        val LETRA_T = floatArrayOf(0.05f, 1f, 0.95f, 0.98f, -1f, -1f, 0.5f, 1f, 0.5f, 0f)
        val LETRA_P = floatArrayOf(0.1f, 0f, 0.1f, 1f, 0.7f, 1f, 0.9f, 0.85f, 0.9f, 0.65f, 0.7f, 0.5f, 0.1f, 0.5f)
        val LETRA_F = floatArrayOf(0.9f, 1f, 0.1f, 1f, 0.1f, 0f, -1f, -1f, 0.1f, 0.5f, 0.7f, 0.52f)
        val LETRA_R = floatArrayOf(0.1f, 0f, 0.1f, 1f, 0.7f, 1f, 0.9f, 0.85f, 0.9f, 0.65f, 0.7f, 0.5f, 0.1f, 0.5f, -1f, -1f, 0.5f, 0.5f, 0.9f, 0f)
        val LETRA_A = floatArrayOf(0.1f, 0f, 0.5f, 1f, 0.9f, 0f, -1f, -1f, 0.28f, 0.4f, 0.72f, 0.4f)
        const val REFLEJO_SEGUNDOS = 0.9f
        val TEXTOS_DE_REFLEJO = arrayOf("", "+10", "+20", "+30")
        const val PUNTOS_DEL_RASTRO = 28
        const val PASO_DEL_RASTRO = 0.03f
        const val RADIO_DEL_NUCLEO = 0.042f
        const val SEGUIDOR_ONDA = 0.07f
        const val SEGUIDOR_R = 1f
        const val SEGUIDOR_G = 0.35f
        const val SEGUIDOR_B = 0.72f
        const val MAXIMO_DE_BOTONES = 12
        const val B_CALIBRAR = 13
        const val B_CAL_CANCELAR = 14
        const val B_CAL_APLICAR = 15
        const val B_CAL_REPETIR = 16
        const val B_CAL_REINTENTAR = 17
        const val B_CAL_CERRAR = 18
        const val TEXTO_CALIBRAR = "Calibrar sincronía"
        const val TEXTO_PON_MUSICA = "Pon música para calibrar"
        const val SEGUNDOS_DEL_AVISO_DE_AUDIO = 2.5f
        const val SEGUNDOS_DEL_AVISO_DE_SILENCIO = 9f
        const val SEGUNDOS_SIN_BOTONES_TRAS_MEDIR = 0.7f
        const val TEXTO_CAL_TOCA = "Toca 16 veces al ritmo"
        const val TEXTO_CAL_SIGUE = "Un poco más; sigue el pulso"
        const val TEXTO_CAL_AYUDA = "Sigue el pulso de la canción; vibra con cada toque"
        const val TEXTO_CAL_APLICAR = "Aplicar guarda este retraso"
        const val TEXTO_CAL_FALLO = "No se pudo medir"
        const val TEXTO_CAL_POCOS = "Muy pocos toques con la música"
        const val TEXTO_CAL_DISPERSOS = "Los toques no siguen un ritmo parejo"
        const val TEXTO_CAL_SIN_PULSO = "La canción no tiene un pulso claro"
        const val TEXTO_CAL_AMBIGUA = "No se distingue un pulso de otro; prueba una canción más lenta o cuenta de a dos"
        const val TEXTO_CAL_ALIAS_DE_PULSO = "Cuenta de a dos: toca un pulso sí y otro no"
        const val TEXTO_CAL_SIN_CAMBIO = "No se pudo confirmar; se deja como estaba"
        const val TEXTO_CAL_CANCION_RAPIDA = "Esta canción es muy rápida para medir; prueba una más lenta"
        const val TEXTO_CAL_FUERA = "El retraso medido sale de lo posible; repite al ritmo"
        const val TEXTO_CAL_INCONSISTENTE = "Tus toques no dieron el mismo resultado; repite"
        const val TEXTO_CAL_FUERA_DE_TIEMPO = "Toca al pulso de la canción, no más rápido ni más lento"
        const val TEXTO_CAL_CAMBIO = "Cambió la salida de audio; repite la calibración"
        const val TEXTO_MEMORIA_USANDO = "recuerda esta canción"
        const val TEXTO_MEMORIA_GRABANDO = "aprendiendo"
        const val B_JUGAR = 1
        const val B_PERMISO = 2
        const val B_AJUSTES = 3
        const val B_REINTENTAR = 4
        const val B_BUSCAR = 5
        const val B_DESCARGAR = 6
        const val B_INSTALAR = 7
        const val B_OTRA_VEZ = 8
        const val B_MENU = 9
        const val FILAS_EN_CACHE = 32
        const val B_CANCIONES = 19
        const val B_PUNTAJES = 33
        const val B_MODO_ANTERIOR = 34
        const val B_MODO_SIGUIENTE = 35
        const val FILAS_DE_PUNTAJES_EN_CACHE = 16
        const val B_BORRAR_SI = 25
        const val B_BORRAR_NO = 26
        const val B_RECAPTURAR = 27
        const val B_LISTA_ATRAS = 20
        const val B_CADUCIDAD = 21
        const val B_ORDEN = 22
        const val B_FILTRO = 32
        const val B_CAPTURADOR = 23
        const val B_SILENCIO = 24
        const val B_ZEN = 32
        const val PREFERENCIAS_DEL_JUEGO = "muxgara"
        const val CLAVE_DEL_ZEN = "zen"
        const val TEXTO_MODO_ZEN = "Modo zen (sin puntos ni daño)"
        const val TEXTO_DEL_TITULO = "Muxgara"
        const val TEXTO_CANCIONES = "Canciones"
        const val TEXTO_AJUSTES = "Ajustes"
        const val TEXTO_DE_AJUSTES = "Ajustes"
        const val TEXTO_ACTUALIZACION_DISPONIBLE = "Actualización disponible"
        const val TEXTO_MODO_CAPTURADOR = "Modo capturador"
        const val TEXTO_SILENCIO_JUGANDO = "Notificaciones sin sonido"
        const val TEXTO_VOLVER = "Volver"
        const val TEXTO_SINCRONIA = "Sincronía"
        const val TEXTO_AYUDA_SINCRONIA = "Ajusta si el sonido llega tarde"
        const val TEXTO_CALIBRAR_CORTO = "Calibrar"
        const val TEXTO_AYUDA_MUSICA = "Muestra título y artista"
        const val TEXTO_ACTIVAR = "Activar"
        const val TEXTO_ACTUALIZACION = "Actualización"
        const val TEXTO_BUSCAR = "Buscar"
        const val TEXTO_ENCENDIDO = "Encendido"
        const val TEXTO_APAGADO = "Apagado"
        const val TEXTO_AYUDA_CAPTURADOR = "Aprende canciones sin jugar"
        const val TEXTO_AYUDA_SILENCIO = "Al jugar, solo vibran y se ven"
        const val TEXTO_AVISO_DE_SILENCIO = "Las notificaciones solo vibrarán. Al salir se restaura el sonido."
        const val TEXTO_VER_LA_CANCION = "Ver la canción"
        const val TEXTO_BUSCAR_ACTUALIZACION = "Buscar actualización"
        const val ALFA_DEL_FONDO_EN_EL_MENU = 0.2f
        const val LUZ_DE_LAS_LINEAS = 0.55f
        val GRIS_DE_TEXTO = floatArrayOf(172f / 255f, 171f / 255f, 162f / 255f)
        val AMBAR_DE_LISTA = floatArrayOf(1f, 0.75f, 0.25f)
        val COLORES_DE_LISTA = arrayOf(
            floatArrayOf(240f / 255f, 238f / 255f, 225f / 255f),
            floatArrayOf(62f / 255f, 1f, 160f / 255f),
            floatArrayOf(34f / 255f, 140f / 255f, 94f / 255f),
            floatArrayOf(122f / 255f, 122f / 255f, 115f / 255f),
            floatArrayOf(172f / 255f, 171f / 255f, 162f / 255f),
            floatArrayOf(1f, 0.3f, 0.22f),
        )
        const val TEXTO_DE_ORDEN_RECIENTES = "Recientes"
        const val TEXTO_DE_ORDEN_AZ = "A-Z"
        const val TEXTO_AVISO_DE_BORRADO = "Se pierde su ritmo y su récord."
        const val B_AJUSTES_DEL_MENU = 28
        const val B_ATRAS_DE_AJUSTES = 29
        const val B_ACTUALIZACION = 30
        const val B_MANUAL = 31
        val COLORES_DEL_MANUAL = arrayOf(
            floatArrayOf(0.93f, 0.93f, 0.89f),
            floatArrayOf(172f / 255f, 171f / 255f, 162f / 255f),
            floatArrayOf(62f / 255f, 1f, 160f / 255f),
            floatArrayOf(1f, 0.75f, 0.25f),
            floatArrayOf(1f, 0.3f, 0.22f),
        )
        val GRIS_DE_BORDE = floatArrayOf(122f / 255f, 122f / 255f, 115f / 255f)
        val CONTORNO_FLECHAS = floatArrayOf(62f / 255f, 1f, 160f / 255f)
        val RELLENO_FLECHAS = floatArrayOf(20f / 255f, 74f / 255f, 49f / 255f)
        const val COLOR_TINTA = 0
        const val COLOR_GRIS = 1
        const val COLOR_VERDE = 2
        const val COLOR_PLAY = 3
        val COLORES_DEL_MENU = arrayOf(
            floatArrayOf(0.93f, 0.93f, 0.93f),
            floatArrayOf(172f / 255f, 171f / 255f, 162f / 255f),
            floatArrayOf(VERDE_R, VERDE_G, VERDE_B),
            floatArrayOf(62f / 255f, 1f, 160f / 255f),
        )
        const val ASPECTO_DEL_SIMBOLO = 224f / 384f
        val NO_LLEVA_TEXTO = BooleanArray(DisposicionDelMenu.CANTIDAD).also {
            it[DisposicionDelMenu.SIMBOLO] = true
            it[DisposicionDelMenu.SUBRAYADO] = true
            it[DisposicionDelMenu.JUGAR] = true
            it[DisposicionDelMenu.FLECHAS] = true
            for (b in intArrayOf(DisposicionDelMenu.FILA_MANUAL, DisposicionDelMenu.FILA_SILENCIO, DisposicionDelMenu.FILA_CAPTURADOR, DisposicionDelMenu.FILA_SINCRONIA, DisposicionDelMenu.FILA_MUSICA, DisposicionDelMenu.FILA_ACTUALIZACION, DisposicionDelMenu.FILA_ZEN)) it[b] = true
        }
        const val TEXTO_ATRAS = "Atrás"
        const val TEXTO_TITULO_DE_LA_LISTA = "Canciones"
        const val TEXTO_ESTA_CANCION = "Esta canción"
        const val TEXTO_TOTAL_DE_LA_PARTIDA = "Total de la partida"
        const val TEXTO_PRIVACIDAD_DE_LA_LISTA = "Se guarda nombre y ritmo, nunca audio. Toca una canción para borrarla"
        const val TEXTO_LISTA_VACIA = "Aún no hay canciones capturadas. Pon música mientras juegas y el juego guardará su ritmo."
        const val TEXTO_CARGANDO_LISTA = "Cargando…"
        const val TEXTO_SIN_NOMBRE = "Canción sin nombre aún"
        val TEXTO_CADUCIDAD_INICIAL = CaducidadDeCanciones.TEXTOS_DE_BOTON[0]
        const val INICIO_DEL_TRAZO = 0.6f
        const val PASOS_DE_REPETIR = 20
        const val ARCO_DE_REPETIR = 2.35f
        const val SEPARACION_DE_FLECHAS = 0.25f
        const val REPETIR_GRIS_R = 150f / 255f
        const val REPETIR_GRIS_G = 152f / 255f
        const val REPETIR_GRIS_B = 144f / 255f
        const val FONDO = 0.055f
        const val TINTA_R = 0.93f
        const val TINTA_G = 0.93f
        const val TINTA_B = 0.89f
        const val TEXTO_NIVEL = "¡Nueva tecla!"
        const val TEXTO_TOCA_LAS_TRES = "¡Toca las 3 teclas!"
        const val TEXTO_O_SEPARA_DOS_DEDOS = "o separa dos dedos en la del medio"
        const val TEXTO_SUBIENDO_EL_VOLUMEN = "¡Subiendo el volumen!"
        const val SEGUNDOS_DEL_AVISO_SUBIENDO = 1.6f
        const val GESTO_Y_ARRIBA = 30f
        const val SEPARACION_DEL_GESTO_DP = 10f
        const val TEXTO_SUBIENDO = "Subiendo el volumen"
        const val TEXTO_OFRECER_CUATRO = "Pulsa las tres teclas a la vez para subir el volumen"
        const val TEXTO_PREGUNTA_CUATRO = "Subiendo el volumen: ¿seguir con cuatro teclas? Pulsa las tres a la vez"
        const val TEXTO_MONIGOTE = "Monigote: toca para saltar y otra vez para el doble salto, mantén para subir con la mochila y soltar notas que rompen obstáculos, arrastra a la derecha y mantén para planear, desliza rápido a la derecha para embestir y desliza arriba o abajo para cambiar la gravedad"
        const val SEGUNDOS_DE_GIRO_DE_LA_OLA = 0.07f
        const val TEXTO_GIRO = "¡La gravedad se invierte!"
        const val TEXTO_NAVE = "Nave: mantén el dedo para subir y suéltalo para caer"
        const val TEXTO_OLA = "Ola: mantén el dedo para subir y suéltalo para bajar"
        const val TEXTO_PIANO = "Piano de oído: bombo en Graves, platillos en Agudos, voz en Medios. Si el sonido dura, mantén la tecla"
        const val TEXTO_PIANO_BLOQUEADA = "Piano de oído: bombo en Graves, platillos en Agudos. Medios se desbloquea con buena racha"
        const val TEXTO_PIANO_NUEVA = "Medios desbloqueada: voces y guitarras. Tócala cuando las oigas"
        const val CARACTERES_EXTRA = "áéíóúüñÁÉÍÓÚÜÑ¿¡…·–—«»"
        const val TITULO_SP = 46f
        const val CUERPO_SP = 24f
        const val PEQUENO_SP = 16f
        const val PUNTOS_DEL_CIRCULO = 14
        const val PUNTOS_DE_LA_ONDA_DEL_PAR = 12
        const val SEPARACION_DE_REJILLA = 0.1f
        const val TAMANO_DEL_JUGADOR = 0.06f
        const val GANANCIA_DEL_DEDO = 1.4f
        const val PISO = CascadaDelPiano.PISO
        const val CIMA = CascadaDelPiano.CIMA
        const val NITIDEZ_DEL_BRILLO = 0.45f
        const val NITIDEZ_DEL_DESTELLO = 0.6f
        const val CARRILES_DEL_PIANO_FIJOS = 3
        const val SEGUNDOS_DE_APAGADO_DE_TECLA = 0.09f
        const val SEGUNDOS_DEL_GOLPE_DE_TECLA = 0.16f
        const val GOLPE_DE_TECLA = 0.16f
        const val LUZ_AGRANDA_TECLA = 0.06f
        const val PUNTA_DE_LA_COLA = 1f
        const val PUNTOS_DEL_SEMICIRCULO = 48
        const val SEGUNDOS_DE_SUAVIZADO_DEL_SONIDO = 0.35f
        const val RITMO_DE_CAIDA_DEL_SEMICIRCULO = 6f
        const val SEGUNDOS_DEL_TINTE_DEL_SEMICIRCULO = 0.8f
        const val SACUDIDA_EN_REPOSO_PX = 2f
        const val SACUDIDA_AL_GOLPE_PX = 9f
        const val SACUDIDA_DE_LA_MUSICA_PX = 8f
        const val SEMICIRCULO_R = 120f / 255f
        const val SEMICIRCULO_G = 240f / 255f
        const val SEMICIRCULO_B = 205f / 255f
        const val SEMICIRCULO_GRIS = 0.62f
        const val LARGO_MAXIMO_DE_LA_COLA = 0.12f
        val CURVATURA_DEL_TRAZO = floatArrayOf(1f, 0.3f, 1f, 0.3f)
        val ONDA_EN_S_DEL_TRAZO = floatArrayOf(0.03f, 0f, 0f, 0f)
        val ONDULACION_DE_TECLA = floatArrayOf(0.8f, 0.3f, 0.8f, 0.3f)
        const val RADIO_DE_NOTA = 0.085f
        const val ANILLO_SEGUNDOS = 0.35f
        const val CARRETERA = RutaDeToques.ANCHO_DE_PISTA
        const val PASOS_DEL_TRAZO = 28
        const val CANTIDAD_DE_BARRAS = 15
        const val RADIO_BASE_DEL_ESPECTRO = 0.35f
        const val SEPARACION_DEL_TRAZO = 0.03f
        const val ALTO_DEL_SONIDO = 0.05f
        const val ALTO_DEL_JUGADOR = 0.11f
        const val PISO_DEL_SONIDO = 0.35f
        const val AMBAR_R = 1f
        const val AMBAR_G = 0.85f
        const val AMBAR_B = 0.35f
        const val R_JUGADOR_X_FP = Partida.R_JUGADOR * CARRETERA
        const val VIOLETA_R = 0.62f
        const val VIOLETA_G = 0.5f
        const val VIOLETA_B = 1f
        const val VERDE_R = 0.239f
        const val VERDE_G = 1f
        const val VERDE_B = 0.635f
        const val CIAN_R = 0.239f
        const val CIAN_G = 0.851f
        const val CIAN_B = 1f
        const val NARANJA_R = 1f
        const val NARANJA_G = 0.55f
        const val NARANJA_B = 0.08f
        const val ROJO_R = 1f
        const val ROJO_G = 0.3f
        const val ROJO_B = 0.22f
    }
}

private class TextoEnCache {
    private val diseno = GlyphLayout()
    private val color = Color()
    private var fuente: BitmapFont? = null
    private var texto: String? = null
    private var objetivo = -1f
    private var alineacion = -1
    private var envuelto = false
    private var bitsDeColor = 0

    fun dibujar(
        lote: SpriteBatch, f: BitmapFont, t: String, r: Float, g: Float, b: Float, a: Float,
        x: Float, y: Float, anchoObjetivo: Float, alinear: Int, envolver: Boolean, truncar: String? = null,
    ) {
        val bits = Color.rgba8888(r, g, b, a)
        if (f !== fuente || t != texto || anchoObjetivo != objetivo || alinear != alineacion || envolver != envuelto || bits != bitsDeColor) {
            color.set(r, g, b, a)
            diseno.setText(f, t, 0, t.length, color, anchoObjetivo, alinear, envolver, truncar)
            fuente = f
            texto = t
            objetivo = anchoObjetivo
            alineacion = alinear
            envuelto = envolver
            bitsDeColor = bits
        }
        f.draw(lote, diseno, x, y)
    }
}
