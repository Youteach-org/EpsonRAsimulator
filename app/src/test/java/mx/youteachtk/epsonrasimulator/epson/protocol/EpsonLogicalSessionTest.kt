package mx.youteachtk.epsonrasimulator.epson.protocol

import mx.youteachtk.epsonrasimulator.domain.CartesianPose
import mx.youteachtk.epsonrasimulator.runtime.AppRuntimeFactory
import mx.youteachtk.epsonrasimulator.runtime.SharedRuntime
import org.junit.Assert.*
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.IOException
import java.io.OutputStream
import java.io.PipedInputStream
import java.io.PipedOutputStream
import java.net.Socket
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

class EpsonLogicalSessionTest {
    @Test fun exactDisconnectReplacesHandlerOnTheSameTcpConnectionWithoutReply() {
        val created=LinkedBlockingQueue<ProbeSession>()
        val count=AtomicInteger()
        val server=EpsonTcpServer { emptyList() }
        server.setSessionFactory { emit,abort ->
            ProbeSession(count.incrementAndGet(),emit,abort).also {created.add(it)}
        }
        try {
            Socket("127.0.0.1",server.start(0)).use {socket ->
                socket.soTimeout=2000
                val first=next(created)
                send(socket,query());assertEquals(1L,read(socket).parameter)
                // RC+ may carry a nonzero per-peer fieldB on global controls.
                send(socket,disconnect().copy(fieldB=301))
                assertTrue("Old logical session was not closed",first.closed.await(2,TimeUnit.SECONDS))
                val second=next(created)
                assertEquals(1,first.closeCount.get())
                assertEquals(1,first.received.size)
                send(socket,query());assertEquals(2L,read(socket).parameter)
                assertEquals(1,second.received.size)
                assertEquals(1L,server.status().connections)
                assertNotNull(server.status().peer)
                assertNull(server.status().lastError)
            }
        } finally {server.close()}
    }

    @Test fun greetingConsoleRegistrationAndMalformedDisconnectNeverResetSession() {
        val created=LinkedBlockingQueue<ProbeSession>()
        val count=AtomicInteger()
        val server=EpsonTcpServer {emptyList()}
        server.setSessionFactory {emit,abort -> ProbeSession(count.incrementAndGet(),emit,abort).also {created.add(it)}}
        try {
            Socket("127.0.0.1",server.start(0)).use {socket ->
                socket.soTimeout=2000
                val first=next(created)
                val frames=listOf(
                    disconnect().copy(parameter=1,wireBody=ByteArray(4)),
                    EpsonFrame(1,0,0xa8,0,0,ByteArray(4)),
                    disconnect().copy(fieldA=1),
                    disconnect().copy(parameter=3),disconnect().copy(declaredLength=4),
                    disconnect().copy(wireBody=ByteArray(4)),
                    disconnect().copy(wireBody=byteArrayOf(1,1,0,0)))
                for(frame in frames) {send(socket,frame);assertEquals(1L,read(socket).parameter)}
                assertEquals(frames.size,first.received.size)
                assertEquals(0,first.closeCount.get())
                assertEquals(1,count.get())
            }
        } finally {server.close()}
    }

    @Test fun emissionsAndAbortFromRetiredHandlerCannotAffectItsReplacement() {
        val created=LinkedBlockingQueue<ProbeSession>()
        val count=AtomicInteger()
        val server=EpsonTcpServer {emptyList()}
        server.setSessionFactory {emit,abort ->
            ProbeSession(count.incrementAndGet(),emit,abort,onClose={
                emit(listOf(query().copy(opcode=0xdead)));abort()
            }).also {created.add(it)}
        }
        try {
            Socket("127.0.0.1",server.start(0)).use {socket ->
                socket.soTimeout=2000
                val first=next(created)
                send(socket,disconnect())
                assertTrue(first.closed.await(2,TimeUnit.SECONDS))
                next(created)
                first.emit(listOf(query().copy(opcode=0xbeef)))
                first.abort()
                send(socket,query())
                val response=read(socket)
                assertEquals(0x71L,response.opcode);assertEquals(2L,response.parameter)
                assertNull(server.status().lastError)
                assertEquals(1L,server.status().connections)
            }
        } finally {server.close()}
    }

