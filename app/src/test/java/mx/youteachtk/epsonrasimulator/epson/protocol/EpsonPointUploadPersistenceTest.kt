package mx.youteachtk.epsonrasimulator.epson.protocol

import java.io.IOException
import mx.youteachtk.epsonrasimulator.domain.CartesianPose
import org.junit.Assert.*
import org.junit.Test

class EpsonPointUploadPersistenceTest {
    private class Repo:SavedPointRepository {
        val projects=mutableMapOf<String,Map<String,ByteArray>>()
        var fail=false
        override fun load(project:String)=projects[project].orEmpty()
        override fun save(project:String,files:Map<String,ByteArray>) {
            if(fail) throw IOException("Injected durable upload failure")
            projects[project]=files.mapValues {it.value.copyOf()}
        }
    }
    @Test fun editorPointUploadSurvivesStoreRecreationInTheSameGuidProject() {
        val repo=Repo();val store=EpsonProjectFileStore(repo)
        assertTrue(put(store,"lab.sprj",project()))
        assertTrue(put(store,"robot1.pts",points(10.0)));assertTrue(put(store,"robot1.pts",points(30.0)))
        val restored=EpsonProjectFileStore(repo);assertTrue(put(restored,"lab.sprj",project()))
        assertEquals(30.0,EpsonPointTable.parse(restored.snapshot().getValue("robot1.pts")).getValue(1).pose.x,0.0)
    }
    @Test fun failedDurablePointUploadLeavesPreviousBytesMetadataAndSavedSnapshotIntact() {
        val repo=Repo();val store=EpsonProjectFileStore(repo)
        assertTrue(put(store,"lab.sprj",project()));assertTrue(put(store,"robot1.pts",points(10.0)))
        val oldInfo=store.fileInformation("robot1.pts")!!;repo.fail=true
        assertFalse(put(store,"robot1.pts",points(20.0)))
        assertArrayEquals(points(10.0),store.snapshot().getValue("robot1.pts"));assertArrayEquals(oldInfo,store.fileInformation("robot1.pts"))
        repo.fail=false
        val restored=EpsonProjectFileStore(repo);assertTrue(put(restored,"lab.sprj",project()))
        assertArrayEquals(points(10.0),restored.snapshot().getValue("robot1.pts"))
    }
    @Test fun malformedPointUploadCannotReplaceDurableEditorData() {
        val repo=Repo();val store=EpsonProjectFileStore(repo)
        assertTrue(put(store,"lab.sprj",project()));assertTrue(put(store,"robot1.pts",points(10.0)))
        assertFalse(put(store,"robot1.pts","unsupported point file".toByteArray()))
        assertArrayEquals(points(10.0),store.snapshot().getValue("robot1.pts"))
    }
    @Test fun closedProjectStagingDoesNotReplaceThePreviousDurableEditorSnapshot() {
        val repo=Repo();val store=EpsonProjectFileStore(repo)
        assertTrue(put(store,"lab.sprj",project()));assertTrue(put(store,"robot1.pts",points(10.0)))
        val owner=Any();check(store.acquire(owner))
        assertTrue(store.commit(owner,"robot1.pts",points(20.0),persistPoints=false));store.release(owner)
        assertArrayEquals(points(20.0),store.snapshot().getValue("robot1.pts"))
        val restored=EpsonProjectFileStore(repo);assertTrue(put(restored,"lab.sprj",project()))
        assertArrayEquals(points(10.0),restored.snapshot().getValue("robot1.pts"))
    }
    private fun points(x:Double)=EpsonPointTable.encode(mapOf(1 to EpsonPointData(CartesianPose(x,0.0,0.0))))
    private fun project()="sGUID=\"00000000-0000-0000-0000-000000000001\"\r\n".toByteArray()
    private fun put(store:EpsonProjectFileStore,name:String,bytes:ByteArray):Boolean {
        val owner=Any();check(store.acquire(owner));return try {store.commit(owner,name,bytes)} finally {store.release(owner)}
    }
}
