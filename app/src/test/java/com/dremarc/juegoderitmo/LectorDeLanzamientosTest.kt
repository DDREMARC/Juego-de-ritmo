package com.dremarc.juegoderitmo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private fun apk(nombre: String, digest: String? = "sha256:ABC123") = """
    {"name":"$nombre","size":9000000,"browser_download_url":"https://github.com/x/y/releases/download/t/$nombre",
     "digest":${if (digest == null) "null" else "\"$digest\""}}
""".trimIndent()

private fun lanzamiento(etiqueta: String, vararg archivos: String, borrador: Boolean = false, previa: Boolean = true) = """
    {"tag_name":"$etiqueta","draft":$borrador,"prerelease":$previa,"assets":[${archivos.joinToString(",")}]}
""".trimIndent()

private fun lista(vararg items: String) = "[" + items.joinToString(",") + "]"

class LectorDeLanzamientosTest {
    private val actual = Version.leer("0.2.0")!!

    @Test fun `ve las versiones de prueba y elige la mas nueva`() {
        val json = lista(
            lanzamiento("v0.3.0", apk("juego-de-ritmo-0.3.apk")),
            lanzamiento("v0.2.0", apk("juego-de-ritmo-0.2.apk")),
            lanzamiento("v0.1.0", apk("juego-de-ritmo-0.1.apk")),
        )
        val nuevo = LectorDeLanzamientos.masNuevo(json, actual)!!
        assertEquals("v0.3.0", nuevo.etiqueta)
        assertEquals("juego-de-ritmo-0.3.apk", nuevo.nombreApk)
        assertTrue(nuevo.urlApk.startsWith("https://"))
        assertEquals(9000000L, nuevo.bytes)
    }

    @Test fun `la huella queda en minusculas y sin el prefijo`() {
        val nuevo = LectorDeLanzamientos.masNuevo(lista(lanzamiento("v0.3.0", apk("a.apk"))), actual)!!
        assertEquals("abc123", nuevo.sha256)
    }

    @Test fun `sin huella se avisa con null`() {
        val nuevo = LectorDeLanzamientos.masNuevo(lista(lanzamiento("v0.3.0", apk("a.apk", digest = null))), actual)!!
        assertNull(nuevo.sha256)
    }

    @Test fun `una huella de otro tipo no vale`() {
        val nuevo = LectorDeLanzamientos.masNuevo(lista(lanzamiento("v0.3.0", apk("a.apk", digest = "md5:ff"))), actual)!!
        assertNull(nuevo.sha256)
    }

    @Test fun `si ya tienes la ultima no hay nada`() {
        val json = lista(lanzamiento("v0.2.0", apk("a.apk")), lanzamiento("v0.1.0", apk("b.apk")))
        assertNull(LectorDeLanzamientos.masNuevo(json, actual))
    }

    @Test fun `los borradores no cuentan`() {
        val json = lista(lanzamiento("v0.9.0", apk("a.apk"), borrador = true))
        assertNull(LectorDeLanzamientos.masNuevo(json, actual))
    }

    @Test fun `escoge el apk y se salta los otros archivos`() {
        val json = lista(lanzamiento("v0.3.0", """{"name":"notas.txt","browser_download_url":"https://x/n.txt"}""", apk("bueno.apk")))
        assertEquals("bueno.apk", LectorDeLanzamientos.masNuevo(json, actual)!!.nombreApk)
    }

    @Test fun `una version sin apk se ignora`() {
        val json = lista(
            lanzamiento("v0.4.0", """{"name":"notas.txt","browser_download_url":"https://x/n.txt"}"""),
            lanzamiento("v0.3.0", apk("a.apk")),
        )
        assertEquals("v0.3.0", LectorDeLanzamientos.masNuevo(json, actual)!!.etiqueta)
    }

    @Test fun `no baja nada que no venga por https`() {
        val json = lista(lanzamiento("v0.3.0", """{"name":"a.apk","browser_download_url":"http://x/a.apk"}"""))
        assertNull(LectorDeLanzamientos.masNuevo(json, actual))
    }

    @Test fun `las etiquetas raras y el texto roto no truenan`() {
        assertTrue(LectorDeLanzamientos.leer("esto no es json").isEmpty())
        assertTrue(LectorDeLanzamientos.leer("{}").isEmpty())
        assertTrue(LectorDeLanzamientos.leer(lista(lanzamiento("nightly", apk("a.apk")))).isEmpty())
        assertTrue(LectorDeLanzamientos.leer("[1, null, \"x\"]").isEmpty())
    }

    @Test fun `compara 0 10 contra 0 9 como numeros`() {
        val json = lista(lanzamiento("v0.9.0", apk("a.apk")), lanzamiento("v0.10.0", apk("b.apk")))
        assertEquals("v0.10.0", LectorDeLanzamientos.masNuevo(json, Version.leer("0.2")!!)!!.etiqueta)
    }
}
