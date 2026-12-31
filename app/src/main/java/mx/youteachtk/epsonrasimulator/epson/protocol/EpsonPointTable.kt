package mx.youteachtk.epsonrasimulator.epson.protocol

import mx.youteachtk.epsonrasimulator.domain.CartesianPose
import java.util.Locale
import mx.youteachtk.epsonrasimulator.runtime.task.TaskPointConfiguration

internal data class EpsonPointData(val pose: CartesianPose, val local: Int = 0, val label: String = "", val configuration: TaskPointConfiguration = TaskPointConfiguration.NATIVE_XY, val coordinatesDefined: Boolean = true)

/** Bounded native 2.0.0 point data. Never evaluates file contents or host paths. */
internal object EpsonPointTable {
    /** Native v2 body for the simulator store; no machine-specific ENVT envelope is invented. */
    fun encode(points: Map<Int,EpsonPointData>): ByteArray {
        require(points.size <= 1000)
        val sorted = points.toSortedMap()
        require(sorted.size <= 1000)
        fun decimal(value: Double): String {
            require(value.isFinite())
            return if (value == 0.0) value.toString() else java.math.BigDecimal.valueOf(value).toPlainString()
        }
        val text = buildString {
            append("sVersion=\"2.0.0\"\r\nnNumberOfPoints=${sorted.size}\r\n")
            sorted.entries.forEachIndexed { ordinal, (index, point) ->
                require(index in 0..999 && point.local in 0..15 && point.label.length <= 64)
                val p = point.pose
                val values = listOf(p.x,p.y,p.z,p.rz,p.ry,p.rx)
                require(values.all { it.isFinite() } && values.take(3).all { kotlin.math.abs(it) <= 2000.0 } &&
                    values.drop(3).all { kotlin.math.abs(it) <= 360.0 })
                if (!point.coordinatesDefined) require(values.all { it == 0.0 } && point.local == 0 && !point.configuration.isSpecified)
                append("Point${ordinal+1} {\r\n\tnNumber=$index\r\n\tsLabel=\"${point.label}\"\r\n\tsDescription=\"\"\r\n")
                append("\tnUndefined=${if(point.coordinatesDefined) 448 else 262143}\r\n")
                listOf("rX","rY","rZ","rU","rV","rW").zip(values).forEach { (name, value) -> append("\t$name=${decimal(value)}\r\n") }
                append("\trR=0.0\r\n\trS=0.0\r\n\trT=0.0\r\n\tnLocal=${point.local}\r\n")
                if (point.coordinatesDefined) {
                    val flags = point.configuration
                    append("\tnHand=${requireNotNull(flags.hand)}\r\n\tnElbow=${requireNotNull(flags.elbow)}\r\n")
                    append("\tnWrist=${requireNotNull(flags.wrist)}\r\n\tnJ6Flag=${requireNotNull(flags.j6)}\r\n\tnJ4Flag=${requireNotNull(flags.j4)}\r\n")
                }
                append("}\r\n")
            }
        }
        require(text.all { it.code in 32..126 || it in "\t\r\n" })
        return text.toByteArray(Charsets.US_ASCII).also { parse(it) }
    }

    fun parse(bytes: ByteArray): Map<Int,EpsonPointData> {
        require(bytes.size <= 1_048_576)
        require(bytes.all { (it.toInt() and 255) in 32..126 || it.toInt() in listOf(9,10,13) })
        val lines=bytes.toString(Charsets.US_ASCII).lineSequence().map {it.trim()}.filter {it.isNotEmpty()}.toList()
        require(lines.size<=25000)
        var at=if(lines.firstOrNull()?.startsWith("ENVT0100,")==true) 1 else 0
        require(lines.getOrNull(at++)=="sVersion=\"2.0.0\"")
        val countLine=requireNotNull(lines.getOrNull(at++));require(countLine.startsWith("nNumberOfPoints="))
        val count=requireNotNull(countLine.removePrefix("nNumberOfPoints=").toIntOrNull())
        require(count in 0..1000)
        val result=linkedMapOf<Int,EpsonPointData>(); val labels=mutableSetOf<String>()
        repeat(count) { ordinal ->
            require(lines.getOrNull(at++)=="Point${ordinal+1} {")
            val fields=mutableMapOf<String,String>()
            while(lines.getOrNull(at)!="}") {
                val line=requireNotNull(lines.getOrNull(at++)); val split=line.indexOf('=');require(split>0)
                val key=line.substring(0,split).trim();require(fields.put(key,line.substring(split+1).trim())==null)
            }
            at++
            fun integer(k:String)=requireNotNull(fields.getValue(k).toIntOrNull())
            fun number(k:String)=requireNotNull(fields.getValue(k).toDoubleOrNull()).also {require(it.isFinite())}
            fun quoted(k:String):String {val s=fields.getValue(k); require(s.length in 2..258 && s.first()=='"' && s.last()=='"');return s.substring(1,s.length-1).also {require('"' !in it)}}
            val undefined=requireNotNull(fields["nUndefined"]?.toIntOrNull())
            require(undefined in setOf(448,262143))
            val coordinatesDefined=undefined==448
            val common=setOf("nNumber","sLabel","sDescription","nUndefined","rX","rY","rZ","rU","rV","rW","rR","rS","rT","nLocal")
            require(fields.keys==common+if(coordinatesDefined) setOf("nHand","nElbow","nWrist","nJ6Flag","nJ4Flag") else emptySet())
            val index=integer("nNumber");require(index in 0..999 && index !in result)
            require(listOf("rR","rS","rT").all {number(it)==0.0})
            val configuration=if(coordinatesDefined) TaskPointConfiguration(integer("nHand"),integer("nElbow"),integer("nWrist"),integer("nJ4Flag"),integer("nJ6Flag")) else TaskPointConfiguration()
            val local=integer("nLocal");require(local in 0..15)
            val label=quoted("sLabel");quoted("sDescription")
            require(label.isEmpty() || (Regex("[A-Za-z_][A-Za-z0-9_]{0,63}").matches(label) && labels.add(label.lowercase(Locale.ROOT))))
            val v=listOf("rX","rY","rZ","rU","rV","rW").map(::number)
            require(v.take(3).all {kotlin.math.abs(it)<=2000} && v.drop(3).all {kotlin.math.abs(it)<=360})
            if(!coordinatesDefined) require(v.all {it==0.0} && local==0)
            result[index]=EpsonPointData(CartesianPose(v[0],v[1],v[2],v[5],v[4],v[3]),local,label,configuration,coordinatesDefined)
        }
        require(at==lines.size)
        return result
    }
}
