package mx.youteachtk.epsonrasimulator.epson.protocol

import java.util.Locale
import kotlin.math.floor
import mx.youteachtk.epsonrasimulator.runtime.task.*

/** Bounded static motion expansion plus cooperative runtime numeric/I/O loop functions. */
internal object EpsonStructuredSource {
    private sealed interface Statement {
        data class DoLoop(val before: EpsonInputCondition?,val after: EpsonInputCondition?,val body: List<Statement>): Statement
        data class Exit(val kind: String): Statement
        data class Assign(val name: String,val expression: EpsonNumericExpression): Statement
        data class OutputByte(val port: EpsonNumericExpression,val expression: EpsonNumericExpression): Statement
        data class Loop(val name: String,val start: EpsonNumericExpression,val end: EpsonNumericExpression,
            val step: EpsonNumericExpression,val body: List<Statement>): Statement
        data class Command(val prefix: String,val values: List<EpsonNumericExpression>,val suffix: String=""): Statement
        data class Call(val name: String): Statement
        data class Conditional(val condition: EpsonInputCondition,
            val yes: List<Statement>, val no: List<Statement>): Statement
    }
    private class NeedsRuntime: RuntimeException()

    /** Runtime loops deliberately accept I/O and numeric statements only until motion is resolved at execution time. */
    private fun compileRuntime(body: List<Statement>, types: Map<String,Boolean>, scope: String): List<SimAction> {
        val code=mutableListOf<SimAction>()
        data class LoopScope(val kind: String,val exits: MutableList<Int> = mutableListOf())
        val loops=mutableListOf<LoopScope>()
        fun emit(action: SimAction): Int {require(code.size<4096);code.add(action);return code.lastIndex}
        fun numeric(value: EpsonNumericExpression)=value.runtime(scope)
        fun type(name: String)=if(types.getValue(name)) TaskNumericType.INTEGER else TaskNumericType.REAL
        fun variable(name: String)=TaskNumericExpression.Variable("$scope:$name")
        fun assign(name: String,expression: TaskNumericExpression,numericType: TaskNumericType = type(name),initial: Boolean=false) {
            emit(SimAction.AssignNumeric("$scope:$name",numericType,expression,initial))
        }
        fun patch(index: Int,target: Int) {code[index]=when(val old=code[index]) {
            is SimAction.BranchTo -> old.copy(falseTargetIndex=target)
            is SimAction.JumpTo -> old.copy(targetIndex=target)
            else -> error("Invalid control-flow patch")
        }}
        fun compare(a: TaskNumericExpression,op: NumericComparison,b: TaskNumericExpression)=DigitalInputCondition.Comparison(a,op,b)
        val zero=TaskNumericExpression.Number(0.0)
        types.keys.forEach {assign(it,zero,initial=true)}
        fun compile(statements: List<Statement>) {
            for(s in statements) when(s) {
                is Statement.Assign -> assign(s.name,numeric(s.expression))
                is Statement.OutputByte -> {
                    val port=s.port.value(emptyMap())
                    require(port==floor(port) && port in 0.0..511.0) { "Runtime loop output address must be a static constant" }
                    emit(SimAction.SetOutputByte(port.toInt(),numeric(s.expression)))
                }
                is Statement.Conditional -> {
                    val branch=emit(SimAction.BranchTo(s.condition.resolve(emptyMap(),scope),0))
                    compile(s.yes)
                    val jump=emit(SimAction.JumpTo(0));patch(branch,code.size)
                    compile(s.no);patch(jump,code.size)
                }
                is Statement.Exit -> {
                    val loop=loops.lastOrNull {it.kind==s.kind}
                    requireNotNull(loop) { "Exit ${s.kind} outside matching loop" }
                    loop.exits.add(emit(SimAction.JumpTo(0)))
                }
                is Statement.DoLoop -> {
                    val loop=LoopScope("do");loops.add(loop)
                    val top=code.size
                    val test=s.before?.let {emit(SimAction.BranchTo(it.resolve(emptyMap(),scope),0))}
                    compile(s.body)
                    val bottom=s.after?.let {emit(SimAction.BranchTo(it.resolve(emptyMap(),scope),0))}
                    emit(SimAction.JumpTo(top))
                    test?.let {patch(it,code.size)};bottom?.let {patch(it,code.size)}
                    loop.exits.forEach {patch(it,code.size)};loops.removeAt(loops.lastIndex)
                }
                is Statement.Loop -> {
                    val loop=LoopScope("for");loops.add(loop)
                    val unique=code.size
                    val end="@end$unique";val step="@step$unique";val check="@check$unique"
                    assign(s.name,numeric(s.start))
                    assign(end,numeric(s.end),type(s.name));assign(step,numeric(s.step),type(s.name))
                    // 0 / step validates nonzero without overflowing for small nonzero Real steps.
                    assign(check,TaskNumericExpression.Binary('/',zero,variable(step)),TaskNumericType.REAL)
                    val top=code.size
                    val positive=DigitalInputCondition.And(compare(variable(step),NumericComparison.GREATER,zero),compare(variable(s.name),NumericComparison.LESS_EQUAL,variable(end)))
                    val negative=DigitalInputCondition.And(compare(variable(step),NumericComparison.LESS,zero),compare(variable(s.name),NumericComparison.GREATER_EQUAL,variable(end)))
                    val branch=emit(SimAction.BranchTo(DigitalInputCondition.Or(positive,negative),0))
                    compile(s.body)
                    assign(s.name,TaskNumericExpression.Binary('+',variable(s.name),variable(step)))
                    emit(SimAction.JumpTo(top));patch(branch,code.size)
                    loop.exits.forEach {patch(it,code.size)};loops.removeAt(loops.lastIndex)
                }
                is Statement.Command -> {
                    val prefix=s.prefix.trim().lowercase(Locale.ROOT)
                    require(s.values.size==1 && prefix in setOf("on","off","wait","wait sw(")) {
                        "Runtime loop functions currently support numeric and I/O statements, not motion/configuration"
                    }
                    val value=s.values.single().value(emptyMap())
                    if(prefix=="wait") {
                        require(value.isFinite() && value in 0.0..120.0)
                        emit(SimAction.Delay(kotlin.math.ceil(value*1000).toLong()))
                    } else {
                        require(value==floor(value) && value in 0.0..4095.0)
                        val address=mx.youteachtk.epsonrasimulator.runtime.io.DigitalIoAddress(value.toInt())
                        emit(if(prefix=="wait sw(") SimAction.WaitForInput(address,s.suffix.endsWith("On",true)) else SimAction.SetOutput(address,prefix=="on"))
                    }
                }
                is Statement.Call -> throw IllegalArgumentException("Calls in runtime loop functions require call frames")
            }
        }
        compile(body)
        return code.toList()
    }
    private fun regex(pattern: String)=Regex(pattern,RegexOption.IGNORE_CASE)
    private val function=regex("Function\\s+([A-Za-z_][A-Za-z0-9_]*)")
    private val declaration=regex("(Integer|Real)\\s+(.+)")
    private val loop=regex("For\\s+([A-Za-z_][A-Za-z0-9_]*)\\s*=\\s*(.+?)\\s+To\\s+(.+?)(?:\\s+Step\\s+(.+))?")
    private val next=regex("Next(?:\\s+([A-Za-z_][A-Za-z0-9_]*))?")
    private val assignment=regex("([A-Za-z_][A-Za-z0-9_]*)\\s*=\\s*(.+)")
    private val call=regex("Call\\s+([A-Za-z_][A-Za-z0-9_]*)")
    private val move=regex("(Go|Move)\\s+(JA|XY)\\s*\\((.*)\\)(?:\\s*/(\\d+))?")
    private val pointSet=regex("P(\\d+)\\s*=\\s*XY\\s*\\((.*)\\)(?:\\s*/(\\d+))?")
    private val pointMove=regex("(Go|Move)\\s+([A-Za-z_][A-Za-z0-9_]*)(?:\\s*/(\\d+))?")
    private val localSet=regex("Local\\s+(\\d+)\\s*,\\s*XY\\s*\\((.*)\\)")
    private val toolSet=regex("TLSet\\s+(\\d+)\\s*,\\s*XY\\s*\\((.*)\\)")
    private val input=regex("Wait\\s+Sw\\s*\\((.*)\\)\\s*=\\s*(On|Off)")
    private val conditional=regex("If\\s+(.+)\\s+Then")
    private val elseIf=regex("ElseIf\\s+(.+)\\s+Then")
    private val scalar=regex("(Speed|SpeedS|Tool|Wait|On|Off)\\s+(.+)")
    private val doLoop=regex("Do(?:\\s+(While|Until)\\s+(.+))?")
    private val loopEnd=regex("Loop(?:\\s+(While|Until)\\s+(.+))?")
    private val exitLoop=regex("Exit\\s+(Do|For)")
    private val outputByte=regex("Out\\s+([^,]+),([^,]+)")
    data class Expanded(val sources: Map<String,ByteArray>,val actions: List<SimAction>,val conditions: List<DigitalInputCondition>,val runtimeFunctions: Map<String,List<SimAction>> = emptyMap())
    fun expand(snapshot: Map<String,ByteArray>): Expanded {
        val runtimeFunctions=linkedMapOf<String,List<SimAction>>()
        val actions=mutableListOf<SimAction>()
        val conditions=mutableListOf<DigitalInputCondition>()
        var visits=0; var linesRead=0
        val calls=linkedMapOf<String,MutableSet<String>>()
        fun budget() {require(++visits<=16384)}
        val expanded=snapshot.mapValues { (path,bytes) ->
            if(!path.endsWith(".prg")) return@mapValues bytes
            require(bytes.all { (it.toInt() and 255) in 32..126 || it.toInt() in listOf(9,10,13) })
            val lines=bytes.toString(Charsets.US_ASCII).lineSequence().map {it.substringBefore('\'').trim()}.filter {it.isNotEmpty()}.toList()
            linesRead+=lines.size; require(linesRead<=4096)
            var at=0; val output=StringBuilder()
            while(at<lines.size) {
                val header=requireNotNull(function.matchEntire(lines[at++]))
                val functionName=header.groupValues[1].lowercase(Locale.ROOT)
                require(functionName.length<=64 && functionName !in calls && calls.size<128)
                val functionCalls=mutableSetOf<String>()
                calls[functionName]=functionCalls
                output.append("Function ").append(header.groupValues[1]).append('\n')
                val types=linkedMapOf<String,Boolean>()
                while(at<lines.size) {
                    val decl=declaration.matchEntire(lines[at]) ?: break
                    for(raw in decl.groupValues[2].split(',')) {
                        val name=raw.trim().lowercase(Locale.ROOT)
                        require(Regex("[a-z_][a-z0-9_]{0,63}").matches(name) && name !in types && types.size<128)
                        types[name]=decl.groupValues[1].equals("Integer",true)
                    }
                    at++
                }
                fun expr(text: String)=EpsonNumericExpression.parse(text.trim(),types.keys)
                fun parseBlock(active: Set<String>, depth: Int = 0): List<Statement> {
                    require(active.size<16 && depth<16)
                    val result=mutableListOf<Statement>()
                    while(at<lines.size && !lines[at].equals("Fend",true) && next.matchEntire(lines[at])==null &&
                        loopEnd.matchEntire(lines[at])==null && !lines[at].equals("Else",true) && !lines[at].equals("EndIf",true) && elseIf.matchEntire(lines[at])==null) {
                        val line=lines[at++]
                        val doMatch=doLoop.matchEntire(line)
                        if(doMatch!=null) {
                            fun predicate(m: MatchResult): EpsonInputCondition? {
                                if(m.groupValues[1].isEmpty()) return null
                                val condition=EpsonInputCondition.parse(m.groupValues[2],types.keys)
                                return if(m.groupValues[1].equals("Until",true)) EpsonInputCondition.Not(condition) else condition
                            }
                            val body=parseBlock(active,depth+1)
                            val end=requireNotNull(lines.getOrNull(at)?.let {loopEnd.matchEntire(it)})
                            at++
                            val before=predicate(doMatch);val after=predicate(end)
                            require(before==null || after==null) { "Do loop cannot have both pre and post conditions" }
                            result.add(Statement.DoLoop(before,after,body));continue
                        }
                        val exit=exitLoop.matchEntire(line)
                        if(exit!=null) {result.add(Statement.Exit(exit.groupValues[1].lowercase(Locale.ROOT)));continue}
                        val branch=conditional.matchEntire(line)
                        if(branch!=null) {
                            val arms=mutableListOf<Pair<EpsonInputCondition,List<Statement>>>()
                            var condition=EpsonInputCondition.parse(branch.groupValues[1],types.keys)
                            while(true) {
                                require(depth+arms.size+1<16)
                                arms.add(condition to parseBlock(active,depth+arms.size+1))
                                val following=lines.getOrNull(at)?.let {elseIf.matchEntire(it)} ?: break
                                at++;condition=EpsonInputCondition.parse(following.groupValues[1],types.keys)
                            }
                            var no=if(lines.getOrNull(at)?.equals("Else",true)==true) {at++;parseBlock(active,depth+arms.size)} else emptyList()
                            require(lines.getOrNull(at)?.equals("EndIf",true)==true);at++
                            for((predicate,yes) in arms.asReversed()) no=listOf(Statement.Conditional(predicate,yes,no))
                            result.addAll(no);continue
                        }
                        val forMatch=loop.matchEntire(line)
                        if(forMatch!=null) {
                            val name=forMatch.groupValues[1].lowercase(Locale.ROOT)
                            require(name in types && name !in active)
                            val first=expr(forMatch.groupValues[2]); val last=expr(forMatch.groupValues[3])
                            val step=expr(forMatch.groupValues[4].ifEmpty {"1"})
                            val body=parseBlock(active+name,depth+1)
                            val end=requireNotNull(lines.getOrNull(at)?.let {next.matchEntire(it)})
                            require(end.groupValues[1].isEmpty() || end.groupValues[1].equals(name,true));at++
                            result.add(Statement.Loop(name,first,last,step,body));continue
                        }
                        val assign=assignment.matchEntire(line)
                        val called=call.matchEntire(line)
                        val go=move.matchEntire(line)
                        val wait=input.matchEntire(line)
                        val value=scalar.matchEntire(line)
                        val point=pointSet.matchEntire(line)
                        val pointTarget=pointMove.matchEntire(line)
                        val tool=toolSet.matchEntire(line)
                        val local=localSet.matchEntire(line)
                        val byteOutput=outputByte.matchEntire(line)
                        result.add(when {
                            byteOutput!=null -> Statement.OutputByte(expr(byteOutput.groupValues[1]),expr(byteOutput.groupValues[2]))
                            point!=null || tool!=null || local!=null -> {
                                val m=point ?: tool ?: local!!
                                val args=m.groupValues[2].split(',');require(args.size==6)
                                val prefix=if(point!=null) "P${m.groupValues[1]} = XY(" else "${if(local!=null) "Local" else "TLSet"} ${m.groupValues[1]}, XY("
                                Statement.Command(prefix,args.map(::expr),")"+(point?.groupValues?.get(3)?.takeIf {it.isNotEmpty()}?.let {"/$it"} ?: ""))
                            }
                            line.startsWith("LoadPoints ",true) -> {
                                require(EpsonMotionStatement.parse(line) is EpsonMotionStatement.LoadPoints)
                                Statement.Command(line,emptyList())
                            }
                            pointTarget!=null -> Statement.Command("${pointTarget.groupValues[1]} ${pointTarget.groupValues[2]}"+(pointTarget.groupValues[3].takeIf {it.isNotEmpty()}?.let {"/$it"} ?: ""),emptyList())
                            assign!=null -> {
                                val name=assign.groupValues[1].lowercase(Locale.ROOT);require(name in types && name !in active)
                                Statement.Assign(name,expr(assign.groupValues[2]))
                            }
                            called!=null -> {
                                val name=called.groupValues[1].lowercase(Locale.ROOT)
                                functionCalls.add(name)
                                Statement.Call(name)
                            }
                            go!=null -> {
                                require(go.groupValues[1].equals("Go",true) || go.groupValues[2].equals("XY",true))
                                require(go.groupValues[2].equals("XY",true) || go.groupValues[4].isEmpty())
                                val args=go.groupValues[3].split(',');require(args.size==6)
                                Statement.Command("${go.groupValues[1]} ${go.groupValues[2].uppercase(Locale.ROOT)}(",args.map(::expr),")"+(go.groupValues[4].takeIf {it.isNotEmpty()}?.let {"/$it"} ?: ""))
                            }
                            wait!=null -> Statement.Command("Wait Sw(",listOf(expr(wait.groupValues[1])),") = ${wait.groupValues[2]}")
                            value!=null -> Statement.Command(value.groupValues[1]+" ",listOf(expr(value.groupValues[2])))
                            else -> throw IllegalArgumentException("Unsupported source statement")
                        })
                    }
                    return result
                }
                val statements=parseBlock(emptySet())
                require(lines.getOrNull(at)?.equals("Fend",true)==true);at++
                val savedOutput=output.length;val savedActions=actions.size;val savedConditions=conditions.size
                val variables=types.mapValues {0.0}.toMutableMap()
                fun type(name: String)=if(types.getValue(name)) TaskNumericType.INTEGER else TaskNumericType.REAL
                fun assign(name: String,value: Double) {variables[name]=type(name).checked(value)}
                fun emitAssign(name: String,expression: TaskNumericExpression,initializesLocal: Boolean = false) {
                    require(actions.size<4096)
                    output.append("@Action ").append(actions.size).append('\n')
                    actions.add(SimAction.AssignNumeric(functionName+":"+name,type(name),expression,initializesLocal))
                }
                // Chosen bounded local lifetime: each inlined function entry starts at zero.
                types.keys.forEach {emitAssign(it,TaskNumericExpression.Number(0.0),initializesLocal=true)}
                fun execute(body: List<Statement>) {
                    for(s in body) {
                        budget()
                        when(s) {
                            is Statement.DoLoop, is Statement.Exit -> throw NeedsRuntime()
                            is Statement.OutputByte -> {
                                val port=s.port.value(variables)
                                require(port.isFinite() && port==floor(port) && port in 0.0..511.0) { "Output port must be a static integer in range" }
                                require(actions.size<4096)
                                output.append("@Action ").append(actions.size).append('\n')
                                actions.add(SimAction.SetOutputByte(port.toInt(),s.expression.runtime(functionName,variables)))
                            }
                            is Statement.Assign -> {
                                val expression=s.expression.runtime(functionName,variables)
                                val value=s.expression.knownValue(variables)
                                if(value==null) variables.remove(s.name) else assign(s.name,value)
                                emitAssign(s.name,expression)
                            }
                            is Statement.Call -> output.append("Call ").append(s.name).append('\n')
                            is Statement.Conditional -> {
                                val condition=s.condition.resolve(variables,functionName)
                                val before=variables.toMap()
                                require(conditions.size<4096)
                                output.append("If @").append(conditions.size).append(" Then\n")
                                conditions.add(condition)
                                execute(s.yes)
                                val afterYes=variables.toMap()
                                variables.clear();variables.putAll(before)
                                output.append("Else\n")
                                execute(s.no)
                                // Only values equal on all paths remain static constants.
                                variables.keys.toList().forEach {name -> if(variables[name]!=afterYes[name]) variables.remove(name)}
                                output.append("EndIf\n")
                            }
                            is Statement.Loop -> {
                                if(types[s.name]!=true) throw NeedsRuntime()
                                val start=s.start.knownValue(variables) ?: throw NeedsRuntime()
                                val end=s.end.knownValue(variables) ?: throw NeedsRuntime()
                                val step=s.step.knownValue(variables) ?: throw NeedsRuntime()
                                assign(s.name,start)
                                require(step!=0.0 && step==floor(step) && end==floor(end) && end in -32768.0..32767.0)
                                while(if(step>0) variables.getValue(s.name)<=end else variables.getValue(s.name)>=end) {
                                    budget();emitAssign(s.name,TaskNumericExpression.Number(variables.getValue(s.name)));execute(s.body);assign(s.name,variables.getValue(s.name)+step)
                                }
                                emitAssign(s.name,TaskNumericExpression.Number(variables.getValue(s.name)))
                            }
                            is Statement.Command -> {
                                val values=s.values.map {it.value(variables).also {v->require(v.isFinite())}}
                                fun number(v: Double)=if(v==floor(v) && kotlin.math.abs(v)<1e15) v.toLong().toString() else v.toString()
                                output.append(s.prefix).append(values.joinToString(",",transform=::number)).append(s.suffix).append('\n')
                            }
                        }
                        require(output.length<=1_048_576)
                    }
                }
                fun containsRuntimeControl(body: List<Statement>): Boolean = body.any {when(it) {
                    is Statement.DoLoop, is Statement.Exit -> true
                    is Statement.Loop -> containsRuntimeControl(it.body)
                    is Statement.Conditional -> containsRuntimeControl(it.yes) || containsRuntimeControl(it.no)
                    else -> false
                }}
                try { if(containsRuntimeControl(statements)) throw NeedsRuntime();execute(statements) } catch(_: NeedsRuntime) {
                    while(actions.size>savedActions) actions.removeAt(actions.lastIndex)
                    while(conditions.size>savedConditions) conditions.removeAt(conditions.lastIndex)
                    output.setLength(savedOutput)
                    runtimeFunctions[functionName]=compileRuntime(statements,types,functionName)
                    output.append("@Runtime ").append(functionName).append('\n')
                }
                output.append("Fend\n")
            }
            output.toString().toByteArray(Charsets.US_ASCII)
        }
        // Validate original source, including calls inside zero-iteration loops.
        val depths=mutableMapOf<String,Int>()
        fun depth(name: String, stack: Set<String>): Int {
            require(name !in stack && stack.size<32)
            depths[name]?.let {return it}
            val children=requireNotNull(calls[name])
            val value=1+(children.maxOfOrNull {depth(it,stack+name)} ?: 0)
            require(value<=32)
            depths[name]=value
            return value
        }
        calls.keys.forEach {depth(it,emptySet())}
        return Expanded(expanded,actions.toList(),conditions.toList(),runtimeFunctions.toMap())
    }
}
