package com.burpsuitemobile.intruder

import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import kotlin.test.Test
import kotlin.test.assertEquals

class AttackEngineTest {

    @Test
    fun sniperSecuencialDetecta403() {
        val server = MockWebServer()
        // Servidor falso: responde 403 si el comentario es "3", y 200 en los demás casos.
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val body = request.body.readUtf8()
                return if (body.contains("\"comment\":\"3\"")) {
                    MockResponse().setResponseCode(403).setBody("""{"error":"Forbidden"}""")
                } else {
                    MockResponse().setResponseCode(200).setBody("""{"status":"ok"}""")
                }
            }
        }
        server.start()
        try {
            val sample = sampleRequest()
            val base = CapturedRequest(
                "http", server.hostName, server.port,
                sample.method, sample.path, sample.headers, sample.body
            )
            val raw = toRawBytes(base)
            val s = indexOfBytes(raw, "hola".toByteArray())
            val pos = PayloadPosition(0, s, s + 4, PositionType.JSON_FIELD)

            val attacks = sniper(raw, listOf(pos), sequential(1, 5))
            val results = runBlocking { AttackEngine().run(base, attacks).toList() }
                .sortedBy { it.sequenceNumber }

            assertEquals(listOf(1, 2, 3, 4, 5), results.map { it.sequenceNumber })
            assertEquals(listOf(200, 200, 403, 200, 200), results.map { it.statusCode })
            assertEquals("""{"error":"Forbidden"}""", results[2].responseBody)
        } finally {
            server.shutdown()
        }
    }
}