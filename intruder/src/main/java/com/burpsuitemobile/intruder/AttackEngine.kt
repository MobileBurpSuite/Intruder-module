package com.burpsuitemobile.intruder

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

class AttackEngine(
    private val client: OkHttpClient = OkHttpClient(),
    private val maxConcurrency: Int = 4,
    timeoutSeconds: Long = 10L
) {
    private val effectiveClient: OkHttpClient = run {
        require(timeoutSeconds > 0) { "El timeout debe ser mayor que 0 segundos" }
        client.newBuilder()
            .connectTimeout(timeoutSeconds, TimeUnit.SECONDS)
            .readTimeout(timeoutSeconds, TimeUnit.SECONDS)
            .writeTimeout(timeoutSeconds, TimeUnit.SECONDS)
            .build()
    }
    /** Envía todos los ataques (máximo `maxConcurrency` a la vez) y va entregando cada resultado. */
    fun run(base: CapturedRequest, attacks: List<Attack>): Flow<AttackResult> = channelFlow {
        val semaphore = Semaphore(maxConcurrency)
        for (attack in attacks) {
            launch(Dispatchers.IO) {
                semaphore.withPermit { send(execute(base, attack)) }
            }
        }
    }

    private fun execute(base: CapturedRequest, attack: Attack): AttackResult {
        val start = System.nanoTime()
        fun elapsedMs() = (System.nanoTime() - start) / 1_000_000
        return try {
            val req = parseRaw(attack.raw, base.scheme, base.host, base.port)
            val url = "${req.scheme}://${req.host}:${req.port}${req.path}"
            val contentType = req.headers
                .firstOrNull { it.name.equals("Content-Type", ignoreCase = true) }?.value

            val builder = Request.Builder().url(url)
            // Host y Content-Length los calcula OkHttp; Content-Type va con el cuerpo.
            val skip = setOf("host", "content-length", "content-type")
            req.headers.filter { it.name.lowercase() !in skip }
                .forEach { builder.addHeader(it.name, it.value) }

            val needsBody = req.method.uppercase() in setOf("POST", "PUT", "PATCH")
            val body = if (needsBody) {
                (req.body ?: ByteArray(0)).toRequestBody(contentType?.toMediaTypeOrNull())
            } else null
            builder.method(req.method, body)

            effectiveClient.newCall(builder.build()).execute().use { resp ->
                AttackResult(
                    sequenceNumber = attack.sequenceNumber,
                    positionIndex = attack.positionIndex,
                    payload = attack.payload,
                    statusCode = resp.code,
                    responseBody = resp.body?.string(),
                    timeMs = elapsedMs(),
                    error = null
                )
            }
        } catch (e: Exception) {
            AttackResult(
                attack.sequenceNumber, attack.positionIndex, attack.payload,
                null, null, elapsedMs(), e.message ?: e::class.simpleName
            )
        }
    }
}