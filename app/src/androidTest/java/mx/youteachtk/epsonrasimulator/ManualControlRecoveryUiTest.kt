package mx.youteachtk.epsonrasimulator

import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import mx.youteachtk.epsonrasimulator.domain.JointState
import mx.youteachtk.epsonrasimulator.kinematics.*
import mx.youteachtk.epsonrasimulator.runtime.*
import mx.youteachtk.epsonrasimulator.runtime.training.SchoolGripper
import mx.youteachtk.epsonrasimulator.ui.C4RobotScene
import mx.youteachtk.epsonrasimulator.ui.PrecisionCameraManipulator
import mx.youteachtk.epsonrasimulator.ui.visual.tcp.CartesianJogPanel
import io.github.sceneview.math.Position
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ManualControlRecoveryUiTest {
    @get:Rule val compose=createAndroidComposeRule<MainActivity>()

    @Test fun rejectedJointMoveLeavesManualControlsUsable() {
        compose.mainClock.autoAdvance=false
        val b=AppRuntimeFactory.createDefault(mountSchoolGripper=true)
        val r=b.runtime
        val programming=mx.youteachtk.epsonrasimulator.ui.visual.programming.VisualProgrammingSession()
        compose.activityRule.scenario.onActivity {a->a.setContent {
            MaterialTheme {mx.youteachtk.epsonrasimulator.ui.RobotTrainerScreen(r,b.projectRuntime,
                b.adapters.visualSourceLanguageFor(r.state.simulatorAdapterId),programming)}
        }}
        compose.mainClock.advanceTimeBy(500);compose.waitForIdle()
        compose.onNodeWithTag("joint-plus-J1").performScrollTo().assertIsEnabled()
        compose.runOnIdle {r.dispatch(RuntimeCommand.SetJointState(listOf(0.0,-160.0,-50.0,0.0,0.0,0.0)))}
        compose.waitUntil(5_000) {compose.mainClock.advanceTimeBy(100);r.state.collisionStop==null}
        compose.onNodeWithTag("joint-plus-J1").assertIsEnabled().performClick()
        compose.runOnIdle {assertEquals(.1,r.state.jointState[0],.0001);assertNull(r.state.collisionStop)}
        compose.onNodeWithText("XYZ").performClick()
        compose.mainClock.advanceTimeBy(100);compose.waitForIdle()
        compose.onNodeWithTag("xyz-plus-Z").performScrollTo().assertIsEnabled()
    }

    @Test fun tiltedXyzDoesNotAutoRotateAndCanLift() {
        val b=AppRuntimeFactory.createDefault(mountSchoolGripper=true)
        val q=JointState(listOf(1.9,-74.4,63.9,0.0,-77.7,-88.7))
        val r=SharedRuntime(b.robots,b.runtime.state.copy(jointState=q,toolState=SchoolGripper.mountedState(q.values)))
        val tcp=SimulationPoseTransforms.fromPose(SchoolGripper.config().toolTcp)
        fun pose()=C4Kinematics.forward(r.state.jointState.values).baseToTcp*tcp
        val before=pose()
        compose.activityRule.scenario.onActivity {a->a.setContent {
            var state by remember {mutableStateOf(r.state)}
            DisposableEffect(r) {val s=r.subscribe {state=it};onDispose {s.cancel()}}
            MaterialTheme {Column(Modifier.verticalScroll(rememberScrollState())) {CartesianJogPanel(r,state)}}
        }}
        compose.onNodeWithTag("xyz-plus-Z").performScrollTo().assertIsEnabled()
        assertEquals(q,r.state.jointState)
        compose.onNodeWithTag("xyz-plus-Z").performClick()
        compose.waitUntil(10_000) {pose().translation.y>before.translation.y+.08}
        assertNull(r.state.collisionStop)
        assertEquals(q[5],r.state.jointState[5],1e-8)
        for(row in 0..2) assertEquals(before[row,2],pose()[row,2],0.0001)
    }

    @Test fun overheadCameraPanMovesBothDirections() {
        com.google.android.filament.utils.Utils.init()
        val camera=PrecisionCameraManipulator(Position(0f,2f,.001f),Position(0f,0f,0f))
        camera.setViewport(1200,1000)
        val before=camera.getTransform()
        camera.grabBegin(500,500,true);camera.grabUpdate(650,600);camera.grabEnd()
        val after=camera.getTransform()
        assertEquals("Repeated frames must not accumulate pan",after.w.x,camera.getTransform().w.x,0f)
        assertTrue(kotlin.math.abs(after.w.x-before.w.x)>.05f)
        assertTrue(kotlin.math.abs(after.w.z-before.w.z)>.05f)
        assertTrue(kotlin.math.abs(after.w.y-before.w.y)<.01f)
        camera.grabBegin(650,600,true);camera.grabUpdate(500,500);camera.grabEnd()
        val returned=camera.getTransform()
        assertEquals(before.w.x,returned.w.x,.0001f)
        assertEquals(before.w.z,returned.w.z,.0001f)
    }

    @Test fun jointStickersSurviveVisibilityAndSelectionChanges() {
        compose.mainClock.autoAdvance=false
        var visible by mutableStateOf(true)
        var selected by mutableIntStateOf(-1)
        compose.activityRule.scenario.onActivity {a->a.setContent {
            C4RobotScene(jointValues=List(6){0f},showJointLabels=visible,activeJoint=selected,modifier=Modifier.fillMaxSize())
        }}
        compose.waitUntil(30_000) {compose.mainClock.advanceTimeBy(100);compose.onAllNodesWithTag("c4-scene-ready").fetchSemanticsNodes().isNotEmpty()}
        fun screenshot(): android.graphics.Bitmap {
            compose.mainClock.advanceTimeBy(250);compose.waitForIdle()
            compose.waitUntil(10_000) {compose.mainClock.advanceTimeBy(100);compose.onAllNodesWithTag("c4-scene-ready").fetchSemanticsNodes().isNotEmpty()}
            return requireNotNull(InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot())
        }
        val first=screenshot()
        compose.runOnIdle {visible=false}
        val hidden=screenshot()
        compose.runOnIdle {visible=true;selected=1}
        screenshot().recycle()
        compose.runOnIdle {selected=-1}
        val restored=screenshot()
        fun changed(a:android.graphics.Bitmap,b:android.graphics.Bitmap):Int {
            var count=0
            for(y in a.height/5 until a.height*4/5) for(x in a.width/4 until a.width*3/4) {
                val p=a.getPixel(x,y);val q=b.getPixel(x,y)
                if(kotlin.math.abs(android.graphics.Color.red(p)-android.graphics.Color.red(q))>15) count++
            }
            return count
        }
        val original=changed(first,hidden)
        val recovered=changed(restored,hidden)
        assertTrue("Visible stickers must alter rendered pixels: $original",original>40)
        assertTrue("Stickers must return after J/XYZ and selection: $recovered/$original",recovered>original*.8)
        first.recycle();hidden.recycle();restored.recycle()
    }
}
