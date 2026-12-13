/**
 * This is the source code of Cherrygram for Android.
 *
 * We do not and cannot prevent the use of our code,
 * but be respectful and credit the original author.
 *
 * Copyright github.com/arsLan4k1390, 2022-2026.
 *
 * Licensed under the GNU GPL v. 3 or later, with the additional terms
 * in ADDITIONAL_TERMS.md at the root of the repository.
 */

package uz.unnarsx.cherrygram.core.configs.backup

import android.app.Activity
import android.content.ClipboardManager
import android.content.ContentValues
import android.content.Context
import android.content.DialogInterface
import android.content.Intent
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.FileProvider
import androidx.core.content.edit
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import org.json.JSONArray
import org.json.JSONObject
import org.telegram.messenger.AndroidUtilities
import org.telegram.messenger.ApplicationLoader
import org.telegram.messenger.LocaleController.getString
import org.telegram.messenger.R
import org.telegram.ui.ActionBar.AlertDialog
import org.telegram.ui.ActionBar.BaseFragment
import org.telegram.ui.ActionBar.Theme
import org.telegram.ui.Components.BulletinFactory
import org.telegram.ui.LaunchActivity
import uz.unnarsx.cherrygram.core.PermissionsUtils
import uz.unnarsx.cherrygram.core.configs.CherrygramNBConfig
import uz.unnarsx.cherrygram.core.helpers.AppRestartHelper
import uz.unnarsx.cherrygram.core.helpers.CGResourcesHelper
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object BackupHelper {

    const val FILE_TYPE_CG_BACKUP = 1390
    const val BACKUP_EXTENSION = ".cherry"
    const val BACKUP_JSON_EXTENSION = ".json"

    private const val SP_NAME = "mainconfig"
    private const val SP_NB_NAME = "cherrygramnb_config"
    private const val SUFFIX_LONG = "_long"
    private const val SUFFIX_FLOAT = "_float"

    private val BACKUP_KEYS = setOf(
        // General
        "AP_SystemEmoji", "AP_SystemFonts", "AP_Tablet_Mode", "AP_Old_Notification_Icon", "CG_ResidentNotification",
        "CP_HideStories", "CP_ArchiveStoriesFromUsers", "CP_ArchiveStoriesFromChannels", "CP_CustomWallpapers",
        "CP_DisableReactionsOverlay", "CP_DisableReactionAnim", "CP_DisablePremStickAnim",
        "CP_DisablePremStickAutoPlay",

        // Appearance
        "AP_Icon_Replacements1", "AP_OneUI_SwitchStyle", "AP_DisableDividers", "AP_GlareEffect", "AP_CenterTitle",
        "AP_HideSearchField", "AP_IconBasedSplash", "AP_NewProfileDesign", "AP_RoundProfileActions",
        "CP_ForwardMsgDate", "AP_PencilIcon", "CP_ShowSeconds", "CP_DisablePremiumStatuses",
        "CP_ReplyBackground", "CP_ReplyCustomColors", "CP_ReplyBackgroundEmoji", "CP_ProfileHidePhoneNumber", "CP_ProfileChannelPreview",
        "AP_ShowID_DC_new", "CP_ProfileBirthDatePreview", "CP_ProfileBusinessPreview", "CP_ProfileBackgroundColor",
        "CP_ProfileBackgroundEmoji", "AP_FoldersAtBottom", "AP_FolderNameInHeader", "CP_NewTabs_RemoveAllChats", "CP_NewTabs_NoCounter",
        "CP_TabsIncludeMutedInCounter", "AP_TabMode", "AP_TabStyleAddStroke", "AP_DrawSnowInActionBar", "AP_DrawSnowInChat",

        // Bottom tabs
        "AP_ShowMainTabs", "AP_OpenSettingsBySwipe", "AP_MainTabsPosition_New", "AP_ShowSearchInTabs_New",
        "AP_ShowMainTabsTitle", "AP_MainTabsForceOpenChats",

        // Profile shared media layout
        "AP_SharedMediaTabsOrder",

        // Chats
        "CP_Shortcut_JumpToBegin", "CP_Shortcut_DeleteAll", "CP_Shortcut_SavedMessages",
        "CP_Shortcut_Browser", "CP_Admins_Reactions", "CP_Admins_Permissions", "CP_Admins_Administrators",
        "CP_Admins_Members", "CP_Admins_Statistics", "CP_Admins_RecentActions", "CP_UnreadBadgeOnBackButton", "CP_UnreadBadgeOnBackButton_iOS",
        "AP_CenterChatTitle_v2", "AP_CenterChatTitle_AdaptiveWidth_v2", "CP_Slider_RecentEmojisAmplifier", "CP_Slider_RecentStickersAmplifier",
        "CP_DisableSwipeToNext", "CP_iOSMessageInputField", "CP_HideSendAsChannel", "CP_HideMuteUnmuteButton", "CP_HideKeyboardOnScrollIntensity",
        "CP_GeminiApiKey", "CP_GeminiModelName", "CP_GeminiSystemPrompt", "CP_GeminiTemperature", "CP_VoiceTranscriptionProvider",
        "translationKeyboardTarget", "translationTarget", "translationTargetGemini",
        "CP_ShareDrawStoryButton", "CP_UsersDrawShareButton",
        "CP_SupergroupsDrawShareButton", "CP_ChannelsDrawShareButton", "CP_BotsDrawShareButton",
        "CP_StickersDrawShareButton", "CP_ShowSaveForNotifications", "CP_ShowGemini", "CP_ShowReply", "CP_ShowReplyDirectly", "CP_ShowReplyWithTimecode",
        "CP_ShowSaveToGallery", "CP_ShowCopyPhoto", "CP_ShowCopyPhotoAsSticker", "CP_ShowSaveToDownloads", "CP_ShowShare",
        "CP_ShowClearFromCache", "CP_ShowForward", "CP_ShowForward_WO_Authorship", "CP_ShowViewHistory", "CP_ShowSaveMessage",
        "CP_ShowReport", "CP_OpenInExternalApp", "CP_ShowJSON", "CP_JacksonJSON_Provider",
        "CP_LargerVoiceMessagesLayout", "CP_Slider_MediaAmplifier", "CP_Slider_StickerAmplifier", "CP_Slider_GifsAmplifier",
        "CP_EnableMsgFilter", "CP_MsgFiltersElements", "CP_MsgFiltersDetectTranslit",
        "CP_MsgFiltersMatchExactWord", "CP_MsgFiltersDetectEntities", "CP_MsgFiltersFullyHideMessages", "CP_MsgFiltersHideFromBlocked1",
        "CP_MsgFiltersHideAll", "CP_MsgFiltersCollapseAutomatically", "CP_MsgFilterTransparentMsg",
        "CP_MsgFiltersExcludeUsers", "CP_MsgFiltersExcludeBots", "CP_MsgFiltersExcludeGroups", "CP_MsgFiltersExcludeChannels",
        "CP_AutoQuoteReplies", "CP_WideMessagesLayout", "CP_TimeOnStick",
        "CP_LeftBottomButtonAction", "CP_DoubleTapAction", "CP_MessageSlideAction", "CP_DeleteForAll",
        "CP_MuteSystemSounds", "CP_VoiceMessagesAutoPlay", "CP_PlayVideo", "CP_AutoPauseVideo", "CP_DisableVibration", "CP_OpenLinksInIV",
        "CP_VideoSeekDuration", "CP_Notification_Sound", "CP_VibrationInChats", "CP_SilenceNonContacts", "CG_UnarchiveOnSwipe",
        "CP_RecordMultiMic", "CP_RecordInStereo", "CG_SortByUnread",

        // Camera
        "CP_CameraType1", "CP_DisableAttachCam", "CP_UseDualCamera", "CP_CameraAspectRatio",
        "CP_StartFromUltraWideCam", "CP_CameraFpsRange",
        "CP_VideoStabilisation", "CP_OpticalStabilisation", "CP_ContinuousAutofocus", "CP_NoiceReduction", "CP_FaceDetection",
        "CP_CenterCameraControlButtons", "CP_ExposureSlider", "CP_RearCam",

        // Privacy & Ghost Mode
        "SP_NoProxySponsor", "SP_HideArchiveFromChatsList", "CP_HideArchivedStories",
        "SP_AskBiometricsToOpenArchive", "SP_AskBiometricsToOpenEncrypted", "SP_AskBiometricsToOpenChat",
        "SP_AskPinBeforeDelete", "SP_AllowSystemPasscode",
        "CG_GhostMode", "CG_GhostHideOnline", "CG_GhostHideTyping", "CG_GhostRead", "CG_GhostStories",

        // Experimental
        "CG_NavigationAnimation", "CG_ActionbarCrossfade", "CP_CustomChatForSavedMessages",
        "CP_CustomChatIDSM", "EP_DownloadSpeedBoost", "EP_UploadSpeedBoost", "EP_SlowNetworkMode"
    )

    private fun serializePrefs(context: Context, spName: String, filterKeys: Set<String>?): JSONObject {
        val prefsJson = JSONObject()
        for ((key, value) in context.getSharedPreferences(spName, Activity.MODE_PRIVATE).all) {
            if (filterKeys != null && key !in filterKeys) continue
            when (value) {
                is Long -> prefsJson.put(key + SUFFIX_LONG, value)
                is Float -> prefsJson.put(key + SUFFIX_FLOAT, value)
                is Set<*> -> prefsJson.put(key, JSONArray(value))
                else -> prefsJson.put(key, value)
            }
        }
        return prefsJson
    }

    fun buildBackupJson(context: Context): String {
        val root = JSONObject()
        root.put("format", "cherrygramnb_backup")
        root.put("version", 1)
        root.put("app_version", CGResourcesHelper.getCherryVersion())
        root.put("exported_at", SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US).format(Date()))
        root.put(SP_NAME, serializePrefs(context, SP_NAME, BACKUP_KEYS))
        root.put(SP_NB_NAME, serializePrefs(context, SP_NB_NAME, null))
        return root.toString(4)
    }

    fun backupSettings(fragment: BaseFragment?) {
        val context = fragment?.context ?: return

        val options = arrayOf(
            getString(R.string.CGNB_BackupSaveDownloads),
            getString(R.string.CGNB_BackupShareFile),
            getString(R.string.CGNB_BackupCopyJson)
        )
        AlertDialog.Builder(context, fragment.resourceProvider).apply {
            setTitle(getString(R.string.CG_ExportSettings))
            setItems(options) { _, which ->
                when (which) {
                    0 -> saveBackupToDownloads(fragment)
                    1 -> shareBackupFile(fragment)
                    2 -> copyBackupToClipboard(fragment)
                }
            }
            setNegativeButton(getString(R.string.Cancel), null)
            show()
        }
    }

    private fun generateBackupFileName(): String {
        val formattedDate = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        return "CherrygramNB-settings-$formattedDate$BACKUP_JSON_EXTENSION"
    }

    private fun saveBackupToDownloads(fragment: BaseFragment) {
        val context = fragment.context ?: return
        try {
            val jsonText = buildBackupJson(context)
            val fileName = generateBackupFileName()

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                    put(MediaStore.Downloads.MIME_TYPE, "application/json")
                    put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/CherrygramNB")
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    ?: throw IllegalStateException("Failed to create Downloads file")
                resolver.openOutputStream(uri)?.use { out ->
                    out.write(jsonText.toByteArray(Charsets.UTF_8))
                } ?: throw IllegalStateException("Failed to write Downloads file")
                values.clear()
                values.put(MediaStore.Downloads.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            } else {
                if (!PermissionsUtils.isStoragePermissionGranted() && fragment.parentActivity != null) {
                    PermissionsUtils.requestStoragePermission(fragment.parentActivity)
                    return
                }
                val downloadsDir = File(
                    Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                    "CherrygramNB"
                )
                if (!downloadsDir.exists()) downloadsDir.mkdirs()
                File(downloadsDir, fileName).writeText(jsonText, Charsets.UTF_8)
            }

            BulletinFactory.of(fragment).createSimpleBulletin(
                R.raw.done,
                "Download/CherrygramNB/$fileName"
            ).show()
        } catch (e: Exception) {
            handleError(context, e)
        }
    }

    private fun shareBackupFile(fragment: BaseFragment) {
        val context = fragment.context ?: return
        try {
            val jsonText = buildBackupJson(context)
            val dir = File(context.cacheDir, "backups")
            if (!dir.exists()) dir.mkdirs()
            val file = File(dir, generateBackupFileName())
            file.writeText(jsonText, Charsets.UTF_8)

            val uri = FileProvider.getUriForFile(context, "${ApplicationLoader.getApplicationId()}.provider", file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "application/json"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                setClass(context, LaunchActivity::class.java)
            }
            context.startActivity(intent)
        } catch (e: Exception) {
            handleError(context, e)
        }
    }

    private fun copyBackupToClipboard(fragment: BaseFragment) {
        val context = fragment.context ?: return
        try {
            val jsonText = buildBackupJson(context)
            AndroidUtilities.addToClipboard(jsonText)
            BulletinFactory.of(fragment).createSimpleBulletin(
                R.raw.copy,
                getString(R.string.CGNB_BackupCopied)
            ).show()
        } catch (e: Exception) {
            handleError(context, e)
        }
    }

    fun importSettings(fragment: BaseFragment?) {
        if (fragment == null || fragment.parentActivity == null) return
        val context = fragment.context ?: return

        val options = arrayOf(
            getString(R.string.CGNB_BackupChooseFile),
            getString(R.string.CGNB_BackupPasteJson)
        )
        AlertDialog.Builder(context, fragment.resourceProvider).apply {
            setTitle(getString(R.string.CG_ImportSettings))
            setItems(options) { _, which ->
                when (which) {
                    0 -> openFileImporter(fragment, context)
                    1 -> importFromClipboard(context)
                }
            }
            setNegativeButton(getString(R.string.Cancel), null)
            show()
        }
    }

    private fun openFileImporter(fragment: BaseFragment, context: Context) {
        fragment.presentFragment(BackupFileImportActivity().apply {
            setOnFileSelected { file -> importSettings(file, context) }
        })
    }

    private fun importFromClipboard(context: Context) {
        try {
            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            val clipText = cm?.primaryClip?.takeIf { it.itemCount > 0 }
                ?.getItemAt(0)?.coerceToText(context)?.toString()?.trim()
            if (clipText.isNullOrEmpty()) {
                Toast.makeText(context, getString(R.string.CGNB_BackupClipboardEmpty), Toast.LENGTH_SHORT).show()
                return
            }
            // Validate JSON before confirmation dialog
            parseBackupRoot(clipText)
            AlertDialog.Builder(context).apply {
                setTitle(getString(R.string.CG_ImportSettings))
                setMessage(getString(R.string.CG_ImportSettingsAlert))
                setNegativeButton(getString(R.string.Cancel), null)
                setPositiveButton(getString(R.string.OK)) { _, _ ->
                    importJsonConfirmed(clipText, context)
                }
                val dialog = show()
                val button = dialog.getButton(DialogInterface.BUTTON_POSITIVE) as? TextView
                button?.setTextColor(Theme.getColor(Theme.key_text_RedBold))
            }
        } catch (e: Exception) {
            handleError(context, e)
        }
    }

    fun importSettings(file: File, context: Context) {
        if (!file.exists() || !file.canRead()) {
            handleError(context, Exception("File not accessible"))
            return
        }

        AlertDialog.Builder(context).apply {
            setTitle(getString(R.string.CG_ImportSettings))
            setMessage(getString(R.string.CG_ImportSettingsAlert))
            setNegativeButton(getString(R.string.Cancel), null)
            setPositiveButton(getString(R.string.OK)) { _, _ ->
                importSettingsConfirmed(file, context)
            }
            val dialog = show()
            val button = dialog.getButton(DialogInterface.BUTTON_POSITIVE) as? TextView
            button?.setTextColor(Theme.getColor(Theme.key_text_RedBold))
        }
    }

    private fun parseBackupRoot(jsonText: String): JsonObject {
        val root = JsonParser.parseString(jsonText).asJsonObject
        if (!root.has(SP_NAME) && !root.has(SP_NB_NAME)) {
            throw IllegalArgumentException("Not a Cherrygram/CherrygramNB backup")
        }
        return root
    }

    private fun restorePrefsSection(
        context: Context,
        spName: String,
        prefsJson: JsonObject?,
        allowedKeys: Set<String>?
    ) {
        if (prefsJson == null) return
        context.getSharedPreferences(spName, Activity.MODE_PRIVATE).edit(commit = true) {
            for ((rawKey, element) in prefsJson.entrySet()) {
                val key = rawKey.removeSuffix(SUFFIX_LONG).removeSuffix(SUFFIX_FLOAT)
                if (allowedKeys != null && key !in allowedKeys) continue
                if (element.isJsonNull) continue
                when {
                    element.isJsonArray -> putStringSet(key, element.asJsonArray.mapTo(HashSet()) { it.asString })
                    !element.isJsonPrimitive -> continue
                    rawKey.endsWith(SUFFIX_LONG) -> putLong(key, element.asLong)
                    rawKey.endsWith(SUFFIX_FLOAT) -> putFloat(key, element.asFloat)
                    element.asJsonPrimitive.isBoolean -> putBoolean(key, element.asBoolean)
                    element.asJsonPrimitive.isNumber -> putInt(key, element.asInt)
                    else -> putString(key, element.asString)
                }
            }
        }
    }

    private fun importSettingsConfirmed(file: File, context: Context) {
        try {
            val jsonText = file.readText(Charsets.UTF_8)
            importJsonConfirmed(jsonText, context)
        } catch (e: Exception) {
            handleError(context, e)
        }
    }

    private fun importJsonConfirmed(jsonText: String, context: Context) {
        try {
            val root = parseBackupRoot(jsonText)
            val mainObj = if (root.has(SP_NAME) && root.get(SP_NAME).isJsonObject) root.getAsJsonObject(SP_NAME) else null
            val nbObj = if (root.has(SP_NB_NAME) && root.get(SP_NB_NAME).isJsonObject) root.getAsJsonObject(SP_NB_NAME) else null

            restorePrefsSection(context, SP_NAME, mainObj, BACKUP_KEYS)
            restorePrefsSection(context, SP_NB_NAME, nbObj, null)
            CherrygramNBConfig.reloadCaches()

            showRestartDialog(context)
        } catch (e: Exception) {
            handleError(context, e)
        }
    }

    fun resetSettings(fragment: BaseFragment?) {
        val context = fragment?.context ?: return

        AlertDialog.Builder(context).apply {
            setTitle(getString(R.string.CG_ResetSettings))
            setMessage(getString(R.string.CG_ResetSettingsAlert))
            setNegativeButton(getString(R.string.Cancel), null)
            setPositiveButton(getString(R.string.Reset)) { _, _ ->
                try {
                    context.getSharedPreferences(SP_NAME, Activity.MODE_PRIVATE).edit(commit = true) {
                        for (key in CherrygramResetKeys.KEYS) remove(key)
                    }
                    showRestartDialog(context)
                } catch (e: Exception) {
                    handleError(context, e)
                }
            }
            val dialog = show()
            val button = dialog.getButton(DialogInterface.BUTTON_POSITIVE) as? TextView
            button?.setTextColor(Theme.getColor(Theme.key_text_RedBold))
        }
    }

    private fun showRestartDialog(context: Context) {
        val dialog = AlertDialog(context, 0)
        dialog.setTitle(getString(R.string.CG_AppName))
        dialog.setMessage(getString(R.string.CG_RestartToApply))
        dialog.setPositiveButton(getString(R.string.CG_Restart)) { _, _ ->
            AppRestartHelper.restartApp(context)
        }
        dialog.setNegativeButton(getString(R.string.Cancel), null)
        dialog.show()
    }

    private fun handleError(context: Context, e: Exception) {
        try {
            AndroidUtilities.addToClipboard(e.toString())
            Toast.makeText(context, e.toString(), Toast.LENGTH_SHORT).show()
        } catch (_: Exception) {}
    }

}
