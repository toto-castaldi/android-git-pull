package com.totocastaldi.android.gitpull.repo

/** Result of turning a folder chosen with the system picker into a path (ADR-001). */
sealed interface FolderChoice {
    data class Path(val path: String) : FolderChoice

    /** A tree of another volume or provider: JGit needs a file path of the primary shared storage. */
    data object NotPrimaryStorage : FolderChoice

    /** `Android/data` and `Android/obb` stay closed even with all files access. */
    data object AppPrivateFolder : FolderChoice
}

/** Conversion of the trees of `ACTION_OPEN_DOCUMENT_TREE` into paths of the shared storage. */
object FolderPaths {
    const val EXTERNAL_STORAGE_AUTHORITY = "com.android.externalstorage.documents"
    private const val PRIMARY = "primary:"

    /**
     * Path of the tree with [treeDocumentId] (`primary:<relative path>`) given by [authority], under
     * [externalRoot] (`Environment.getExternalStorageDirectory()`).
     */
    fun fromTree(authority: String?, treeDocumentId: String?, externalRoot: String): FolderChoice {
        val primary = authority == EXTERNAL_STORAGE_AUTHORITY && treeDocumentId?.startsWith(PRIMARY) == true
        val relative = treeDocumentId.orEmpty().removePrefix(PRIMARY).trim('/')
        val root = externalRoot.trimEnd('/')
        return when {
            !primary -> FolderChoice.NotPrimaryStorage
            isAppPrivate(relative) -> FolderChoice.AppPrivateFolder
            relative.isEmpty() -> FolderChoice.Path(root)
            else -> FolderChoice.Path("$root/$relative")
        }
    }

    private fun isAppPrivate(relative: String): Boolean {
        val top = relative.split('/')
        return top.size >= 2 && top[0].equals("Android", ignoreCase = true) &&
            top[1].lowercase() in APP_PRIVATE
    }

    private val APP_PRIVATE = setOf("data", "obb")
}
