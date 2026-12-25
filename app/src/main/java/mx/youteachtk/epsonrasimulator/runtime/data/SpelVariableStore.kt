package mx.youteachtk.epsonrasimulator.runtime.data

import java.util.Collections
import java.util.Locale

private val variableName=Regex("[A-Za-z_][A-Za-z0-9_]*\\$?")
internal fun canonicalVariableName(name:String):String {
    require(name.length in 1..32 && variableName.matches(name)) {"Invalid variable name"}
    return name.lowercase(Locale.ROOT)
}

class SpelVariableDeclaration(val name:String,val type:SpelVariableType,upperBounds:List<Int> = emptyList()) {
    val upperBounds:List<Int> = Collections.unmodifiableList(upperBounds.toList())
    internal val key=canonicalVariableName(name)
    init {
        require(name.endsWith('$')==(type==SpelVariableType.STRING)) {"Only String variables require a final dollar sign"}
        require(this.upperBounds.size<=3 && this.upperBounds.all {it in 0 until Int.MAX_VALUE}) {"Array requires up to three non-negative upper bounds"}
    }
}

data class SpelVariableWrite(val name:String,val value:SpelValue,val indices:List<Int> = emptyList())
enum class SpelVariableReset { FUNCTION_ENTRY, ENTRY_POINT_START, CONTROLLER_RESTART, PROJECT_CHANGE }
enum class SpelVariableLifetime(val numericLimit:Int,val stringLimit:Int) {
    LOCAL(2000,200), GLOBAL(100000,10000), PRESERVED(4000,400);
    internal fun clearsFor(event:SpelVariableReset):Boolean = when(event) {
        SpelVariableReset.FUNCTION_ENTRY -> this==LOCAL
        SpelVariableReset.ENTRY_POINT_START,SpelVariableReset.CONTROLLER_RESTART -> this!=PRESERVED
        SpelVariableReset.PROJECT_CHANGE -> true
    }
}

