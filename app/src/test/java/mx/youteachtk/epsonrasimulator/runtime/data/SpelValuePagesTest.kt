package mx.youteachtk.epsonrasimulator.runtime.data

import java.math.BigInteger
import org.junit.Assert.*
import org.junit.Test

class SpelValuePagesTest {
    private val zero=SpelValue.Whole(BigInteger.ZERO)
    private val one=SpelValue.Whole(BigInteger.ONE)
    @Test fun oneCellUpdateCopiesOnlyItsPageAndPreservesTheOldSnapshot() {
        val original=SpelValuePages.filled(100000,zero)
        val changed=original.withWrites(mapOf(513 to one))
        assertEquals(zero,original[513]);assertEquals(one,changed[513])
        assertEquals(zero,changed[512]);assertEquals(zero,changed[99999])
        assertNotSame(original.pages,changed.pages)
        var replaced=0
        for(i in original.pages.indices) if(original.pages[i]!==changed.pages[i]) replaced++
        assertEquals(1,replaced)
        assertNotSame(original.pages[2],changed.pages[2]);assertSame(original.pages[0],changed.pages[0])
        assertTrue(changed.pages[2].size<=256)
    }
    @Test fun batchUpdatesTouchOnlyTheirPagesAndRejectEveryBadOffsetBeforeCopying() {
        val original=SpelValuePages.filled(1025,zero)
        val changed=original.withWrites(mapOf(0 to one,255 to one,256 to one,1024 to one))
        assertEquals(one,changed[0]);assertEquals(one,changed[255]);assertEquals(one,changed[256]);assertEquals(one,changed[1024])
        assertSame(original.pages[2],changed.pages[2]);assertSame(original.pages[3],changed.pages[3])
        for(index in listOf(-1,1025,Int.MAX_VALUE)) {
            assertThrows(IllegalArgumentException::class.java) { original.withWrites(mapOf(0 to one,index to one)) }
            assertEquals(zero,original[0])
        }
        assertThrows(UnsupportedOperationException::class.java) { (changed.pages as MutableList<List<SpelValue>>)[0]=emptyList() }
        assertThrows(UnsupportedOperationException::class.java) { (changed.pages[0] as MutableList<SpelValue>)[0]=zero }
    }
    @Test fun repeatedGlobalArrayWritesDoNotMutateRetainedStoreSnapshots() {
        var current=SpelVariableStore(SpelVariableLifetime.GLOBAL).declare(SpelVariableDeclaration("a",SpelVariableType.INTEGER,listOf(99999)))
        val before=current
        repeat(256) {current=current.write("a",one,listOf(it*257))}
        repeat(256) {assertEquals(zero,before.read("a",listOf(it*257)));assertEquals(one,current.read("a",listOf(it*257)))}
        assertEquals(zero,current.read("a",listOf(99999)))
    }
}
