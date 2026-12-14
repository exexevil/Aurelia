package com.example.data

import android.net.Uri
import android.os.Build
import com.example.model.AudioTrack
import com.example.model.FolderSourceType
import com.example.model.ManagedFolder
import com.example.model.TrackSourceType
import kotlin.math.abs

/**
 * Normalizes Android MediaStore relative/legacy paths and SAF document tree IDs into a
 * unified canonical path hierarchy (e.g. `"primary:music/english"`) so nested parent/child
 * checks never suffer from simple folder-name collisions.
 */
object FolderPathNormalizer {

    /**
     * Converts a SAF tree document ID (e.g. `"primary:Music/English"`, `"1234-5678:Songs"`)
     * or authority+docId into a stable canonical lowercase folder key.
     */
    fun canonicalKeyFromDocumentId(authority: String?, documentId: String): String {
        val colonIdx = documentId.indexOf(':')
        if (colonIdx > 0) {
            val volume = documentId.substring(0, colonIdx).trim().lowercase()
            val rawRel = documentId.substring(colonIdx + 1)
                .replace('\\', '/')
                .trim('/')
                .lowercase()
            return if (rawRel.isEmpty()) "$volume:" else "$volume:$rawRel"
        }
        val cleanAuth = (authority ?: "external").trim().lowercase()
        val cleanDoc = documentId.replace('\\', '/').trim('/').lowercase()
        return "doc:$cleanAuth:$cleanDoc"
    }

    /**
     * Converts MediaStore volumeName + relativePath (Q+) or legacy DATA directory (< Q)
     * into the exact same canonical folder key space as [canonicalKeyFromDocumentId].
     */
    fun canonicalKeyFromMediaStore(
        volumeName: String?,
        relativePath: String?,
        legacyDataDir: String?,
    ): String {
        if (!relativePath.isNullOrBlank() || Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val mappedVolume = when (val vol = volumeName?.trim()?.lowercase()) {
                null, "", "external", "external_primary" -> "primary"
                else -> vol
            }
            val cleanRel = relativePath.orEmpty()
                .replace('\\', '/')
                .trim('/')
                .lowercase()
            return if (cleanRel.isEmpty()) "$mappedVolume:" else "$mappedVolume:$cleanRel"
        }

        val dir = legacyDataDir.orEmpty().replace('\\', '/').trimEnd('/')
        if (dir.startsWith("/storage/emulated/", ignoreCase = true)) {
            val rest = dir.substringAfter("/storage/emulated/").substringAfter('/', "")
            return if (rest.isEmpty()) "primary:" else "primary:${rest.lowercase()}"
        }
        if (dir.startsWith("/storage/", ignoreCase = true)) {
            val withoutPrefix = dir.removePrefix("/storage/").removePrefix("/STORAGE/")
            val vol = withoutPrefix.substringBefore('/').lowercase()
            val rest = withoutPrefix.substringAfter('/', "").lowercase()
            if (vol.isNotEmpty()) {
                return if (rest.isEmpty()) "$vol:" else "$vol:$rest"
            }
        }
        val fallback = dir.trim('/').lowercase()
        return if (fallback.isEmpty()) "primary:" else "primary:$fallback"
    }

    /**
     * Formats a human-readable folder display name from a canonical key or raw path.
     */
    fun displayNameFromPath(relativeOrDocPath: String): String {
        val afterColon = relativeOrDocPath.substringAfter(':', relativeOrDocPath).trim('/')
        if (afterColon.isEmpty()) return "Internal Storage"
        return afterColon.substringAfterLast('/').ifEmpty { "Music" }
    }

