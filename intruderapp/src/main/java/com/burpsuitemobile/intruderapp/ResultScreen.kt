package com.burpsuitemobile.intruderapp

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.burpsuitemobile.intruder.AttackResult

@Composable
fun ResultsScreen(
    results: List<AttackResult>,
    total: Int,
    running: Boolean,
    onRun: () -> Unit,
    modifier: Modifier = Modifier,
    onBack: () -> Unit = {}
) {
    Column(modifier.fillMaxSize().padding(16.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Resultados", style = MaterialTheme.typography.headlineSmall)
            OutlinedButton(onClick = onBack) {
                Text("Configurar")
            }
        }
        Spacer(Modifier.height(8.dp))
        Button(onClick = onRun, enabled = !running, modifier = Modifier.fillMaxWidth()) {
            Text(if (running) "Ejecutando…" else "Iniciar ataque (Sniper)")
        }
        Spacer(Modifier.height(8.dp))
        Text("${results.size} de $total solicitudes", fontWeight = FontWeight.Bold)
        LinearProgressIndicator(
            progress = { if (total == 0) 0f else results.size / total.toFloat() },
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
        )
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(results, key = { it.sequenceNumber }) { ResultCard(it) }
        }
    }
}

@Composable
fun ResultCard(r: AttackResult) {
    val distinto = r.statusCode != 200
    val displayPayload = if (r.payload.length > 40) r.payload.take(40) + "…" else r.payload
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = if (distinto) Color(0xFFFFE3E3) else MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        Column(Modifier.padding(12.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "#${r.sequenceNumber}  payload: $displayPayload",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp)
                )
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (distinto) Color(0xFFF5A9A9) else Color(0xFFA5F0C2)
                ) {
                    Text(
                        r.statusCode?.toString() ?: "ERR",
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        color = Color.Black
                    )
                }
                Text(
                    "${r.timeMs} ms",
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(start = 8.dp)
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                r.responseBody ?: r.error ?: "",
                fontFamily = FontFamily.Monospace,
                style = MaterialTheme.typography.bodySmall
            )
            if (distinto) {
                Text(
                    "Código distinto al de la petición original (200)",
                    color = Color(0xFF8A1C1C),
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
}
