package com.example

import android.app.Application
import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.dtc.DtcDatabase
import com.example.plugins.VehicleCompatibilityCatalog
import com.example.report.PdfReportGenerator
import com.example.ui.ArunObdApp
import com.example.ui.DiagnosticViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp")
class ExampleRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `app name matches ARUN OBD PRO`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("ARUN OBD PRO", appName)
    }

    @Test
    fun `offline DTC lookup and VIN decoder work without network`() {
        val dtc = DtcDatabase.lookup("P0300")
        assertTrue(dtc.description.contains("Misfire", ignoreCase = true))

        val (mfg, year) = VehicleCompatibilityCatalog.decodeVinInfo("MA3FL41S0N0123456")
        assertEquals("Suzuki", mfg)
        assertEquals(2022, year)
    }

    @Test
    fun `csv export and FileProvider URI generation succeed in Android context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val generator = PdfReportGenerator(context)
        val csvRes = generator.writeCsvFile("test_telemetry.csv", "Timestamp,RPM\n12:00:00,850")
        assertTrue(csvRes.isSuccess)
        val file = csvRes.getOrThrow()
        assertTrue(file.exists() && file.readText().contains("850"))

        val shareUri = generator.getShareUri(file)
        assertTrue(shareUri.toString().contains("fileprovider"))
    }

    @Test
    fun `compose CUJ dashboard search navigation and Malayalam toggle`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val viewModel = DiagnosticViewModel(app)

        composeTestRule.setContent {
            ArunObdApp(viewModel = viewModel)
        }
        composeTestRule.waitForIdle()

        // Verify Dashboard renders branding and search input
        composeTestRule.onAllNodesWithText("ARUN OBD PRO")[0].assertIsDisplayed()
        composeTestRule.onNodeWithTag("dashboard_search_input").performScrollTo().assertIsDisplayed()

        // Search filter on Dashboard for Health Scan
        composeTestRule.onNodeWithTag("dashboard_search_input").performTextInput("Health")
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("tile_health_scan").performScrollTo().assertIsDisplayed()

        // Navigate to Settings and switch language to Malayalam
        composeTestRule.onAllNodesWithText("Settings")[0].performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("lang_chip_ml").performScrollTo().performClick()
        composeTestRule.waitUntil(timeoutMillis = 3000L) {
            composeTestRule.onAllNodesWithText("ക്രമീകരണങ്ങൾ").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onAllNodesWithText("ക്രമീകരണങ്ങൾ")[0].assertIsDisplayed()
    }

    @Test
    fun `MainActivity launches and resumes cleanly`() {
        val controller = org.robolectric.Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        assertTrue(!activity.isFinishing)
        controller.pause().stop().destroy()
    }
}
