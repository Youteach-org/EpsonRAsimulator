package mx.youteachtk.epsonrasimulator.epson.protocol

import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.text.ParsePosition
import java.util.Locale

/** Bounded controller-owned storage. Never resolves controller paths on the host filesystem.
 * Volatile for this app session; committed files survive a peer disconnect.
 */
class EpsonProjectFileStore(private val savedRepository:SavedPointRepository?=null) {
    private val files = linkedMapOf<String,ByteArray>()
    private val information = mutableMapOf<String,ByteArray>()
    private var writer: Any? = null
    private var projectName:String? = null
    private var projectIdentity:String? = null
    private var projectGeneration=0L
    private var savedProject:String? = null
    private var savedPoints:Map<String,ByteArray> = emptyMap()
    private val runtimeSavedNames=mutableSetOf<String>()
    private fun restoreSavedPoints() {
        val project=projectIdentity ?: return
        if(savedProject!=project) {
            val restored=savedRepository?.load(project).orEmpty()
            restored.values.forEach {EpsonPointTable.parse(it)}
            savedPoints=restored;savedProject=project
        }
    }
    @Synchronized fun activeProjectName():String? = projectName
    @Synchronized fun activeProjectIdentity():String? = projectIdentity
    @Synchronized fun activeProjectGeneration():Long = projectGeneration
    @Synchronized fun snapshot(): Map<String,ByteArray> {restoreSavedPoints();return (savedPoints+files).mapValues { it.value.copyOf() }}
    @Synchronized internal fun fileNames():List<String> {
        restoreSavedPoints()
        return (savedPoints.keys+files.keys).sorted()
    }
    /** SavePoints is synchronous with the runtime's continuation barrier. */
    @Synchronized internal fun savePoints(name:String,bytes:ByteArray) {
        require(writer==null) {"Project upload is active"}
        EpsonPointTable.parse(bytes)
        restoreSavedPoints()
        val next=savedPoints+(name to bytes.copyOf())
        val combined=savedPoints+files+(name to bytes)
        require(bytes.size<=MAX_FILE_BYTES && fits(combined)) {"Point storage limit exceeded"}
        val info=pointInformation(bytes)
        savedRepository?.save(requireNotNull(projectIdentity) {"SavePoints requires an uploaded project"},next)
        savedPoints=next
        files[name]=bytes.copyOf();information[name]=info;runtimeSavedNames.add(name)
    }
    @Synchronized internal fun acquire(owner: Any): Boolean {
        if (writer != null && writer !== owner) return false
        writer = owner
        return true
    }
    @Synchronized internal fun release(owner: Any) { if (writer === owner) writer = null }
    @Synchronized internal fun fileInformation(name: String): ByteArray? {
        information[name]?.let {return it.copyOf()}
        restoreSavedPoints()
        val bytes=savedPoints[name] ?: return null
        return pointInformation(bytes)
    }
    /** One immutable read view; a later upload/save cannot mix its bytes and metadata. */
    @Synchronized internal fun downloadSnapshot(name:String):Triple<ByteArray,ByteArray,String?>? {
        restoreSavedPoints()
        val bytes=files[name] ?: savedPoints[name] ?: return null
        return Triple(bytes.copyOf(),requireNotNull(fileInformation(name)),projectIdentity)
    }
    @Synchronized internal fun commit(owner: Any, name: String, bytes: ByteArray, metadata: ByteArray? = null,
        persistPoints:Boolean=true): Boolean {
        if (writer !== owner || bytes.size > MAX_FILE_BYTES) return false
        val nextProject=if(name.endsWith(".sprj",true)) name.lowercase(Locale.ROOT) else projectName
        val nextIdentity=if(name.endsWith(".sprj",true)) identityFor(name,bytes) else projectIdentity
        val changesProject=nextIdentity!=projectIdentity
        val restored=try {
            if(changesProject) savedRepository?.load(requireNotNull(nextIdentity)).orEmpty().also {data->data.values.forEach {EpsonPointTable.parse(it)}}
            else {restoreSavedPoints();savedPoints}
        } catch(_:Exception) {return false}
        val replacesProject=changesProject && projectIdentity!=null
        val kept=if(replacesProject) emptyMap() else if(changesProject) files-runtimeSavedNames else files
        if(!fits(restored+kept+(name to bytes))) return false
        val info=ByteArray(82)
        if (metadata != null) {
            require(metadata.size == 40)
            metadata.copyInto(info,0,0,10) // attributes, size and transfer checksum
            metadata.copyInto(info,16,16,40) // three FILETIME values; omit reserved bytes
        } else ByteBuffer.wrap(info).order(ByteOrder.LITTLE_ENDIAN).putInt(0,32)
        ByteBuffer.wrap(info).order(ByteOrder.LITTLE_ENDIAN).putInt(4,bytes.size)
        val persisted=if(persistPoints && name.endsWith(".pts",true) && nextIdentity!=null && savedRepository!=null) {
            try {
                EpsonPointTable.parse(bytes)
                (restored+(name to bytes.copyOf())).also {savedRepository.save(nextIdentity,it)}
            } catch(_:java.io.IOException) {return false} catch(_:IllegalArgumentException) {return false}
        } else null
        if(changesProject) {
            // Runtime-created files belong to their project, even before an app restart.
            runtimeSavedNames.forEach {files.remove(it);information.remove(it)}
            if(replacesProject) {files.clear();information.clear()}
            runtimeSavedNames.clear();savedPoints=restored;savedProject=nextIdentity
            projectName=nextProject;projectIdentity=nextIdentity;projectGeneration++
        }
        if(persisted!=null) {savedPoints=persisted;savedProject=nextIdentity}
        if(owner!==this) runtimeSavedNames.remove(name)
        files[name] = bytes.copyOf()
        information[name] = info
        return true
    }
    private fun fits(view:Map<String,ByteArray>)=view.size<=64 && view.values.sumOf {it.size.toLong()}<=4L*MAX_FILE_BYTES
    private fun pointInformation(bytes:ByteArray):ByteArray {
        val prefix="ENVT0100,LM:"
        val modified=run {
            val head=bytes.copyOf(minOf(96,bytes.size)).toString(Charsets.US_ASCII)
            if(head.startsWith(prefix) && head.length>=prefix.length+23) {
                val stamp=head.substring(prefix.length,prefix.length+23)
                val position=ParsePosition(0)
                EpsonPointFileEnvelope.timestampFormat().parse(stamp,position)?.time
                    ?.takeIf {position.index==stamp.length && it>=-11644473600000L}
            } else null
        }
        val fileTime=((modified ?: System.currentTimeMillis())+11644473600000L)*10000L
        return ByteArray(82).also {bytesOut->
            val fields=ByteBuffer.wrap(bytesOut).order(ByteOrder.LITTLE_ENDIAN)
            fields.putInt(0,32).putInt(4,bytes.size)
            for(offset in listOf(16,24,32)) fields.putLong(offset,fileTime)
        }
    }
    private fun identityFor(name:String,bytes:ByteArray):String {
        val canonical=name.lowercase(Locale.ROOT)
        val guid=Regex("(?m)^\\s*sGUID=\"([0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12})\"\\s*$")
            .find(bytes.toString(Charsets.US_ASCII))?.groupValues?.get(1)?.lowercase(Locale.ROOT)
        // GUID projects deliberately do not adopt filename-only legacy snapshots.
        return if(guid==null) canonical else "$canonical#$guid"
    }
    companion object { const val MAX_FILE_BYTES = 1024*1024 }
}

