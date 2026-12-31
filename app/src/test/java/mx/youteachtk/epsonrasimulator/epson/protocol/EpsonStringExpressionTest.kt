package mx.youteachtk.epsonrasimulator.epson.protocol

import mx.youteachtk.epsonrasimulator.runtime.task.TaskPointExpression
import org.junit.Assert.*
import org.junit.Test

class EpsonStringExpressionTest {
    private fun parse(source:String,names:Set<String> = emptySet())=
        EpsonStringExpression.parse(source,names) {EpsonNumericExpression.parse(it,names)}

    @Test fun parsesEscapedQuotesVariablesAndPointLabelsWithOrderedNumericOperands() {
        val expression=parse("\"pick \"\"A\"\"\" + Stem\$ + PLabel\$(P(i+1)) + PLabel\$(Pick) + PLabel\$(2)",setOf("stem\$","i"))
        val parts=(expression as EpsonStringExpression.Concat).parts
        assertEquals("pick \"A\"",(parts[0] as EpsonStringExpression.Literal).text)
        assertEquals("stem\$",(parts[1] as EpsonStringExpression.Variable).name)
        assertEquals("Pick",((parts[3] as EpsonStringExpression.PointLabel).point.base as TaskPointExpression.Base.Reference).label)
        val operands=expression.numericOperands()
        assertEquals(2,operands.size)
        assertEquals(5.0,operands[0].value(mapOf("i" to 4.0)),0.0)
        assertEquals(2.0,operands[1].value(emptyMap()),0.0)
    }

    @Test fun acceptsAllDocumentedStoredPointSelectorsAndStringGrouping() {
        val source="(\"\"+PLabel\$(P12))+PLabel\$(12)+PLabel\$(P(n))+PLabel\$(Dock)+PLabel\$(1e0)"
        val expression=parse(source,setOf("n"))
        assertEquals(listOf(12.0,12.0,7.0,1.0),expression.numericOperands().map {it.value(mapOf("n" to 7.0))})
    }

    @Test fun rejectsUnsupportedOrAmbiguousStringAndPointSyntax() {
        val cases=listOf("", "\"unterminated", "missing\$", "name", "name\$(1)","PLabel\$()",
            "PLabel\$(Here)","PLabel\$(XY(1,2,3,4))","PLabel\$(P1+X(1))","PLabel\$(n)",
            "PLabel\$(1.5)","PLabel\$(1.0)","PLabel\$(\"Pick\")","\"a\"-\"b\"","\"a\" trailing")
        for(source in cases) assertThrows(source,IllegalArgumentException::class.java) {parse(source,setOf("n","name\$"))}
    }

    @Test fun boundsSourceDepthNodesAndAsciiLiteralOutput() {
        assertEquals(255,(parse("\""+"a".repeat(255)+"\"") as EpsonStringExpression.Literal).text.length)
        for(source in listOf("\""+"a".repeat(256)+"\"","\"é\""," ".repeat(1023)+"\"\"",
            "(".repeat(16)+"\"x\""+")".repeat(16),List(128){"\"\""}.joinToString("+"))) {
            assertThrows(IllegalArgumentException::class.java) {parse(source)}
        }
    }
}
