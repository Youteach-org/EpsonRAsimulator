package mx.youteachtk.epsonrasimulator.epson.protocol

import mx.youteachtk.epsonrasimulator.runtime.io.IoState
import org.junit.Assert.*
import org.junit.Test

class EpsonMathExpressionTest {
    private fun evaluate(source:String)=EpsonNumericExpression.parse(source,emptySet()).value(emptyMap())
    @Test fun trigonometryAndRootsUseRadiansAndCompose() {
        assertEquals(1.0,evaluate("Sin(1.5707963267948966)"),1e-12)
        assertEquals(-1.0,evaluate("Cos(3.141592653589793)"),1e-12)
        assertEquals(7.0,evaluate("Abs(-2) + Sqr(25)"),1e-12)
        assertEquals(1.0,evaluate("Cos(Abs(-0))"),0.0)
    }
    @Test fun atan2UsesEpsonXThenYOrderAcrossQuadrants() {
        assertEquals(0.0,evaluate("Atan2(1,0)"),0.0)
        assertEquals(Math.PI/2,evaluate("Atan2(0,1)"),1e-12)
        assertEquals(3*Math.PI/4,evaluate("Atan2(-1,1)"),1e-12)
        assertEquals(-3*Math.PI/4,evaluate("Atan2(-1,-1)"),1e-12)
    }
    @Test fun runtimeMathReadsCurrentOperandsRatherThanFoldingUnknownLocals() {
        val expression=EpsonNumericExpression.parse("Sqr(x*x)+Sin(x)",setOf("x"))
        assertNull(expression.knownValue(emptyMap()))
        val runtime=expression.runtime("test")
        assertEquals(2+Math.sin(2.0),runtime.value(mapOf("test:x" to 2.0),IoState()),1e-12)
        assertEquals(3+Math.sin(-3.0),runtime.value(mapOf("test:x" to -3.0),IoState()),1e-12)
    }
    @Test fun invalidArityAndDomainDoNotYieldSuccessfulNumbers() {
        for(source in listOf("Sin()","Cos(1,2)","Sqr(-1)","Atan2(1)","Abs(1,2)")) {
            try {evaluate(source);fail("Accepted invalid expression: $source")}
            catch(expected:IllegalArgumentException) { }
        }
    }
}
