package uz.unnarsx.cherrygram.core.configs

import android.app.Activity
import android.content.SharedPreferences
import org.telegram.messenger.ApplicationLoader
import uz.unnarsx.cherrygram.chats.filters.HiddenUsers
import uz.unnarsx.cherrygram.preferences.boolean
import uz.unnarsx.cherrygram.preferences.int
import uz.unnarsx.cherrygram.preferences.string

object CherrygramNBConfig {

    private val sharedPreferences: SharedPreferences = ApplicationLoader.applicationContext.getSharedPreferences("cherrygramnb_config", Activity.MODE_PRIVATE)

    // 1. DevTools
    var showRawJson by sharedPreferences.boolean("nb_show_raw_json", true)
    var quickCopyId by sharedPreferences.boolean("nb_quick_copy_id", true)
    var botTokenAuthEnabled by sharedPreferences.boolean("nb_bot_token_auth", true)

    // 2. AntiSpam & Filters
    var regexFiltersEnabled by sharedPreferences.boolean("nb_regex_filters_enabled", false)
    var regexFilterPatterns by sharedPreferences.string("nb_regex_filter_patterns", "(?i)(крипт|сигнал|инвест|casino|казино|1xbet|ставк|giveaway|airdrop)")
    var autoMuteUnknown by sharedPreferences.boolean("nb_auto_mute_unknown", false)

    // 3. Debloat
    var disableStoriesTotal by sharedPreferences.boolean("nb_disable_stories_total", false)
    var hideSponsoredMessages by sharedPreferences.boolean("nb_hide_sponsored_messages", true)
    var minimalAttachMenu by sharedPreferences.boolean("nb_minimal_attach_menu", false)

    // 4. Content & Restrictions
    var bypassCopyProtection by sharedPreferences.boolean("nb_bypass_copy_protection", true)
    var localVoiceTranscription by sharedPreferences.boolean("nb_local_voice_transcription", true)
    var antiDeleteMessages by sharedPreferences.boolean("nb_anti_delete_messages", false)

    // 5. Privacy & Security
    var streamerMode by sharedPreferences.boolean("nb_streamer_mode", false)
    var hiddenChatsEnabled by sharedPreferences.boolean("nb_hidden_chats_enabled", false)
    var hiddenChatsPin by sharedPreferences.string("nb_hidden_chats_pin", "")
    var fakeDeviceModel by sharedPreferences.string("nb_fake_device_model", "")

    @JvmField
    var isHiddenChatsUnlocked = false

    private val hiddenDialogsSet: MutableSet<Long> by lazy {
        val set = mutableSetOf<Long>()
        val saved = sharedPreferences.getString("nb_hidden_dialogs_list", "") ?: ""
        if (saved.isNotEmpty()) {
            saved.split(",").mapNotNull { it.trim().toLongOrNull() }.forEach { set.add(it) }
        }
        set
    }

    @JvmStatic
    fun reloadCaches() {
        hiddenDialogsSet.clear()
        val saved = sharedPreferences.getString("nb_hidden_dialogs_list", "") ?: ""
        if (saved.isNotEmpty()) {
            saved.split(",").mapNotNull { it.trim().toLongOrNull() }.forEach { hiddenDialogsSet.add(it) }
        }
    }

    fun isDialogHidden(dialogId: Long): Boolean {
        return hiddenChatsEnabled && hiddenDialogsSet.contains(dialogId)
    }

    fun toggleDialogHidden(dialogId: Long): Boolean {
        val willHide = !hiddenDialogsSet.contains(dialogId)
        if (willHide) {
            hiddenDialogsSet.add(dialogId)
        } else {
            hiddenDialogsSet.remove(dialogId)
        }
        sharedPreferences.edit().putString("nb_hidden_dialogs_list", hiddenDialogsSet.joinToString(",")).apply()
        return willHide
    }

    init {
        if (sharedPreferences.contains("nb_no_message_bubbles")) {
            sharedPreferences.edit().remove("nb_no_message_bubbles").apply()
        }
    }

    // 6. Interface & Customization
    var alwaysShowFolderTabs by sharedPreferences.boolean("nb_always_show_folder_tabs", true)
    var foldersAtBottom by sharedPreferences.boolean("nb_folders_at_bottom", false)
    var materialYouAccent by sharedPreferences.boolean("nb_material_you_accent", true)
    var customFontPath by sharedPreferences.string("nb_custom_font_path", "")

    // 7. Productivity & Automation
    var cannedResponsesEnabled by sharedPreferences.boolean("nb_canned_responses", false)
    var cannedResponsesData by sharedPreferences.string("nb_canned_responses_data", "Привет!;Буду позже;Договорились!;Супер! 👍")
    var autoResponderEnabled by sharedPreferences.boolean("nb_auto_responder_enabled", false)
    var autoResponderText by sharedPreferences.string("nb_auto_responder_text", "Здравствуйте! Сейчас не могу ответить, напишу позже.")
    var unlimitedAccounts by sharedPreferences.boolean("nb_unlimited_accounts", true)

