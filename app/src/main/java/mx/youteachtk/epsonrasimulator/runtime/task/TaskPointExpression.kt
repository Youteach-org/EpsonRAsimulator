package mx.youteachtk.epsonrasimulator.runtime.task

import mx.youteachtk.epsonrasimulator.domain.CartesianPose
import kotlin.math.floor
import mx.youteachtk.epsonrasimulator.domain.JointState
import mx.youteachtk.epsonrasimulator.kinematics.*
import mx.youteachtk.epsonrasimulator.runtime.motion.LocalFrameOperations

/** Operand positions refer to the command's already evaluated numeric values. */
data class TaskPointExpression(
    val base: Base,
    val arithmetic: Pair<Char, Base>? = null,
    val modifiers: List<Modifier> = emptyList(),
    val rightModifiers: List<Modifier> = emptyList()
) {
    val requiresPose:Boolean get()=needsPose(base) || arithmetic?.second?.let(::needsPose)==true
    private fun needsPose(b:Base):Boolean = when(b) {
        Base.Here -> true
        is Base.LeastJoint -> true // Explicit stored Here may need the exact current singular pose.
        else -> false
    }
    sealed interface Base {
        data object Here:Base
        data class Reference(val operand: Int? = null, val label: String? = null): Base
        data class Coordinates(val operands: List<Int>): Base
        data class Joints(val operands:List<Int>):Base
        data class Local(val operand:Int):Base
        data class LeastJoint(val point:TaskPointExpression,val reference:TaskPointExpression?,val mode:Int?):Base
    }
    sealed interface Modifier
    data class Adjustment(val axis: Int, val operation: Char, val operand: Int,val toolRelative:Boolean=false): Modifier
    data class LocalModifier(val index:Int,val convert:Boolean): Modifier {
        init { require(index in 0..15) }
    }
    data class ConfigurationModifier(val flags:TaskPointConfiguration): Modifier

    internal fun snapshot(depth:Int=0):TaskPointExpression {
        require(depth<=32) {"Point expression nesting exceeds its budget"}
        fun copyBase(b:Base):Base=when(b) {
            is Base.Coordinates -> b.copy(operands=java.util.Collections.unmodifiableList(b.operands.toList()))
            is Base.Joints -> b.copy(operands=java.util.Collections.unmodifiableList(b.operands.toList()))
            is Base.LeastJoint -> b.copy(point=b.point.snapshot(depth+1),reference=b.reference?.snapshot(depth+1))
            else -> b
        }
        return copy(base=copyBase(base),arithmetic=arithmetic?.let {it.first to copyBase(it.second)},
            modifiers=java.util.Collections.unmodifiableList(modifiers.toList()),rightModifiers=java.util.Collections.unmodifiableList(rightModifiers.toList()))
    }

    fun evaluate(values: List<Double>, environment: TaskMotionEnvironment, seed:JointState?=null,truncatePointIndices:Boolean=false): TaskMotionPoint {
        fun resolve(base: Base): TaskMotionPoint = when (base) {
            is Base.Local -> LocalFrameOperations.point(environment,LocalFrameOperations.checkedIndex(values[base.operand]))
            is Base.Joints -> {
                val q=JointState(base.operands.map {values[it]}.also {require(it.size==6 && it.all {a->a.isFinite() && kotlin.math.abs(a)<=23040})})
                val pose=SimulationPoseTransforms.toPose(SimulationFrames.cadToSimulationTransform*C4Kinematics.forward(q.values).baseToTcp*environment.tool)
                TaskMotionPoint(pose,configuration=if(q.values.all {kotlin.math.abs(it)<1e-9}) TaskPointConfiguration.NATIVE_XY else C4ConfigurationIk.captureConfiguration(q))
            }
            is Base.LeastJoint -> C4LeastJointMotion.convert(base.point.evaluate(values,environment,seed,truncatePointIndices),base.reference?.evaluate(values,environment,seed,truncatePointIndices),environment,seed,
                base.mode?.let {values[it].also {v->require(v.isFinite())}.toInt()} ?: 1)
            Base.Here -> {
                val q=requireNotNull(seed) {"Here requires the current robot pose"}
                val pose=SimulationPoseTransforms.toPose(SimulationFrames.cadToSimulationTransform*C4Kinematics.forward(q.values).baseToTcp*environment.tool)
                val flags=if(q.values.all {kotlin.math.abs(it)<1e-9}) TaskPointConfiguration.NATIVE_XY else C4ConfigurationIk.captureConfiguration(q)
                require(flags.hand!=null && flags.elbow!=null && flags.wrist!=null) {"Here configuration is ambiguous at this singularity"}
                TaskMotionPoint(pose,configuration=flags)
            }
            is Base.Reference -> requireNotNull(if (base.label != null)
                environment.points.values.singleOrNull { it.label.equals(base.label, true) }
            else {
                val raw = values[requireNotNull(base.operand)]
                require(raw.isFinite()) {"Invalid point index"}
                val n = if(truncatePointIndices) kotlin.math.truncate(raw) else raw
                require(n.isFinite() && n == floor(n) && n in 0.0..999.0) { "Invalid point index" }
                environment.points[n.toInt()]
            }) { "Undefined expression point" }
            is Base.Coordinates -> TaskMotionPoint(fromCoordinates(base.operands.map { values[it] }),configuration=TaskPointConfiguration.NATIVE_XY)
        }
        fun apply(point:TaskMotionPoint, modifiers:List<Modifier>):TaskMotionPoint {
            var result=point
            val adjusted=coordinates(point.pose).toMutableList()
            fun setPose(pose:CartesianPose) {coordinates(pose).forEachIndexed {i,v->adjusted[i]=v}}
            for(modifier in modifiers) when(modifier) {
                is LocalModifier -> {
                    if(modifier.convert) {
                        // Native conversion keeps the mask and transforms zero backing for
                        // missing components, storing only the defined output components.
                        val source=adjusted.mapIndexed {axis,value->if(TaskPointDefinition.coordinateDefined(result.undefinedMask,axis)) value else 0.0}
                        val basePose=LocalFrameOperations.toBase(environment,result.copy(pose=fromCoordinates(source),undefinedMask=0))
                        val converted=coordinates(LocalFrameOperations.fromBase(environment,basePose,modifier.index))
                        setPose(fromCoordinates(converted.mapIndexed {axis,value->if(TaskPointDefinition.coordinateDefined(result.undefinedMask,axis)) value else 0.0}))
                    }
                    result=result.copy(local=modifier.index)
                }
                is ConfigurationModifier -> {
                    val flags=modifier.flags; val old=result.configuration
                    result=result.copy(configuration=old.copy(hand=flags.hand ?: old.hand,elbow=flags.elbow ?: old.elbow,
                        wrist=flags.wrist ?: old.wrist,j4=flags.j4 ?: old.j4,j6=flags.j6 ?: old.j6),
                        undefinedMask=result.undefinedMask and TaskPointDefinition.configurationBits(flags).inv())
                }
                is Adjustment -> {
                    val value=values[modifier.operand]
                    if(modifier.toolRelative) {
                        TaskPointDefinition.requireCoordinates(result.undefinedMask)
                        require(modifier.operation!=':') {"Absolute tool offsets are not supported"}
                        val signed=value*if(modifier.operation=='-') -1 else 1
                        val axis=when(modifier.axis%3) {0->if(modifier.axis==3) Vector3.Z else Vector3.X;1->Vector3.Y;else->if(modifier.axis==5) Vector3.X else Vector3.Z}
                        val delta=if(modifier.axis<3) Matrix4.translation(axis*signed) else Matrix4.rotation(axis,signed)
                        setPose(SimulationPoseTransforms.toPose(SimulationPoseTransforms.fromPose(fromCoordinates(adjusted))*delta))
                    } else {
                        if(modifier.operation!=':') require(TaskPointDefinition.coordinateDefined(result.undefinedMask,modifier.axis)) {"Point coordinate is undefined"}
                        adjusted[modifier.axis]=when(modifier.operation) {':'->value; '+'->adjusted[modifier.axis]+value; '-'->adjusted[modifier.axis]-value; else->error("Invalid point adjustment")}
                        result=result.copy(undefinedMask=result.undefinedMask and TaskPointDefinition.coordinateBit(modifier.axis).inv())
                    }
                }
            }
            return result.copy(pose=fromCoordinates(adjusted))
        }
        val first=apply(resolve(base),modifiers)
        val arithmetic=arithmetic ?: return first
        // Native trailing modifiers apply to the right term; the result retains left metadata.
        val rightPoint=apply(resolve(arithmetic.second),rightModifiers)
        val right=coordinates(rightPoint.pose)
        val left=coordinates(first.pose)
        return first.copy(pose=fromCoordinates(left.indices.map {axis->
            if(!TaskPointDefinition.coordinateDefined(rightPoint.undefinedMask,axis)) left[axis]
            else {
                require(TaskPointDefinition.coordinateDefined(first.undefinedMask,axis)) {"Point coordinate is undefined"}
                left[axis]+(if(arithmetic.first=='+') 1 else -1)*right[axis]
            }
        }))
    }
    companion object {
        fun coordinates(p: CartesianPose) = listOf(p.x,p.y,p.z,p.rz,p.ry,p.rx)
        fun fromCoordinates(v: List<Double>): CartesianPose {
            require(v.size == 6 && v.all { it.isFinite() }) { "Invalid point coordinates" }
            require(v.take(3).all { kotlin.math.abs(it) <= 2000 } && v.drop(3).all { kotlin.math.abs(it) <= 360 }) { "Point coordinates outside supported range" }
            return CartesianPose(v[0],v[1],v[2],v[5],v[4],v[3])
        }
    }
}
