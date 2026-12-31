package mx.youteachtk.epsonrasimulator.epson.protocol

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.util.Locale
import mx.youteachtk.epsonrasimulator.project.persistence.PrivateSnapshotFiles
import mx.youteachtk.epsonrasimulator.project.persistence.SnapshotFiles

interface SavedPointRepository {
    @Throws(IOException::class) fun load(project: String): Map<String, ByteArray>
    @Throws(IOException::class) fun save(project: String, files: Map<String, ByteArray>)
}

/** Complete project snapshots in private storage; logical point names never become host paths. */
class EpsonSavedPointRepository internal constructor(private val storage: (String) -> SnapshotFiles) : SavedPointRepository {
    constructor(directory: File) : this({ slot ->
        val parent = directory.canonicalFile
        val child = File(parent, slot)
        if (child.canonicalFile.parentFile != parent) throw IOException("Saved-point slot escapes private directory")
        PrivateSnapshotFiles(child)
    })

    override fun load(project: String): Map<String, ByteArray> {
        validateProject(project)
        return access {
            val files = storage(projectSlot(project))
            files.locked {
                val committed = when {
                    files.exists(CURRENT) -> CURRENT
                    files.exists(PREVIOUS) -> PREVIOUS
                    else -> return@locked emptyMap()
                }
                decode(project, files.read(committed, MAX_SNAPSHOT_BYTES))
            }
        }
    }

    override fun save(project: String, files: Map<String, ByteArray>) {
        validateProject(project)
        // Capture and validate every entry before touching a committed generation.
        val bytes = encode(project, files)
        access {
            val disk = storage(projectSlot(project))
            disk.locked {
                val committed = when {
                    disk.exists(CURRENT) -> CURRENT
                    disk.exists(PREVIOUS) -> PREVIOUS
                    else -> null
                }
                if (committed != null) decode(project, disk.read(committed, MAX_SNAPSHOT_BYTES))
                disk.writeSynced(PENDING, bytes)
                val written = disk.read(PENDING, MAX_SNAPSHOT_BYTES)
                require(bytes.contentEquals(written)) { "Saved-point pending snapshot differs from captured data" }
                decode(project, written)
                if (disk.exists(CURRENT)) {
                    disk.delete(PREVIOUS)
                    disk.move(CURRENT, PREVIOUS)
                }
                disk.move(PENDING, CURRENT)
            }
        }
    }

    private fun encode(project: String, files: Map<String, ByteArray>): ByteArray {
        require(files.size <= MAX_FILES) { "Too many saved point files" }
        val captured = sortedMapOf<String, ByteArray>()
        var total = 0L
        files.forEach { (name, bytes) ->
            val canonical = logicalName(name)
            require(bytes.size <= MAX_FILE_BYTES) { "Saved point file exceeds size limit" }
            total += bytes.size
            require(total <= MAX_TOTAL_BYTES) { "Saved point files exceed aggregate size limit" }
            require(canonical !in captured) { "Duplicate saved point filename" }
            captured[canonical] = bytes.copyOf()
        }
        val buffer = ByteArrayOutputStream()
        DataOutputStream(buffer).use { output ->
            output.writeInt(MAGIC)
            output.writeInt(VERSION)
            output.writeUTF(project)
            output.writeInt(captured.size)
            captured.forEach { (name, bytes) ->
                output.writeUTF(name)
                output.writeInt(bytes.size)
                output.write(bytes)
            }
        }
        val payload = buffer.toByteArray()
        return (payload + digest(payload)).also { require(it.size <= MAX_SNAPSHOT_BYTES) }
    }

    private fun decode(project: String, bytes: ByteArray): Map<String, ByteArray> {
        require(bytes.size in 46..MAX_SNAPSHOT_BYTES) { "Invalid saved-point snapshot size" }
        val payload = bytes.copyOf(bytes.size - DIGEST_BYTES)
        require(MessageDigest.isEqual(digest(payload), bytes.copyOfRange(payload.size, bytes.size))) {
            "Saved-point snapshot checksum mismatch"
        }
        return DataInputStream(ByteArrayInputStream(payload)).use { input ->
            require(input.readInt() == MAGIC && input.readInt() == VERSION) { "Unsupported saved-point snapshot" }
            require(input.readUTF() == project) { "Saved-point project mismatch" }
            val count = input.readInt()
            require(count in 0..MAX_FILES) { "Invalid saved-point file count" }
            val result = linkedMapOf<String, ByteArray>()
            var total = 0L
            repeat(count) {
                val name = input.readUTF()
                require(name == logicalName(name) && name !in result) { "Invalid stored point filename" }
                val size = input.readInt()
                require(size in 0..MAX_FILE_BYTES) { "Invalid saved point file size" }
                total += size
                require(total <= MAX_TOTAL_BYTES && size <= input.available()) { "Invalid saved point aggregate size" }
                result[name] = ByteArray(size).also(input::readFully)
            }
            require(input.available() == 0) { "Unexpected saved-point snapshot data" }
            result
        }
    }

    private fun <T> access(block: () -> T): T = try {
        block()
    } catch (failure: IllegalArgumentException) {
        throw IOException("Invalid saved-point storage", failure)
    } catch (failure: SecurityException) {
        throw IOException("Saved-point storage is inaccessible", failure)
    }

    companion object {
        const val MAX_FILES = 64
        const val MAX_FILE_BYTES = 1_048_576
        const val MAX_TOTAL_BYTES = 4 * MAX_FILE_BYTES
        private const val MAX_SNAPSHOT_BYTES = MAX_TOTAL_BYTES + 16_384
        private const val MAGIC = 0x45535054
        private const val VERSION = 1
        private const val DIGEST_BYTES = 32
        private const val CURRENT = "current.snapshot"
        private const val PREVIOUS = "previous.snapshot"
        private const val PENDING = "pending.snapshot"

        fun logicalName(name: String): String {
            require(Regex("[A-Za-z0-9_+-][A-Za-z0-9_. +-]{0,127}").matches(name) &&
                ".." !in name && !name.endsWith('.') && !name.endsWith(' ') && name.endsWith(".pts", true)) {
                "Invalid saved point filename"
            }
            return name.lowercase(Locale.ROOT)
        }

        private fun validateProject(project: String) {
            require(project.length in 1..165 && project.isNotBlank() && project.all { it.code in 32..126 }) {
                "Invalid saved-point project identity"
            }
        }

        private fun digest(bytes: ByteArray) = MessageDigest.getInstance("SHA-256").digest(bytes)
        private fun projectSlot(project: String) = digest(project.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(Locale.ROOT, it.toInt() and 255) }
    }
}
