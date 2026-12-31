package mx.youteachtk.epsonrasimulator.runtime.task

import mx.youteachtk.epsonrasimulator.domain.CartesianPose
import kotlin.math.floor
import mx.youteachtk.epsonrasimulator.domain.JointState
import mx.youteachtk.epsonrasimulator.kinematics.*

/** Operand positions refer to the command's already evaluated numeric values. */
data class TaskPointExpression(
    val base: Base,
    val arithmetic: Pair<Char, Base>? = null,
    val modifiers: List<Modifier> = emptyList(),
    val rightModifiers: List<Modifier> = emptyList()
) {
    val requiresPose:Boolean get()=base==Base.Here || arithmetic?.second==Base.Here
    sealed interface Base {
        data object Here:Base
        data class Reference(val operand: Int? = null, val label: String? = null): Base
        data class Coordinates(val operands: List<Int>): Base
    }
    sealed interface Modifier
    data class Adjustment(val axis: Int, val operation: Char, val operand: Int,val toolRelative:Boolean=false): Modifier
    data class LocalModifier(val index:Int,val convert:Boolean): Modifier {
        init { require(index in 0..15) }
    }
    data class ConfigurationModifier(val flags:TaskPointConfiguration): Modifier

    fun evaluate(values: List<Double>, environment: TaskMotionEnvironment, seed:JointState?=null): TaskMotionPoint {
        fun resolve(base: Base): TaskMotionPoint = when (base) {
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
                val n = values[requireNotNull(base.operand)]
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
                        val source=requireNotNull(environment.locals[result.local]) {"Undefined source Local ${result.local}"}
                        val destination=requireNotNull(environment.locals[modifier.index]) {"Undefined destination Local ${modifier.index}"}
                        setPose(SimulationPoseTransforms.toPose(destination.inverseRigid()*source*SimulationPoseTransforms.fromPose(fromCoordinates(adjusted))))
                    }
                    result=result.copy(local=modifier.index)
                }
                is ConfigurationModifier -> {
                    val flags=modifier.flags; val old=result.configuration
                    result=result.copy(configuration=old.copy(hand=flags.hand ?: old.hand,elbow=flags.elbow ?: old.elbow,
                        wrist=flags.wrist ?: old.wrist,j4=flags.j4 ?: old.j4,j6=flags.j6 ?: old.j6))
                }
                is Adjustment -> {
                    val value=values[modifier.operand]
                    if(modifier.toolRelative) {
                        require(modifier.operation!=':') {"Absolute tool offsets are not supported"}
                        val signed=value*if(modifier.operation=='-') -1 else 1
                        val axis=when(modifier.axis%3) {0->if(modifier.axis==3) Vector3.Z else Vector3.X;1->Vector3.Y;else->if(modifier.axis==5) Vector3.X else Vector3.Z}
                        val delta=if(modifier.axis<3) Matrix4.translation(axis*signed) else Matrix4.rotation(axis,signed)
                        setPose(SimulationPoseTransforms.toPose(SimulationPoseTransforms.fromPose(fromCoordinates(adjusted))*delta))
                    } else adjusted[modifier.axis]=when(modifier.operation) {':'->value; '+'->adjusted[modifier.axis]+value; '-'->adjusted[modifier.axis]-value; else->error("Invalid point adjustment")}
                }
            }
            return result.copy(pose=fromCoordinates(adjusted))
        }
        val first=apply(resolve(base),modifiers)
        val arithmetic=arithmetic ?: return first
        // Native trailing modifiers apply to the right term; the result retains left metadata.
        val right=coordinates(apply(resolve(arithmetic.second),rightModifiers).pose)
        val left=coordinates(first.pose)
        return first.copy(pose=fromCoordinates(left.indices.map {left[it]+(if(arithmetic.first=='+') 1 else -1)*right[it]}))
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
