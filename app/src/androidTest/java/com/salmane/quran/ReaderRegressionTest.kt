package com.salmane.quran

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ReaderRegressionTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun nextSurahAcceptsTapAfterAutoScrollReachesEnd() {
        var nextSurah = 0
        composeRule.setContent {
            TestReader(ayahCount = 12, onSurahChange = { nextSurah = it })
        }

        composeRule.onNodeWithText("Next Surah").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("Menu").performClick()
        val autoScroll = composeRule.onNodeWithText("Auto Scroll").assertIsDisplayed()
        composeRule.mainClock.autoAdvance = false
        autoScroll.performClick()
        composeRule.mainClock.advanceTimeBy(12_000)
        composeRule.onNodeWithText("Next Surah").assertIsDisplayed().performTouchInput { click() }
        composeRule.runOnIdle { assertEquals(2, nextSurah) }
    }

    @Test
    fun openingBookmarkNearEndKeepsItsAyahThroughRestoration() {
        val bookmark = Bookmark("Test Surah", surahNumber = 1, ayahIndex = 2, timestamp = 1L)
        var readingAyahIndex by mutableIntStateOf(bookmark.ayahIndex)
        var savedBookmarkIndex = -1
        val restoration = StateRestorationTester(composeRule)

        restoration.setContent {
            TestReader(
                ayahCount = 3,
                readingAyahIndex = readingAyahIndex,
                onPositionChange = { readingAyahIndex = it },
                onSaveBookmark = { _, index -> savedBookmarkIndex = index }
            )
        }

        composeRule.onNodeWithText("Test ayah 1", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("Test ayah 3", substring = true).assertIsDisplayed()
        composeRule.runOnIdle { assertEquals(bookmark.ayahIndex, readingAyahIndex) }

        restoration.emulateSavedInstanceStateRestore()
        composeRule.onNodeWithText("Test ayah 3", substring = true).assertIsDisplayed()
        composeRule.runOnIdle { assertEquals(bookmark.ayahIndex, readingAyahIndex) }

        composeRule.onNodeWithContentDescription("Menu").performClick()
        composeRule.onNodeWithText("Save Bookmark").performClick()
        composeRule.runOnIdle { assertEquals(bookmark.ayahIndex, savedBookmarkIndex) }
    }

    @Composable
    private fun TestReader(
        ayahCount: Int,
        readingAyahIndex: Int = 0,
        onSurahChange: (Int) -> Unit = {},
        onPositionChange: (Int) -> Unit = {},
        onSaveBookmark: (String, Int) -> Unit = { _, _ -> }
    ) {
        val ayahs = remember(ayahCount) {
            List(ayahCount) { index ->
                val number = index + 1
                Ayah(
                    number = number,
                    text = "Test ayah ${number}",
                    numberInSurah = number,
                    page = 1,
                    hizbQuarter = 1,
                    juz = 1,
                    surahName = "Test Surah",
                    surahNumber = 1
                )
            }
        }
        MaterialTheme {
            Box(Modifier.fillMaxWidth().height(400.dp)) {
                ReadingScreen(
                    surahNumber = 1,
                    ayahs = ayahs,
                    readingAyahIndex = readingAyahIndex,
                    isDndPreferenceOn = false,
                    scrollSpeed = 15f,
                    fontSize = 20f,
                    isEnglish = true,
                    onSpeedChange = {},
                    onSurahChange = onSurahChange,
                    onSaveBookmark = onSaveBookmark,
                    onPositionChange = onPositionChange,
                    onBack = {},
                    onGoHome = {}
                )
            }
        }
    }
}
