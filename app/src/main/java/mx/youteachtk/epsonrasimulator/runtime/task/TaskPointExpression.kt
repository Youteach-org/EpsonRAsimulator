package mx.youteachtk.epsonrasimulator.runtime.task

import mx.youteachtk.epsonrasimulator.domain.CartesianPose
import kotlin.math.floor
import mx.youteachtk.epsonrasimulator.domain.JointState
import mx.youteachtk.epsonrasimulator.kinematics.*

/** Operand positions refer to the command's already evaluated numeric values. */
data class TaskPointExpression(
    val base: Base,
    val arithmetic: Pair<Char, Base>? = null,
    val adjustments: List<Adjustment> = emptyList(),
    val local: Int? = null,
    val configuration: TaskPointConfiguration = TaskPointConfiguration()
) {
    val requiresPose:Boolean get()=base==Base.Here || arithmetic?.second==Base.Here
    sealed interface Base {
        data object Here:Base
        data class Reference(val operand: Int? = null, val label: String? = null): Base
        data class Coordinates(val operands: List<Int>): Base
    }
    data class Adjustment(val axis: Int, val operation: Char, val operand: Int,val toolRelative:Boolean=false)

    fun evaluate(values: List<Double>, environment: TaskMotionEnvironment, seed:JointState?=null): TaskMotionPoint {
        fun resolve(base: Base): TaskMotionPoint = when (base) {
            Base.Here -> {
                val q=requireNotNull(seed) {"Here requires the current robot pose"}
                require(q[3]>-180 && q[3]<=180 && q[5]>-180 && q[5]<=180) {"Here winding outside supported principal range"}
                val pose=SimulationPoseTransforms.toPose(SimulationFrames.cadToSimulationTransform*C4Kinematics.forward(q.values).baseToTcp*environment.tool)
                val flags=if(q.values.all {kotlin.math.abs(it)<1e-9}) TaskPointConfiguration.NATIVE_XY else C4ConfigurationIk.configuration(q).copy(j4=0,j6=0)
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
        val first = resolve(base)
        val result = coordinates(first.pose).toMutableList()
        // Epson applies trailing adjustments to the last term before point addition/subtraction.
        val adjusted = (arithmetic?.let { coordinates(resolve(it.second).pose) } ?: result).toMutableList()
        adjustments.forEach {
            val value = values[it.operand]
            if(it.toolRelative) {
                require(it.operation!=':') {"Absolute tool offsets are not supported"}
                val signed=value*if(it.operation=='-') -1 else 1
                val axis=when(it.axis%3) {0->if(it.axis==3) Vector3.Z else Vector3.X;1->Vector3.Y;else->if(it.axis==5) Vector3.X else Vector3.Z}
                val delta=if(it.axis<3) Matrix4.translation(axis*signed) else Matrix4.rotation(axis,signed)
                val transformed=SimulationPoseTransforms.toPose(SimulationPoseTransforms.fromPose(fromCoordinates(adjusted))*delta)
                coordinates(transformed).forEachIndexed {i,v->adjusted[i]=v}
            } else adjusted[it.axis] = when(it.operation) { ':' -> value; '+' -> adjusted[it.axis] + value; '-' -> adjusted[it.axis] - value; else -> error("Invalid point adjustment") }
        }
        if(arithmetic==null) result.indices.forEach {result[it]=adjusted[it]}
        else result.indices.forEach {result[it]+=(if(arithmetic.first=='+') 1 else -1)*adjusted[it]}
        return first.copy(pose = fromCoordinates(result), local = local ?: first.local,
            configuration = first.configuration.copy(hand=configuration.hand ?: first.configuration.hand,
                elbow=configuration.elbow ?: first.configuration.elbow, wrist=configuration.wrist ?: first.configuration.wrist))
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
