package mx.youteachtk.epsonrasimulator.epson.protocol

import mx.youteachtk.epsonrasimulator.runtime.task.*

/** Local calibration and stored winding attributes, using the common point parser. */
internal object EpsonFrameStatementParser {
    fun parse(line:String,numeric:(String)->EpsonNumericExpression):EpsonStructuredSource.Statement.Command? {
        val legacy=Regex("^Local\\s+\\d+\\s*,\\s*XY\\s*\\((.*)\\)$",RegexOption.IGNORE_CASE).matchEntire(line)
        if(legacy!=null && EpsonPointExpressionParser.split(legacy.groupValues[1]).size==6) return null
        val match=Regex("^(LocalClr|Local|J4Flag|J6Flag|AutoLJM)\\s+(.+)$",RegexOption.IGNORE_CASE).matchEntire(line) ?: return null
        val kind=match.groupValues[1].lowercase();val source=match.groupValues[2]
        val values=mutableListOf<EpsonNumericExpression>();val points=mutableListOf<TaskPointExpression>()
        fun number(text:String) {values.add(numeric(text))}
        fun point(text:String) {points.add(EpsonPointExpressionParser.value(text,numeric,values))}
        var options=""
        when(kind) {
            "autoljm" -> {require(source.equals("On",true)||source.equals("Off",true));number(if(source.equals("On",true))"1" else "0")}
            "localclr" -> number(source)
            "j4flag","j6flag" -> {
                val args=EpsonPointExpressionParser.split(source);require(args.size==2) {"Use J4Flag/J6Flag functions to read a flag"}
                point(args[0]);number(args[1])
                require(points.single().base is TaskPointExpression.Base.Reference && points.single().arithmetic==null && points.single().modifiers.isEmpty()) {"Winding setter requires a stored point"}
            }
            "local" -> {
                val args=EpsonPointExpressionParser.split(source);require(args.size>=2);number(args[0])
                if(args[1].startsWith('(')) {
                    require(args.size in 3..5)
                    for(pair in args.subList(1,3)) {
                        require(pair.startsWith('(') && pair.endsWith(')'))
                        val sides=EpsonPointExpressionParser.split(pair.substring(1,pair.length-1),':');require(sides.size==2)
                        sides.forEach(::point)
                    }
                    require(points.all {it.base is TaskPointExpression.Base.Reference && it.arithmetic==null && it.modifiers.isEmpty()}) {"Local calibration pairs require unmodified point references"}
                    val flags=args.drop(3).map {it.uppercase()}.filter {it.isNotEmpty()}
                    require(flags.all {it in setOf("L","R","BASEU")} && flags.distinct().size==flags.size && !("L" in flags && "R" in flags))
                    options=flags.joinToString(",")
                } else if(args.size==2) point(args[1])
                else if(args.size in 4..5 && (args.size==4 || args[4].uppercase() in setOf("X","Y"))) {
                    args.subList(1,4).forEach(::point);options=args.getOrNull(4)?.uppercase() ?: "X"
                } else {
                    require(args.size in 5..7)
                    point("XY(${args.drop(1).joinToString(",")})")
                }
            }
        }
        return EpsonStructuredSource.Statement.Command("@$kind",values,options,pointArguments=points)
    }
}