/** One immutable namespace. The coordinator must own and route local/global frames. */
class SpelVariableStore private constructor(
    val lifetime:SpelVariableLifetime,
    private val slots:Map<String,Slot>
) {
    constructor(lifetime:SpelVariableLifetime):this(lifetime,emptyMap())
    companion object {
        val EMPTY_GLOBAL=SpelVariableStore(SpelVariableLifetime.GLOBAL)
        val EMPTY_PRESERVED=SpelVariableStore(SpelVariableLifetime.PRESERVED)
        fun fromSnapshot(snapshot:SpelVariableSnapshot):SpelVariableStore {
            require(snapshot.entries.size<=snapshot.lifetime.numericLimit)
            val declarations=snapshot.entries.map {entry->
                require(entry.type!=SpelVariableType.BOOLEAN && entry.type!=SpelVariableType.STRING) {"Only numeric snapshots are supported"}
                SpelVariableDeclaration(entry.name,entry.type,entry.upperBounds)
            }
            val empty=SpelVariableStore(snapshot.lifetime).declare(*declarations.toTypedArray())
            val next=empty.slots.toMutableMap()
            for(entry in snapshot.entries) {
                val key=canonicalVariableName(entry.name);val slot=next.getValue(key)
                require(entry.values.size==slot.shape.count) {"Snapshot cell count differs from shape"}
                entry.values.forEach {require(entry.type.checked(it)==it) {"Snapshot value is not canonical for its type"}}
                next[key]=slot.copy(values=slot.values.withWrites(entry.values.withIndex().associate {it.index to it.value}))
            }
            return SpelVariableStore(snapshot.lifetime,next.toMap())
        }
    }
    val numericCellCount:Int get()=slots.values.filter {it.declaration.type!=SpelVariableType.STRING}.sumOf {it.shape.count}
    val stringCellCount:Int get()=slots.values.filter {it.declaration.type==SpelVariableType.STRING}.sumOf {it.shape.count}
    fun upperBound(name:String,dimension:Int=1):Int {
        val bounds=slot(name).shape.bounds
        require(dimension in 1..bounds.size) {"Invalid array dimension"}
        return bounds[dimension-1]
    }
    fun exportSnapshot():SpelVariableSnapshot {
        require(slots.values.all {it.declaration.type!=SpelVariableType.BOOLEAN && it.declaration.type!=SpelVariableType.STRING}) {"Only numeric snapshots are supported"}
        return SpelVariableSnapshot(lifetime,slots.values.map {entry->SpelVariableSnapshotEntry(entry.declaration.name,entry.declaration.type,entry.shape.bounds,List(entry.shape.count) {entry.values[it]})})
    }
    /** Same-rank resize. Preserve keeps the coordinate intersection, never flat offsets. */
    fun redim(name:String,upperBounds:List<Int>,preserve:Boolean):SpelVariableStore {
        val key=canonicalVariableName(name);val old=slot(name)
        require(old.shape.bounds.isNotEmpty() && upperBounds.size==old.shape.bounds.size) {"Redim requires an array of the same rank"}
        val declaration=SpelVariableDeclaration(old.declaration.name,old.declaration.type,upperBounds)
        val strings=old.declaration.type==SpelVariableType.STRING
        val limit=if(strings) lifetime.stringLimit else lifetime.numericLimit
        val shape=Shape.checked(declaration.upperBounds,limit)
        val used=if(strings) stringCellCount else numericCellCount
        require(shape.count<=limit-(used-old.shape.count)) {"Redim exceeds aggregate element budget"}
        var values=SpelValuePages.filled(shape.count,old.declaration.type.initialValue)
        if(preserve) {
            val updates=mutableMapOf<Int,SpelValue>()
            for(offset in 0 until shape.count) {
                var remainder=offset
                val indices=MutableList(shape.bounds.size) {0}
                for(d in shape.bounds.indices.reversed()) {indices[d]=remainder%(shape.bounds[d]+1);remainder/=shape.bounds[d]+1}
                if(indices.indices.all {indices[it]<=old.shape.bounds[it]}) updates[offset]=old.values[old.shape.offset(indices)]
            }
            values=values.withWrites(updates)
        }
        return SpelVariableStore(lifetime,slots+(key to Slot(declaration,shape,values)))
    }

    private class Shape(val bounds:List<Int>,val count:Int) {
        fun offset(indices:List<Int>):Int {
            require(indices.size==bounds.size) {"Array subscript count does not match declaration"}
            var offset=0
            for(dimension in bounds.indices) {
                val index=indices[dimension]
                require(index in 0..bounds[dimension]) {"Array subscript outside declared bounds"}
                offset=offset*(bounds[dimension]+1)+index
            }
            return offset
        }
        companion object {
            fun checked(bounds:List<Int>,limit:Int):Shape {
                var count=1
                for(upper in bounds) {
                    val extent=upper+1
                    require(count<=limit/extent) {"Array exceeds element budget"}
                    count*=extent
                }
                return Shape(bounds,count)
            }
        }
    }
    private data class Slot(val declaration:SpelVariableDeclaration,val shape:Shape,val values:SpelValuePages)
    private data class PreparedWrite(val key:String,val offset:Int,val value:SpelValue)

    fun declaration(name:String):SpelVariableDeclaration=slot(name).declaration
    fun read(name:String,indices:List<Int> = emptyList()):SpelValue {
        val entry=slot(name)
        return entry.values[entry.shape.offset(indices)]
    }

    /** Validate the complete allocation before creating any element lists. Scalars use one cell. */
    fun declare(vararg declarations:SpelVariableDeclaration):SpelVariableStore {
        require(declarations.size<=lifetime.numericLimit+lifetime.stringLimit) {"Declaration batch exceeds budget"}
        val names=slots.keys.toMutableSet()
        var numericUsed=slots.values.filter {it.declaration.type!=SpelVariableType.STRING}.sumOf {it.shape.count}
        var stringsUsed=slots.values.filter {it.declaration.type==SpelVariableType.STRING}.sumOf {it.shape.count}
        val prepared=declarations.map {declaration->
            require(names.add(declaration.key)) {"Variable already declared: ${declaration.name}"}
            val string=declaration.type==SpelVariableType.STRING
            val shape=Shape.checked(declaration.upperBounds,if(string) lifetime.stringLimit else lifetime.numericLimit)
            if(string) {
                require(shape.count<=lifetime.stringLimit-stringsUsed) {"String element budget exceeded"}
                stringsUsed+=shape.count
            } else {
                require(shape.count<=lifetime.numericLimit-numericUsed) {"Numeric element budget exceeded"}
                numericUsed+=shape.count
            }
            declaration to shape
        }
        val next=slots.toMutableMap()
        for((declaration,shape) in prepared) {
            val initial=declaration.type.initialValue
            next[declaration.key]=Slot(declaration,shape,SpelValuePages.filled(shape.count,initial))
        }
        return SpelVariableStore(lifetime,next.toMap())
    }

    fun write(name:String,value:SpelValue,indices:List<Int> = emptyList()):SpelVariableStore =
        writeAll(listOf(SpelVariableWrite(name,value,indices)))

    /** All addresses and typed payloads are checked before any replacement snapshot is built. */
    fun writeAll(writes:List<SpelVariableWrite>):SpelVariableStore {
        require(writes.size<=lifetime.numericLimit+lifetime.stringLimit) {"Write batch exceeds budget"}
        val prepared=writes.map {write->
            val key=canonicalVariableName(write.name)
            val entry=requireNotNull(slots[key]) {"Undeclared variable: ${write.name}"}
            PreparedWrite(key,entry.shape.offset(write.indices),entry.declaration.type.checked(write.value))
        }
        val changes=mutableMapOf<String,MutableMap<Int,SpelValue>>()
        for(write in prepared) changes.getOrPut(write.key) {mutableMapOf()}[write.offset]=write.value
        val next=slots.toMutableMap()
        for((key,values) in changes) next[key]=slots.getValue(key).copy(values=slots.getValue(key).values.withWrites(values))
        return SpelVariableStore(lifetime,next.toMap())
    }

    /** Logical lifecycle only; no on-disk or controller-SRAM persistence is implied. */
    fun reset(event:SpelVariableReset):SpelVariableStore {
        if(!lifetime.clearsFor(event)) return this
        return SpelVariableStore(lifetime,slots.mapValues {(_,entry)->
            val initial=entry.declaration.type.initialValue
            entry.copy(values=SpelValuePages.filled(entry.shape.count,initial))
        })
    }

    private fun slot(name:String):Slot = requireNotNull(slots[canonicalVariableName(name)]) {"Undeclared variable: $name"}
}
