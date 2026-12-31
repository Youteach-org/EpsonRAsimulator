package mx.youteachtk.epsonrasimulator.runtime.motion

import mx.youteachtk.epsonrasimulator.domain.JointState
import mx.youteachtk.epsonrasimulator.runtime.task.*

/** Atomic Local/point-attribute state changes and scalar observations. */
object TaskFrameOperations {
    val operations=setOf(TaskMotionOperation.SET_LOCAL,TaskMotionOperation.CLEAR_LOCAL,TaskMotionOperation.SET_J4FLAG,TaskMotionOperation.SET_J6FLAG,TaskMotionOperation.SET_AUTOLJM)
    fun configure(e:TaskMotionEnvironment,c:TaskMotionCommand,v:List<Double>,seed:JointState?):TaskMotionEnvironment = when(c.operation) {
        TaskMotionOperation.CLEAR_LOCAL -> LocalFrameOperations.clear(e,LocalFrameOperations.checkedIndex(v.single()))
        TaskMotionOperation.SET_AUTOLJM -> {require(v.single() in listOf(0.0,1.0));e.copy(autoLjm=v.single()==1.0)}
        TaskMotionOperation.SET_J4FLAG,TaskMotionOperation.SET_J6FLAG -> {
            val value=v.last();require(value.isFinite());val flag=value.toInt();require(flag in -1..127) {"Winding flag outside -1..127"}
            val reference=requireNotNull(c.pointExpression).base as? TaskPointExpression.Base.Reference ?: error("Winding setter requires a stored point")
            val n=if(reference.label!=null) requireNotNull(e.points.entries.singleOrNull {it.value.label.equals(reference.label,true)}).key else {
                val number=v[requireNotNull(reference.operand)];require(number.isFinite() && number==kotlin.math.floor(number) && number in 0.0..999.0);number.toInt()
            }
            val point=requireNotNull(e.points[n]) {"Undefined winding point"};val flags=point.configuration
            val bit=if(c.operation==TaskMotionOperation.SET_J4FLAG) TaskPointDefinition.J4 else TaskPointDefinition.J6
            e.copy(points=e.points+(n to point.copy(configuration=if(c.operation==TaskMotionOperation.SET_J4FLAG) flags.copy(j4=flag.coerceAtLeast(0)) else flags.copy(j6=flag.coerceAtLeast(0)),
                undefinedMask=point.undefinedMask and bit.inv())))
        }
        TaskMotionOperation.SET_LOCAL -> {
            val n=LocalFrameOperations.checkedIndex(v.first());val points=c.pointArguments.map {it.evaluate(v,e,seed)}
            points.forEach {TaskPointDefinition.requireCoordinates(it.undefinedMask)}
            when(points.size) {
                1 -> LocalFrameOperations.define(e,n,points.single())
                3 -> {
                    val poses=points.map {LocalFrameOperations.toBase(e,it)}
                    LocalFrameOperations.define(e,n,LocalFrameOperations.fromAxes(poses[0],poses[1],poses[2],if(c.options=="Y") LocalFrameOperations.AxisAlignment.Y else LocalFrameOperations.AxisAlignment.X))
                }
                4 -> {
                    require(points[0].local==n && points[2].local==n) {"Calibration points must use the destination Local"}
                    val a=points[0].pose;val b=LocalFrameOperations.toBase(e,points[1]);val d=points[2].pose;val f=LocalFrameOperations.toBase(e,points[3])
                    val options=c.options.split(',');val alignment=when {"L" in options->LocalFrameOperations.PairAlignment.LEFT;"R" in options->LocalFrameOperations.PairAlignment.RIGHT;else->LocalFrameOperations.PairAlignment.MIDPOINT}
                    val offset=if("BASEU" in options) LocalFrameOperations.uOffsetFromPairs(a,b,d,f,alignment) else null
                    LocalFrameOperations.define(e,n,LocalFrameOperations.fromPairs(a,b,d,f,alignment),offset)
                }
                else -> error("Invalid Local calibration")
            }
        }
        else -> error("Not a frame operation")
    }
    fun query(e:TaskMotionEnvironment,c:TaskMotionCommand,v:List<Double>,seed:JointState?):Double = when(c.operation) {
        TaskMotionOperation.READ_AUTOLJM -> if(e.autoLjm) 1.0 else 0.0
        TaskMotionOperation.READ_LOCALDEF -> if(LocalFrameOperations.checkedIndex(v.single()) in e.locals) -1.0 else 0.0
        TaskMotionOperation.READ_J4FLAG,TaskMotionOperation.READ_J6FLAG -> {
            val point=requireNotNull(c.pointExpression).evaluate(v,e,seed)
            val bit=if(c.operation==TaskMotionOperation.READ_J4FLAG) TaskPointDefinition.J4 else TaskPointDefinition.J6
            require(point.undefinedMask and bit == 0) {"Point winding attribute is undefined"}
            requireNotNull(if(c.operation==TaskMotionOperation.READ_J4FLAG) point.configuration.j4 else point.configuration.j6) {"Unspecified winding attribute"}.toDouble()
        }
        else -> TaskPointOperations.query(e,c,v,seed)
    }
}
