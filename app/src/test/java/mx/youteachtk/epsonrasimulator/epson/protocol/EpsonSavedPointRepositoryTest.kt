package mx.youteachtk.epsonrasimulator.epson.protocol

import java.io.File
import java.io.IOException
import mx.youteachtk.epsonrasimulator.domain.CartesianPose
import mx.youteachtk.epsonrasimulator.project.persistence.PrivateSnapshotFiles
import mx.youteachtk.epsonrasimulator.project.persistence.SnapshotFiles
import mx.youteachtk.epsonrasimulator.runtime.task.TaskPointConfiguration
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class EpsonSavedPointRepositoryTest {
    @get:Rule val temporary = TemporaryFolder()
    private fun bytes(value: String) = value.toByteArray(Charsets.US_ASCII)
    private fun assertFiles(expected: Map<String, ByteArray>, actual: Map<String, ByteArray>) {
        assertEquals(expected.keys, actual.keys)
        expected.forEach { (name, content) -> assertArrayEquals(content, actual.getValue(name)) }
    }

    @Test fun projectSnapshotsSurviveReopenAndNeverMixProjectsOrRetainRemovedFiles() {
        val directory = temporary.newFolder()
        val repository: SavedPointRepository = EpsonSavedPointRepository(directory)
        assertTrue(repository.load("demo.sprj").isEmpty())
        repository.save("demo.sprj", mapOf("Robot1.PTS" to bytes("first"), "other.pts" to bytes("second")))
        repository.save("another.sprj", mapOf("robot1.pts" to bytes("unrelated")))
        assertFiles(mapOf("robot1.pts" to bytes("first"), "other.pts" to bytes("second")),
            EpsonSavedPointRepository(directory).load("demo.sprj"))
        repository.save("demo.sprj", mapOf("other+v2.pts" to bytes("replacement")))
        assertFiles(mapOf("other+v2.pts" to bytes("replacement")), repository.load("demo.sprj"))
        assertFiles(mapOf("robot1.pts" to bytes("unrelated")), repository.load("another.sprj"))
        repository.save("demo.sprj", emptyMap())
        assertTrue(EpsonSavedPointRepository(directory).load("demo.sprj").isEmpty())
        assertTrue(directory.listFiles()!!.all { it.isDirectory && it.name.matches(Regex("[0-9a-f]{64}")) })
    }

    @Test fun snapshotsNeverRetainOrExposeMutableCallerArrays() {
        val repository = EpsonSavedPointRepository(temporary.newFolder())
        val content = bytes("saved")
        val input = linkedMapOf("part.pts" to content)
        repository.save("demo", input)
        content[0] = 0
        input.clear()
        val loaded = repository.load("demo")
        assertArrayEquals(bytes("saved"), loaded.getValue("part.pts"))
        loaded.getValue("part.pts")[0] = 0
        assertArrayEquals(bytes("saved"), repository.load("demo").getValue("part.pts"))
    }

    @Test fun maximumNativeFilenameAndGuidIdentityRetainsItsOwnDurableSnapshot() {
        val repository=EpsonSavedPointRepository(temporary.newFolder())
        val identity="p".repeat(123)+".sprj#00000000-0000-0000-0000-000000000001"
        assertEquals(165,identity.length)
        repository.save(identity,mapOf("route.pts" to bytes("first")))
        assertFiles(mapOf("route.pts" to bytes("first")),repository.load(identity))
        assertTrue(repository.load(identity.dropLast(1)+"2").isEmpty())
    }

    @Test fun unsafeNamesCaseCollisionsAndOversizedSnapshotsLeaveCommittedFilesIntact() {
        val repository = EpsonSavedPointRepository(temporary.newFolder())
        val previous = mapOf("good.pts" to bytes("old"))
        repository.save("demo", previous)
        for (name in listOf("../bad.pts", "a/b.pts", "a\\b.pts", "C:bad.pts", "bad..pts",
            "bad.pts ", ".pts", "program.prg", "bad\n.pts", "x".repeat(129) + ".pts")) {
            assertThrows(IllegalArgumentException::class.java) { repository.save("demo", mapOf(name to bytes("bad"))) }
        }
        val invalid = listOf(
            mapOf("same.pts" to byteArrayOf(1), "SAME.PTS" to byteArrayOf(2)),
            (0..64).associate { "point$it.pts" to byteArrayOf(0) },
            mapOf("huge.pts" to ByteArray(1_048_577)),
            (0..4).associate { "point$it.pts" to ByteArray(1_048_576) })
        invalid.forEach { files -> assertThrows(IllegalArgumentException::class.java) { repository.save("demo", files) } }
        assertFiles(previous, repository.load("demo"))
    }

    @Test fun exactFileAndAggregateLimitsAreAccepted() {
        val repository = EpsonSavedPointRepository(temporary.newFolder())
        val full = (0..3).associate { "point$it.pts" to ByteArray(1_048_576) { it.toByte() } }
        repository.save("demo", full)
        assertFiles(full, repository.load("demo"))
        val many = (0..63).associate { "point$it.pts" to byteArrayOf(it.toByte()) }
        repository.save("demo", many)
        assertFiles(many, repository.load("demo"))
    }

    private class FaultFiles(private val delegate: SnapshotFiles, private val boundary: Int,
                             private val after: Boolean) : SnapshotFiles by delegate {
        private var operation = 0
        private fun change(block: () -> Unit) {
            operation++
            if (operation == boundary && !after) throw IOException("Injected failure")
            block()
            if (operation == boundary && after) throw IOException("Injected failure")
        }
        override fun writeSynced(name: String, bytes: ByteArray) = change { delegate.writeSynced(name, bytes) }
        override fun delete(name: String) = change { delegate.delete(name) }
        override fun move(from: String, to: String) = change { delegate.move(from, to) }
    }

    @Test fun interruptedPublicationAlwaysLeavesACompleteOldOrNewSnapshot() {
        for (after in listOf(false, true)) for (boundary in 1..4) {
            val directory = temporary.newFolder()
            val repository = EpsonSavedPointRepository(directory)
            repository.save("demo", mapOf("part.pts" to bytes("first")))
            val old = mapOf("part.pts" to bytes("second"), "other.pts" to bytes("old"))
            val next = mapOf("part.pts" to bytes("third"), "new.pts" to bytes("new"))
            repository.save("demo", old)
            val backing = PrivateSnapshotFiles(directory.listFiles()!!.single { it.isDirectory })
            val interrupted = EpsonSavedPointRepository { FaultFiles(backing, boundary, after) }
            assertThrows(IOException::class.java) { interrupted.save("demo", next) }
            assertFiles(if (after && boundary == 4) next else old, EpsonSavedPointRepository(directory).load("demo"))
        }
    }

    @Test fun pendingAloneIsIgnoredAndMissingCurrentRecoversPrevious() {
        val backing = PrivateSnapshotFiles(temporary.newFolder())
        val repository = EpsonSavedPointRepository { backing }
        backing.writeSynced("pending.snapshot", byteArrayOf(1, 2, 3))
        assertTrue(repository.load("demo").isEmpty())
        val old = mapOf("part.pts" to bytes("old"))
        repository.save("demo", old)
        backing.move("current.snapshot", "previous.snapshot")
        backing.writeSynced("pending.snapshot", byteArrayOf(1, 2, 3))
        assertFiles(old, repository.load("demo"))
        repository.save("demo", mapOf("part.pts" to bytes("new")))
        assertArrayEquals(bytes("new"), repository.load("demo").getValue("part.pts"))
    }

    @Test fun corruptOrWrongProjectSnapshotsAreRejectedWithoutOverwritingThem() {
        val directory = temporary.newFolder()
        val backing = PrivateSnapshotFiles(directory)
        val repository = EpsonSavedPointRepository { backing }
        repository.save("demo", mapOf("part.pts" to bytes("first")))
        repository.save("demo", mapOf("part.pts" to bytes("second")))
        assertThrows(IOException::class.java) { repository.load("other") }
        val file = File(directory, "current.snapshot")
        val corrupted = file.readBytes().also { it[it.lastIndex - 1] = (it[it.lastIndex - 1].toInt() xor 1).toByte() }
        file.writeBytes(corrupted)
        assertThrows(IOException::class.java) { repository.load("demo") }
        assertThrows(IOException::class.java) { repository.save("demo", emptyMap()) }
        assertArrayEquals(corrupted, file.readBytes())
    }

    @Test fun alteredPendingBytesCannotPublishAndInaccessibleStorageFails() {
        val backing = PrivateSnapshotFiles(temporary.newFolder())
        val repository = EpsonSavedPointRepository { backing }
        repository.save("demo", mapOf("part.pts" to bytes("old")))
        val changed = object : SnapshotFiles by backing {
            override fun writeSynced(name: String, bytes: ByteArray) {
                backing.writeSynced(name, bytes.copyOf(bytes.size - 1))
            }
        }
        assertThrows(IOException::class.java) { EpsonSavedPointRepository { changed }.save("demo", emptyMap()) }
        assertArrayEquals(bytes("old"), repository.load("demo").getValue("part.pts"))
        val notDirectory = temporary.newFile()
        assertThrows(IOException::class.java) { EpsonSavedPointRepository(notDirectory).save("demo", emptyMap()) }
    }

    @Test fun nativeBodyEncodingPreservesAllSupportedFieldsAndIsDeterministic() {
        val point = EpsonPointData(CartesianPose(1.23456789012345, -0.0, -2000.0, 360.0, -35.0, 200.0),
            15, "Inspection", TaskPointConfiguration(2, 2, 2, 127, 2))
        val zero = EpsonPointData(CartesianPose(0.0, 1.0, 2.0, 3.0, 4.0, 5.0))
        val points = linkedMapOf(999 to point, 0 to zero)
        val encoded = EpsonPointTable.encode(points)
        assertEquals(points, EpsonPointTable.parse(encoded))
        assertArrayEquals(encoded, EpsonPointTable.encode(linkedMapOf(0 to zero, 999 to point)))
        assertTrue(EpsonPointTable.parse(EpsonPointTable.encode(emptyMap())).isEmpty())
        val fixture = requireNotNull(javaClass.getResourceAsStream("/epson/points-v2.pts")).use { it.readBytes() }
        val parsed = EpsonPointTable.parse(fixture)
        assertEquals(parsed, EpsonPointTable.parse(EpsonPointTable.encode(parsed)))
    }

    @Test fun encodingRejectsInvalidPointDataAndNeverSilentlyFillsMissingConfiguration() {
        val point = EpsonPointData(CartesianPose(1.0, 2.0, 3.0, 4.0, 5.0, 6.0))
        for (invalid in listOf(point.copy(local = 16), point.copy(label = "bad\"label"), point.copy(label = "1bad"),
            point.copy(pose = point.pose.copy(x = Double.NaN)), point.copy(pose = point.pose.copy(z = 2000.001)),
            point.copy(pose = point.pose.copy(rz = 360.001)), point.copy(configuration = TaskPointConfiguration()))) {
            assertThrows(IllegalArgumentException::class.java) { EpsonPointTable.encode(mapOf(0 to invalid)) }
        }
        for (index in listOf(-1, 1000)) assertThrows(IllegalArgumentException::class.java) { EpsonPointTable.encode(mapOf(index to point)) }
        assertThrows(IllegalArgumentException::class.java) {
            EpsonPointTable.encode(mapOf(1 to point.copy(label = "A"), 2 to point.copy(label = "a")))
        }
    }

    @Test fun labelOnlyNativePointsRoundTripWithoutFabricatingDefinedCoordinatesOrFlags() {
        val partial = EpsonPointData(CartesianPose(0.0, 0.0, 0.0, 0.0, 0.0, 0.0), label = "P55",
            configuration = TaskPointConfiguration(), coordinatesDefined = false)
        val encoded = EpsonPointTable.encode(mapOf(25 to partial))
        assertEquals(mapOf(25 to partial), EpsonPointTable.parse(encoded))
        val body = encoded.toString(Charsets.US_ASCII)
        assertTrue(body.contains("nUndefined=262143"))
        assertFalse(body.contains("nHand="))
        assertFalse(body.contains("nJ4Flag="))
        assertFalse(body.contains("nJ6Flag="))
        assertThrows(IllegalArgumentException::class.java) {
            EpsonPointTable.parse(body.replace("nUndefined=262143", "nUndefined=449").toByteArray())
        }
        assertThrows(IllegalArgumentException::class.java) {
            EpsonPointTable.parse(body.replace("nLocal=0", "nLocal=0\nnHand=1").toByteArray())
        }
        val full = partial.copy(coordinatesDefined = true, configuration = TaskPointConfiguration.NATIVE_XY)
        assertEquals(mapOf(25 to full), EpsonPointTable.parse(EpsonPointTable.encode(mapOf(25 to full))))
    }
}
