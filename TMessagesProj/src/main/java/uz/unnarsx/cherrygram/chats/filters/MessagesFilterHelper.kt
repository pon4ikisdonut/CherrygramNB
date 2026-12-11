/**
 * This is the source code of Cherrygram for Android.
 * It is licensed under GNU GPL v. 2 or later.
 * You should have received a copy of the license in this archive (see LICENSE).
 * Please, be respectful and credit the original author if you use this code.
 *
 * Copyright github.com/arsLan4k1390, 2022-2026.
 */

package uz.unnarsx.cherrygram.chats.filters

import org.telegram.messenger.MessageObject
import org.telegram.tgnet.TLRPC
import uz.unnarsx.cherrygram.core.configs.CherrygramNBConfig

object MessagesFilterHelper {

    @JvmStatic
    fun isFiltered(messageObject: MessageObject?): Boolean {
        if (messageObject == null) return false
        return messageObject.shouldBlockMessage()
    }

    @Volatile
    private var cachedRegexPattern: String? = null
    @Volatile
    private var cachedRegex: Regex? = null

    private fun getCompiledRegex(pattern: String): Regex? {
        if (cachedRegexPattern == pattern) {
            return cachedRegex
        }
        return try {
            val compiled = Regex(pattern, RegexOption.IGNORE_CASE)
            cachedRegexPattern = pattern
            cachedRegex = compiled
            compiled
        } catch (_: Exception) {
            cachedRegexPattern = pattern
            cachedRegex = null
            null
        }
    }

    @JvmStatic
    fun addSpoilerEntities(messageObject: MessageObject): ArrayList<TLRPC.MessageEntity>? {
        return addSpoilerEntities(messageObject, messageObject.messageOwner.entities, messageObject.messageText)
    }

    @JvmStatic
    fun addSpoilerEntities(
        messageObject: MessageObject,
        original: ArrayList<TLRPC.MessageEntity>?
    ): ArrayList<TLRPC.MessageEntity>? {
        return addSpoilerEntities(messageObject, original, messageObject.messageText)
    }

    @JvmStatic
    fun addSpoilerEntities(
        messageObject: MessageObject,
        original: ArrayList<TLRPC.MessageEntity>?,
        text: CharSequence?
    ): ArrayList<TLRPC.MessageEntity>? {
        if (CherrygramNBConfig.shouldHideUnderSpoiler(messageObject)) {
            val entities = if (original != null) ArrayList(original) else ArrayList<TLRPC.MessageEntity>()
            val textLen = text?.length ?: messageObject.messageText?.length ?: 0
            if (textLen > 0) {
                val spoiler = TLRPC.TL_messageEntitySpoiler()
                spoiler.offset = 0
                spoiler.length = textLen
                entities.add(spoiler)
            }
            return entities
        }
        if (original == null || text == null || !HiddenUsers.enabled()) return original
        var augmented: ArrayList<TLRPC.MessageEntity>? = null
        for (entity in original) {
            if (entity.offset >= 0 && entity.length > 0 && entity.offset <= text.length - entity.length &&
                HiddenUsers.mentionMode(messageObject.currentAccount, entity, text) != HiddenUsers.VISIBLE) {
                if (augmented == null) augmented = ArrayList(original)
                augmented.add(TLRPC.TL_messageEntitySpoiler().apply {
                    offset = entity.offset
                    length = entity.length
                })
            }
        }
        return augmented ?: original
    }

    @JvmStatic
    fun addSpoilerEntities(originalText: String?): String? {
        return originalText
    }

    @JvmStatic
    fun spoilerText(messageObject: MessageObject?, text: String?): String? {
        return text
    }

    @JvmStatic
    fun shouldBlockMessage(messageObject: MessageObject?): Boolean {
        if (messageObject == null) return false
        if (CherrygramNBConfig.regexFiltersEnabled) {
            val pattern = CherrygramNBConfig.regexFilterPatterns
            if (!pattern.isNullOrEmpty()) {
                val regex = getCompiledRegex(pattern)
                if (regex != null) {
                    val text = messageObject.messageText?.toString() ?: messageObject.caption?.toString() ?: ""
                    if (text.isNotEmpty() && regex.containsMatchIn(text)) {
                        return true
                    }
                }
            }
        }
        return false
    }

    /** Exclusions start */
    @JvmStatic
    fun getExcludedList(): String {
        return "excluded_for_filters"
    }

    @JvmStatic
    fun getExcludedChatsCount(): Int {
        return 0
    }

    @JvmStatic
    fun saveArrayList(list: ArrayList<String>, key: String) {

    }

    @JvmStatic
    fun getArrayList(key: String): ArrayList<String> {
        return arrayListOf()
    }
    /** Exclusions finish */

}