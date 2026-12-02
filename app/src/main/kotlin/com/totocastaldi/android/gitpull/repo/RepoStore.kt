package com.totocastaldi.android.gitpull.repo

import java.io.File
import java.io.FileOutputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Content of the configuration file; [version] allows later changes of the format. */
@Serializable
data class RepoConfigFile(val version: Int = CURRENT_VERSION, val repos: List<RepoConfig> = emptyList()) {
    companion object {
        const val CURRENT_VERSION = 1
    }
}

/** JSON form of the configuration, without I/O. */
object RepoConfigCodec {
    private val json = Json {
        ignoreUnknownKeys = true
        prettyPrint = true
        encodeDefaults = true
    }

    fun encode(repos: List<RepoConfig>): String = json.encodeToString(RepoConfigFile(repos = repos))

    fun decode(text: String): List<RepoConfig> = json.decodeFromString<RepoConfigFile>(text).repos
}

/**
 * The list of repositories in a JSON file of the private storage of the app ([file], normally
 * `filesDir/repos.json`), excluded from backups. Writes are atomic: a temporary file is synced and then
 * moved over the old one, so a crash leaves either the old or the new list.
 */
class RepoStore(private val file: File) : RepoPersistence {
    override fun load(): List<RepoConfig> = if (file.exists()) RepoConfigCodec.decode(file.readText()) else emptyList()

    override fun save(repos: List<RepoConfig>) {
        file.parentFile?.mkdirs()
        val temp = File(file.parentFile, "${file.name}.tmp")
        FileOutputStream(temp).use { out ->
            out.write(RepoConfigCodec.encode(repos).toByteArray(Charsets.UTF_8))
            out.fd.sync()
        }
        Files.move(temp.toPath(), file.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
    }
}
