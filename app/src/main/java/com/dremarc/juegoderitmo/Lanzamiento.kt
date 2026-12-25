package com.dremarc.juegoderitmo

import org.json.JSONArray
import org.json.JSONException

class Lanzamiento(
    val version: Version,
    val etiqueta: String,
    val nombreApk: String,
    val urlApk: String,
    val bytes: Long,
    val sha256: String?,
)

object LectorDeLanzamientos {

    fun leer(json: String): List<Lanzamiento> {
        val lista = ArrayList<Lanzamiento>()
        val arreglo = try {
            JSONArray(json)
        } catch (e: JSONException) {
            return lista
        }
        for (i in 0 until arreglo.length()) {
            val lanzamiento = arreglo.optJSONObject(i) ?: continue
            if (lanzamiento.optBoolean("draft")) continue
            val etiqueta = lanzamiento.optString("tag_name")
            val version = Version.leer(etiqueta) ?: continue
            val archivos = lanzamiento.optJSONArray("assets") ?: continue
            for (j in 0 until archivos.length()) {
                val archivo = archivos.optJSONObject(j) ?: continue
                val nombre = archivo.optString("name")
                val url = archivo.optString("browser_download_url")
                if (!nombre.endsWith(".apk", ignoreCase = true) || !url.startsWith("https://")) continue
                val huella = if (archivo.isNull("digest")) "" else archivo.optString("digest")
                lista.add(
                    Lanzamiento(
                        version = version,
                        etiqueta = etiqueta,
                        nombreApk = nombre,
                        urlApk = url,
                        bytes = archivo.optLong("size"),
                        sha256 = huella.removePrefix("sha256:").takeIf { huella.startsWith("sha256:") }?.lowercase(),
                    ),
                )
                break
            }
        }
        return lista
    }

    fun masNuevo(json: String, actual: Version): Lanzamiento? =
        leer(json).filter { it.version > actual }.maxByOrNull { it.version }
}
