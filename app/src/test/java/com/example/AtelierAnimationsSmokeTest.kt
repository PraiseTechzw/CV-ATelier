package com.example

import androidx.compose.foundation.layout.Column
import androidx.compose.ui.test.junit4.createComposeRule
import com.example.ui.theme.AtelierKineticDots
import com.example.ui.theme.AtelierPdfExportBanner
import com.example.ui.theme.AtelierShimmerProgressBar
import com.example.ui.theme.AtelierSuccessBanner
import com.example.ui.theme.AtelierTailorForgeStage
import com.example.ui.theme.AtelierUploadScannerStage
import com.example.ui.theme.CVAtelierTheme
import com.example.ui.theme.NeumorphicButton
import com.example.ui.theme.NeumorphicLoadingSkeleton
import com.example.ui.theme.NeumorphicTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AtelierAnimationsSmokeTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun renderAllAnimationsLightAndDarkWithoutCrashing() {
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            CVAtelierTheme(darkTheme = false) {
                Column {
                    AtelierKineticDots(color = NeumorphicTheme.palette.primary)
                    AtelierShimmerProgressBar(progress = 0.0f)
                    AtelierShimmerProgressBar(progress = 1.0f)
                    AtelierUploadScannerStage(isParsing = false, fileName = "resume.pdf")
                    AtelierUploadScannerStage(isParsing = true, fileName = "senior_dev_cv.pdf")
                    AtelierTailorForgeStage(jobTitle = "Staff Android Engineer", charsReceived = 120)
                    AtelierTailorForgeStage(jobTitle = "Staff Android Engineer", charsReceived = 1800)
                    AtelierSuccessBanner(visible = true, title = "Saved \"Master CV\"")
                    AtelierPdfExportBanner(visible = true)
                    NeumorphicLoadingSkeleton()
                    NeumorphicButton(text = "Loading…", loading = true, onClick = {})
                }
            }
        }
        // Advance frames to exercise spring overshoot, shimmer, laser scan, and Bezier flow
        repeat(10) {
            composeRule.mainClock.advanceTimeBy(250L)
            composeRule.waitForIdle()
        }
    }

    @Test
    fun renderAnimationsDarkTheme() {
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            CVAtelierTheme(darkTheme = true) {
                Column {
                    AtelierUploadScannerStage(isParsing = true, fileName = "dark_cv.pdf")
                    AtelierTailorForgeStage(jobTitle = "Product Designer", charsReceived = 3200)
                    AtelierPdfExportBanner(visible = true)
                    NeumorphicLoadingSkeleton()
                }
            }
        }
        repeat(6) {
            composeRule.mainClock.advanceTimeBy(300L)
            composeRule.waitForIdle()
        }
    }
}
