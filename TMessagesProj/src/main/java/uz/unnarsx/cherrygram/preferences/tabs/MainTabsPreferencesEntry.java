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

package uz.unnarsx.cherrygram.preferences.tabs;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.LocaleController.getString;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;

import androidx.core.graphics.ColorUtils;

import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.UItem;
import org.telegram.ui.Components.UniversalAdapter;

import java.util.ArrayList;

import uz.unnarsx.cherrygram.core.configs.CherrygramAppearanceConfig;
import uz.unnarsx.cherrygram.core.firebase.FirebaseAnalyticsHelper;
import uz.unnarsx.cherrygram.core.helpers.DeeplinkHelper;
import uz.unnarsx.cherrygram.core.ui.mainTabs.MainTabsManager;
import uz.unnarsx.cherrygram.preferences.BaseCGPreferencesEntry;
import uz.unnarsx.cherrygram.preferences.helpers.SettingsHelper;

public class MainTabsPreferencesEntry extends BaseCGPreferencesEntry {

    private final int enableTabsRow = 1;
    private final int tabsPreviewRow = 2;
    private final int openSettingsBySwipeRow = 3;
    private final int showTabTitleRow = 4;
    private final int forceOpenChats = 5;
    private final int resetTabsRow = 6;
    private static final int TAB_TOGGLE_ROW_BASE = 100;

    private PreviewCell previewContainer;
    private MainTabsPreviewCell tabsView;
    private ArrayList<MainTabsManager.Tab> tabs;
    private boolean tabsChanged;

    @Override
    protected CharSequence getTitle() {
        FirebaseAnalyticsHelper.INSTANCE.trackEventWithEmptyBundle("tabs_preferences_screen");
        return getString(R.string.CP_MainTabs_Header);
    }

    @Override
    protected String getKey() {
        return DeeplinkHelper.DeepLinksRepo.CG_Tabs;
    }

    @Override
    public boolean onFragmentCreate() {
        tabs = new ArrayList<>(MainTabsManager.INSTANCE.getAllTabs(currentAccount));
        return super.onFragmentCreate();
    }

    @Override
    public void onFragmentDestroy() {
        super.onFragmentDestroy();
        if (tabsChanged) {
            NotificationCenter.getGlobalInstance().postNotificationName(NotificationCenter.cgTabsUpdated);
        }
    }

