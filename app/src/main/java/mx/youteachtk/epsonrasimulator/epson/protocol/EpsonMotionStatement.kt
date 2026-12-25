package mx.youteachtk.epsonrasimulator.epson.protocol

import mx.youteachtk.epsonrasimulator.domain.CartesianPose

/** Canonical numeric source instructions after bounded expression expansion. */
internal sealed interface EpsonMotionStatement {
    data class DefinePoint(val index: Int,val pose: CartesianPose,val local: Int=0): EpsonMotionStatement
    data class DefineTool(val index: Int,val pose: CartesianPose): EpsonMotionStatement
    data class DefineLocal(val index:Int,val pose:CartesianPose):EpsonMotionStatement
    data class LoadPoints(val file:String,val merge:Boolean):EpsonMotionStatement
    data class SelectTool(val index: Int): EpsonMotionStatement
    data class LinearSpeed(val mmPerSecond: Double): EpsonMotionStatement
    data class LinearAcceleration(val acceleration:Double,val deceleration:Double):EpsonMotionStatement
    data class RotationSpeed(val degreesPerSecond:Double):EpsonMotionStatement
    data class RotationAcceleration(val acceleration:Double,val deceleration:Double):EpsonMotionStatement
    data class Move(val pose: CartesianPose?,val point: Int?,val linear: Boolean,val local:Int?=null,val label:String?=null,val rot:Boolean=false): EpsonMotionStatement
    companion object {
        private fun re(s:String)=Regex(s,RegexOption.IGNORE_CASE)
        private val load=re("LoadPoints\\s+\"([A-Za-z0-9_ -]{1,64}\\.pts)\"(?:\\s*,\\s*(Merge))?")
        private val local=re("Local\\s+(\\d+),\\s*XY\\(([^()]*)\\)")
        private val point=re("P(\\d+)\\s*=\\s*XY\\(([^()]*)\\)(?:\\s*/(\\d+))?")
        private val tool=re("TLSet\\s+(\\d+),\\s*XY\\(([^()]*)\\)")
        private val select=re("Tool\\s+(\\d+)")
        private val speed=re("SpeedS\\s+(\\S+)")
        private val rotationSpeed=re("SpeedR\\s+(\\S+)")
        private val acceleration=re("Accel(S|R)\\s+([^,]+)(?:,\\s*([^,]+))?")
        private val move=re("(Go|Move)\\s+(?:([A-Za-z_][A-Za-z0-9_]*)|XY\\(([^()]*)\\))(?:\\s*/(\\d+))?(?:\\s+(ROT))?")
        private fun index(s:String,max:Int)=requireNotNull(s.toIntOrNull()).also {require(it in 0..max)}
        private fun pose(s:String):CartesianPose {
            val v=s.split(',').map {requireNotNull(it.trim().toDoubleOrNull())}
            require(v.size==6 && v.all {it.isFinite()})
            require(v.take(3).all {kotlin.math.abs(it)<=2000} && v.drop(3).all {kotlin.math.abs(it)<=360})
            return CartesianPose(v[0],v[1],v[2],v[5],v[4],v[3])
        }
        fun parse(line:String):EpsonMotionStatement? {
            load.matchEntire(line)?.let {return LoadPoints(it.groupValues[1].lowercase(java.util.Locale.ROOT),it.groupValues[2].isNotEmpty())}
            local.matchEntire(line)?.let {return DefineLocal(index(it.groupValues[1],15).also {n->require(n>0)},pose(it.groupValues[2]))}
            point.matchEntire(line)?.let {return DefinePoint(index(it.groupValues[1],999),pose(it.groupValues[2]),index(it.groupValues[3].ifEmpty {"0"},15))}
            tool.matchEntire(line)?.let {return DefineTool(index(it.groupValues[1],15).also {n->require(n>0)},pose(it.groupValues[2]))}
            select.matchEntire(line)?.let {return SelectTool(index(it.groupValues[1],15))}
            speed.matchEntire(line)?.let {return LinearSpeed(requireNotNull(it.groupValues[1].toDoubleOrNull()).also {v->require(v.isFinite() && v in 0.1..2000.0)})}
            rotationSpeed.matchEntire(line)?.let {return RotationSpeed(requireNotNull(it.groupValues[1].toDoubleOrNull()).also {v->require(v.isFinite() && v in 0.1..1000.0)})}
            acceleration.matchEntire(line)?.let {
                val a=requireNotNull(it.groupValues[2].trim().toDoubleOrNull())
                val d=requireNotNull(it.groupValues[3].ifEmpty {it.groupValues[2]}.trim().toDoubleOrNull())
                require(a.isFinite() && d.isFinite() && a>0.0 && d>0.0)
                if(it.groupValues[1].equals("R",true)) {
                    require(a in 0.1..5000.0 && d in 0.1..5000.0)
                    return RotationAcceleration(a,d)
                }
                return LinearAcceleration(a,d)
            }
            move.matchEntire(line)?.let {
                require(it.groupValues[5].isEmpty() || it.groupValues[1].equals("Move",true))
                val p=it.groupValues[2]
                val number=Regex("P(\\d+)",RegexOption.IGNORE_CASE).matchEntire(p)?.groupValues?.get(1)
                return Move(if(p.isEmpty()) pose(it.groupValues[3]) else null,number?.let {v->index(v,999)},it.groupValues[1].equals("Move",true),it.groupValues[4].takeIf {v->v.isNotEmpty()}?.let {v->index(v,15)},p.takeIf {v->v.isNotEmpty() && number==null},it.groupValues[5].isNotEmpty())
            }
            return null
        }
    }
}
