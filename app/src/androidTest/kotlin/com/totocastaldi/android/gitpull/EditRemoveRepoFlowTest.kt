package com.totocastaldi.android.gitpull

import android.os.Environment
import android.os.ParcelFileDescriptor
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.text.AnnotatedString
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.totocastaldi.android.gitpull.repo.AddResult
import com.totocastaldi.android.gitpull.repo.KeystoreTokenStore
import com.totocastaldi.android.gitpull.repo.NewRepo
import com.totocastaldi.android.gitpull.repo.PullStrategy
import com.totocastaldi.android.gitpull.repo.RepoConfig
import com.totocastaldi.android.gitpull.repo.RepoRepository
import com.totocastaldi.android.gitpull.repo.RepoStore
import com.totocastaldi.android.gitpull.repo.RepoSyncer
import com.totocastaldi.android.gitpull.repo.SyncResult
import com.totocastaldi.android.gitpull.ui.RepoViewModel
import com.totocastaldi.android.gitpull.ui.TAG_BRANCH
import com.totocastaldi.android.gitpull.ui.TAG_CHOOSE_FOLDER
import com.totocastaldi.android.gitpull.ui.TAG_CONFIRM_REMOVE
import com.totocastaldi.android.gitpull.ui.TAG_NAME
import com.totocastaldi.android.gitpull.ui.TAG_REMOVE_TOKEN
import com.totocastaldi.android.gitpull.ui.TAG_SAVE
import com.totocastaldi.android.gitpull.ui.TAG_TOKEN
import com.totocastaldi.android.gitpull.ui.TAG_URL
import com.totocastaldi.android.gitpull.ui.editTheRepo
import com.totocastaldi.android.gitpull.ui.removeTheRepo
import java.io.File
import java.security.KeyStore
import java.util.UUID
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Edit and remove flow of US-005 and US-008 on the device, both from the icons of the swiped row, with the app code
 * and a real folder of the shared storage that holds files: removing the repository must leave them as they are.
 */
@RunWith(AndroidJUnit4::class)
class EditRemoveRepoFlowTest {
    @get:Rule
    val compose = createComposeRule()

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private val dir = File(context.filesDir, "edit-flow-test")
    private val keyAlias = "repo-tokens-edit-flow-test"
    private val oldToken = "ghp_Old" + UUID.randomUUID().toString().replace("-", "")
    private val newToken = "ghp_New" + UUID.randomUUID().toString().replace("-", "")
    private val folder = File(Environment.getExternalStorageDirectory(), "Documents/gitpull-test-${UUID.randomUUID()}")

    private fun tokens() = KeystoreTokenStore(File(dir, "tokens"), keyAlias)

    private fun newRepository() = RepoRepository(RepoStore(File(dir, "repos.json")), tokens())

    @Before
    fun setUp() {
        shell("appops set ${context.packageName} MANAGE_EXTERNAL_STORAGE allow")
        assumeTrue("All files access not granted", Environment.isExternalStorageManager())
        dir.deleteRecursively()
        shell("logcat -c")
    }

    @After
    fun cleanUp() {
        dir.deleteRecursively()
        folder.deleteRecursively()
        KeyStore.getInstance(KeystoreTokenStore.ANDROID_KEYSTORE).apply { load(null) }.deleteEntry(keyAlias)
    }

    /** A repository with a token, synchronized once, as the list shows it after a pull. */
    private fun synchronizedRepo(): RepoConfig {
        val repository = newRepository()
        val added = repository.add(NewRepo("https://github.com/me/notes.git", "main", folder.path, oldToken))
        val repo = (added as AddResult.Added).repo.copy(lastSync = SyncResult.Success(1_000L, true))
        RepoStore(File(dir, "repos.json")).save(listOf(repo))
        return repo
    }

    private fun start() {
        val model = RepoViewModel(newRepository(), NoSync)
        compose.setContent { App(model, onOpenAccessSettings = {}) }
        compose.waitUntil(5_000) { compose.onAllNodes(hasText("notes")).fetchSemanticsNodes().isNotEmpty() }
    }

    /** Waits until the form is closed and the list is shown again. */
    private fun waitForList() =
        compose.waitUntil(5_000) { compose.onAllNodes(hasTestTag(TAG_SAVE)).fetchSemanticsNodes().isEmpty() }

    private fun listIsEmpty() =
        compose.onAllNodes(hasText(context.getString(R.string.list_empty))).fetchSemanticsNodes().isNotEmpty()

