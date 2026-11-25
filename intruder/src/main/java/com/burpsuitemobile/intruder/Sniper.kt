package com.burpsuitemobile.intruder

/** Una petición lista para enviar: su número de orden, qué posición y payload se usó, y la petición cruda ya modificada. */
class Attack(
    val sequenceNumber: Int,
    val positionIndex: Int,
    val payload: String,
    val raw: ByteArray
)

/** Generador secuencial: desde, hasta y paso (equivalente a "Numbers" de Burp Intruder). */
fun sequential(from: Long, to: Long, step: Long = 1): List<String> {
    require(step > 0) { "El paso debe ser mayor que 0" }
    require(from <= to) { "'Desde' no puede ser mayor que 'Hasta'" }
    val out = mutableListOf<String>()
    var v = from
    while (v <= to) {
        out.add(v.toString())
        v += step
    }
    return out
}

/**
 * Modo Sniper: prueba una posición a la vez con cada payload,
 * dejando las demás posiciones con su valor original.
 */
fun sniper(raw: ByteArray, positions: List<PayloadPosition>, payloads: List<String>): List<Attack> {
    positions.forEach {
        require(it.start in 0..it.end && it.end <= raw.size) {
            "La posición ${it.index} está fuera de la petición"
        }
    }
    var n = 0
    return positions.flatMap { pos ->
        payloads.map { payload ->
            val modified = raw.copyOfRange(0, pos.start) +
                    payload.toByteArray(Charsets.UTF_8) +
                    raw.copyOfRange(pos.end, raw.size)
            Attack(++n, pos.index, payload, modified)
        }
    }
}