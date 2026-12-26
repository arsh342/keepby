package com.arsh.keepby.ui

import androidx.compose.ui.test.*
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
                androidx.compose.foundation.layout.Box {
                    VaultScreen(VaultUiState(loading = false), searchRequested = false, sideTabs = false,
                        onSearchFocused = {}, searchFocused = false, onFocusChange = {}, selectedCaptureId = null,
                        onQueryChanged = {}, onSelectCategory = {}, onCaptureClick = {},
                        adBanner = { androidx.compose.material3.Text("Banner placeholder") })
                    com.arsh.keepby.ui.navigation.AddButton(androidx.compose.ui.Modifier.align(androidx.compose.ui.Alignment.BottomEnd)) { opened = true }
                }
            }
        }
        compose.onNodeWithText("Nothing saved yet").assertIsDisplayed()
        compose.onNodeWithText("Warranty").assertDoesNotExist()
        compose.onNodeWithText("Banner placeholder").assertDoesNotExist()
        compose.onNodeWithText("Add to KeepBy").assertDoesNotExist()
        compose.onNodeWithContentDescription("Add to KeepBy").assertIsDisplayed().performClick()
        compose.runOnIdle { assertTrue(opened) }
    }

    @Test fun vaultBannerIsAbsentDuringSearchAndSplitDetail() {
        val items = List(6) {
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
        compose.runOnIdle { state.value = VaultUiState(records = items.take(5), loading = false) }
        compose.onNodeWithText("Banner placeholder").assertDoesNotExist()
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
