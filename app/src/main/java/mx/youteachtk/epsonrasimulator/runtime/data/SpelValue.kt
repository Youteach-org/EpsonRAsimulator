package mx.youteachtk.epsonrasimulator.runtime.data

import java.math.BigDecimal
import java.math.BigInteger
import kotlin.math.floor

/** Typed values; integral storage never takes a detour through Double. */
sealed interface SpelValue {
    data class Whole(val value:BigInteger):SpelValue
    data class Number(val value:Double):SpelValue
    data class Truth(val value:Boolean):SpelValue
    data class Text(val value:String):SpelValue
}

/** Bridge for the existing Double expression evaluator: fail on precision loss. */
fun SpelValue.toExactDouble():Double = when(this) {
    is SpelValue.Number -> value.also {require(it.isFinite()) {"Non-finite numeric value"}}
    is SpelValue.Whole -> value.toDouble().also {
        require(it.isFinite() && BigDecimal(it).toBigIntegerExact()==value) {"Integer cannot be represented exactly by the numeric evaluator"}
    }
    else -> throw IllegalArgumentException("A numeric value is required")
}

enum class SpelVariableType(minimum:String?=null,maximum:String?=null) {
    BOOLEAN,
    BYTE("-128","127"), UBYTE("0","255"),
    INTEGER("-32768","32767"), SHORT("-32768","32767"), USHORT("0","65535"),
    LONG("-2147483648","2147483647"), INT32("-2147483648","2147483647"), UINT32("0","4294967295"),
    INT64("-9223372036854775808","9223372036854775807"), UINT64("0","18446744073709551615"),
    REAL, DOUBLE, STRING;

    private val lower=minimum?.let(::BigInteger)
    private val upper=maximum?.let(::BigInteger)
    val initialValue:SpelValue get()=when(this) {
        BOOLEAN -> SpelValue.Truth(false)
        REAL,DOUBLE -> SpelValue.Number(0.0)
        STRING -> SpelValue.Text("")
        else -> SpelValue.Whole(BigInteger.ZERO)
    }

    fun checked(value:SpelValue):SpelValue {
        val minimum=lower
        if(minimum!=null) {
            val integer=when(value) {
                is SpelValue.Whole -> value.value
                is SpelValue.Number -> {
                    require(value.value.isFinite() && value.value==floor(value.value)) {"Whole-number assignment required"}
                    BigDecimal(value.value).toBigIntegerExact()
                }
                else -> throw IllegalArgumentException("Numeric assignment required")
            }
            require(integer>=minimum && integer<=requireNotNull(upper)) {"Assignment outside $this range"}
            return SpelValue.Whole(integer)
        }
        return when(this) {
            BOOLEAN -> requireNotNull(value as? SpelValue.Truth) {"Boolean assignment required"}
            STRING -> requireNotNull(value as? SpelValue.Text) {"String assignment required"}.also {
                require(it.value.length<=255 && it.value.all {character->character.code<=127}) {"String must contain at most 255 ASCII characters"}
            }
            REAL,DOUBLE -> {
                val number=when(value) {
                    is SpelValue.Number -> value.value
                    is SpelValue.Whole -> value.value.toDouble()
                    else -> throw IllegalArgumentException("Numeric assignment required")
                }
                require(number.isFinite()) {"Non-finite numeric assignment"}
                val normalized=if(this==REAL) number.toFloat().toDouble() else number
                require(normalized.isFinite()) {"Real assignment overflow"}
                SpelValue.Number(normalized)
            }
            else -> error("Integer type has no range")
        }
    }
}
