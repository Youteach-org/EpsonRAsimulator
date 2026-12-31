package mx.youteachtk.epsonrasimulator.runtime.task

/** Epson point posture flags; null leaves that attribute unconstrained; XY uses NATIVE_XY. */
data class TaskPointConfiguration(val hand:Int?=null,val elbow:Int?=null,val wrist:Int?=null,val j4:Int?=null,val j6:Int?=null) {
    init { require(listOf(hand,elbow,wrist).all {it==null || it in 1..2}); require(j4==null || j4 in 0..127); require(j6==null || j6 in 0..127) }
    companion object { val NATIVE_XY = TaskPointConfiguration(1,1,1,0,0) }
    val isSpecified:Boolean get()=hand!=null || elbow!=null || wrist!=null || j4!=null || j6!=null
}
