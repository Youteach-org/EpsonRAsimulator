package mx.youteachtk.epsonrasimulator.runtime.task

import mx.youteachtk.epsonrasimulator.domain.CartesianPose
import mx.youteachtk.epsonrasimulator.runtime.data.*
import mx.youteachtk.epsonrasimulator.runtime.io.IoState
import org.junit.Assert.*
import org.junit.Test

class TaskStringExpressionTest {
    private val environment=TaskMotionEnvironment(points=mapOf(1 to TaskMotionPoint(CartesianPose(0.0,0.0,0.0),label="Pick"),
        2 to TaskMotionPoint(CartesianPose(0.0,0.0,0.0),label="Drop"),3 to TaskMotionPoint(CartesianPose(0.0,0.0,0.0))))
    private fun label(value:TaskNumericExpression)=TaskStringExpression.PointLabel(
        TaskPointExpression(TaskPointExpression.Base.Reference(operand=0)),listOf(value))

    @Test fun combinesLocalStoredStringAndCaseInsensitivePointLabelLookup() {
        val store=SpelVariableStore(SpelVariableLifetime.LOCAL).declare(SpelVariableDeclaration("file\$",SpelVariableType.STRING))
            .write("file\$",SpelValue.Text("points"))
        val expression=TaskStringExpression.Concat(listOf(TaskStringExpression.Stored(TaskArrayReference("file\$","main")),
            TaskStringExpression.Literal("-"),TaskStringExpression.PointLabel(TaskPointExpression(TaskPointExpression.Base.Reference(label="pIcK")),emptyList()),
            TaskStringExpression.Literal(".pts")))
        assertEquals("points-Pick.pts",expression.value(environment,emptyMap(),IoState(),localFrames=mapOf("main" to TaskLocalFrame(store,1))))
    }

    @Test fun pointIndicesTruncateAtRuntimeAndUnlabeledPointsReturnEmptyText() {
        assertEquals("Pick",label(TaskNumericExpression.Variable("n")).value(environment,mapOf("n" to 1.9),IoState()))
        assertEquals("",label(TaskNumericExpression.Number(3.0)).value(environment,emptyMap(),IoState()))
        for(n in listOf(-1.0,1000.0,Double.NaN,Double.POSITIVE_INFINITY)) {
            assertThrows(IllegalArgumentException::class.java) {label(TaskNumericExpression.Number(n)).value(environment,emptyMap(),IoState())}
        }
    }

    @Test fun snapshotOwnsNestedStringAndNumericLists() {
        val numericIndices=mutableListOf<TaskNumericExpression>(TaskNumericExpression.Number(0.0))
        val operands=mutableListOf<TaskNumericExpression>(TaskNumericExpression.GlobalElement("n",numericIndices))
        val parts=mutableListOf<TaskStringExpression>(TaskStringExpression.Literal("label:"),
            TaskStringExpression.PointLabel(TaskPointExpression(TaskPointExpression.Base.Reference(operand=0)),operands))
        val expression=TaskStringExpression.Concat(parts).snapshot()
        numericIndices[0]=TaskNumericExpression.Number(1.0)
        operands.clear();parts.clear()
        val globals=SpelVariableStore(SpelVariableLifetime.GLOBAL).declare(SpelVariableDeclaration("n",SpelVariableType.DOUBLE,listOf(1)))
            .write("n",SpelValue.Number(1.0),listOf(0)).write("n",SpelValue.Number(2.0),listOf(1))
        assertEquals("label:Pick",expression.value(environment,emptyMap(),IoState(),globals=globals))
    }

    @Test fun rejectsUnboundedTreesTextAndNonStoredPointExpressions() {
        val badPoint=TaskStringExpression.PointLabel(TaskPointExpression(TaskPointExpression.Base.Here),emptyList())
        var deep:TaskStringExpression=TaskStringExpression.Literal("")
        repeat(16) {deep=TaskStringExpression.Concat(listOf(deep,TaskStringExpression.Literal("")))}
        val cases=listOf(badPoint,deep,TaskStringExpression.Literal("é"),TaskStringExpression.Literal("a".repeat(256)),
            TaskStringExpression.Concat(List(128){TaskStringExpression.Literal("")}),
            TaskStringExpression.Concat(listOf(TaskStringExpression.Literal("a".repeat(200)),TaskStringExpression.Literal("b".repeat(56)))))
        for(expression in cases) assertThrows(IllegalArgumentException::class.java) {expression.value(environment,emptyMap(),IoState())}
    }

    @Test fun unknownLabelsInactiveFramesAndStringArraysFailClosed() {
        val missing=TaskStringExpression.PointLabel(TaskPointExpression(TaskPointExpression.Base.Reference(label="missing")),emptyList())
        assertThrows(IllegalArgumentException::class.java) {missing.value(environment,emptyMap(),IoState())}
        assertThrows(IllegalArgumentException::class.java) {label(TaskNumericExpression.Number(99.0)).value(environment,emptyMap(),IoState())}
        val reference=TaskStringExpression.Stored(TaskArrayReference("file\$","main"))
        assertThrows(IllegalArgumentException::class.java) {reference.value(environment,emptyMap(),IoState())}
        val store=SpelVariableStore(SpelVariableLifetime.LOCAL).declare(SpelVariableDeclaration("file\$",SpelVariableType.STRING,listOf(1)))
        assertThrows(IllegalArgumentException::class.java) {
            reference.value(environment,emptyMap(),IoState(),localFrames=mapOf("main" to TaskLocalFrame(store,0)))
        }
    }
}
