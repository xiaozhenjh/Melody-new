package ru.resodostudio.muzyakich

import android.app.Application
import android.app.Service
import android.content.ComponentName
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.rules.TestWatcher
import org.junit.runner.Description
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import ru.resodostudio.muzyakich.core.locales.R as localesR

@RunWith(AndroidJUnit4::class)
@Config(sdk = [36])
class AppStartupTest {

    private val composeRule = createAndroidComposeRule<MainActivity>()

    @get:Rule
    val ruleChain: RuleChain = RuleChain
        .outerRule(object : TestWatcher() {
            override fun starting(description: Description?) {
                val app = ApplicationProvider.getApplicationContext<Application>()
                shadowOf(app).declareComponentUnbindable(
                    ComponentName(app, "ru.resodostudio.muzyakich.core.media.service.MusicService"),
                )
            }
        })
        .around(composeRule)

    @Test
    fun mainActivity_launchesAndNavigatesTabsAndSettingsWithoutCrashing() {
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            composeRule.onAllNodesWithTag("favorites_empty_state").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("favorites_empty_state").assertIsDisplayed()

        val searchLabel = composeRule.activity.getString(localesR.string.core_locales_search)
        composeRule.onNodeWithContentDescription(searchLabel).performClick()
        composeRule.waitForIdle()

        val historyLabel = composeRule.activity.getString(localesR.string.core_locales_history)
        composeRule.onNodeWithContentDescription(historyLabel).performClick()
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            composeRule.onAllNodesWithTag("history_empty_state").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("history_empty_state").assertIsDisplayed()

        val favoritesLabel = composeRule.activity.getString(localesR.string.core_locales_favorites)
        composeRule.onNodeWithContentDescription(favoritesLabel).performClick()
        composeRule.waitForIdle()

        val newPlaylistLabel = composeRule.activity.getString(localesR.string.core_locales_new_playlist)
        composeRule.onNodeWithContentDescription(newPlaylistLabel).performClick()
        composeRule.waitForIdle()
        composeRule.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        composeRule.waitForIdle()

        val settingsLabel = composeRule.activity.getString(localesR.string.core_locales_settings)
        composeRule.onNodeWithContentDescription(settingsLabel).performClick()
        composeRule.waitForIdle()

        val pluginsTitle = composeRule.activity.getString(localesR.string.core_locales_plugins)
        composeRule.onNodeWithText(pluginsTitle).performClick()
        composeRule.waitForIdle()

        val subscriptionsTab = composeRule.activity.getString(localesR.string.core_locales_subscriptions)
        composeRule.onNodeWithText(subscriptionsTab).performClick()
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            composeRule.onAllNodesWithText("https://qwerwhr.github.io/musicfree-plugins/plugins.json")
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("https://qwerwhr.github.io/musicfree-plugins/plugins.json").assertIsDisplayed()
    }

    @Test
    @Config(sdk = [36], qualifiers = "zh")
    fun mainActivity_launchesInChineseLocale() {
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            composeRule.onAllNodesWithTag("favorites_empty_state").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("favorites_empty_state").assertIsDisplayed()
    }

    @Test
    fun musicService_createsAndDestroysWithoutCrashing() {
        val serviceClass = Class.forName("ru.resodostudio.muzyakich.core.media.service.MusicService")
            .asSubclass(Service::class.java)
        val controller = Robolectric.buildService(serviceClass)
        controller.create()
        controller.destroy()
    }
}
