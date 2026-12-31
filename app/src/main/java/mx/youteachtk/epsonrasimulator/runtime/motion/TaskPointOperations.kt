package mx.youteachtk.epsonrasimulator.runtime.motion

import mx.youteachtk.epsonrasimulator.domain.JointState
import mx.youteachtk.epsonrasimulator.runtime.task.*

/** Native PDel removes valid preceding points before its first invalid index. */
open class PointMutationFailure(val environment:TaskMotionEnvironment,message:String):IllegalArgumentException(message)
class PointDeletionFailure(environment:TaskMotionEnvironment):PointMutationFailure(environment,"Point deletion reached an index outside 0..999")

/** Pure point access using the same point memory as Here, LoadPoints and motion. */
object TaskPointOperations {
    val writes=setOf(TaskMotionOperation.SET_COORDINATE,TaskMotionOperation.DELETE_POINTS,TaskMotionOperation.CLEAR_POINTS,TaskMotionOperation.SET_POINTLABEL,TaskMotionOperation.SAVE_POINTS)
    private fun integer(value:Double):Int {
        require(value.isFinite() && value>=Int.MIN_VALUE.toDouble() && value<=Int.MAX_VALUE.toDouble()) {"Invalid point index"}
        return value.toInt()
    }
    private fun index(value:Double):Int=integer(value).also {require(it in 0..999) {"Point index outside 0..999"}}
    private fun reference(e:TaskMotionEnvironment,p:TaskPointExpression,values:List<Double>):Int {
        require(p.arithmetic==null && p.modifiers.isEmpty()) {"A stored point reference is required"}
        val ref=p.base as? TaskPointExpression.Base.Reference ?: throw IllegalArgumentException("A stored point reference is required")
        return if(ref.label!=null) requireNotNull(e.points.entries.singleOrNull {it.value.label.equals(ref.label,true)}) {"Unknown point label"}.key
            else index(values[requireNotNull(ref.operand)])
    }
    fun configure(e:TaskMotionEnvironment,c:TaskMotionCommand,v:List<Double>,texts:List<String> = emptyList()):TaskMotionEnvironment=when(c.operation) {
        TaskMotionOperation.SET_POINTLABEL -> {
            val n=index(v.single());val label=texts.single()
            val allocated=e.copy(points=e.points+(n to (e.points[n] ?: TaskMotionPoint(mx.youteachtk.epsonrasimulator.domain.CartesianPose(0.0,0.0,0.0),coordinatesDefined=false))))
            if(label.isNotEmpty() && !Regex("[A-Za-z][A-Za-z0-9_]{0,31}").matches(label)) throw PointMutationFailure(allocated,"Invalid point label")
            val old=allocated.points.getValue(n)
            if(label.isNotEmpty() && allocated.points.any {(i,p)->p.label.equals(label,true) && (i!=n || p.label!=label)}) throw PointMutationFailure(allocated,"Duplicate point label")
            allocated.copy(points=allocated.points+(n to old.copy(label=label)))
        }
        TaskMotionOperation.SAVE_POINTS -> e.copy(pendingPointSave=PendingPointSave(fileName(texts.single(),true),e.points.toMap()))
        TaskMotionOperation.CLEAR_POINTS -> e.copy(points=emptyMap())
        TaskMotionOperation.DELETE_POINTS -> {
            val first=index(v.first());val last=integer(v.last());require(first<=last) {"Reversed point deletion range"}
            val changed=e.copy(points=e.points.filterKeys {it !in first..last.coerceAtMost(999)})
            if(last>999) throw PointDeletionFailure(changed)
            changed
        }
        TaskMotionOperation.SET_COORDINATE -> {
            val n=reference(e,requireNotNull(c.pointExpression),v)
            val old=requireNotNull(e.points[n]) {"Undefined coordinate point"}
            val coordinates=TaskPointExpression.coordinates(old.pose).toMutableList()
            val axis=c.options.toInt()
            coordinates[axis]=v.last()
            e.copy(points=e.points+(n to old.copy(pose=TaskPointExpression.fromCoordinates(coordinates),undefinedMask=old.undefinedMask and TaskPointDefinition.coordinateBit(axis).inv())))
        }
        else -> throw IllegalArgumentException("Not a point write")
    }
    fun fileName(value:String,save:Boolean=false):String {
        val stem=value.substringBefore('.')
        if(save) require(Regex("[A-Za-z0-9_+\\-]{1,32}").matches(stem) && Regex("[A-Za-z0-9_+.\\-]+").matches(value)) {"Invalid point filename"}
        else require(Regex("[A-Za-z0-9_+ -]{1,64}(?:\\.[A-Za-z0-9_+ -]+)*").matches(value)) {"Invalid point filename"}
        return "$stem.pts".lowercase(java.util.Locale.ROOT)
    }
    fun textQuery(e:TaskMotionEnvironment,c:TaskMotionCommand,texts:List<String>):Double=when(c.operation) {
        TaskMotionOperation.READ_POINTNUMBER -> requireNotNull(e.points.entries.singleOrNull {it.value.label.isNotEmpty() && it.value.label.equals(texts.single(),true)}) {"Unknown point label"}.key.toDouble()
        TaskMotionOperation.COMPARE_TEXT -> {
            val order=texts[0].compareTo(texts[1]);val yes=when(c.options) {"="->order==0;"<>"->order!=0;"<"->order<0;">"->order>0;"<="->order<=0;">="->order>=0;else->error("Invalid comparison")}
            if(yes) -1.0 else 0.0
        }
        else->throw IllegalArgumentException("Not a text query")
    }
    fun query(e:TaskMotionEnvironment,c:TaskMotionCommand,v:List<Double>,seed:JointState?):Double=when(c.operation) {
        TaskMotionOperation.READ_POINTDEF -> if(reference(e,requireNotNull(c.pointExpression),v) in e.points) -1.0 else 0.0
        TaskMotionOperation.READ_COORDINATE -> {
            val point=requireNotNull(c.pointExpression).evaluate(v,e,seed,truncatePointIndices=true)
            val axis=c.options.toInt()
            require(TaskPointDefinition.coordinateDefined(point.undefinedMask,axis)) {"Point coordinate is undefined"}
            TaskPointExpression.coordinates(point.pose)[axis]
        }
        TaskMotionOperation.READ_DISTANCE -> {
            val points=c.pointArguments.map {LocalFrameOperations.positionInBase(e,it.evaluate(v,e,seed,truncatePointIndices=true))}
            val a=points[0];val b=points[1]
            kotlin.math.sqrt((a.x-b.x)*(a.x-b.x)+(a.y-b.y)*(a.y-b.y)+(a.z-b.z)*(a.z-b.z))
        }
        else -> throw IllegalArgumentException("Not a point query")
    }
}
