package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class OffChatUiTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun `onboarding leads to 5-tab main interface and subscription paywall`() {
        composeTestRule.waitUntil(timeoutMillis = 5000) {
            composeTestRule.onAllNodesWithTag("onboarding_name_input").fetchSemanticsNodes().isNotEmpty()
        }

        // Verify Login/Onboarding Privacy Policy, Terms of Service, Delete Data & Delete Account links
        composeTestRule.onNodeWithTag("onboarding_privacy_policy_button").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("onboarding_terms_button").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("onboarding_delete_data_link").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("onboarding_delete_account_link").performScrollTo().assertIsDisplayed()

        // Open Privacy Policy from Login screen and navigate back
        composeTestRule.onNodeWithTag("onboarding_privacy_policy_button").performClick()
        composeTestRule.waitUntil(timeoutMillis = 5000) {
            composeTestRule.onAllNodesWithTag("legal_back_button").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("legal_back_button").performClick()
        composeTestRule.waitForIdle()

        // Complete Onboarding
        composeTestRule.onNodeWithTag("onboarding_name_input").performScrollTo().performTextInput("Jordan")
        composeTestRule.onNodeWithTag("onboarding_start_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        // Verify 5 navigation tabs are displayed
        composeTestRule.onNodeWithTag("nav_tab_chats").assertIsDisplayed()
        composeTestRule.onNodeWithTag("nav_tab_contacts").assertIsDisplayed()
        composeTestRule.onNodeWithTag("nav_tab_nearby").assertIsDisplayed()
        composeTestRule.onNodeWithTag("nav_tab_calls").assertIsDisplayed()
        composeTestRule.onNodeWithTag("nav_tab_settings").assertIsDisplayed()

        // Navigate to Nearby tab
        composeTestRule.onNodeWithTag("nav_tab_nearby").performClick()
        composeTestRule.waitUntil(timeoutMillis = 5000) {
            composeTestRule.onAllNodesWithTag("nearby_scan_button").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("nearby_scan_button").assertIsDisplayed()

        // Navigate to Calls tab
        composeTestRule.onNodeWithTag("nav_tab_calls").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Voice Calls").assertIsDisplayed()

        // Navigate to Settings -> Subscription Paywall
        composeTestRule.onNodeWithTag("nav_tab_settings").performClick()
        composeTestRule.waitUntil(timeoutMillis = 5000) {
            composeTestRule.onAllNodesWithTag("settings_subscription_card").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("settings_subscription_card").performClick()
        composeTestRule.waitUntil(timeoutMillis = 5000) {
            composeTestRule.onAllNodesWithTag("sub_plan_offchat_monthly").fetchSemanticsNodes().isNotEmpty()
        }

        composeTestRule.onNodeWithTag("sub_plan_offchat_monthly").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("sub_plan_offchat_yearly").performScrollTo().assertIsDisplayed()
    }
}
