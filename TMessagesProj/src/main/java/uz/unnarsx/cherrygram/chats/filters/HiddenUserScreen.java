package uz.unnarsx.cherrygram.chats.filters;

import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.messenger.MessagesStorage;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.UserConfig;
import uz.unnarsx.cherrygram.core.configs.CherrygramNBConfig;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.LaunchActivity;

/** One explicit reveal grants access only to this instance of the chat or profile. */
public final class HiddenUserScreen {
    private boolean revealed;

    public static void refresh(BaseFragment source) {
        for (int account = 0; account < UserConfig.MAX_ACCOUNT_COUNT; account++) {
            if (!UserConfig.getInstance(account).isClientActivated()) continue;
            MessagesStorage.getInstance(account).loadUnreadMessages();
            NotificationCenter center = NotificationCenter.getInstance(account);
            center.postNotificationName(NotificationCenter.dialogsNeedReload);
            center.postNotificationName(NotificationCenter.storiesUpdated);
        }
        if (source.getParentLayout() != null) source.getParentLayout().rebuildAllFragmentViews(false, false);
    }

    public static void chooseMode(BaseFragment profile, long userId) {
        if (profile.getParentActivity() == null || userId <= 0) return;
        AlertDialog.Builder dialog = new AlertDialog.Builder(profile.getParentActivity(), profile.getResourceProvider());
        dialog.setTitle(LocaleController.getString(R.string.CGNB_UserVisibility));
        dialog.setItems(new CharSequence[] {
                LocaleController.getString(R.string.Show),
                LocaleController.getString(R.string.CGNB_HidePartially),
                LocaleController.getString(R.string.CGNB_HideFully)
        }, (d, index) -> {
            CherrygramNBConfig.setUserHidingMode(userId, index);
            refresh(profile);
            if (index != HiddenUsers.VISIBLE) profile.finishFragment();
        });
        profile.showDialog(dialog.create());
    }

    public boolean canStay(long id) {
        int mode = HiddenUsers.mode(id);
        return mode == HiddenUsers.VISIBLE || mode == HiddenUsers.SPOILER && revealed;
    }

    public boolean canOpen(BaseFragment target, long id) {
        int mode = HiddenUsers.mode(id);
        if (mode == HiddenUsers.HIDDEN) return false;
        if (mode == HiddenUsers.VISIBLE || revealed) return true;
        BaseFragment host = LaunchActivity.getSafeLastFragment();
        if (host != null && host.getParentActivity() != null) {
            AlertDialog.Builder dialog = new AlertDialog.Builder(host.getParentActivity(), host.getResourceProvider());
            dialog.setTitle(HiddenUsers.label());
            dialog.setNegativeButton(LocaleController.getString(R.string.Cancel), null);
            dialog.setPositiveButton(LocaleController.getString(R.string.Show), (d, which) -> {
                if (host == LaunchActivity.getSafeLastFragment() && HiddenUsers.mode(id) != HiddenUsers.HIDDEN) {
                    revealed = true;
                    host.presentFragment(target);
                }
            });
            host.showDialog(dialog.create());
        }
        return false;
    }
}
