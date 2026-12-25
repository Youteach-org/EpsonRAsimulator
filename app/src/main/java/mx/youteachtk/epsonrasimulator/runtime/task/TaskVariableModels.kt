package mx.youteachtk.epsonrasimulator.runtime.task

import mx.youteachtk.epsonrasimulator.runtime.data.*

data class TaskArrayReference(val name:String,val localScope:String?=null,val preserved:Boolean=false) {
    init {canonicalVariableName(name);require(localScope==null || localScope.length in 1..130);require(localScope==null || !preserved)}
    internal fun store(globals:SpelVariableStore,preservedStore:SpelVariableStore,frames:Map<String,TaskLocalFrame>):SpelVariableStore =
        if(localScope!=null) requireNotNull(frames[localScope]) {"Inactive local array frame"}.store else if(preserved) preservedStore else globals
}
data class TaskLocalFrame(val store:SpelVariableStore,val scalarCount:Int) {
    init {require(store.lifetime==SpelVariableLifetime.LOCAL && scalarCount in 0..2000)}
}
