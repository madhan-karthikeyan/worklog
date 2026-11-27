package com.worklog.app.ui

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performTextInput
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.worklog.app.data.local.database.WorklogDatabase
import com.worklog.app.data.repository.RoomWorklogRepository
import com.worklog.app.navigation.WorklogApp
import com.worklog.app.ui.theme.WorklogTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CaptureFlowTest {
    @get:Rule val compose = createComposeRule()
    private lateinit var database: WorklogDatabase
    private lateinit var repository: RoomWorklogRepository

    @Before fun setUp() {
        database = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), WorklogDatabase::class.java).build()
        repository = RoomWorklogRepository(database)
        compose.setContent { WorklogTheme { WorklogApp(repository) } }
    }
    @After fun tearDown() { database.close() }

    @Test fun captureOnlyNoteThenEditAndDelete() {
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodesWithText("Capture your first entry").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Capture your first entry").performClick()
        compose.onNodeWithText("Save entry").performClick()
        compose.onNodeWithText("Write a work note before saving.").assertIsDisplayed()
        compose.onNodeWithTag("work-note").performTextInput("Investigated the migration")
        compose.onNodeWithText("Save entry").performClick()
        compose.waitUntil(timeoutMillis = 5_000) {
            runBlocking { repository.observeEntries().first().size == 1 }
        }
        compose.onNodeWithText("Investigated the migration").performClick()
        compose.onNodeWithContentDescription("Edit entry").performClick()
        compose.onNodeWithText("Title").performScrollTo().performTextInput("Migration review")
        compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasText("Save changes"))
        compose.onNodeWithText("Save changes").performClick()
        compose.waitUntil(timeoutMillis = 5_000) {
            runBlocking { repository.observeEntries().first().single().entry.title == "Migration review" }
        }
        compose.onNodeWithText("Migration review").assertIsDisplayed()
        compose.onNodeWithContentDescription("Delete entry").performClick()
        compose.onNodeWithText("Delete", useUnmergedTree = true).performClick()
        compose.waitUntil(timeoutMillis = 5_000) { runBlocking { repository.observeEntries().first().isEmpty() } }
        assertEquals(0, runBlocking { repository.observeEntries().first().size })
    }
}

