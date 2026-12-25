package mx.youteachtk.epsonrasimulator.runtime.data

import java.io.*
import java.math.BigInteger
import java.util.zip.CRC32

/** Versioned, bounded numeric snapshot. CRC detects accidental corruption, not hostile modification. */
class SpelVariableSnapshotCodec {
    fun encode(projectId:String,snapshot:SpelVariableSnapshot):ByteArray {
        validateProjectId(projectId)
        SpelVariableStore.fromSnapshot(snapshot)
        val payload=ByteArrayOutputStream()
        DataOutputStream(payload).use {out->
            out.writeUTF(projectId);out.writeUTF(snapshot.lifetime.name);out.writeInt(snapshot.entries.size)
            for(entry in snapshot.entries) {
                out.writeUTF(entry.name);out.writeUTF(entry.type.name);out.writeByte(entry.upperBounds.size)
                entry.upperBounds.forEach(out::writeInt);out.writeInt(entry.values.size)
                for(value in entry.values) when(value) {
                    is SpelValue.Whole -> out.writeUTF(value.value.toString())
                    is SpelValue.Number -> out.writeDouble(value.value)
                    else -> throw IllegalArgumentException("Only numeric snapshots are supported")
                }
            }
        }
        val body=payload.toByteArray();require(body.size<=MAX_BYTES-20)
        val result=ByteArrayOutputStream()
        DataOutputStream(result).use {out->out.writeInt(MAGIC);out.writeInt(1);out.writeInt(body.size);out.write(body);out.writeLong(CRC32().apply {update(body)}.value)}
        return result.toByteArray()
    }
    fun decode(bytes:ByteArray):SpelPreservedRecord {
        require(bytes.size in 20..MAX_BYTES) {"Invalid snapshot size"}
        try {
            val input=DataInputStream(ByteArrayInputStream(bytes))
            require(input.readInt()==MAGIC && input.readInt()==1) {"Unsupported snapshot format"}
            val size=input.readInt();require(size==bytes.size-20)
            val body=ByteArray(size);input.readFully(body)
            require(CRC32().apply {update(body)}.value==input.readLong()) {"Snapshot checksum mismatch"}
            val data=DataInputStream(ByteArrayInputStream(body))
            fun text(max:Int):String {
                val length=data.readUnsignedShort();require(length in 1..max)
                val chars=ByteArray(length);data.readFully(chars);require(chars.all {it.toInt() in 1..127})
                return chars.toString(Charsets.US_ASCII)
            }
            val project=text(128);validateProjectId(project)
            val lifetime=SpelVariableLifetime.valueOf(text(16))
            val count=data.readInt();require(count in 0..lifetime.numericLimit)
            var cells=0
            val entries=List(count) {
                val name=text(32);val type=SpelVariableType.valueOf(text(16))
                require(type!=SpelVariableType.STRING && type!=SpelVariableType.BOOLEAN)
                val rank=data.readUnsignedByte();require(rank<=3)
                val bounds=List(rank) {data.readInt().also {require(it in 0 until Int.MAX_VALUE)}}
                var expected=1
                bounds.forEach {upper->require(expected<=lifetime.numericLimit/(upper+1));expected*=upper+1}
                val length=data.readInt();require(length==expected && length<=lifetime.numericLimit-cells);cells+=length
                val values=List(length) {
                    if(type==SpelVariableType.REAL || type==SpelVariableType.DOUBLE) SpelValue.Number(data.readDouble())
                    else SpelValue.Whole(BigInteger(text(21)))
                }
                SpelVariableSnapshotEntry(name,type,bounds,values)
            }
            require(data.available()==0) {"Trailing snapshot bytes"}
            val snapshot=SpelVariableSnapshot(lifetime,entries)
            SpelVariableStore.fromSnapshot(snapshot)
            return SpelPreservedRecord(project,snapshot)
        } catch(e:IOException) {throw IllegalArgumentException("Truncated snapshot",e)}
    }
    companion object {
        const val MAX_BYTES=16*1024*1024
        private const val MAGIC=0x5350454c
        internal fun validateProjectId(value:String) {require(value.length in 1..128 && value.all {it.code in 33..126}) {"Invalid project identity"}}
    }
}
