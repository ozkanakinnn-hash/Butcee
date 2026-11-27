package com.example.util

import com.example.data.model.MemoryItem
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class MemorySessionGroup(
    val id: String,
    val title: String,
    val subtitle: String,
    val items: List<MemoryItem>,
    val bestCount: Int,
    val blurryCount: Int,
    val duplicateCount: Int
)

object GalleryIntelligenceUtils {

    private fun timestampMs(item: MemoryItem): Long =
        item.createdAt?.toDate()?.time ?: item.updatedAt?.toDate()?.time ?: 0L

    /**
     * Finds near-duplicate memory items by SHA-256 hash or matching file name + byte size,
     * keeping the best/earliest item and returning IDs of duplicate candidates.
     * Strictly privacy-preserving (no face recognition or biometric analysis).
     */
    fun findDuplicateCandidateIds(items: List<MemoryItem>): Set<String> {
        if (items.size <= 1) return emptySet()
        val ordered = items.sortedWith(
            compareByDescending<MemoryItem> { it.bestShotFlag }
                .thenByDescending { it.organizerApproved }
                .thenBy { timestampMs(it) }
                .thenBy { it.id }
        )
        val seenHashes = mutableSetOf<String>()
        val seenFileKeys = mutableSetOf<String>()
        val duplicates = mutableSetOf<String>()

        for (item in ordered) {
            val hash = item.sha256Hash?.trim()?.takeIf { it.isNotEmpty() }
            val fileKey = "${item.fileName.trim().lowercase(Locale.US)}:${item.fileSizeBytes}"
            val isDupHash = hash != null && !seenHashes.add(hash)
            val isDupFile = item.fileSizeBytes > 0L && !seenFileKeys.add(fileKey)
            if (isDupHash || isDupFile) {
                duplicates.add(item.id)
            }
        }
        return duplicates
    }

    /**
     * Groups gallery items chronologically into temporal event moments (default 30 min gap).
     */
    fun groupMemoriesIntoSessions(
        items: List<MemoryItem>,
        maxGapMinutes: Long = 30L
    ): List<MemorySessionGroup> {
        if (items.isEmpty()) return emptyList()
        val duplicateIds = findDuplicateCandidateIds(items)
        val gapMs = maxGapMinutes.coerceAtLeast(5L) * 60_000L

        val withTime = items.filter { timestampMs(it) > 0L }.sortedBy { timestampMs(it) }
        val withoutTime = items.filter { timestampMs(it) <= 0L }

        val buckets = mutableListOf<MutableList<MemoryItem>>()
        for (item in withTime) {
            val ts = timestampMs(item)
            val lastBucket = buckets.lastOrNull()
            val lastTs = lastBucket?.lastOrNull()?.let { timestampMs(it) } ?: 0L
            if (lastBucket == null || (ts - lastTs) > gapMs) {
                buckets.add(mutableListOf(item))
            } else {
                lastBucket.add(item)
            }
        }
        if (withoutTime.isNotEmpty()) {
            buckets.add(withoutTime.toMutableList())
        }

        val timeFmt = SimpleDateFormat("HH:mm", Locale("tr", "TR"))
        val dayFmt = SimpleDateFormat("dd MMM", Locale("tr", "TR"))

        return buckets.mapIndexed { idx, bucket ->
            val firstMs = bucket.firstOrNull()?.let { timestampMs(it) } ?: 0L
            val lastMs = bucket.lastOrNull()?.let { timestampMs(it) } ?: 0L
            val title = if (firstMs > 0L) {
                val startStr = timeFmt.format(Date(firstMs))
                val endStr = timeFmt.format(Date(lastMs))
                val dayStr = dayFmt.format(Date(firstMs))
                if (startStr == endStr) "$dayStr • $startStr Anları" else "$dayStr • $startStr – $endStr"
            } else {
                "Genel Anı Akışı"
            }
            val topCat = bucket.map { it.aiCategory }
                .filter { it != "Genel" }
                .groupingBy { it }
                .eachCount()
                .maxByOrNull { it.value }
                ?.key
            val photoCount = bucket.count { it.mediaType == "PHOTO" }
            val videoCount = bucket.count { it.mediaType == "VIDEO" }
            val bestCount = bucket.count { it.bestShotFlag }
            val blurryCount = bucket.count { it.blurryFlag }
            val dupCount = bucket.count { it.id in duplicateIds }
            val subtitle = buildString {
                append("$photoCount fotoğraf")
                if (videoCount > 0) append(", $videoCount video")
                if (topCat != null) append(" • $topCat")
                if (bestCount > 0) append(" • $bestCount öne çıkan")
            }
            MemorySessionGroup(
                id = "session_$idx",
                title = title,
                subtitle = subtitle,
                items = bucket,
                bestCount = bestCount,
                blurryCount = blurryCount,
                duplicateCount = dupCount
            )
        }.reversed()
    }

    /**
     * Selects crisp, high-value photos for dynamic AI video creation, excluding blurry & duplicate frames.
     */
    fun selectDynamicVideoCandidates(
        items: List<MemoryItem>,
        maxPhotos: Int = 12
    ): List<MemoryItem> {
        val photos = items.filter { it.mediaType == "PHOTO" }
        if (photos.isEmpty()) return emptyList()
        val duplicateIds = findDuplicateCandidateIds(photos)
        val nonDuplicate = photos.filterNot { it.id in duplicateIds }.ifEmpty { photos }
        val nonBlurry = nonDuplicate.filterNot { it.blurryFlag }.ifEmpty { nonDuplicate }
        return nonBlurry
            .sortedWith(
                compareByDescending<MemoryItem> { it.bestShotFlag }
                    .thenByDescending { it.organizerApproved }
                    .thenBy { timestampMs(it) }
                    .thenBy { it.id }
            )
            .take(maxPhotos.coerceIn(1, 20))
    }
}
