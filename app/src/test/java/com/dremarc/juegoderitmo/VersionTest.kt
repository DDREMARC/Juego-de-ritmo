package com.dremarc.juegoderitmo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VersionTest {
    private fun v(texto: String) = Version.leer(texto)!!

    @Test fun `lee con y sin la v`() {
        assertEquals(v("0.3.0"), v("v0.3.0"))
        assertEquals(v("1.2"), v("V1.2.0"))
        assertEquals("0.3", v("v0.3.0").toString())
    }

    @Test fun `ignora lo que sigue a los numeros`() {
        assertEquals(v("0.3.0"), v("v0.3.0-prueba"))
        assertEquals(v("2.0"), v("2.0 beta"))
    }

    @Test fun `no lee lo que no es version`() {
        assertNull(Version.leer(""))
        assertNull(Version.leer(null))
        assertNull(Version.leer("nightly"))
        assertNull(Version.leer("v.1"))
    }

    @Test fun `compara numero por numero y no letra por letra`() {
        assertTrue(v("0.10.0") > v("0.9.0"))
        assertTrue(v("0.3.0") > v("0.2.9"))
        assertTrue(v("1.0") > v("0.99.99"))
        assertTrue(v("0.2.1") > v("0.2"))
    }

    @Test fun `los ceros del final no cuentan`() {
        assertEquals(0, v("1.0.0").compareTo(v("1")))
        assertEquals(v("1.0.0").hashCode(), v("1").hashCode())
        assertNotNull(Version.leer("0"))
        assertTrue(v("0.0.1") > v("0"))
    }
}
