package mx.youteachtk.epsonrasimulator.epson.protocol

import java.util.Locale
import mx.youteachtk.epsonrasimulator.runtime.data.*
import kotlin.math.floor
import mx.youteachtk.epsonrasimulator.runtime.task.*

/** Bounded static motion expansion plus cooperative runtime numeric/I/O loop functions. */
internal object EpsonStructuredSource {
    internal sealed interface Statement {
        data class DoLoop(val before: EpsonInputCondition?,val after: EpsonInputCondition?,val body: List<Statement>): Statement
        data class Exit(val kind: String): Statement
        data class Resize(val name:String,val bounds:List<EpsonNumericExpression>,val preserve:Boolean):Statement
        data class AssignGlobal(val name:String,val indices:List<EpsonNumericExpression>,val expression:EpsonNumericExpression):Statement
        data class Assign(val name: String,val expression: EpsonNumericExpression): Statement
        data class AssignText(val name:String,val expression:EpsonStringExpression):Statement
        data class OutputByte(val port: EpsonNumericExpression,val expression: EpsonNumericExpression): Statement
        data class Loop(val name: String,val start: EpsonNumericExpression,val end: EpsonNumericExpression,
            val step: EpsonNumericExpression,val body: List<Statement>): Statement
        data class Command(val prefix: String,val values: List<EpsonNumericExpression>,val suffix: String="",val pointExpression:TaskPointExpression?=null,val pointArguments:List<TaskPointExpression> = emptyList(),val texts:List<EpsonStringExpression> = emptyList()): Statement
        data class Call(val name: String,val arguments: List<EpsonNumericExpression> = emptyList(),val explicitArguments: Boolean = false): Statement
        data class Conditional(val condition: EpsonInputCondition,
            val yes: List<Statement>, val no: List<Statement>): Statement
    }
    private val intrinsicNames=setOf("in","out","sw","ubound","abs","sin","cos","sqr","atan2","localdef","j4flag","j6flag","autoljm","pnumber","plabel$")+EpsonPointAccessParser.queryNames
    private fun numericType(name:String)=TaskNumericType.valueOf(name.uppercase(Locale.ROOT))
    private fun variableType(name:String)=SpelVariableType.valueOf(name.uppercase(Locale.ROOT))
    private class NeedsRuntime: RuntimeException()

