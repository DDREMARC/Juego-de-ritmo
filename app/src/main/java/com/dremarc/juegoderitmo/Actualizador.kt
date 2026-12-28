package com.dremarc.juegoderitmo

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

sealed interface EstadoDeActualizacion {
    data object Nada : EstadoDeActualizacion
    data object Buscando : EstadoDeActualizacion
    data object AlDia : EstadoDeActualizacion
    data class Disponible(val lanzamiento: Lanzamiento) : EstadoDeActualizacion
    data class Descargando(val porcentaje: Int) : EstadoDeActualizacion
    data class ListoParaInstalar(val archivo: File) : EstadoDeActualizacion
    data class Fallo(val mensaje: String) : EstadoDeActualizacion
}

class ErrorDeActualizacion(val mensajeParaElUsuario: String) : Exception(mensajeParaElUsuario)

class Actualizador(private val contexto: Context) {

    fun versionActual(): Version =
        Version.leer(contexto.packageManager.getPackageInfo(contexto.packageName, 0).versionName) ?: Version.leer("0")!!

    fun limpiarInstaladores() {
        val carpeta = File(contexto.cacheDir, CARPETA)
        val archivos = carpeta.listFiles() ?: return
        val instalada = versionActual()
        val desde = contexto.packageManager.getPackageInfo(contexto.packageName, 0).lastUpdateTime
        val lista = archivos.filter { it.isFile }.map { ArchivoDescargado(it.name, it.lastModified()) }
        val sobran = LimpiezaDeInstaladores.aBorrar(lista, instalada, desde, System.currentTimeMillis())
        for (s in sobran) File(carpeta, s.nombre).delete()
    }

    suspend fun buscar(): Lanzamiento? = withContext(Dispatchers.IO) {
        val texto = leerTexto(URL_DE_LANZAMIENTOS)
        if (!texto.trimStart().startsWith("[")) {
            throw ErrorDeActualizacion("GitHub contestó algo que no entiendo. Prueba en un rato.")
        }
        LectorDeLanzamientos.masNuevo(texto, versionActual())
    }

    suspend fun descargar(lanzamiento: Lanzamiento, progreso: (Int) -> Unit): File = withContext(Dispatchers.IO) {
        val esperado = lanzamiento.sha256
            ?: throw ErrorDeActualizacion("No pude comprobar que el archivo sea el original, así que no lo instalo.")
        val carpeta = File(contexto.cacheDir, CARPETA).apply { mkdirs() }
        carpeta.listFiles()?.forEach { it.delete() }
        val archivo = File(carpeta, lanzamiento.nombreApk.replace(Regex("[^A-Za-z0-9._-]"), "_"))
        val huella = MessageDigest.getInstance("SHA-256")
        var verificado = false
        try {
            val conexion = abrir(lanzamiento.urlApk, null)
            val total = conexion.contentLengthLong.takeIf { it > 0 } ?: lanzamiento.bytes
            conexion.inputStream.use { entrada ->
                archivo.outputStream().use { salida ->
                    val bloque = ByteArray(32 * 1024)
                    var leidos = 0L
                    var ultimo = -1
                    while (true) {
                        ensureActive()
                        val n = entrada.read(bloque)
                        if (n < 0) break
                        salida.write(bloque, 0, n)
                        huella.update(bloque, 0, n)
                        leidos += n
                        val porcentaje = if (total > 0) (leidos * 100 / total).toInt().coerceIn(0, 100) else 0
                        if (porcentaje != ultimo) {
                            ultimo = porcentaje
                            withContext(Dispatchers.Main) { progreso(porcentaje) }
                        }
                    }
                }
            }
            val obtenida = huella.digest().joinToString("") { "%02x".format(it) }
            if (obtenida != esperado) {
                throw ErrorDeActualizacion("El archivo bajado no coincide con el original. Lo borré; inténtalo otra vez.")
            }
            verificado = true
        } catch (e: IOException) {
            throw ErrorDeActualizacion("No pude bajar el archivo. Revisa tu internet y el espacio del teléfono.")
        } finally {
            if (!verificado) archivo.delete()
        }
        archivo
    }

    fun puedeInstalar(): Boolean = contexto.packageManager.canRequestPackageInstalls()

    fun abrirPermisoDeInstalar() {
        contexto.startActivity(
            Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${contexto.packageName}"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }

    fun abrirInstalador(archivo: File) {
        val uri = FileProvider.getUriForFile(contexto, "${contexto.packageName}.archivos", archivo)
        contexto.startActivity(
            Intent(Intent.ACTION_VIEW)
                .setDataAndType(uri, "application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }

    private fun leerTexto(direccion: String): String {
        try {
            return abrir(direccion, "application/vnd.github+json").inputStream.bufferedReader().use { it.readText() }
        } catch (e: IOException) {
            throw ErrorDeActualizacion(SIN_RED)
        }
    }

    private fun abrir(direccion: String, acepta: String?): HttpURLConnection {
        val conexion = URL(direccion).openConnection() as HttpURLConnection
        conexion.connectTimeout = 10_000
        conexion.readTimeout = 20_000
        if (acepta != null) conexion.setRequestProperty("Accept", acepta)
        conexion.setRequestProperty("User-Agent", "JuegoDeRitmo")
        val codigo = conexion.responseCode
        if (codigo == 403 || codigo == 429) {
            throw ErrorDeActualizacion("GitHub no me dejó mirar ahora. Prueba en un rato.")
        }
        if (codigo !in 200..299) throw ErrorDeActualizacion("No pude consultar las versiones (error $codigo).")
        return conexion
    }

    private companion object {
        const val URL_DE_LANZAMIENTOS = "https://api.github.com/repos/DDREMARC/Juego-de-ritmo/releases?per_page=10"
        const val CARPETA = "actualizacion"
        const val SIN_RED = "No pude conectarme. Revisa tu internet e inténtalo otra vez."
    }
}
