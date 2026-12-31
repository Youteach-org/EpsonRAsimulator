package mx.youteachtk.epsonrasimulator.epson.protocol

import mx.youteachtk.epsonrasimulator.runtime.task.TaskPointExpression
import java.util.Locale

/** Bounded string syntax for point labels and project filenames. */
internal sealed interface EpsonStringExpression {
    data class Literal(val text:String):EpsonStringExpression
    data class Variable(val name:String):EpsonStringExpression
    data class Concat(val parts:List<EpsonStringExpression>):EpsonStringExpression
    data class PointLabel(val point:TaskPointExpression,val operands:List<EpsonNumericExpression>):EpsonStringExpression

    /** The compiler lowers these in source order before assembling the runtime string. */
    fun numericOperands():List<EpsonNumericExpression> {
        validate()
        val result=mutableListOf<EpsonNumericExpression>()
        fun visit(node:EpsonStringExpression) {when(node) {
            is Concat -> node.parts.forEach(::visit)
            is PointLabel -> result.addAll(node.operands)
            else -> Unit
        }}
        visit(this)
        return result.toList()
    }

    fun validate() {
        var nodes=0;var literalLength=0
        fun budget(depth:Int) {require(depth<=16 && ++nodes<=128) {"String expression exceeds its budget"}}
        fun numeric(node:EpsonNumericExpression,depth:Int) {
            budget(depth)
            val children=when(node) {
                is EpsonNumericExpression.Binary -> listOf(node.a,node.b)
                is EpsonNumericExpression.Intrinsic -> node.arguments
                is EpsonNumericExpression.Indexed -> node.indices
                is EpsonNumericExpression.UserCall -> node.arguments
                is EpsonNumericExpression.MotionQuery -> node.operands
                is EpsonNumericExpression.UpperBound -> listOf(node.dimension)
                is EpsonNumericExpression.Input -> listOf(node.address)
                is EpsonNumericExpression.Output -> listOf(node.address)
                else -> emptyList()
            }
            children.forEach {numeric(it,depth+1)}
        }
        fun visit(node:EpsonStringExpression,depth:Int) {
            budget(depth)
            when(node) {
                is Literal -> {require(node.text.all {it.code<=127});literalLength+=node.text.length;require(literalLength<=255) {"String exceeds 255 ASCII characters"}}
                is Variable -> require(node.name.length<=32 && Regex("[A-Za-z_][A-Za-z0-9_]*\\$").matches(node.name))
                is Concat -> {require(node.parts.size>=2);node.parts.forEach {visit(it,depth+1)}}
                is PointLabel -> {
                    requireStoredPoint(node.point,node.operands.size)
                    node.operands.forEach {numeric(it,depth+1)}
                }
            }
        }
        visit(this,1)
    }

