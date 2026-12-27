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
) {
    val cantidad: Int get() = titulos.size

    fun sinNombre(i: Int): Boolean = titulos[i].isEmpty()

    fun contarMasViejasQue(dias: Int, ahoraMs: Long): Int {
        if (dias <= 0) return 0
        val limite = ahoraMs - dias * MemoriaDeCanciones.DIA_MS
        var c = 0
        for (f in fechasMs) if (f < limite) c++
        return c
    }

    companion object {
        val VACIA = InstantaneaDeCanciones(emptyArray(), emptyArray(), LongArray(0), emptyArray())

        fun crear(titulos: Array<String>, artistas: Array<String>, fechasMs: LongArray, ahoraMs: Long): InstantaneaDeCanciones {
            val textos = Array(fechasMs.size) { textoDeFecha(ahoraMs, fechasMs[it]) }
            return InstantaneaDeCanciones(titulos, artistas, fechasMs, textos)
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

class VistaDeCanciones(
    private val proveedor: () -> MemoriaDeCanciones?,
    private val ejecutar: (Runnable) -> Unit = MemoriaDeLaCancion.EJECUTOR_POR_DEFECTO,
) {
    @Volatile var instantanea: InstantaneaDeCanciones? = null
        private set
    @Volatile var cargando = false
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

    fun cerrar() {
        generacion++
        instantanea = null
        cargando = false
    }
}
