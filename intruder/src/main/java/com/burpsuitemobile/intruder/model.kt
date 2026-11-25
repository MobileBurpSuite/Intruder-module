package com.burpsuitemobile.intruder

data class Header(val name: String, val value: String)

enum class PositionType { HEADER, QUERY, JSON_FIELD, PATH, FORM_FIELD, MULTIPART_FILENAME, COOKIE }

data class PayloadPosition(val index: Int, val start: Int, val end: Int, val type: PositionType)

class CapturedRequest(
    val scheme: String,
    val host: String,
    val port: Int,
    val method: String,
    val path: String,
    val headers: List<Header>,
    val body: ByteArray?
)

data class AttackResult(
    val sequenceNumber: Int,
    val positionIndex: Int,
    val payload: String,
    val statusCode: Int?,
    val responseBody: String?,
    val timeMs: Long,
    val error: String?
)