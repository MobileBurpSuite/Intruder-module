package com.burpsuitemobile.intruder

private val CRLF2 = "\r\n\r\n".toByteArray(Charsets.UTF_8)

/** Busca `needle` dentro de `data` y devuelve el índice en bytes, o -1 si no está. */
fun indexOfBytes(data: ByteArray, needle: ByteArray, from: Int = 0): Int {
    if (needle.isEmpty()) return from
    for (i in from..data.size - needle.size) {
        var ok = true
        for (j in needle.indices) {
            if (data[i + j] != needle[j]) { ok = false; break }
        }
        if (ok) return i
    }
    return -1
}

/** Arma la petición como texto HTTP crudo: línea de petición, cabeceras, línea vacía y cuerpo. */
fun toRawBytes(r: CapturedRequest): ByteArray {
    val sb = StringBuilder()
    sb.append("${r.method} ${r.path} HTTP/1.1\r\n")
    r.headers.forEach { sb.append("${it.name}: ${it.value}\r\n") }
    sb.append("\r\n")
    return sb.toString().toByteArray(Charsets.UTF_8) + (r.body ?: ByteArray(0))
}

/** Vuelve a leer una petición cruda. El esquema, host y puerto no viajan en el texto, así que se pasan aparte. */
fun parseRaw(raw: ByteArray, scheme: String, host: String, port: Int): CapturedRequest {
    val sep = indexOfBytes(raw, CRLF2)
    require(sep >= 0) { "Petición inválida: falta la línea vacía que separa cabeceras y cuerpo" }

    val lines = String(raw, 0, sep, Charsets.UTF_8).split("\r\n")
    val (method, path) = lines[0].split(" ", limit = 3)

    val headers = lines.drop(1).map { line ->
        val i = line.indexOf(':')
        Header(line.substring(0, i), line.substring(i + 1).trim())
    }

    val body = raw.copyOfRange(sep + CRLF2.size, raw.size).takeIf { it.isNotEmpty() }
    return CapturedRequest(scheme, host, port, method, path, headers, body)
}