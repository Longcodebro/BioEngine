package com.bioengine.app.ui

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import com.bioengine.app.BioEngineRootApp
import com.bioengine.app.Routes
import com.bioengine.app.db.AndroidSqlDatabase
import com.bioengine.app.di.AppContainer
import com.bioengine.app.ui.theme.BioEngineTheme
import com.bioengine.core.db.SchemaV1
import com.bioengine.core.model.SleepCheckInInput
import com.bioengine.core.ports.FixedClock
import com.bioengine.core.ports.NoOpAmbientLightProvider
import com.bioengine.core.ports.NoOpNotificationScheduler
import com.bioengine.core.ports.NoOpScreenUsageProvider
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class BioEngineUiStateTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val openedDbs = mutableListOf<AndroidSqlDatabase>()

    @After
    fun tearDown() {
        openedDbs.forEach { runCatching { it.close() } }
        openedDbs.clear()
    }

    private fun createTestViewModel(dateIso: String = "2026-12-11"): Pair<BioEngineViewModel, AppContainer> {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val db = AndroidSqlDatabase(ctx, databaseName = null)
        openedDbs.add(db)
        SchemaV1.initialize(db)
        val clock = FixedClock(0L).apply { setDateTime(dateIso, 7, 30) }
        val container = AppContainer(
            sqlDatabase = db,
            clock = clock,
            screenUsageProvider = NoOpScreenUsageProvider,
            ambientLightProvider = NoOpAmbientLightProvider,
            notificationScheduler = NoOpNotificationScheduler
        )
        return BioEngineViewModel(container.coordinator) to container
    }

    @Test
    fun tcUi01_morningCheckInQuickFormCalculatesTstAndUpdatesDashboard() {
        val (vm, _) = createTestViewModel("2026-12-11")
        composeRule.setContent {
            BioEngineTheme {
                BioEngineRootApp(viewModel = vm)
            }
        }

        composeRule.onNodeWithTag("chip_learning_circadian").assertIsDisplayed()
        composeRule.onNodeWithTag("btn_start_checkin").performClick()

        // Default prefill 23:30 / 07:30 -> adjust to UT-01: 23:45 (+5p x3) and 07:10 (-5p x4)
        repeat(3) { composeRule.onNodeWithTag("btn_bed_plus5").performClick() }
        repeat(4) { composeRule.onNodeWithTag("btn_wake_minus5").performClick() }

        composeRule.onNodeWithTag("chip_sol_25").performScrollTo().performClick()
        composeRule.onNodeWithTag("chip_kss_3").performScrollTo().performClick()
        composeRule.onNodeWithTag("btn_save_checkin").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("dashboard_sleep_summary")
            .assertIsDisplayed()
            .assertTextContains("7.00h", substring = true)
        composeRule.onNodeWithTag("drs_score_value").assertIsDisplayed()
        assertEquals(96, vm.uiState.value.todayOutput?.alertnessCurve?.size)
    }

    @Test
    fun tcUi02_exerciseAndCaffeineQuickLogsUpdateStateCleanly() {
        val (vm, _) = createTestViewModel("2026-12-11")
        composeRule.setContent {
            BioEngineTheme {
                BioEngineRootApp(viewModel = vm)
            }
        }

        composeRule.onNodeWithTag("nav_${Routes.LOGGING}").performClick()
        composeRule.onNodeWithTag("tab_activity_log").performClick()

        composeRule.onNodeWithTag("chip_rpe_9").performScrollTo().performClick()
        composeRule.onNodeWithTag("btn_save_exercise").performScrollTo().performClick()
        composeRule.waitForIdle()

        // Scroll past caffeine card so btn_save_caffeine is cleanly centered above any snackbar
        composeRule.onNodeWithTag("btn_save_evening_hygiene").performScrollTo()
        composeRule.onNodeWithTag("chip_caf_100").performScrollTo().performClick()
        composeRule.onNodeWithTag("btn_save_caffeine").performScrollTo().performClick()
        composeRule.waitForIdle()

        assertEquals(1, vm.uiState.value.todayExercises.size)
        assertEquals(9, vm.uiState.value.todayExercises.first().rpe)
        assertEquals(1, vm.uiState.value.todayCaffeine.size)
        assertEquals(100.0, vm.uiState.value.todayCaffeine.first().amountMg, 1e-6)
    }

    @Test
    fun tcUi03_deepWorkTimerRecordsDistractionsAndComputesAfi() {
        val (vm, _) = createTestViewModel("2026-12-11")
        composeRule.setContent {
            BioEngineTheme {
                BioEngineRootApp(viewModel = vm)
            }
        }

        composeRule.onNodeWithTag("nav_${Routes.DEEP_WORK}").performClick()
        composeRule.onNodeWithTag("chip_dw_analytical").performClick()
        composeRule.onNodeWithTag("btn_dw_start").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("btn_dw_add_unlock").performScrollTo().performClick()
        composeRule.onNodeWithTag("btn_dw_finish").performScrollTo().performClick()
        composeRule.waitForIdle()

        assertEquals(1, vm.uiState.value.todayDeepWorkSessions.size)
        val saved = vm.uiState.value.todayDeepWorkSessions.first()
        assertEquals(1, saved.unlockCnt)
        assertTrue(saved.afiScore > 0.0)
        composeRule.onNodeWithTag("dw_session_item").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun tcUi04_dataDetoxHidesNumericDrsAndClinicalHintOpensNonDiagnosticScreening() {
        val today = LocalDate.parse("2026-12-21")
        val (vm, container) = createTestViewModel(today.toString())

        for (offset in 20 downTo 0) {
            val d = today.minusDays(offset.toLong()).toString()
            container.coordinator.submitSleepCheckIn(
                SleepCheckInInput(d, 23 * 60, 7 * 60, solMin = 45, kssMorning = 5, isFreeDay = false)
            )
        }
        repeat(6) { container.coordinator.recordScoreScreenView(today.toString()) }
        vm.refreshAll()

        composeRule.setContent {
            BioEngineTheme {
                BioEngineRootApp(viewModel = vm)
            }
        }

        composeRule.onNodeWithTag("banner_data_detox").assertIsDisplayed()
        composeRule.onNodeWithTag("dashboard_screen")
            .performScrollToNode(hasTestTag("drs_hidden_detox"))
        composeRule.onNodeWithTag("drs_hidden_detox").assertIsDisplayed()
        composeRule.onNodeWithTag("drs_score_value").assertDoesNotExist()

        composeRule.onNodeWithTag("dashboard_screen")
            .performScrollToNode(hasTestTag("btn_open_screening_banner"))
        composeRule.onNodeWithTag("btn_open_screening_banner").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("screening_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("screening_disclaimer").assertIsDisplayed()
        composeRule.onNodeWithTag("isi_q0_opt3").performScrollTo().performClick()
        composeRule.onNodeWithTag("screening_score_text")
            .performScrollTo()
            .assertTextContains("3 / 28", substring = true)
    }

    @Test
    fun tcUi05_settingsDisplaysFallbackWithoutPermissionsAndRoundTripsJsonBackup() {
        val (vm, container) = createTestViewModel("2026-12-11")
        container.coordinator.submitSleepCheckIn(
            SleepCheckInInput("2026-12-11", 23 * 60 + 30, 7 * 60 + 30, solMin = 15, kssMorning = 3, isFreeDay = false)
        )
        vm.refreshAll()

        composeRule.setContent {
            BioEngineTheme {
                BioEngineRootApp(viewModel = vm)
            }
        }

        composeRule.onNodeWithTag("nav_${Routes.SETTINGS}").performClick()
        composeRule.onNodeWithTag("status_usage_stats")
            .assertIsDisplayed()
            .assertTextContains("nhập tay dự phòng", substring = true)

        composeRule.onNodeWithTag("btn_export_json").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertTrue(!vm.uiState.value.exportedBackupJson.isNullOrBlank())

        composeRule.onNodeWithTag("btn_import_json").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(1, container.repository.countLoggedDays())
    }
}
