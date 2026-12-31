package mx.youteachtk.epsonrasimulator.epson.protocol

import java.text.SimpleDateFormat
import java.util.Date
import java.util.GregorianCalendar
import java.util.Locale
import java.util.TimeZone

/** Ordinary point-file envelope accepted by the installed native editor loader. */
object EpsonPointFileEnvelope {
    fun wrap(body:ByteArray,epochMillis:Long=System.currentTimeMillis()):ByteArray {
        require(body.size in 1..EpsonProjectFileStore.MAX_FILE_BYTES-96) {"Point file exceeds storage limit"}
        require(body.all {(it.toInt() and 255) in 32..126 || it.toInt() in listOf(9,10,13)}) {"Point file requires ASCII text"}
        require(epochMillis in -62135596800000L..253402300799999L) {"Point timestamp requires a four-digit year"}
        val stamp=timestampFormat().format(Date(epochMillis))
        val size=(96+body.size).toString().padStart(10,'0')
        val header="ENVT0100,LM:$stamp,DS:$size,CS:00000,MA:02-00-00-00-00-01,EI:           \r\n".toByteArray(Charsets.US_ASCII)
        check(header.size==96)
        return header+body
    }
    /** Fresh, strict UTC formatter: compatible with Android API 24 and thread confinement. */
    internal fun timestampFormat()=SimpleDateFormat("yyyy/MM/dd HH:mm:ss:SSS",Locale.ROOT).apply {
        calendar=GregorianCalendar(TimeZone.getTimeZone("UTC"),Locale.ROOT).apply {
            gregorianChange=Date(Long.MIN_VALUE)
            isLenient=false
        }
        timeZone=TimeZone.getTimeZone("UTC")
        isLenient=false
    }
}
