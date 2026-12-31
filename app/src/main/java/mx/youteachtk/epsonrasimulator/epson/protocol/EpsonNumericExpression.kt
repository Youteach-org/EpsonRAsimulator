package mx.youteachtk.epsonrasimulator.epson.protocol

import java.util.Locale
import mx.youteachtk.epsonrasimulator.runtime.task.TaskNumericExpression
import mx.youteachtk.epsonrasimulator.runtime.task.TaskMathFunction

/** Bounded arithmetic and input reads. Static evaluation never samples live inputs. */
internal sealed interface EpsonNumericExpression {
    data class MotionQuery(val operation:mx.youteachtk.epsonrasimulator.runtime.task.TaskMotionOperation,val operands:List<EpsonNumericExpression>,val point:mx.youteachtk.epsonrasimulator.runtime.task.TaskPointExpression?=null,
        val points:List<mx.youteachtk.epsonrasimulator.runtime.task.TaskPointExpression> = emptyList(),val options:String="",val texts:List<EpsonStringExpression> = emptyList()):EpsonNumericExpression {
        override fun value(variables:Map<String,Double>):Double=throw IllegalArgumentException("Point/configuration query requires runtime execution")
    }
    data class Intrinsic(val function:TaskMathFunction,val arguments:List<EpsonNumericExpression>):EpsonNumericExpression {
        override fun value(variables:Map<String,Double>)=function.evaluate(arguments.map {it.value(variables)})
    }
    data class UpperBound(val name:String,val dimension:EpsonNumericExpression=Number(1.0)):EpsonNumericExpression {
        override fun value(variables:Map<String,Double>):Double=throw IllegalArgumentException("UBound requires runtime execution")
    }
    data class Indexed(val name:String,val indices:List<EpsonNumericExpression>):EpsonNumericExpression {
        override fun value(variables:Map<String,Double>):Double=throw IllegalArgumentException("Global array requires runtime execution")
    }
    data class UserCall(val name: String,val arguments: List<EpsonNumericExpression>): EpsonNumericExpression {
        override fun value(variables: Map<String,Double>): Double = throw IllegalArgumentException("Function call requires runtime execution")
    }
    fun hasUserCall(): Boolean = when(this) {
        is MotionQuery -> true // Requires ordered execution just like a side-effecting user call.
        is Intrinsic -> arguments.any {it.hasUserCall()}
        is UpperBound -> dimension.hasUserCall()
        is Indexed -> indices.any {it.hasUserCall()}
        is UserCall -> true
        is Binary -> a.hasUserCall() || b.hasUserCall()
        is Input -> address.hasUserCall()
        is Output -> address.hasUserCall()
        else -> false
    }
    fun value(variables: Map<String,Double>): Double
    data class Output(val address: EpsonNumericExpression): EpsonNumericExpression {
        override fun value(variables: Map<String,Double>): Double = throw IllegalArgumentException("Live output cannot be a static operand")
    }
    data class Input(val bytePort: Boolean,val address: EpsonNumericExpression): EpsonNumericExpression {
        override fun value(variables: Map<String,Double>): Double = throw IllegalArgumentException("Live input cannot be a static operand")
    }
    data class Number(val number: Double): EpsonNumericExpression {
        override fun value(variables: Map<String,Double>)=number
    }
    data class Variable(val name: String): EpsonNumericExpression {
        override fun value(variables: Map<String,Double>)=requireNotNull(variables[name])
    }
    data class Binary(val op: Char, val a: EpsonNumericExpression, val b: EpsonNumericExpression): EpsonNumericExpression {
        override fun value(variables: Map<String,Double>): Double {
            val x=a.value(variables); val y=b.value(variables)
            return when(op) { '+'->x+y; '-'->x-y; '*'->x*y; '/'->{require(y!=0.0);x/y}; else->error("operator") }
                .also { require(it.isFinite()) }
        }
    }
    fun runtime(scope: String, variables: Map<String,Double> = emptyMap(), globals:Set<String> = emptySet()): TaskNumericExpression = when(this) {
        is MotionQuery -> throw IllegalArgumentException("Point/configuration query must be lowered to runtime instructions")
        is Intrinsic -> TaskNumericExpression.Intrinsic(function,arguments.map {it.runtime(scope,variables,globals)})
        is UpperBound -> throw IllegalArgumentException("UBound must be lowered to runtime metadata")
        is Indexed -> {require(name in globals);TaskNumericExpression.GlobalElement(name,indices.map {it.runtime(scope,variables,globals)})}
        is UserCall -> throw IllegalArgumentException("Function calls must be lowered to instructions")
        is Output -> {
            val index=address.value(variables)
            require(index.isFinite() && index==kotlin.math.floor(index) && index in 0.0..511.0) { "Output port must be a static integer in range" }
            TaskNumericExpression.OutputByte(index.toInt())
        }
        is Input -> {
            val index=address.value(variables)
            val maximum=if(bytePort) 511.0 else 4095.0
            require(index.isFinite() && index==kotlin.math.floor(index) && index in 0.0..maximum) { "Input address must be a static integer in range" }
            if(bytePort) TaskNumericExpression.InputByte(index.toInt()) else TaskNumericExpression.InputBit(index.toInt())
        }
        is Number -> TaskNumericExpression.Number(number)
        is Variable -> if(name in globals) TaskNumericExpression.GlobalElement(name) else TaskNumericExpression.Variable(scope+":"+name)
        is Binary -> TaskNumericExpression.Binary(op,a.runtime(scope,variables,globals),b.runtime(scope,variables,globals))
    }.also {it.validate()}

