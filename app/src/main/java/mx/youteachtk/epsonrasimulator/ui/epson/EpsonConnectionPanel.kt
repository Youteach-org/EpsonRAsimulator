package mx.youteachtk.epsonrasimulator.ui.epson

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import mx.youteachtk.epsonrasimulator.epson.protocol.*
import mx.youteachtk.epsonrasimulator.runtime.SharedRuntimeState
import java.util.Locale

@Composable
fun EpsonConnectionPanel(
    server: EpsonTcpServer,
    status: EpsonServerStatus,
    state: SharedRuntimeState,
    onDismiss: () -> Unit
) {
    var portText by remember { mutableStateOf(if (status.port > 0) status.port.toString() else "10001") }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var exportText by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current.applicationContext
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        if (uri != null) scope.launch {
            error = runCatching {
                withContext(Dispatchers.IO) {
                    requireNotNull(context.contentResolver.openOutputStream(uri)).use {
                        it.write(exportText.toByteArray(Charsets.UTF_8))
                    }
                }
            }.exceptionOrNull()?.message
        }
    }
    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text("Conexión Epson RC+ · SIMULACIÓN") },
        text = {
            Column(Modifier.heightIn(max = 440.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Programas desde RC+: variables, For/Next, Call, Go/Move XY y puntos Pn, TLSet/Tool, Speed/SpeedS, Wait y E/S. Pausa, continuar y detener sobre el simulador. Compatibilidad SPEL parcial.")
                Text("Transporte: TCP local; preparado para reenvío por cable USB (ADB).")
                Text("Dirección: 127.0.0.1")
                Text(if (status.running) "Servidor iniciado · puerto ${status.port}" else "Servidor detenido",
                    Modifier.testTag("epson-server-status"))
                Text(status.peer?.let { "Cliente TCP: $it" } ?: "Sin cliente TCP")
                Text("Identidad: Epson RA Simulator\nMove sigue una línea del TCP. Los puntos y herramientas definidos en el programa usan el marco base del simulador; no son calibración de un robot físico.")
                OutlinedTextField(portText, { portText = it.filter(Char::isDigit).take(5) },
                    enabled = !status.running && !busy, singleLine = true, label = { Text("Puerto") })
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(enabled = !status.running && !busy, modifier = Modifier.testTag("epson-start"), onClick = {
                        val port = portText.toIntOrNull()
                        if (port == null || port !in 1024..65535) error = "Usa un puerto entre 1024 y 65535"
                        else {
                            busy = true
                            scope.launch {
                                try {
                                    error = runCatching { withContext(Dispatchers.IO) { server.start(port) } }.exceptionOrNull()?.message
                                } finally { busy = false }
                            }
                        }
                    }) { Text("Iniciar") }
                    OutlinedButton(enabled = status.running && !busy, modifier = Modifier.testTag("epson-stop"), onClick = {
                        busy = true
                        scope.launch { try { withContext(Dispatchers.IO) { server.close() } } finally { busy = false } }
                    }) { Text("Detener") }
                }
                Text("La pantalla permanece encendida mientras el servidor está iniciado. Se detiene al salir de la app. No controla equipos físicos.")
                Text("Recibidos: ${status.received} · Enviados: ${status.sent}")
                Text("Última operación: ${status.lastOpcode?.let { "0x" + it.toString(16) } ?: "—"}")
                Text("J1–J6: " + state.jointState.values.joinToString(" · ") { String.format(Locale.ROOT, "%.2f°", it) })
                val mount = state.toolState.mountPose
                Text(String.format(Locale.ROOT, "Montaje de herramienta (simulación, mm): X %.2f · Y %.2f · Z %.2f", mount.x, mount.y, mount.z))
                Text("La pose Epson XYZUVW aún no se reporta por la conexión.")
                (error ?: status.lastError)?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                OutlinedButton(onClick = {
                    exportText = "EPSON RA · SIMULATION ONLY\nRC+ compatibility unverified\n" + status.log.joinToString("\n")
                    export.launch("epson-ra-connection.txt")
                }) { Text("Exportar registro") }
                Text(status.log.takeLast(20).joinToString("\n"), style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = { TextButton(enabled = !busy, onClick = onDismiss) { Text("Cerrar") } }
    )
}
