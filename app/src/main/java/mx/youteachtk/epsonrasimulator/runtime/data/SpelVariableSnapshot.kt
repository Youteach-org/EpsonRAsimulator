package mx.youteachtk.epsonrasimulator.runtime.data

import java.util.Collections

/** Numeric-only persistence DTO. Copies prevent caller mutation during encode/import. */
class SpelVariableSnapshot(val lifetime:SpelVariableLifetime,entries:List<SpelVariableSnapshotEntry>) {
    val entries:List<SpelVariableSnapshotEntry> = Collections.unmodifiableList(entries.toList())
}
class SpelVariableSnapshotEntry(val name:String,val type:SpelVariableType,upperBounds:List<Int>,values:List<SpelValue>) {
    val upperBounds:List<Int> = Collections.unmodifiableList(upperBounds.toList())
    val values:List<SpelValue> = Collections.unmodifiableList(values.toList())
}
data class SpelPreservedRecord(val projectId:String,val snapshot:SpelVariableSnapshot)
