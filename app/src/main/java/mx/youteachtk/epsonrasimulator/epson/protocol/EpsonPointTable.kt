package mx.youteachtk.epsonrasimulator.epson.protocol

import mx.youteachtk.epsonrasimulator.domain.CartesianPose
import java.util.Locale
import mx.youteachtk.epsonrasimulator.runtime.task.TaskPointConfiguration

internal data class EpsonPointData(val pose: CartesianPose, val local: Int = 0, val label: String = "", val configuration: TaskPointConfiguration = TaskPointConfiguration.NATIVE_XY)

/** Bounded native 2.0.0 point data. Never evaluates file contents or host paths. */
internal object EpsonPointTable {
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
            require(fields.keys==setOf("nNumber","sLabel","sDescription","nUndefined","rX","rY","rZ","rU","rV","rW","rR","rS","rT","nLocal","nHand","nElbow","nWrist","nJ6Flag","nJ4Flag"))
            fun integer(k:String)=requireNotNull(fields.getValue(k).toIntOrNull())
            fun number(k:String)=requireNotNull(fields.getValue(k).toDoubleOrNull()).also {require(it.isFinite())}
            fun quoted(k:String):String {val s=fields.getValue(k); require(s.length in 2..258 && s.first()=='"' && s.last()=='"');return s.substring(1,s.length-1).also {require('"' !in it)}}
            val index=integer("nNumber");require(index in 0..999 && index !in result)
            require(integer("nUndefined")==448)
            require(listOf("rR","rS","rT").all {number(it)==0.0})
            val configuration=TaskPointConfiguration(integer("nHand"),integer("nElbow"),integer("nWrist"),integer("nJ4Flag"),integer("nJ6Flag"))
            require(integer("nJ6Flag")==0 && integer("nJ4Flag")==0)
            val local=integer("nLocal");require(local in 0..15)
            val label=quoted("sLabel");quoted("sDescription")
            require(label.isEmpty() || (Regex("[A-Za-z_][A-Za-z0-9_]{0,63}").matches(label) && !Regex("P[0-9]+",RegexOption.IGNORE_CASE).matches(label) && labels.add(label.lowercase(Locale.ROOT))))
            val v=listOf("rX","rY","rZ","rU","rV","rW").map(::number)
            require(v.take(3).all {kotlin.math.abs(it)<=2000} && v.drop(3).all {kotlin.math.abs(it)<=360})
            result[index]=EpsonPointData(CartesianPose(v[0],v[1],v[2],v[5],v[4],v[3]),local,label,configuration)
        }
        require(at==lines.size)
        return result
    }
}
