package com.totocastaldi.android.gitpull

import android.app.Activity
import android.content.Intent
import android.os.Environment
import android.os.ParcelFileDescriptor
import android.provider.DocumentsContract
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.text.AnnotatedString
import androidx.core.app.ActivityOptionsCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.totocastaldi.android.gitpull.repo.KeystoreTokenStore
import com.totocastaldi.android.gitpull.repo.PullStrategy
import com.totocastaldi.android.gitpull.repo.RepoConfig
import com.totocastaldi.android.gitpull.repo.RepoRepository
import com.totocastaldi.android.gitpull.repo.RepoStore
import com.totocastaldi.android.gitpull.repo.RepoSyncer
import com.totocastaldi.android.gitpull.repo.SyncResult
import com.totocastaldi.android.gitpull.ui.RepoViewModel
import com.totocastaldi.android.gitpull.ui.TAG_ADD
import com.totocastaldi.android.gitpull.ui.TAG_BRANCH
import com.totocastaldi.android.gitpull.ui.TAG_CHOOSE_FOLDER
import com.totocastaldi.android.gitpull.ui.TAG_ERROR
import com.totocastaldi.android.gitpull.ui.TAG_FOLDER
import com.totocastaldi.android.gitpull.ui.TAG_SAVE
import com.totocastaldi.android.gitpull.ui.TAG_TOKEN
import com.totocastaldi.android.gitpull.ui.TAG_URL
import java.io.File
import java.security.KeyStore
import java.util.UUID
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Add flow of US-001 on the device: the folder picker is replaced by a registry that answers with a tree of
 * the primary storage, everything else is the app code with files in a test folder of filesDir.
 */
@RunWith(AndroidJUnit4::class)
class AddRepoFlowTest {
    @get:Rule
    val compose = createComposeRule()

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private val dir = File(context.filesDir, "flow-test")
    private val keyAlias = "repo-tokens-flow-test"
    private val token = "ghp_Flow" + UUID.randomUUID().toString().replace("-", "")
    private var pickedTree = "primary:Documents/gitpull-test/notes"

    private val pickerOwner = object : ActivityResultRegistryOwner {
        override val activityResultRegistry = object : ActivityResultRegistry() {
            override fun <I, O> onLaunch(
                requestCode: Int,
                contract: ActivityResultContract<I, O>,
                input: I,
                options: ActivityOptionsCompat?
            ) {
                val uri = DocumentsContract.buildTreeDocumentUri("com.android.externalstorage.documents", pickedTree)
                dispatchResult(requestCode, Activity.RESULT_OK, Intent().setData(uri))
            }
        }
    }

    private fun newRepository() =
        RepoRepository(RepoStore(File(dir, "repos.json")), KeystoreTokenStore(File(dir, "tokens"), keyAlias))

    @Before
    fun setUp() {
        // The add flow saves only with all files access (ADR-001).
        shell("appops set ${context.packageName} MANAGE_EXTERNAL_STORAGE allow")
        assumeTrue("All files access not granted", Environment.isExternalStorageManager())
        dir.deleteRecursively()
        shell("logcat -c")
    }

    @After
    fun cleanUp() {
        dir.deleteRecursively()
        KeyStore.getInstance(KeystoreTokenStore.ANDROID_KEYSTORE).apply { load(null) }.deleteEntry(keyAlias)
    }

    private fun start(repository: RepoRepository) {
        val model = RepoViewModel(repository, NoSync)
        compose.setContent {
            CompositionLocalProvider(LocalActivityResultRegistryOwner provides pickerOwner) {
                App(model, onOpenAccessSettings = {})
            }
        }
    }

    private fun fillAndSave(url: String, branch: String = "", withToken: Boolean = true) {
        compose.onNodeWithTag(TAG_ADD).performClick()
        compose.onNodeWithTag(TAG_URL).performTextInput(url)
        if (branch.isNotEmpty()) compose.onNodeWithTag(TAG_BRANCH).performTextInput(branch)
        compose.onNodeWithTag(TAG_CHOOSE_FOLDER).performScrollTo().performClick()
        if (withToken) compose.onNodeWithTag(TAG_TOKEN).performScrollTo().performTextInput(token)
        compose.onNodeWithTag(TAG_SAVE).performScrollTo().performClick()
    }

    @Test
    fun addedRepositoryIsListedNeverSynchronizedAndSurvivesARestart() {
        start(newRepository())

        fillAndSave("https://github.com/me/notes.git", branch = "main")

        compose.waitUntil(5_000) { compose.onAllNodes(hasText("notes")).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("https://github.com/me/notes.git").assertExists()
        compose.onNodeWithText(context.getString(R.string.sync_never)).assertExists()
        compose.onNodeWithText(context.getString(R.string.repo_token_saved)).assertExists()
        // The token is not shown anywhere after saving, not even in a new form.
        compose.onNodeWithText(token, substring = true).assertDoesNotExist()
        compose.onNodeWithTag(TAG_ADD).performClick()
        compose.onNodeWithTag(
            TAG_TOKEN
        ).assert(SemanticsMatcher.expectValue(SemanticsProperties.EditableText, AnnotatedString("")))

        // A new repository on the same files is what the app finds after being closed and started again.
        val reloaded = newRepository().list()
        val folder = Environment.getExternalStorageDirectory().path + "/Documents/gitpull-test/notes"
        assertEquals(1, reloaded.size)
        val repo = reloaded.single()
        assertEquals(
            RepoConfig(
                repo.id,
                "https://github.com/me/notes.git",
                "main",
                folder,
                true,
                PullStrategy.FAST_FORWARD_ONLY,
                SyncResult.Never
            ),
            repo
        )
        assertEquals(token, KeystoreTokenStore(File(dir, "tokens"), keyAlias).read(repo.id))
        assertFalse(File(dir, "repos.json").readText().contains(token))

        assertLogcatHasNoToken()
    }

    @Test
    fun nonHttpsUrlIsRefusedWithTheReason() {
        val repository = newRepository()
        start(repository)

        fillAndSave("http://github.com/me/notes.git")

        compose.onNodeWithTag(TAG_ERROR).assertTextEquals(context.getString(R.string.error_url_not_https))
        compose.onNodeWithTag(TAG_FOLDER).assertExists()
        assertEquals(emptyList<RepoConfig>(), newRepository().list())
        assertLogcatHasNoToken()
    }

    @Test
    fun folderUsedByAnotherRepositoryIsRefusedWithTheReason() {
        val repository = newRepository()
        start(repository)
        fillAndSave("https://github.com/me/notes.git", withToken = false)
        compose.waitUntil(5_000) { compose.onAllNodes(hasText("notes")).fetchSemanticsNodes().isNotEmpty() }

        // A folder inside the one of the first repository.
        pickedTree = "primary:Documents/gitpull-test/notes/sub"
        fillAndSave("https://github.com/me/other.git")

        compose.onNodeWithTag(TAG_ERROR).assertTextEquals(context.getString(R.string.error_folder_in_use))
        assertEquals(1, newRepository().list().size)
        assertLogcatHasNoToken()
    }

    private fun shell(command: String): String = instrumentation.uiAutomation.executeShellCommand(command).let { fd ->
        ParcelFileDescriptor.AutoCloseInputStream(fd).bufferedReader().use { it.readText() }
    }

    private fun assertLogcatHasNoToken() {
        assertFalse("logcat contains the token", shell("logcat -d").contains(token))
    }
}

/** These flows never start a sync. */
private val NoSync = RepoSyncer { _, _ -> error("not expected") }