    companion object {
        fun stripComment(source:String):String {
            var quoted=false;var at=0
            while(at<source.length) {
                if(source[at]=='"') {
                    if(quoted && at+1<source.length && source[at+1]=='"') at++ else quoted=!quoted
                } else if(source[at]=='\'' && !quoted) return source.substring(0,at)
                at++
            }
            return source
        }

        fun splitArguments(source:String):List<String> {
            require(source.length<=8192)
            if(source.isBlank()) return emptyList()
            var quoted=false;var nesting=0;var start=0;var at=0
            val parts=mutableListOf<String>()
            while(at<source.length) {
                val character=source[at]
                if(character=='"') {
                    if(quoted && at+1<source.length && source[at+1]=='"') at++ else quoted=!quoted
                } else if(!quoted) when(character) {
                    '('->{nesting++;require(nesting<=32)}
                    ')'->{nesting--;require(nesting>=0)}
                    ','->if(nesting==0) {parts.add(source.substring(start,at).trim());start=at+1;require(parts.size<32)}
                }
                at++
            }
            require(!quoted && nesting==0)
            parts.add(source.substring(start).trim());require(parts.none {it.isEmpty()})
            return parts
        }

        private fun requireStoredPoint(point:TaskPointExpression,operandCount:Int) {
            require(point.arithmetic==null && point.modifiers.isEmpty() && point.rightModifiers.isEmpty()) {"PLabel$ requires a stored point"}
            val reference=point.base as? TaskPointExpression.Base.Reference ?: throw IllegalArgumentException("PLabel$ requires a stored point")
            require((reference.operand!=null) != (reference.label!=null))
            if(reference.label!=null) require(operandCount==0 && reference.label.length in 1..128 && Regex("[A-Za-z_][A-Za-z0-9_]*").matches(reference.label))
            else require(operandCount==1 && reference.operand==0)
        }

        fun parse(source:String,names:Set<String>,numeric:(String)->EpsonNumericExpression):EpsonStringExpression {
            require(source.length in 1..1024) {"String source exceeds its budget"}
            val knownNames=names.map {it.lowercase(Locale.ROOT)}.toSet()
            var at=0
            fun spaces() {while(at<source.length && source[at].isWhitespace()) at++}
            fun take(character:Char):Boolean {spaces();return if(at<source.length && source[at]==character) {at++;true} else false}
            lateinit var sum:(Int)->EpsonStringExpression
            fun atom(depth:Int):EpsonStringExpression {
                require(depth<=16) {"String expression exceeds its nesting budget"}
                spaces();require(at<source.length) {"Expected a string expression"}
                if(take('(')) return sum(depth+1).also {require(take(')'))}
                if(take('"')) {
                    val value=StringBuilder();var closed=false
                    while(at<source.length) {
                        val character=source[at++]
                        if(character=='"') {
                            if(at<source.length && source[at]=='"') {at++;value.append('"')}
                            else {closed=true;break}
                        } else {require(character.code<=127);value.append(character)}
                        require(value.length<=255) {"String literal exceeds 255 ASCII characters"}
                    }
                    require(closed) {"Unterminated string literal"}
                    return Literal(value.toString())
                }
                val match=Regex("[A-Za-z_][A-Za-z0-9_]*\\$").find(source,at)?.takeIf {it.range.first==at}
                require(match!=null) {"Expected a string literal, variable or PLabel$"}
                at+=match.value.length
                val name=match.value.lowercase(Locale.ROOT)
                if(name!="plabel$") {
                    require(name in knownNames && name.length<=32) {"Unknown string variable"}
                    return Variable(name)
                }
                require(take('(')) {"PLabel$ requires a point"}
                val begin=at;var nesting=1
                while(at<source.length && nesting>0) {
                    when(source[at]) {'('->{nesting++;require(depth+nesting-1<=16)};')'->nesting--}
                    at++
                }
                require(nesting==0) {"Unclosed PLabel$ argument"}
                val argument=source.substring(begin,at-1).trim()
                val integerLiteral=Regex("[0-9]+(?:[eE][+-]?[0-9]+)?").matches(argument)
                if(integerLiteral) {
                    val number=argument.toDouble()
                    require(number.isFinite() && number==kotlin.math.floor(number)) {"PLabel$ literal must be an integer"}
                }
                val operands=mutableListOf<EpsonNumericExpression>()
                val point=EpsonPointExpressionParser.value(if(integerLiteral) "P($argument)" else argument,numeric,operands)
                requireStoredPoint(point,operands.size)
                val reference=point.base as TaskPointExpression.Base.Reference
                require(reference.label?.lowercase(Locale.ROOT) !in knownNames) {"Use P(expression) for a numeric point variable"}
                return PointLabel(point,operands.toList())
            }
            sum={depth->
                val parts=mutableListOf(atom(depth))
                while(take('+')) {require(parts.size<128);parts.add(atom(depth))}
                if(parts.size==1) parts.single() else Concat(parts.toList())
            }
            return sum(1).also {spaces();require(at==source.length) {"Unexpected string expression text"};it.validate()}
        }
    }
}
