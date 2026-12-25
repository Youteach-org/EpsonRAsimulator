package mx.youteachtk.epsonrasimulator.runtime.data

import java.io.File
import java.io.IOException
import mx.youteachtk.epsonrasimulator.project.persistence.PrivateSnapshotFiles
import mx.youteachtk.epsonrasimulator.project.persistence.SnapshotFiles

interface PreservedVariableRepository {
    @Throws(IOException::class) fun load(projectId:String):SpelVariableStore?
    @Throws(IOException::class) fun save(projectId:String,store:SpelVariableStore)
}

/** One active project, never a cache that resurrects values after switching away and back. */
class FilePreservedVariableRepository internal constructor(private val files:SnapshotFiles):PreservedVariableRepository {
    constructor(directory:File):this(PrivateSnapshotFiles(directory))
    private val codec=SpelVariableSnapshotCodec()
    override fun load(projectId:String):SpelVariableStore? {
        SpelVariableSnapshotCodec.validateProjectId(projectId)
        return storage {files.locked {
            val name=when {files.exists(CURRENT)->CURRENT;files.exists(PREVIOUS)->PREVIOUS;else->return@locked null}
            val record=read(name)
            if(record.projectId!=projectId) null else SpelVariableStore.fromSnapshot(record.snapshot)
        }}
    }
    override fun save(projectId:String,store:SpelVariableStore) {
        SpelVariableSnapshotCodec.validateProjectId(projectId)
        require(store.lifetime==SpelVariableLifetime.PRESERVED) {"Repository accepts only Preserve variables"}
        val bytes=codec.encode(projectId,store.exportSnapshot())
        storage {files.locked {
            // Never silently overwrite corrupt committed data.
            if(files.exists(CURRENT)) read(CURRENT) else if(files.exists(PREVIOUS)) read(PREVIOUS)
            files.writeSynced(PENDING,bytes)
            val written=files.read(PENDING,SpelVariableSnapshotCodec.MAX_BYTES)
            require(bytes.contentEquals(written)) {"Pending snapshot differs from requested data"}
            codec.decode(written)
            if(files.exists(CURRENT)) {files.delete(PREVIOUS);files.move(CURRENT,PREVIOUS)}
            files.move(PENDING,CURRENT)
        }}
    }
    private fun read(name:String):SpelPreservedRecord = codec.decode(files.read(name,SpelVariableSnapshotCodec.MAX_BYTES)).also {
        require(it.snapshot.lifetime==SpelVariableLifetime.PRESERVED) {"Invalid stored lifetime"}
    }
    private fun <T> storage(block:()->T):T = try {block()} catch(e:IllegalArgumentException) {throw IOException("Invalid preserved-variable storage",e)} catch(e:SecurityException) {throw IOException("Preserved-variable storage is inaccessible",e)}
    companion object {
        private const val CURRENT="current.snapshot"
        private const val PREVIOUS="previous.snapshot"
        private const val PENDING="pending.snapshot"
    }
}
