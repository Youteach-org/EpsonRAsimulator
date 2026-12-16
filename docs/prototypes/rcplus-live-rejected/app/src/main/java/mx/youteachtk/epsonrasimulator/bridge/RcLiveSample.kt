package mx.youteachtk.epsonrasimulator.bridge

import java.net.URLDecoder

data class RcLiveSample(val epoch:String,val sequence:Long,val ageMs:Long,val project:String,
    val joints:List<Double>,val board:List<Double>?,val boardError:String) {
    companion object {
        fun parse(text:String):RcLiveSample {
            require(text.length<=16384) {"Muestra demasiado grande"}
            val f=text.split('|')
            require(f.size==9 && f[0]=="RA1" && f[5]=="C4-A601S") {"Formato RC+ incompatible"}
            require(f[1].matches(Regex("[0-9a-f]{32}"))) {"Sesión inválida"}
            val sequence=f[2].toLongOrNull();val age=f[3].toLongOrNull()
            require(sequence!=null && sequence>0 && age!=null && age in 0..2000) {"Datos de RC+ sin actualizar"}
            fun numbers(value:String,count:Int):List<Double> {
                val list=value.split(',').map {it.toDoubleOrNull()}
                require(list.size==count && list.all {it!=null && it.isFinite() && kotlin.math.abs(it)<=100000}) {"Coordenadas inválidas"}
                return list.map {it!!}
            }
            val joints=numbers(f[6],6)
            require(joints.all {kotlin.math.abs(it)<=720}) {"Articulación fuera de rango"}
            val board=if(f[7]=="-")null else numbers(f[7],9).also {require(it.drop(6).all {size->size>0}) {"Dimensiones inválidas"}}
            val project=URLDecoder.decode(f[4],"UTF-8")
            require(project=="PruebaEmotions") {"Proyecto RC+ inesperado"}
            return RcLiveSample(f[1],sequence,age,project,joints,board,URLDecoder.decode(f[8],"UTF-8"))
        }
    }
}

class RcLiveSequence {
    private var epoch:String?=null
    private var sequence=0L
    fun accept(sample:RcLiveSample):Boolean {
        if(sample.epoch==epoch && sample.sequence<=sequence)return false
        epoch=sample.epoch;sequence=sample.sequence;return true
    }
}