    /**
     * Formats a user-friendly location subtitle (e.g. `"Internal Storage / Music / English"`).
     */
    fun locationLabelFromKey(folderKey: String, rawRelativePath: String? = null): String {
        if (folderKey.startsWith("doc:")) {
            val pathPart = folderKey.removePrefix("doc:").substringAfter(':', "")
            return if (pathPart.isEmpty()) "External Storage" else pathPart.replace("/", " / ")
        }
        val volume = folderKey.substringBefore(':', "primary")
        val storageName = if (volume == "primary") "Internal Storage" else "Storage ($volume)"
        val rel = rawRelativePath?.trim('/')?.takeIf { it.isNotEmpty() }
            ?: folderKey.substringAfter(':', "").trim('/')
        return if (rel.isEmpty()) storageName else "$storageName / ${rel.replace("/", " / ")}"
    }

    /**
     * Returns true if [candidateKey] is identical to [parentKey] or strictly inside [parentKey]'s
     * directory subtree. Ensures `"primary:music"` NEVER matches `"primary:music_videos"` or
     * `"primary:download/music"`.
     */
    fun isSameOrDescendant(parentKey: String, candidateKey: String): Boolean {
        if (parentKey == candidateKey) return true
        if (parentKey.endsWith(':')) {
            // Root volume e.g. "primary:" matches "primary:music"
            return candidateKey.startsWith(parentKey)
        }
        if (parentKey.startsWith("doc:")) {
            return candidateKey.startsWith("$parentKey/")
        }
        return candidateKey.startsWith("$parentKey/")
    }

    /**
     * Computes a stable file fingerprint used to deduplicate identical physical audio files
     * discovered through both MediaStore and SAF (`ACTION_OPEN_DOCUMENT_TREE`).
     */
    fun buildFileFingerprint(
        folderKey: String,
        fileNameOrTitle: String,
        sizeBytes: Long,
    ): String {
        val cleanName = fileNameOrTitle.trim().lowercase()
        return "$folderKey/$cleanName/$sizeBytes"
    }

    /**
     * Generates a deterministic, strictly positive 63-bit ID outside normal sequential MediaStore
     * row IDs so SAF-only tracks work seamlessly with Favorites, Playlists, and Media3 mediaIds.
     */
    fun deterministicSafTrackId(documentUri: Uri, canonicalFileKey: String): Long =
        deterministicSafTrackId(documentUri.toString(), canonicalFileKey)

    fun deterministicSafTrackId(documentUriString: String, canonicalFileKey: String): Long {
        val seed = "$canonicalFileKey|$documentUriString"
        var h1 = -0x340d631b7bdddcdbL
        for (ch in seed) {
            h1 = (h1 xor ch.code.toLong()) * 1099511628211L
        }
        val positive56Bit = abs(h1 and 0x00FF_FFFF_FFFF_FFFFL)
        return 1_000_000_000_000L + positive56Bit
    }
}

/**
 * Pure-Kotlin representation of a track's visibility metadata so [FolderVisibilityEngine]
 * rules can also be verified directly in pure JVM unit tests without mocking `android.net.Uri`.
 */
data class TrackVisibilityDescriptor(
    val id: Long,
    val folderKey: String,
    val displayName: String,
    val sizeBytes: Long,
    val fileFingerprint: String = FolderPathNormalizer.buildFileFingerprint(folderKey, displayName, sizeBytes),
    val sourceType: TrackSourceType = TrackSourceType.MEDIA_STORE,
)

/**
 * Pure Kotlin visibility & deduplication engine for Aurelia's Music Library.
 *
 * Rules:
 * 1. Individually hidden tracks ([hiddenTrackIds]) are ALWAYS excluded from normal browsing,
 *    even when their parent folder is ON or toggled from OFF -> ON.
 * 2. Duplicate physical tracks (discovered via both MediaStore and SAF) resolve to a single
 *    entry, preferring MediaStore metadata/albumId when available.
 * 3. Nested folder visibility uses **Most-Specific Registered Folder Wins**:
 *    - If a track's folder matches an independently registered child folder, that child folder's
 *      ON/OFF toggle governs it directly (no contradictory UI switch state).
 *    - Otherwise, the nearest registered ancestor folder governs it; if that parent is OFF,
 *      all unregistered descendants are hidden cleanly.
 *    - If a SAF folder's permission was revoked, tracks sourced exclusively from that SAF tree
 *      cannot be read and are treated as unavailable until re-granted.
 */
