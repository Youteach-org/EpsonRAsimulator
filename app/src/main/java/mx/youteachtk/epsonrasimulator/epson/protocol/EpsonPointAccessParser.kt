package mx.youteachtk.epsonrasimulator.epson.protocol

import mx.youteachtk.epsonrasimulator.runtime.task.*
import java.util.Locale

/** Coordinate/lifecycle syntax; state and geometry remain in the neutral runtime. */
internal object EpsonPointAccessParser {
    val coordinates=listOf("cx","cy","cz","cu","cv","cw")
    val queryNames=coordinates.toSet()+setOf("dist","pdef")
    private fun checkLabels(point:TaskPointExpression) {
        fun base(b:TaskPointExpression.Base) {
            when(b) {
                is TaskPointExpression.Base.Reference -> require(b.label==null || Regex("[A-Za-z_][A-Za-z0-9_]*").matches(b.label)) {"Expected a point expression"}
                is TaskPointExpression.Base.LeastJoint -> {checkLabels(b.point);b.reference?.let(::checkLabels)}
                else -> Unit
            }
        }
        base(point.base);point.arithmetic?.second?.let(::base)
    }
    private fun stored(point:TaskPointExpression):TaskPointExpression {
        checkLabels(point)
        require(point.base is TaskPointExpression.Base.Reference && point.arithmetic==null && point.modifiers.isEmpty()) {"A stored point reference is required"}
        return point
    }
    fun query(name:String,source:String,names:Set<String>,numeric:(String)->EpsonNumericExpression):EpsonNumericExpression.MotionQuery {
        val args=EpsonPointExpressionParser.split(source)
        require(args.size==if(name=="dist") 2 else 1)
        val values=mutableListOf<EpsonNumericExpression>()
        val points=args.map {arg->
            val literal=name=="pdef" && Regex("[0-9]+(?:[eE][+-]?[0-9]+)?").matches(arg)
            if(literal) {val value=arg.toDouble();require(value.isFinite() && value==kotlin.math.floor(value)) {"PDef literal must be an integer"}}
            val text=if(literal) "P($arg)" else arg
            val p=EpsonPointExpressionParser.value(text,numeric,values)
            checkLabels(p)
            if(name=="pdef") {stored(p);require((p.base as TaskPointExpression.Base.Reference).label?.lowercase(Locale.ROOT) !in names) {"Use P(expression) for a numeric point variable"}}
            p
        }
        return when(name) {
            "dist" -> EpsonNumericExpression.MotionQuery(TaskMotionOperation.READ_DISTANCE,values,points=points)
            "pdef" -> EpsonNumericExpression.MotionQuery(TaskMotionOperation.READ_POINTDEF,values,points.single())
            else -> EpsonNumericExpression.MotionQuery(TaskMotionOperation.READ_COORDINATE,values,points.single(),options=coordinates.indexOf(name).toString())
        }
    }
    fun statement(line:String,numeric:(String)->EpsonNumericExpression):EpsonStructuredSource.Statement.Command? {
        if(line.equals("ClearPoints",true)) return EpsonStructuredSource.Statement.Command("@clearpoints",emptyList())
        Regex("^PDel\\s+(.+)$",RegexOption.IGNORE_CASE).matchEntire(line)?.let {
            val args=EpsonPointExpressionParser.split(it.groupValues[1]);require(args.size in 1..2)
            return EpsonStructuredSource.Statement.Command("@pdel",args.map(numeric))
        }
        val set=Regex("^(CX|CY|CZ|CU|CV|CW)\\s*\\((.*)\\)\\s*=\\s*(.+)$",RegexOption.IGNORE_CASE).matchEntire(line) ?: return null
        val values=mutableListOf<EpsonNumericExpression>()
        val p=stored(EpsonPointExpressionParser.value(set.groupValues[2],numeric,values))
        values.add(numeric(set.groupValues[3]))
        return EpsonStructuredSource.Statement.Command("@coordinate",values,coordinates.indexOf(set.groupValues[1].lowercase(Locale.ROOT)).toString(),pointArguments=listOf(p))
    }
}
