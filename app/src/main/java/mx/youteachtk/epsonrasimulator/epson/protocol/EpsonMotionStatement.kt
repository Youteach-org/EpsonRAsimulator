package mx.youteachtk.epsonrasimulator.epson.protocol

import mx.youteachtk.epsonrasimulator.domain.CartesianPose

/** Canonical numeric source instructions after bounded expression expansion. */
internal sealed interface EpsonMotionStatement {
    data class DefinePoint(val index: Int,val pose: CartesianPose): EpsonMotionStatement
    data class DefineTool(val index: Int,val pose: CartesianPose): EpsonMotionStatement
    data class SelectTool(val index: Int): EpsonMotionStatement
    data class LinearSpeed(val mmPerSecond: Double): EpsonMotionStatement
    data class Move(val pose: CartesianPose?,val point: Int?,val linear: Boolean): EpsonMotionStatement
    companion object {
        private fun re(s:String)=Regex(s,RegexOption.IGNORE_CASE)
        private val point=re("P(\\d+)\\s*=\\s*XY\\(([^()]*)\\)")
        private val tool=re("TLSet\\s+(\\d+),\\s*XY\\(([^()]*)\\)")
        private val select=re("Tool\\s+(\\d+)")
        private val speed=re("SpeedS\\s+(\\S+)")
        private val move=re("(Go|Move)\\s+(?:P(\\d+)|XY\\(([^()]*)\\))")
        private fun index(s:String,max:Int)=requireNotNull(s.toIntOrNull()).also {require(it in 0..max)}
        private fun pose(s:String):CartesianPose {
            val v=s.split(',').map {requireNotNull(it.trim().toDoubleOrNull())}
            require(v.size==6 && v.all {it.isFinite()})
            require(v.take(3).all {kotlin.math.abs(it)<=2000} && v.drop(3).all {kotlin.math.abs(it)<=360})
            return CartesianPose(v[0],v[1],v[2],v[5],v[4],v[3])
        }
        fun parse(line:String):EpsonMotionStatement? {
            point.matchEntire(line)?.let {return DefinePoint(index(it.groupValues[1],999),pose(it.groupValues[2]))}
            tool.matchEntire(line)?.let {return DefineTool(index(it.groupValues[1],15).also {n->require(n>0)},pose(it.groupValues[2]))}
            select.matchEntire(line)?.let {return SelectTool(index(it.groupValues[1],15))}
            speed.matchEntire(line)?.let {return LinearSpeed(requireNotNull(it.groupValues[1].toDoubleOrNull()).also {v->require(v.isFinite() && v in 0.1..2000.0)})}
            move.matchEntire(line)?.let {
                val p=it.groupValues[2]
                return Move(if(p.isEmpty()) pose(it.groupValues[3]) else null,if(p.isNotEmpty()) index(p,999) else null,it.groupValues[1].equals("Move",true))
            }
            return null
        }
    }
}
