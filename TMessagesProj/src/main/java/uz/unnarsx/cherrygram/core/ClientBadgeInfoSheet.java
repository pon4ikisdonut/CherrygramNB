package uz.unnarsx.cherrygram.core;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.LocaleController.formatString;
import static org.telegram.messenger.LocaleController.getString;

import android.content.Context;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.text.SpannableStringBuilder;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.animation.OvershootInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.Nullable;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.DialogObject;
import org.telegram.messenger.DocumentObject;
import org.telegram.messenger.Emoji;
import org.telegram.messenger.FileLoader;
import org.telegram.messenger.ImageLoader;
import org.telegram.messenger.ImageLocation;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.R;
import org.telegram.messenger.SvgHelper;
import org.telegram.messenger.UserObject;
import org.telegram.messenger.browser.Browser;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.BottomSheet;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.AnimatedEmojiDrawable;
import org.telegram.ui.Components.BackupImageView;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.ScaleStateListAnimator;
import org.telegram.ui.Stories.recorder.ButtonWithCounterView;

import uz.unnarsx.cherrygram.donates.BadgeHelper;
import uz.unnarsx.cherrygram.misc.Constants;
import uz.unnarsx.cherrygram.preferences.CherrygramPreferencesNavigator;

/**
 * Native Telegram-style bottom sheet describing a CherrygramNB / Cherrygram badge,
 * matching the look and feel of the emoji status preview sheet.
 */
public final class ClientBadgeInfoSheet {

    private static final String NAME_PLACEHOLDER = "\u0001";
    private static final int ACTION_OPEN_CHANNEL = 0;
    private static final int ACTION_SUPPORT = 1;
    private static final int ACTION_OPEN_CHAT = 2;

    private ClientBadgeInfoSheet() {
    }

    public static boolean show(@Nullable BaseFragment fragment, long dialogId) {
        if (fragment == null || fragment.getParentActivity() == null || dialogId == 0) {
            return false;
        }
        int role = ClientBadges.role(dialogId);
        if (role != ClientBadges.ROLE_NONE) {
            showForClientBadge(fragment, dialogId, role);
            return true;
        }
        if (dialogId > 0) {
            TLRPC.User user = fragment.getMessagesController().getUser(dialogId);
            if (user != null && BadgeHelper.getCherrygramStatusId(user) != 0) {
                showForCherrygramStatus(fragment, user, null);
                return true;
            }
        }
        return false;
    }

    public static void showForClientBadge(@Nullable BaseFragment fragment, long dialogId, int role) {
        if (fragment == null || fragment.getParentActivity() == null || role == ClientBadges.ROLE_NONE) {
            return;
        }
        int currentAccount = fragment.getCurrentAccount();
        boolean isChannel = dialogId < 0;
        String peerName = DialogObject.getName(currentAccount, dialogId);
        if (TextUtils.isEmpty(peerName)) {
            peerName = isChannel ? getString(R.string.AccDescrChannel) : getString(R.string.HiddenName);
        }

        int accentColor = ClientBadges.colorForRole(role);
        int titleRes;
        int descRes;
        int actionType;
        if (role == ClientBadges.ROLE_OFFICIAL) {
            TLRPC.Chat chat = isChannel ? fragment.getMessagesController().getChat(-dialogId) : null;
            boolean isGroup = chat != null && !chat.broadcast;
            if (isGroup) {
                titleRes = R.string.CGNB_BadgeOfficialChatTitle;
                descRes = R.string.CGNB_BadgeOfficialChatDesc;
                actionType = ACTION_OPEN_CHANNEL;
            } else {
                titleRes = R.string.CGNB_BadgeOfficialTitle;
                descRes = R.string.CGNB_BadgeOfficialDesc;
                actionType = isChannel ? ACTION_OPEN_CHAT : ACTION_OPEN_CHANNEL;
            }
        } else if (role == ClientBadges.ROLE_DEVELOPER) {
            titleRes = isChannel ? R.string.CGNB_BadgeDeveloperChannelTitle : R.string.CGNB_BadgeDeveloperTitle;
            descRes = isChannel ? R.string.CGNB_BadgeDeveloperChannelDesc : R.string.CGNB_BadgeDeveloperDesc;
            actionType = ACTION_OPEN_CHANNEL;
        } else {
            titleRes = isChannel ? R.string.CGNB_BadgeSupporterChannelTitle : R.string.CGNB_BadgeSupporterTitle;
            descRes = isChannel ? R.string.CGNB_BadgeSupporterChannelDesc : R.string.CGNB_BadgeSupporterDesc;
            actionType = ACTION_SUPPORT;
        }

        showSheet(
                fragment,
                accentColor,
                role == ClientBadges.ROLE_OFFICIAL ? ClientBadges.COLOR_OFFICIAL_FOREGROUND : 0,
                getString(titleRes),
                descRes,
                peerName,
                null,
                actionType
        );
    }

