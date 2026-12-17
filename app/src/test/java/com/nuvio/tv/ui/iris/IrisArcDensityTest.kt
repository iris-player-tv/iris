package com.nuvio.tv.ui.iris

import com.nuvio.tv.domain.model.DeviceUiPreferences
import com.nuvio.tv.domain.model.UiScaleMode
import com.nuvio.tv.ui.v2.diagnostics.UiCanvasSnapshot
import com.nuvio.tv.ui.v2.scale.UiScaleResolver
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class IrisArcDensityTest {
    // Box 1080p en densite 320 : l'automatique cale a 75 %.
    private val canvas = UiCanvasSnapshot(1920, 1080, 2f, 320, 960, 540, 1, 3840, 2160, 60f)
    private fun density(device: DeviceUiPreferences, iris: Int = 100) =
        irisArcDensityPercent(canvas, device, UiScaleResolver().resolve(canvas, device), iris)

    @Test
    fun automatic_followsTheCalibratedSizeAndTheFineTuneWithoutTheArcFloor() {
        assertEquals(75, density(DeviceUiPreferences()))
        assertEquals(68, density(DeviceUiPreferences(autoScaleFineTunePercent = -10)))
    }

    @Test
    fun manual_belowOneHundred_shrinks_neverGrows() {
        val auto = density(DeviceUiPreferences())
        val manual90 = density(DeviceUiPreferences(uiScaleMode = UiScaleMode.MANUAL, manualUiScalePercent = 90))
        assertTrue(manual90 < auto)
        assertEquals(75, density(DeviceUiPreferences(uiScaleMode = UiScaleMode.MANUAL, manualUiScalePercent = 100)))
    }

    @Test
    fun irisSize_alsoAppliesToArcScreens() {
        assertEquals(60, density(DeviceUiPreferences(), iris = 80))
    }
}
