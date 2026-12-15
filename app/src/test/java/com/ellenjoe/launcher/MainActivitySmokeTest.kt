package com.ellenjoe.launcher

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.LooperMode

/**
 * Chạy thử MainActivity thật của APK trên Robolectric (môi trường Android giả lập
 * ngay trên JVM): mở app, bấm qua các màn hình chính và kiểm tra app không văng.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w1024dp-h560dp-land")
@LooperMode(LooperMode.Mode.PAUSED)
class MainActivitySmokeTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun homeScreenShowsPlayAndProfiles() {
        composeRule.onNodeWithText("CHƠI NGAY", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("Hồ sơ của bạn").assertExists()
        composeRule.onNodeWithText("Máy của bạn").assertExists()
    }

    @Test
    fun settingsNavigationWorks() {
        // Nút Cài đặt ở cuối rail có thể khuất dưới mép màn hình 460dp: cuộn tới rồi mới bấm.
        composeRule.onNodeWithText("Cài đặt").performScrollTo().performClick()
        composeRule.onNodeWithText("Hình nền tuỳ chỉnh").assertExists()
        composeRule.onNodeWithText("RAM & Kết xuất").performClick()
        composeRule.onNodeWithText("RAM cấp cho game").assertExists()
        composeRule.onNodeWithText("TRÌNH KẾT XUẤT ĐỒ HOẠ").assertExists()
    }

    @Test
    fun versionsScreenShowsProfiles() {
        composeRule.onNodeWithText("Hồ sơ").performClick()
        composeRule.onNodeWithText("Hồ sơ chơi").assertExists()
        composeRule.onNodeWithText("Tạo hồ sơ", substring = true).assertExists()
    }
}
