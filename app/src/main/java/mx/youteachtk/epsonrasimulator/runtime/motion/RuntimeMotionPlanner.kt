package mx.youteachtk.epsonrasimulator.runtime.motion
import mx.youteachtk.epsonrasimulator.domain.CartesianPose
import mx.youteachtk.epsonrasimulator.domain.EpsonRobotCatalog
import mx.youteachtk.epsonrasimulator.domain.JointState
import mx.youteachtk.epsonrasimulator.kinematics.*
import mx.youteachtk.epsonrasimulator.runtime.io.IoState
import mx.youteachtk.epsonrasimulator.runtime.task.*
import kotlin.math.*
/** Pure planning/configuration, with no parser, protocol or live robot callbacks. */
object RuntimeMotionPlanner {
 private fun index(v:Double,max:Int):Int {require(v.isFinite() && v==floor(v) && v in 0.0..max.toDouble());return v.toInt()}
 private fun pose(v:List<Double>):CartesianPose {require(v.size==6 && v.all {it.isFinite()});require(v.take(3).all {abs(it)<=2000} && v.drop(3).all {abs(it)<=360});return CartesianPose(v[0],v[1],v[2],v[5],v[4],v[3])}
 fun configure(e:TaskMotionEnvironment,c:TaskMotionCommand,variables:Map<String,Double>,io:IoState,globals:mx.youteachtk.epsonrasimulator.runtime.data.SpelVariableStore=mx.youteachtk.epsonrasimulator.runtime.data.SpelVariableStore.EMPTY_GLOBAL,preserved:mx.youteachtk.epsonrasimulator.runtime.data.SpelVariableStore=mx.youteachtk.epsonrasimulator.runtime.data.SpelVariableStore.EMPTY_PRESERVED,localFrames:Map<String,TaskLocalFrame> = emptyMap(),seed:JointState?=null):TaskMotionEnvironment {
  require(!c.isMotion);val v=c.operands.map {it.value(variables,io,globals,preserved,localFrames)}
  if(c.operation in TaskFrameOperations.operations) return TaskFrameOperations.configure(e,c,v,seed)
  if(c.operation in TaskPointOperations.writes) return TaskPointOperations.configure(e,c,v,c.textArguments.map {it.value(e,variables,io,globals,preserved,localFrames)})
  return when(c.operation) {
   TaskMotionOperation.DEFINE_POINT -> {
    val pointIndex=c.index ?: index(v.first(),999)
    val coordinates=if(c.index==null) v.drop(1) else v
    e.copy(points=e.points+(pointIndex to (c.pointExpression?.evaluate(v,e,seed) ?: TaskMotionPoint(pose(coordinates),c.local ?: 0,configuration=TaskPointConfiguration.NATIVE_XY)).copy(label=e.points[pointIndex]?.label.orEmpty())))
   }
   TaskMotionOperation.DEFINE_TOOL -> {val tool=SimulationPoseTransforms.fromPose(pose(v));e.copy(tools=e.tools+(c.index!! to tool),tool=if(e.selectedTool==c.index) tool else e.tool)}
   TaskMotionOperation.DEFINE_LOCAL -> LocalFrameOperations.define(e,c.index!!,TaskMotionPoint(pose(v)))
   TaskMotionOperation.SELECT_TOOL -> {val n=index(v.single(),15);e.copy(selectedTool=n,tool=requireNotNull(e.tools[n]) { "Undefined tool" })}
   TaskMotionOperation.SPEED -> e.copy(speedPercent=index(v.single(),100).also {require(it>0)})
   TaskMotionOperation.SPEED_S -> e.copy(linearSpeed=v.single().also {require(it in 0.1..2000.0)})
   TaskMotionOperation.SPEED_R -> e.copy(rotationSpeed=v.single().also {require(it in 0.1..1000.0)})
   TaskMotionOperation.ACCEL_S -> {require(v.all {it.isFinite() && it>0.0});e.copy(linearAcceleration=v[0],linearDeceleration=v.getOrElse(1){v[0]})}
   TaskMotionOperation.ACCEL_R -> {require(v.all {it in 0.1..5000.0});e.copy(rotationAcceleration=v[0],rotationDeceleration=v.getOrElse(1){v[0]})}
   TaskMotionOperation.LOAD_POINTS -> {val file=if(c.textArguments.isEmpty()) c.name else TaskPointOperations.fileName(c.textArguments.single().value(e,variables,io,globals,preserved,localFrames));val loaded=requireNotNull(e.pointTables[file]);val points=(if(c.merge) e.points else emptyMap())+loaded;val labels=points.values.map {it.label.lowercase(java.util.Locale.ROOT)}.filter {it.isNotEmpty()};require(labels.distinct().size==labels.size);e.copy(points=points)}
   else -> error("Motion cannot be applied as configuration")
  }
 }
 fun scale(action:SimAction.MoveJoints,factor:Int):SimAction.MoveJoints {require(factor in 1..100);val duration=ceil(action.durationMillis.toDouble()*100.0/factor);require(duration.isFinite() && duration>=1.0 && duration<Long.MAX_VALUE.toDouble()) { "Scaled motion duration exceeds clock range" };return action.copy(durationMillis=duration.toLong())}
 fun plan(c:TaskMotionCommand,e:TaskMotionEnvironment,variables:Map<String,Double>,io:IoState,seed:JointState,globals:mx.youteachtk.epsonrasimulator.runtime.data.SpelVariableStore=mx.youteachtk.epsonrasimulator.runtime.data.SpelVariableStore.EMPTY_GLOBAL,preserved:mx.youteachtk.epsonrasimulator.runtime.data.SpelVariableStore=mx.youteachtk.epsonrasimulator.runtime.data.SpelVariableStore.EMPTY_PRESERVED,localFrames:Map<String,TaskLocalFrame> = emptyMap()):List<SimAction.MoveJoints> {
  require(c.isMotion);val v=c.operands.map {it.value(variables,io,globals,preserved,localFrames)};val duration=ceil(2000.0*100.0/e.speedPercent).toLong()
  val result=if(c.operation==TaskMotionOperation.GO_JOINTS) listOf(SimAction.MoveJoints(JointState(v.toList()).also {require(v.size==6 && v.indices.all {i->v[i].isFinite() && EpsonRobotCatalog.C4_A601S.joints[i].contains(v[i])})},duration)) else {
   var point=c.pointExpression?.evaluate(v,e,seed) ?: when(c.operation) {TaskMotionOperation.GO_POSE,TaskMotionOperation.MOVE_POSE -> TaskMotionPoint(pose(v),configuration=TaskPointConfiguration.NATIVE_XY);else -> requireNotNull(if(c.name!=null) e.points.values.singleOrNull {it.label.equals(c.name,true)} else e.points[index(v.single(),999)]) { "Undefined motion point" }}
   require(point.coordinatesDefined) {"Point coordinates are undefined"}
   if(c.local!=null) point=point.copy(local=c.local)
   if(e.autoLjm) point=C4LeastJointMotion.convert(point,null,e,seed)
   val target=SimulationFrames.cadToSimulationTransform.inverseRigid()*SimulationPoseTransforms.fromPose(LocalFrameOperations.toBase(e,point))
   planCartesian(seed,e.tool,target,c.operation in setOf(TaskMotionOperation.MOVE_POSE,TaskMotionOperation.MOVE_POINT),duration,e,c.rotation,point.configuration)
  }
  return result.map {scale(it,e.nativeSpeedFactor)}.also {require(it.size in 1..4096)}
 }
 fun planCartesian(seed:JointState,tool:Matrix4,target:Matrix4,linear:Boolean,durationMillis:Long,e:TaskMotionEnvironment,rotation:Boolean=false,configuration:TaskPointConfiguration=TaskPointConfiguration()):List<SimAction.MoveJoints> {
  if(!linear) return listOf(SimAction.MoveJoints(requireNotNull(if(configuration.isSpecified) C4ConfigurationIk.solve(target,seed,tool,configuration) else CartesianJogPath.solve(target,seed,tool,true)) { "Unreachable Cartesian target" },durationMillis))
  // Native Move follows the current elbow/wrist posture and ignores the target's
  // wrist, elbow and winding flags. Winding shells may change along that path.
  val posture=C4ConfigurationIk.configuration(seed)
  require(configuration.hand==null || configuration.hand==posture.hand) { "Move cannot change hand posture; use Go first" }
  val start=C4Kinematics.forward(seed.values).baseToTcp*tool
  val samples=CartesianLinearPath.plan(seed,tool,target) {continuous->
   // Reconstruct exact endpoint shells from the same continuous solution. Native
   // Move ignores stored winding flags, so they cannot request a full-turn jump.
   C4ConfigurationIk.solve(target,continuous,tool,posture) ?: continuous
  };require(samples.size in 1..4096)
  require(samples.all {C4ConfigurationIk.matches(it.joints,posture)}) { "Linear path leaves the current point posture" }
  val distance=(target.translation-start.translation).length
  val duration=maxOf(1.0,distance*1000/e.linearSpeed)
  var profile=if(e.linearAcceleration!=null || rotation) {
   val relative=start.inverseRigid()*target
   val angle=Math.toDegrees(acos(((relative[0,0]+relative[1,1]+relative[2,2]-1)/2).coerceIn(-1.0,1.0)))
   CartesianMotionTiming.plan(if(distance<1e-6) 0.0 else distance,if(angle<1e-6) 0.0 else angle,e.linearSpeed,e.linearAcceleration,e.linearDeceleration,
    if(rotation) requireNotNull(e.rotationSpeed) { "Move ROT requires explicit SpeedR" } else 1.0,e.rotationAcceleration,e.rotationDeceleration,rotation)
  } else null
  if(profile?.durationMillis==0L) profile=null
  profile?.let {original ->
   var prior=seed;var fraction=0.0;var stretch=1.0
   for(sample in samples) {
    require(sample.fraction>fraction)
    for(axis in prior.values.indices) {val speed=requireNotNull(EpsonRobotCatalog.C4_A601S.joints[axis].maxSpeedDegPerSec);stretch=maxOf(stretch,abs(sample.joints[axis]-prior[axis])/(sample.fraction-fraction)*original.maximumFractionPerSecond/speed)}
    prior=sample.joints;fraction=sample.fraction
   }
   val stretched=ceil(original.durationMillis.toDouble()*stretch);require(stretched.isFinite() && stretched<Long.MAX_VALUE.toDouble())
   profile=original.stretchedTo(stretched.toLong())
  }
  var fraction=0.0
  return samples.map {sample ->
   val timing=profile?.let {MotionProfileSlice(it,fraction,sample.fraction)}
   val millis=timing?.durationMillis?.toDouble() ?: ceil(duration*(sample.fraction-fraction)).coerceAtLeast(1.0)
   require(millis.isFinite() && millis>=1.0 && millis<Long.MAX_VALUE.toDouble())
   fraction=sample.fraction
   SimAction.MoveJoints(sample.joints,millis.toLong(),cartesianContinuation=true,timing=timing)
  }
 }
}
