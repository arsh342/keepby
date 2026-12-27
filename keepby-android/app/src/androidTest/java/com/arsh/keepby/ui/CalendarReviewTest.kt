package com.arsh.keepby.ui

import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.material3.Surface
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import com.arsh.keepby.core.model.*
import com.arsh.keepby.domain.parser.CaptureParser
import com.arsh.keepby.domain.parser.DateExtractor
import com.arsh.keepby.domain.parser.MoneyExtractor
import com.arsh.keepby.domain.reminder.DeadlinePolicy
import com.arsh.keepby.domain.reminder.RepeatSchedule
import com.arsh.keepby.domain.reminder.RepeatUnit
import com.arsh.keepby.ui.capture.*
import com.arsh.keepby.ui.home.CalendarScreen
import com.arsh.keepby.domain.reminder.agendaFor
import com.arsh.keepby.ui.theme.KeepByTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import java.time.*
import java.util.Locale

class CalendarReviewTest {
    @get:Rule val compose = createComposeRule()

    @Test fun compactWeekStaysOnOneLineAcrossNewYear() {
        val agenda = agendaFor(emptyList(), LocalDate.of(2026, 12, 27).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli())
        compose.setContent {
            KeepByTheme {
                androidx.compose.foundation.layout.Box(Modifier.width(340.dp)) {
                    com.arsh.keepby.ui.home.HomeScreen(agenda, 0, false, {}, {}, {}, {}, {}, {}, {}, null)
                }
            }
        }
        val tops = agenda.days.map {
            val date = it.format(java.time.format.DateTimeFormatter.ofPattern("EEEE, d MMMM"))
            compose.onNode(hasContentDescription(date, substring = true)).assertIsDisplayed().getUnclippedBoundsInRoot().top
        }
        assertEquals(7, tops.size)
        assertEquals(1, tops.distinct().size)
    }

    @Test fun insightsOnlyShowsOnePlacementInPopulatedPeriods() {
        val day = LocalDate.of(2027, 2, 10)
        val zone = ZoneId.systemDefault()
        val now = day.atStartOfDay(zone).toInstant().toEpochMilli()
        val bill = CaptureSummary("bill", "Electricity", null, CaptureCategory.BILL, CaptureStatus.ACTIVE,
            null, 10000, "INR", DeadlinePolicy.manualDeadline(day, null, zone), 0, now)
        val agenda = agendaFor(listOf(bill), now)
        val app = androidx.test.core.app.ApplicationProvider.getApplicationContext<com.arsh.keepby.KeepByApp>()
        compose.setContent {
            KeepByTheme {
                com.arsh.keepby.ui.home.InsightsScreen(agenda, app.container.repository, {}, {},
                    banner = { androidx.compose.material3.Text("Insights banner") })
            }
        }
        fun checkPeriod() {
            compose.onNodeWithText("Insights banner").performScrollTo().assertIsDisplayed()
            compose.onNodeWithContentDescription("Next period").performScrollTo().performClick()
            compose.onNodeWithText("Insights banner").assertDoesNotExist()
        }
        checkPeriod()
        compose.onNodeWithText("Monthly recap").performScrollTo().performClick()
        checkPeriod()
    }

    @Test fun monthlyRecapExpandsWeeklyPlanAndOpensSavedSeries() {
        val anchor = LocalDate.of(2027, 2, 1)
        val zone = ZoneId.systemDefault()
        val now = anchor.atStartOfDay(zone).toInstant().toEpochMilli()
        val plan = CaptureSummary("weekly", "Grocery box", null, CaptureCategory.SUBSCRIPTION, CaptureStatus.ACTIVE,
            null, 12900, "INR", DeadlinePolicy.manualDeadline(anchor, null, zone), 0, now,
            schedule = RepeatSchedule(anchor, RepeatUnit.WEEK, 1))
        val bill = plan.copy(id = "bill", title = "Electricity", category = CaptureCategory.BILL,
            schedule = null, amountMinor = 50000)
        val agenda = agendaFor(listOf(plan, bill), now)
        val app = androidx.test.core.app.ApplicationProvider.getApplicationContext<com.arsh.keepby.KeepByApp>()
        var opened: String? = null
        compose.setContent {
            KeepByTheme {
                Surface {
                    com.arsh.keepby.ui.home.InsightsScreen(agenda, app.container.repository, {}, { opened = it })
                }
            }
        }
        compose.onNodeWithText("Monthly recap").performClick()
        compose.onNodeWithText("5 due  ·  2 saved").assertExists()
        compose.onNodeWithText("Subscriptions", substring = true).assertExists()
        compose.onAllNodesWithText("Grocery box").onFirst().performScrollTo().performClick()
        compose.runOnIdle { assertEquals("weekly", opened) }
    }

