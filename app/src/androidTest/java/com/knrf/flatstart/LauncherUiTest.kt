package com.knrf.flatstart

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class LauncherUiTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()

    private fun skipWelcome() {
        rule.waitUntil(15_000) {
            rule.onAllNodes(hasTestTag("getStarted")).fetchSemanticsNodes().isNotEmpty() ||
                rule.onAllNodes(hasTestTag("allAppsArrow")).fetchSemanticsNodes().isNotEmpty()
        }
        if (rule.onAllNodes(hasTestTag("getStarted")).fetchSemanticsNodes().isNotEmpty()) {
            rule.onNodeWithTag("getStarted").performScrollTo().performClick()
            rule.waitUntilDoesNotExist(hasTestTag("welcome"), 5_000)
        }
    }

    private fun openAppList() {
        skipWelcome()
        rule.waitUntilAtLeastOneExists(hasTestTag("allAppsArrow"), 15_000)
        rule.onNodeWithTag("pager").performTouchInput { swipeLeft() }
        rule.waitUntilAtLeastOneExists(hasTestTag("search"), 5_000)
    }

    @Test fun startScreenShowsLiveTiles() {
        skipWelcome()
        rule.waitUntilAtLeastOneExists(hasTestTag("tile_clock"), 15_000)
        rule.waitUntilAtLeastOneExists(hasTestTag("tile_calendar"), 5_000)
    }

    @Test fun searchFiltersAppList() {
        openAppList()
        rule.onNodeWithTag("search").performTextInput("sett")
        rule.waitUntilAtLeastOneExists(hasText("Settings") and hasAnyAncestor(hasTestTag("appList")), 5_000)
        rule.waitUntilDoesNotExist(hasText("Chrome") and hasAnyAncestor(hasTestTag("appList")), 5_000)
    }

    @Test fun jumpGridScrollsToLetter() {
        openAppList()
        rule.waitUntilAtLeastOneExists(hasTestTag("header_c"), 5_000)
        rule.onNodeWithTag("header_c").performClick()
        rule.waitUntilAtLeastOneExists(hasTestTag("jumpGrid"), 5_000)
        rule.onNodeWithTag("jump_s").performClick()
        rule.waitUntilDoesNotExist(hasTestTag("jumpGrid"), 5_000)
        rule.waitUntilAtLeastOneExists(hasTestTag("header_s"), 5_000)
    }

    @Test fun settingsChangesAccent() {
        openAppList()
        rule.onNodeWithTag("openSettings").performClick()
        rule.waitUntilAtLeastOneExists(hasTestTag("settings"), 5_000)
        rule.onNodeWithTag("accent_red").performScrollTo().performClick()
        rule.waitUntilAtLeastOneExists(hasText("red"), 5_000)
        rule.onNodeWithTag("accent_cobalt").performScrollTo().performClick()
        rule.waitUntilAtLeastOneExists(hasText("cobalt"), 5_000)
    }
}
