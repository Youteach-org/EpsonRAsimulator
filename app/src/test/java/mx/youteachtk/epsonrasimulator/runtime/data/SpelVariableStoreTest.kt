package mx.youteachtk.epsonrasimulator.runtime.data

import java.math.BigInteger
import org.junit.Assert.*
import org.junit.Test

class SpelVariableStoreTest {
    private fun whole(n:Long)=SpelValue.Whole(BigInteger.valueOf(n))
    private fun store(lifetime:SpelVariableLifetime=SpelVariableLifetime.LOCAL)=SpelVariableStore(lifetime)
    private fun variable(name:String,type:SpelVariableType=SpelVariableType.INTEGER,vararg bounds:Int)=SpelVariableDeclaration(name,type,bounds.toList())
    @Test fun inclusiveThreeDimensionalIndexesAddressIndependentCells() {
        val initial=store().declare(variable("A",SpelVariableType.INTEGER,1,2,3))
        val changed=initial.write("a",whole(17),listOf(1,2,3)).write("A",whole(9),listOf(0,1,2))
        assertEquals(whole(17),changed.read("a",listOf(1,2,3)));assertEquals(whole(9),changed.read("A",listOf(0,1,2)))
        assertEquals(whole(0),changed.read("a",listOf(1,2,2)));assertEquals(whole(0),initial.read("A",listOf(1,2,3)))
        for(indices in listOf(listOf(-1,0,0),listOf(2,0,0),listOf(0,3,0),listOf(0,0,4),listOf(1,2),emptyList())) assertThrows(IllegalArgumentException::class.java) { changed.read("a",indices) }
    }
    @Test fun scalarAndZeroUpperBoundArrayAreDistinct() {
        val values=store().declare(variable("scalar"),variable("array",SpelVariableType.INTEGER,0))
        assertEquals(whole(0),values.read("scalar"));assertEquals(whole(0),values.read("array",listOf(0)))
        assertThrows(IllegalArgumentException::class.java) { values.read("array") };assertThrows(IllegalArgumentException::class.java) { values.read("scalar",listOf(0)) }
    }
    @Test fun batchWritesValidateAllAddressesAndValuesBeforePublishing() {
        val initial=store().declare(variable("n"),variable("a",SpelVariableType.INTEGER,2))
        for(bad in listOf(SpelVariableWrite("a",whole(1),listOf(3)),SpelVariableWrite("a",whole(32768),listOf(2)))) {
            assertThrows(IllegalArgumentException::class.java) { initial.writeAll(listOf(SpelVariableWrite("n",whole(5)),bad)) }
            assertEquals(whole(0),initial.read("n"));assertEquals(whole(0),initial.read("a",listOf(2)))
        }
        val changed=initial.writeAll(listOf(SpelVariableWrite("n",whole(5)),SpelVariableWrite("n",whole(6)),SpelVariableWrite("a",whole(7),listOf(2))))
        assertEquals(whole(6),changed.read("n"));assertEquals(whole(7),changed.read("a",listOf(2)));assertEquals(whole(0),initial.read("n"))
    }
    @Test fun declaredElementBudgetsAreAggregateAndSeparateForStrings() {
        for((lifetime,numericCount,stringCount) in listOf(Triple(SpelVariableLifetime.LOCAL,2000,200),Triple(SpelVariableLifetime.GLOBAL,100000,10000),Triple(SpelVariableLifetime.PRESERVED,4000,400))) {
            val values=store(lifetime).declare(variable("a",SpelVariableType.INTEGER,numericCount-1),variable("s$",SpelVariableType.STRING,stringCount-1))
            assertEquals(whole(0),values.read("a",listOf(numericCount-1)));assertEquals(SpelValue.Text(""),values.read("s$",listOf(stringCount-1)))
            assertThrows(IllegalArgumentException::class.java) { values.declare(variable("overflow")) };assertThrows(IllegalArgumentException::class.java) { values.declare(variable("overflow$",SpelVariableType.STRING)) }
        }
    }
    @Test fun hugeBoundsAndDimensionProductsRejectBeforeAllocation() {
        for(bounds in listOf(listOf(Int.MAX_VALUE),listOf(Int.MAX_VALUE-1,Int.MAX_VALUE-1,Int.MAX_VALUE-1),listOf(1000,1000),listOf(-1),listOf(0,0,0,0))) assertThrows(IllegalArgumentException::class.java) { store(SpelVariableLifetime.GLOBAL).declare(SpelVariableDeclaration("a",SpelVariableType.INTEGER,bounds)) }
        val edge=store(SpelVariableLifetime.GLOBAL).declare(variable("edge",SpelVariableType.INTEGER,9,9,999))
        assertEquals(whole(42),edge.write("edge",whole(42),listOf(9,9,999)).read("edge",listOf(9,9,999)))
    }
    @Test fun exactIntegerTypesNeverRoundUnsignedOrSigned64BitBoundaries() {
        val ranges=listOf(Triple(SpelVariableType.BYTE,"-128","127"),Triple(SpelVariableType.UBYTE,"0","255"),Triple(SpelVariableType.INTEGER,"-32768","32767"),Triple(SpelVariableType.SHORT,"-32768","32767"),Triple(SpelVariableType.USHORT,"0","65535"),Triple(SpelVariableType.LONG,"-2147483648","2147483647"),Triple(SpelVariableType.INT32,"-2147483648","2147483647"),Triple(SpelVariableType.UINT32,"0","4294967295"),Triple(SpelVariableType.INT64,"-9223372036854775808","9223372036854775807"),Triple(SpelVariableType.UINT64,"0","18446744073709551615"))
        for((type,lowText,highText) in ranges) {
            val low=BigInteger(lowText);val high=BigInteger(highText);val initial=store().declare(variable("n",type))
            assertEquals(SpelValue.Whole(low),initial.write("n",SpelValue.Whole(low)).read("n"));assertEquals(SpelValue.Whole(high),initial.write("n",SpelValue.Whole(high)).read("n"))
            assertThrows(IllegalArgumentException::class.java) { initial.write("n",SpelValue.Whole(low-BigInteger.ONE)) };assertThrows(IllegalArgumentException::class.java) { initial.write("n",SpelValue.Whole(high+BigInteger.ONE)) }
            assertThrows(IllegalArgumentException::class.java) { initial.write("n",SpelValue.Number(1.5)) }
        }
    }
    @Test fun existingDoubleExpressionAdapterRejectsLossOfIntegerPrecision() {
        assertThrows(IllegalArgumentException::class.java) {
            store().declare(variable("n",SpelVariableType.INT64)).write("n",SpelValue.Number(Long.MAX_VALUE.toDouble()))
        }
        assertThrows(IllegalArgumentException::class.java) {
            store().declare(variable("n",SpelVariableType.UINT64)).write("n",SpelValue.Number(BigInteger("18446744073709551615").toDouble()))
        }
        assertEquals(9007199254740992.0,whole(9007199254740992).toExactDouble(),0.0)
        assertEquals(9223372036854775808.0,SpelValue.Whole(BigInteger("9223372036854775808")).toExactDouble(),0.0)
        for(text in listOf("9007199254740993","9223372036854775807","18446744073709551615")) assertThrows(IllegalArgumentException::class.java) { SpelValue.Whole(BigInteger(text)).toExactDouble() }
        assertThrows(IllegalArgumentException::class.java) { SpelValue.Text("12").toExactDouble() }
    }
    @Test fun realRoundsToSinglePrecisionWhileDoubleAndBooleanStayTyped() {
        val initial=store().declare(variable("r",SpelVariableType.REAL),variable("d",SpelVariableType.DOUBLE),variable("b",SpelVariableType.BOOLEAN))
        val changed=initial.write("r",SpelValue.Number(16777217.0)).write("d",SpelValue.Number(16777217.0)).write("b",SpelValue.Truth(true))
        assertEquals(SpelValue.Number(16777216.0),changed.read("r"));assertEquals(SpelValue.Number(16777217.0),changed.read("d"));assertEquals(SpelValue.Truth(true),changed.read("b"))
        for(n in listOf(Double.NaN,Double.POSITIVE_INFINITY,Double.MAX_VALUE)) assertThrows(IllegalArgumentException::class.java) { initial.write("r",SpelValue.Number(n)) }
        for(n in listOf(Double.NaN,Double.POSITIVE_INFINITY)) assertThrows(IllegalArgumentException::class.java) { initial.write("d",SpelValue.Number(n)) }
        assertThrows(IllegalArgumentException::class.java) { initial.write("d",SpelValue.Whole(BigInteger.TEN.pow(1000))) }
        assertEquals(SpelValue.Number(0.0),initial.read("d"))
        assertThrows(IllegalArgumentException::class.java) { initial.write("b",whole(1)) }
    }
    @Test fun stringsAreAsciiBoundedAndRequireTheirDeclaredStringType() {
        val initial=store().declare(variable("name$",SpelVariableType.STRING));val full="A".repeat(255)
        assertEquals(SpelValue.Text(full),initial.write("name$",SpelValue.Text(full)).read("NAME$"))
        for(value in listOf(SpelValue.Text(full+"A"),SpelValue.Text("é"),whole(1))) { assertThrows(IllegalArgumentException::class.java) { initial.write("name$",value) };assertEquals(SpelValue.Text(""),initial.read("name$")) }
    }
    @Test fun namesAndShapesAreValidatedAndCopiedBeforeDeclaration() {
        val bounds=mutableListOf(1);val declaration=SpelVariableDeclaration("Array",SpelVariableType.INTEGER,bounds);bounds[0]=1000000
        val initial=store().declare(declaration);assertEquals(whole(0),initial.read("ARRAY",listOf(1)))
        assertThrows(UnsupportedOperationException::class.java) { (declaration.upperBounds as MutableList<Int>)[0]=5 }
        assertThrows(IllegalArgumentException::class.java) { initial.read("ARRAY",listOf(2)) }
        assertThrows(IllegalArgumentException::class.java) { initial.declare(variable("array")) }
        for(name in listOf("", "a".repeat(33),"bad name","1bad","bad$")) assertThrows(IllegalArgumentException::class.java) { store().declare(variable(name)) }
        assertThrows(IllegalArgumentException::class.java) { store().declare(variable("missingSuffix",SpelVariableType.STRING)) };assertThrows(IllegalArgumentException::class.java) { initial.read("undeclared") }
    }
    @Test fun localGlobalAndPreservedResetEventsHaveExplicitLifetimes() {
        for(lifetime in SpelVariableLifetime.values()) {
            val values=store(lifetime).declare(variable("n")).write("n",whole(7))
            assertEquals(whole(if(lifetime==SpelVariableLifetime.LOCAL) 0 else 7),values.reset(SpelVariableReset.FUNCTION_ENTRY).read("n"))
            assertEquals(whole(if(lifetime==SpelVariableLifetime.PRESERVED) 7 else 0),values.reset(SpelVariableReset.ENTRY_POINT_START).read("n"))
            assertEquals(whole(if(lifetime==SpelVariableLifetime.PRESERVED) 7 else 0),values.reset(SpelVariableReset.CONTROLLER_RESTART).read("n"))
            assertEquals(whole(0),values.reset(SpelVariableReset.PROJECT_CHANGE).read("n"));assertEquals(whole(7),values.read("n"))
        }
    }
}
