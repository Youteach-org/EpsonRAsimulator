package mx.youteachtk.epsonrasimulator.runtime.task

/** Bounded, pure arithmetic over one task's local values. No I/O or host evaluation. */
sealed interface TaskNumericExpression {
    data class Number(val number: Double): TaskNumericExpression
    data class Variable(val name: String): TaskNumericExpression
    data class Binary(val op: Char,val left: TaskNumericExpression,val right: TaskNumericExpression): TaskNumericExpression

    fun validate() {
        val pending=ArrayDeque<Pair<TaskNumericExpression,Int>>();pending.add(this to 1)
        var nodes=0
        while(pending.isNotEmpty()) {
            val (item,depth)=pending.removeLast()
            require(++nodes<=128 && depth<=64) { "Numeric expression exceeds its budget" }
            when(item) {
                is Number -> require(item.number.isFinite())
                is Variable -> require(item.name.length in 1..130)
                is Binary -> {require(item.op in "+-*/");pending.add(item.left to depth+1);pending.add(item.right to depth+1)}
            }
        }
    }
    fun value(variables: Map<String,Double>): Double {
        validate()
        fun evaluate(item: TaskNumericExpression): Double = when(item) {
            is Number -> item.number
            is Variable -> requireNotNull(variables[item.name]) { "Uninitialized numeric local" }
            is Binary -> {
                val a=evaluate(item.left);val b=evaluate(item.right)
                when(item.op) {
                    '+' -> a+b; '-' -> a-b; '*' -> a*b
                    '/' -> {require(b!=0.0) { "Division by zero" };a/b}
                    else -> error("Invalid arithmetic operator")
                }
            }
        }.also {require(it.isFinite()) { "Non-finite arithmetic result" }}
        return evaluate(this)
    }
}

enum class TaskNumericType {
    INTEGER, REAL;
    fun checked(value: Double): Double {
        require(value.isFinite()) { "Non-finite numeric assignment" }
        return when(this) {
            INTEGER -> {require(value==kotlin.math.floor(value) && value in -32768.0..32767.0) { "Integer assignment outside signed 16-bit whole-number range" };value}
            REAL -> value.toFloat().also {require(it.isFinite()) { "Real assignment overflow" }}.toDouble()
        }
    }
}

enum class NumericComparison {
    EQUAL, NOT_EQUAL, LESS, LESS_EQUAL, GREATER, GREATER_EQUAL;
    fun matches(a: Double,b: Double): Boolean = when(this) {
        EQUAL -> a==b; NOT_EQUAL -> a!=b; LESS -> a<b; LESS_EQUAL -> a<=b; GREATER -> a>b; GREATER_EQUAL -> a>=b
    }
}