    public static void showForCherrygramStatus(
            @Nullable BaseFragment fragment,
            @Nullable TLRPC.User user,
            @Nullable TLRPC.Document document
    ) {
        if (fragment == null || fragment.getParentActivity() == null || user == null) {
            return;
        }
        int kind = BadgeHelper.getCherrygramBadgeKind(user);
        boolean isOwner = kind == BadgeHelper.BADGE_OWNER
                || (document != null && document.id == Constants.CHERRY_EMOJI_ID_VERIFIED_BRA);
        if (document == null) {
            long statusId = isOwner ? Constants.CHERRY_EMOJI_ID_VERIFIED_BRA : Constants.CHERRY_EMOJI_ID_VERIFIED;
            document = AnimatedEmojiDrawable.findDocument(fragment.getCurrentAccount(), statusId);
        }
        String peerName = UserObject.getUserName(user);
        if (TextUtils.isEmpty(peerName)) {
            peerName = getString(R.string.HiddenName);
        }
        int accentColor = isOwner ? ClientBadges.COLOR_DEVELOPER : ClientBadges.COLOR_SUPPORTER;
        int titleRes = isOwner ? R.string.CGNB_BadgeCgOwnerTitle : R.string.CGNB_BadgeCgSupporterTitle;
        int descRes = isOwner ? R.string.CGNB_BadgeCgOwnerDesc : R.string.CGNB_BadgeCgSupporterDesc;

        showSheet(
                fragment,
                accentColor,
                0,
                getString(titleRes),
                descRes,
                peerName,
                document,
                isOwner ? ACTION_OPEN_CHANNEL : ACTION_SUPPORT
        );
    }

