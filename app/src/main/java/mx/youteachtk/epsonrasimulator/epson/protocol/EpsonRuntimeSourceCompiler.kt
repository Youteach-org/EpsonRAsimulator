package mx.youteachtk.epsonrasimulator.epson.protocol
import mx.youteachtk.epsonrasimulator.epson.protocol.EpsonStructuredSource.FunctionDefinition
import mx.youteachtk.epsonrasimulator.epson.protocol.EpsonStructuredSource.Statement
import mx.youteachtk.epsonrasimulator.runtime.io.DigitalIoAddress
import mx.youteachtk.epsonrasimulator.runtime.task.*
import mx.youteachtk.epsonrasimulator.runtime.data.*
import kotlin.math.ceil
import kotlin.math.floor
internal object EpsonRuntimeSourceCompiler {
 class CompilationBudget {private var visits=0;fun visit() {require(++visits<=16384) { "Function expansion budget exceeded" }}}
 fun compile(entry:FunctionDefinition,functions:Map<String,FunctionDefinition>,budget:CompilationBudget=CompilationBudget(),globals:Set<String> = emptySet(),preserved:Set<String> = emptySet())=Compiler(functions,budget,globals,preserved).run(entry)
 private class Compiler(private val functions:Map<String,FunctionDefinition>,private val budget:CompilationBudget,private val globals:Set<String>,private val preserved:Set<String>) {
  private val code=mutableListOf<SimAction>()
  private var nextId=0
  private val zero=TaskNumericExpression.Number(0.0)
  private data class LoopScope(val kind:String,val exits:MutableList<Int> = mutableListOf())
  private data class Frame(val definition:FunctionDefinition,val scope:String,val stack:Set<String>,val loops:MutableList<LoopScope> = mutableListOf(),val exits:MutableList<Int> = mutableListOf(),val temporaryStrings:MutableList<SpelVariableDeclaration> = mutableListOf())
  fun run(entry:FunctionDefinition):List<SimAction> {function(entry,entry.name,List(entry.parameters.size){zero},emptySet());return code.toList()}
  private fun emit(action:SimAction):Int {require(code.size<4096);code.add(action);return code.lastIndex}
  private fun patch(index:Int,target:Int) {code[index]=when(val old=code[index]) {is SimAction.BranchTo->old.copy(falseTargetIndex=target);is SimAction.JumpTo->old.copy(targetIndex=target);else->error("Invalid patch")}}
  private fun type(f:Frame,n:String)=f.definition.types.getValue(n)
  private fun variable(f:Frame,n:String)=TaskNumericExpression.Variable("${f.scope}:$n")
  private fun assign(f:Frame,n:String,v:TaskNumericExpression,t:TaskNumericType=type(f,n),initial:Boolean=false) {emit(SimAction.AssignNumeric("${f.scope}:$n",t,v,initial))}
  private fun capture(v:TaskNumericExpression,f:Frame):TaskNumericExpression {val n="@temporary${nextId++}";assign(f,n,v,TaskNumericType.DOUBLE);return variable(f,n)}
  private fun captureText(value:TaskStringExpression,f:Frame):TaskStringExpression {
   var name:String
   do {name="_text${nextId++}$"} while(name in f.definition.arrays || f.temporaryStrings.any {it.name==name})
   f.temporaryStrings.add(SpelVariableDeclaration(name,SpelVariableType.STRING))
   require(f.temporaryStrings.size+f.definition.arrays.values.count {it.type==SpelVariableType.STRING}<=200) {"String temporary budget exceeded"}
   val target=TaskArrayReference(name,f.scope)
   emit(SimAction.AssignText(target,value))
   return TaskStringExpression.Stored(target)
  }
  private fun text(value:EpsonStringExpression,f:Frame):TaskStringExpression=when(value) {
   is EpsonStringExpression.Literal -> TaskStringExpression.Literal(value.text)
   is EpsonStringExpression.Variable -> TaskStringExpression.Stored(reference(value.name,f))
   is EpsonStringExpression.PointLabel -> {
    val operands=value.operands.map {numeric(it,f).let {v->if(value.operands.any {it.hasUserCall()}) capture(v,f) else v}}
    TaskStringExpression.PointLabel(value.point,operands)
   }
   is EpsonStringExpression.Concat -> {
    val capture=value.numericOperands().any {it.hasUserCall()}
    TaskStringExpression.Concat(value.parts.map {part->text(part,f).let {if(capture && part !is EpsonStringExpression.Literal) captureText(it,f) else it}})
   }
  }
  private fun texts(values:List<EpsonStringExpression>,f:Frame):List<TaskStringExpression> {
   val capture=values.any {it.numericOperands().any {v->v.hasUserCall()}}
   return values.map {text(it,f).let {v->if(capture) captureText(v,f) else v}}
  }
  private fun function(d:FunctionDefinition,scope:String,args:List<TaskNumericExpression>,stack:Set<String>):TaskNumericExpression? {
   budget.visit()
   require(d.name !in stack && stack.size<32) { "Recursive functions are not supported" };require(args.size==d.parameters.size)
   val f=Frame(d,scope,stack+d.name)
   val entry=emit(SimAction.EnterLocalFrame(scope,d.arrays.values.toList(),d.types.size))
   d.types.keys.forEach {assign(f,it,zero,initial=true)}
   d.parameters.zip(args).forEach {(p,v)->assign(f,p.name,v,p.type)}
   statements(d.body,f);f.exits.forEach {patch(it,code.size)};emit(SimAction.LeaveLocalFrame(scope))
   code[entry]=(code[entry] as SimAction.EnterLocalFrame).copy(declarations=d.arrays.values.toList()+f.temporaryStrings)
   return d.returnType?.let {variable(f,d.name)}
  }
  private fun call(name:String,args:List<EpsonNumericExpression>,f:Frame,needsValue:Boolean):TaskNumericExpression? {
   val d=requireNotNull(functions[name]);require(!needsValue || d.returnType!=null) { "Void function cannot return a value" };require(d.parameters.size==args.size)
   val values=args.map {capture(numeric(it,f),f)}
   return function(d,"@call${nextId++}",values,f.stack)
  }
  private fun reference(name:String,f:Frame)=TaskArrayReference(name,localScope=if(name in f.definition.arrays) f.scope else null,preserved=name in preserved && name !in f.definition.arrays)
  private fun numeric(v:EpsonNumericExpression,f:Frame):TaskNumericExpression=when(v) {
   is EpsonNumericExpression.MotionQuery -> {
    val operands=v.operands.map {capture(numeric(it,f),f)}
    val result="${f.scope}:@query${nextId++}"
    val textArguments=texts(v.texts,f)
    emit(SimAction.ExecuteMotion(TaskMotionCommand(v.operation,operands,name=result,pointExpression=v.point,pointArguments=v.points,options=v.options,textArguments=textArguments)))
    TaskNumericExpression.Variable(result)
   }
   is EpsonNumericExpression.Intrinsic -> TaskNumericExpression.Intrinsic(v.function,v.arguments.map {numeric(it,f).let {n->if(v.hasUserCall()) capture(n,f) else n}})
   is EpsonNumericExpression.Indexed -> TaskNumericExpression.StoredElement(reference(v.name,f),v.indices.map {numeric(it,f).let {n->if(v.hasUserCall()) capture(n,f) else n}})
   is EpsonNumericExpression.UpperBound -> TaskNumericExpression.ArrayUpperBound(reference(v.name,f),numeric(v.dimension,f))
   is EpsonNumericExpression.Variable -> if(v.name in preserved && v.name !in f.definition.types) TaskNumericExpression.StoredElement(reference(v.name,f)) else v.runtime(f.scope,globals=globals-f.definition.types.keys)
   is EpsonNumericExpression.UserCall -> requireNotNull(call(v.name,v.arguments,f,true))
   is EpsonNumericExpression.Binary -> {val a=numeric(v.a,f);val saved=if(v.hasUserCall()) capture(a,f) else a;TaskNumericExpression.Binary(v.op,saved,numeric(v.b,f))}
   else -> v.runtime(f.scope,globals=globals-f.definition.types.keys)
  }
  private fun comparison(a:TaskNumericExpression,op:NumericComparison,b:TaskNumericExpression)=DigitalInputCondition.Comparison(a,op,b)
  private fun hasCalls(v:EpsonInputCondition):Boolean=when(v) {
   is EpsonInputCondition.Comparison -> v.left.hasUserCall() || v.right.hasUserCall()
   is EpsonInputCondition.Input -> v.address.hasUserCall()
   is EpsonInputCondition.Not -> hasCalls(v.operand)
   is EpsonInputCondition.Binary -> hasCalls(v.left) || hasCalls(v.right)
  }
  private fun condition(v:EpsonInputCondition,f:Frame):DigitalInputCondition =
   if(hasCalls(v)) capturedCondition(v,f) else plainCondition(v,f)
  private fun plainCondition(v:EpsonInputCondition,f:Frame):DigitalInputCondition=when(v) {
   is EpsonInputCondition.Comparison -> comparison(numeric(v.left,f),v.operator,numeric(v.right,f))
   is EpsonInputCondition.Input -> v.resolve(emptyMap(),f.scope,globals-f.definition.types.keys)
   is EpsonInputCondition.Not -> DigitalInputCondition.Not(plainCondition(v.operand,f))
   is EpsonInputCondition.Binary -> if(v.and) DigitalInputCondition.And(plainCondition(v.left,f),plainCondition(v.right,f)) else DigitalInputCondition.Or(plainCondition(v.left,f),plainCondition(v.right,f))
  }
  private fun capturedCondition(v:EpsonInputCondition,f:Frame):DigitalInputCondition=when(v) {
   is EpsonInputCondition.Comparison -> {val a=capture(numeric(v.left,f),f);val b=capture(numeric(v.right,f),f);comparison(a,v.operator,b)}
   is EpsonInputCondition.Input -> {val input=v.resolve(emptyMap(),f.scope,globals-f.definition.types.keys) as DigitalInputCondition.Input;comparison(capture(TaskNumericExpression.InputBit(input.address.value),f),NumericComparison.EQUAL,TaskNumericExpression.Number(if(input.expected) 1.0 else 0.0))}
   is EpsonInputCondition.Not -> DigitalInputCondition.Not(capturedCondition(v.operand,f))
   is EpsonInputCondition.Binary -> {val a=capturedCondition(v.left,f);val b=capturedCondition(v.right,f);if(v.and) DigitalInputCondition.And(a,b) else DigitalInputCondition.Or(a,b)}
  }
  private fun motion(s:Statement.Command,f:Frame):TaskMotionCommand {
   val prefix=s.prefix.trim().lowercase(java.util.Locale.ROOT)
   val captures=s.values.any {it.hasUserCall()} || s.texts.any {it.numericOperands().any {v->v.hasUserCall()}}
   val values=s.values.map {numeric(it,f).let {v->if(captures) capture(v,f) else v}}
   val textArguments=texts(s.texts,f)
   when(prefix) {
    "@plabel" -> return TaskMotionCommand(TaskMotionOperation.SET_POINTLABEL,values,textArguments=textArguments)
    "@savepoints" -> return TaskMotionCommand(TaskMotionOperation.SAVE_POINTS,textArguments=textArguments)
    "@loadpoints" -> return TaskMotionCommand(TaskMotionOperation.LOAD_POINTS,merge=s.suffix.equals("Merge",true),textArguments=textArguments)
    "@coordinate" -> return TaskMotionCommand(TaskMotionOperation.SET_COORDINATE,values,pointExpression=s.pointArguments.single(),options=s.suffix)
    "@pdel" -> return TaskMotionCommand(TaskMotionOperation.DELETE_POINTS,values)
    "@clearpoints" -> return TaskMotionCommand(TaskMotionOperation.CLEAR_POINTS)
   }
   val frameOperations=mapOf("@local" to TaskMotionOperation.SET_LOCAL,"@localclr" to TaskMotionOperation.CLEAR_LOCAL,"@autoljm" to TaskMotionOperation.SET_AUTOLJM,"@j4flag" to TaskMotionOperation.SET_J4FLAG,"@j6flag" to TaskMotionOperation.SET_J6FLAG)
   frameOperations[prefix]?.let {operation -> return TaskMotionCommand(operation,values,pointExpression=if(prefix in setOf("@j4flag","@j6flag")) s.pointArguments.single() else null,
       pointArguments=if(prefix=="@local") s.pointArguments else emptyList(),options=s.suffix)}
   s.pointExpression?.let { return TaskMotionCommand(when(prefix) {"@point-set" -> TaskMotionOperation.DEFINE_POINT; "@point-move" -> TaskMotionOperation.MOVE_POINT; else -> TaskMotionOperation.GO_POINT},values,rotation=s.suffix=="ROT",pointExpression=it) }
   val scalar=mapOf("speed" to TaskMotionOperation.SPEED,"speeds" to TaskMotionOperation.SPEED_S,"speedr" to TaskMotionOperation.SPEED_R,"accels" to TaskMotionOperation.ACCEL_S,"accelr" to TaskMotionOperation.ACCEL_R,"tool" to TaskMotionOperation.SELECT_TOOL)
   scalar[prefix]?.let {return TaskMotionCommand(it,values)}
   val suffix=Regex("\\)(?:/(\\d+))?(?:\\s+(ROT))?",RegexOption.IGNORE_CASE).matchEntire(s.suffix)
   if(prefix=="p(") return TaskMotionCommand(TaskMotionOperation.DEFINE_POINT,values,
       local=requireNotNull(suffix).groupValues[1].takeIf {it.isNotEmpty()}?.toInt())
   Regex("(go|move)\\s+(ja|xy|p)\\(").matchEntire(prefix)?.let {
    val linear=it.groupValues[1]=="move";val kind=it.groupValues[2]
    require(kind!="ja" || !linear)
    val op=when(kind) {"ja"->TaskMotionOperation.GO_JOINTS;"p"->if(linear) TaskMotionOperation.MOVE_POINT else TaskMotionOperation.GO_POINT;else->if(linear) TaskMotionOperation.MOVE_POSE else TaskMotionOperation.GO_POSE}
    val tail=requireNotNull(suffix)
    return TaskMotionCommand(op,values,local=tail.groupValues[1].takeIf {v->v.isNotEmpty()}?.toInt(),rotation=tail.groupValues[2].isNotEmpty())
   }
   Regex("p(\\d+)\\s*=\\s*xy\\(").matchEntire(prefix)?.let {return TaskMotionCommand(TaskMotionOperation.DEFINE_POINT,values,index=it.groupValues[1].toInt(),local=requireNotNull(suffix).groupValues[1].takeIf {v->v.isNotEmpty()}?.toInt())}
   Regex("(tlset|local)\\s+(\\d+),\\s*xy\\(").matchEntire(prefix)?.let {return TaskMotionCommand(if(it.groupValues[1]=="tlset") TaskMotionOperation.DEFINE_TOOL else TaskMotionOperation.DEFINE_LOCAL,values,index=it.groupValues[2].toInt())}
   return when(val raw=EpsonMotionStatement.parse(s.prefix)) {
    is EpsonMotionStatement.LoadPoints -> TaskMotionCommand(TaskMotionOperation.LOAD_POINTS,name=raw.file,merge=raw.merge)
    is EpsonMotionStatement.Move -> TaskMotionCommand(if(raw.linear) TaskMotionOperation.MOVE_POINT else TaskMotionOperation.GO_POINT,raw.point?.let {listOf(TaskNumericExpression.Number(it.toDouble()))} ?: emptyList(),local=raw.local,name=raw.label,rotation=raw.rot)
    else -> throw IllegalArgumentException("Unsupported runtime motion statement")
   }
  }
  private fun statements(body:List<Statement>,f:Frame) {
   for(s in body) {
    budget.visit()
    when(s) {
    is Statement.AssignText -> emit(SimAction.AssignText(reference(s.name,f),text(s.expression,f)))
    is Statement.Resize -> {val bounds=s.bounds.map {capture(numeric(it,f),f)};emit(SimAction.ResizeArray(reference(s.name,f),bounds,s.preserve))}
    is Statement.AssignGlobal -> {
     val indices=s.indices.map {capture(numeric(it,f),f)}
     emit(SimAction.AssignArray(reference(s.name,f),indices,numeric(s.expression,f)))
    }
    is Statement.Assign -> assign(f,s.name,numeric(s.expression,f))
    is Statement.OutputByte -> {val port=s.port.value(emptyMap());require(port==floor(port) && port in 0.0..511.0);emit(SimAction.SetOutputByte(port.toInt(),numeric(s.expression,f)))}
    is Statement.Call -> call(s.name,s.arguments,f,false)
    is Statement.Conditional -> {val branch=emit(SimAction.BranchTo(condition(s.condition,f),0));statements(s.yes,f);val jump=emit(SimAction.JumpTo(0));patch(branch,code.size);statements(s.no,f);patch(jump,code.size)}
    is Statement.Exit -> {if(s.kind=="function") f.exits.add(emit(SimAction.JumpTo(0))) else {val loop=requireNotNull(f.loops.lastOrNull {it.kind==s.kind});loop.exits.add(emit(SimAction.JumpTo(0)))}}
    is Statement.DoLoop -> {
     val loop=LoopScope("do");f.loops.add(loop);val top=code.size
     val test=s.before?.let {emit(SimAction.BranchTo(condition(it,f),0))};statements(s.body,f)
     val bottom=s.after?.let {emit(SimAction.BranchTo(condition(it,f),0))};emit(SimAction.JumpTo(top))
     test?.let {patch(it,code.size)};bottom?.let {patch(it,code.size)};loop.exits.forEach {patch(it,code.size)};f.loops.removeAt(f.loops.lastIndex)
    }
    is Statement.Loop -> {
     val loop=LoopScope("for");f.loops.add(loop);val unique=nextId++;val end="@end$unique";val step="@step$unique";val check="@check$unique"
     assign(f,s.name,numeric(s.start,f));assign(f,end,numeric(s.end,f),type(f,s.name));assign(f,step,numeric(s.step,f),type(f,s.name))
     assign(f,check,TaskNumericExpression.Binary('/',zero,variable(f,step)),TaskNumericType.DOUBLE)
     val top=code.size
     val positive=DigitalInputCondition.And(comparison(variable(f,step),NumericComparison.GREATER,zero),comparison(variable(f,s.name),NumericComparison.LESS_EQUAL,variable(f,end)))
     val negative=DigitalInputCondition.And(comparison(variable(f,step),NumericComparison.LESS,zero),comparison(variable(f,s.name),NumericComparison.GREATER_EQUAL,variable(f,end)))
     val branch=emit(SimAction.BranchTo(DigitalInputCondition.Or(positive,negative),0));statements(s.body,f)
     assign(f,s.name,TaskNumericExpression.Binary('+',variable(f,s.name),variable(f,step)));emit(SimAction.JumpTo(top));patch(branch,code.size)
     loop.exits.forEach {patch(it,code.size)};f.loops.removeAt(f.loops.lastIndex)
    }
    is Statement.Command -> {
     val prefix=s.prefix.trim().lowercase(java.util.Locale.ROOT)
     if(prefix !in setOf("on","off","wait","wait sw(")) {emit(SimAction.ExecuteMotion(motion(s,f)));continue}
     require(s.values.size==1)
     val value=s.values.single().value(emptyMap())
     if(prefix=="wait") {require(value.isFinite() && value in 0.0..120.0);emit(SimAction.Delay(ceil(value*1000).toLong()))}
     else {require(value==floor(value) && value in 0.0..4095.0);val address=DigitalIoAddress(value.toInt());emit(if(prefix=="wait sw(") SimAction.WaitForInput(address,s.suffix.endsWith("On",true)) else SimAction.SetOutput(address,prefix=="on"))}
    }
    }
   }
  }
 }
}
