package mx.youteachtk.epsonrasimulator.kinematics

import mx.youteachtk.epsonrasimulator.domain.JointState
import kotlin.math.*

/** Straight TCP position, shortest relative rotation, bounded joint-chord error. */
internal object CartesianLinearPath {
    data class Sample(val joints:JointState,val fraction:Double)
    fun plan(seed:JointState,tool:Matrix4,target:Matrix4,refineEndpoint:((JointState)->JointState)?=null):List<Sample> {
        val start=C4Kinematics.forward(seed.values).baseToTcp*tool
        val delta=target.translation-start.translation
        require(delta.length<=500.0)
        val relative=start.inverseRigid()*target
        val angle=acos(((relative[0,0]+relative[1,1]+relative[2,2]-1)/2).coerceIn(-1.0,1.0))
        val axis=if(angle<1e-8) Vector3(1.0,0.0,0.0) else if(PI-angle>1e-5) {
            Vector3(relative[2,1]-relative[1,2],relative[0,2]-relative[2,0],relative[1,0]-relative[0,1]).normalized()
        } else {
            val k=(0..2).maxBy {relative[it,it]}
            val v=DoubleArray(3);v[k]=sqrt(max(0.0,(relative[k,k]+1)/2))
            require(v[k]>1e-8)
            for(j in 0..2) if(j!=k) v[j]=(relative[k,j]+relative[j,k])/(4*v[k])
            Vector3(v[0],v[1],v[2]).normalized()
        }
        fun pose(t:Double)=Matrix4.translation(delta*t)*start*Matrix4.rotation(axis,angle*180/PI*t)
        val reach=C4Kinematics.chain.joints.sumOf {it.parentToJoint.translation.length}+C4Kinematics.flangeOffsetMm+tool.translation.length
        val result=mutableListOf<Sample>();var solves=0
        fun segment(q:JointState,lo:Double,hi:Double,depth:Int):JointState {
            require(depth<16 && result.size<512 && ++solves<=1024 && !Thread.currentThread().isInterrupted)
            val solved=requireNotNull(CartesianJogPath.solve(pose(hi),q,tool,true))
            val end=if(hi==1.0 && refineEndpoint!=null) refineEndpoint(solved).also {exact->
                require(exact.values.indices.all {abs(exact[it]-solved[it])<=0.02}) { "Endpoint refinement cannot change the continuous joint solution" }
            } else solved
            val radians=q.values.zip(end.values).sumOf {(a,b)->abs(a-b)}*PI/180
            if(reach*radians*radians/8>0.02 || radians*radians/8>0.0001) {
                val mid=(lo+hi)/2
                return segment(segment(q,lo,mid,depth+1),mid,hi,depth+1)
            }
            result+=Sample(end,hi);return end
        }
        var q=seed
        val count=max(ceil(delta.length/20).toInt(),ceil(angle/(PI/18)).toInt()).coerceAtLeast(1)
        for(i in 1..count) q=segment(q,(i-1).toDouble()/count,i.toDouble()/count,0)
        return result
    }
}
