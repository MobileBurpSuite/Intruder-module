package com.burpsuitemobile.intruderapp

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.burpsuitemobile.intruder.CapturedRequest
import com.burpsuitemobile.intruder.PayloadPosition
import com.burpsuitemobile.intruder.PositionType
import com.burpsuitemobile.intruder.alphanumeric
import com.burpsuitemobile.intruder.indexOfBytes
import com.burpsuitemobile.intruder.payloadsFromList
import com.burpsuitemobile.intruder.sampleRequest
import com.burpsuitemobile.intruder.sequential
import com.burpsuitemobile.intruder.toRawBytes
import java.math.BigInteger
import java.util.Locale

enum class PayloadType(val label: String) {
    SEQUENTIAL("Secuencial"),
    ALPHANUMERIC("Alfanumérico"),
    LIST("Lista")
}

data class AttackConfig(
    val base: CapturedRequest,
    val position: PayloadPosition,
    val payloads: List<String>,
    val timeoutSeconds: Long
)

@Stable
class ConfigFormState {
    var targetText by mutableStateOf("hola")
    var positionError by mutableStateOf<String?>(null)
    var payloadType by mutableStateOf(PayloadType.SEQUENTIAL)

    // Secuencial
    var seqFrom by mutableStateOf("1")
    var seqTo by mutableStateOf("10")
    var seqStep by mutableStateOf("1")

    // Alfanumérico
    var alphaCharset by mutableStateOf("a-z0-9")
    var alphaLength by mutableStateOf("1")

    // Lista
    var listText by mutableStateOf("admin\ntest\n1234")

    // Límites
    var maxRequestsText by mutableStateOf("100")
    var timeoutSecondsText by mutableStateOf("10")
}