    fun knownValue(variables: Map<String,Double>): Double? {
        fun known(item: EpsonNumericExpression): Boolean = when(item) {
            is Intrinsic -> item.arguments.all(::known)
            is MotionQuery, is UpperBound, is Indexed, is Input, is Output, is UserCall -> false
            is Number -> true
            is Variable -> item.name in variables
            is Binary -> known(item.a) && known(item.b)
        }
        return if(known(this)) value(variables) else null
    }

    companion object {
        fun parse(source: String, names: Set<String>): EpsonNumericExpression {
            require(source.length in 1..256)
            var at=0; var nodes=0
            fun skip() { while(at<source.length && source[at].isWhitespace()) at++ }
            fun take(c: Char): Boolean { skip(); return if(at<source.length && source[at]==c) {at++;true} else false }
            lateinit var sum: (Int)->EpsonNumericExpression
            fun atom(depth: Int): EpsonNumericExpression {
                require(depth<32 && ++nodes<=128); skip()
                if(take('+')) return atom(depth+1)
                if(take('-')) return Binary('-',Number(0.0),atom(depth+1))
                if(take('(')) return sum(depth+1).also { require(take(')')) }
                val number=Regex("(?:[0-9]+(?:\\.[0-9]*)?|\\.[0-9]+)(?:[eE][+-]?[0-9]+)?").find(source,at)?.takeIf { it.range.first==at }
                if(number!=null) { at+=number.value.length; return Number(number.value.toDouble().also {require(it.isFinite())}) }
                val name=Regex("[A-Za-z_][A-Za-z0-9_]*").find(source,at)?.takeIf {it.range.first==at}
                require(name!=null); at+=name.value.length
                val key=name.value.lowercase(Locale.ROOT)
                if(key=="pnumber") {
                    require(take('(')) {"PNumber requires a label"}
                    val begin=at;var nesting=1;var quoted=false
                    while(at<source.length && nesting>0) {
                        val character=source[at]
                        if(character=='"') {
                            if(quoted && at+1<source.length && source[at+1]=='"') at++ else quoted=!quoted
                        } else if(!quoted) when(character) {'('->{nesting++;require(nesting<=16)};')'->nesting--}
                        at++
                    }
                    require(nesting==0 && !quoted)
                    val text=source.substring(begin,at-1).trim()
                    val label=if(Regex("[A-Za-z_][A-Za-z0-9_]*").matches(text) && text.lowercase(Locale.ROOT) !in names)
                        EpsonStringExpression.Literal(text)
                    else EpsonStringExpression.parse(text,names) {parse(it,names)}
                    return MotionQuery(mx.youteachtk.epsonrasimulator.runtime.task.TaskMotionOperation.READ_POINTNUMBER,emptyList(),texts=listOf(label))
                }
                if(key in EpsonPointAccessParser.queryNames) {
                    require(take('(')) {"Point query requires arguments"}
                    val start=at;var nesting=1
                    while(at<source.length && nesting>0){when(source[at]){'('->nesting++;')'->nesting--};at++}
                    require(nesting==0)
                    return EpsonPointAccessParser.query(key,source.substring(start,at-1),names) {parse(it,names)}
                }
                if(key in setOf("j4flag","j6flag")) {
                    val operands=mutableListOf<EpsonNumericExpression>()
                    var pointSource="Here"
                    if(take('(')) {
                        val start=at;var nesting=1
                        while(at<source.length && nesting>0){when(source[at]){'('->nesting++;')'->nesting--};at++}
                        require(nesting==0);pointSource=source.substring(start,at-1).trim().ifEmpty {"Here"}
                    }
                    val point=EpsonPointExpressionParser.value(pointSource,{parse(it,names)},operands)
                    return MotionQuery(if(key=="j4flag") mx.youteachtk.epsonrasimulator.runtime.task.TaskMotionOperation.READ_J4FLAG else mx.youteachtk.epsonrasimulator.runtime.task.TaskMotionOperation.READ_J6FLAG,operands,point)
                }
                if(key=="autoljm") return MotionQuery(mx.youteachtk.epsonrasimulator.runtime.task.TaskMotionOperation.READ_AUTOLJM,emptyList())
                if(key=="localdef" && take('(')) {
                    val index=sum(depth+1);require(take(')'))
                    return MotionQuery(mx.youteachtk.epsonrasimulator.runtime.task.TaskMotionOperation.READ_LOCALDEF,listOf(index))
                }
                if(key=="ubound" && take('(')) {
                    skip();val array=Regex("[A-Za-z_][A-Za-z0-9_]*").find(source,at)?.takeIf {it.range.first==at}
                    require(array!=null);at+=array.value.length;val arrayName=array.value.lowercase(Locale.ROOT);require(arrayName in names)
                    val dimension=if(take(',')) sum(depth+1) else Number(1.0);require(take(')'))
                    return UpperBound(arrayName,dimension)
                }
                if((key=="sw" || key=="in" || key=="out") && take('(')) {
                    val address=sum(depth+1);require(take(')'))
                    return if(key=="out") Output(address) else Input(key=="in",address)
                }
                if(take('(')) {
                    val arguments=mutableListOf<EpsonNumericExpression>()
                    if(!take(')')) {
                        do {require(arguments.size<32);arguments.add(sum(depth+1))} while(take(','))
                        require(take(')'))
                    }
                    val intrinsic=TaskMathFunction.entries.firstOrNull {it.name.equals(key,true)}
                    if(intrinsic!=null) {require(arguments.size==intrinsic.arity);return Intrinsic(intrinsic,arguments.toList())}
                    return if(key in names) Indexed(key,arguments.toList()) else UserCall(key,arguments.toList())
                }
                require(key in names)
                return Variable(key)
            }
            fun product(depth: Int): EpsonNumericExpression {
                var value=atom(depth)
                while(true) { val op=when {take('*')->'*';take('/')->'/';else->break}; value=Binary(op,value,atom(depth)) }
                return value
            }
            sum={depth ->
                var value=product(depth)
                while(true) { val op=when {take('+')->'+';take('-')->'-';else->break}; value=Binary(op,value,product(depth)) }
                value
            }
            return sum(0).also { skip();require(at==source.length) }
        }
    }
}
