package com.dremarc.juegoderitmo

class Version private constructor(private val partes: List<Int>) : Comparable<Version> {

    override fun compareTo(other: Version): Int {
        val largo = maxOf(partes.size, other.partes.size)
        for (i in 0 until largo) {
            val a = partes.getOrElse(i) { 0 }
            val b = other.partes.getOrElse(i) { 0 }
            if (a != b) return a.compareTo(b)
        }
        return 0
    }

    override fun equals(other: Any?) = other is Version && compareTo(other) == 0

    override fun hashCode() = partes.hashCode()

    override fun toString() = partes.joinToString(".").ifEmpty { "0" }

    companion object {
        private val FORMA = Regex("^\\s*[vV]?(\\d+(?:\\.\\d+)*)")

        fun leer(texto: String?): Version? {
            val numeros = FORMA.find(texto ?: return null)?.groupValues?.get(1) ?: return null
            val partes = numeros.split('.').map { it.toIntOrNull() ?: return null }.toMutableList()
            while (partes.isNotEmpty() && partes.last() == 0) partes.removeAt(partes.size - 1)
            return Version(partes)
        }
    }
}
