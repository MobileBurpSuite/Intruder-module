package com.burpsuitemobile.intruderapp

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import com.burpsuitemobile.intruder.*
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            MaterialTheme {
                val context = LocalContext.current
                var results by remember { mutableStateOf(emptyList<AttackResult>()) }
                var running by remember { mutableStateOf(false) }
                val scope = rememberCoroutineScope()
                val total = 10

                // Función que ejecuta el ataque
                fun triggerAttack() {
                    scope.launch {
                        running = true
                        results = emptyList()
                        try {
                            val s = sampleRequest()
                            val base = CapturedRequest(
                                "http", "10.0.2.2", 8080,
                                s.method, s.path, s.headers, s.body
                            )
                            val raw = toRawBytes(base)
                            val st = indexOfBytes(raw, "hola".toByteArray())
                            val pos = PayloadPosition(0, st, st + 4, PositionType.JSON_FIELD)
                            val attacks = sniper(raw, listOf(pos), sequential(1, total.toLong()))

                            AttackEngine().run(base, attacks).collect { r ->
                                results = (results + r).sortedBy { it.sequenceNumber }
                            }
                        } finally {
                            running = false
                        }
                    }
                }

                // Launcher para solicitar ACCESS_LOCAL_NETWORK en Android 17+
                val permissionLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestPermission()
                ) { isGranted ->
                    if (isGranted) {
                        triggerAttack()
                    } else {
                        Toast.makeText(
                            context,
                            "Se requiere permiso de Red Local para conectar a 10.0.2.2",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                }

                Scaffold { padding ->
                    ResultsScreen(
                        results = results,
                        total = total,
                        running = running,
                        onRun = {
                            if (Build.VERSION.SDK_INT >= 37) {
                                val hasPermission = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.ACCESS_LOCAL_NETWORK
                                ) == PackageManager.PERMISSION_GRANTED

                                if (hasPermission) {
                                    triggerAttack()
                                } else {
                                    permissionLauncher.launch(Manifest.permission.ACCESS_LOCAL_NETWORK)
                                }
                            } else {
                                triggerAttack()
                            }
                        },
                        modifier = Modifier.padding(padding)
                    )
                }
            }
        }
    }
}