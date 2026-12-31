package mx.youteachtk.epsonrasimulator.epson.protocol

import mx.youteachtk.epsonrasimulator.runtime.task.*

/** Bounded SPEL point arithmetic, separate from scalar expression parsing. */
internal object EpsonPointExpressionParser {
    fun parse(line: String, numeric: (String) -> EpsonNumericExpression): EpsonStructuredSource.Statement.Command? {
        val assignment = Regex("^(P\\d+|P\\s*\\([^=]+\\))\\s*=\\s*(.+)$", RegexOption.IGNORE_CASE).matchEntire(line)
        val motion = Regex("^(Go|Move)\\s+(.+)$", RegexOption.IGNORE_CASE).matchEntire(line)
        if (assignment == null && motion == null) return null
        var source = assignment?.groupValues?.get(2) ?: motion!!.groupValues[2]
        if (source.trimStart().startsWith("JA(", true) || source.trimStart().startsWith("JA (", true)) return null
        val values = mutableListOf<EpsonNumericExpression>()
        fun operand(text: String): Int { values.add(numeric(text)); return values.lastIndex }
        if (assignment != null) {
            val lhs = assignment.groupValues[1]
            operand(if (lhs.contains('(')) lhs.substringAfter('(').substringBeforeLast(')') else lhs.drop(1))
        }
        val rotation = Regex("\\s+ROT$", RegexOption.IGNORE_CASE).containsMatchIn(source)
        if (rotation) { require(motion?.groupValues?.get(1).equals("Move", true)); source = source.replace(Regex("\\s+ROT$",RegexOption.IGNORE_CASE), "") }
        var literalSix = false
        var at = 0
        fun spaces() { while (at < source.length && source[at].isWhitespace()) at++ }
        fun identifier(): String { spaces(); val begin=at; while(at<source.length && (source[at].isLetterOrDigit() || source[at]=='_')) at++; require(at>begin); return source.substring(begin,at) }
        fun group(): String {
            spaces(); require(at<source.length && source[at]=='('); val begin=++at; var depth=1
            while(at<source.length && depth>0) { when(source[at]) {'('->depth++; ')'->depth--}; at++ }
            require(depth==0); return source.substring(begin,at-1)
        }
        fun base(): TaskPointExpression.Base {
            val name=identifier(); spaces()
            return when {
                name.equals("XY",true) -> {
                    val text=group();var depth=0;var begin=0;val args=mutableListOf<String>()
                    text.forEachIndexed { i,c -> when(c) {'('->depth++; ')'->depth--; ','->if(depth==0){args.add(text.substring(begin,i));begin=i+1}} }
                    args.add(text.substring(begin));require(args.size in 4..6);literalSix=args.size==6
                    while(args.size<6) args.add("0")
                    TaskPointExpression.Base.Coordinates(args.map(::operand))
                }
                name.equals("P",true) -> TaskPointExpression.Base.Reference(operand(group()))
                Regex("P\\d+",RegexOption.IGNORE_CASE).matches(name) -> TaskPointExpression.Base.Reference(operand(name.drop(1)))
                name.equals("Here",true) -> TaskPointExpression.Base.Here
                (at<source.length && source[at]=='(') -> error("Unsupported point base: $name")
                else -> TaskPointExpression.Base.Reference(label=name)
            }
        }
        val first=base(); var arithmetic:Pair<Char,TaskPointExpression.Base>?=null
        val adjustments=mutableListOf<TaskPointExpression.Adjustment>();var local:Int?=null
        var baseOverrides:Pair<Int?,TaskPointConfiguration>?=null
        var hand:Int?=null;var elbow:Int?=null;var wrist:Int?=null
        while(true) {
            spaces();if(at==source.length) break
            require(adjustments.size<64)
            val op=source[at++]
            if(op=='/') {
                val flag=identifier().uppercase()
                when(flag) {
                    "L","R"->{require(hand==null);hand=if(flag=="R")1 else 2}
                    "A","B"->{require(elbow==null);elbow=if(flag=="A")1 else 2}
                    "F","NF"->{require(wrist==null);wrist=if(flag=="NF")1 else 2}
                    else->{require(local==null);local=flag.toInt();require(local in 0..15)}
                }
            } else {
                require(op in "+-:") { "Unsupported point modifier" }
                val saved=at;val name=identifier().uppercase();spaces()
                if(name.removePrefix("TL") in listOf("X","Y","Z","U","V","W") && at<source.length && source[at]=='(') {
                    require(!name.startsWith("TL") || op!=':') {"Absolute tool offsets are not supported"}
                    adjustments.add(TaskPointExpression.Adjustment(listOf("X","Y","Z","U","V","W").indexOf(name.removePrefix("TL")),op,operand(group()),name.startsWith("TL")))
                } else {
                    require(op!=':' && arithmetic==null && adjustments.isEmpty()) { "Unsupported point arithmetic sequence" }
                    baseOverrides=local to TaskPointConfiguration(hand,elbow,wrist)
                    local=null;hand=null;elbow=null;wrist=null
                    at=saved;arithmetic=op to base()
                }
            }
        }
        val expression=TaskPointExpression(first,arithmetic,adjustments,if(baseOverrides!=null) baseOverrides.first else local,baseOverrides?.second ?: TaskPointConfiguration(hand,elbow,wrist))
        // Preserve existing static expansion and rejection timing for the original syntax.
        if(arithmetic==null && adjustments.isEmpty() && !expression.configuration.isSpecified &&
            ((first is TaskPointExpression.Base.Coordinates && literalSix) ||
             (motion!=null && first is TaskPointExpression.Base.Reference))) return null
        return EpsonStructuredSource.Statement.Command(if(assignment!=null) "@point-set" else if(motion!!.groupValues[1].equals("Move",true)) "@point-move" else "@point-go",values,if(rotation) "ROT" else "",expression)
    }
}