    private void ensurePreviewView() {
        if (previewContainer != null && tabsView != null) {
            return;
        }
        Context context = getContext();
        if (context == null) {
            return;
        }
        previewContainer = new PreviewCell(context);
        tabsView = new MainTabsPreviewCell(context);
        tabsView.setEditMode(true);
        tabsView.setOnTabsChangedListener(this::onPreviewTabsChanged);
        tabsView.setTabs(tabs, context, getResourceProvider(), currentAccount, true, true);
        previewContainer.addView(tabsView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, 48, Gravity.CENTER, 13, 0, 13, 0));
    }

    @Override
    protected void fillItems(ArrayList<UItem> items, UniversalAdapter adapter) {
        if (tabs == null) {
            tabs = new ArrayList<>(MainTabsManager.INSTANCE.getAllTabs(currentAccount));
        }

        items.add(UItem.asHeader(getString(R.string.CP_MainTabs_Layout)));
        if (CherrygramAppearanceConfig.INSTANCE.getShowMainTabs()) {
            UItem enableTabs = SettingsHelper.asSwitchCG(
                    enableTabsRow,
                    getString(R.string.CP_MainTabs_ShowTabs),
                    getString(R.string.CP_MainTabs_DoubleTap_Desc)
            ).setChecked(CherrygramAppearanceConfig.INSTANCE.getShowMainTabs()).slug("enableTabs");
            enableTabs.hideDivider = true;
            items.add(enableTabs);
        } else {
            items.add(SettingsHelper.asSwitchCG(enableTabsRow, getString(R.string.CP_MainTabs_ShowTabs))
                    .setChecked(CherrygramAppearanceConfig.INSTANCE.getShowMainTabs())
                    .slug("enableTabs")
            );
            items.add(SettingsHelper.asSwitchCG(openSettingsBySwipeRow, getString(R.string.CP_MainTabs_OpenSettings), getString(R.string.CP_MainTabs_OpenSettings_Desc))
                    .setChecked(CherrygramAppearanceConfig.INSTANCE.getOpenSettingsBySwipe())
                    .slug("openSettings")
            );
        }

        if (CherrygramAppearanceConfig.INSTANCE.getShowMainTabs()) {
            ensurePreviewView();

            items.add(UItem.asShadow(null));
            items.add(UItem.asHeader(getString(R.string.AP_Header_Appearance)));
            if (previewContainer != null) {
                items.add(SettingsHelper.asCustomWithBackground(tabsPreviewRow, previewContainer, 66));
            }
            items.add(SettingsHelper.asSwitchCG(showTabTitleRow, getString(R.string.CP_MainTabs_ShowTabsTitle))
                    .setChecked(CherrygramAppearanceConfig.INSTANCE.getShowMainTabsTitle())
                    .slug("showTitles")
            );
            items.add(UItem.asShadow(getString(R.string.CP_MainTabs_Layout_Desc)));

            items.add(UItem.asHeader(getString(R.string.CP_MainTabs_Layout)));
            final boolean newsAllowed = MainTabsManager.isNewsAllowed(currentAccount);
            for (MainTabsManager.Tab tab : tabs) {
                if (tab.type == MainTabsManager.TabType.NEWS && !newsAllowed && !tab.enabled) {
                    continue;
                }
                final int rowId = TAB_TOGGLE_ROW_BASE + tab.type.ordinal();
                final boolean isChats = tab.type == MainTabsManager.TabType.CHATS;
                final UItem switchItem = SettingsHelper.asSwitchCG(rowId, getString(MainTabsManager.getTitleRes(tab.type)))
                        .setChecked(isChats || tab.enabled)
                        .slug("tab_" + tab.type.name());
                if (isChats) {
                    switchItem.enabled = false;
                }
                items.add(switchItem);
            }
            items.add(UItem.asButton(resetTabsRow, getString(R.string.ThemeResetToDefaults)));
            items.add(UItem.asShadow(null));

            items.add(UItem.asHeader(getString(R.string.ActionsChartTitle)));
            items.add(SettingsHelper.asSwitchCG(forceOpenChats, getString(R.string.CP_MainTabs_ForceOpenChats), getString(R.string.CP_MainTabs_ForceOpenChats_Desc))
                    .setChecked(CherrygramAppearanceConfig.INSTANCE.getMainTabsForceOpenChats())
                    .slug("search")
            );
        }
    }

    private static class PreviewCell extends FrameLayout {
        private final Paint backgroundPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint outlinePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF rect = new RectF();

        public PreviewCell(Context context) {
            super(context);
            setWillNotDraw(false);
            updateColors();
        }

        private void updateColors() {
            int color = Theme.getColor(Theme.key_switchTrack);
            backgroundPaint.setColor(ColorUtils.setAlphaComponent(color, 20));

            outlinePaint.setStyle(Paint.Style.STROKE);
            outlinePaint.setStrokeWidth(Math.max(2, dp(1f)));
            outlinePaint.setColor(ColorUtils.setAlphaComponent(color, 0x3F));
        }

        @Override
        protected void onDraw(Canvas canvas) {
            float w = getMeasuredWidth();
            float h = getMeasuredHeight();
            float pillHeight = dp(48);
            float top = (h - pillHeight) / 2f;
            float bottom = top + pillHeight;
            float radius = pillHeight / 2f;

            float stroke = outlinePaint.getStrokeWidth() / 2f;
            rect.set(stroke + dp(8), top + stroke, w - stroke - dp(8), bottom - stroke);

            canvas.drawRoundRect(rect, radius, radius, backgroundPaint);
            canvas.drawRoundRect(rect, radius, radius, outlinePaint);
        }
    }

    @Override
    protected void onClick(UItem item, View view, int position, float x, float y) {
        if (item.id == enableTabsRow) {
            CherrygramAppearanceConfig.INSTANCE.setShowMainTabs(!CherrygramAppearanceConfig.INSTANCE.getShowMainTabs());
            SettingsHelper.updateCheckState(view, CherrygramAppearanceConfig.INSTANCE.getShowMainTabs());

            if (!CherrygramAppearanceConfig.INSTANCE.getShowMainTabs()) {
                resetMainTabsOrder();
            } else {
                onTabsChanged();
            }
            updateRows(true);
        } else if (item.id == openSettingsBySwipeRow) {
            CherrygramAppearanceConfig.INSTANCE.setOpenSettingsBySwipe(!CherrygramAppearanceConfig.INSTANCE.getOpenSettingsBySwipe());
            SettingsHelper.updateCheckState(view, CherrygramAppearanceConfig.INSTANCE.getOpenSettingsBySwipe());

            resetMainTabsOrder();
        } else if (item.id == showTabTitleRow) {
            CherrygramAppearanceConfig.INSTANCE.setShowMainTabsTitle(!CherrygramAppearanceConfig.INSTANCE.getShowMainTabsTitle());
            SettingsHelper.updateCheckState(view, CherrygramAppearanceConfig.INSTANCE.getShowMainTabsTitle());

            if (tabsView != null) {
                tabsView.setTabs(tabs, getContext(), getResourceProvider(), currentAccount, true, true);
            }

            onTabsChanged();
        } else if (item.id == forceOpenChats) {
            CherrygramAppearanceConfig.INSTANCE.setMainTabsForceOpenChats(!CherrygramAppearanceConfig.INSTANCE.getMainTabsForceOpenChats());
            SettingsHelper.updateCheckState(view, CherrygramAppearanceConfig.INSTANCE.getMainTabsForceOpenChats());
        } else if (item.id == resetTabsRow) {
            resetMainTabsOrder();
            updateRows(true);
        } else if (item.id >= TAB_TOGGLE_ROW_BASE) {
            int ordinal = item.id - TAB_TOGGLE_ROW_BASE;
            MainTabsManager.TabType[] types = MainTabsManager.TabType.values();
            if (ordinal < 0 || ordinal >= types.length) {
                return;
            }
            MainTabsManager.TabType targetType = types[ordinal];
            if (targetType == MainTabsManager.TabType.CHATS) {
                return;
            }
            for (MainTabsManager.Tab tab : tabs) {
                if (tab.type == targetType) {
                    tab.enabled = !tab.enabled;
                    SettingsHelper.updateCheckState(view, tab.enabled);
                    MainTabsManager.INSTANCE.saveTabs(tabs);
                    if (tabsView != null) {
                        tabsView.refreshVisualStates();
                    }
                    onTabsChanged();
                    break;
                }
            }
        }
    }

    private void resetMainTabsOrder() {
        CherrygramAppearanceConfig.INSTANCE.setMainTabsOrder(MainTabsManager.DEFAULT_ORDER);
        CherrygramAppearanceConfig.INSTANCE.setShowSearchInTabs(true);
        tabs.clear();
        tabs.addAll(MainTabsManager.INSTANCE.getAllTabs(currentAccount));
        if (tabsView != null) {
            tabsView.setTabs(tabs, getContext(), getResourceProvider(), currentAccount, true, true);
        }
        onTabsChanged();
    }

    private void onPreviewTabsChanged() {
        onTabsChanged();
        updateRows(true);
    }

    private void onTabsChanged() {
        tabsChanged = true;
        if (getParentLayout() != null) {
            getParentLayout().rebuildAllFragmentViews(false, false);
        }
    }

}
