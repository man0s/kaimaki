package io.github.man0s.kaimaki.baselineprofile

import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Until
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Opens the app and walks through the screens that everyone uses. */
@RunWith(AndroidJUnit4::class)
class ProfileGenerator {
    @get:Rule val rule = BaselineProfileRule()

    @Test fun generate() = rule.collect(packageName = "io.github.man0s.kaimaki", includeInStartupProfile = true) {
        pressHome()
        startActivityAndWait()
        device.wait(Until.hasObject(By.text("Setup")), 8_000)
        for (tab in listOf("Beans", "Guide", "Setup", "Brew")) {
            device.wait(Until.findObject(By.text(tab)), 5_000)?.click()
            device.waitForIdle()
        }
    }
}
