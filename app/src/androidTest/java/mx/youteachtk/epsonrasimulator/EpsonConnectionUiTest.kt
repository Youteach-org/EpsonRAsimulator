package mx.youteachtk.epsonrasimulator

import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import mx.youteachtk.epsonrasimulator.epson.protocol.*
import mx.youteachtk.epsonrasimulator.ui.AppExperienceRoot
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.net.Socket

@RunWith(AndroidJUnit4::class)
class EpsonConnectionUiTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test fun activeServerKeepsVisibleScreenAwakeAndReleasesItWhenStoppedOrDisposed() {
        lateinit var session: AppSessionViewModel
        lateinit var contentView: android.view.View
        compose.activityRule.scenario.onActivity { activity ->
            session = AppSessionViewModel()
            session.setForeground(true)
            activity.setContent {
                contentView = androidx.compose.ui.platform.LocalView.current
                MaterialTheme { AppExperienceRoot(session) }
            }
        }
        try {
            compose.waitForIdle()
            compose.runOnIdle { assertFalse(contentView.keepScreenOn) }
            compose.runOnIdle { session.epsonServer.start(0) }
            compose.waitUntil(5000) { contentView.keepScreenOn }
            compose.runOnIdle { session.epsonServer.close() }
            compose.waitUntil(5000) { !contentView.keepScreenOn }
            compose.runOnIdle { session.epsonServer.start(0) }
            compose.waitUntil(5000) { contentView.keepScreenOn }
            compose.activityRule.scenario.onActivity { it.setContent { MaterialTheme {} } }
            compose.waitForIdle()
            compose.runOnIdle { assertFalse(contentView.keepScreenOn) }
        } finally {
            compose.activityRule.scenario.onActivity { session.setForeground(false) }
        }
    }

    @Test fun usbEnumerationCanWaitBeforeRcPlusOpensItsSession() {
        lateinit var session: AppSessionViewModel
        compose.activityRule.scenario.onActivity { activity ->
            session = AppSessionViewModel()
            session.setForeground(true)
            activity.setContent { MaterialTheme { AppExperienceRoot(session) } }
        }
        try {
            compose.onNodeWithTag("project-menu").performClick()
            compose.onNodeWithText("Conexión Epson RC+").performClick()
            compose.onNodeWithTag("epson-start").performScrollTo().performClick()
            compose.waitUntil(5000) { session.epsonServer.status().running }
            Socket("127.0.0.1",session.epsonServer.status().port).use { socket ->
                socket.soTimeout=2000
                assertEquals(0x0fL,EpsonFrameCodec.read(socket.getInputStream())!!.opcode)
                // Importing the USB device precedes the human pressing Connect in RC+.
                Thread.sleep(4200)
                socket.getOutputStream().write(EpsonFrameCodec.encode(EpsonFrame(1,0,0x70,1,0,ByteArray(4))))
                val response=EpsonFrameCodec.read(socket.getInputStream())
                assertNotNull("Android closed the USB backend before RC+ could connect",response)
                assertEquals(0x71L,response!!.opcode)
            }
        } finally {
            compose.activityRule.scenario.onActivity { session.setForeground(false) }
        }
    }

    @Test fun socketRegistersIndependentConsolesWithoutMovingRobot() {
        lateinit var session: AppSessionViewModel
        compose.activityRule.scenario.onActivity { activity ->
            session = AppSessionViewModel()
            session.setForeground(true)
            activity.setContent { MaterialTheme { AppExperienceRoot(session) } }
        }
        try {
            compose.onNodeWithTag("project-menu").performClick()
            compose.onNodeWithText("Conexi\u00f3n Epson RC+").performClick()
            compose.onNodeWithTag("epson-start").performScrollTo().performClick()
            compose.waitUntil(5000) { session.epsonServer.status().running }
            Socket("127.0.0.1", session.epsonServer.status().port).use { socket ->
                socket.soTimeout = 2000
                EpsonFrameCodec.read(socket.getInputStream())!!
                fun send(channel: Int, op: Long, parameter: Long, flags: Int = 0) {
                    socket.getOutputStream().write(EpsonFrameCodec.encode(EpsonFrame(
                        channel,0,op,parameter,0,ByteArray(4) { (flags ushr (8*it)).toByte() })))
                }
                fun read(op: Long, channel: Int): EpsonFrame {
                    val response = EpsonFrameCodec.read(socket.getInputStream())!!
                    assertEquals(op,response.opcode)
                    assertEquals(channel,response.fieldA)
                    return response
                }
                send(1,0xa8,0x10001,8); read(0x65,1)
                send(1,0xb3,70503); read(0x65,1)
                for (slot in listOf(2L,0L)) {
                    send(1,0x83,slot)
                    assertArrayEquals(byteArrayOf(0),read(0x84,1).payload)
                }
                send(1,0x8f,0)
                val options = read(0x90,1)
                assertEquals(0L,options.parameter)
                assertEquals(0,options.declaredLength)
                send(1,0x23c,2)
                assertEquals(0L,read(0x23d,1).parameter)
                send(1,0x23c,1)
                assertEquals(5133,read(0x23d,1).declaredLength)
                send(1,0x70,2)
                assertEquals("7.5.3\u0000",read(0x71,1).payload.toString(Charsets.US_ASCII))
                send(1,0xcb,1)
                val robot = read(0xcc,1)
                assertEquals(376,robot.declaredLength)
                assertEquals("C4-A601S",robot.payload.takeWhile { it != 0.toByte() }.toByteArray().toString(Charsets.US_ASCII))
                send(1,0xcf,0)
                assertEquals(88,read(0xd0,1).declaredLength)
                send(1,0x1f4,511)
                val status = read(0x1f5,1)
                assertEquals(32,status.declaredLength)
                assertEquals(0x08,status.payload[0].toInt())
                assertEquals(3,status.payload[8].toInt())
                send(2,0xb3,70503); read(0x66,2)
                send(2,0xa8,1,1); read(0x65,2)
                send(1,0xa8,0,8) // release is one-way
                send(1,0xb3,70503); read(0x66,1)
                send(2,0xb3,70503); read(0x65,2)
            }
            compose.activityRule.scenario.onActivity {
                assertEquals(List(6) { 0.0 },session.bundle.runtime.state.jointState.values)
                assertNull(session.bundle.runtime.state.motionOwner)
            }
        } finally {
            compose.activityRule.scenario.onActivity { session.setForeground(false) }
        }
    }

    @Test fun socketJointCommandCompletesAfterVisibleRuntimeTrajectory() {
        lateinit var session: AppSessionViewModel
        compose.activityRule.scenario.onActivity { activity ->
            session = AppSessionViewModel()
            session.setForeground(true)
            activity.setContent { MaterialTheme { AppExperienceRoot(session) } }
        }
        try {
            compose.onNodeWithTag("project-menu").performClick()
            compose.onNodeWithText("Conexión Epson RC+").performClick()
            compose.onNodeWithTag("epson-start").performScrollTo().performClick()
            compose.waitUntil(5000) { session.epsonServer.status().running }
            val target = listOf(5.0, -5.0, 10.0, 5.0, 5.0, 10.0)
            Socket("127.0.0.1", session.epsonServer.status().port).use { socket ->
                socket.soTimeout = 5000
                EpsonFrameCodec.read(socket.getInputStream())!!
                val body = "Go JA(5,-5,10,5,5,10)\u0000".toByteArray(Charsets.US_ASCII)
                socket.getOutputStream().write(EpsonFrameCodec.encode(EpsonFrame(1,0,0x2c8,1,body.size,body)))
                assertEquals(0x2dbL, EpsonFrameCodec.read(socket.getInputStream())!!.opcode)
                assertEquals(0x2c0L, EpsonFrameCodec.read(socket.getInputStream())!!.opcode)
                compose.activityRule.scenario.onActivity { assertNotEquals(target, session.bundle.runtime.state.jointState.values) }
                assertEquals(0x2f1L, EpsonFrameCodec.read(socket.getInputStream())!!.opcode)
                assertEquals(0x2dcL, EpsonFrameCodec.read(socket.getInputStream())!!.opcode)
                compose.activityRule.scenario.onActivity {
                    assertEquals(target, session.bundle.runtime.state.jointState.values)
                    assertNull(session.bundle.runtime.state.motionOwner)
                }
            }
        } finally {
            compose.activityRule.scenario.onActivity { session.setForeground(false) }
        }
    }

    @Test fun menuStartsRealListenerAndUnknownCommandReturnsFailure() {
        lateinit var session: AppSessionViewModel
        compose.activityRule.scenario.onActivity { activity ->
            session = AppSessionViewModel()
            session.setForeground(true)
            activity.setContent { MaterialTheme { AppExperienceRoot(session) } }
        }
        try {
            compose.onNodeWithTag("project-menu").performClick()
            compose.onNodeWithText("Conexión Epson RC+").performClick()
            compose.onNodeWithTag("epson-start").performScrollTo().performClick()
            compose.waitUntil(5000) { session.epsonServer.status().running }
            Socket("127.0.0.1", session.epsonServer.status().port).use { socket ->
                socket.soTimeout = 2000
                assertEquals(0x0fL, EpsonFrameCodec.read(socket.getInputStream())!!.opcode)
                val query = EpsonFrame(1, 0, 0x70, 1, 0, ByteArray(4))
                socket.getOutputStream().write(EpsonFrameCodec.encode(query))
                val response = EpsonFrameCodec.read(socket.getInputStream())!!
                assertEquals("7.0.0.0\u0000", response.payload.toString(Charsets.US_ASCII))
                socket.getOutputStream().write(EpsonFrameCodec.encode(query.copy(opcode = 0x228)))
                val error = EpsonFrameCodec.read(socket.getInputStream())!!
                assertEquals(0x66L, error.opcode)
                assertEquals(4660L, error.parameter)
                val printBody = "Print 123\u0000".toByteArray(Charsets.US_ASCII)
                socket.getOutputStream().write(EpsonFrameCodec.encode(query.copy(
                    opcode = 0x2c8, parameter = 0x01000001,
                    declaredLength = printBody.size, wireBody = printBody)))
                val exchange = List(5) { EpsonFrameCodec.read(socket.getInputStream())!! }
                assertEquals(listOf(0x2dbL, 0x2c0L, 0x2f3L, 0x2f1L, 0x2dcL), exchange.map { it.opcode })
                assertEquals(" 123\r\n\u0000", exchange[2].payload.toString(Charsets.US_ASCII))
            }
            // Socket replies can arrive before the UI's next status observation.
            compose.waitUntil(5000) {
                compose.onAllNodes(hasTestTag("epson-stop") and isEnabled()).fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithTag("epson-stop").performScrollTo().performClick()
            compose.waitUntil(5000) { !session.epsonServer.status().running }
        } finally {
            compose.activityRule.scenario.onActivity { session.setForeground(false) }
        }
    }
}
