package com.burpsuitemobile.intruder

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class GeneratorsTest {

    @Test
    fun secuencialDe1a100() {
        val r = sequential(1, 100)
        assertEquals(100, r.size)
        assertEquals("1", r.first())
        assertEquals("100", r.last())
    }

    @Test
    fun alfanumericoGeneraTodasLasCombinaciones() {
        val r = alphanumeric("ab12", 2)
        assertEquals(16, r.size)          // 4 caracteres ^ 2
        assertEquals("aa", r.first())
        assertEquals("22", r.last())
        assertEquals(16, r.toSet().size)  // sin repetidos
    }

    @Test
    fun alfanumericoRechazaSiSuperaElTope() {
        val todos = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789"
        assertFailsWith<IllegalArgumentException> { alphanumeric(todos, 4) }
    }

    @Test
    fun sniperDosPosicionesTresPayloadsDanSeis() {
        val raw = toRawBytes(sampleRequest())
        fun pos(i: Int, t: String): PayloadPosition {
            val s = indexOfBytes(raw, t.toByteArray())
            return PayloadPosition(i, s, s + t.toByteArray().size, PositionType.JSON_FIELD)
        }
        val ataques = sniper(raw, listOf(pos(0, "hola"), pos(1, "security_tester")), sequential(1, 3))
        assertEquals(6, ataques.size)
    }

    @Test
    fun listaConservaElOrdenYHaceTrim() {
        val r = payloadsFromList(listOf("  primero  ", "segundo", "\ttercero\t"))
        assertEquals(listOf("primero", "segundo", "tercero"), r)
    }

    @Test
    fun listaIgnoraLineasVacias() {
        val r = payloadsFromList(sequenceOf("", "   ", "uno", "\t\n", "dos", ""))
        assertEquals(listOf("uno", "dos"), r)
    }

    @Test
    fun listaEliminaDuplicadosConservandoOrden() {
        val r = payloadsFromList(listOf("admin", "user", " admin ", "guest", "user"))
        assertEquals(listOf("admin", "user", "guest"), r)
    }

    @Test
    fun listaRechazaSiSuperaElTope() {
        assertFailsWith<IllegalArgumentException> {
            payloadsFromList(listOf("a", "b", "c", "d"), maxRequests = 3)
        }
    }

    @Test
    fun listaRechazaSiQuedaVacia() {
        assertFailsWith<IllegalArgumentException> {
            payloadsFromList(emptyList())
        }
        assertFailsWith<IllegalArgumentException> {
            payloadsFromList(listOf("", "   ", "\t"))
        }
    }
}