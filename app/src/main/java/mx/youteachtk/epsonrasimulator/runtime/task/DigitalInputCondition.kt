package mx.youteachtk.epsonrasimulator.runtime.task

import mx.youteachtk.epsonrasimulator.runtime.io.DigitalIoAddress
import mx.youteachtk.epsonrasimulator.runtime.io.IoRuntime
import mx.youteachtk.epsonrasimulator.runtime.io.IoState

/** Pure Boolean input predicates. Every operand reads the same immutable I/O snapshot. */
sealed interface DigitalInputCondition {
    data class Comparison(val left: TaskNumericExpression,val operator: NumericComparison,val right: TaskNumericExpression): DigitalInputCondition
    data class Input(val address: DigitalIoAddress, val expected: Boolean): DigitalInputCondition
    data class Not(val operand: DigitalInputCondition): DigitalInputCondition
    data class And(val left: DigitalInputCondition, val right: DigitalInputCondition): DigitalInputCondition
    data class Or(val left: DigitalInputCondition, val right: DigitalInputCondition): DigitalInputCondition

    fun validate() {
        val pending=ArrayDeque<Pair<DigitalInputCondition,Int>>()
        pending.add(this to 1)
        var nodes=0
        while(pending.isNotEmpty()) {
            val (node,depth)=pending.removeLast()
            require(++nodes<=64 && depth<=16) { "Input condition exceeds 64 nodes or 16 levels" }
            when(node) {
                is Input -> Unit
                is Comparison -> {node.left.validate();node.right.validate()}
                is Not -> pending.add(node.operand to depth+1)
                is And -> {pending.add(node.left to depth+1);pending.add(node.right to depth+1)}
                is Or -> {pending.add(node.left to depth+1);pending.add(node.right to depth+1)}
            }
        }
    }

    fun matches(state: IoState, variables: Map<String,Double> = emptyMap(), globals:mx.youteachtk.epsonrasimulator.runtime.data.SpelVariableStore=mx.youteachtk.epsonrasimulator.runtime.data.SpelVariableStore.EMPTY_GLOBAL, preserved:mx.youteachtk.epsonrasimulator.runtime.data.SpelVariableStore=mx.youteachtk.epsonrasimulator.runtime.data.SpelVariableStore.EMPTY_GLOBAL, localFrames:Map<String,TaskLocalFrame> = emptyMap()): Boolean {
        validate()
        fun evaluate(node: DigitalInputCondition): Boolean = when(node) {
            is Comparison -> node.operator.matches(node.left.value(variables,state,globals,preserved,localFrames),node.right.value(variables,state,globals,preserved,localFrames))
            is Input -> IoRuntime.input(state,node.address)==node.expected
            is Not -> !evaluate(node.operand)
            is And -> {val left=evaluate(node.left);val right=evaluate(node.right);left && right}
            is Or -> {val left=evaluate(node.left);val right=evaluate(node.right);left || right}
        }
        return evaluate(this)
    }
}

internal fun DigitalInputCondition.snapshot():DigitalInputCondition {
    validate()
    fun copy(node:DigitalInputCondition):DigitalInputCondition=when(node) {
        is DigitalInputCondition.Comparison -> node.copy(left=node.left.snapshot(),right=node.right.snapshot())
        is DigitalInputCondition.Not -> node.copy(operand=copy(node.operand))
        is DigitalInputCondition.And -> node.copy(left=copy(node.left),right=copy(node.right))
        is DigitalInputCondition.Or -> node.copy(left=copy(node.left),right=copy(node.right))
        is DigitalInputCondition.Input -> node
    }
    return copy(this)
}
