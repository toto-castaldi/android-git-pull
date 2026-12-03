package com.totocastaldi.android.gitpull

import android.Manifest
import android.content.pm.PackageManager
import android.os.Environment
import android.os.ParcelFileDescriptor
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.totocastaldi.android.gitpull.repo.GitRepoSyncer
import com.totocastaldi.android.gitpull.repo.KeystoreTokenStore
import com.totocastaldi.android.gitpull.repo.RepoConfig
import com.totocastaldi.android.gitpull.repo.RepoRepository
import com.totocastaldi.android.gitpull.repo.RepoStore
import com.totocastaldi.android.gitpull.repo.SyncResult
import com.totocastaldi.android.gitpull.ui.InstalledApps
import com.totocastaldi.android.gitpull.ui.RepoViewModel
import com.totocastaldi.android.gitpull.ui.TAG_CHOOSE_LAUNCH_APP
import com.totocastaldi.android.gitpull.ui.TAG_LAUNCH_APP
import com.totocastaldi.android.gitpull.ui.TAG_LAUNCH_APP_LIST
import com.totocastaldi.android.gitpull.ui.TAG_LAUNCH_APP_NONE
import com.totocastaldi.android.gitpull.ui.TAG_LAUNCH_APP_OPTION
import com.totocastaldi.android.gitpull.ui.TAG_REPO
import com.totocastaldi.android.gitpull.ui.TAG_SAVE
import com.totocastaldi.android.gitpull.ui.TAG_SYNC
import com.totocastaldi.android.gitpull.ui.TAG_SYNC_ALL
import java.io.File
import java.text.Collator
import java.util.UUID
import org.eclipse.jgit.api.Git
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
 * App started after a sync (US-007) on the device: the choice among the launcher apps in the edit form, and the
 * real start of the chosen app (the system Settings app) after a real JGit clone from a local remote repository.
 */
@RunWith(AndroidJUnit4::class)
class LaunchAfterSyncFlowTest {
    @get:Rule
    val compose = createComposeRule()

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private val dir = File(context.filesDir, "launch-flow-test")
    private val remote = File(dir, "remote")
    private val parent = File(Environment.getExternalStorageDirectory(), "Documents/gitpull-test-${UUID.randomUUID()}")
    private val folder = File(parent, "notes")

    private fun newRepository() =
        RepoRepository(RepoStore(File(dir, "repos.json")), KeystoreTokenStore(File(dir, "tokens"), "launch-flow-test"))

    @Before
    fun setUp() {
        shell("appops set ${context.packageName} MANAGE_EXTERNAL_STORAGE allow")
        assumeTrue("All files access not granted", Environment.isExternalStorageManager())
        shell("am force-stop $SETTINGS")
        dir.deleteRecursively()
        Git.init().setDirectory(remote).setInitialBranch("main").call().use { git ->
            File(remote, "README.md").writeText("# notes\n")
            git.add().addFilepattern(".").call()
            git.commit().setMessage("first").setSign(false).call()
        }
    }

    @After
    fun cleanUp() {
        shell("am force-stop $SETTINGS")
        dir.deleteRecursively()
        parent.deleteRecursively()
    }

    private fun savedRepo(launchPackage: String?) {
        val repo = RepoConfig(
            id = "r1",
            url = remote.toURI().toString(),
            folder = folder.path,
            customName = "notes",
            launchPackage = launchPackage
        )
        RepoStore(File(dir, "repos.json")).save(listOf(repo))
    }

