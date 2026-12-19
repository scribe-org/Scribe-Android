// SPDX-License-Identifier: GPL-3.0-or-later

package be.scri.ui.screens.tutorial

import android.content.Context
import androidx.compose.ui.graphics.toArgb
import androidx.test.core.app.ApplicationProvider
import be.scri.R
import be.scri.ui.theme.clearScribeColorCache
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The tutorial success, error and step-button colors must follow Scribe's
 * dark setting, even when the phone is in the opposite night mode.
 * The bottom button says Next on every stage except the last step of Noun plurals.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class TutorialStepColorsTest {
    @Before
    fun resetColorCache() = clearScribeColorCache()

    @Test
    fun colorsFollowScribeWhenTheDeviceIsDay() {
        assertLightFeedback(feedback(isDarkTheme = false))
        assertDarkFeedback(feedback(isDarkTheme = true))
        assertLightButton(button(isDarkTheme = false))
        assertDarkButton(button(isDarkTheme = true))
    }

    @Test
    @Config(qualifiers = "night")
    fun colorsFollowScribeWhenTheDeviceIsNight() {
        assertLightFeedback(feedback(isDarkTheme = false))
        assertDarkFeedback(feedback(isDarkTheme = true))
        assertLightButton(button(isDarkTheme = false))
        assertDarkButton(button(isDarkTheme = true))
    }

    @Test
    fun buttonSaysNextOnEveryStageExceptTheLastStepOfNounPlurals() {
        val context = context()
        for (language in listOf("de", "en", "es")) {
            val chapters = TutorialContent.getAllChapters(language, context)
            assertEquals(
                "Noun plurals should be the last chapter ($language)",
                context.getString(R.string.i18n_app_keyboard_tutorial_noun_plurals),
                chapters.last().first,
            )
            chapters.forEachIndexed { chapterIndex, (title, steps) ->
                steps.indices.forEach { stepIndex ->
                    val isLastChapter = chapterIndex == chapters.lastIndex
                    val isLastStepInChapter = stepIndex == steps.lastIndex
                    val res = tutorialStepButtonLabelRes(isLastChapter, isLastStepInChapter)
                    val expected =
                        if (isLastChapter && isLastStepInChapter) {
                            R.string.i18n_app_keyboard_tutorial_finish_tutorial
                        } else {
                            R.string.i18n_app_keyboard_tutorial_next
                        }
                    assertEquals("$title step $stepIndex ($language)", expected, res)
                }
            }
        }
        // An earlier chapter opened on its own still says Next on its last step.
        assertEquals(
            R.string.i18n_app_keyboard_tutorial_next,
            tutorialStepButtonLabelRes(isLastChapter = false, isLastStepInChapter = true),
        )
        assertEquals("Next", context.getString(R.string.i18n_app_keyboard_tutorial_next))
        assertEquals("Finish tutorial", context.getString(R.string.i18n_app_keyboard_tutorial_finish_tutorial))
    }

    private fun feedback(isDarkTheme: Boolean): TutorialStepColors = tutorialStepColors(context(), isDarkTheme)

    private fun button(isDarkTheme: Boolean): TutorialStepButtonColors = tutorialStepButtonColors(context(), isDarkTheme)

    private fun assertLightFeedback(colors: TutorialStepColors) {
        assertEquals(0xFF9BC53D.toInt(), colors.success.toArgb())
        assertEquals(0xFFE4572E.toInt(), colors.error.toArgb())
    }

    private fun assertDarkFeedback(colors: TutorialStepColors) {
        assertEquals(0xFF08A045.toInt(), colors.success.toArgb())
        assertEquals(0xFFD11149.toInt(), colors.error.toArgb())
    }

    private fun assertLightButton(colors: TutorialStepButtonColors) {
        // Same CTA recipe as "Start full tutorial": corner button, on-button, outline.
        assertEquals(0xFFFDAD0D.toInt(), colors.container.toArgb())
        assertEquals(0xFF000000.toInt(), colors.label.toArgb())
        assertEquals(0xFFFDAD0D.toInt(), colors.border.toArgb())
    }

    private fun assertDarkButton(colors: TutorialStepButtonColors) {
        assertEquals(0xFF2A1903.toInt(), colors.container.toArgb())
        assertEquals(0xFFD17B0F.toInt(), colors.label.toArgb())
        assertEquals(0xFFD17B0F.toInt(), colors.border.toArgb())
    }

    private fun context(): Context = ApplicationProvider.getApplicationContext()
}
