package com.tovel.ahorro.baselineprofile

import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Until
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Genera el Baseline Profile recorriendo el arranque, la bienvenida y el Inicio.
 * Se ejecuta en la Mac con: ./gradlew :app:generateReleaseBaselineProfile
 */
@RunWith(AndroidJUnit4::class)
class BaselineProfileGenerator {
    @get:Rule
    val rule = BaselineProfileRule()

    @Test
    fun generate() = rule.collect(packageName = "com.tovel.ahorro", includeInStartupProfile = true) {
        pressHome()
        startActivityAndWait()
        device.wait(Until.hasObject(By.res("onboarding_next")), 3_000)
        repeat(3) {
            device.findObject(By.res("onboarding_next"))?.click()
            device.waitForIdle()
        }
        device.findObject(By.res("onboarding_skip"))?.click()
        device.wait(Until.hasObject(By.res("home_list")), 3_000)
        device.findObject(By.res("home_list"))?.fling(androidx.test.uiautomator.Direction.DOWN)
        device.waitForIdle()
    }
}