    private fun start() {
        val model = RepoViewModel(newRepository(), GitRepoSyncer())
        compose.setContent { App(model, onOpenAccessSettings = {}) }
        compose.waitUntil(5_000) { compose.onAllNodes(hasText("notes")).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun waitForText(text: String) = compose.waitUntil(20_000) {
        compose.onAllNodes(hasText(text, substring = true)).fetchSemanticsNodes().isNotEmpty()
    }

    private fun waitForSuccess() = compose.waitUntil(20_000) {
        newRepository().list().single().lastSync is SyncResult.Success
    }

    private fun settingsResumed(): Boolean =
        shell("dumpsys activity activities").lines().any { it.contains("topResumedActivity") && it.contains(SETTINGS) }

    @Test
    fun theChoiceListsTheLauncherAppsByNameWithoutThisAppAndWithoutQueryAllPackages() {
        val apps = InstalledApps(context).launchable()
        val collator = Collator.getInstance().apply { strength = Collator.PRIMARY }

        assertTrue(apps.any { it.packageName == SETTINGS })
        assertFalse(apps.any { it.packageName == context.packageName })
        assertEquals(apps.sortedWith(compareBy(collator) { it.label }).map { it.label }, apps.map { it.label })
        val permissions = context.packageManager
            .getPackageInfo(
                context.packageName,
                PackageManager.PackageInfoFlags.of(PackageManager.GET_PERMISSIONS.toLong())
            )
            .requestedPermissions.orEmpty()
        assertFalse(Manifest.permission.QUERY_ALL_PACKAGES in permissions)
    }

    @Test
    fun theUserChoosesTheAppSeesItsNameAndRemovesIt() {
        savedRepo(launchPackage = null)
        start()
        val label = requireNotNull(InstalledApps(context).label(SETTINGS))

        compose.onNodeWithTag(TAG_REPO).performClick()
        compose.onNodeWithTag(TAG_LAUNCH_APP).assert(hasText(context.getString(R.string.launch_app_none)))
        compose.onNodeWithTag(TAG_CHOOSE_LAUNCH_APP).performScrollTo().performClick()
        // The list is lazy: the option of Settings is composed only once it is scrolled into view.
        compose.waitUntil(10_000) {
            compose.onAllNodes(hasTestTag(TAG_LAUNCH_APP_LIST)).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag(TAG_LAUNCH_APP_LIST).performScrollToNode(hasTestTag(TAG_LAUNCH_APP_OPTION + SETTINGS))
        compose.onNodeWithTag(TAG_LAUNCH_APP_OPTION + SETTINGS).assert(hasText(label)).performClick()
        compose.waitUntil(5_000) { compose.onAllNodes(hasText(label)).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag(TAG_SAVE).performScrollTo().performClick()
        compose.waitUntil(5_000) { newRepository().list().single().launchPackage == SETTINGS }

        compose.onNodeWithTag(TAG_REPO).performClick()
        compose.waitUntil(5_000) { compose.onAllNodes(hasText(label)).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag(TAG_CHOOSE_LAUNCH_APP).performScrollTo().performClick()
        compose.waitUntil(10_000) {
            compose.onAllNodes(hasText(context.getString(R.string.launch_app_none))).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag(TAG_LAUNCH_APP_NONE).performClick()
        compose.onNodeWithTag(TAG_SAVE).performScrollTo().performClick()
        compose.waitUntil(5_000) { newRepository().list().single().launchPackage == null }
        assertNull(newRepository().list().single().launchPackage)
    }

    @Test
    fun aSuccessfulSyncOfTheRowStartsTheChosenApp() {
        savedRepo(launchPackage = SETTINGS)
        start()

        compose.onNodeWithTag(TAG_SYNC).performClick()
        waitForSuccess()

        compose.waitUntil(10_000) { settingsResumed() }
        assertEquals("# notes\n", File(folder, "README.md").readText())
    }

    @Test
    fun updateAllStartsNoApp() {
        savedRepo(launchPackage = SETTINGS)
        start()

        compose.onNodeWithTag(TAG_SYNC_ALL).performClick()
        waitForText(context.getString(R.string.update_all_summary, 1, 0))

        assertFalse(settingsResumed())
    }

    @Test
    fun anAppNoLongerInstalledLeavesTheSyncSuccessfulAndShowsAMessage() {
        savedRepo(launchPackage = "com.totocastaldi.not.installed")
        start()

        compose.onNodeWithTag(TAG_SYNC).performClick()
        waitForSuccess()

        waitForText(context.getString(R.string.launch_app_failed, "notes"))
        assertTrue(newRepository().list().single().lastSync is SyncResult.Success)
    }

    private fun shell(command: String): String = instrumentation.uiAutomation.executeShellCommand(command).let { fd ->
        ParcelFileDescriptor.AutoCloseInputStream(fd).bufferedReader().use { it.readText() }
    }

    private companion object {
        const val SETTINGS = "com.android.settings"
    }
}
