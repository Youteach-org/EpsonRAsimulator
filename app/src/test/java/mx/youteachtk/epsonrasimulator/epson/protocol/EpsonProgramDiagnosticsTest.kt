package mx.youteachtk.epsonrasimulator.epson.protocol

import mx.youteachtk.epsonrasimulator.runtime.AppRuntimeFactory
import org.junit.Assert.*
import org.junit.Test

class EpsonProgramDiagnosticsTest {
    @Test fun rejectedSourceKeepsUsbSessionAndExplainsFailureUntilSuccessfulOpen() {
        val files=EpsonProjectFileStore()
        fun upload(source:String) {
            val peer=Any();check(files.acquire(peer))
            check(files.commit(peer,"main.prg",source.toByteArray()));files.release(peer)
        }
        val controller=EpsonSourceProgramController(AppRuntimeFactory.createDefault().runtime,files)
        val diagnostics=mutableListOf<String?>()
        val protocol=EpsonProgramProtocol(123,controller,diagnostic={diagnostics.add(it)})
        val request=EpsonFrame(1,123,0x15e,0,0,ByteArray(4))
        upload("Function main\nPrint 123\nFend")
        assertEquals(0x66L,protocol.respond(request)!!.opcode)
        assertTrue(diagnostics.last()!!.contains("Unsupported",ignoreCase=true))
        assertFalse(controller.isOpen)
        upload("Function main\nOut 9,54\nFend")
        assertEquals(0x65L,protocol.respond(request)!!.opcode)
        assertNull(diagnostics.last())
        assertTrue(controller.isOpen)
        protocol.close()
    }

    @Test fun programDiagnosticsAreBoundedAndSeparateFromTransportErrors() {
        val server=EpsonTcpServer { emptyList() }
        server.reportProgramDiagnostic("bad\n".repeat(200))
        val state=server.status()
        assertTrue(state.programError!!.length<=300)
        assertFalse(state.programError!!.contains('\n'))
        assertNull(state.lastError)
        server.reportProgramDiagnostic(null)
        assertNull(server.status().programError)
    }
}
