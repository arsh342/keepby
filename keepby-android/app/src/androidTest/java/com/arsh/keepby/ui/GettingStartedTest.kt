package com.arsh.keepby.ui

import androidx.compose.ui.test.*
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.junit4.v2.createComposeRule
import com.arsh.keepby.core.model.*
import com.arsh.keepby.ui.home.StarterCard
import com.arsh.keepby.ui.navigation.ReminderOffer
import com.arsh.keepby.ui.theme.KeepByTheme
import com.arsh.keepby.ui.vault.VaultScreen
import com.arsh.keepby.ui.vault.VaultUiState
import androidx.compose.runtime.mutableStateOf
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class GettingStartedTest {
    @get:Rule val compose = createComposeRule()

    @Test fun backupRequiresMatchingPasswordsBeforeOpeningThePicker() {
        val app = androidx.test.core.app.ApplicationProvider.getApplicationContext<com.arsh.keepby.KeepByApp>()
        val vm = com.arsh.keepby.ui.settings.BackupViewModel(app.container.vaultBackup, app.contentResolver) {}
        vm.dialog = com.arsh.keepby.ui.settings.Transfer.EXPORT
        compose.setContent { KeepByTheme { com.arsh.keepby.ui.settings.BackupDialog(vm) } }
        val choose = compose.onNodeWithText("Choose location")
        choose.assertIsNotEnabled()
        val fields = compose.onAllNodes(hasSetTextAction())
        fields[0].performTextInput("example test only")
        choose.assertIsNotEnabled()
        fields[1].performTextInput("example test only")
        choose.assertIsEnabled()
        compose.onNodeWithText("Cancel").performClick()
        compose.runOnIdle { assertFalse(vm.busy) }
    }

    @Test fun shortcutsChooseTheMatchingCategory() {
        val choices = mutableListOf<CaptureCategory>()
        compose.setContent { KeepByTheme { StarterCard { choices.add(it) } } }
        compose.onNodeWithText("Return a purchase").performClick()
        compose.onNodeWithText("Track a bill").performClick()
        compose.onNodeWithText("Remember a renewal").performClick()
        compose.runOnIdle {
            assertEquals(listOf(CaptureCategory.RETURN_REFUND, CaptureCategory.BILL, CaptureCategory.SUBSCRIPTION), choices)
        }
    }

    @Test fun emptyVaultShowsTextAndAnAddActionWithoutCategoryTiles() {
        var opened = false
        compose.setContent {
            KeepByTheme {
                androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.width(360.dp)) {
                    VaultScreen(VaultUiState(loading = false), searchRequested = false, sideTabs = false,
                        onSearchFocused = {}, searchFocused = false, onFocusChange = {}, selectedCaptureId = null,
                        onQueryChanged = {}, onSelectCategory = {}, onCaptureClick = {},
                        adBanner = { androidx.compose.material3.Text("Banner placeholder") })
                    com.arsh.keepby.ui.navigation.AddButton(androidx.compose.ui.Modifier.align(androidx.compose.ui.Alignment.BottomEnd)) { opened = true }
                }
            }
        }
        val layouts = mutableListOf<androidx.compose.ui.text.TextLayoutResult>()
        compose.onNodeWithText("Search receipts, codes and more", useUnmergedTree = true)
            .performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult) { it(layouts) }
        assertEquals(1, layouts.single().lineCount)
        assertFalse(layouts.single().isLineEllipsized(0))
        compose.onNodeWithText("Nothing saved yet").assertIsDisplayed()
        compose.onNodeWithText("Warranty").assertDoesNotExist()
        compose.onNodeWithText("Banner placeholder").assertDoesNotExist()
        compose.onNodeWithText("Add to KeepBy").assertDoesNotExist()
        compose.onNodeWithContentDescription("Add to KeepBy").assertIsDisplayed().performClick()
        compose.runOnIdle { assertTrue(opened) }
    }

    @Test fun vaultHintFitsAcrossDensitiesAndFontScales() {
        data class Profile(val width: Int, val density: Float, val scale: Float)
        val profiles = listOf(
            Profile(320, 2f, 1f), Profile(360, 1.5f, 1f), Profile(360, 3f, 1f),
            Profile(412, 2f, 1.3f), Profile(320, 2.5f, 2f), Profile(600, 1f, 1.5f),
        )
        val profile = mutableStateOf(profiles.first())
        compose.setContent {
            val current = profile.value
            CompositionLocalProvider(LocalDensity provides Density(current.density, current.scale)) {
                KeepByTheme {
                    VaultScreen(VaultUiState(loading = false), searchRequested = false, sideTabs = false,
                        onSearchFocused = {}, searchFocused = false, onFocusChange = {}, selectedCaptureId = null,
                        onQueryChanged = {}, onSelectCategory = {}, onCaptureClick = {},
                        modifier = Modifier.width(current.width.dp), adBanner = null)
                }
            }
        }
        profiles.forEach { current ->
            compose.runOnIdle { profile.value = current }
            val layouts = mutableListOf<androidx.compose.ui.text.TextLayoutResult>()
            compose.onNode(hasText("Search ", substring = true), useUnmergedTree = true)
                .performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult) { it(layouts) }
            assertEquals(current.toString(), 1, layouts.single().lineCount)
            assertFalse(current.toString(), layouts.single().isLineEllipsized(0))
        }
    }

    @Test fun vaultBannerIsAbsentDuringSearchAndSplitDetail() {
        val items = List(4) {
            CaptureSummary("id$it", "Bill $it", null, CaptureCategory.BILL, CaptureStatus.ACTIVE,
                null, null, null, null, 0, 0)
        }
        val state = mutableStateOf(VaultUiState(records = items, loading = false))
        val focus = mutableStateOf(false)
        val detail = mutableStateOf<String?>(null)
        compose.setContent {
            KeepByTheme {
                VaultScreen(state.value, searchRequested = false, sideTabs = false, onSearchFocused = {},
                    searchFocused = focus.value, onFocusChange = {}, selectedCaptureId = detail.value,
                    onQueryChanged = {}, onSelectCategory = {}, onCaptureClick = {},
                    adBanner = { androidx.compose.material3.Text("Banner placeholder") })
            }
        }
        val list = compose.onNode(hasScrollToIndexAction())
        fun showBanner() {
            list.performScrollToNode(hasText("Banner placeholder"))
            compose.onNodeWithText("Banner placeholder").assertIsDisplayed()
        }
        showBanner()
        list.performScrollToIndex(1)
        val slot = compose.onNodeWithText("Banner placeholder").getUnclippedBoundsInRoot()
        val heading = compose.onNodeWithText("4 saved").getUnclippedBoundsInRoot()
        val first = compose.onNodeWithText("Bill 0").getUnclippedBoundsInRoot()
        assertTrue(slot.bottom < heading.top && heading.bottom < first.top)
        compose.runOnIdle { focus.value = true }
        compose.onNodeWithText("Banner placeholder").assertDoesNotExist()
        compose.runOnIdle { focus.value = false }
        showBanner()
        compose.runOnIdle { detail.value = "id1" }
        compose.onNodeWithText("Banner placeholder").assertDoesNotExist()
        compose.runOnIdle {
            detail.value = null
            state.value = state.value.copy(category = CaptureCategory.BILL)
        }
        compose.onNodeWithText("Banner placeholder").assertDoesNotExist()
        compose.runOnIdle { state.value = VaultUiState(records = items.take(1), loading = false) }
        showBanner()
        compose.runOnIdle { state.value = VaultUiState(loading = false) }
        compose.onNodeWithText("Banner placeholder").assertDoesNotExist()
    }

    @Test fun cleanupBannerRequiresResultsAndNoOtherAdOffer() {
        val state = mutableStateOf(com.arsh.keepby.ui.triage.TriageUiState())
        val skipped = mutableStateOf(false)
        compose.setContent {
            KeepByTheme {
                com.arsh.keepby.ui.triage.TriageScreen(
                    state.value, { _, _ -> }, {},
                    resultsBanner = if (skipped.value) ({ androidx.compose.material3.Text("Results banner") }) else null,
                )
            }
        }
        val banner = compose.onNodeWithText("Results banner")
        compose.runOnIdle { skipped.value = true }
        banner.assertDoesNotExist()
        compose.runOnIdle {
            skipped.value = false
            state.value = state.value.copy(reviewedCount = 3, deletedCount = 1, completedSession = true)
        }
        compose.onNodeWithText("3 reviewed · 1 deleted").assertIsDisplayed()
        banner.assertDoesNotExist()
        compose.runOnIdle { skipped.value = true }
        banner.assertIsDisplayed()
        compose.runOnIdle { state.value = state.value.copy(streakLapsed = true) }
        banner.assertDoesNotExist()
    }

    @Test fun dismissingDoesNotLaunchThePermissionRequest() {
        var enabled = false
        var dismissed = false
        compose.setContent { KeepByTheme { ReminderOffer({ enabled = true }, { dismissed = true }) } }
        compose.onNodeWithText("Not now").performClick()
        compose.runOnIdle {
            assertTrue(dismissed)
            assertFalse(enabled)
        }
    }
}
