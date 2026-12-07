package com.timetable.wear.ui.screens

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.timetable.shared.data.model.TimetableType
import com.timetable.shared.engine.HomeScheduleState
import com.timetable.wear.ui.theme.TimetableTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class DateNavigationControlsTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun datesAtTheLowerBoundaryDisablePreviousNavigation() {
        composeRule.setContent {
            TimetableTheme {
                DateNavigationControls(
                    state = HomeScheduleState(
                        selectedDateDisplay = "9月3日 星期四",
                        canNavigatePrevious = false,
                        canNavigateNext = true,
                        isLoading = false
                    ),
                    onPrevious = {},
                    onNext = {}
                )
            }
        }

        composeRule.onNodeWithContentDescription("上一個上課日").assertIsNotEnabled()
        composeRule.onNodeWithContentDescription("下一個上課日").assertIsEnabled()
    }

    @Test
    fun viewingNonTodayShowsJumpToTodayButtonAndInvokesCallback() {
        var jumped = 0
        composeRule.setContent {
            TimetableTheme {
                DateNavigationControls(
                    state = HomeScheduleState(
                        selectedDateDisplay = "9月4日 星期五",
                        dayCycle = 2,
                        timetableType = TimetableType.SPECIAL_A,
                        isViewingToday = false,
                        followsToday = false,
                        canNavigatePrevious = true,
                        canNavigateNext = true,
                        isLoading = false
                    ),
                    onPrevious = {},
                    onNext = {},
                    onJumpToday = { jumped++ }
                )
            }
        }

        composeRule.onNodeWithText("特A").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("返回今日")
            .assertIsDisplayed()
            .performClick()
        assertEquals(1, jumped)
    }

    @Test
    fun viewingTodayHidesJumpToTodayButton() {
        composeRule.setContent {
            TimetableTheme {
                DateNavigationControls(
                    state = HomeScheduleState(
                        selectedDateDisplay = "9月3日 星期四",
                        dayCycle = 1,
                        isViewingToday = true,
                        canNavigatePrevious = true,
                        canNavigateNext = true,
                        isLoading = false
                    ),
                    onPrevious = {},
                    onNext = {},
                    onJumpToday = {}
                )
            }
        }

        composeRule.onNodeWithContentDescription("返回今日").assertDoesNotExist()
    }
}