    @Test fun queuedRepliesFromOldGenerationAreDiscardedWhenWriterResumes() {
        val peer=BlockedWritePeer()
        val listener=SinglePeerListener(peer)
        val created=LinkedBlockingQueue<ProbeSession>()
        val count=AtomicInteger()
        val server=EpsonTcpServer {emptyList()}
        server.setSessionFactory {emit,abort -> ProbeSession(count.incrementAndGet(),emit,abort).also {created.add(it)}}
        try {
            server.startTransport {listener}
            val first=next(created)
            first.emit(listOf(query().copy(opcode=0x71)))
            assertTrue(peer.writeStarted.await(2,TimeUnit.SECONDS))
            first.emit(listOf(query().copy(opcode=0xdead)))
            peer.requests.write(EpsonFrameCodec.encode(disconnect()))
            assertTrue(first.closed.await(2,TimeUnit.SECONDS))
            val second=next(created)
            second.emit(listOf(query().copy(opcode=0x72)))
            peer.releaseWrite.countDown()
            // A write already in progress can finish; an old queued reply cannot follow it.
            assertEquals(0x71L,nextFrame(peer.written).opcode)
            assertEquals(0x72L,nextFrame(peer.written).opcode)
            assertNull(peer.written.poll(100,TimeUnit.MILLISECONDS))
        } finally {peer.releaseWrite.countDown();server.close()}
    }

    @Test fun newRealHandlersRetainProjectPointsAndIoButReleaseOldUpload() {
        val owner=Executors.newSingleThreadExecutor()
        val runtime=owner.submit<SharedRuntime> {AppRuntimeFactory.createDefault().runtime}.get()
        val files=EpsonProjectFileStore()
        val uploadOwner=Any()
        val pointBytes=EpsonPointTable.encode(mapOf(299 to EpsonPointData(CartesianPose(90.0,0.0,0.0))))
        check(files.acquire(uploadOwner))
        check(files.commit(uploadOwner,"lab.sprj","SystemProperties {\nsGUID=\"12345678-1234-1234-1234-123456789abc\"\n}".toByteArray()))
        check(files.commit(uploadOwner,"main.prg","Function main\nOut 9,CX(P299)\nFend".toByteArray()))
        check(files.commit(uploadOwner,"robot1.pts",pointBytes));files.release(uploadOwner)
        val programs=EpsonSourceProgramController(runtime,files)
        assertTrue(owner.submit<Boolean> {programs.open()}.get())
        val motion=owner.submit<EpsonJointMotionController> {EpsonJointMotionController(runtime)}.get()
        val base=EpsonSimulationProtocol(123)
        val commands=EpsonCommandProtocol(base)
        val created=LinkedBlockingQueue<Int>()
        val count=AtomicInteger()
        val server=EpsonTcpServer(base::greeting,commands::exchange)
        server.setSessionFactory {emit,abort ->
            EpsonRemoteMotionSession(base,commands,motion,{owner.execute(it)},emit,abort,
                files=EpsonFileTransferProtocol(123,files,beforePointCommit=programs::canCommitPointFile,
                    pointCommitted=programs::pointFileCommitted),
                programs=EpsonProgramProtocol(123,programs,emit=emit),io=runtimeIoProtocol(123,runtime),
                points=EpsonPointEditorProtocol(123,programs::editorPoint,programs::editorCurrentPointFile,
                    programs::editorProjectIdentity)).also {created.add(count.incrementAndGet())}
        }
        try {
            Socket("127.0.0.1",server.start(0)).use {socket ->
                socket.soTimeout=2000
                assertEquals(0xfL,read(socket).opcode);assertEquals(1,next(created))
                send(socket,EpsonFrame(1,0,0x161,0,0,ByteArray(4)))
                val identity=read(socket);assertEquals(0x162L,identity.opcode)
                val writeIo=EpsonFrame(1,0,0x216,(73L shl 16) or 0x501,0,byteArrayOf(0,0,0,0x80.toByte()))
                send(socket,writeIo);assertEquals(0x65L,read(socket).opcode)
                val path="\\Mounted Volume\\Project\\staged.prg\u0000".toByteArray()
                send(socket,EpsonFrame(1,0,0x97,1,path.size,path));assertEquals(0x98L,read(socket).opcode)
                send(socket,disconnect());assertEquals(2,next(created))
                send(socket,disconnect().copy(parameter=1,wireBody=ByteArray(4)))
                assertEquals(0xfL,read(socket).opcode)
                send(socket,EpsonFrame(1,0,0x161,0,0,ByteArray(4)))
                val nextIdentity=read(socket);assertEquals(0x162L,nextIdentity.opcode)
                assertArrayEquals(identity.payload,nextIdentity.payload)
                send(socket,EpsonFrame(1,0,0x26a,1,0,byteArrayOf(0x2b,1,0,0)))
                val point=read(socket);assertEquals(0x26bL,point.opcode)
                assertTrue(point.payload.toString(Charsets.US_ASCII).startsWith("90.000000,"))
                send(socket,EpsonFrame(1,0,0x212,(73L shl 16) or 5,0,ByteArray(4)))
                assertArrayEquals(byteArrayOf(1,0,0,0),read(socket).wireBody)
                send(socket,EpsonFrame(1,0,0x97,1,path.size,path));assertEquals(0x98L,read(socket).opcode)
                send(socket,EpsonFrame(1,0,0x97,5,0,ByteArray(4)));assertEquals(0x98L,read(socket).opcode)
                assertArrayEquals(pointBytes,files.snapshot().getValue("robot1.pts"))
                assertFalse(files.snapshot().containsKey("staged.prg"))
                assertTrue(owner.submit<Boolean> {programs.isOpen}.get())
                assertEquals(1L,server.status().connections)
            }
        } finally {
            server.close()
            owner.submit {motion.close()}.get()
            owner.shutdownNow();owner.awaitTermination(2,TimeUnit.SECONDS)
        }
    }

