package mx.youteachtk.epsonrasimulator.epson.protocol

import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Locale

/** Bounded controller-owned storage. Never resolves controller paths on the host filesystem.
 * Volatile for this app session; committed files survive a peer disconnect.
 */
class EpsonProjectFileStore(private val savedRepository:SavedPointRepository?=null) {
    private val files = linkedMapOf<String,ByteArray>()
    private val information = mutableMapOf<String,ByteArray>()
    private var writer: Any? = null
    private var projectName:String? = null
    private var savedProject:String? = null
    private var savedPoints:Map<String,ByteArray> = emptyMap()
    private val runtimeSavedNames=mutableSetOf<String>()
    private fun restoreSavedPoints() {
        val project=projectName ?: return
        if(savedProject!=project) {
            val restored=savedRepository?.load(project).orEmpty()
            restored.values.forEach {EpsonPointTable.parse(it)}
            savedPoints=restored;savedProject=project
        }
    }
    @Synchronized fun activeProjectName():String? = projectName
    @Synchronized fun snapshot(): Map<String,ByteArray> {restoreSavedPoints();return (savedPoints+files).mapValues { it.value.copyOf() }}
    /** SavePoints is synchronous with the runtime's continuation barrier. */
    @Synchronized internal fun savePoints(name:String,bytes:ByteArray) {
        require(writer==null) {"Project upload is active"}
        EpsonPointTable.parse(bytes)
        restoreSavedPoints()
        val next=savedPoints+(name to bytes.copyOf())
        val combined=savedPoints+files+(name to bytes)
        require(bytes.size<=MAX_FILE_BYTES && fits(combined)) {"Point storage limit exceeded"}
        val info=ByteArray(82).also {ByteBuffer.wrap(it).order(ByteOrder.LITTLE_ENDIAN).putInt(0,32).putInt(4,bytes.size)}
        savedRepository?.save(requireNotNull(projectName) {"SavePoints requires an uploaded project"},next)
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
        return ByteArray(82).also {ByteBuffer.wrap(it).order(ByteOrder.LITTLE_ENDIAN).putInt(0,32).putInt(4,bytes.size)}
    }
    @Synchronized internal fun commit(owner: Any, name: String, bytes: ByteArray, metadata: ByteArray? = null): Boolean {
        if (writer !== owner || bytes.size > MAX_FILE_BYTES) return false
        val nextProject=if(name.endsWith(".sprj",true)) name.lowercase(Locale.ROOT) else projectName
        val changesProject=nextProject!=projectName
        val restored=try {
            if(changesProject) savedRepository?.load(requireNotNull(nextProject)).orEmpty().also {data->data.values.forEach {EpsonPointTable.parse(it)}}
            else {restoreSavedPoints();savedPoints}
        } catch(_:Exception) {return false}
        val kept=if(changesProject) files-runtimeSavedNames else files
        if(!fits(restored+kept+(name to bytes))) return false
        val info=ByteArray(82)
        if (metadata != null) {
            require(metadata.size == 40)
            metadata.copyInto(info,0,0,10) // attributes, size and transfer checksum
            metadata.copyInto(info,16,16,40) // three FILETIME values; omit reserved bytes
        } else ByteBuffer.wrap(info).order(ByteOrder.LITTLE_ENDIAN).putInt(0,32)
        ByteBuffer.wrap(info).order(ByteOrder.LITTLE_ENDIAN).putInt(4,bytes.size)
        if(changesProject) {
            // Runtime-created files belong to their project, even before an app restart.
            runtimeSavedNames.forEach {files.remove(it);information.remove(it)}
            runtimeSavedNames.clear();savedPoints=restored;savedProject=nextProject
            projectName=nextProject
        }
        if(owner!==this) runtimeSavedNames.remove(name)
        files[name] = bytes.copyOf()
        information[name] = info
        return true
    }
    private fun fits(view:Map<String,ByteArray>)=view.size<=64 && view.values.sumOf {it.size.toLong()}<=4L*MAX_FILE_BYTES
    companion object { const val MAX_FILE_BYTES = 1024*1024 }
}

/** Verified native import subset: prepare, metadata, sequenced chunks, commit, release.
 * No filesystem operations, code execution or project-open success occur on upload.
 */
class EpsonFileTransferProtocol(private val node: Int, private val store: EpsonProjectFileStore) : AutoCloseable {
    private var selected: String? = null
    private var expectedSize: Int? = null
    private var staging: ByteArrayOutputStream? = null
    private var metadata: ByteArray? = null
    private var sequence = 1L
    private var closed = false
    init { require(node in 0..65535) }

    fun respond(request: EpsonFrame): EpsonFrame? {
        if (request.opcode == 0x8cL) {
            fun error(code: Long) = EpsonFrame(request.fieldA,node,0x66,code,0,
                ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(0x8c).array())
            if (closed || request.parameter != 0L || request.declaredLength !in 1..260 ||
                request.wireBody.size != maxOf(4,request.declaredLength)) return error(4660)
            val name=controllerPath(request.payload) ?: return error(4660)
            val info=store.fileInformation(name) ?: return error(1103)
            return EpsonFrame(request.fieldA,node,0x8d,0,info.size,info)
        }
        if (request.opcode == 0x161L) {
            // SpelGetProjectName: uploads are stored but no project is loaded or
            // compiled by this service. RC+ handles 1104 as no project identity.
            // This read must not discard an in-progress transfer.
            val valid=!closed && request.parameter == 0L && request.declaredLength == 0 && request.wireBody.size == 4
            return EpsonFrame(request.fieldA,node,0x66,if (valid) 1104 else 4660,0,ByteArray(4))
        }
        if (request.opcode !in setOf(0x97L,0x14L,0x15L,0x17L)) return null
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
                if (request.parameter != 1L || selected != null) return reject()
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
                if (request.parameter != 0L || request.declaredLength != 0 || buffer.size() != expectedSize ||
                    !store.commit(this,requireNotNull(selected),buffer.toByteArray(),metadata)) return reject()
                staging=null; expectedSize=null; metadata=null
                return ack()
            }
        }
        return reject()
    }
    private fun discard() { selected=null; expectedSize=null; staging=null; metadata=null; sequence=1; store.release(this) }
    override fun close() { closed=true; discard() }

    private fun controllerPath(bytes: ByteArray, allowPadding: Boolean = false): String? {
        val end=bytes.indexOf(0)
        if (end < 0 || (!allowPadding && end != bytes.lastIndex) || end > 259 ||
            bytes.take(end).any { (it.toInt() and 255) !in 32..126 }) return null
        val path=bytes.copyOf(end).toString(Charsets.US_ASCII)
        val prefix="\\Mounted Volume\\Project\\"
        if (!path.startsWith(prefix,ignoreCase=true)) return null
        val name=path.drop(prefix.length)
        if (!Regex("[A-Za-z0-9_][A-Za-z0-9_. -]{0,127}").matches(name) || ".." in name || name.endsWith('.') || name.endsWith(' ')) return null
        return name.lowercase(Locale.ROOT)
    }
}