/** Verified native import subset: prepare, metadata, sequenced chunks, commit, release.
 * No filesystem operations, code execution or project-open success occur on upload.
 */
class EpsonFileTransferProtocol(
    private val node: Int,
    private val store: EpsonProjectFileStore,
    private val beforePointCommit:(String,ByteArray)->Boolean={_,_->true},
    private val pointCommitted:(String,ByteArray)->Unit={_,_->},
    private val persistPointCommit:()->Boolean={true}
) : AutoCloseable {
    private var selected: String? = null
    private var expectedSize: Int? = null
    private var staging: ByteArrayOutputStream? = null
    private var metadata: ByteArray? = null
    private var sequence = 1L
    private var downloadPrepared=false
    private var download:ByteArray?=null
    private var downloadComplete=false
    private var readOffset=0
    private var readSequence=1L
    private var downloadProjectIdentity:String?=null
    private var downloadProjectGeneration=-1L
    private var closed = false
    init { require(node in 0..65535) }

    fun respond(request: EpsonFrame): EpsonFrame? {
        if(request.opcode==0x236L) {
            fun error()=EpsonFrame(request.fieldA,node,0x66,4660,0,
                ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(0x236).array())
            val prefix="\\Mounted Volume\\Project\\"
            if(closed || request.parameter!=1L || request.declaredLength !in prefix.length+3..prefix.length+130 ||
                request.wireBody.size!=maxOf(4,request.declaredLength)) return error()
            val bytes=request.payload
            val separator=bytes.indexOf(0)
            if(separator!=prefix.length || bytes.last()!=0.toByte() ||
                !bytes.copyOfRange(0,separator).toString(Charsets.US_ASCII).equals(prefix,ignoreCase=true)) return error()
            val filterBytes=bytes.copyOfRange(separator+1,bytes.lastIndex)
            if(filterBytes.any {(it.toInt() and 255) !in 32..126}) return error()
            val filter=filterBytes.toString(Charsets.US_ASCII).lowercase(Locale.ROOT)
            if(!Regex("[A-Za-z0-9_. +*\\-]{1,128}").matches(filter) || ".." in filter) return error()
            val names=try {store.fileNames().filter {matchesFileFilter(it.lowercase(Locale.ROOT),filter)}}
                catch(_:java.io.IOException) {return error()} catch(_:IllegalArgumentException) {return error()}
            // Native SpelEnumFiles: count in parameter, consecutive NUL-terminated names.
            val body=names.joinToString("") {"$it\u0000"}.toByteArray(Charsets.US_ASCII)
            return EpsonFrame(request.fieldA,node,0x237,names.size.toLong(),body.size,body.copyOf(maxOf(4,body.size)))
        }
        if (request.opcode == 0x8cL) {
            fun error(code: Long) = EpsonFrame(request.fieldA,node,0x66,code,0,
                ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(0x8c).array())
            if (closed || request.parameter != 0L || request.declaredLength !in 1..260 ||
                request.wireBody.size != maxOf(4,request.declaredLength)) return error(4660)
            val name=controllerPath(request.payload) ?: return error(4660)
            val info=store.fileInformation(name) ?: return error(1103)
            return EpsonFrame(request.fieldA,node,0x8d,0,info.size,info)
        }
        if (request.opcode !in setOf(0x97L,0x14L,0x15L,0x17L,0x18L,0x1aL,0x1cL)) return null
        fun reply(op: Long, parameter: Long = 0, body: ByteArray = ByteArray(4)) =
            EpsonFrame(request.fieldA,node,op,parameter,0,body)
        fun reject(): EpsonFrame { discard(); return reply(0x66,4660) }
        fun ack() = reply(0x65,body=ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(request.opcode.toInt()).array())
        if (closed || request.declaredLength < 0 || request.wireBody.size != maxOf(4,request.declaredLength)) return reject()
        when (request.opcode) {
            0x97L -> {
                if (request.parameter == 5L && request.declaredLength == 0 && staging == null) {
                    discard(); return reply(0x98)
                }
                if(selected!=null || downloadPrepared) return reject()
                if(request.parameter==2L) {
                    // Native sends a PC destination path here. It is opaque to this
                    // controller: validate its bounded string shape, never resolve it.
                    val bytes=request.payload
                    if(bytes.size !in 2..260 || bytes.last()!=0.toByte() ||
                        bytes.dropLast(1).any {(it.toInt() and 255) !in 32..126}) return reject()
                    downloadPrepared=true;downloadProjectIdentity=store.activeProjectIdentity()
                    downloadProjectGeneration=store.activeProjectGeneration()
                    return reply(0x98)
                }
                // RC+ Save All uses 0x10001; ordinary project imports use 1.
                // Both retain the same path validation and exclusive upload ownership.
                if (request.parameter !in setOf(1L,0x10001L)) return reject()
                val name = controllerPath(request.payload) ?: return reject()
                if (!store.acquire(this)) return reject()
                selected=name
                return reply(0x98)
            }
            0x14L -> {
                if (selected == null || staging != null || request.parameter != 0L || request.declaredLength != 300) return reject()
                val bytes=request.payload
                val size=ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).getInt(4)
                val name=controllerPath(bytes.copyOfRange(40,300),allowPadding=true) ?: return reject()
                if (name != selected || size !in 0..EpsonProjectFileStore.MAX_FILE_BYTES) return reject()
                metadata=bytes.copyOf(40)
                expectedSize=size; staging=ByteArrayOutputStream(minOf(size,65520)); sequence=1
                return ack()
            }
            0x15L -> {
                val buffer=staging ?: return reject()
                val size=request.declaredLength
                if (size !in 1..65520 || request.parameter != (sequence shl 16)+size ||
                    buffer.size()+size > requireNotNull(expectedSize)) return reject()
                buffer.write(request.payload); sequence++
                return reply(0x16,request.parameter)
            }
            0x17L -> {
                val buffer=staging ?: return reject()
                if (request.parameter != 0L || request.declaredLength != 0 || buffer.size() != expectedSize) return reject()
                val name=requireNotNull(selected)
                val bytes=buffer.toByteArray()
                val pointFile=name.endsWith(".pts")
                if(pointFile && !beforePointCommit(name,bytes.copyOf())) return reject()
                if(!store.commit(this,name,bytes,metadata,persistPoints=!pointFile || persistPointCommit())) return reject()
                if(pointFile) pointCommitted(name,bytes.copyOf())
                staging=null; expectedSize=null; metadata=null
                return ack()
            }
            0x18L -> {
                if(!downloadPrepared || download!=null || downloadComplete || request.parameter!=0L || request.declaredLength !in 1..260 ||
                    (downloadProjectIdentity!=store.activeProjectIdentity() || downloadProjectGeneration!=store.activeProjectGeneration())) return reject()
                val name=controllerPath(request.payload) ?: return reject()
                val snapshot=try {store.downloadSnapshot(name)} catch(_:java.io.IOException) {return reject()} catch(_:IllegalArgumentException) {return reject()}
                if(snapshot==null) {discard();return reply(0x66,1103,ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(0x18).array())}
                if(snapshot.third!=downloadProjectIdentity) return reject()
                download=snapshot.first;readOffset=0;readSequence=1
                val info=ByteArray(300)
                snapshot.second.copyInto(info,0,0,10)
                snapshot.second.copyInto(info,16,16,40)
                // Native ExportFile verifies a non-cryptographic word XOR across
                // the exact snapshot bytes, independently of uploaded metadata.
                var checksum=0
                val content=snapshot.first
                for(index in content.indices step 2) {
                    val low=content[index].toInt() and 255
                    val high=if(index+1<content.size) (content[index+1].toInt() and 255) shl 8 else 0
                    checksum=checksum xor (low or high)
                }
                ByteBuffer.wrap(info).order(ByteOrder.LITTLE_ENDIAN).putInt(4,content.size).putShort(8,checksum.toShort())
                return EpsonFrame(request.fieldA,node,0x19,0,info.size,info)
            }
            0x1aL -> {
                val bytes=download ?: return reject()
                val count=(request.parameter and 0xffff).toInt()
                if((downloadProjectIdentity!=store.activeProjectIdentity() || downloadProjectGeneration!=store.activeProjectGeneration()) || request.declaredLength!=0 || request.wireBody.any {it!=0.toByte()} ||
                    request.parameter ushr 16!=readSequence || count !in 1..65519 || count>bytes.size-readOffset) return reject()
                val block=bytes.copyOfRange(readOffset,readOffset+count)
                readOffset+=count;readSequence++
                return EpsonFrame(request.fieldA,node,0x1b,request.parameter,count,block.copyOf(maxOf(4,count)))
            }
            0x1cL -> {
                val bytes=download ?: return reject()
                if((downloadProjectIdentity!=store.activeProjectIdentity() || downloadProjectGeneration!=store.activeProjectGeneration()) || request.parameter!=1L || request.declaredLength!=0 || request.wireBody.any {it!=0.toByte()} || readOffset!=bytes.size) return reject()
                download=null;downloadComplete=true
                return reply(0x65)
            }
        }
        return reject()
    }
    private fun discard() {
        selected=null; expectedSize=null; staging=null; metadata=null; sequence=1
        downloadPrepared=false;download=null;downloadComplete=false;readOffset=0;readSequence=1;downloadProjectIdentity=null;downloadProjectGeneration=-1L
        store.release(this)
    }
    override fun close() { closed=true; discard() }

    private fun matchesFileFilter(name:String,filter:String):Boolean {
        val pattern=if(filter=="*.*") "*" else filter
        var index=0;var at=0;var star=-1;var retry=0
        while(index<name.length) {
            when {
                at<pattern.length && pattern[at]==name[index] -> {index++;at++}
                at<pattern.length && pattern[at]=='*' -> {star=at++;retry=index}
                star>=0 -> {at=star+1;index=++retry}
                else -> return false
            }
        }
        while(at<pattern.length && pattern[at]=='*') at++
        return at==pattern.length
    }

    private fun controllerPath(bytes: ByteArray, allowPadding: Boolean = false): String? {
        val end=bytes.indexOf(0)
        if (end < 0 || (!allowPadding && end != bytes.lastIndex) || end > 259 ||
            bytes.take(end).any { (it.toInt() and 255) !in 32..126 }) return null
        val path=bytes.copyOf(end).toString(Charsets.US_ASCII)
        val prefix="\\Mounted Volume\\Project\\"
        if (!path.startsWith(prefix,ignoreCase=true)) return null
        val name=path.drop(prefix.length)
        if (!Regex("[A-Za-z0-9_+\\-][A-Za-z0-9_. +\\-]{0,127}").matches(name) || ".." in name || name.endsWith('.') || name.endsWith(' ')) return null
        return name.lowercase(Locale.ROOT)
    }
}
