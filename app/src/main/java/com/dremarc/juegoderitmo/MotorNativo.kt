package com.dremarc.juegoderitmo

import java.nio.ByteBuffer
import java.nio.ByteOrder

object MotorNativo {
    const val VERSION_ABI = 2
    const val CODEC_EN_RUST = true
    const val FUSION_EN_RUST = false
    const val RITMO_EN_RUST = false
    const val ERROR_NATIVO = -100
    private const val CABECERA = 64
    private const val CABECERA_INDICE = 88

    class ErrorNativo(mensaje: String) : RuntimeException(mensaje)

    @Volatile
    var cargada = false
        private set

    @Volatile
    var forzarKotlin = System.getProperty("juego.forzarKotlin") == "1"

    init {
        try {
            System.loadLibrary("memoria_rs")
            cargada = nVersion() == VERSION_ABI
        } catch (e: Throwable) {
            cargada = false
        }
    }

    fun cargarDesde(ruta: String): Boolean {
        return try {
            System.load(ruta)
            cargada = nVersion() == VERSION_ABI
            cargada
        } catch (e: Throwable) {
            cargada = false
            false
        }
    }

    val activo: Boolean get() = cargada && !forzarKotlin
    val codecActivo: Boolean get() = CODEC_EN_RUST && activo
    val fusionActiva: Boolean get() = FUSION_EN_RUST && activo
    val ritmoActivo: Boolean get() = RITMO_EN_RUST && activo

    fun descartar() {
        cargada = false
    }

    @JvmStatic external fun nVersion(): Int
    @JvmStatic external fun nDecodificar(datos: ByteArray): ByteArray?
    @JvmStatic external fun nCodificar(empacado: ByteArray): ByteArray?

    @JvmStatic
    external fun nFusionar(
        gT: IntArray, gK: ByteArray, gV: ByteArray, gN: Int,
        nT: IntArray, nK: ByteArray, nN: Int,
        mascaraG: ByteArray, mascaraN: ByteArray,
        duracionMs: Int, confianza: Float, maxNotas: Int,
        outT: IntArray, outK: ByteArray, outV: ByteArray, outMascara: ByteArray,
    ): Int

    @JvmStatic
    external fun nRefinarRitmo(
        periodoG: Double, faseG: Double, confianzaG: Int, escuchas: Int,
        periodoN: Double, faseN: Double, confianzaN: Int, desfaseMs: Int, salida: DoubleArray,
    ): Int

    @JvmStatic external fun nIndiceLimpiar()
    @JvmStatic external fun nIndiceAgregar(hash: Long, duracionMs: Int): Int
    @JvmStatic external fun nIndiceBuscar(hash: Long, duracionMs: Long, toleranciaMs: Long): Int

    fun decodificar(datos: ByteArray): CancionesPlano? {
        val r = nDecodificar(datos) ?: throw ErrorNativo("sin respuesta")
        if (r.isEmpty()) throw ErrorNativo("vacio")
        when (r[0].toInt()) {
            0 -> Unit
            1 -> return null
            else -> throw ErrorNativo("error interno")
        }
        val b = ByteBuffer.wrap(r).order(ByteOrder.LITTLE_ENDIAN)
        val n = b.getInt(2)
        if (n < 0 || r.size != 6 + n * CABECERA_INDICE) throw ErrorNativo("indice mal formado")
        val c = CancionesPlano(n)
        c.migrada = r[1].toInt() != 0
        for (i in 0 until n) {
            val p = 6 + i * CABECERA_INDICE
            c.hashes[i] = b.getLong(p)
            c.duraciones[i] = b.getInt(p + 8)
            c.ultimos[i] = b.getLong(p + 12)
            c.cantidades[i] = b.getInt(p + 20)
            c.escuchas[i] = b.getInt(p + 24)
            c.periodos[i] = java.lang.Float.intBitsToFloat(b.getInt(p + 28))
            c.fases[i] = java.lang.Float.intBitsToFloat(b.getInt(p + 32))
            c.confianzas[i] = b.getInt(p + 36)
            c.titulos[i] = tramo(datos, b, p + 40)
            c.artistas[i] = tramo(datos, b, p + 48)
            c.mascaras[i] = tramo(datos, b, p + 56)
            c.notas[i] = tramo(datos, b, p + 64)
            c.votos[i] = tramo(datos, b, p + 72)
            c.duracionesDeNotas[i] = tramo(datos, b, p + 80)
        }
        return c
    }

    private fun tramo(datos: ByteArray, b: ByteBuffer, p: Int): ByteArray {
        val largo = b.getInt(p + 4)
        if (largo == 0) return CodecDeCanciones.VACIO
        val desde = b.getInt(p)
        return datos.copyOfRange(desde, desde + largo)
    }

    fun codificar(c: CancionesPlano): ByteArray {
        var total = 4 + c.n * CABECERA
        for (i in 0 until c.n) {
            total += c.titulos[i].size + c.artistas[i].size + c.mascaras[i].size + c.notas[i].size + c.votos[i].size + c.duracionesDeNotas[i].size
        }
        val buf = ByteArray(total)
        val b = ByteBuffer.wrap(buf).order(ByteOrder.LITTLE_ENDIAN)
        b.putInt(0, c.n)
        var datosPos = 4 + c.n * CABECERA
        for (i in 0 until c.n) {
            val p = 4 + i * CABECERA
            b.putLong(p, c.hashes[i])
            b.putInt(p + 8, c.duraciones[i])
            b.putLong(p + 12, c.ultimos[i])
            b.putInt(p + 20, c.cantidades[i])
            b.putInt(p + 24, c.escuchas[i])
            b.putInt(p + 28, java.lang.Float.floatToRawIntBits(c.periodos[i]))
            b.putInt(p + 32, java.lang.Float.floatToRawIntBits(c.fases[i]))
            b.putInt(p + 36, c.confianzas[i])
            val tramos = arrayOf(c.titulos[i], c.artistas[i], c.mascaras[i], c.notas[i], c.votos[i], c.duracionesDeNotas[i])
            for (campo in 0 until 6) {
                val t = tramos[campo]
                b.putInt(p + 40 + campo * 4, t.size)
                System.arraycopy(t, 0, buf, datosPos, t.size)
                datosPos += t.size
            }
        }
        return nCodificar(buf) ?: throw ErrorNativo("sin respuesta")
    }
}
