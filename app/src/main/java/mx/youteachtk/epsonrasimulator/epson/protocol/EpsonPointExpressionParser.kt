package mx.youteachtk.epsonrasimulator.epson.protocol

import mx.youteachtk.epsonrasimulator.runtime.task.*

/** Bounded point expressions and shared numeric operand ordering. */
internal object EpsonPointExpressionParser {
    fun split(text:String,delimiter:Char=','):List<String> {
        require(text.length<=8192);val result=mutableListOf<String>();var nesting=0;var start=0
        text.forEachIndexed {i,c->when(c) {
            '('->{nesting++;require(nesting<=32)}
            ')'->{nesting--;require(nesting>=0)}
            delimiter->if(nesting==0){result.add(text.substring(start,i).trim());start=i+1;require(result.size<32)}
        }}
        require(nesting==0);result.add(text.substring(start).trim());return result
    }
    fun parse(line:String,numeric:(String)->EpsonNumericExpression):EpsonStructuredSource.Statement.Command? {
        val assignment=Regex("^(P\\d+|P\\s*\\([^=]+\\))\\s*=\\s*(.+)$",RegexOption.IGNORE_CASE).matchEntire(line)
        val motion=Regex("^(Go|Move)\\s+(.+)$",RegexOption.IGNORE_CASE).matchEntire(line)
        if(assignment==null && motion==null) return null
        var source=assignment?.groupValues?.get(2) ?: motion!!.groupValues[2]
        if(motion!=null && Regex("^JA\\s*\\(",RegexOption.IGNORE_CASE).containsMatchIn(source.trimStart())) return null
        val values=mutableListOf<EpsonNumericExpression>()
        if(assignment!=null) {
            val lhs=assignment.groupValues[1]
            values.add(numeric(if(lhs.contains('(')) lhs.substringAfter('(').substringBeforeLast(')') else lhs.drop(1)))
        }
        val rotation=Regex("\\s+ROT$",RegexOption.IGNORE_CASE).containsMatchIn(source)
        if(rotation){require(motion?.groupValues?.get(1).equals("Move",true));source=source.replace(Regex("\\s+ROT$",RegexOption.IGNORE_CASE),"")}
        val expression=value(source,numeric,values)
        val first=expression.base;val modifiers=expression.modifiers
        val simple=modifiers.isEmpty() || (modifiers.size==1 && modifiers.single().let {it is TaskPointExpression.LocalModifier && !it.convert})
        val literalSix=Regex("^XY\\s*\\((.*)\\)(?:/\\d+)?$",RegexOption.IGNORE_CASE).matchEntire(source)?.let {split(it.groupValues[1]).size==6}==true
        if(expression.arithmetic==null && simple && ((first is TaskPointExpression.Base.Coordinates && literalSix) || (motion!=null && first is TaskPointExpression.Base.Reference))) return null
        return EpsonStructuredSource.Statement.Command(if(assignment!=null) "@point-set" else if(motion!!.groupValues[1].equals("Move",true)) "@point-move" else "@point-go",values,if(rotation) "ROT" else "",expression)
    }
    fun value(source:String,numeric:(String)->EpsonNumericExpression,values:MutableList<EpsonNumericExpression>,depth:Int=0):TaskPointExpression {
        require(depth<16 && source.length in 1..8192)
        fun operand(text:String):Int {values.add(numeric(text));require(values.size<=128);return values.lastIndex}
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
                    args.add(text.substring(begin));require(args.size in 4..6)
                    while(args.size<6) args.add("0")
                    TaskPointExpression.Base.Coordinates(args.map(::operand))
                }
                name.equals("P",true) -> TaskPointExpression.Base.Reference(operand(group()))
                Regex("P\\d+",RegexOption.IGNORE_CASE).matches(name) -> TaskPointExpression.Base.Reference(operand(name.drop(1)))
                name.equals("Here",true) -> TaskPointExpression.Base.Here
                name.equals("Local",true) -> TaskPointExpression.Base.Local(operand(group()))
                name.equals("JA",true) -> TaskPointExpression.Base.Joints(split(group()).also {require(it.size==6)}.map(::operand))
                name.equals("LJM",true) -> {
                    val args=split(group());require(args.size in 1..3 && args.none {it.isBlank()})
                    val point=value(args[0],numeric,values,depth+1)
                    val reference=args.getOrNull(1)?.takeIf {it.isNotBlank()}?.let {value(it,numeric,values,depth+1)}
                    val mode=args.getOrNull(2)?.let(::operand)
                    TaskPointExpression.Base.LeastJoint(point,reference,mode)
                }
                (at<source.length && source[at]=='(') -> throw IllegalArgumentException("Unsupported point base: $name")
                else -> TaskPointExpression.Base.Reference(label=name)
            }
        }
        val first=base(); var arithmetic:Pair<Char,TaskPointExpression.Base>?=null
        val modifiers=mutableListOf<TaskPointExpression.Modifier>()
        val rightModifiers=mutableListOf<TaskPointExpression.Modifier>()
        var current=modifiers
        val flagsSeen=mutableSetOf<String>()
        while(true) {
            spaces();if(at==source.length) break
            require(modifiers.size+rightModifiers.size<64)
            val op=source[at++]
            if(op=='@') {
                current.add(TaskPointExpression.LocalModifier(identifier().toInt(),true))
            } else if(op=='/') {
                val flag=identifier().uppercase()
                val kind=when {flag in listOf("L","R")->"hand";flag in listOf("A","B")->"elbow";flag in listOf("F","NF")->"wrist";flag.startsWith("J4F")->"j4";flag.startsWith("J6F")->"j6";else->"local"}
                if(kind=="local") current.add(TaskPointExpression.LocalModifier(flag.toInt(),false))
                else {
                    require(flagsSeen.add(kind)) {"Duplicate point configuration"}
                    val configuration=when(kind) {
                        "hand"->TaskPointConfiguration(hand=if(flag=="R")1 else 2)
                        "elbow"->TaskPointConfiguration(elbow=if(flag=="A")1 else 2)
                        "wrist"->TaskPointConfiguration(wrist=if(flag=="NF")1 else 2)
                        "j4"->TaskPointConfiguration(j4=flag.removePrefix("J4F").toInt())
                        else->TaskPointConfiguration(j6=flag.removePrefix("J6F").toInt())
                    }
                    current.add(TaskPointExpression.ConfigurationModifier(configuration))
                }
            } else {
                require(op in "+-:") { "Unsupported point modifier" }
                val saved=at;val name=identifier().uppercase();spaces()
                if(name.removePrefix("TL") in listOf("X","Y","Z","U","V","W") && at<source.length && source[at]=='(') {
                    require(!name.startsWith("TL") || op!=':') {"Absolute tool offsets are not supported"}
                    current.add(TaskPointExpression.Adjustment(listOf("X","Y","Z","U","V","W").indexOf(name.removePrefix("TL")),op,operand(group()),name.startsWith("TL")))
                } else {
                    require(op!=':' && arithmetic==null && current.none {it is TaskPointExpression.Adjustment}) { "Unsupported point arithmetic sequence" }
                    current=rightModifiers;flagsSeen.clear()
                    at=saved;arithmetic=op to base()
                }
            }
        }
        return TaskPointExpression(first,arithmetic,modifiers,rightModifiers)
    }
}
