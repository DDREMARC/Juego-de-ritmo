package com.dremarc.juegoderitmo

class ArchivoDescargado(val nombre: String, val modificadoMs: Long)

object LimpiezaDeInstaladores {

    const val UN_DIA_MS = 24L * 60 * 60 * 1000

    private val VERSION_EN_EL_NOMBRE = Regex("(\\d+(?:\\.\\d+)*)\\.apk$", RegexOption.IGNORE_CASE)
    private val PARCIAL = Regex("\\.(part|tmp)$", RegexOption.IGNORE_CASE)

    fun versionDelNombre(nombre: String): Version? =
        Version.leer(VERSION_EN_EL_NOMBRE.find(nombre)?.groupValues?.get(1))

    fun aBorrar(
        archivos: List<ArchivoDescargado>,
        instalada: Version,
        instaladaDesdeMs: Long,
        ahoraMs: Long,
    ): List<ArchivoDescargado> = archivos.filter { sobra(it, instalada, instaladaDesdeMs, ahoraMs) }

    private fun sobra(archivo: ArchivoDescargado, instalada: Version, instaladaDesdeMs: Long, ahoraMs: Long): Boolean {
        if (PARCIAL.containsMatchIn(archivo.nombre)) return ahoraMs - archivo.modificadoMs > UN_DIA_MS
        val delArchivo = versionDelNombre(archivo.nombre)
        if (delArchivo != null) return instalada >= delArchivo
        return archivo.modificadoMs < instaladaDesdeMs
    }
}
