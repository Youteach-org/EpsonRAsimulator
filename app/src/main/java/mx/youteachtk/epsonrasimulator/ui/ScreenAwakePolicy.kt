package mx.youteachtk.epsonrasimulator.ui

import mx.youteachtk.epsonrasimulator.AppExperience

/** The visible lab needs to stay awake while teaching or waiting for a PC connection. */
internal fun shouldKeepScreenOn(activeExperience: AppExperience?, serverRunning: Boolean): Boolean =
    activeExperience == AppExperience.VISUAL_LAB || serverRunning