object FolderVisibilityEngine {

    fun filterVisibleTracks(
        allTracks: List<AudioTrack>,
        managedFolders: List<ManagedFolder>,
        hiddenTrackIds: Set<Long>,
        excludedMediaStoreKeys: Set<String> = emptySet(),
    ): List<AudioTrack> {
        if (allTracks.isEmpty()) return emptyList()

        val sortedFolders = managedFolders.sortedByDescending { it.folderKey.length }
        val folderByKey = HashMap<String, ManagedFolder>(managedFolders.size)
        managedFolders.forEach { folderByKey[it.folderKey] = it }

        val dedupSeenFingerprints = HashSet<String>(allTracks.size)
        val dedupSeenIds = HashSet<Long>(allTracks.size)

        // Prefer MediaStore entries first when deduplicating same physical file discovered by both sources
        val orderedTracks = if (allTracks.any { it.sourceType == TrackSourceType.DOCUMENT_TREE }) {
            allTracks.sortedBy { if (it.sourceType == TrackSourceType.MEDIA_STORE) 0 else 1 }
        } else {
            allTracks
        }

        val visible = ArrayList<AudioTrack>(allTracks.size)
        for (track in orderedTracks) {
            val fingerprint = track.fileFingerprint.ifEmpty {
                FolderPathNormalizer.buildFileFingerprint(
                    track.folderKey,
                    track.displayName.ifEmpty { track.title },
                    track.sizeBytes
                )
            }
            if (isTrackVisible(
                    trackId = track.id,
                    folderKey = track.folderKey,
                    fingerprint = fingerprint,
                    sourceType = track.sourceType,
                    sortedFoldersDesc = sortedFolders,
                    folderByKey = folderByKey,
                    hiddenTrackIds = hiddenTrackIds,
                    excludedMediaStoreKeys = excludedMediaStoreKeys,
                    dedupSeenIds = dedupSeenIds,
                    dedupSeenFingerprints = dedupSeenFingerprints,
                )
            ) {
                visible.add(track)
            }
        }
        return visible
    }

    fun filterVisibleDescriptors(
        allTracks: List<TrackVisibilityDescriptor>,
        managedFolders: List<ManagedFolder>,
        hiddenTrackIds: Set<Long>,
        excludedMediaStoreKeys: Set<String> = emptySet(),
    ): List<TrackVisibilityDescriptor> {
        if (allTracks.isEmpty()) return emptyList()

        val sortedFolders = managedFolders.sortedByDescending { it.folderKey.length }
        val folderByKey = HashMap<String, ManagedFolder>(managedFolders.size)
        managedFolders.forEach { folderByKey[it.folderKey] = it }

        val dedupSeenFingerprints = HashSet<String>(allTracks.size)
        val dedupSeenIds = HashSet<Long>(allTracks.size)

        val orderedTracks = if (allTracks.any { it.sourceType == TrackSourceType.DOCUMENT_TREE }) {
            allTracks.sortedBy { if (it.sourceType == TrackSourceType.MEDIA_STORE) 0 else 1 }
        } else {
            allTracks
        }

        val visible = ArrayList<TrackVisibilityDescriptor>(allTracks.size)
        for (track in orderedTracks) {
            val fingerprint = track.fileFingerprint.ifEmpty {
                FolderPathNormalizer.buildFileFingerprint(track.folderKey, track.displayName, track.sizeBytes)
            }
            if (isTrackVisible(
                    trackId = track.id,
                    folderKey = track.folderKey,
                    fingerprint = fingerprint,
                    sourceType = track.sourceType,
                    sortedFoldersDesc = sortedFolders,
                    folderByKey = folderByKey,
                    hiddenTrackIds = hiddenTrackIds,
                    excludedMediaStoreKeys = excludedMediaStoreKeys,
                    dedupSeenIds = dedupSeenIds,
                    dedupSeenFingerprints = dedupSeenFingerprints,
                )
            ) {
                visible.add(track)
            }
        }
        return visible
    }