    private static void showSheet(
            BaseFragment fragment,
            int accentColor,
            int foregroundColor,
            String title,
            int descRes,
            String peerName,
            @Nullable TLRPC.Document document,
            int actionType
    ) {
        Context context = fragment.getParentActivity();
        Theme.ResourcesProvider resourcesProvider = fragment.getResourceProvider();
        BottomSheet sheet = new BottomSheet(context, false, resourcesProvider);
        sheet.fixNavigationBar();

        LinearLayout container = new LinearLayout(context);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setGravity(Gravity.CENTER_HORIZONTAL);
        container.setPadding(0, dp(18), 0, dp(10));

        // Hero badge icon with soft halo ring
        FrameLayout iconContainer = new FrameLayout(context);
        iconContainer.setClipChildren(false);
        View haloView = new View(context);
        haloView.setBackground(Theme.createCircleDrawable(dp(96), Theme.multAlpha(accentColor, 0.16f)));
        iconContainer.addView(haloView, LayoutHelper.createFrame(96, 96, Gravity.CENTER));

        View heroIcon;
        if (document != null) {
            BackupImageView imageView = new BackupImageView(context);
            imageView.setLayerNum(7);
            imageView.setRoundRadius(dp(4));
            String filter = "160_160";
            SvgHelper.SvgDrawable thumbDrawable = DocumentObject.getSvgThumb(document.thumbs, Theme.key_windowBackgroundWhiteGrayIcon, 0.2f);
            TLRPC.PhotoSize thumb = FileLoader.getClosestPhotoSizeWithSize(document.thumbs, 90);
            String mediaFilter;
            if ("video/webm".equals(document.mime_type)) {
                mediaFilter = filter + "_" + ImageLoader.AUTOPLAY_FILTER;
                if (thumbDrawable != null) {
                    thumbDrawable.overrideWidthAndHeight(512, 512);
                }
            } else {
                mediaFilter = filter;
                if (thumbDrawable != null && MessageObject.isAnimatedStickerDocument(document, false)) {
                    thumbDrawable.overrideWidthAndHeight(512, 512);
                }
            }
            imageView.setImage(
                    ImageLocation.getForDocument(document),
                    mediaFilter,
                    ImageLocation.getForDocument(thumb, document),
                    "140_140",
                    thumbDrawable,
                    document
            );
            if (MessageObject.isTextColorEmoji(document)) {
                imageView.setColorFilter(new PorterDuffColorFilter(accentColor, PorterDuff.Mode.SRC_IN));
            }
            iconContainer.addView(imageView, LayoutHelper.createFrame(72, 72, Gravity.CENTER));
            heroIcon = imageView;
        } else {
            FrameLayout circleContainer = new FrameLayout(context);
            circleContainer.setClipChildren(false);
            circleContainer.setBackground(Theme.createCircleDrawable(dp(76), accentColor));
            ImageView logoView = new ImageView(context);
            logoView.setImageResource(R.drawable.cgnb_foreground);
            if (foregroundColor != 0) {
                logoView.setColorFilter(new PorterDuffColorFilter(foregroundColor, PorterDuff.Mode.SRC_IN));
            }
            logoView.setScaleType(ImageView.ScaleType.FIT_CENTER);
            circleContainer.addView(logoView, LayoutHelper.createFrame(88, 88, Gravity.CENTER));
            iconContainer.addView(circleContainer, LayoutHelper.createFrame(76, 76, Gravity.CENTER));
            heroIcon = circleContainer;
        }
        container.addView(iconContainer, LayoutHelper.createLinear(104, 104, Gravity.CENTER_HORIZONTAL, 0, 2, 0, 12));

        // Title
        TextView titleView = new TextView(context);
        titleView.setTypeface(AndroidUtilities.bold());
        titleView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 20);
        titleView.setGravity(Gravity.CENTER);
        titleView.setTextColor(Theme.getColor(Theme.key_dialogTextBlack, resourcesProvider));
        titleView.setText(title);
        container.addView(titleView, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 28, 0, 28, 8));

        // Description with peer name safely substituted after tag parsing
        TextView descView = new TextView(context);
        descView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 15);
        descView.setGravity(Gravity.CENTER);
        descView.setLineSpacing(dp(2), 1f);
        descView.setTextColor(Theme.getColor(Theme.key_dialogTextBlack, resourcesProvider));
        descView.setText(formatDescription(descRes, peerName, descView));
        container.addView(descView, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 28, 0, 28, 16));

        // Local-badge disclaimer card
        LinearLayout noteCard = new LinearLayout(context);
        noteCard.setOrientation(LinearLayout.HORIZONTAL);
        noteCard.setGravity(Gravity.CENTER_VERTICAL);
        noteCard.setPadding(dp(14), dp(10), dp(14), dp(10));
        noteCard.setBackground(Theme.createRoundRectDrawable(dp(12), Theme.multAlpha(accentColor, 0.10f)));

        ImageView noteIcon = new ImageView(context);
        noteIcon.setImageResource(R.drawable.msg_info);
        noteIcon.setColorFilter(new PorterDuffColorFilter(accentColor, PorterDuff.Mode.SRC_IN));
        noteCard.addView(noteIcon, LayoutHelper.createLinear(20, 20, Gravity.CENTER_VERTICAL, 0, 0, 10, 0));

        TextView noteText = new TextView(context);
        noteText.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 13);
        noteText.setLineSpacing(dp(1), 1f);
        noteText.setTextColor(Theme.getColor(Theme.key_dialogTextGray3, resourcesProvider));
        noteText.setText(getString(R.string.CGNB_BadgeLocalNote));
        noteCard.addView(noteText, LayoutHelper.createLinear(0, LayoutHelper.WRAP_CONTENT, 1f));

        container.addView(noteCard, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 18, 0, 18, 20));

        // Primary rounded action button
        ButtonWithCounterView actionButton = new ButtonWithCounterView(context, resourcesProvider).setRound();
        ScaleStateListAnimator.apply(actionButton, 0.02f, 1.5f);
        actionButton.setColor(accentColor);
        if (foregroundColor != 0) {
            actionButton.setTextColor(foregroundColor);
        }
        int actionTextRes;
        if (actionType == ACTION_SUPPORT) {
            actionTextRes = R.string.CGNB_BadgeSupportProject;
        } else if (actionType == ACTION_OPEN_CHAT) {
            actionTextRes = R.string.CGNB_BadgeOpenChat;
        } else {
            actionTextRes = R.string.CGNB_BadgeOpenChannel;
        }
        actionButton.setText(getString(actionTextRes), false);
        actionButton.setOnClickListener(v -> {
            sheet.dismiss();
            if (actionType == ACTION_SUPPORT) {
                CherrygramPreferencesNavigator.INSTANCE.createDonate(fragment);
            } else if (actionType == ACTION_OPEN_CHAT) {
                openChat(fragment);
            } else {
                openChannel(fragment);
            }
        });
        container.addView(actionButton, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 48, 18, 0, 18, 6));

        // Secondary dismiss button
        TextView closeButton = new TextView(context);
        closeButton.setTypeface(AndroidUtilities.bold());
        closeButton.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 14);
        closeButton.setGravity(Gravity.CENTER);
        closeButton.setTextColor(Theme.getColor(Theme.key_dialogTextGray3, resourcesProvider));
        closeButton.setText(getString(R.string.Close));
        closeButton.setBackground(Theme.createRadSelectorDrawable(
                Theme.multAlpha(Theme.getColor(Theme.key_dialogTextGray3, resourcesProvider), 0.12f), 24, 24
        ));
        closeButton.setOnClickListener(v -> sheet.dismiss());
        container.addView(closeButton, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 42, 18, 0, 18, 6));

        // Subtle pop-in animation like emoji status sheet
        haloView.setScaleX(0.6f);
        haloView.setScaleY(0.6f);
        haloView.setAlpha(0f);
        heroIcon.setScaleX(0.65f);
        heroIcon.setScaleY(0.65f);
        heroIcon.setAlpha(0f);
        sheet.setOnShowListener(d -> {
            haloView.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(360).setInterpolator(new OvershootInterpolator(1.25f)).start();
            heroIcon.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(320).setInterpolator(new OvershootInterpolator(1.5f)).start();
        });

        sheet.setCustomView(container);
        fragment.showDialog(sheet);
    }

    private static CharSequence formatDescription(int descRes, String peerName, TextView textView) {
        CharSequence parsed = AndroidUtilities.replaceTags(new SpannableStringBuilder(formatString(descRes, NAME_PLACEHOLDER)));
        SpannableStringBuilder sb = parsed instanceof SpannableStringBuilder
                ? (SpannableStringBuilder) parsed
                : new SpannableStringBuilder(parsed);
        int idx = TextUtils.indexOf(sb, NAME_PLACEHOLDER);
        if (idx >= 0) {
            CharSequence safeName = peerName;
            try {
                safeName = Emoji.replaceEmoji(safeName, textView.getPaint().getFontMetricsInt(), false);
            } catch (Exception ignore) {
            }
            sb.replace(idx, idx + NAME_PLACEHOLDER.length(), safeName);
        }
        return sb;
    }

    private static void openChannel(BaseFragment fragment) {
        int currentAccount = fragment.getCurrentAccount();
        MessagesController mc = MessagesController.getInstance(currentAccount);
        if (mc != null) {
            mc.openByUserName(Constants.CG_CHANNEL_USERNAME, fragment, 1);
        } else if (fragment.getParentActivity() != null) {
            Browser.openUrl(fragment.getParentActivity(), Constants.CG_CHANNEL_URL);
        }
    }

    private static void openChat(BaseFragment fragment) {
        int currentAccount = fragment.getCurrentAccount();
        MessagesController mc = MessagesController.getInstance(currentAccount);
        if (mc != null) {
            mc.openByUserName(Constants.CG_CHAT_USERNAME, fragment, 1);
        } else if (fragment.getParentActivity() != null) {
            Browser.openUrl(fragment.getParentActivity(), Constants.CG_CHAT_URL);
        }
    }
}
