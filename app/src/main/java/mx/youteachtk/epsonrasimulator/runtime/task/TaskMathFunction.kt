package mx.youteachtk.epsonrasimulator.runtime.task

/** SPEL numeric functions. Angles are radians; Atan2 takes X then Y. */
enum class TaskMathFunction(val arity:Int) {
    ABS(1), SIN(1), COS(1), SQR(1), ATAN2(2);
    fun evaluate(arguments:List<Double>):Double {
        require(arguments.size==arity && arguments.all {it.isFinite()}) {"Invalid math operands"}
        val x=arguments[0]
        return when(this) {
            ABS -> kotlin.math.abs(x)
            SIN -> kotlin.math.sin(x)
            COS -> kotlin.math.cos(x)
            SQR -> {require(x>=0.0) {"Square root of a negative value"};kotlin.math.sqrt(x)}
            ATAN2 -> kotlin.math.atan2(arguments[1],x)
        }.also {require(it.isFinite()) {"Non-finite math result"}}
    }
}
