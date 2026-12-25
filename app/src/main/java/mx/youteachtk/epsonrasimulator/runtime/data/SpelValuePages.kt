package mx.youteachtk.epsonrasimulator.runtime.data

import java.util.Collections

/** Immutable cells: an update copies only touched 256-cell pages and the page index. */
internal class SpelValuePages private constructor(val size:Int, val pages:List<List<SpelValue>>) {
    operator fun get(index:Int):SpelValue { require(index in 0 until size);return pages[index/PAGE_SIZE][index%PAGE_SIZE] }
    fun withWrites(updates:Map<Int,SpelValue>):SpelValuePages {
        require(updates.keys.all {it in 0 until size}) {"Cell offset outside storage"}
        if(updates.isEmpty()) return this
        val changed=mutableMapOf<Int,MutableList<SpelValue>>()
        for((index,value) in updates) changed.getOrPut(index/PAGE_SIZE) {pages[index/PAGE_SIZE].toMutableList()}[index%PAGE_SIZE]=value
        val next=pages.toMutableList()
        changed.forEach {(index,page)->next[index]=Collections.unmodifiableList(page)}
        return SpelValuePages(size,Collections.unmodifiableList(next))
    }
    companion object {
        private const val PAGE_SIZE=256
        fun filled(size:Int,value:SpelValue):SpelValuePages {
            require(size in 1..100000)
            val pages=List((size-1)/PAGE_SIZE+1) {page->Collections.unmodifiableList(List(minOf(PAGE_SIZE,size-page*PAGE_SIZE)) {value})}
            return SpelValuePages(size,Collections.unmodifiableList(pages))
        }
    }
}
