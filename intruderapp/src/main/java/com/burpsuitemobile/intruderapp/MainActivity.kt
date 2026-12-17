package com.burpsuitemobile.intruderapp

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import com.burpsuitemobile.intruder.AttackEngine
import com.burpsuitemobile.intruder.AttackResult
import com.burpsuitemobile.intruder.sniper
import com.burpsuitemobile.intruder.toRawBytes
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            MaterialTheme {
                val context = LocalContext.current
                val formState = remember { ConfigFormState() }
                var showResults by remember { mutableStateOf(false) }
                var activeConfig by remember { mutableStateOf<AttackConfig?>(null) }
                var pendingConfig by remember { mutableStateOf<AttackConfig?>(null) }
                var results by remember { mutableStateOf(emptyList<AttackResult>()) }
                var total by remember { mutableIntStateOf(0) }
                var running by remember { mutableStateOf(false) }
                var attackJob by remember { mutableStateOf<Job?>(null) }
                val scope = rememberCoroutineScope()

                fun executeAttack(config: AttackConfig) {
                    attackJob?.cancel()
                    activeConfig = config
                    total = config.payloads.size
                    showResults = true
                    results = emptyList()
                    running = true

                    attackJob = scope.launch {
                        try {
                            val raw = toRawBytes(config.base)
                            val attacks = sniper(raw, listOf(config.position), config.payloads)
                            AttackEngine(timeoutSeconds = config.timeoutSeconds)
                                .run(config.base, attacks)
                                .collect { r ->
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
                    val config = pendingConfig
                    pendingConfig = null
                    if (isGranted && config != null) {
                        executeAttack(config)
                    } else if (!isGranted) {
                        Toast.makeText(
                            context,
                            "Se requiere permiso de Red Local para conectar a 10.0.2.2",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                }

                fun launchWithPermissionCheck(config: AttackConfig) {
                    if (Build.VERSION.SDK_INT >= 37) {
                        val hasPermission = ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.ACCESS_LOCAL_NETWORK
                        ) == PackageManager.PERMISSION_GRANTED

                        if (hasPermission) {
                            executeAttack(config)
                        } else {
                            pendingConfig = config
                            permissionLauncher.launch(Manifest.permission.ACCESS_LOCAL_NETWORK)
                        }
                    } else {
                        executeAttack(config)
                    }
                }

                BackHandler(enabled = showResults) {
                    attackJob?.cancel()
                    running = false
                    showResults = false
                }

                Scaffold { padding ->
                    if (!showResults) {
                        ConfigScreen(
                            state = formState,
                            onStartAttack = { config -> launchWithPermissionCheck(config) },
                            modifier = Modifier.padding(padding)
                        )
                    } else {
                        ResultsScreen(
                            results = results,
                            total = total,
                            running = running,
                            onRun = {
                                activeConfig?.let { launchWithPermissionCheck(it) }
                            },
                            onBack = {
                                attackJob?.cancel()
                                running = false
                                showResults = false
                            },
                            modifier = Modifier.padding(padding)
                        )
                    }
                }
            }
        }
    }
}