    private class ProbeSession(val id:Int,val emit:(List<EpsonFrame>)->Unit,val abort:()->Unit,
        val onClose:()->Unit={}) : EpsonPeerSession {
        val received=LinkedBlockingQueue<EpsonFrame>()
        val closed=CountDownLatch(1)
        val closeCount=AtomicInteger()
        override fun receive(frame:EpsonFrame) {
            received.add(frame)
            emit(listOf(EpsonFrame(frame.fieldA,123,0x71,id.toLong(),0,ByteArray(4))))
        }
        override fun close() {closeCount.incrementAndGet();onClose();closed.countDown()}
    }

    private class BlockedWritePeer : EpsonStreamPeer {
        val requests=PipedOutputStream()
        override val input=PipedInputStream(requests,8192)
        val writeStarted=CountDownLatch(1)
        val releaseWrite=CountDownLatch(1)
        val written=LinkedBlockingQueue<ByteArray>()
        private val firstWrite=AtomicBoolean(true)
        private val closed=AtomicBoolean()
        override val description="controlled test peer"
        override val isClosed get()=closed.get()
        override val output=object:OutputStream() {
            override fun write(value:Int) {throw IOException("Expected a complete frame write")}
            override fun write(bytes:ByteArray,offset:Int,length:Int) {
                if(firstWrite.compareAndSet(true,false)) {
                    writeStarted.countDown()
                    if(!releaseWrite.await(3,TimeUnit.SECONDS)) throw IOException("Test writer wait expired")
                }
                written.add(bytes.copyOfRange(offset,offset+length))
            }
        }
        override fun setReadTimeout(millis:Int) {}
        override fun close() {closed.set(true);releaseWrite.countDown();requests.close();input.close()}
    }
    private class SinglePeerListener(private val peer:BlockedWritePeer):EpsonStreamListener {
        private val accepted=AtomicBoolean()
        private val closed=CountDownLatch(1)
        override val transport="test"
        override val port=0
        override val isClosed get()=closed.count==0L
        override fun accept():EpsonStreamPeer {
            if(accepted.compareAndSet(false,true)) return peer
            closed.await();throw IOException("Closed")
        }
        override fun close() {closed.countDown();peer.close()}
    }
    private fun disconnect()=EpsonFrame(0,0,0xf,4,0,byteArrayOf(1,0,0,0))
    private fun query()=EpsonFrame(1,0,0x70,0,0,ByteArray(4))
    private fun send(socket:Socket,frame:EpsonFrame)=socket.getOutputStream().write(EpsonFrameCodec.encode(frame))
    private fun read(socket:Socket)=requireNotNull(EpsonFrameCodec.read(socket.getInputStream()))
    private fun <T> next(queue:LinkedBlockingQueue<T>):T=requireNotNull(queue.poll(2,TimeUnit.SECONDS)) {"Expected a new logical session"}
    private fun nextFrame(queue:LinkedBlockingQueue<ByteArray>)=requireNotNull(EpsonFrameCodec.read(ByteArrayInputStream(next(queue))))
}
