package mx.youteachtk.epsonrasimulator.runtime.motion

import mx.youteachtk.epsonrasimulator.domain.JointState
import mx.youteachtk.epsonrasimulator.runtime.task.*

/** Native PDel removes valid preceding points before its first invalid index. */
class PointDeletionFailure(val environment:TaskMotionEnvironment):IllegalArgumentException("Point deletion reached an index outside 0..999")

/** Pure point access using the same point memory as Here, LoadPoints and motion. */
object TaskPointOperations {
    val writes=setOf(TaskMotionOperation.SET_COORDINATE,TaskMotionOperation.DELETE_POINTS,TaskMotionOperation.CLEAR_POINTS)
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
    fun configure(e:TaskMotionEnvironment,c:TaskMotionCommand,v:List<Double>):TaskMotionEnvironment=when(c.operation) {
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
            coordinates[c.options.toInt()]=v.last()
            e.copy(points=e.points+(n to old.copy(pose=TaskPointExpression.fromCoordinates(coordinates))))
        }
        else -> throw IllegalArgumentException("Not a point write")
    }
    fun query(e:TaskMotionEnvironment,c:TaskMotionCommand,v:List<Double>,seed:JointState?):Double=when(c.operation) {
        TaskMotionOperation.READ_POINTDEF -> if(reference(e,requireNotNull(c.pointExpression),v) in e.points) -1.0 else 0.0
        TaskMotionOperation.READ_COORDINATE -> TaskPointExpression.coordinates(requireNotNull(c.pointExpression).evaluate(v,e,seed,truncatePointIndices=true).pose)[c.options.toInt()]
        TaskMotionOperation.READ_DISTANCE -> {
            val points=c.pointArguments.map {LocalFrameOperations.toBase(e,it.evaluate(v,e,seed,truncatePointIndices=true))}
            val a=points[0];val b=points[1]
            kotlin.math.sqrt((a.x-b.x)*(a.x-b.x)+(a.y-b.y)*(a.y-b.y)+(a.z-b.z)*(a.z-b.z))
        }
        else -> throw IllegalArgumentException("Not a point query")
    }
}
