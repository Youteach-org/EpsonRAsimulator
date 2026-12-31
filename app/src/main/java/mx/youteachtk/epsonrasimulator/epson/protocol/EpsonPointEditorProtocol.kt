package mx.youteachtk.epsonrasimulator.epson.protocol

import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Locale

/** Owner-thread adapter for the observed native point editor queries. */
class EpsonPointEditorProtocol internal constructor(
    private val node:Int,
    private val readPoint:(Int)->EpsonPointData?={null},
    private val currentPointFile:()->String?={null},
    private val projectIdentity:()->Pair<String,String>?={null}
) : AutoCloseable {
    private var closed=false
    internal var editedFiles:Set<String> = emptySet()
        private set
    init {require(node in 0..65535)}
    fun respond(request:EpsonFrame):EpsonFrame? {
        if(request.opcode !in setOf(0x161L,0x26aL,0x271L,0x304L)) return null
        fun error(code:Long=4660)=EpsonFrame(request.fieldA,node,0x66,code,0,
            ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(request.opcode.toInt()).array())
        fun text(op:Long,value:String):EpsonFrame {
            val bytes=(value+"\u0000").toByteArray(Charsets.US_ASCII)
            return EpsonFrame(request.fieldA,node,op,0,bytes.size,bytes.copyOf(maxOf(4,bytes.size)))
        }
        if(closed || request.declaredLength<0 || request.wireBody.size!=maxOf(4,request.declaredLength)) return error()
        if(request.opcode==0x304L) {
            if(request.declaredLength !in 0..8192 || request.parameter!=request.declaredLength.toLong()) return error()
            val names=if(request.declaredLength==0) {
                if(request.wireBody.any {it!=0.toByte()}) return error()
                emptyList()
            } else {
                val bytes=request.payload
                if(bytes.last()!=0.toByte() || bytes.any {it!=0.toByte() && (it.toInt() and 255) !in 32..126}) return error()
                bytes.dropLast(1).toByteArray().toString(Charsets.US_ASCII).split('\u0000')
            }
            if(names.size>64 || names.any {!validPointFile(it)}) return error()
            // Notification only: do not mutate point memory or publish local PC edits.
            editedFiles=names.map {it.lowercase(Locale.ROOT)}.toSet()
            return EpsonFrame(request.fieldA,node,0x65,0,0,ByteArray(4))
        }
        if(request.declaredLength!=0) return error()
        if(request.opcode==0x26aL) {
            if(request.parameter!=1L) return error(7024)
            val index=ByteBuffer.wrap(request.wireBody).order(ByteOrder.LITTLE_ENDIAN).int
            if(index !in 0..999) return error(7006)
            val point=readPoint(index) ?: return error(7007)
            val pose=point.pose
            val coordinates=listOf(pose.x,pose.y,pose.z,pose.rz,pose.ry,pose.rx,0.0,0.0,0.0)
            if(coordinates.any {!it.isFinite()}) return error()
            return text(0x26b,coordinates.joinToString(",") {String.format(Locale.ROOT,"%.6f",it)})
        }
        if(request.wireBody.any {it!=0.toByte()}) return error()
        if(request.opcode==0x271L) {
            if(request.parameter !in 1L..16L) return error(7024)
            val name=if(request.parameter==1L) currentPointFile().orEmpty() else ""
            if(name.isNotEmpty() && !validPointFile(name)) return error()
            return text(0x272,name)
        }
        if(request.parameter!=0L) return error()
        val identity=projectIdentity() ?: return error(1104)
        val (name,guid)=identity
        if(name.length !in 1..128 || name.any {it.code !in 32..126} ||
            !Regex("[0-9a-fA-F]{8}(-[0-9a-fA-F]{4}){3}-[0-9a-fA-F]{12}").matches(guid)) return error()
        return text(0x162,name+"\u0000"+guid)
    }
    override fun close() {closed=true;editedFiles=emptySet()}
    private fun validPointFile(name:String)=name.length<=128 &&
        Regex("[A-Za-z0-9_+\\-][A-Za-z0-9_. +\\-]*\\.pts",RegexOption.IGNORE_CASE).matches(name) && ".." !in name
}
