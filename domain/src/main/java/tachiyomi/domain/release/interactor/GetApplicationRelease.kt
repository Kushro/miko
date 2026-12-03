package tachiyomi.domain.release.interactor

import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.PreferenceStore
import tachiyomi.domain.release.model.Release
import tachiyomi.domain.release.service.ReleaseService
import java.time.Instant
import java.time.temporal.ChronoUnit

class GetApplicationRelease(
    private val service: ReleaseService,
    private val preferenceStore: PreferenceStore,
) {

    private val lastChecked: Preference<Long> by lazy {
        preferenceStore.getLong(Preference.appStateKey("last_app_check"), 0)
    }

    suspend fun await(arguments: Arguments): Result {
        val now = Instant.now()

        // Limit checks to once every 3 days at most
        val nextCheckTime = Instant.ofEpochMilli(lastChecked.get()).plus(2, ChronoUnit.DAYS)
        if (!arguments.forceCheck && now.isBefore(nextCheckTime)) {
            return Result.NoNewUpdate
        }

        // KMK -->
        val releases = service.releaseNotes(arguments)
            .filter {
                !it.preRelease &&
                    isNewVersion(
                        arguments.isPreview,
                        arguments.commitCount,
                        arguments.versionName,
                        it.version,
                    )
            }

        val latest = releases.getLatest() ?: return Result.NoNewUpdate
        // KMK <--

        lastChecked.set(now.toEpochMilli())

        // Check if latest version is different from current version
        val isNewVersion = isNewVersion(
            isPreview = arguments.isPreview,
            commitCount = arguments.commitCount,
            versionName = arguments.versionName,
            versionTag = latest.version,
        )
        return when {
            isNewVersion -> Result.NewUpdate(latest)
            else -> Result.NoNewUpdate
        }
    }

    // KMK -->
    suspend fun awaitReleaseNotes(arguments: Arguments): Result {
        val releases = service.releaseNotes(arguments)
            .filter { !it.preRelease }

        val latest = releases.getLatest() ?: return Result.NoNewUpdate
        return Result.NewUpdate(latest)
    }
    // KMK <--

    /**
     * [isPreview] is if current version is Preview (beta) build
     *
     * [versionTag] is the version of new release
     *
     * Release (stable) version will compare with current's [versionName] ("v0.1.2")
     *
     * Preview (beta) version will compare with current's [commitCount] ("r1234")
     */
    private fun isNewVersion(
        isPreview: Boolean,
        commitCount: Int,
        versionName: String,
        versionTag: String,
    ): Boolean {
        // Removes prefixes like "r" or "v"
        val newVersion = versionTag.replace("[^\\d.]".toRegex(), "")
        // MIKO --> R0.5 (C3-12): Miko tags every release "v1.2.0", also when peeking into preview,
        // and "1.2.0".toInt() threw `For input string: "1.2.0"`. Dotted or unparsable tags are
        // compared as versions, never with toInt(); stable tags too, so "1.2" vs "1.2.0" can't throw.
        if (!isPreview || newVersion.toIntOrNull() == null) {
            return isNewerReleaseVersion(versionTag, versionName)
        }
        // MIKO <--
        return if (isPreview) {
            // MIKO --> Preview builds: based on pre-releases in the "Kushro/miko" repo
            // tagged as something like "r1234"
            // MIKO <--
            newVersion.toInt() > commitCount
        } else {
            // MIKO --> Release builds: based on releases in the "Kushro/miko" repo
            // tagged as something like "v0.1.2"
            // MIKO <--
            val oldVersion = versionName.replace("[^\\d.]".toRegex(), "")

            val newSemVer = newVersion.split(".").map { it.toInt() }
            val oldSemVer = oldVersion.split(".").map { it.toInt() }

            oldSemVer.mapIndexed { index, i ->
                if (newSemVer[index] > i) {
                    return true
                }
                if (newSemVer[index] < i) return false
            }

            false
        }
    }

    data class Arguments(
        val isFoss: Boolean,
        /** If current version is Preview (beta) build */
        val isPreview: Boolean,
        /** Commit count of current version */
        val commitCount: Int,
        /** Current version name, could be version tag (v0.1.2) or commit count (r1234) */
        val versionName: String,
        /** Repository name */
        val repository: String,
        /** Force check for new update */
        val forceCheck: Boolean = false,
    )

    sealed interface Result {
        data class NewUpdate(val release: Release) : Result
        data object NoNewUpdate : Result
        data object OsTooOld : Result
    }
}

// KMK --.
internal fun List<Release>.getLatest(): Release? {
    return firstOrNull()
        ?.copy(
            info = joinToString("\r-----\r") {
                "## ${it.version}\r\r" +
                    it.info
            },
        )
}
// KMK <--

// MIKO --> R0.5 (C3-12): compares release tags such as "v1.2.0" with the running version name.
// "1.2" vs "1.2.0" or an empty part no longer throws: missing parts count as 0 and a tag that is
// not made of numbers is never "newer". Public so the About screen can decide whether to show
// "What's coming" without touching the last-check timestamp.
fun isNewerReleaseVersion(versionTag: String, currentVersionName: String): Boolean {
    val newParts = versionTag.replace("[^\\d.]".toRegex(), "").split(".").map { it.toIntOrNull() ?: return false }
    val oldParts = currentVersionName.replace("[^\\d.]".toRegex(), "").split(".").map { it.toIntOrNull() ?: 0 }
    for (index in 0 until maxOf(newParts.size, oldParts.size)) {
        val newPart = newParts.getOrElse(index) { 0 }
        val oldPart = oldParts.getOrElse(index) { 0 }
        if (newPart != oldPart) return newPart > oldPart
    }
    return false
}
// MIKO <--
