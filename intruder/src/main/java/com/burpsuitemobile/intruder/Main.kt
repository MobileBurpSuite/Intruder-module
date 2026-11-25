package com.burpsuitemobile.intruder

import com.sun.net.httpserver.HttpServer
import java.net.InetSocketAddress
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking

/** Servidor de prueba local: responde 403 si el comentario es "3" y 200 en los demás casos. */
fun startDemoServer(port: Int = 0): HttpServer {
    val server = HttpServer.create(InetSocketAddress("127.0.0.1", port), 0)
    server.createContext("/api/v1/comments") { ex ->
        val body = ex.requestBody.readBytes().toString(Charsets.UTF_8)
        println("Petición recibida: ${ex.requestMethod} ${ex.requestURI} $body")
        val (code, resp) = if (body.contains("\"comment\":\"3\"")) {
            403 to """{"error":"Forbidden"}"""
        } else {
            200 to """{"status":"ok"}"""
        }
        val bytes = resp.toByteArray()
        ex.responseHeaders.add("Content-Type", "application/json")
        ex.sendResponseHeaders(code, bytes.size.toLong())
        ex.responseBody.use { it.write(bytes) }
    }
    server.start()
    return server
}

fun printTable(results: List<AttackResult>) {
    println("%-4s %-4s %-8s %-6s %-6s %s".format("#", "Pos", "Payload", "HTTP", "ms", "Respuesta"))
    results.forEach { r ->
        val code = r.statusCode?.toString() ?: "ERR"
        val resp = r.responseBody ?: r.error ?: ""
        val flag = if (r.statusCode != 200) "   <-- distinto de 200" else ""
        println("%-4d P%-3d %-8s %-6s %-6d %s%s".format(
            r.sequenceNumber, r.positionIndex, r.payload, code, r.timeMs, resp, flag
        ))
    }
}

fun main() {
    val server = startDemoServer()
    try {
        val s = sampleRequest()
        val base = CapturedRequest(
            "http", "127.0.0.1", server.address.port,
            s.method, s.path, s.headers, s.body
        )
        val raw = toRawBytes(base)
        val st = indexOfBytes(raw, "hola".toByteArray())
        val pos = PayloadPosition(0, st, st + 4, PositionType.JSON_FIELD)

        val attacks = sniper(raw, listOf(pos), sequential(1, 10))
        val results = runBlocking { AttackEngine().run(base, attacks).toList() }
            .sortedBy { it.sequenceNumber }
        printTable(results)
    } finally {
        server.stop(0)
    }
}