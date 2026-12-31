package mx.youteachtk.epsonrasimulator.runtime.task

import mx.youteachtk.epsonrasimulator.runtime.data.SpelValue
import mx.youteachtk.epsonrasimulator.runtime.data.SpelVariableStore
import mx.youteachtk.epsonrasimulator.runtime.io.IoState
import java.util.Collections

/** A bounded runtime string over scalar stores and the current point table. */
sealed interface TaskStringExpression {
    data class Literal(val text:String):TaskStringExpression
    data class Stored(val reference:TaskArrayReference):TaskStringExpression
    data class Concat(val parts:List<TaskStringExpression>):TaskStringExpression
    data class PointLabel(val point:TaskPointExpression,val operands:List<TaskNumericExpression>):TaskStringExpression

    fun validate() {
        var nodes=0;var literalLength=0
        fun budget(depth:Int) {require(depth<=16 && ++nodes<=128) {"String expression exceeds its budget"}}
        fun numeric(node:TaskNumericExpression,depth:Int) {
            budget(depth)
            val children=when(node) {
                is TaskNumericExpression.Binary -> listOf(node.left,node.right)
                is TaskNumericExpression.Intrinsic -> node.arguments
                is TaskNumericExpression.GlobalElement -> node.indices
                is TaskNumericExpression.StoredElement -> node.indices
                is TaskNumericExpression.ArrayUpperBound -> listOf(node.dimension)
                else -> emptyList()
            }
            children.forEach {numeric(it,depth+1)}
        }
        fun visit(node:TaskStringExpression,depth:Int) {
            budget(depth)
            when(node) {
                is Literal -> {checked(node.text);literalLength+=node.text.length;require(literalLength<=255) {"String exceeds 255 ASCII characters"}}
                is Stored -> require(node.reference.name.endsWith('$')) {"A scalar String variable is required"}
                is Concat -> {require(node.parts.size>=2);node.parts.forEach {visit(it,depth+1)}}
                is PointLabel -> {
                    require(node.point.arithmetic==null && node.point.modifiers.isEmpty() && node.point.rightModifiers.isEmpty()) {"PLabel$ requires a stored point"}
                    val reference=node.point.base as? TaskPointExpression.Base.Reference ?: throw IllegalArgumentException("PLabel$ requires a stored point")
                    require((reference.operand!=null) != (reference.label!=null))
                    if(reference.label!=null) require(node.operands.isEmpty() && reference.label.length in 1..128 && Regex("[A-Za-z_][A-Za-z0-9_]*").matches(reference.label))
                    else require(node.operands.size==1 && reference.operand==0)
                    node.operands.forEach {it.validate();numeric(it,depth+1)}
                }
            }
        }
        visit(this,1)
    }

    fun value(environment:TaskMotionEnvironment,numbers:Map<String,Double>,io:IoState,
              globals:SpelVariableStore=SpelVariableStore.EMPTY_GLOBAL,preserved:SpelVariableStore=SpelVariableStore.EMPTY_PRESERVED,
              localFrames:Map<String,TaskLocalFrame> = emptyMap()):String {
        validate()
        fun evaluate(node:TaskStringExpression):String=checked(when(node) {
            is Literal -> node.text
            is Stored -> (node.reference.store(globals,preserved,localFrames).read(node.reference.name) as? SpelValue.Text)?.value
                ?: throw IllegalArgumentException("A scalar String variable is required")
            is Concat -> buildString {
                for(part in node.parts) {
                    val text=evaluate(part)
                    require(length+text.length<=255) {"String exceeds 255 ASCII characters"}
                    append(text)
                }
            }
            is PointLabel -> {
                val reference=node.point.base as TaskPointExpression.Base.Reference
                val point=if(reference.label!=null) environment.points.values.singleOrNull {it.label.equals(reference.label,true)}
                else {
                    val raw=node.operands[requireNotNull(reference.operand)].value(numbers,io,globals,preserved,localFrames)
                    require(raw.isFinite() && raw>=Int.MIN_VALUE.toDouble() && raw<=Int.MAX_VALUE.toDouble()) {"Invalid point index"}
                    val index=raw.toInt();require(index in 0..999) {"Point index outside 0..999"}
                    environment.points[index]
                }
                requireNotNull(point) {"Undefined point or unknown point label"}.label
            }
        })
        return evaluate(this)
    }

    /** Publish owned immutable lists, including all nested point/numeric operands. */
    fun snapshot():TaskStringExpression {
        validate()
        fun copy(node:TaskStringExpression):TaskStringExpression=when(node) {
            is Concat -> node.copy(parts=Collections.unmodifiableList(node.parts.map(::copy)))
            is PointLabel -> node.copy(point=node.point.snapshot(),operands=Collections.unmodifiableList(node.operands.map {it.snapshot()}))
            else -> node
        }
        return copy(this)
    }

    companion object {
        private fun checked(text:String):String=text.also {
            require(it.length<=255 && it.all {character->character.code<=127}) {"String exceeds 255 ASCII characters"}
        }
    }
}
