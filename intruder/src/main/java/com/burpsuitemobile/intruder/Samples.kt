package com.burpsuitemobile.intruder

fun sampleRequest() = CapturedRequest(
    scheme = "http",
    host = "localhost",
    port = 8080,
    method = "POST",
    path = "/api/v1/comments",
    headers = listOf(
        Header("Host", "localhost:8080"),
        Header("Content-Type", "application/json")
    ),
    body = """{"author":"security_tester","comment":"hola"}""".toByteArray()
)