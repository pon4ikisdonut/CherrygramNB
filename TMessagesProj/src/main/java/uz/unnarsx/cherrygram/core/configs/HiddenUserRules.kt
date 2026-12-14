package uz.unnarsx.cherrygram.core.configs

import uz.unnarsx.cherrygram.chats.filters.HiddenUsers

/** An immutable snapshot of the two local ID lists. No preferences are read during drawing. */
internal class HiddenUserRules(spoilerIds: String, hiddenIds: String) {
    private val partial = parse(spoilerIds)
    private val full = parse(hiddenIds)
    val hasFull = full.isNotEmpty()
    val hasAny = hasFull || partial.isNotEmpty()

    fun mode(userId: Long): Int = when {
        userId <= 0L || !hasAny -> HiddenUsers.VISIBLE
        hasFull && full.binarySearch(userId) >= 0 -> HiddenUsers.HIDDEN
        partial.binarySearch(userId) >= 0 -> HiddenUsers.SPOILER
        else -> HiddenUsers.VISIBLE
    }

    companion object {
        private val separators = Regex("[,;\\s]+")

        private fun ids(raw: String) = raw.splitToSequence(separators)
            .mapNotNull { it.toLongOrNull() }
            .filter { it > 0L }

        private fun parse(raw: String): LongArray {
            if (raw.isBlank()) return longArrayOf()
            return ids(raw).toList().toLongArray().apply { sort() }
        }

        fun updated(raw: String, userId: Long, include: Boolean): String {
            val result = ids(raw).toMutableSet()
            if (include) result.add(userId) else result.remove(userId)
            return result.joinToString(", ")
        }
    }
}