    internal data class Parameter(val name: String,val type: TaskNumericType)
    internal data class FunctionDefinition(val name: String,val parameters: List<Parameter>,val returnType: TaskNumericType?,
        val types: Map<String,TaskNumericType>,val body: List<Statement>,val arrays:Map<String,SpelVariableDeclaration> = emptyMap())
    private fun splitExpressions(text: String): List<String> {
        if(text.isBlank()) return emptyList()
        require(text.length<=8192)
        val result=mutableListOf<String>();var depth=0;var start=0
        text.forEachIndexed { index,c ->
            when(c) {
                '(' -> {depth++;require(depth<=32)}
                ')' -> {depth--;require(depth>=0)}
                ',' -> if(depth==0) {result.add(text.substring(start,index).trim());start=index+1;require(result.size<32)}
            }
        }
        require(depth==0)
        result.add(text.substring(start).trim());require(result.none {it.isEmpty()})
        return result
    }
    private fun regex(pattern: String)=Regex(pattern,RegexOption.IGNORE_CASE)
    private val function=regex("Function\\s+([A-Za-z_][A-Za-z0-9_]*)(?:\\s*\\((.*)\\))?(?:\\s+As\\s+(Integer|Real|Double))?")
    private val declaration=regex("(Integer|Real|Double|String)\\s+(.+)")
    private val loop=regex("For\\s+([A-Za-z_][A-Za-z0-9_]*)\\s*=\\s*(.+?)\\s+To\\s+(.+?)(?:\\s+Step\\s+(.+))?")
    private val next=regex("Next(?:\\s+([A-Za-z_][A-Za-z0-9_]*))?")
    private val assignment=regex("([A-Za-z_][A-Za-z0-9_]*)\\s*=\\s*(.+)")
    private val call=regex("Call\\s+([A-Za-z_][A-Za-z0-9_]*)(?:\\s*\\((.*)\\))?")
    private val move=regex("(Go|Move)\\s+(JA|XY)\\s*\\((.*)\\)(?:\\s*/(\\d+))?(?:\\s+(ROT))?")
    private val pointSet=regex("P(\\d+)\\s*=\\s*XY\\s*\\((.*)\\)(?:\\s*/(\\d+))?")
    private val indexedPointSet=regex("P\\s*\\((.+)\\)\\s*=\\s*XY\\s*\\((.*)\\)(?:\\s*/(\\d+))?")
    private val indexedPointMove=regex("(Go|Move)\\s+P\\s*\\((.+)\\)(?:\\s*/(\\d+))?(?:\\s+(ROT))?")
    private val pointMove=regex("(Go|Move)\\s+([A-Za-z_][A-Za-z0-9_]*)(?:\\s*/(\\d+))?(?:\\s+(ROT))?")
    private val localSet=regex("Local\\s+(\\d+)\\s*,\\s*XY\\s*\\((.*)\\)")
    private val toolSet=regex("TLSet\\s+(\\d+)\\s*,\\s*XY\\s*\\((.*)\\)")
    private val input=regex("Wait\\s+Sw\\s*\\((.*)\\)\\s*=\\s*(On|Off)")
    private val conditional=regex("If\\s+(.+)\\s+Then")
    private val elseIf=regex("ElseIf\\s+(.+)\\s+Then")
    private val scalar=regex("(Speed|SpeedS|SpeedR|Tool|Wait|On|Off)\\s+(.+)")
    private val acceleration=regex("(AccelS|AccelR)\\s+(.+)")
    private val doLoop=regex("Do(?:\\s+(While|Until)\\s+(.+))?")
    private val loopEnd=regex("Loop(?:\\s+(While|Until)\\s+(.+))?")
    private val exitLoop=regex("Exit\\s+(Do|For|Function)")
    private val outputByte=regex("Out\\s+(.+)")
    data class Expanded(val sources: Map<String,ByteArray>,val actions: List<SimAction>,val conditions: List<DigitalInputCondition>,val runtimeFunctions: Map<String,List<SimAction>> = emptyMap(),val requiredArguments: Set<String> = emptySet(), val globals:List<SpelVariableDeclaration> = emptyList(),val preserved:Set<String> = emptySet())
    fun expand(snapshot: Map<String,ByteArray>): Expanded {
        var sourceLines=0
        val globals=linkedMapOf<String,SpelVariableDeclaration>()
        val preserved=linkedSetOf<String>()
        val globalDeclaration=regex("Global(?:\\s+(Preserve))?\\s+(Integer|Real|Double)\\s+(.+)")
        for((path,bytes) in snapshot) if(path.endsWith(".prg")) {
            var inside=false
            for(raw in bytes.toString(Charsets.US_ASCII).lineSequence()) {
                val line=EpsonStringExpression.stripComment(raw).trim()
                if(line.isNotEmpty()) require(++sourceLines<=4096) {"Source line budget exceeded"}
                if(function.matches(line)) inside=true
                if(line.equals("Fend",true)) inside=false
                val match=globalDeclaration.matchEntire(line) ?: continue
                require(!inside) {"Global declarations must be outside functions"}
                for(text in splitExpressions(match.groupValues[3])) {
                    val item=requireNotNull(regex("([A-Za-z_][A-Za-z0-9_]{0,31})(?:\\s*\\((.*)\\))?").matchEntire(text))
                    val bounds=if(item.groups[2]==null) emptyList() else splitExpressions(item.groupValues[2]).map {require(Regex("[0-9]+").matches(it));it.toInt()}.also {require(it.isNotEmpty())}
                    val declaration=SpelVariableDeclaration(item.groupValues[1],variableType(match.groupValues[2]),bounds)
                    require(declaration.name.lowercase(Locale.ROOT) !in intrinsicNames)
                    if(match.groupValues[1].isNotEmpty()) preserved.add(declaration.name.lowercase(Locale.ROOT))
                    require(globals.putIfAbsent(declaration.name.lowercase(Locale.ROOT),declaration)==null) {"Duplicate global"}
                }
            }
        }
        SpelVariableStore(SpelVariableLifetime.GLOBAL).declare(*globals.filterKeys {it !in preserved}.values.toTypedArray())
        SpelVariableStore(SpelVariableLifetime.PRESERVED).declare(*globals.filterKeys {it in preserved}.values.toTypedArray())
        val runtimeFunctions=linkedMapOf<String,List<SimAction>>()
        val definitions=linkedMapOf<String,FunctionDefinition>()
        val pendingRuntime=linkedSetOf<String>()
        val callSites=mutableListOf<Pair<String,Int>>()
        val actions=mutableListOf<SimAction>()
        val conditions=mutableListOf<DigitalInputCondition>()
        var visits=0; var linesRead=0
        val calls=linkedMapOf<String,MutableSet<String>>()
        fun budget() {require(++visits<=16384)}
        val expanded=snapshot.mapValues { (path,bytes) ->
            if(!path.endsWith(".prg")) return@mapValues bytes
            require(bytes.all { (it.toInt() and 255) in 32..126 || it.toInt() in listOf(9,10,13) })
            val lines=bytes.toString(Charsets.US_ASCII).lineSequence().map {EpsonStringExpression.stripComment(it).trim()}.filter {it.isNotEmpty() && globalDeclaration.matchEntire(it)==null}.toList()
            linesRead+=lines.size; require(linesRead<=4096)
            var at=0; val output=StringBuilder()
            while(at<lines.size) {
                val header=requireNotNull(function.matchEntire(lines[at++]))
                val functionName=header.groupValues[1].lowercase(Locale.ROOT)
                require(functionName !in intrinsicNames && functionName !in globals && functionName.length<=64 && functionName !in calls && calls.size<128)
                val functionCalls=mutableSetOf<String>()
                calls[functionName]=functionCalls
                output.append("Function ").append(header.groupValues[1]).append('\n')
                val parameters=header.groupValues[2].takeIf {it.isNotBlank()}?.split(',')?.map { raw ->
                    val p=requireNotNull(regex("(?:ByVal\\s+)?([A-Za-z_][A-Za-z0-9_]{0,63})\\s+As\\s+(Integer|Real|Double)").matchEntire(raw.trim())) {
                        "Only scalar ByVal Integer/Real/Double parameters are supported"
                    }
                    Parameter(p.groupValues[1].lowercase(Locale.ROOT),numericType(p.groupValues[2]))
                }.orEmpty()
                require(parameters.size<=32 && parameters.map {it.name}.distinct().size==parameters.size)
                val returnType=header.groupValues[3].takeIf {it.isNotEmpty()}?.let(::numericType)
                val types=linkedMapOf<String,TaskNumericType>()
                val arrays=linkedMapOf<String,SpelVariableDeclaration>()
                parameters.forEach {require(it.name !in intrinsicNames);types[it.name]=it.type}
                if(returnType!=null) {require(functionName !in types);types[functionName]=returnType}
                while(at<lines.size) {
                    val decl=declaration.matchEntire(lines[at]) ?: break
                    for(raw in splitExpressions(decl.groupValues[2])) {
                        val item=requireNotNull(regex("([A-Za-z_][A-Za-z0-9_]{0,63}\\$?)(?:\\s*\\((.*)\\))?").matchEntire(raw))
                        val name=item.groupValues[1].lowercase(Locale.ROOT)
                        require(name !in intrinsicNames && name !in types && name !in arrays && types.size+arrays.size<128)
                        if(decl.groupValues[1].equals("String",true)) {
                            require(name.endsWith('$') && item.groups[2]==null) {"Only scalar String locals are supported"}
                            arrays[name]=SpelVariableDeclaration(name,SpelVariableType.STRING)
                        } else if(item.groups[2]==null) {require(!name.endsWith('$'));types[name]=numericType(decl.groupValues[1])}
                        else {
                            val bounds=splitExpressions(item.groupValues[2]).map {require(Regex("[0-9]+").matches(it));it.toInt()};require(bounds.isNotEmpty())
                            arrays[name]=SpelVariableDeclaration(name,variableType(decl.groupValues[1]),bounds)
                        }
                    }
                    at++
                }
                require(SpelVariableStore(SpelVariableLifetime.LOCAL).declare(*arrays.values.toTypedArray()).numericCellCount+types.size<=2000)
                fun register(value: EpsonNumericExpression) {
                    when(value) {
                        is EpsonNumericExpression.MotionQuery -> {value.operands.forEach(::register);value.texts.forEach {it.numericOperands().forEach(::register)}}
                        is EpsonNumericExpression.Indexed -> {val d=requireNotNull(arrays[value.name] ?: globals[value.name]);require(value.name !in types && d.upperBounds.size==value.indices.size && value.indices.isNotEmpty());value.indices.forEach(::register)}
                        is EpsonNumericExpression.UpperBound -> {val d=requireNotNull(arrays[value.name] ?: globals[value.name]);require(value.name !in types && d.upperBounds.isNotEmpty());register(value.dimension)}
                        is EpsonNumericExpression.Variable -> if(value.name !in types) require((arrays[value.name] ?: globals.getValue(value.name)).upperBounds.isEmpty())
                        is EpsonNumericExpression.UserCall -> {functionCalls.add(value.name);callSites.add(value.name to value.arguments.size);value.arguments.forEach(::register)}
                        is EpsonNumericExpression.Binary -> {register(value.a);register(value.b)}
                        is EpsonNumericExpression.Intrinsic -> value.arguments.forEach(::register)
                        is EpsonNumericExpression.Input -> register(value.address)
                        is EpsonNumericExpression.Output -> register(value.address)
                        else -> Unit
                    }
                }
                fun expr(text: String)=EpsonNumericExpression.parse(text.trim(),types.keys+arrays.keys+globals.keys).also(::register)
                fun textExpr(text:String)=EpsonStringExpression.parse(text.trim(),types.keys+arrays.keys+globals.keys,::expr)
                fun registerCondition(value: EpsonInputCondition) {
                    when(value) {
                        is EpsonInputCondition.Comparison -> {register(value.left);register(value.right)}
                        is EpsonInputCondition.Input -> register(value.address)
                        is EpsonInputCondition.Not -> registerCondition(value.operand)
                        is EpsonInputCondition.Binary -> {registerCondition(value.left);registerCondition(value.right)}
                    }
                }
                fun parseCondition(text: String)=EpsonInputCondition.parse(text,types.keys+arrays.keys+globals.keys).also(::registerCondition)
                fun arguments(text: String): List<EpsonNumericExpression> {
                    return splitExpressions(text).map(::expr)
                }
                fun parseBlock(active: Set<String>, depth: Int = 0): List<Statement> {
                    require(active.size<16 && depth<16)
                    val result=mutableListOf<Statement>()
                    while(at<lines.size && !lines[at].equals("Fend",true) && next.matchEntire(lines[at])==null &&
                        loopEnd.matchEntire(lines[at])==null && !lines[at].equals("Else",true) && !lines[at].equals("EndIf",true) && elseIf.matchEntire(lines[at])==null) {
                        val line=lines[at++]
                        val textAssignment=regex("([A-Za-z_][A-Za-z0-9_]*\\$)\\s*=\\s*(.+)").matchEntire(line)
                        if(textAssignment!=null) {
                            val name=textAssignment.groupValues[1].lowercase(Locale.ROOT)
                            require(arrays[name]?.type==SpelVariableType.STRING && arrays.getValue(name).upperBounds.isEmpty())
                            result.add(Statement.AssignText(name,textExpr(textAssignment.groupValues[2])));continue
                        }
                        val pointText=regex("(SavePoints|LoadPoints|PLabel)\\s+(.+)").matchEntire(line)
                        if(pointText!=null) {
                            val operation=pointText.groupValues[1].lowercase(Locale.ROOT)
                            // Keep existing literal loads on the static validation path;
                            // computed filenames and newly normalized forms run at execution.
                            if(operation=="loadpoints" && EpsonMotionStatement.parse(line) is EpsonMotionStatement.LoadPoints) {
                                result.add(Statement.Command(line,emptyList()));continue
                            }
                            val args=EpsonStringExpression.splitArguments(pointText.groupValues[2])
                            if(operation=="plabel") {
                                require(args.size==2)
                                result.add(Statement.Command("@plabel",listOf(expr(args[0])),texts=listOf(textExpr(args[1]))))
                            } else {
                                require(args.size==1 || operation=="loadpoints" && args.size==2 && args[1].equals("Merge",true))
                                result.add(Statement.Command("@$operation",emptyList(),suffix=if(args.size==2) "Merge" else "",texts=listOf(textExpr(args[0]))))
                            }
                            continue
                        }
                        val doMatch=doLoop.matchEntire(line)
                        if(doMatch!=null) {
                            fun predicate(m: MatchResult): EpsonInputCondition? {
                                if(m.groupValues[1].isEmpty()) return null
                                val condition=parseCondition(m.groupValues[2])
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
                            var condition=parseCondition(branch.groupValues[1])
                            while(true) {
                                require(depth+arms.size+1<16)
                                arms.add(condition to parseBlock(active,depth+arms.size+1))
                                val following=lines.getOrNull(at)?.let {elseIf.matchEntire(it)} ?: break
                                at++;condition=parseCondition(following.groupValues[1])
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
                        val resized=regex("Redim\\s+(?:(Preserve)\\s+)?([A-Za-z_][A-Za-z0-9_]*)\\s*\\((.*)\\)").matchEntire(line)
                        if(resized!=null) {
                            val name=resized.groupValues[2].lowercase(Locale.ROOT);require(name !in types)
                            val declaration=requireNotNull(arrays[name] ?: globals[name]);val bounds=arguments(resized.groupValues[3])
                            require(declaration.upperBounds.isNotEmpty() && bounds.size==declaration.upperBounds.size)
                            result.add(Statement.Resize(name,bounds,resized.groupValues[1].isNotEmpty()));continue
                        }
                        val globalAssign=regex("([A-Za-z_][A-Za-z0-9_]*)(?:\\s*\\((.*)\\))?\\s*=\\s*(.+)").matchEntire(line)
                        if(globalAssign!=null && globalAssign.groupValues[1].lowercase(Locale.ROOT) in (globals.keys+arrays.keys) && globalAssign.groupValues[1].lowercase(Locale.ROOT) !in types) {
                            val name=globalAssign.groupValues[1].lowercase(Locale.ROOT)
                            val indices=if(globalAssign.groups[2]==null) emptyList() else arguments(globalAssign.groupValues[2])
                            require(indices.size==(arrays[name] ?: globals.getValue(name)).upperBounds.size && (globalAssign.groups[2]==null)==indices.isEmpty())
                            result.add(Statement.AssignGlobal(name,indices,expr(globalAssign.groupValues[3])));continue
                        }
                        val accessStatement=EpsonPointAccessParser.statement(line,::expr)
                        if(accessStatement!=null) {result.add(accessStatement);continue}
                        val frameStatement=EpsonFrameStatementParser.parse(line,::expr)
                        if(frameStatement!=null) {result.add(frameStatement);continue}
                        val pointExpression=EpsonPointExpressionParser.parse(line,::expr)
                        if(pointExpression!=null) {result.add(pointExpression);continue}
                        val assign=assignment.matchEntire(line)
                        val called=call.matchEntire(line)
                        val go=move.matchEntire(line)
                        val wait=input.matchEntire(line)
                        val value=scalar.matchEntire(line)
                        val point=pointSet.matchEntire(line)
                        val indexedPoint=indexedPointSet.matchEntire(line)
                        val indexedTarget=indexedPointMove.matchEntire(line)
                        val pointTarget=pointMove.matchEntire(line)
                        val tool=toolSet.matchEntire(line)
                        val local=localSet.matchEntire(line)
                        val byteOutput=outputByte.matchEntire(line)
                        val accel=acceleration.matchEntire(line)
                        result.add(when {
                            indexedPoint!=null -> {
                                val args=arguments(indexedPoint.groupValues[2]);require(args.size==6)
                                Statement.Command("P(",listOf(expr(indexedPoint.groupValues[1]))+args,
                                    ")"+(indexedPoint.groupValues[3].takeIf {it.isNotEmpty()}?.let {"/$it"} ?: ""))
                            }
                            indexedTarget!=null -> {
                                require(indexedTarget.groupValues[4].isEmpty() || indexedTarget.groupValues[1].equals("Move",true))
                                Statement.Command("${indexedTarget.groupValues[1]} P(",listOf(expr(indexedTarget.groupValues[2])),
                                    ")"+(indexedTarget.groupValues[3].takeIf {it.isNotEmpty()}?.let {"/$it"} ?: "")+
                                        if(indexedTarget.groupValues[4].isNotEmpty()) " ROT" else "")
                            }
                            accel!=null -> {val args=arguments(accel.groupValues[2]);require(args.size in 1..2);Statement.Command(accel.groupValues[1]+" ",args)}
                            byteOutput!=null -> {val args=arguments(byteOutput.groupValues[1]);require(args.size==2);Statement.OutputByte(args[0],args[1])}
                            point!=null || tool!=null || local!=null -> {
                                val m=point ?: tool ?: local!!
                                val args=splitExpressions(m.groupValues[2]);require(args.size==6)
                                val prefix=if(point!=null) "P${m.groupValues[1]} = XY(" else "${if(local!=null) "Local" else "TLSet"} ${m.groupValues[1]}, XY("
                                Statement.Command(prefix,args.map(::expr),")"+(point?.groupValues?.get(3)?.takeIf {it.isNotEmpty()}?.let {"/$it"} ?: ""))
                            }
                            line.startsWith("LoadPoints ",true) -> {
                                require(EpsonMotionStatement.parse(line) is EpsonMotionStatement.LoadPoints)
                                Statement.Command(line,emptyList())
                            }
                            pointTarget!=null -> Statement.Command("${pointTarget.groupValues[1]} ${pointTarget.groupValues[2]}"+(pointTarget.groupValues[3].takeIf {it.isNotEmpty()}?.let {"/$it"} ?: "")+(if(pointTarget.groupValues[4].isNotEmpty()) " ROT" else ""),emptyList())
                            assign!=null -> {
                                val name=assign.groupValues[1].lowercase(Locale.ROOT);require(name in types && name !in active)
                                Statement.Assign(name,expr(assign.groupValues[2]))
                            }
                            called!=null -> {
                                val name=called.groupValues[1].lowercase(Locale.ROOT)
                                functionCalls.add(name)
                                val args=arguments(called.groupValues[2])
                                callSites.add(name to args.size)
                                Statement.Call(name,args,called.groups[2]!=null)
                            }
                            go!=null -> {
                                require(go.groupValues[5].isEmpty() || go.groupValues[1].equals("Move",true))
                                require(go.groupValues[1].equals("Go",true) || go.groupValues[2].equals("XY",true))
                                require(go.groupValues[2].equals("XY",true) || go.groupValues[4].isEmpty())
                                val args=splitExpressions(go.groupValues[3]);require(args.size==6)
                                Statement.Command("${go.groupValues[1]} ${go.groupValues[2].uppercase(Locale.ROOT)}(",args.map(::expr),")"+(go.groupValues[4].takeIf {it.isNotEmpty()}?.let {"/$it"} ?: "")+(if(go.groupValues[5].isNotEmpty()) " ROT" else ""))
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
                definitions[functionName]=FunctionDefinition(functionName,parameters,returnType,types.toMap(),statements,arrays.toMap())
                val savedOutput=output.length;val savedActions=actions.size;val savedConditions=conditions.size
                val variables=types.mapValues {0.0}.toMutableMap()
                fun type(name: String)=types.getValue(name)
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
                            is Statement.Resize, is Statement.AssignGlobal, is Statement.AssignText -> throw NeedsRuntime()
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
                                if(types[s.name]!=TaskNumericType.INTEGER) throw NeedsRuntime()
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
                                if(s.pointExpression!=null || s.prefix.startsWith('@')) throw NeedsRuntime()
                                val values=s.values.map {(it.knownValue(variables) ?: throw NeedsRuntime()).also {v->require(v.isFinite())}}
                                fun number(v: Double)=if(v==floor(v) && kotlin.math.abs(v)<1e15) v.toLong().toString() else v.toString()
                                output.append(s.prefix).append(values.joinToString(",",transform=::number)).append(s.suffix).append('\n')
                            }
                        }
                        require(output.length<=1_048_576)
                    }
                }
                fun hasCalls(value: EpsonInputCondition): Boolean = when(value) {
                    is EpsonInputCondition.Comparison -> value.left.hasUserCall() || value.right.hasUserCall()
                    is EpsonInputCondition.Input -> value.address.hasUserCall()
                    is EpsonInputCondition.Not -> hasCalls(value.operand)
                    is EpsonInputCondition.Binary -> hasCalls(value.left) || hasCalls(value.right)
                }
                fun containsRuntimeControl(body: List<Statement>): Boolean = body.any {when(it) {
                    is Statement.Resize, is Statement.AssignGlobal, is Statement.AssignText, is Statement.DoLoop, is Statement.Exit -> true
                    is Statement.Assign -> it.expression.hasUserCall()
                    is Statement.OutputByte -> it.port.hasUserCall() || it.expression.hasUserCall()
                    is Statement.Call -> it.explicitArguments || it.arguments.isNotEmpty()
                    is Statement.Command -> it.prefix.startsWith('@') || it.pointExpression!=null || it.prefix.trim().equals("P(",true) ||
                        Regex("(Go|Move) P\\(",RegexOption.IGNORE_CASE).matches(it.prefix) || it.values.any {v -> v.hasUserCall()}
                    is Statement.Loop -> it.start.hasUserCall() || it.end.hasUserCall() || it.step.hasUserCall() || containsRuntimeControl(it.body)
                    is Statement.Conditional -> hasCalls(it.condition) || containsRuntimeControl(it.yes) || containsRuntimeControl(it.no)
                }}
                try { if(arrays.isNotEmpty() || globals.isNotEmpty() || parameters.isNotEmpty() || returnType!=null || containsRuntimeControl(statements)) throw NeedsRuntime();execute(statements) } catch(_: NeedsRuntime) {
                    while(actions.size>savedActions) actions.removeAt(actions.lastIndex)
                    while(conditions.size>savedConditions) conditions.removeAt(conditions.lastIndex)
                    output.setLength(savedOutput)
                    pendingRuntime.add(functionName)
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
        callSites.forEach { (name,count) -> require(definitions.getValue(name).parameters.size==count) { "Wrong function argument count" } }
        var changed=true
        while(changed) {changed=false;calls.forEach {(name,children)->if(name !in pendingRuntime && children.any {it in pendingRuntime}) {pendingRuntime.add(name);changed=true}}}
        var runtimeSize=0
        val compilationBudget=EpsonRuntimeSourceCompiler.CompilationBudget()
        pendingRuntime.forEach { name ->
            val code=EpsonRuntimeSourceCompiler.compile(definitions.getValue(name),definitions,compilationBudget,globals.keys,preserved)
            runtimeSize+=code.size;require(runtimeSize<=16384) { "Runtime function compilation budget exceeded" }
            runtimeFunctions[name]=code
        }
        val rewritten=expanded.mapValues {(_,bytes) ->
            val output=StringBuilder();var skip=false
            for(line in bytes.toString(Charsets.US_ASCII).lineSequence()) {
                val header=Regex("Function\\s+([A-Za-z_][A-Za-z0-9_]*)",RegexOption.IGNORE_CASE).matchEntire(line.trim())
                if(header!=null) {skip=header.groupValues[1].lowercase(Locale.ROOT) in pendingRuntime;output.append(line).append('\n');if(skip) output.append("@Runtime ").append(header.groupValues[1].lowercase(Locale.ROOT)).append('\n')}
                else if(line.trim().equals("Fend",true)) {output.append(line).append('\n');skip=false}
                else if(!skip) output.append(line).append('\n')
            }
            output.toString().toByteArray(Charsets.US_ASCII)
        }
        return Expanded(rewritten,actions.toList(),conditions.toList(),runtimeFunctions.toMap(),definitions.filterValues {it.parameters.isNotEmpty()}.keys.toSet(),globals.values.toList(),preserved.toSet())
    }
}
