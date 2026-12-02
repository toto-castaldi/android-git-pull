package com.totocastaldi.android.gitpull.repo

import org.junit.Assert.assertEquals
import org.junit.Test

class FolderPathsTest {
    private val root = "/storage/emulated/0"
    private val authority = FolderPaths.EXTERNAL_STORAGE_AUTHORITY

    @Test
    fun primaryTreeBecomesAPath() {
        assertEquals(
            FolderChoice.Path("$root/Documents/notes"),
            FolderPaths.fromTree(authority, "primary:Documents/notes", root)
        )
        assertEquals(FolderChoice.Path("$root/Notes"), FolderPaths.fromTree(authority, "primary:Notes/", "$root/"))
        assertEquals(FolderChoice.Path(root), FolderPaths.fromTree(authority, "primary:", root))
    }

    @Test
    fun otherVolumesAndProvidersAreRefused() {
        assertEquals(FolderChoice.NotPrimaryStorage, FolderPaths.fromTree(authority, "1A2B-3C4D:notes", root))
        assertEquals(
            FolderChoice.NotPrimaryStorage,
            FolderPaths.fromTree("com.google.android.apps.docs", "primary:x", root)
        )
        assertEquals(FolderChoice.NotPrimaryStorage, FolderPaths.fromTree(null, null, root))
    }

    @Test
    fun appPrivateFoldersAreRefused() {
        assertEquals(FolderChoice.AppPrivateFolder, FolderPaths.fromTree(authority, "primary:Android/data/x", root))
        assertEquals(FolderChoice.AppPrivateFolder, FolderPaths.fromTree(authority, "primary:Android/obb", root))
        assertEquals(
            FolderChoice.Path("$root/Android/media"),
            FolderPaths.fromTree(authority, "primary:Android/media", root)
        )
    }
}
