package mx.youteachtk.epsonrasimulator.epson.protocol

import mx.youteachtk.epsonrasimulator.runtime.io.DigitalIoAddress
import mx.youteachtk.epsonrasimulator.runtime.task.DigitalInputCondition
import kotlin.math.floor

/** Source-level addresses are numeric expressions; the Boolean tree is never pre-evaluated. */
internal sealed interface EpsonInputCondition {
    data class Input(val address: EpsonNumericExpression,val expected: Boolean): EpsonInputCondition
    data class Not(val operand: EpsonInputCondition): EpsonInputCondition
    data class Binary(val and: Boolean,val left: EpsonInputCondition,val right: EpsonInputCondition): EpsonInputCondition

    fun resolve(variables: Map<String,Double>): DigitalInputCondition {
        fun resolved(node: EpsonInputCondition): DigitalInputCondition = when(node) {
            is Input -> {
                val value=node.address.value(variables)
                require(value.isFinite() && value==floor(value) && value in 0.0..4095.0)
                DigitalInputCondition.Input(DigitalIoAddress(value.toInt()),node.expected)
            }
            is Not -> DigitalInputCondition.Not(resolved(node.operand))
            is Binary -> {
                val a=resolved(node.left);val b=resolved(node.right)
                if(node.and) DigitalInputCondition.And(a,b) else DigitalInputCondition.Or(a,b)
            }
        }
        return resolved(this).also {it.validate()}
    }

    companion object {
        fun render(condition: DigitalInputCondition): String = when(condition) {
            is DigitalInputCondition.Input -> "Sw(${condition.address.value}) = ${if(condition.expected) "On" else "Off"}"
            is DigitalInputCondition.Not -> "Not (${render(condition.operand)})"
            is DigitalInputCondition.And -> "(${render(condition.left)} And ${render(condition.right)})"
            is DigitalInputCondition.Or -> "(${render(condition.left)} Or ${render(condition.right)})"
        }

        fun parse(source: String,names: Set<String>): EpsonInputCondition {
            require(source.length in 1..1024)
            var at=0;var nodes=0
            fun skip() {while(at<source.length && source[at].isWhitespace()) at++}
            fun symbol(c: Char): Boolean {skip();return if(at<source.length && source[at]==c) {at++;true} else false}
            fun word(value: String): Boolean {
                skip()
                val end=at+value.length
                if(end>source.length || !source.regionMatches(at,value,0,value.length,true) ||
                    end<source.length && (source[end].isLetterOrDigit() || source[end]=='_')) return false
                at=end;return true
            }
            fun node(value: EpsonInputCondition): EpsonInputCondition {require(++nodes<=64);return value}
            lateinit var expression: (Int)->EpsonInputCondition
            fun atom(depth: Int): EpsonInputCondition {
                require(depth<16)
                if(word("Not")) {
                    require(symbol('(')) { "Not requires a parenthesized Boolean condition" }
                    val child=expression(depth+1);require(symbol(')'))
                    return node(Not(child))
                }
                if(symbol('(')) return expression(depth+1).also {require(symbol(')'))}
                require(word("Sw") && symbol('('))
                val begin=at;var parentheses=1
                while(at<source.length && parentheses>0) {
                    when(source[at]) {'(' -> {parentheses++;require(parentheses<=32)};')' -> parentheses--}
                    if(parentheses>0) at++
                }
                require(parentheses==0)
                val address=EpsonNumericExpression.parse(source.substring(begin,at),names)
                at++;require(symbol('='))
                val expected=when {word("On")->true;word("Off")->false;else->throw IllegalArgumentException("Expected On or Off")}
                return node(Input(address,expected))
            }
            expression={depth ->
                var value=atom(depth)
                var andLevel: Boolean?=null
                while(true) {
                    val and=when {word("And")->true;word("Or")->false;else->break}
                    require(andLevel==null || andLevel==and) { "Group mixed And/Or explicitly" }
                    andLevel=and
                    value=node(Binary(and,value,atom(depth)))
                }
                value
            }
            val result=expression(0);skip();require(at==source.length)
            // Validate tree depth as well as syntactic parentheses (long same-op chains).
            val pending=ArrayDeque<Pair<EpsonInputCondition,Int>>();pending.add(result to 1)
            while(pending.isNotEmpty()) {
                val (item,depth)=pending.removeLast();require(depth<=16)
                when(item) {
                    is Input -> Unit
                    is Not -> pending.add(item.operand to depth+1)
                    is Binary -> {pending.add(item.left to depth+1);pending.add(item.right to depth+1)}
                }
            }
            return result
        }
    }
}
