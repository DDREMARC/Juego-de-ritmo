package com.dremarc.juegoderitmo

object CaducidadDeCanciones {
    val DIAS = intArrayOf(0, 30, 90, 180, 365)
    val ETIQUETAS = arrayOf("Nunca", "1 mes", "3 meses", "6 meses", "1 año")
    val TEXTOS_DE_BOTON = Array(ETIQUETAS.size) { "Borrar tras: " + ETIQUETAS[it] }
    const val CLAVE = "caducidad_de_canciones"

    fun valido(indice: Int): Int = if (indice in DIAS.indices) indice else 0

    fun siguiente(indice: Int): Int = (valido(indice) + 1) % DIAS.size

    fun dias(indice: Int): Int = DIAS[valido(indice)]
}

class InstantaneaDeCanciones private constructor(
    val titulos: Array<String>,
    val artistas: Array<String>,
    val fechasMs: LongArray,
    val textosDeFecha: Array<String>,
    val porcentajes: IntArray,
    val escuchas: IntArray,
    val textosDeEstado: Array<String>,
    val ordenAz: IntArray,
    val hashes: LongArray,
    val duraciones: IntArray,
    val grupos: IntArray,
    private val repartoViejo: BooleanArray = BooleanArray(0),
    private val pulsos: FloatArray = FloatArray(0),
) {
    val cantidad: Int get() = titulos.size

    fun contarDelGrupo(filtro: FiltroDeRitmo): Int {
        var c = 0
        for (g in grupos) if (filtro.acepta(g)) c++
        return c
    }

    fun pulsosPorMinuto(i: Int): Float = if (i in pulsos.indices) pulsos[i] else 0f

    fun conRepartoViejo(i: Int): Boolean = i in repartoViejo.indices && repartoViejo[i]

    fun sinNombre(i: Int): Boolean = titulos[i].isEmpty()

    fun indiceDeFila(fila: Int, porNombre: Boolean): Int = if (porNombre) ordenAz[fila] else fila

    fun contarMasViejasQue(dias: Int, ahoraMs: Long): Int {
        if (dias <= 0) return 0
        val limite = ahoraMs - dias * MemoriaDeCanciones.DIA_MS
        var c = 0
        for (f in fechasMs) if (f < limite) c++
        return c
    }

    companion object {
        val VACIA = InstantaneaDeCanciones(emptyArray(), emptyArray(), LongArray(0), emptyArray(), IntArray(0), IntArray(0), emptyArray(), IntArray(0), LongArray(0), IntArray(0), IntArray(0))

        fun crear(
            titulos: Array<String>,
            artistas: Array<String>,
            fechasMs: LongArray,
            ahoraMs: Long,
            porcentajes: IntArray? = null,
            escuchas: IntArray? = null,
            hashes: LongArray? = null,
            duraciones: IntArray? = null,
            periodos: FloatArray? = null,
            notas: IntArray? = null,
            viejas: BooleanArray? = null,
        ): InstantaneaDeCanciones {
            val n = fechasMs.size
            val textos = Array(n) { textoDeFecha(ahoraMs, fechasMs[it]) }
            val p = porcentajes ?: IntArray(n) { -1 }
            val e = escuchas ?: IntArray(n) { 1 }
            val estados = Array(n) { textoDeEstado(p[it], e[it]) }
            val az = ordenarPorNombre(titulos, artistas)
            val d = duraciones ?: IntArray(n)
            val grupos = IntArray(n) { GrupoDeRitmo.clasificar(periodos?.get(it) ?: 0f, notas?.get(it) ?: 0, d[it], p[it]) }
            val pulsos = FloatArray(n) { GrupoDeRitmo.pulsosPorMinuto(periodos?.get(it) ?: 0f) }
            return InstantaneaDeCanciones(titulos, artistas, fechasMs, textos, p, e, estados, az, hashes ?: LongArray(n), d, grupos, viejas ?: BooleanArray(n), pulsos)
        }

        fun textoDeEstado(porcentaje: Int, escuchas: Int): String {
            val p = if (porcentaje < 0) "—" else "$porcentaje %"
            return when {
                escuchas <= 0 -> p
                escuchas == 1 -> "$p · 1 vez"
                else -> "$p · $escuchas veces"
            }
        }

        fun ordenarPorNombre(titulos: Array<String>, artistas: Array<String>): IntArray {
            val n = titulos.size
            val orden = (0 until n).sortedWith { a, b ->
                val ta = titulos[a]
                val tb = titulos[b]
                when {
                    ta.isEmpty() != tb.isEmpty() -> if (ta.isEmpty()) 1 else -1
                    else -> {
                        val c = String.CASE_INSENSITIVE_ORDER.compare(ta, tb)
                        if (c != 0) c else String.CASE_INSENSITIVE_ORDER.compare(artistas[a], artistas[b])
                    }
                }
            }
            return IntArray(n) { orden[it] }
        }

        fun textoDeFecha(ahoraMs: Long, fechaMs: Long): String {
            val dias = ((ahoraMs - fechaMs).coerceAtLeast(0L) / MemoriaDeCanciones.DIA_MS).toInt()
            return when {
                dias <= 0 -> "hoy"
                dias == 1 -> "ayer"
                dias < 30 -> "hace $dias días"
                dias < 60 -> "hace 1 mes"
                dias < 365 -> "hace ${dias / 30} meses"
                dias < 730 -> "hace 1 año"
                else -> "hace ${dias / 365} años"
            }
        }
    }
}

class OrdenDeLaLista {
    var porNombre = false
        private set

    val textoDelBoton: String
        get() = if (porNombre) TEXTO_AZ else TEXTO_RECIENTES

