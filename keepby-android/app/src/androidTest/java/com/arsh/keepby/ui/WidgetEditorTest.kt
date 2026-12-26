package com.arsh.keepby.ui

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import com.arsh.keepby.ui.capture.QuickAddScreen
import com.arsh.keepby.ui.capture.SaveState
import com.arsh.keepby.ui.theme.KeepByTheme
import com.arsh.keepby.widget.*
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class WidgetEditorTest {
    @get:Rule val compose = createComposeRule()

    @Test fun changeTopicLayoutAndAppearance() {
        var saved: WidgetStyle? = null
        compose.setContent { KeepByTheme {
            WidgetEditor(WidgetStyle(Topic.WEEK), false, {}) { saved = it }
        } }
        compose.onNodeWithText("Payments").performScrollTo().performClick()
        compose.onNodeWithText("Compact").performScrollTo().performClick()
        compose.onNodeWithText("Week strip").performScrollTo().performClick()
        compose.onNodeWithText("Compact").performScrollTo().performClick()
        compose.onNodeWithText("Night").performScrollTo().performClick()
        val sliders = compose.onAllNodes(hasProgressBarRangeInfo(
            androidx.compose.ui.semantics.ProgressBarRangeInfo(0f, 0f..100f, 19)))
        sliders[0].performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.SetProgress) { check(it(30f)) }
        sliders[0].performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.SetProgress) { check(it(60f)) }
        compose.onNodeWithText("Save widget").performScrollTo().performClick()
        compose.runOnIdle { assertEquals(WidgetStyle(Topic.PAYMENTS, Palette.NIGHT, 70, 60, false), saved) }
    }

    @Test fun quickAddUsesOneCategoryMenu() {
        compose.setContent { KeepByTheme { QuickAddScreen(SaveState.Ready, {}, null, onBack = {}) } }
        compose.onNodeWithText("Subscription").assertDoesNotExist()
        val selector = compose.onNodeWithText("Category")
        val width = selector.getUnclippedBoundsInRoot().let { it.right - it.left }
        selector.performClick()
        compose.onNodeWithText("Subscription").assertWidthIsEqualTo(width)
        compose.onNodeWithText("Subscription").performScrollTo().performClick()
        compose.onNodeWithText("Subscription renewal").assertExists()
        compose.onNodeWithText("Repeat").assertExists()
        compose.onNodeWithText("Alert").assertExists()
    }
}
