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
    var transport by remember { mutableStateOf(status.transport) }
    var portText by remember { mutableStateOf(if (status.port > 0) status.port.toString() else "10001") }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var exportText by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current.applicationContext
    val bluetoothPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        error = if (granted) "Permiso concedido. Pulsa Iniciar Bluetooth." else "Bluetooth requiere permiso de dispositivos cercanos. USB sigue disponible."
    }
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
                Text("SPEL parcial: Integer/Real/Double locales y globales, Global Preserve, arreglos de hasta 3 dimensiones, Redim y UBound. Abs, Sin, Cos, Sqr y Atan2. Bucles, funciones, Go/Move calculados, puntos, Local/Tool, velocidad, E/S y pausa/continuación.")
                status.programError?.let {
                    Text("Error del programa: $it", color=MaterialTheme.colorScheme.error,
                        modifier=Modifier.testTag("epson-program-error"))
                    Text("Revisa el programa y vuelve a compilar desde RC+. Este mensaje no indica por sí solo una desconexión USB.")
                }
                Text("Transporte manual. USB es el predeterminado; no hay cambio automático.")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = transport == "USB", enabled = !status.running && !busy,
                        onClick = { transport = "USB" }, label = { Text("USB") }, modifier = Modifier.testTag("epson-transport-usb"))
                    FilterChip(selected = transport == "Bluetooth", enabled = !status.running && !busy,
                        onClick = { transport = "Bluetooth" }, label = { Text("Bluetooth") }, modifier = Modifier.testTag("epson-transport-bluetooth"))
                }
                if (transport == "USB") Text("Dirección: 127.0.0.1 · reenvío USB (ADB)")
                else {
                    Text("Empareja el PC y Android en los ajustes del sistema. Selecciona este Android en el puente Windows. RFCOMM seguro; sin Wi-Fi ni descubrimiento desde la app.")
                    OutlinedButton(enabled = !busy, onClick = {
                        error = runCatching { context.startActivity(android.content.Intent(android.provider.Settings.ACTION_BLUETOOTH_SETTINGS).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)) }.exceptionOrNull()?.message
                    }) { Text("Ajustes Bluetooth / emparejar") }
                }
                Text(if (status.running) "Servidor iniciado · ${status.transport}" else "Servidor detenido",
                    Modifier.testTag("epson-server-status"))
                Text(status.peer?.let { "Cliente: $it (no confirma negociación RC+)" } ?: "Sin cliente")
                Text("Identidad: Epson RA Simulator\nMove sigue una línea del TCP. Los puntos y herramientas definidos en el programa usan el marco base del simulador; no son calibración de un robot físico.")
                if (transport == "USB") OutlinedTextField(portText, { portText = it.filter(Char::isDigit).take(5) },
                    enabled = !status.running && !busy, singleLine = true, label = { Text("Puerto") })
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(enabled = !status.running && !busy, modifier = Modifier.testTag("epson-start"), onClick = {
                        val port = portText.toIntOrNull()
                        if (transport == "Bluetooth" && android.os.Build.VERSION.SDK_INT >= 31 &&
                            androidx.core.content.ContextCompat.checkSelfPermission(context, android.Manifest.permission.BLUETOOTH_CONNECT) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                            bluetoothPermission.launch(android.Manifest.permission.BLUETOOTH_CONNECT)
                        } else if (transport == "USB" && (port == null || port !in 1024..65535)) error = "Usa un puerto entre 1024 y 65535"
                        else {
                            busy = true
                            scope.launch {
                                try {
                                    error = runCatching { withContext(Dispatchers.IO) {
                                        if (transport == "USB") server.start(requireNotNull(port))
                                        else server.startTransport {
                                            val adapter = context.getSystemService(android.bluetooth.BluetoothManager::class.java)?.adapter
                                                ?: throw IllegalStateException("Este dispositivo no tiene Bluetooth compatible")
                                            EpsonBluetoothListener(adapter)
                                        }
                                    } }.exceptionOrNull()?.message
                                } finally { busy = false }
                            }
                        }
                    }) { Text(if (transport == "Bluetooth") "Iniciar Bluetooth" else "Iniciar") }
                    OutlinedButton(enabled = status.running && !busy, modifier = Modifier.testTag("epson-stop"), onClick = {
                        busy = true
                        scope.launch { try { withContext(Dispatchers.IO) { server.close() } } finally { busy = false } }
                    }) { Text("Detener") }
                }
                Text("La pantalla permanece encendida mientras el servidor está iniciado. Se detiene al salir de la app. No controla equipos físicos.")
                Text("Recibidos: ${status.received} · Enviados: ${status.sent}")
                Text("Bytes RX: ${status.receivedBytes} · TX: ${status.sentBytes} · Sesiones: ${status.connections}")
                Text("Calidad: señal y RTT no medidos. " + if (status.lastError != null) "Último error registrado abajo." else "Sin error registrado en esta sesión; no garantiza calidad del enlace.")
                Text("Al desconectar se detiene la tarea remota conservando la pose y el proyecto. Reconecta desde Windows; ejecuta de nuevo sólo de forma manual.")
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
