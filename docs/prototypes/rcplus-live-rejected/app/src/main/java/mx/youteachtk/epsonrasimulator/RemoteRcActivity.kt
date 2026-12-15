package mx.youteachtk.epsonrasimulator

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.*
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import mx.youteachtk.epsonrasimulator.bridge.*
import mx.youteachtk.epsonrasimulator.ui.*
import mx.youteachtk.epsonrasimulator.kinematics.*
import mx.youteachtk.epsonrasimulator.domain.CartesianPose
import mx.youteachtk.epsonrasimulator.runtime.workcell.WorkcellRenderKind

class RemoteRcActivity:ComponentActivity() {
    override fun onCreate(savedInstanceState:Bundle?) {
        super.onCreate(savedInstanceState)
        val token=intent.getStringExtra("bridge_token").orEmpty()
        setContent {MaterialTheme(colorScheme=TrainerColors) {Surface(Modifier.fillMaxSize()) {
            RcLiveScreen(token,onExit={finish()})
        }}}
    }
}

@Composable
fun RcLiveScreen(token:String,onExit:()->Unit) {
    var sample by remember {mutableStateOf<RcLiveSample?>(null)}
    var status by remember {mutableStateOf("Conectando con RC+…")}
    var connected by remember {mutableStateOf(false)}
    val lifecycle=LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(token,lifecycle) {
        if(!token.matches(Regex("[0-9a-f]{32}"))) {status="Inicia Start-Usb.ps1 desde la computadora para conectar.";return@LaunchedEffect}
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            val sequence=RcLiveSequence()
            try {
                while(isActive) {
                    try {
                        val next=withContext(Dispatchers.IO) {readLiveSample(token)}
                        if(sequence.accept(next)) sample=next
                        connected=true;status="RC+ en vivo · ${next.project} · C4 virtual"
                    } catch(e:CancellationException) {throw e}
                    catch(e:Exception) {connected=false;status="Sin datos actuales: ${e.message ?: "conexión interrumpida"}"}
                    delay(150)
                }
            } finally {connected=false;status="Conexión suspendida"}
        }
    }
    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
        Row(Modifier.fillMaxWidth().padding(8.dp),horizontalArrangement=Arrangement.SpaceBetween) {
            Text(status,color=if(connected)MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                modifier=Modifier.weight(1f).testTag("rc-live-status"))
            TextButton(onClick=onExit) {Text("Volver")}
        }
        Text("Control desde Epson RC+ / ESP32 · Vista de lectura · Calibración geométrica pendiente",
            style=MaterialTheme.typography.bodySmall,modifier=Modifier.padding(horizontal=12.dp))
        val current=sample
        if(current==null) {
            Box(Modifier.weight(1f).padding(24.dp)) {Text("Esperando el robot virtual de PruebaEmotions por USB.")}
        } else {
            Text(current.joints.mapIndexed {i,q->"J${i+1} ${String.format(Locale.US,"%.2f",q)}°"}.joinToString("   "),
                modifier=Modifier.padding(12.dp).testTag("rc-live-joints"))
            if(!connected) Text("Última postura recibida; no representa el estado actual.",color=MaterialTheme.colorScheme.error,modifier=Modifier.padding(horizontal=12.dp))
            if(current.board==null) Text("Pizarrón no disponible: ${current.boardError}",modifier=Modifier.padding(horizontal=12.dp))
            else Text("Pizarrón XYZ: "+current.board.take(3).joinToString {String.format(Locale.US,"%.1f mm",it)},modifier=Modifier.padding(horizontal=12.dp).testTag("rc-live-board"))
            C4RobotScene(jointValues=current.joints.map(Double::toFloat),workcellBoxes=liveBoardBoxes(current),showJointLabels=true,modifier=Modifier.weight(1f).fillMaxWidth())
        }
    }
}

private fun readLiveSample(token:String):RcLiveSample {
    val connection=URL("http://127.0.0.1:8765/state").openConnection() as HttpURLConnection
    try {
        connection.connectTimeout=1500;connection.readTimeout=1500;connection.useCaches=false
        connection.instanceFollowRedirects=false
        connection.setRequestProperty("Authorization","Bearer $token")
        require(connection.responseCode==200) {"Puente no disponible (${connection.responseCode})"}
        val text=connection.inputStream.bufferedReader().use {reader->
            val buffer=CharArray(16385);var count=0
            while(count<buffer.size) {val n=reader.read(buffer,count,buffer.size-count);if(n<0)break;count+=n}
            require(count<=16384) {"Muestra demasiado grande"}
            String(buffer,0,count)
        }
        return RcLiveSample.parse(text)
    } finally {connection.disconnect()}
}

internal fun liveBoardBoxes(sample:RcLiveSample):List<WorkcellSceneBox> {
    val b=sample.board?:return emptyList()
    val native=SimulationPoseTransforms.fromPose(CartesianPose(b[0],b[1],b[2],b[3],b[4],b[5]))
    val cad=SimulationPoseTransforms.toPose(SimulationFrames.cadToSimulationTransform.inverseRigid()*native)
    return listOf(WorkcellSceneBox("rc:Pizarron",WorkcellSceneVector3((cad.x/1000).toFloat(),(cad.y/1000).toFloat(),(cad.z/1000).toFloat()),
        WorkcellSceneVector3((2*b[6]/1000).toFloat(),(2*b[7]/1000).toFloat(),(2*b[8]/1000).toFloat()),WorkcellRenderKind.PART,
        WorkcellSceneVector3(cad.rx.toFloat(),cad.ry.toFloat(),cad.rz.toFloat())))
}
