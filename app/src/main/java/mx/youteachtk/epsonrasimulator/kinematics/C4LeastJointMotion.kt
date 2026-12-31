package mx.youteachtk.epsonrasimulator.kinematics

import mx.youteachtk.epsonrasimulator.domain.EpsonRobotCatalog
import mx.youteachtk.epsonrasimulator.domain.JointState
import mx.youteachtk.epsonrasimulator.runtime.motion.LocalFrameOperations
import mx.youteachtk.epsonrasimulator.runtime.task.TaskMotionEnvironment
import mx.youteachtk.epsonrasimulator.runtime.task.TaskMotionPoint
import mx.youteachtk.epsonrasimulator.runtime.task.TaskPointConfiguration
import kotlin.math.abs

/** Epson six-axis LJM: convert point flags relative to a reference joint pose. */
object C4LeastJointMotion {
    fun convert(point:TaskMotionPoint,reference:TaskMotionPoint?,environment:TaskMotionEnvironment,
                seed:JointState?,mode:Int=1):TaskMotionPoint {
        require(mode in 1..4) { "Unsupported LJM orientation mode" }
        fun transform(p:TaskMotionPoint)=SimulationFrames.cadToSimulationTransform.inverseRigid()*
            SimulationPoseTransforms.fromPose(LocalFrameOperations.toBase(environment,p))
        fun flags(q:JointState)=if(q.values.all {abs(it)<1e-9}) TaskPointConfiguration.NATIVE_XY
            else C4ConfigurationIk.captureConfiguration(q)
        fun withinLimits(q:JointState)=q.values.size==6 && q.values.indices.all {
            q[it].isFinite() && EpsonRobotCatalog.C4_A601S.joints[it].contains(q[it])
        }
        require(seed==null || withinLimits(seed)) { "LJM current pose is outside joint limits" }
        val referenceJoints=if(reference==null) requireNotNull(seed) { "LJM requires a reference point or the current robot pose" }
            else {
                val referenceTarget=transform(reference)
                // Here already supplies an exact physical joint state. Reuse it
                // when an explicit reference describes that same pose, including
                // native zero, where generic wrist IK is intentionally ambiguous.
                val current=seed?.takeIf {q->
                    val actual=flags(q);val requested=reference.configuration
                    listOf(requested.hand to actual.hand,requested.elbow to actual.elbow,requested.wrist to actual.wrist,
                        requested.j4 to actual.j4,requested.j6 to actual.j6).all {(wanted,known)->wanted==null || wanted==known} &&
                        (C4Kinematics.forward(q.values).baseToTcp*environment.tool).approximatelyEquals(referenceTarget,1e-8)
                }
                current ?: requireNotNull(C4ConfigurationIk.solve(referenceTarget,seed ?: JointState(List(6){0.0}),environment.tool,reference.configuration)) {
                    "Unreachable LJM reference point"
                }
            }
        require(withinLimits(referenceJoints)) { "LJM reference is outside joint limits" }
        val referenceFlags=flags(referenceJoints)
        require(referenceFlags.hand!=null && referenceFlags.elbow!=null && referenceFlags.wrist!=null) {
            "LJM reference configuration is ambiguous at this singularity"
        }
        val target=transform(point)
        val candidates=mutableListOf<JointState>()
        // Native LJM takes hand/elbow from the reference, even when the target
        // carries different flags. Mode 2 also retains the reference wrist.
        val wrists=if(mode==2) listOf(referenceFlags.wrist) else listOf(1,2)
        for(wrist in wrists) for(j4 in 0..1) for(j6 in 0..2) {
            val requested=referenceFlags.copy(wrist=wrist,j4=j4,j6=j6)
            C4ConfigurationIk.solve(target,referenceJoints,environment.tool,requested)?.let(candidates::add)
        }
        fun displacement(q:JointState,axis:Int)=abs(q[axis]-referenceJoints[axis])
        fun score(q:JointState):List<Double> {
            val primary=when(mode) {1->displacement(q,3);3->displacement(q,4);4->displacement(q,5);else->0.0}
            val total=q.values.indices.sumOf {val d=q[it]-referenceJoints[it];d*d}
            return listOf(primary,total)
        }
        val selected=candidates.minWithOrNull(Comparator {a,b->
            val aScore=score(a);val bScore=score(b)
            var result=0
            for(i in aScore.indices) if(abs(aScore[i]-bScore[i])>1e-8) {
                result=aScore[i].compareTo(bScore[i]);break
            }
            result
        }) ?: throw IllegalArgumentException("No reachable LJM target for the reference posture")
        return point.copy(configuration=C4ConfigurationIk.captureConfiguration(selected),undefinedMask=0)
    }
}
