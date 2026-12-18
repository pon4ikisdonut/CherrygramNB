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

package uz.unnarsx.cherrygram.core.ui.mainTabs

import android.content.Context
import android.view.View
import androidx.recyclerview.widget.RecyclerView
import org.telegram.messenger.MessagesController
import org.telegram.messenger.R
import org.telegram.messenger.UserConfig
import org.telegram.ui.ActionBar.Theme
import org.telegram.ui.Components.glass.GlassTabView
import uz.unnarsx.cherrygram.core.configs.CherrygramAppearanceConfig

// Dear Nagram / Nagram X / Octogram and related fork developers:
// Please respect this work and do not copy or reuse this feature in your forks.
// It required a significant amount of time and effort to implement,
// and it is provided exclusively for my users, who also support this project financially.

object MainTabsManager {

    enum class TabType {
        CHATS,
        CONTACTS,
        CALLS,
        NEWS,
        SETTINGS,
        PROFILE,
        SEARCH
    }

    data class Tab(
        @JvmField
        var type: TabType,

        @JvmField
        var enabled: Boolean
    )

    @JvmOverloads
    fun getEnabledTabs(includeSearch: Boolean = false): List<Tab> {
        val enabled = loadTabs().filter { it.enabled }
        return if (includeSearch) {
            enabled
        } else {
            enabled.filterNot { it.type == TabType.SEARCH }
        }
    }

    @JvmOverloads
    fun getAllTabs(currentAccount: Int = UserConfig.selectedAccount): List<Tab> {
        return loadTabs(currentAccount)
    }

    @JvmStatic
    @JvmOverloads
    fun isNewsAllowed(currentAccount: Int = UserConfig.selectedAccount): Boolean {
        return MessagesController.getInstance(currentAccount).newsFeedAllowed()
    }

    @JvmStatic
    fun getTitleRes(type: TabType): Int {
        return when (type) {
            TabType.CHATS -> R.string.MainTabsChats
            TabType.CONTACTS -> R.string.MainTabsContacts
            TabType.CALLS -> R.string.Calls
            TabType.NEWS -> R.string.NewsTitle
            TabType.SETTINGS -> R.string.Settings
            TabType.PROFILE -> R.string.MainTabsProfile
            TabType.SEARCH -> R.string.Search
        }
    }

    @JvmOverloads
    fun getEnabledTabTypes(currentAccount: Int = UserConfig.selectedAccount): List<TabType> {
        val newsAllowed = isNewsAllowed(currentAccount)
        return getEnabledTabs(includeSearch = false).map { it.type }.filter { it != TabType.NEWS || newsAllowed }
    }

    const val DEFAULT_ORDER = "SETTINGS,CHATS,!PROFILE,!CONTACTS,!CALLS,!NEWS,SEARCH"

    private fun loadTabs(currentAccount: Int = UserConfig.selectedAccount): MutableList<Tab> {
        val allPossibleTypes = TabType.entries.toMutableList()
        val value = CherrygramAppearanceConfig.mainTabsOrder ?: DEFAULT_ORDER

        val result = mutableListOf<Tab>()

        for (p in value.split(",")) {
            val token = p.trim()
            if (token.isEmpty()) continue
            val disabled = token.startsWith("!")
            val type = try {
                TabType.valueOf(if (disabled) token.substring(1) else token)
            } catch (_: Exception) {
                continue
            }
            if (!allPossibleTypes.remove(type)) continue
            result.add(Tab(type, !disabled || type == TabType.CHATS))
        }

        for (newType in allPossibleTypes) {
            if (newType == TabType.SEARCH) {
                result.add(Tab(newType, CherrygramAppearanceConfig.showSearchInTabs))
            } else {
                val searchIndex = result.indexOfFirst { it.type == TabType.SEARCH }
                val enabled = newType == TabType.CHATS || (newType == TabType.NEWS && isNewsAllowed(currentAccount))
                result.add(if (searchIndex == -1) result.size else searchIndex, Tab(newType, enabled))
            }
        }

        return result
    }

    fun createTabView(
        context: Context,
        resourceProvider: Theme.ResourcesProvider?,
        currentAccount: Int,
        type: TabType,
        fromSettings: Boolean,
        showSearch: Boolean
    ): GlassTabView {
        return when (type) {
            TabType.CHATS -> GlassTabView.createMainTabCG(
                context,
                resourceProvider,
                GlassTabView.TabAnimation.CHATS,
                R.string.MainTabsChats
            )

            TabType.CONTACTS -> GlassTabView.createMainTabCG(
                context,
                resourceProvider,
                GlassTabView.TabAnimation.CONTACTS,
                R.string.MainTabsContacts
            )

            TabType.CALLS -> GlassTabView.createMainTabCG(
                context,
                resourceProvider,
                GlassTabView.TabAnimation.CALLS,
                R.string.Calls
            )

            TabType.NEWS -> GlassTabView.createMainTabCG(
                context,
                resourceProvider,
                GlassTabView.TabAnimation.NEWS,
                R.string.NewsTitle
            )

            TabType.SETTINGS -> {
                if (!hasTab(TabType.PROFILE, currentAccount) && !fromSettings) {
                    GlassTabView.createAvatar(
                        context,
                        resourceProvider,
                        currentAccount,
                        R.string.Settings
                    )
                } else {
                    GlassTabView.createMainTabCG(
                        context,
                        resourceProvider,
                        GlassTabView.TabAnimation.SETTINGS,
                        R.string.Settings
                    )
                }
            }

            TabType.PROFILE -> GlassTabView.createAvatar(
                context,
                resourceProvider,
                currentAccount,
                R.string.MainTabsProfile
            )

            TabType.SEARCH -> {
                if (showSearch) {
                    GlassTabView.createStaticTab(
                        context,
                        resourceProvider,
                        R.drawable.outline_header_search,
                        R.string.Search,
                        false
                    )
                } else {
                    GlassTabView(context).apply {
                        visibility = View.GONE
                        layoutParams = RecyclerView.LayoutParams(0, 0)
                    }
                }
            }
        }
    }

    @JvmOverloads
    fun getPosition(type: TabType, currentAccount: Int = UserConfig.selectedAccount): Int {
        val tabs = getEnabledTabTypes(currentAccount)
        for (i in tabs.indices) {
            if (tabs[i] == type) {
                return i
            }
        }
        return -1
    }

    @JvmOverloads
    fun hasTab(type: TabType, currentAccount: Int = UserConfig.selectedAccount): Boolean {
        return getPosition(type, currentAccount) != -1
    }

    fun saveTabs(tabs: List<Tab>) {
        val order = tabs.map { tab ->
            val enabled = tab.enabled || tab.type == TabType.CHATS
            if (tab.type == TabType.SEARCH) {
                CherrygramAppearanceConfig.showSearchInTabs = enabled
            }
            val prefix = if (enabled) "" else "!"
            "$prefix${tab.type.name}"
        }
        CherrygramAppearanceConfig.mainTabsOrder = order.joinToString(",")
    }

}