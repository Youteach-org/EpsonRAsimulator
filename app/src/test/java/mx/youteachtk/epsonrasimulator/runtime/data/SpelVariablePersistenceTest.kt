package mx.youteachtk.epsonrasimulator.runtime.data

import java.math.BigInteger
import java.io.File
import java.io.IOException
import org.junit.Assert.*
import org.junit.Test

class SpelVariablePersistenceTest {
    private fun n(v:Long)=SpelValue.Whole(BigInteger.valueOf(v))
    private fun store()=SpelVariableStore(SpelVariableLifetime.PRESERVED).declare(SpelVariableDeclaration("a",SpelVariableType.INTEGER,listOf(1,2)))
    @Test fun redimRetainsCoordinatesAcrossStrideChangesAndClearsWithoutPreserve() {
        val old=store().write("a",n(7),listOf(1,1)).write("a",n(9),listOf(0,2))
        val grown=old.redim("a",listOf(2,3),true)
        assertEquals(n(7),grown.read("a",listOf(1,1)));assertEquals(n(9),grown.read("a",listOf(0,2)));assertEquals(n(0),grown.read("a",listOf(2,3)))
        assertEquals(2,grown.upperBound("a"));assertEquals(3,grown.upperBound("a",2));assertEquals(12,grown.numericCellCount)
        val shrunk=grown.redim("a",listOf(1,1),true)
        assertEquals(n(7),shrunk.read("a",listOf(1,1)));assertEquals(4,shrunk.numericCellCount)
        assertEquals(n(0),shrunk.redim("a",listOf(1,1),false).read("a",listOf(1,1)))
        assertEquals(n(9),old.read("a",listOf(0,2)))
    }
    @Test fun invalidRedimCannotChangeRankScalarOrOverflowAggregateBudget() {
        val before=store().declare(SpelVariableDeclaration("other",SpelVariableType.INTEGER,listOf(3993)))
        for(bounds in listOf(listOf(3,2),listOf(1),listOf(-1,1),listOf(Int.MAX_VALUE-1,1))) assertThrows(IllegalArgumentException::class.java) {before.redim("a",bounds,true)}
        assertEquals(2,before.upperBound("a",2));assertEquals(4000,before.numericCellCount)
        val scalar=SpelVariableStore(SpelVariableLifetime.LOCAL).declare(SpelVariableDeclaration("s",SpelVariableType.INTEGER))
        assertThrows(IllegalArgumentException::class.java) {scalar.redim("s",emptyList(),true)}
        for(d in listOf(0,3)) assertThrows(IllegalArgumentException::class.java) {before.upperBound("a",d)}
    }
    @Test fun numericSnapshotRoundTripsExactIntegersAndResizedShape() {
        val original=store().redim("a",listOf(2,1),true).write("a",n(8),listOf(2,1)).declare(SpelVariableDeclaration("wide",SpelVariableType.UINT64)).write("wide",SpelValue.Whole(BigInteger("18446744073709551615")))
        val restored=SpelVariableStore.fromSnapshot(original.exportSnapshot())
        assertEquals(2,restored.upperBound("a"));assertEquals(n(8),restored.read("a",listOf(2,1)));assertEquals(original.read("wide"),restored.read("wide"))
        val codec=SpelVariableSnapshotCodec()
        val bytes=codec.encode("project",original.exportSnapshot())
        val decoded=codec.decode(bytes)
        assertEquals("project",decoded.projectId);assertEquals(original.read("wide"),SpelVariableStore.fromSnapshot(decoded.snapshot).read("wide"))
        for(bad in listOf(bytes.copyOf(bytes.size-1),bytes+byteArrayOf(0),bytes.copyOf().also {it[it.lastIndex]=(it.last().toInt() xor 1).toByte()})) assertThrows(IllegalArgumentException::class.java) {codec.decode(bad)}
    }
    @Test fun durableRepositorySurvivesNewInstanceAndRejectsCorruptionAndWriteFailures() {
        val directory=kotlin.io.path.createTempDirectory("spel-preserve").toFile()
        try {
            val original=store().redim("a",listOf(2,1),true).write("a",n(8),listOf(2,1))
            FilePreservedVariableRepository(directory).save("project",original)
            val repository=FilePreservedVariableRepository(directory)
            val restored=requireNotNull(repository.load("project"));assertEquals(2,restored.upperBound("a"));assertEquals(n(8),restored.read("a",listOf(2,1)))
            assertNull(repository.load("different"))
            repository.save("different",store());assertNull(repository.load("project"))
            File(directory,"current.snapshot").writeBytes(byteArrayOf(1,2,3))
            assertThrows(IOException::class.java) {repository.load("different")}
            val notDirectory=File(directory,"blocked").also {it.writeText("file")}
            assertThrows(IOException::class.java) {FilePreservedVariableRepository(notDirectory).save("project",original)}
        } finally {directory.deleteRecursively()}
    }