    // 8. User & Message Hiding
    var hideBlockedUsersSpoilers by sharedPreferences.boolean("nb_hide_blocked_users_spoilers", true)
    var hideUsersByIdSpoilerEnabled by sharedPreferences.boolean("nb_hide_users_by_id_spoiler_enabled", false)
    var hideUsersByIdSpoilerList by sharedPreferences.string("nb_hide_users_by_id_spoiler_list", "")

    var completelyHideUsersEnabled by sharedPreferences.boolean("nb_completely_hide_users_enabled", false)
    var completelyHideUsersList by sharedPreferences.string("nb_completely_hide_users_list", "")

    private fun readHidingRules() = HiddenUserRules(
        if (hideUsersByIdSpoilerEnabled) hideUsersByIdSpoilerList else "",
        if (completelyHideUsersEnabled) completelyHideUsersList else ""
    )

    // Preference access takes a lock. Chat drawing and peer lookups only read this snapshot.
    @Volatile private var hidingRules = readHidingRules()
    private val hidingListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key == null || key.startsWith("nb_hide_users_by_id_") || key.startsWith("nb_completely_hide_users_")) {
            hidingRules = readHidingRules()
        }
    }

    init {
        sharedPreferences.registerOnSharedPreferenceChangeListener(hidingListener)
    }

    @JvmStatic
    fun hidingRulesToken(): Any = hidingRules

    @JvmStatic
    fun hasHiddenUsers(): Boolean = hidingRules.hasAny

    @JvmStatic
    fun hasCompletelyHiddenUsers(): Boolean = hidingRules.hasFull

    @JvmStatic
    fun userHidingMode(userId: Long): Int = hidingRules.mode(userId)

    @JvmStatic
    fun isUserSpoilerHidden(userId: Long) = userHidingMode(userId) == HiddenUsers.SPOILER

    @JvmStatic
    fun isUserCompletelyHidden(userId: Long) = userHidingMode(userId) == HiddenUsers.HIDDEN

    @JvmStatic
    fun setUserHidingMode(userId: Long, mode: Int) {
        if (userId <= 0 || mode !in HiddenUsers.VISIBLE..HiddenUsers.HIDDEN) return
        val partial = mode == HiddenUsers.SPOILER
        val full = mode == HiddenUsers.HIDDEN
        sharedPreferences.edit()
            .putString("nb_hide_users_by_id_spoiler_list", HiddenUserRules.updated(hideUsersByIdSpoilerList, userId, partial))
            .putString("nb_completely_hide_users_list", HiddenUserRules.updated(completelyHideUsersList, userId, full))
            .apply {
                if (partial) putBoolean("nb_hide_users_by_id_spoiler_enabled", true)
                if (full) putBoolean("nb_completely_hide_users_enabled", true)
            }.apply()
    }

    @JvmStatic
    fun isMessageFromBlockedUser(messageObject: org.telegram.messenger.MessageObject?): Boolean {
        if (messageObject == null) return false
        val senderId = messageObject.senderId
        if (senderId == 0L) return false
        val account = messageObject.currentAccount
        val messagesController = org.telegram.messenger.MessagesController.getInstance(account) ?: return false
        return messagesController.blockePeers.indexOfKey(senderId) >= 0
    }

    @JvmStatic
    fun shouldHideUnderSpoiler(messageObject: org.telegram.messenger.MessageObject?): Boolean {
        if (messageObject == null) return false
        val senderId = messageObject.senderId
        if (hideBlockedUsersSpoilers && isMessageFromBlockedUser(messageObject)) {
            return true
        }
        if (isUserSpoilerHidden(senderId)) {
            return true
        }
        return false
    }

    // 9. Profile Music & Track Covers
    const val PROFILE_MUSIC_SOURCE_AUTO = 0
    const val PROFILE_MUSIC_SOURCE_LOCAL_ONLY = 1
    const val PROFILE_MUSIC_SOURCE_ONLINE_FIRST = 2

    const val PROFILE_MUSIC_QUALITY_LOW = 0
    const val PROFILE_MUSIC_QUALITY_MEDIUM = 1
    const val PROFILE_MUSIC_QUALITY_HIGH = 2

    const val PROFILE_MUSIC_SHAPE_SQUARE = 0
    const val PROFILE_MUSIC_SHAPE_ROUNDED = 1
    const val PROFILE_MUSIC_SHAPE_CIRCLE = 2

    var profileMusicShowCover by sharedPreferences.boolean("nb_profile_music_show_cover", true)
    var profileMusicCoverSource by sharedPreferences.int("nb_profile_music_cover_source", PROFILE_MUSIC_SOURCE_AUTO)
    var profileMusicCoverQuality by sharedPreferences.int("nb_profile_music_cover_quality", PROFILE_MUSIC_QUALITY_HIGH)
    var profileMusicCoverSize by sharedPreferences.int("nb_profile_music_cover_size", 48)
    var profileMusicCoverShape by sharedPreferences.int("nb_profile_music_cover_shape", PROFILE_MUSIC_SHAPE_ROUNDED)
    var profileMusicApplyToPlaylists by sharedPreferences.boolean("nb_profile_music_apply_to_playlists", true)
    var profileMusicShowDuration by sharedPreferences.boolean("nb_profile_music_show_duration", true)
    var profileMusicShowProgress by sharedPreferences.boolean("nb_profile_music_show_progress", true)
}
