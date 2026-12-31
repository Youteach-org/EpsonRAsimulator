package mx.youteachtk.epsonrasimulator.ui

import mx.youteachtk.epsonrasimulator.AppExperience
import org.junit.Assert.*
import org.junit.Test

class ScreenAwakePolicyTest {
    @Test fun visualLabStaysAwakeBeforeConnectionAndAcrossServerStartStop() {
        val serverStates = listOf(false, true, false, true, false)
        assertEquals(List(serverStates.size) { true }, serverStates.map {
            shouldKeepScreenOn(AppExperience.VISUAL_LAB, it)
        })
    }

    @Test fun leavingVisualLabReleasesTheRequestWhenThereIsNoServer() {
        val experiences = listOf(null, AppExperience.VISUAL_LAB, null, AppExperience.VISUAL_LAB, null)
        assertEquals(listOf(false, true, false, true, false), experiences.map { shouldKeepScreenOn(it, false) })
    }

    @Test fun serverStillKeepsTheChooserAndTrainerAwake() {
        for (experience in listOf(null, AppExperience.RCPLUS_TRAINER)) {
            assertFalse(shouldKeepScreenOn(experience, false))
            assertTrue(shouldKeepScreenOn(experience, true))
            assertFalse(shouldKeepScreenOn(experience, false))
        }
    }
}