    fun alternar() {
        porNombre = !porNombre
    }

    companion object {
        const val TEXTO_RECIENTES = "Orden: Recientes"
        const val TEXTO_AZ = "Orden: A-Z"
    }
}

class SelectorDeCaducidad(indiceInicial: Int, private val aplicar: (Int) -> Unit) {
    var indice = CaducidadDeCanciones.valido(indiceInicial)
        private set
    var pendiente = -1
        private set
    var aviso = ""
        private set

    val textoDelBoton: String
        get() = CaducidadDeCanciones.TEXTOS_DE_BOTON[if (pendiente >= 0) pendiente else indice]

    fun tocar(instantanea: InstantaneaDeCanciones?, ahoraMs: Long) {
        if (instantanea == null) return
        val confirmando = pendiente >= 0
        val destino = if (confirmando) pendiente else CaducidadDeCanciones.siguiente(indice)
        if (!confirmando) {
            val n = instantanea.contarMasViejasQue(CaducidadDeCanciones.dias(destino), ahoraMs)
            if (n > 0) {
                pendiente = destino
                aviso = (if (n == 1) "Se borrará 1 canción" else "Se borrarán $n canciones") + ". Toca otra vez para confirmar"
                return
            }
        }
        indice = destino
        pendiente = -1
        aviso = ""
        aplicar(destino)
    }

    fun cerrar() {
        pendiente = -1
        aviso = ""
    }
}

class ConfirmacionDeBorrado {
    var abierta = false
        private set
    var hash = 0L
        private set
    var duracion = 0
        private set
    var titulo = ""
        private set
    var artista = ""
        private set

    fun preguntar(hashFila: Long, duracionFila: Int, tituloFila: String, artistaFila: String) {
        hash = hashFila
        duracion = duracionFila
        titulo = tituloFila
        artista = artistaFila
        recapturando = false
        borrando = false
        abierta = true
    }

    var recapturando = false
        private set

    var borrando = false
        private set

    val confirmando: Boolean get() = recapturando || borrando

    fun pedirBorrado() {
        if (abierta) borrando = true
    }

    fun volver() {
        recapturando = false
        borrando = false
    }

    fun confirmar(): Boolean {
        if (!abierta) return false
        abierta = false
        recapturando = false
        borrando = false
        return true
    }

    fun pedirRecaptura() {
        if (abierta) recapturando = true
    }

    fun cancelar() {
        abierta = false
        recapturando = false
        borrando = false
    }

    companion object {
        const val TEXTO_RECAPTURAR = "Recapturar"
        const val TEXTO_PREGUNTA_RECAPTURA = "¿Recapturar esta canción?"
        const val TEXTO_AVISO_RECAPTURA = "Se borra lo aprendido y se vuelve a capturar desde cero."
        const val TEXTO_PREGUNTA = "¿Borrar esta canción?"
        const val TEXTO_AVISO = "Se pierde su ritmo guardado."
        const val TEXTO_BORRAR = "Borrar"
        const val TEXTO_CANCELAR = "Cancelar"
    }
}

class VistaDeCanciones(
    private val proveedor: () -> MemoriaDeCanciones?,
    private val ejecutar: (Runnable) -> Unit = MemoriaDeLaCancion.EJECUTOR_POR_DEFECTO,
) {
    @Volatile var instantanea: InstantaneaDeCanciones? = null
        private set
    @Volatile var cargando = false
        private set
    @Volatile var aviso = ""
        private set
    @Volatile private var generacion = 0

    fun abrir() {
        val gen = ++generacion
        cargando = true
        ejecutar(
            Runnable {
                val resultado = try {
                    val m = proveedor()
                    if (m == null) {
                        InstantaneaDeCanciones.VACIA
                    } else {
                        val s = m.instantanea()
                        m.save()
                        s
                    }
                } catch (e: RuntimeException) {
                    InstantaneaDeCanciones.VACIA
                }
                if (gen == generacion) {
                    instantanea = resultado
                    cargando = false
                }
            },
        )
    }

    fun borrar(hash: Long, duracionMs: Int) {
        val gen = ++generacion
        cargando = true
        aviso = ""
        ejecutar(
            Runnable {
                val resultado = try {
                    val m = proveedor()
                    if (m == null) {
                        InstantaneaDeCanciones.VACIA
                    } else {
                        m.borrar(hash, duracionMs)
                        val s = m.instantanea()
                        if (!m.save() && gen == generacion) aviso = AVISO_DE_BORRADO
                        s
                    }
                } catch (e: RuntimeException) {
                    null
                }
                if (gen == generacion) {
                    if (resultado != null) instantanea = resultado
                    cargando = false
                }
            },
        )
    }

    fun reiniciar(hash: Long, duracionMs: Int) {
        val gen = ++generacion
        cargando = true
        aviso = ""
        ejecutar(
            Runnable {
                val resultado = try {
                    val m = proveedor()
                    if (m == null) {
                        InstantaneaDeCanciones.VACIA
                    } else {
                        m.reiniciarCancion(hash, duracionMs)
                        val s = m.instantanea()
                        if (!m.save() && gen == generacion) aviso = AVISO_DE_RECAPTURA
                        s
                    }
                } catch (e: RuntimeException) {
                    null
                }
                if (gen == generacion) {
                    if (resultado != null) instantanea = resultado
                    cargando = false
                }
            },
        )
    }

    fun cerrar() {
        generacion++
        instantanea = null
        cargando = false
        aviso = ""
    }

    companion object {
        const val AVISO_DE_BORRADO = "No se pudo borrar, reintenta"
        const val AVISO_DE_RECAPTURA = "No se pudo reiniciar, reintenta"
    }
}
