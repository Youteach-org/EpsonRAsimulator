package mx.youteachtk.epsonrasimulator

import android.view.View
import android.os.SystemClock
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import mx.youteachtk.epsonrasimulator.ui.AppExperienceRoot
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.atomic.AtomicReference

@RunWith(AndroidJUnit4::class)
class VisualLabScreenAwakeUiTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test fun visibleVisualLabStaysAwakeWithoutServerAndAfterServerStops() {
        lateinit var session: AppSessionViewModel
        val contentView = AtomicReference<View>()
        var originalOrientation = 0
        fun waitForScreenFlag(expected: Boolean) {
            compose.waitUntil(5000) {
                var actual: Boolean? = null
                compose.activityRule.scenario.onActivity { actual = contentView.get()?.keepScreenOn }
                actual == expected
            }
        }
        fun awaitStatusObservation() {
            val started = SystemClock.uptimeMillis()
            compose.waitUntil(5000) { SystemClock.uptimeMillis() - started >= 750 }
        }
        compose.activityRule.scenario.onActivity { activity ->
            originalOrientation = activity.requestedOrientation
            session = AppSessionViewModel()
            session.setForeground(true)
            activity.setContent {
                contentView.set(androidx.compose.ui.platform.LocalView.current)
                MaterialTheme { AppExperienceRoot(session) }
            }
        }
        try {
            waitForScreenFlag(false)
            compose.activityRule.scenario.onActivity {
                assertFalse(session.epsonServer.status().running)
                assertFalse(contentView.get().keepScreenOn)
                session.selectExperience(AppExperience.VISUAL_LAB)
            }
            waitForScreenFlag(true)
            compose.activityRule.scenario.onActivity { session.epsonServer.start(0) }
            awaitStatusObservation() // Allow the root's 500ms server-status observation.
            compose.activityRule.scenario.onActivity { session.epsonServer.close() }
            awaitStatusObservation()
            compose.activityRule.scenario.onActivity { activity ->
                assertFalse(session.epsonServer.status().running)
                assertTrue("Stopping the server must not let visible Visual Lab sleep", contentView.get().keepScreenOn)
                assertEquals(originalOrientation, activity.requestedOrientation)
                session.clearExperience()
            }
            waitForScreenFlag(false)
            compose.activityRule.scenario.onActivity { session.selectExperience(AppExperience.VISUAL_LAB) }
            waitForScreenFlag(true)
            compose.activityRule.scenario.onActivity { it.setContent { MaterialTheme {} } }
            waitForScreenFlag(false)
            compose.activityRule.scenario.onActivity { assertFalse(contentView.get().keepScreenOn) }
        } finally {
            compose.activityRule.scenario.onActivity { session.setForeground(false) }
        }
    }
}
