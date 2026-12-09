package com.timetable.wear.ui.screens

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import com.timetable.wear.MainActivity
import org.junit.Rule
import org.junit.Test

class WearNavigationFlowTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun settingsScreenRendersSwitchAndDynamicVersionAndOpensUrlEditor() {
        composeRule.waitUntil(timeoutMillis = 10_000) {
            composeRule.onAllNodesWithText("載入中").fetchSemanticsNodes().isEmpty()
        }

        // Scroll to bottom so EdgeButton ("設定") is always visible
        composeRule.onNode(hasScrollAction()).performScrollToNode(hasText("一週", substring = true))
        composeRule.onNodeWithContentDescription("設定").performClick()

        composeRule.onNodeWithText("設定").assertIsDisplayed()
        composeRule.onNode(hasScrollAction()).performScrollToNode(hasText("連堂合併"))
        composeRule.onNodeWithText("連堂合併").assertIsDisplayed().performClick()

        composeRule.onNode(hasScrollAction()).performScrollToNode(hasText("v1.4"))
        composeRule.onNodeWithText("v1.4").assertIsDisplayed()

        composeRule.onNode(hasScrollAction()).performScrollToNode(hasText("輕觸編輯 URL"))
        composeRule.onNodeWithText("輕觸編輯 URL").performClick()
        composeRule.onNodeWithText("HTTPS URL").assertIsDisplayed()
    }

    @Test
    fun weekScreenAllowsSelectingDayAndReturnsToHome() {
        composeRule.waitUntil(timeoutMillis = 10_000) {
            composeRule.onAllNodesWithText("載入中").fetchSemanticsNodes().isEmpty()
        }

        composeRule.onNode(hasScrollAction()).performScrollToNode(hasText("一週", substring = true))
        composeRule.onNodeWithText("一週", substring = true).performClick()

        composeRule.onNodeWithText("一週概覽").assertIsDisplayed()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("Day ", substring = true).fetchSemanticsNodes().size >= 2
        }
        composeRule.onAllNodesWithText("Day ", substring = true)[1].performClick()

        // Returned to HomeScreen scrolled back to top with date navigation controls visible
        composeRule.onNodeWithContentDescription("上一個上課日").assertIsDisplayed()
    }
}