    private fun isTrackVisible(
        trackId: Long,
        folderKey: String,
        fingerprint: String,
        sourceType: TrackSourceType,
        sortedFoldersDesc: List<ManagedFolder>,
        folderByKey: Map<String, ManagedFolder>,
        hiddenTrackIds: Set<Long>,
        excludedMediaStoreKeys: Set<String>,
        dedupSeenIds: MutableSet<Long>,
        dedupSeenFingerprints: MutableSet<String>,
    ): Boolean {
        if (!dedupSeenIds.add(trackId)) return false
        if (hiddenTrackIds.contains(trackId)) return false
        if (!dedupSeenFingerprints.add(fingerprint)) return false

        val governing = findGoverningFolder(folderKey, sortedFoldersDesc, folderByKey)
        if (governing != null) {
            if (!governing.isEnabled) return false
            if (sourceType == TrackSourceType.DOCUMENT_TREE && !governing.hasValidPermission) {
                return false
            }
        } else {
            val isExcludedByRemoval = excludedMediaStoreKeys.any { excluded ->
                FolderPathNormalizer.isSameOrDescendant(excluded, folderKey)
            }
            if (isExcludedByRemoval) return false
        }
        return true
    }

    fun findGoverningFolder(
        trackFolderKey: String,
        sortedFoldersDesc: List<ManagedFolder>,
        folderByKey: Map<String, ManagedFolder>? = null,
    ): ManagedFolder? {
        folderByKey?.get(trackFolderKey)?.let { return it }
        return sortedFoldersDesc.firstOrNull { folder ->
            FolderPathNormalizer.isSameOrDescendant(folder.folderKey, trackFolderKey)
        }
    }

    /**
     * Checks whether [candidate] is a registered descendant of any other registered folder,
     * useful for displaying clean parent/subfolder hints in the Manage Folders UI.
     */
    fun findNearestRegisteredParent(
        candidate: ManagedFolder,
        allFolders: List<ManagedFolder>,
    ): ManagedFolder? {
        return allFolders
            .asSequence()
            .filter { it.folderKey != candidate.folderKey && it.folderKey.length < candidate.folderKey.length }
            .filter { FolderPathNormalizer.isSameOrDescendant(it.folderKey, candidate.folderKey) }
            .maxByOrNull { it.folderKey.length }
    }

    /**
     * Counts how many deduplicated, non-hidden tracks belong directly or via unregistered
     * subfolders to each managed folder.
     */
    fun computeFolderTrackCounts(
        allTracks: List<AudioTrack>,
        managedFolders: List<ManagedFolder>,
    ): Map<String, Int> {
        if (managedFolders.isEmpty() || allTracks.isEmpty()) return emptyMap()
        val sortedFolders = managedFolders.sortedByDescending { it.folderKey.length }
        val folderByKey = managedFolders.associateBy { it.folderKey }
        val counts = HashMap<String, Int>(managedFolders.size)
        val seenFingerprints = HashSet<String>(allTracks.size)

        val orderedTracks = allTracks.sortedBy { if (it.sourceType == TrackSourceType.MEDIA_STORE) 0 else 1 }
        for (track in orderedTracks) {
            val fp = track.fileFingerprint.ifEmpty {
                FolderPathNormalizer.buildFileFingerprint(
                    track.folderKey,
                    track.displayName.ifEmpty { track.title },
                    track.sizeBytes
                )
            }
            if (!seenFingerprints.add(fp)) continue

            val directOrAncestor = findGoverningFolder(track.folderKey, sortedFolders, folderByKey)
            if (directOrAncestor != null) {
                counts[directOrAncestor.folderKey] = (counts[directOrAncestor.folderKey] ?: 0) + 1
            }
        }
        return counts
    }
}
