package mx.youteachtk.epsonrasimulator.epson.protocol
import java.io.ByteArrayInputStream
import java.io.FilterInputStream
import java.io.File
import java.io.EOFException
import kotlin.math.abs

fun main(args: Array<String>) {
    val example = EpsonFrame(1, 0x6163, 0x70, 1, 0, byteArrayOf(0,0,0,0))
    val wire = EpsonFrameCodec.encode(example)
    check(wire.size == 20)
    val round = EpsonFrameCodec.read(ByteArrayInputStream(wire))!!
    check(round.opcode == 0x70L && round.payload.isEmpty())
    check(EpsonFrameCodec.encode(round).contentEquals(wire))
    check(EpsonFrameCodec.read(ByteArrayInputStream(byteArrayOf())) == null)
    try { EpsonFrameCodec.read(ByteArrayInputStream(wire.copyOf(19))); error("Expected EOF") }
    catch (_: EOFException) { }
    println("Synthetic framing and truncation tests: PASS")
    for (path in args) {
        val data = File(path).readBytes()
        val input = object : FilterInputStream(ByteArrayInputStream(data)) {
            override fun read(b: ByteArray, off: Int, len: Int): Int = super.read(b,off,minOf(len,7))
        }
        var count=0; var offset=0; var poses=0
        val ops=mutableSetOf<Long>()
        while (true) {
            val frame=EpsonFrameCodec.read(input) ?: break
            val encoded=EpsonFrameCodec.encode(frame)
            check(encoded.contentEquals(data.copyOfRange(offset,offset+encoded.size)))
            offset+=encoded.size; count++; ops.add(frame.opcode)
            frame.poseOrNull()?.let { p ->
                check(abs(p.x)<1e-9 && p.y==415.0 && p.z==570.0 && p.u==0.0 && p.v == -90.0 && p.w == -90.0)
                poses++
            }
        }
        check(offset==data.size)
        println("${File(path).name}: $count frames, ${ops.size} opcodes, $poses matching poses, $offset bytes; round-trip PASS (7-byte reads)")
    }
}

class ImportedCaptureTest {
    @org.junit.Test fun originalCaptureRoundTrip() {
        val directory = System.getenv("EPSON_CAPTURE_DIR")
        org.junit.Assume.assumeTrue("Set EPSON_CAPTURE_DIR to reassembled private streams", directory != null)
        val client = java.io.File(directory, "stream-0-55774-to-10001.bin")
        val server = java.io.File(directory, "stream-0-10001-to-55774.bin")
        check(client.length() == 114485L && server.length() == 16214344L)
        main(arrayOf(client.absolutePath, server.absolutePath))
    }
}
