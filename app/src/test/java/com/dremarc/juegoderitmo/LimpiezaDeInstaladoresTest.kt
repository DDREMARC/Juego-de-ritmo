package com.dremarc.juegoderitmo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LimpiezaDeInstaladoresTest {
    private val ahora = 10L * LimpiezaDeInstaladores.UN_DIA_MS
    private val desde = ahora - 1000
    private fun v(t: String) = Version.leer(t)!!
    private fun f(nombre: String, modificado: Long = ahora) = ArchivoDescargado(nombre, modificado)
    private fun borrar(instalada: String, vararg archivos: ArchivoDescargado) =
        LimpiezaDeInstaladores.aBorrar(archivos.toList(), v(instalada), desde, ahora).map { it.nombre }

    @Test fun `lee la version del nombre`() {
        assertEquals(v("0.10.6"), LimpiezaDeInstaladores.versionDelNombre("juego-de-ritmo-0.10.6.apk"))
        assertEquals(v("0.6"), LimpiezaDeInstaladores.versionDelNombre("juego-de-ritmo-0.6.APK"))
        assertNull(LimpiezaDeInstaladores.versionDelNombre("app-debug.apk"))
    }

    @Test fun `archivo mas nuevo pendiente se queda`() {
        assertTrue(borrar("0.10.5", f("juego-de-ritmo-0.10.6.apk")).isEmpty())
    }

    @Test fun `misma version se borra`() {
        assertEquals(listOf("juego-de-ritmo-0.10.6.apk"), borrar("0.10.6", f("juego-de-ritmo-0.10.6.apk")))
    }

    @Test fun `version mas vieja se borra`() {
        assertEquals(listOf("juego-de-ritmo-0.10.1.apk"), borrar("0.10.6", f("juego-de-ritmo-0.10.1.apk")))
    }

    @Test fun `sin version y bajado antes de la instalacion se borra`() {
        assertEquals(listOf("app-debug.apk"), borrar("0.10.6", f("app-debug.apk", desde - 1)))
    }

    @Test fun `sin version y bajado despues de la instalacion se queda`() {
        assertTrue(borrar("0.10.6", f("app-debug.apk", desde + 1)).isEmpty())
    }

    @Test fun `parcial viejo se borra y parcial reciente se queda`() {
        val viejo = f("a.apk.part", ahora - LimpiezaDeInstaladores.UN_DIA_MS - 1)
        val reciente = f("b.tmp", ahora - 1000)
        assertEquals(listOf("a.apk.part"), borrar("0.10.6", viejo, reciente))
    }

    @Test fun `parcial viejo se borra aunque la version sea pendiente`() {
        val viejo = f("juego-de-ritmo-0.11.0.apk.part", 0)
        assertEquals(listOf("juego-de-ritmo-0.11.0.apk.part"), borrar("0.10.6", viejo))
    }

    @Test fun `carpeta vacia o inexistente no borra nada`() {
        assertTrue(borrar("0.10.6").isEmpty())
    }
}