@Composable
fun ConfigScreen(
    state: ConfigFormState,
    onStartAttack: (AttackConfig) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var pendingConfirmation by remember { mutableStateOf<AttackConfig?>(null) }

    val base = remember {
        val s = sampleRequest()
        CapturedRequest(
            scheme = "http",
            host = "10.0.2.2",
            port = 8080,
            method = s.method,
            path = s.path,
            headers = s.headers,
            body = s.body
        )
    }

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        try {
            val loaded = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { reader ->
                reader.lineSequence().take(20_000).toList()
            } ?: emptyList()
            state.listText = loaded.joinToString("\n")
            Toast.makeText(
                context,
                "Archivo cargado (${loaded.size} líneas)",
                Toast.LENGTH_SHORT
            ).show()
        } catch (e: Exception) {
            Toast.makeText(
                context,
                "No se pudo leer el archivo: ${e.message ?: "error"}",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    val maxRequests = state.maxRequestsText.trim().toIntOrNull()
    val timeoutSeconds = state.timeoutSecondsText.trim().toLongOrNull()

    val expandedCharset = remember(state.alphaCharset) {
        expandCharset(state.alphaCharset)
    }

    val validation = remember(
        state.targetText,
        state.payloadType,
        state.seqFrom,
        state.seqTo,
        state.seqStep,
        expandedCharset,
        state.alphaLength,
        state.listText,
        maxRequests,
        timeoutSeconds
    ) {
        validateConfig(
            state = state,
            expandedCharset = expandedCharset,
            maxRequests = maxRequests,
            timeoutSeconds = timeoutSeconds
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("Configurar ataque", style = MaterialTheme.typography.headlineSmall)

        // 1. Petición base (solo lectura)
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    "Petición base (solo lectura)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    "${base.method} ${base.scheme}://${base.host}:${base.port}${base.path}",
                    fontFamily = FontFamily.Monospace,
                    style = MaterialTheme.typography.bodySmall
                )
                Text(
                    "Cuerpo: ${base.body?.toString(Charsets.UTF_8) ?: "(vacío)"}",
                    fontFamily = FontFamily.Monospace,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }

        // 2. Posición a atacar
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                "Posición a atacar",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            OutlinedTextField(
                value = state.targetText,
                onValueChange = {
                    state.targetText = it
                    state.positionError = null
                },
                label = { Text("Texto marcado a reemplazar") },
                singleLine = true,
                isError = state.targetText.isEmpty() || state.positionError != null,
                modifier = Modifier.fillMaxWidth()
            )
            state.positionError?.let { err ->
                Text(
                    err,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }

        // 3. Modo de ataque
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                "Modo de ataque",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                FilterChip(
                    selected = true,
                    onClick = {},
                    label = { Text("Sniper") }
                )
                FilterChip(
                    selected = false,
                    onClick = {},
                    enabled = false,
                    label = { Text("Battering ram (próximamente)") }
                )
                FilterChip(
                    selected = false,
                    onClick = {},
                    enabled = false,
                    label = { Text("Pitchfork (próximamente)") }
                )
                FilterChip(
                    selected = false,
                    onClick = {},
                    enabled = false,
                    label = { Text("Cluster bomb (próximamente)") }
                )
            }
        }

        // 4. Tipo de payload
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                "Tipo de payload",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                val entries = PayloadType.entries
                entries.forEachIndexed { index, type ->
                    SegmentedButton(
                        selected = state.payloadType == type,
                        onClick = { state.payloadType = type },
                        shape = SegmentedButtonDefaults.itemShape(index = index, count = entries.size)
                    ) {
                        Text(type.label)
                    }
                }
            }

            when (state.payloadType) {
                PayloadType.SEQUENTIAL -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = state.seqFrom,
                            onValueChange = { state.seqFrom = it },
                            label = { Text("Desde") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = state.seqTo,
                            onValueChange = { state.seqTo = it },
                            label = { Text("Hasta") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = state.seqStep,
                            onValueChange = { state.seqStep = it },
                            label = { Text("Paso") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                PayloadType.ALPHANUMERIC -> {
                    OutlinedTextField(
                        value = state.alphaCharset,
                        onValueChange = { state.alphaCharset = it },
                        label = { Text("Caracteres (ej. a-z0-9)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = state.alphaLength,
                            onValueChange = { state.alphaLength = it },
                            label = { Text("Longitud") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = state.maxRequestsText,
                            onValueChange = { state.maxRequestsText = it },
                            label = { Text("maxRequests") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Text(
                        "Caracteres únicos expandidos: ${expandedCharset.length}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                PayloadType.LIST -> {
                    OutlinedTextField(
                        value = state.listText,
                        onValueChange = { state.listText = it },
                        label = { Text("Payloads (uno por línea)") },
                        minLines = 4,
                        maxLines = 8,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedButton(
                        onClick = { filePickerLauncher.launch(arrayOf("text/plain", "text/*")) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Elegir archivo .txt")
                    }
                }
            }
        }

        // 5. Límites
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                "Límites",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = state.maxRequestsText,
                    onValueChange = { state.maxRequestsText = it },
                    label = { Text("maxRequests") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = state.timeoutSecondsText,
                    onValueChange = { state.timeoutSecondsText = it },
                    label = { Text("Timeout (seg)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // 6 y 7. Estimación y validaciones
        if (validation.error != null) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
            ) {
                Text(
                    validation.error,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(12.dp)
                )
            }
        } else {
            val n = validation.requestCount
            val kb = String.format(Locale.US, "%.1f", n * 0.4)
            Text(
                "Se enviarán $n peticiones (~$kb KB de tráfico)",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium
            )
        }

        // 8. Botón Iniciar ataque (Sniper)
        Button(
            onClick = {
                val raw = toRawBytes(base)
                val needle = state.targetText.toByteArray(Charsets.UTF_8)
                val start = indexOfBytes(raw, needle)
                if (start < 0) {
                    state.positionError =
                        "No se encontró \"${state.targetText}\" en la petición cruda."
                    return@Button
                }
                state.positionError = null

                val limit = maxRequests ?: return@Button
                val timeout = timeoutSeconds ?: return@Button
                val payloads = try {
                    when (state.payloadType) {
                        PayloadType.SEQUENTIAL -> sequential(
                            state.seqFrom.trim().toLong(),
                            state.seqTo.trim().toLong(),
                            state.seqStep.trim().toLong()
                        )
                        PayloadType.ALPHANUMERIC -> alphanumeric(
                            expandedCharset,
                            state.alphaLength.trim().toInt(),
                            limit.toLong()
                        )
                        PayloadType.LIST -> payloadsFromList(
                            state.listText.lineSequence(),
                            limit
                        )
                    }
                } catch (e: IllegalArgumentException) {
                    state.positionError = e.message
                    return@Button
                }

                val position = PayloadPosition(
                    index = 0,
                    start = start,
                    end = start + needle.size,
                    type = PositionType.JSON_FIELD
                )
                val config = AttackConfig(
                    base = base,
                    position = position,
                    payloads = payloads,
                    timeoutSeconds = timeout
                )

                if (payloads.size > 1000) {
                    pendingConfirmation = config
                } else {
                    onStartAttack(config)
                }
            },
            enabled = validation.error == null,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Iniciar ataque (Sniper)")
        }
    }

    pendingConfirmation?.let { config ->
        val kb = String.format(Locale.US, "%.1f", config.payloads.size * 0.4)
        AlertDialog(
            onDismissRequest = { pendingConfirmation = null },
            title = { Text("Confirmar ataque grande") },
            text = {
                Text(
                    "Se enviarán ${config.payloads.size} peticiones (~$kb KB de tráfico). " +
                        "¿Deseas continuar?"
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    pendingConfirmation = null
                    onStartAttack(config)
                }) {
                    Text("Continuar")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingConfirmation = null }) {
                    Text("Cancelar")
                }
            }
        )
    }
}

private data class ValidationResult(
    val requestCount: Int = 0,
    val error: String? = null
)

private fun validateConfig(
    state: ConfigFormState,
    expandedCharset: String,
    maxRequests: Int?,
    timeoutSeconds: Long?
): ValidationResult {
    if (state.targetText.isEmpty()) {
        return ValidationResult(error = "El texto de la posición a atacar no puede estar vacío.")
    }
    if (maxRequests == null || maxRequests <= 0) {
        return ValidationResult(error = "maxRequests debe ser un entero mayor que 0.")
    }
    if (timeoutSeconds == null || timeoutSeconds <= 0L) {
        return ValidationResult(error = "El timeout debe ser mayor que 0 segundos.")
    }

    return when (state.payloadType) {
        PayloadType.SEQUENTIAL -> {
            val from = state.seqFrom.trim().toLongOrNull()
            val to = state.seqTo.trim().toLongOrNull()
            val step = state.seqStep.trim().toLongOrNull()
            if (from == null || to == null || step == null) {
                return ValidationResult(error = "Ingresa números válidos para desde, hasta y paso.")
            }
            if (step <= 0L) {
                return ValidationResult(error = "El paso debe ser mayor que 0.")
            }
            if (from > to) {
                return ValidationResult(error = "'Desde' no puede ser mayor que 'Hasta'.")
            }
            val countBig = BigInteger.valueOf(to)
                .subtract(BigInteger.valueOf(from))
                .divide(BigInteger.valueOf(step))
                .add(BigInteger.ONE)
            if (countBig > BigInteger.valueOf(maxRequests.toLong())) {
                return ValidationResult(
                    error = "Se generarían $countBig peticiones y supera maxRequests ($maxRequests)."
                )
            }
            ValidationResult(requestCount = countBig.toInt())
        }

        PayloadType.ALPHANUMERIC -> {
            if (expandedCharset.isEmpty()) {
                return ValidationResult(error = "El conjunto de caracteres no puede estar vacío.")
            }
            val length = state.alphaLength.trim().toIntOrNull()
            if (length == null || length < 1) {
                return ValidationResult(error = "La longitud debe ser al menos 1.")
            }
            val baseSize = BigInteger.valueOf(expandedCharset.length.toLong())
            val maxBig = BigInteger.valueOf(maxRequests.toLong())
            var total = BigInteger.ONE
            repeat(length) {
                total = total.multiply(baseSize)
                if (total > maxBig) {
                    return ValidationResult(
                        error = "El ataque superaría maxRequests ($maxRequests) peticiones."
                    )
                }
            }
            ValidationResult(requestCount = total.toInt())
        }

        PayloadType.LIST -> {
            val seen = LinkedHashSet<String>()
            for (line in state.listText.lineSequence()) {
                val trimmed = line.trim()
                if (trimmed.isEmpty()) continue
                if (seen.add(trimmed) && seen.size > maxRequests) {
                    return ValidationResult(
                        error = "La lista supera maxRequests ($maxRequests) payloads únicos."
                    )
                }
            }
            if (seen.isEmpty()) {
                return ValidationResult(error = "La lista de payloads está vacía.")
            }
            ValidationResult(requestCount = seen.size)
        }
    }
}

/** Expande rangos simples como `a-z`, `A-Z` y `0-9` conservando el resto de caracteres únicos. */
private fun expandCharset(input: String): String {
    val result = LinkedHashSet<Char>()
    var i = 0
    while (i < input.length) {
        if (i + 2 < input.length && input[i + 1] == '-') {
            val start = input[i]
            val end = input[i + 2]
            val validRange = start <= end && (
                (start in 'a'..'z' && end in 'a'..'z') ||
                    (start in 'A'..'Z' && end in 'A'..'Z') ||
                    (start in '0'..'9' && end in '0'..'9')
                )
            if (validRange) {
                for (c in start..end) result.add(c)
                i += 3
                continue
            }
        }
        result.add(input[i])
        i++
    }
    return result.joinToString("")
}
