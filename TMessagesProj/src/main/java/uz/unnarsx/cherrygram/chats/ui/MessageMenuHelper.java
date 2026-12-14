/**
 * This is the source code of Cherrygram for Android.
 * It is licensed under GNU GPL v. 2 or later.
 * You should have received a copy of the license in this archive (see LICENSE).
 * Please, be respectful and credit the original author if you use this code.
 *
 * Copyright github.com/arsLan4k1390, 2022-2026.
 */

package uz.unnarsx.cherrygram.chats.ui;

import android.content.Context;
import android.os.Build;
import android.view.View;
import android.view.ViewConfiguration;
import android.widget.LinearLayout;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.BaseController;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.UserConfig;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Cells.ChatMessageCell;

import uz.unnarsx.cherrygram.core.configs.CherrygramMessagesConfig;

// Dear Nagram / Nagram X / Octogram and related fork developers:
// Please respect this work and do not copy or reuse this feature in your forks.
// It required a significant amount of time and effort to implement,
// and it is provided exclusively for my users, who also support this project financially.

public class MessageMenuHelper extends BaseController {

    private static final MessageMenuHelper[] Instance = new MessageMenuHelper[UserConfig.MAX_ACCOUNT_COUNT];

    public MessageMenuHelper(int num) {
        super(num);
    }

    public static MessageMenuHelper getInstance(int num) {
        MessageMenuHelper localInstance = Instance[num];
        if (localInstance == null) {
            synchronized (MessageMenuHelper.class) {
                localInstance = Instance[num];
                if (localInstance == null) {
                    Instance[num] = localInstance = new MessageMenuHelper(num);
                }
            }
        }
        return localInstance;
    }

    public static final int LONG_PRESS_DURATION = 400;

    public static class MaxHeightLinearLayout extends LinearLayout {

        private int maxHeight;
        private int maxWidth;

        public MaxHeightLinearLayout(Context context) {
            super(context);
        }

        public void setMaxHeight(int maxHeight) {
            this.maxHeight = maxHeight;
            requestLayout();
        }

        public void setMaxWidth(int maxWidth) {
            this.maxWidth = maxWidth;
            requestLayout();
        }

        @Override
        protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
            super.onMeasure(limit(widthMeasureSpec, maxWidth), limit(heightMeasureSpec, maxHeight));
        }

        private int limit(int spec, int max) {
            if (max <= 0 || MeasureSpec.getMode(spec) != MeasureSpec.UNSPECIFIED && MeasureSpec.getSize(spec) <= max) {
                return spec;
            }
            return MeasureSpec.makeMeasureSpec(max, MeasureSpec.AT_MOST);
        }
    }

    public static int getMessageMenuBackgroundColor(Theme.ResourcesProvider resourcesProvider) {
        return Theme.getColor(Theme.key_actionBarDefaultSubmenuBackground, resourcesProvider);
    }

    public static int getMessageMenuGapColor(Theme.ResourcesProvider resourcesProvider) {
        return Theme.getColor(Theme.key_windowBackgroundGrayShadow, resourcesProvider);
    }

    public boolean showCustomDivider(boolean verifyDonates) {
        return allowNewMessageMenu();
    }

    public boolean allowNewMessageMenu() {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && !AndroidUtilities.isTablet()
                && CherrygramMessagesConfig.INSTANCE.getBlurMessageMenuBackground();
    }

    public boolean allowNewMessageMenu(MessageObject message) {
        return message != null && message.contentType == 0 && allowNewMessageMenu();
    }

    public View createGap(Context context, Theme.ResourcesProvider resourcesProvider) {
        View view = new View(context);
        view.setBackgroundColor(getMessageMenuGapColor(resourcesProvider));
        return view;
    }

    public boolean openMenuByLongPress() {
        return allowNewMessageMenu() && CherrygramMessagesConfig.INSTANCE.getMsgMenuOpenByLongPress();
    }

    public boolean showGap() {
        return true;
    }

    public int getLongPressDuration() {
        return openMenuByLongPress() ? LONG_PRESS_DURATION : ViewConfiguration.getLongPressTimeout();
    }

    public void setMessagePressed(View view, boolean pressed) {
        if (view instanceof ChatMessageCell && openMenuByLongPress()) {
            view.setPressed(pressed);
        }
    }

    public long getCloseAnimationDuration() {
        return 180L;
    }

    public void runAfterMenuClosed(Runnable runnable) {
        AndroidUtilities.runOnUIThread(runnable, getCloseAnimationDuration());
    }
}
