package com.burpsuitemobile.intruder

/**
 * Generador alfanumérico: todas las combinaciones de `length` caracteres tomados de `charset`.
 * Rechaza el ataque si genera más de `maxRequests` valores, para no saturar el dispositivo.
 */
fun alphanumeric(charset: String, length: Int, maxRequests: Long = 10_000): List<String> {
    val chars = charset.toList().distinct()
    require(chars.isNotEmpty()) { "El conjunto de caracteres no puede estar vacío" }
    require(length >= 1) { "La longitud debe ser al menos 1" }

    var total = 1L
    repeat(length) {
        total *= chars.size
        require(total <= maxRequests) {
            "El ataque generaría más de $maxRequests peticiones (límite configurado)"
        }
    }

    val result = ArrayList<String>(total.toInt())
    val idx = IntArray(length)
    for (n in 0 until total) {
        result.add(String(CharArray(length) { chars[idx[it]] }))
        // avanzar como un odómetro: el último carácter cambia más rápido
        var p = length - 1
        while (p >= 0) {
            idx[p]++
            if (idx[p] < chars.size) break
            idx[p] = 0
            p--
        }
    }
    return result
}

/**
 * Procesa una lista o secuencia de líneas para generar payloads:
 * - aplica trim e ignora líneas vacías,
 * - elimina duplicados conservando el orden de aparición,
 * - lanza IllegalArgumentException si supera `maxRequests` o queda vacía.
 */
fun payloadsFromList(lines: Sequence<String>, maxRequests: Int = 10_000): List<String> {
    require(maxRequests >= 1) { "maxRequests debe ser al menos 1" }
    val seen = LinkedHashSet<String>()
    for (raw in lines) {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) continue
        if (seen.add(trimmed) && seen.size > maxRequests) {
            throw IllegalArgumentException(
                "El ataque generaría más de $maxRequests peticiones (límite configurado)"
            )
        }
    }
    require(seen.isNotEmpty()) { "La lista de payloads no puede estar vacía" }
    return seen.toList()
}

fun payloadsFromList(lines: List<String>, maxRequests: Int = 10_000): List<String> =
    payloadsFromList(lines.asSequence(), maxRequests)