    @Test fun threeDimensionalRedimUsesCoordinateIntersection() {
        var old=SpelVariableStore(SpelVariableLifetime.LOCAL).declare(SpelVariableDeclaration("cube",SpelVariableType.INTEGER,listOf(1,2,3)))
        for(x in 0..1) for(y in 0..2) for(z in 0..3) old=old.write("cube",n((100*x+10*y+z+1).toLong()),listOf(x,y,z))
        val next=old.redim("cube",listOf(2,1,4),true)
        for(x in 0..2) for(y in 0..1) for(z in 0..4) assertEquals(if(x<=1 && z<=3) n((100*x+10*y+z+1).toLong()) else n(0),next.read("cube",listOf(x,y,z)))
    }
    @Test fun malformedSnapshotsAreRejectedRatherThanNormalized() {
        fun invalid(vararg entries:SpelVariableSnapshotEntry)=assertThrows(IllegalArgumentException::class.java) {SpelVariableStore.fromSnapshot(SpelVariableSnapshot(SpelVariableLifetime.PRESERVED,entries.toList()))}
        invalid(SpelVariableSnapshotEntry("a",SpelVariableType.INTEGER,listOf(1),listOf(n(1))))
        invalid(SpelVariableSnapshotEntry("a",SpelVariableType.INTEGER,emptyList(),listOf(n(32768))))
        invalid(SpelVariableSnapshotEntry("a",SpelVariableType.REAL,emptyList(),listOf(SpelValue.Number(Double.NaN))))
        invalid(SpelVariableSnapshotEntry("a",SpelVariableType.INTEGER,emptyList(),listOf(n(0))),SpelVariableSnapshotEntry("A",SpelVariableType.INTEGER,emptyList(),listOf(n(0))))
    }
    @Test fun interruptedPublishRecoversPreviousAndIgnoresPending() {
        val directory=kotlin.io.path.createTempDirectory("spel-recover").toFile()
        try {
            val repository=FilePreservedVariableRepository(directory)
            repository.save("project",store().write("a",n(17),listOf(0,0)))
            check(File(directory,"current.snapshot").renameTo(File(directory,"previous.snapshot")))
            File(directory,"pending.snapshot").writeBytes(byteArrayOf(1,2,3))
            assertEquals(n(17),requireNotNull(FilePreservedVariableRepository(directory).load("project")).read("a",listOf(0,0)))
            repository.save("project",store().write("a",n(18),listOf(0,0)))
            assertEquals(n(18),requireNotNull(repository.load("project")).read("a",listOf(0,0)))
        } finally {directory.deleteRecursively()}
    }

    @Test fun failedFinalRenameLeavesThePreviouslyCommittedValuesRecoverable() {
        val directory=kotlin.io.path.createTempDirectory("spel-fault").toFile()
        try {
            val backing=mx.youteachtk.epsonrasimulator.project.persistence.PrivateSnapshotFiles(directory)
            val interrupted=object:mx.youteachtk.epsonrasimulator.project.persistence.SnapshotFiles by backing {
                var failPublish=false
                override fun move(from:String,to:String) {
                    if(failPublish && from=="pending.snapshot") throw IOException("Injected publication failure")
                    backing.move(from,to)
                }
            }
            val repository=FilePreservedVariableRepository(interrupted)
            repository.save("project",store().write("a",n(17),listOf(0,0)))
            interrupted.failPublish=true
            assertThrows(IOException::class.java) {repository.save("project",store().write("a",n(99),listOf(0,0)))}
            assertEquals(n(17),requireNotNull(FilePreservedVariableRepository(directory).load("project")).read("a",listOf(0,0)))
        } finally {directory.deleteRecursively()}
    }
}
