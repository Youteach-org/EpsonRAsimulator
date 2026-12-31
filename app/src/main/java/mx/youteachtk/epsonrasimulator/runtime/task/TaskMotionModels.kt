package mx.youteachtk.epsonrasimulator.runtime.task
import mx.youteachtk.epsonrasimulator.domain.CartesianPose
import mx.youteachtk.epsonrasimulator.kinematics.Matrix4

enum class TaskMotionOperation {
 GO_JOINTS,GO_POSE,MOVE_POSE,GO_POINT,MOVE_POINT,DEFINE_POINT,DEFINE_TOOL,DEFINE_LOCAL,LOAD_POINTS,SELECT_TOOL,SPEED,SPEED_S,ACCEL_S,SPEED_R,ACCEL_R,
 SET_LOCAL,CLEAR_LOCAL,SET_J4FLAG,SET_J6FLAG,SET_AUTOLJM,READ_J4FLAG,READ_J6FLAG,READ_AUTOLJM,READ_LOCALDEF,
 SET_COORDINATE,READ_COORDINATE,READ_DISTANCE,READ_POINTDEF,DELETE_POINTS,CLEAR_POINTS,SET_POINTLABEL,READ_POINTNUMBER,COMPARE_TEXT,SAVE_POINTS
}
data class TaskMotionCommand(val operation:TaskMotionOperation,val operands:List<TaskNumericExpression> = emptyList(),
 val index:Int?=null,val local:Int?=null,val name:String?=null,val rotation:Boolean=false,val merge:Boolean=false,val pointExpression:TaskPointExpression?=null,
 val pointArguments:List<TaskPointExpression> = emptyList(),val options:String="",val textArguments:List<TaskStringExpression> = emptyList()) {
 val isQuery:Boolean get()=operation in setOf(TaskMotionOperation.READ_J4FLAG,TaskMotionOperation.READ_J6FLAG,TaskMotionOperation.READ_AUTOLJM,TaskMotionOperation.READ_LOCALDEF,TaskMotionOperation.READ_COORDINATE,TaskMotionOperation.READ_DISTANCE,TaskMotionOperation.READ_POINTDEF,TaskMotionOperation.READ_POINTNUMBER,TaskMotionOperation.COMPARE_TEXT)
 val requiresPose:Boolean get()=pointExpression?.requiresPose==true || pointArguments.any {it.requiresPose}
 val isMotion:Boolean get()=operation in setOf(TaskMotionOperation.GO_JOINTS,TaskMotionOperation.GO_POSE,TaskMotionOperation.MOVE_POSE,TaskMotionOperation.GO_POINT,TaskMotionOperation.MOVE_POINT)
 init {
  textArguments.forEach {it.validate()};operands.forEach {it.validate()};require(local==null || local in 0..15)
  require(!rotation || operation in setOf(TaskMotionOperation.MOVE_POSE,TaskMotionOperation.MOVE_POINT))
  when(operation) {
   TaskMotionOperation.SET_POINTLABEL -> require(operands.size==1 && textArguments.size==1)
   TaskMotionOperation.READ_POINTNUMBER -> require(operands.isEmpty() && textArguments.size==1 && !name.isNullOrBlank())
   TaskMotionOperation.COMPARE_TEXT -> require(operands.isEmpty() && textArguments.size==2 && options in setOf("=","<>","<",">","<=",">=") && !name.isNullOrBlank())
   TaskMotionOperation.SAVE_POINTS -> require(operands.isEmpty() && textArguments.size==1)
   TaskMotionOperation.CLEAR_POINTS -> require(operands.isEmpty())
   TaskMotionOperation.DELETE_POINTS -> require(operands.size in 1..2)
   TaskMotionOperation.SET_COORDINATE -> require(operands.isNotEmpty() && pointExpression!=null && options.toIntOrNull() in 0..5)
   TaskMotionOperation.READ_COORDINATE -> require(pointExpression!=null && !name.isNullOrBlank() && options.toIntOrNull() in 0..5)
   TaskMotionOperation.READ_POINTDEF -> require(pointExpression!=null && !name.isNullOrBlank())
   TaskMotionOperation.READ_DISTANCE -> require(pointArguments.size==2 && !name.isNullOrBlank())
   TaskMotionOperation.SET_LOCAL -> require(operands.isNotEmpty() && pointArguments.size in setOf(1,3,4))
   TaskMotionOperation.SET_J4FLAG,TaskMotionOperation.SET_J6FLAG -> require(operands.isNotEmpty() && pointExpression!=null)
   TaskMotionOperation.READ_J4FLAG,TaskMotionOperation.READ_J6FLAG -> require(pointExpression!=null && !name.isNullOrBlank())
   TaskMotionOperation.READ_AUTOLJM -> require(operands.isEmpty() && !name.isNullOrBlank())
   TaskMotionOperation.GO_JOINTS,TaskMotionOperation.GO_POSE,TaskMotionOperation.MOVE_POSE,TaskMotionOperation.DEFINE_TOOL,TaskMotionOperation.DEFINE_LOCAL -> require(operands.size==6)
   TaskMotionOperation.DEFINE_POINT -> require(if(pointExpression!=null) operands.isNotEmpty() else operands.size==if(index==null) 7 else 6)
   TaskMotionOperation.GO_POINT,TaskMotionOperation.MOVE_POINT -> require(pointExpression!=null || (operands.size==1 && name==null) || (operands.isEmpty() && name!=null && name.length in 1..128))
   TaskMotionOperation.ACCEL_S,TaskMotionOperation.ACCEL_R -> require(operands.size in 1..2)
   TaskMotionOperation.LOAD_POINTS -> require(operands.isEmpty() && (textArguments.size==1 || name!=null && name.length in 1..128))
   else -> require(operands.size==1)
  }
  when(operation) {
   TaskMotionOperation.DEFINE_POINT -> require(index==null || index in 0..999)
   TaskMotionOperation.DEFINE_TOOL,TaskMotionOperation.DEFINE_LOCAL -> require(index!=null && index in 1..15)
   else -> require(index==null)
  }
 }
}
data class TaskMotionPoint(val pose:CartesianPose,val local:Int=0,val label:String="",val configuration:TaskPointConfiguration=TaskPointConfiguration(),val undefinedMask:Int=TaskPointDefinition.SIX_AXIS) {
 init {require(undefinedMask in 0..TaskPointDefinition.ALL_UNDEFINED)}
 val coordinatesDefined:Boolean get()=TaskPointDefinition.coordinatesDefined(undefinedMask)
 constructor(pose:CartesianPose,local:Int=0,label:String="",configuration:TaskPointConfiguration=TaskPointConfiguration(),coordinatesDefined:Boolean):
  this(pose,local,label,configuration,if(coordinatesDefined) TaskPointDefinition.SIX_AXIS else TaskPointDefinition.ALL_UNDEFINED)
 fun copy(pose:CartesianPose=this.pose,local:Int=this.local,label:String=this.label,configuration:TaskPointConfiguration=this.configuration,coordinatesDefined:Boolean):TaskMotionPoint =
  TaskMotionPoint(pose,local,label,configuration,coordinatesDefined)
}
data class PendingPointSave(val file:String,val points:Map<Int,TaskMotionPoint>)
data class TaskMotionEnvironment(
 val tool:Matrix4=Matrix4.identity(),val selectedTool:Int?=null,
 val tools:Map<Int,Matrix4> = mapOf(0 to Matrix4.identity()),val locals:Map<Int,Matrix4> = mapOf(0 to Matrix4.identity()),
 val points:Map<Int,TaskMotionPoint> = emptyMap(),val pointTables:Map<String,Map<Int,TaskMotionPoint>> = emptyMap(),
 val speedPercent:Int=100,val linearSpeed:Double=100.0,val linearAcceleration:Double?=null,val linearDeceleration:Double?=null,
 val rotationSpeed:Double?=null,val rotationAcceleration:Double?=null,val rotationDeceleration:Double?=null,val nativeSpeedFactor:Int=100,
 val localDefinitions:Map<Int,TaskMotionPoint> = emptyMap(),val localUOffsets:Map<Int,Double> = emptyMap(),val autoLjm:Boolean=false,val pendingPointSave:PendingPointSave?=null
) {
 companion object {val DEFAULT=TaskMotionEnvironment()}
 fun snapshot()=copy(pendingPointSave=pendingPointSave?.let {it.copy(points=it.points.toMap())},tools=tools.toMap(),locals=locals.toMap(),localDefinitions=localDefinitions.toMap(),localUOffsets=localUOffsets.toMap(),points=points.toMap(),pointTables=pointTables.mapValues {it.value.toMap()})
}