    @Test fun recurringSelectionAndAddUseTheDisplayedMonth() {
        val anchor = LocalDate.of(2027, 1, 31)
        val zone = ZoneId.systemDefault()
        val now = anchor.atStartOfDay(zone).toInstant().toEpochMilli()
        val plan = CaptureSummary("music", "Audio plan", null, CaptureCategory.SUBSCRIPTION, CaptureStatus.ACTIVE,
            null, 12900, "INR", DeadlinePolicy.manualDeadline(anchor, null, zone), 0, now,
            schedule = RepeatSchedule(anchor, RepeatUnit.MONTH, 1))
        val agenda = agendaFor(listOf(plan), now)
        var chosen: LocalDate? = null
        var opened: String? = null
        compose.setContent {
            KeepByTheme {
                Surface { CalendarScreen(agenda, {}, { opened = it }, { chosen = it }) }
            }
        }
        fun checkCenteredDate(day: String) {
            val cell = compose.onNode(isSelected() and hasContentDescription("1 due", substring = true))
                .getUnclippedBoundsInRoot()
            val number = compose.onNode(hasText(day) and hasAnyAncestor(isSelected()), useUnmergedTree = true)
                .getUnclippedBoundsInRoot()
            assertEquals((cell.left + cell.right).value / 2, (number.left + number.right).value / 2, 0.6f)
            assertEquals((cell.top + cell.bottom).value / 2, (number.top + number.bottom).value / 2, 0.6f)
        }
        checkCenteredDate("31")
        compose.onNodeWithContentDescription("Next month").performClick()
        checkCenteredDate("28")
        compose.onNodeWithText("Audio plan").performScrollTo().performClick()
        compose.runOnIdle { assertEquals("music", opened) }
        compose.onNodeWithText("Add").performScrollTo().performClick()
        compose.runOnIdle { assertEquals(LocalDate.of(2027, 2, 28), chosen) }
    }

    @Test fun possibleDuplicateIsOptionalAndOnlyDiscardsTheDraft() {
        val text = "City Market\nReceipt 44859\nReturn by 28/02/2027"
        val parsed = CaptureParser(DateExtractor(), MoneyExtractor()).parse(text, Locale.UK, 1798070400000L)
        val draft = CaptureDraft("copy", "", null, "image/png", 1L, IngestSource.PHOTO_PICKER, text, parsed)
        val state = CaptureReviewUiState(drafts = listOf(draft), duplicates = mapOf("copy" to "Similar receipt"))
        var removed: String? = null
        compose.setContent {
            KeepByTheme {
                Surface {
                    CaptureReviewScreen(state = state, onOptionsChanged = { _, _ -> }, onUpdateDraft = { _, _ -> },
                        onDiscardDraft = { removed = it }, onSaveAll = {}, onCancelAll = {}, onPickMore = {})
                }
            }
        }
        compose.onNodeWithText("Save deadline").assertIsEnabled()
        compose.onNodeWithText("Deadline printed on the receipt").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Discard this copy").performScrollTo().performClick()
        compose.runOnIdle { assertEquals("copy", removed) }
    }

    @Test fun missingDueDateCannotBeSaved() {
        val raw = "Power bill\nAmount due INR 1250"
        val parsed = CaptureParser(DateExtractor(), MoneyExtractor()).parse(raw, Locale.UK, 0)
        val draft = CaptureDraft("bill", "", null, "text/plain", 0, IngestSource.SHARE_SHEET, raw, parsed)
        val state = CaptureReviewUiState(drafts = listOf(draft), options = mapOf(draft.id to DeadlineOptions.forImport(draft)))
        compose.setContent {
            KeepByTheme {
                Surface {
                    CaptureReviewScreen(state = state, onOptionsChanged = { _, _ -> }, onUpdateDraft = { _, _ -> },
                        onDiscardDraft = {}, onSaveAll = {}, onCancelAll = {}, onPickMore = {})
                }
            }
        }
        compose.onNodeWithText("Save deadline").assertIsNotEnabled()
        compose.onNodeWithText("Choose a deadline before saving.").performScrollTo().assertIsDisplayed()
    }
}
