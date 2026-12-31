package mx.youteachtk.epsonrasimulator.epson.protocol
import org.junit.Assert.*
import org.junit.Test

class EpsonSavedPointsBudgetTest {
    private class Repo:SavedPointRepository {
        var files=emptyMap<String,ByteArray>()
        override fun load(project:String)=files
        override fun save(project:String,files:Map<String,ByteArray>) {this.files=files}
    }
    private fun points(size:Int):ByteArray {
        val head="sVersion=\"2.0.0\"\nnNumberOfPoints=0\n".toByteArray()
        return head+ByteArray(size-head.size){32}
    }
    private fun upload(store:EpsonProjectFileStore,name:String,bytes:ByteArray):Boolean {
        val peer=Any();check(store.acquire(peer));return try {store.commit(peer,name,bytes)} finally {store.release(peer)}
    }
    @Test fun saveBudgetUsesUploadedOverridesBeforeDurablePublication() {
        val repo=Repo();val store=EpsonProjectFileStore(repo);assertTrue(upload(store,"lab.sprj",ByteArray(0)))
        store.savePoints("a.pts",points(64))
        assertTrue(upload(store,"a.pts",points(1_048_576)))
        for(name in listOf("b.bin","c.bin")) assertTrue(upload(store,name,ByteArray(1_048_576)))
        assertTrue(upload(store,"d.bin",ByteArray(1_048_576-64)))
        var failed=false
        try {store.savePoints("e.pts",points(1024))} catch(_:Exception) {failed=true}
        assertTrue(failed);assertFalse(repo.files.containsKey("e.pts"));assertFalse(store.snapshot().containsKey("e.pts"))
    }
    @Test fun uploadsIncludeRestoredFilesInAggregateLimit() {
        val repo=Repo();repo.files=(1..4).associate {"p$it.pts" to points(1_048_576)}
        val store=EpsonProjectFileStore(repo);assertTrue(upload(store,"lab.sprj",ByteArray(0)))
        assertFalse(upload(store,"extra.prg",ByteArray(1)))
        assertEquals(5,store.snapshot().size)
    }
}