    @Test
    fun editChangesNameBranchTokenAndStrategyButNotUrlAndFolder() {
        val repo = synchronizedRepo()
        start()

        compose.editTheRepo()
        compose.onNodeWithTag(TAG_URL).assert(SemanticsMatcher.expectValue(SemanticsProperties.IsEditable, false))
        compose.onNodeWithTag(TAG_CHOOSE_FOLDER).assertDoesNotExist()
        compose.onNodeWithText(folder.path).assertExists()
        // The saved token is never shown again.
        compose.onNodeWithTag(
            TAG_TOKEN
        ).assert(SemanticsMatcher.expectValue(SemanticsProperties.EditableText, AnnotatedString("")))
        compose.onNodeWithTag(TAG_NAME).performTextClearance()
        compose.onNodeWithTag(TAG_NAME).performTextInput("My notes")
        compose.onNodeWithTag(TAG_BRANCH).performTextClearance()
        compose.onNodeWithTag(TAG_BRANCH).performTextInput("dev")
        compose.onNodeWithTag(TAG_TOKEN).performScrollTo().performTextInput(newToken)
        compose.onNodeWithText(context.getString(R.string.strategy_overwrite)).performScrollTo().performClick()
        compose.onNodeWithTag(TAG_SAVE).performScrollTo().performClick()

        waitForList()
        compose.onNodeWithText("My notes").assertExists()
        compose.onNodeWithText(context.getString(R.string.sync_never)).assertExists()
        val saved = newRepository().list().single()
        assertEquals(
            repo.copy(
                customName = "My notes",
                branch = "dev",
                strategy = PullStrategy.OVERWRITE,
                lastSync = SyncResult.Never
            ),
            saved
        )
        assertEquals(newToken, tokens().read(repo.id))
        assertLogcatHasNoToken()
    }

    @Test
    fun emptyTokenKeepsTheSavedOneAndANewNameKeepsTheLastSynchronization() {
        val repo = synchronizedRepo()
        start()

        compose.editTheRepo()
        compose.onNodeWithTag(TAG_NAME).performTextClearance()
        compose.onNodeWithTag(TAG_NAME).performTextInput("Notes")
        compose.onNodeWithTag(TAG_SAVE).performScrollTo().performClick()

        waitForList()
        compose.onNodeWithText("Notes").assertExists()
        assertEquals(repo.copy(customName = "Notes"), newRepository().list().single())
        assertEquals(oldToken, tokens().read(repo.id))
        assertLogcatHasNoToken()
    }

    @Test
    fun removeTokenDeletesItFromTheKeystoreStore() {
        val repo = synchronizedRepo()
        start()

        compose.editTheRepo()
        compose.onNodeWithTag(TAG_REMOVE_TOKEN).performScrollTo().performClick()

        compose.waitUntil(5_000) { compose.onAllNodes(hasTestTag(TAG_REMOVE_TOKEN)).fetchSemanticsNodes().isEmpty() }
        assertNull(tokens().read(repo.id))
        assertFalse(newRepository().list().single().hasToken)
        assertEquals(SyncResult.Success(1_000L, true), newRepository().list().single().lastSync)
        assertLogcatHasNoToken()
    }

    @Test
    fun removeAsksForConfirmationAndKeepsTheFilesOfTheFolder() {
        assertTrue(File(folder, "sub").mkdirs())
        File(folder, "README.md").writeText("# notes\n")
        File(folder, "sub/page.md").writeText("page\n")
        File(folder, ".git").mkdirs()
        File(folder, ".git/HEAD").writeText("ref: refs/heads/main\n")
        val before = snapshot(folder)
        val repo = synchronizedRepo()
        start()

        // The edit form has no remove action any more.
        compose.editTheRepo()
        compose.onNodeWithTag(TAG_SAVE).assertExists()
        compose.onNodeWithText(context.getString(R.string.action_remove)).assertDoesNotExist()
        compose.onNodeWithText(context.getString(R.string.action_back)).performClick()

        compose.removeTheRepo()
        // Cancelling the confirmation keeps the repository and its files.
        compose.onNodeWithText(context.getString(R.string.action_cancel)).performClick()
        compose.onNodeWithText("notes").assertExists()
        assertEquals(1, newRepository().list().size)
        assertEquals(oldToken, tokens().read(repo.id))

        compose.removeTheRepo()
        compose.onNodeWithTag(TAG_CONFIRM_REMOVE).performClick()

        compose.waitUntil(5_000) { listIsEmpty() }
        assertEquals(emptyList<RepoConfig>(), newRepository().list())
        assertNull(tokens().read(repo.id))
        assertFalse(File(dir, "tokens/${repo.id}.bin").exists())
        assertEquals(before, snapshot(folder))
        assertLogcatHasNoToken()
    }

    private fun hasTestTag(tag: String) = SemanticsMatcher.expectValue(SemanticsProperties.TestTag, tag)

    /** Relative path, size, modification time and content of every file under [root]. */
    private fun snapshot(root: File): Map<String, String> = root.walkTopDown().filter { it.isFile }.associate {
        it.relativeTo(root).path to "${it.length()} ${it.lastModified()} ${it.readText()}"
    }

    private fun shell(command: String): String = instrumentation.uiAutomation.executeShellCommand(command).let { fd ->
        ParcelFileDescriptor.AutoCloseInputStream(fd).bufferedReader().use { it.readText() }
    }

    private fun assertLogcatHasNoToken() {
        val log = shell("logcat -d")
        assertFalse("logcat contains a token", log.contains(oldToken) || log.contains(newToken))
    }
}

/** These flows never start a sync. */
private val NoSync = RepoSyncer { _, _ -> error("not expected") }
