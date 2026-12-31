package mx.youteachtk.epsonrasimulator.runtime.task

import mx.youteachtk.epsonrasimulator.runtime.data.*
import mx.youteachtk.epsonrasimulator.runtime.io.DigitalIoAddress
import mx.youteachtk.epsonrasimulator.runtime.io.IoRuntime
import mx.youteachtk.epsonrasimulator.runtime.io.IoState

/** Bounded arithmetic over task locals and one immutable I/O snapshot. */
sealed interface TaskNumericExpression {
    data class Intrinsic(val function:TaskMathFunction,val arguments:List<TaskNumericExpression>):TaskNumericExpression
    data class StoredElement(val target:TaskArrayReference,val indices:List<TaskNumericExpression> = emptyList()):TaskNumericExpression
    data class ArrayUpperBound(val target:TaskArrayReference,val dimension:TaskNumericExpression=Number(1.0)):TaskNumericExpression
    data class GlobalElement(val name:String,val indices:List<TaskNumericExpression> = emptyList()): TaskNumericExpression
    data class InputBit(val address: Int): TaskNumericExpression
    data class InputByte(val port: Int): TaskNumericExpression
    data class OutputByte(val port: Int): TaskNumericExpression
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
                is Intrinsic -> {require(item.arguments.size==item.function.arity);item.arguments.forEach {pending.add(it to depth+1)}}
                is StoredElement -> {require(item.indices.size<=3);item.indices.forEach {pending.add(it to depth+1)}}
                is ArrayUpperBound -> pending.add(item.dimension to depth+1)
                is GlobalElement -> {canonicalVariableName(item.name);require(item.indices.size<=3);item.indices.forEach {pending.add(it to depth+1)}}
                is InputBit -> require(item.address in 0..4095)
                is InputByte -> require(item.port in 0..511)
                is OutputByte -> require(item.port in 0..511)
                is Number -> require(item.number.isFinite())
                is Variable -> require(item.name.length in 1..130)
                is Binary -> {require(item.op in "+-*/");pending.add(item.left to depth+1);pending.add(item.right to depth+1)}
            }
        }
    }
    fun value(variables: Map<String,Double>, ioState: IoState, globals:SpelVariableStore=SpelVariableStore.EMPTY_GLOBAL, preserved:SpelVariableStore=SpelVariableStore.EMPTY_GLOBAL, localFrames:Map<String,TaskLocalFrame> = emptyMap()): Double {
        validate()
        fun evaluate(item: TaskNumericExpression): Double = when(item) {
            is Intrinsic -> item.function.evaluate(item.arguments.map(::evaluate))
            is StoredElement -> item.target.store(globals,preserved,localFrames).read(item.target.name,item.indices.map {checkedArrayIndex(evaluate(it))}).toExactDouble()
            is ArrayUpperBound -> item.target.store(globals,preserved,localFrames).upperBound(item.target.name,checkedArrayIndex(evaluate(item.dimension))).toDouble()
            is GlobalElement -> globals.read(item.name,item.indices.map {checkedArrayIndex(evaluate(it))}).toExactDouble()
            is InputBit -> if(IoRuntime.input(ioState,DigitalIoAddress(item.address))) 1.0 else 0.0
            is InputByte -> (0..7).sumOf {bit -> if(IoRuntime.input(ioState,DigitalIoAddress(item.port*8+bit))) 1 shl bit else 0}.toDouble()
            is OutputByte -> IoRuntime.outputByte(ioState, item.port).toDouble()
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
    // DOUBLE also preserves source Double declarations and intermediate arguments.
    INTEGER, REAL, DOUBLE;
    fun checked(value: Double): Double {
        require(value.isFinite()) { "Non-finite numeric assignment" }
        return when(this) {
            DOUBLE -> value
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

internal fun checkedArrayIndex(value:Double):Int {
    require(value.isFinite() && value==kotlin.math.floor(value) && value in 0.0..Int.MAX_VALUE.toDouble()) {"Array index must be a non-negative representable integer"}
    return value.toInt()
}

/** Defensive publication snapshot, including nested global subscript lists. */
internal fun TaskNumericExpression.snapshot():TaskNumericExpression {
    validate()
    fun copy(node:TaskNumericExpression):TaskNumericExpression=when(node) {
        is TaskNumericExpression.Intrinsic -> node.copy(arguments=java.util.Collections.unmodifiableList(node.arguments.map(::copy)))
        is TaskNumericExpression.StoredElement -> node.copy(indices=java.util.Collections.unmodifiableList(node.indices.map(::copy)))
        is TaskNumericExpression.ArrayUpperBound -> node.copy(dimension=copy(node.dimension))
        is TaskNumericExpression.GlobalElement -> node.copy(indices=java.util.Collections.unmodifiableList(node.indices.map(::copy)))
        is TaskNumericExpression.Binary -> node.copy(left=copy(node.left),right=copy(node.right))
        else -> node
    }
    return copy(this)
}
