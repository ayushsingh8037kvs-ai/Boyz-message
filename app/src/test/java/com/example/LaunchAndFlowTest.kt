package com.example

import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LaunchAndFlowTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun `launch onboarding complete and navigate all tabs`() {
        composeRule.waitUntil(timeoutMillis = 10_000) {
            composeRule.onAllNodesWithTag("onboarding_guest_button").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("onboarding_guest_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("guest_name_input").performTextInput("Archana")
        composeRule.onNodeWithTag("confirm_guest_button").performClick()

        composeRule.waitUntil(timeoutMillis = 10_000) {
            composeRule.onAllNodesWithTag("chats_fab").fetchSemanticsNodes().isNotEmpty()
        }

        // Open a conversation
        composeRule.onNodeWithTag("conversation_item_conv_aarav").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("chat_message_input").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("chat_message_input").performTextInput("Hello encrypted!")
        composeRule.onNodeWithTag("chat_send_button").performClick()
        composeRule.onNodeWithTag("chat_back_button").performClick()

        // Navigate tabs
        composeRule.onNodeWithTag("nav_tab_status").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("nav_tab_communities").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("nav_tab_calls").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("nav_tab_chats").performClick()
        composeRule.waitForIdle()

        // Find friends and profile
        composeRule.onNodeWithTag("chats_add_friend_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("find_friends_back_button").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("chats_profile_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("profile_back_button").performClick()
        composeRule.waitForIdle()
    }
}
