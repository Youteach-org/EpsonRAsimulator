package mx.youteachtk.epsonrasimulator.epson.protocol

import mx.youteachtk.epsonrasimulator.domain.CartesianPose
import java.util.Locale
import mx.youteachtk.epsonrasimulator.runtime.task.TaskPointConfiguration
import mx.youteachtk.epsonrasimulator.runtime.task.TaskPointDefinition

internal data class EpsonPointData(val pose: CartesianPose, val local: Int = 0, val label: String = "", val configuration: TaskPointConfiguration = TaskPointConfiguration.NATIVE_XY, val undefinedMask: Int = TaskPointDefinition.SIX_AXIS) {
    init { require(undefinedMask in 0..TaskPointDefinition.ALL_UNDEFINED) }
    val coordinatesDefined: Boolean get() = TaskPointDefinition.coordinatesDefined(undefinedMask)
    constructor(pose: CartesianPose, local: Int = 0, label: String = "", configuration: TaskPointConfiguration = TaskPointConfiguration.NATIVE_XY, coordinatesDefined: Boolean) :
        this(pose, local, label, configuration, if (coordinatesDefined) TaskPointDefinition.SIX_AXIS else TaskPointDefinition.ALL_UNDEFINED)
    fun copy(pose: CartesianPose = this.pose, local: Int = this.local, label: String = this.label, configuration: TaskPointConfiguration = this.configuration, coordinatesDefined: Boolean): EpsonPointData =
        EpsonPointData(pose, local, label, configuration, coordinatesDefined)
}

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
                append("Point${ordinal+1} {\r\n\tnNumber=$index\r\n\tsLabel=\"${point.label}\"\r\n\tsDescription=\"\"\r\n")
                append("\tnUndefined=${point.undefinedMask}\r\n")
                listOf("rX","rY","rZ","rU","rV","rW").zip(values).forEach { (name, value) -> append("\t$name=${decimal(value)}\r\n") }
                append("\trR=0.0\r\n\trS=0.0\r\n\trT=0.0\r\n\tnLocal=${point.local}\r\n")
                val flags = point.configuration
                val flagValues = mapOf("nHand" to flags.hand, "nElbow" to flags.elbow, "nWrist" to flags.wrist,
                    "nJ6Flag" to flags.j6, "nJ4Flag" to flags.j4)
                for ((name, bit) in flagBits) {
                    val value = flagValues.getValue(name)
                    if (point.undefinedMask and bit == 0) append("\t$name=${requireNotNull(value)}\r\n")
                    else require(value == null) { "Undefined flag has a defined value" }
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
        // A GUI record has 24 fields plus braces; allow 1000 records and its full header.
        require(lines.size<=26_008)
        var at=if(lines.firstOrNull()?.startsWith("ENVT0100,")==true) 1 else 0
        require(lines.getOrNull(at++)=="sVersion=\"2.0.0\"")
        val displayFields=mutableSetOf<String>()
        while(lines.getOrNull(at)?.startsWith("nNumberOfPoints=")!=true) {
            val line=requireNotNull(lines.getOrNull(at++));val split=line.indexOf('=');require(split>0)
            val key=line.substring(0,split).trim();val value=line.substring(split+1).trim()
            require(key in editorHeaderFields && displayFields.add(key))
            when(key) {
                "nDisplayMode" -> require(requireNotNull(value.toIntOrNull())>=0)
                "nNumberOfJoints" -> require(value.toIntOrNull()==6)
                else -> require(value=="True" || value=="False")
            }
        }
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
            require(undefined in 0..TaskPointDefinition.ALL_UNDEFINED)
            val common=setOf("nNumber","sLabel","sDescription","nUndefined","rX","rY","rZ","rU","rV","rW","rR","rS","rT","nLocal")
            val required=common+flagBits.filterValues {undefined and it == 0}.keys
            require(fields.keys.containsAll(required) && fields.keys.all {it in common || it in flagBits || it in editorPointFields})
            val index=integer("nNumber");require(index in 0..999 && index !in result)
            require(listOf("rR","rS","rT").all {number(it)==0.0})
            for(key in listOf("nJ1Flag","nJ2Flag")) if(key in fields) require(integer(key)==0)
            for(key in listOf("rJ1Angle","rJ4Angle")) if(key in fields) require(number(key)==0.0)
            fields["bSimVisible"]?.let {require(it=="True" || it=="False")}
            fun flag(name:String):Int? {
                val value=fields[name]?.let {requireNotNull(it.toIntOrNull())}
                if(value!=null) require(value in if(name=="nJ4Flag" || name=="nJ6Flag") 0..127 else 1..2)
                // The editor writes backing values even for undefined flags; only the mask defines them.
                return if(undefined and flagBits.getValue(name)==0) requireNotNull(value) else null
            }
            val configuration=TaskPointConfiguration(flag("nHand"),flag("nElbow"),flag("nWrist"),flag("nJ4Flag"),flag("nJ6Flag"))
            val local=integer("nLocal");require(local in 0..15)
            val label=quoted("sLabel");quoted("sDescription")
            require(label.isEmpty() || (Regex("[A-Za-z_][A-Za-z0-9_]{0,63}").matches(label) && labels.add(label.lowercase(Locale.ROOT))))
            val v=listOf("rX","rY","rZ","rU","rV","rW").map(::number)
            require(v.take(3).all {kotlin.math.abs(it)<=2000} && v.drop(3).all {kotlin.math.abs(it)<=360})
            result[index]=EpsonPointData(CartesianPose(v[0],v[1],v[2],v[5],v[4],v[3]),local,label,configuration,undefined)
        }
        require(at==lines.size)
        return result
    }

    private val flagBits = linkedMapOf("nHand" to TaskPointDefinition.HAND, "nElbow" to TaskPointDefinition.ELBOW,
        "nWrist" to TaskPointDefinition.WRIST, "nJ6Flag" to TaskPointDefinition.J6, "nJ4Flag" to TaskPointDefinition.J4)
    private val editorHeaderFields = setOf("nDisplayMode","bDisplayR","bDisplayS","bDisplayT","nNumberOfJoints")
    private val editorPointFields = setOf("nJ1Flag","nJ2Flag","rJ1Angle","rJ4Angle","bSimVisible")
}
