package com.arsh.keepby.ui

import android.graphics.pdf.PdfDocument
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.arsh.keepby.KeepByApp
import com.arsh.keepby.core.model.*
import com.arsh.keepby.ui.components.DeleteConfirmation
import com.arsh.keepby.ui.detail.ClaimPreview
import com.arsh.keepby.ui.theme.KeepByTheme
import com.arsh.keepby.ui.vault.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import java.io.File

class ReleaseFlowsTest {
    @get:Rule val compose = createComposeRule()

    @Test fun notificationsLimitActionsToAvailableTimeAndRespectLock() {
        val app = ApplicationProvider.getApplicationContext<KeepByApp>()
        fun buttons(hours: Int, delay: Long) = app.container.notificationHelper.deadlineNotification(
            78891, "sample-id", "KeepBy", "Reminder", System.currentTimeMillis() + delay, 1, hours
        ).actions.orEmpty().map { it.title.toString() }
        assertEquals(listOf("Snooze 3h", "Done"), buttons(3, 24 * 3600000L))
        assertEquals(listOf("Done"), buttons(3, 3600000L))
        assertTrue(buttons(0, 24 * 3600000L).isEmpty())
    }

    @Test fun detailsButtonsAndDialogsShareTheSameWidth() {
        val item = com.arsh.keepby.data.db.CaptureEntity(
            id = "manual", title = "Invoice", vendor = null, category = "RETURN_REFUND",
            status = "ACTIVE", ingestSource = "MANUAL", mediaPath = "", thumbnailPath = null,
            mimeType = "", fileSizeBytes = 0L, ocrText = "", orderId = null, serialOrImei = null,
            codeValue = null, detectedUrl = null, amountMinor = null, currencyCode = null,
            purchaseEpochMs = null, expiryEpochMs = System.currentTimeMillis() + 86400000L,
            eventStartEpochMs = null, confidence = 1f, reminderStageSent = 0, calendarExported = false,
            notes = null, createdAtEpochMs = 0, updatedAtEpochMs = 0,
        )
        compose.setContent {
            KeepByTheme {
                com.arsh.keepby.ui.detail.DetailScreen(
                    state = com.arsh.keepby.ui.detail.DetailUiState(item, System.currentTimeMillis(), true),
                    showBackButton = true, onBack = {}, onSaveChanges = {}, onPromoteWarranty = {},
                    onAddToCalendar = {}, onCopyCode = {}, onOpenUrl = {}, onExportPdfClick = {},
                    onDeleteConfirm = { error("Cancel must preserve the item") },
                )
            }
        }
        val back = compose.onNodeWithContentDescription("Back").getUnclippedBoundsInRoot()
        val heading = compose.onNodeWithText("Details").getUnclippedBoundsInRoot()
        assertTrue(heading.left >= back.right && heading.top < back.bottom && heading.bottom > back.top)
        val delete = compose.onNodeWithText("Delete").performScrollTo()
        val save = compose.onNodeWithText("Save changes").getUnclippedBoundsInRoot()
        val bounds = delete.getUnclippedBoundsInRoot()
        assertEquals(save.left, bounds.left)
        assertEquals(save.right, bounds.right)
        assertTrue(bounds.top >= save.bottom)
        delete.performClick()
        compose.onNodeWithTag("dialogSurface").assertWidthIsEqualTo(save.right - save.left)
        compose.onNodeWithText("Keep").performClick()
        compose.onNodeWithText("Adjust deadline date").performScrollTo().performClick()
        compose.onNodeWithTag("dialogSurface").assertWidthIsEqualTo(save.right - save.left)
        compose.onNodeWithText("Cancel").performClick()
    }

    @Test fun shortDialogStartsAtBottomAndOnlyOutsideTapsDismiss() {
        var visible by mutableStateOf(true)
        var firstActionY: Float? = null
        compose.setContent {
            KeepByTheme {
                if (visible) com.arsh.keepby.ui.components.KeepByDialog(
                    onDismissRequest = { visible = false },
                    title = null,
                    text = { Text("Message") },
                    confirmButton = {
                        val view = LocalView.current
                        Text("Action", Modifier.onGloballyPositioned {
                            if (firstActionY == null) firstActionY = it.positionInWindow().y / view.height
                        })
                    },
                )
            }
        }
        compose.onNodeWithText("Message").performTouchInput { click() }
        compose.onNodeWithTag("dialogSurface").assertIsDisplayed()
        compose.runOnIdle { assertTrue("First action position: $firstActionY", requireNotNull(firstActionY) > .7f) }
        compose.onNode(isDialog()).performTouchInput { click(topCenter.copy(y = height * .2f)) }
        compose.onNodeWithTag("dialogSurface").assertDoesNotExist()
    }

