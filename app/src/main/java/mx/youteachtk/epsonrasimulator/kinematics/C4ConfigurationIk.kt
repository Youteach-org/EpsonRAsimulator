package mx.youteachtk.epsonrasimulator.kinematics

import mx.youteachtk.epsonrasimulator.domain.EpsonRobotCatalog
import mx.youteachtk.epsonrasimulator.domain.JointState
import mx.youteachtk.epsonrasimulator.runtime.task.TaskPointConfiguration
import kotlin.math.*

/** Bounded analytic branch enumeration for the CAD-derived C4 spherical-wrist chain. */
object C4ConfigurationIk {
    private val limits=EpsonRobotCatalog.C4_A601S.joints
    private fun radians(d:Double)=d*PI/180.0
    private fun degrees(r:Double)=r*180.0/PI
    private fun flag(value:Double):Int?=if(abs(value)<1e-7) null else if(value>0) 1 else 2
    fun configuration(q:JointState):TaskPointConfiguration {
        val a=radians(q[1]);val b=radians(q[2])
        val radial=100.0-250.0*sin(a)+250.0*cos(a+b)
        val side=sign(radial)
        return TaskPointConfiguration(flag(radial),flag(cos(b)*side),flag(-sin(radians(q[4]))*side))
    }
    /** Native flags use half-turn shells, with negative endpoints in the next shell. */
    private fun windingFlag(angle:Double):Int {
        require(angle.isFinite())
        return if(angle>0.0) (ceil(angle/180.0).toInt()-1).coerceAtLeast(0) else floor(-angle/180.0).toInt()
    }
    fun captureConfiguration(q:JointState):TaskPointConfiguration =
        configuration(q).copy(j4=windingFlag(q[3]),j6=windingFlag(q[5]))
    fun matches(q:JointState,requested:TaskPointConfiguration):Boolean {
        val actual=configuration(q)
        return (requested.hand==null || requested.hand==actual.hand) &&
            (requested.elbow==null || requested.elbow==actual.elbow) &&
            (requested.wrist==null || requested.wrist==actual.wrist) &&
            (requested.j4==null || requested.j4==windingFlag(q[3])) &&
            (requested.j6==null || requested.j6==windingFlag(q[5]))
    }
    private fun equivalents(value:Double,axis:Int):List<Double> {
        val limit=limits[axis]
        val boundaries=listOf(limit.minValue,limit.maxValue)+
            if(axis==3 || axis==5) (-2..2).map {180.0*it} else emptyList()
        return (-2..2).map {turn ->
            val candidate=value+360.0*turn
            // Matrix/atan2 round trips can put exact endpoints a few ulps outside
            // their interval. Canonicalize only reconstructed candidates; captured
            // angles and requested winding comparisons remain strictly classified.
            boundaries.firstOrNull {abs(candidate-it)<=1e-10} ?: candidate
        }.filter(limit::contains).distinct()
    }
    fun solve(target:Matrix4,seed:JointState,tool:Matrix4,requested:TaskPointConfiguration):JointState? {
        val flange=target*tool.inverseRigid()
        val wrist=flange.transformPoint(Vector3(0.0,0.0,C4Kinematics.flangeOffsetMm))
        val radial=hypot(wrist.x,wrist.z)
        if(radial<1e-7) return null // Hand singularity does not uniquely determine a requested branch.
        val base=degrees(atan2(-wrist.x,-wrist.z))
        val candidates=mutableListOf<JointState>()
        for(side in listOf(1.0,-1.0)) {
            val q1s=equivalents(base+if(side<0) 180.0 else 0.0,0)
            val x=side*radial-100.0;val y=wrist.y-320.0
            val sine=(x*x+y*y-125000.0)/125000.0
            if(sine < -1.0-1e-9 || sine > 1.0+1e-9) continue
            val first=asin(sine.coerceIn(-1.0,1.0))
            for(q3r in listOf(first,PI-first)) {
                val delta=q3r-PI/2
                val q2=degrees(atan2(y,x)-atan2(sin(delta),1.0+cos(delta))-PI/2)
                for(q1 in q1s) for(q2d in equivalents(q2,1)) for(q3 in equivalents(degrees(q3r),2)) {
                    val pre=Matrix4.rotation(Vector3.Y,q1)*Matrix4.rotation(Vector3.X,q2d+q3)
                    val rot=pre.inverseRigid()*flange
                    val bend=acos(rot[2,2].coerceIn(-1.0,1.0))
                    if(abs(sin(bend))<1e-7) continue // No arbitrary wrist choice at its singularity.
                    val roll=degrees(atan2(rot[0,2],-rot[1,2]))
                    val twist=degrees(atan2(rot[2,0],rot[2,1]))
                    for(flip in listOf(false,true)) {
                        val q5=degrees(bend)*if(flip) -1.0 else 1.0
                        if(!limits[4].contains(q5)) continue
                        for(q4 in equivalents(roll+if(flip) 180.0 else 0.0,3)) for(q6 in equivalents(twist+if(flip) 180.0 else 0.0,5)) {
                            val q=JointState(listOf(q1,q2d,q3,q4,q5,q6))
                            if(matches(q,requested) && (C4Kinematics.forward(q.values).baseToTcp*tool).approximatelyEquals(target,0.005)) candidates+=q
                        }
                    }
                }
            }
        }
        return candidates.minByOrNull {q->q.values.indices.sumOf {i->(q[i]-seed[i]).pow(2)}}
    }
}
