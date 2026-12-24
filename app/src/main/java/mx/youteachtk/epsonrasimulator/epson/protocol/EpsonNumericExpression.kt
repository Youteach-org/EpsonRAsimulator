package mx.youteachtk.epsonrasimulator.epson.protocol

import java.util.Locale
import mx.youteachtk.epsonrasimulator.runtime.task.TaskNumericExpression

/** Small bounded arithmetic grammar; never evaluates host code or runtime inputs. */
internal sealed interface EpsonNumericExpression {
    fun value(variables: Map<String,Double>): Double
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
    fun runtime(scope: String): TaskNumericExpression = when(this) {
        is Number -> TaskNumericExpression.Number(number)
        is Variable -> TaskNumericExpression.Variable(scope+":"+name)
        is Binary -> TaskNumericExpression.Binary(op,a.runtime(scope),b.runtime(scope))
    }.also {it.validate()}

    fun knownValue(variables: Map<String,Double>): Double? {
        fun known(item: EpsonNumericExpression): Boolean = when(item) {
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
                val key=name.value.lowercase(Locale.ROOT); require(key in names)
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