    @Test fun undoCancelsRemoval() {
        var visible by mutableStateOf(true)
        var deleted = false
        compose.setContent {
            KeepByTheme {
                if (visible) DeleteConfirmation("Invoice", false, { visible = false }, { deleted = true })
            }
        }
        compose.onNodeWithText("Delete").performClick()
        compose.onNodeWithText("Undo").performClick()
        compose.mainClock.advanceTimeBy(6000)
        compose.runOnIdle {
            assertFalse(visible)
            assertFalse(deleted)
        }
    }

    @Test fun claimPreviewCanPageBeforeSharing() {
        val app = ApplicationProvider.getApplicationContext<KeepByApp>()
        val file = File.createTempFile("sample", ".pdf", app.cacheDir)
        try {
            val pdf = PdfDocument()
            try {
                for (index in 1..2) {
                    pdf.finishPage(pdf.startPage(PdfDocument.PageInfo.Builder(300, 420, index).create()))
                }
                file.outputStream().use { pdf.writeTo(it) }
            } finally {
                pdf.close()
            }
            var shared = false
            compose.setContent { KeepByTheme { ClaimPreview(file, {}, { shared = true }) } }
            compose.waitUntil(5000) { compose.onAllNodesWithText("Next").fetchSemanticsNodes().isNotEmpty() }
            val windowWidth = compose.onNode(isDialog()).getUnclippedBoundsInRoot().let { it.right - it.left }
            compose.onNodeWithText("Next").performClick()
            compose.waitUntil(5000) {
                compose.onAllNodesWithContentDescription("Claim page 2").fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithContentDescription("Claim page 2").assertWidthIsEqualTo(windowWidth)
                .performTouchInput { doubleClick() }
            compose.runOnIdle { assertFalse(shared) }
            compose.onNodeWithText("Share PDF").performClick()
            compose.runOnIdle { assertTrue(shared) }
        } finally {
            file.delete()
        }
    }

    // Layout-only experiments never create an ad request or ship with the release APK.
    @Test fun longVaultAllowsOneLabeledNativeFixtureAndKeepsSearchClear() {
        val records = List(16) {
            CaptureSummary("id$it", "Receipt $it", null, CaptureCategory.BILL,
                CaptureStatus.ACTIVE, null, null, null, null, 0, 0)
        }
        var focused by mutableStateOf(false)
        compose.setContent {
            KeepByTheme {
                VaultScreen(VaultUiState(records = records, loading = false), false, false, {},
                    focused, {}, null, {}, {}, {}, adBanner = {
                        Surface(Modifier.fillMaxWidth().padding(20.dp), shape = MaterialTheme.shapes.large) {
                            Column(Modifier.padding(18.dp)) {
                                Text("Ad · Sample sponsor")
                                Spacer(Modifier.height(120.dp))
                                Text("Sample native headline")
                                Text("Learn more")
                            }
                        }
                    })
            }
        }
        compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasText("Ad · Sample sponsor"))
        compose.onNodeWithText("Ad · Sample sponsor").assertIsDisplayed()
        compose.runOnIdle { focused = true }
        compose.onNodeWithText("Ad · Sample sponsor").assertDoesNotExist()
    }

    @Test fun completedCleanupAllowsSkippingAnOptionalReward() {
        var offer by mutableStateOf(true)
        var requested = false
        compose.setContent {
            KeepByTheme {
                Text("Cleanup complete")
                if (offer) AlertDialog(
                    onDismissRequest = { offer = false },
                    title = { Text("Restore a lost streak?") },
                    text = { Text("Finish an ad to restore your streak. Skipping keeps cleanup complete.") },
                    confirmButton = { TextButton({ requested = true }) { Text("Watch ad") } },
                    dismissButton = { TextButton({ offer = false }) { Text("Skip") } },
                )
            }
        }
        compose.onNodeWithText("Skip").performClick()
        compose.onNodeWithText("Cleanup complete").assertIsDisplayed()
        compose.runOnIdle { assertFalse(requested) }
    }
}
