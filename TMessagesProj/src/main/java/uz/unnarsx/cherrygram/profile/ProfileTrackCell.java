package uz.unnarsx.cherrygram.profile;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.LocaleController.getString;
import static org.telegram.ui.Components.LayoutHelper.MATCH_PARENT;
import static org.telegram.ui.Components.LayoutHelper.WRAP_CONTENT;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.drawable.Drawable;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.MediaController;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.R;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.BackupImageView;
import org.telegram.ui.Components.CombinedDrawable;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.PlayPauseDrawable;

import uz.unnarsx.cherrygram.core.configs.CherrygramNBConfig;

public final class ProfileTrackCell extends FrameLayout implements Theme.Colorable, NotificationCenter.NotificationCenterDelegate {
    private static final int[] EVENTS = {
        NotificationCenter.messagePlayingDidStart, NotificationCenter.messagePlayingPlayStateChanged,
        NotificationCenter.messagePlayingDidReset, NotificationCenter.messagePlayingProgressDidChanged,
        NotificationCenter.musicListLoaded
    };

    private final Theme.ResourcesProvider resources;
    private final int account;
    private final long dialogId;
    private final LinearLayout card;
    private final LinearLayout metadata;
    private final BackupImageView cover;
    private final TextView title, artist, duration;
    private final ImageView play, next;
    private final PlayPauseDrawable playIcon = new PlayPauseDrawable(20);
    private final View progress;
    private final Paint progressPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private float progressFraction;
    private Drawable placeholder;
    private TLRPC.Document first, displayed;
    private Bitmap embeddedCover;
    private boolean showCover = true;
    private int coverSizeDp = 48;
    private int coverRadiusPx = dp(10);
    private int coverSource = -1;
    private int coverQuality = -1;

    public ProfileTrackCell(Context context, Theme.ResourcesProvider resources, int account, long dialogId, Runnable onPlay) {
        super(context);
        this.resources = resources;
        this.account = account;
        this.dialogId = dialogId;
        card = new LinearLayout(context);
        card.setLayoutDirection(LocaleController.isRTL ? LAYOUT_DIRECTION_RTL : LAYOUT_DIRECTION_LTR);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setPadding(dp(8), 0, dp(8), 0);
        addView(card, LayoutHelper.createFrame(MATCH_PARENT, 64, Gravity.TOP, 14, 8, 14, 6));

        cover = new BackupImageView(context);
        cover.setRoundRadius(coverRadiusPx);
        card.addView(cover, LayoutHelper.createLinear(coverSizeDp, coverSizeDp));

        metadata = new LinearLayout(context);
        metadata.setOrientation(LinearLayout.VERTICAL);
        metadata.setPadding(dp(10), 0, dp(8), 0);
        card.addView(metadata, LayoutHelper.createLinear(0, WRAP_CONTENT, 1f));
        title = label(15);
        title.setTypeface(AndroidUtilities.bold());
        metadata.addView(title, LayoutHelper.createLinear(MATCH_PARENT, 21));
        LinearLayout subtitle = new LinearLayout(context);
        metadata.addView(subtitle, LayoutHelper.createLinear(MATCH_PARENT, 19));
        artist = label(13);
        subtitle.addView(artist, LayoutHelper.createLinear(0, MATCH_PARENT, 1f));
        duration = label(12);
        duration.setTextDirection(TEXT_DIRECTION_LTR);
        duration.setPaddingRelative(dp(4), 0, 0, 0);
        subtitle.addView(duration, LayoutHelper.createLinear(WRAP_CONTENT, MATCH_PARENT));
        // The standard loading indicator animates a shimmer even when playback is paused.
        progress = new View(context) {
            @Override
            protected void onDraw(Canvas canvas) {
                if (progressFraction <= 0f) return;
                float r = getHeight() / 2f;
                canvas.drawRoundRect(0, 0, getWidth() * progressFraction, getHeight(), r, r, progressPaint);
            }
        };
        metadata.addView(progress, LayoutHelper.createLinear(MATCH_PARENT, 2, 0, 4, 0, 0));

        play = new ImageView(context);
        play.setScaleType(ImageView.ScaleType.CENTER);
        play.setImageDrawable(playIcon);
        play.setOnClickListener(v -> onPlay.run());
        card.addView(play, LayoutHelper.createLinear(42, 42));

        next = new ImageView(context);
        next.setImageResource(R.drawable.ic_action_next);
        next.setPadding(dp(10), dp(10), dp(10), dp(10));
        next.setContentDescription(getString(R.string.Next));
        next.setOnClickListener(v -> {
            if (activeTrack() != null) MediaController.getInstance().playNextMessage();
        });
        card.addView(next, LayoutHelper.createLinear(42, 42));
        applySettings();
        updateColors();
    }

    private TextView label(int size) {
        TextView view = new TextView(getContext());
        view.setTextSize(TypedValue.COMPLEX_UNIT_DIP, size);
        view.setSingleLine();
        view.setEllipsize(TextUtils.TruncateAt.END);
        view.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        return view;
    }

    private void createPlaceholder() {
        int accent = Theme.getColor(Theme.key_windowBackgroundWhiteBlueHeader, resources);
        Drawable note = getResources().getDrawable(R.drawable.filled_widget_music).mutate();
        note.setColorFilter(accent, PorterDuff.Mode.SRC_IN);
        CombinedDrawable fallback = new CombinedDrawable(Theme.createRoundRectDrawable(coverRadiusPx, Theme.multAlpha(accent, .12f)), note);
        int iconSize = dp(Math.max(20, Math.round(coverSizeDp * 0.54f)));
        fallback.setIconSize(iconSize, iconSize);
        placeholder = fallback;
    }

    private void applySettings() {
        boolean newShowCover = CherrygramNBConfig.INSTANCE.getProfileMusicShowCover();
        int newSizeDp = ProfileMusicCoverHelper.getCoverSizeDp();
        int newRadiusPx = ProfileMusicCoverHelper.getCoverRadiusPx(newSizeDp);
        int newSource = ProfileMusicCoverHelper.getCoverSource();
        int newQuality = ProfileMusicCoverHelper.getCoverQuality();
        boolean showDuration = CherrygramNBConfig.INSTANCE.getProfileMusicShowDuration();
        boolean showProgress = CherrygramNBConfig.INSTANCE.getProfileMusicShowProgress();

        boolean coverChanged = newShowCover != showCover
                || newSizeDp != coverSizeDp
                || newRadiusPx != coverRadiusPx
                || newSource != coverSource
                || newQuality != coverQuality;

        showCover = newShowCover;
        coverSizeDp = newSizeDp;
        coverRadiusPx = newRadiusPx;
        coverSource = newSource;
        coverQuality = newQuality;

        cover.setVisibility(showCover ? VISIBLE : GONE);
        cover.setRoundRadius(coverRadiusPx);
        LinearLayout.LayoutParams coverLp = (LinearLayout.LayoutParams) cover.getLayoutParams();
        int sizePx = dp(coverSizeDp);
        if (coverLp != null && (coverLp.width != sizePx || coverLp.height != sizePx)) {
            coverLp.width = sizePx;
            coverLp.height = sizePx;
            cover.setLayoutParams(coverLp);
        }

        FrameLayout.LayoutParams cardLp = (FrameLayout.LayoutParams) card.getLayoutParams();
        int cardHeightPx = dp(Math.max(64, coverSizeDp + 16));
        if (cardLp != null && cardLp.height != cardHeightPx) {
            cardLp.height = cardHeightPx;
            card.setLayoutParams(cardLp);
        }

        metadata.setPaddingRelative(showCover ? dp(10) : dp(4), 0, dp(8), 0);
        duration.setVisibility(showDuration ? VISIBLE : GONE);
        progress.setVisibility(showProgress ? VISIBLE : GONE);

        if (coverChanged) {
            createPlaceholder();
            if (displayed != null) {
                loadCover();
            }
        }
    }

    @Override
    public void updateColors() {
        int accent = Theme.getColor(Theme.key_windowBackgroundWhiteBlueHeader, resources);
        int secondary = Theme.getColor(Theme.key_windowBackgroundWhiteGrayText, resources);
        card.setBackground(Theme.createRoundRectDrawable(dp(16), Theme.multAlpha(accent, .085f)));
        title.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText, resources));
        artist.setTextColor(secondary);
        duration.setTextColor(secondary);
        progress.setBackground(Theme.createRoundRectDrawable(dp(1), Theme.multAlpha(accent, .16f)));
        progressPaint.setColor(accent);
        playIcon.setColor(Theme.getColor(Theme.key_featuredStickers_buttonText, resources));
        play.setBackground(Theme.createSimpleSelectorCircleDrawable(dp(42),
                Theme.getColor(Theme.key_featuredStickers_addButton, resources),
                Theme.getColor(Theme.key_featuredStickers_addButtonPressed, resources)));
        next.setColorFilter(accent, PorterDuff.Mode.SRC_IN);
        next.setBackground(Theme.createSelectorDrawable(Theme.getColor(Theme.key_listSelector, resources), 1, dp(20)));
        createPlaceholder();
        if (displayed != null && embeddedCover == null) loadCover();
    }

    public void bind(TLRPC.Document track) {
        first = track;
        applySettings();
        updateState(false);
    }

    public static boolean matches(MessagesController.SavedMusicList list, int account, long dialogId, TLRPC.Document track) {
        return list != null && list.currentAccount == account && list.dialogId == dialogId
                && track != null && list.getFirstDocument() != null && list.getFirstDocument().id == track.id;
    }

    private MessageObject activeTrack() {
        MediaController player = MediaController.getInstance();
        if (!matches(player.currentSavedMusicList, account, dialogId, first)) return null;
        MessageObject track = player.getPlayingMessageObject();
        return track != null && track.currentAccount == account && track.getDialogId() == dialogId && track.isMusic() ? track : null;
    }

    private void updateState(boolean animated) {
        if (first == null) return;
        MediaController player = MediaController.getInstance();
        MessageObject active = activeTrack();
        TLRPC.Document document = active == null ? first : active.getDocument();
        if (document == null) return;
        Bitmap embedded = active == null ? null : ProfileMusicCoverHelper.getPreferredEmbeddedCover(player.getAudioInfo());
        if (displayed == null || displayed.id != document.id) {
            displayed = document;
            title.setText(MessageObject.getMusicTitle(document, true));
            artist.setText(MessageObject.getMusicAuthor(document, true));
            int seconds = (int) MessageObject.getDocumentDuration(document);
            duration.setText(seconds > 0 ? AndroidUtilities.formatShortDuration(seconds) : "");
            embeddedCover = embedded;
            loadCover();
        } else if (embedded != embeddedCover) {
            embeddedCover = embedded;
            loadCover();
        }
        boolean playing = active != null && !player.isMessagePaused();
        playIcon.setPause(playing, animated);
        play.setContentDescription(getString(playing ? R.string.AccActionPause : R.string.AccActionPlay));
        next.setVisibility(active != null && player.currentSavedMusicList != null && player.currentSavedMusicList.list.size() > 1 ? VISIBLE : GONE);
        setProgress(active == null ? 0f : active.audioProgress);
    }

    private void setProgress(float fraction) {
        fraction = Math.max(0f, Math.min(1f, fraction));
        int width = progress.getWidth();
        if (width > 0 && Math.round(width * progressFraction) == Math.round(width * fraction)) return;
        progressFraction = fraction;
        progress.invalidate();
    }

    private void loadCover() {
        if (!showCover) {
            cover.setImageDrawable(null);
            return;
        }
        if (placeholder == null) {
            createPlaceholder();
        }
        MessageObject active = activeTrack();
        Object parentObject = active != null ? active : displayed;
        ProfileMusicCoverHelper.bindTrackCover(cover, displayed, parentObject, embeddedCover, placeholder);
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        NotificationCenter center = NotificationCenter.getInstance(account);
        for (int event : EVENTS) center.addObserver(this, event);
        applySettings();
        updateState(false);
    }

    @Override
    protected void onDetachedFromWindow() {
        NotificationCenter center = NotificationCenter.getInstance(account);
        for (int event : EVENTS) center.removeObserver(this, event);
        super.onDetachedFromWindow();
    }

    @Override
    public void didReceivedNotification(int id, int account, Object... args) {
        if (id == NotificationCenter.messagePlayingProgressDidChanged) {
            MessageObject track = activeTrack();
            if (track != null) {
                Bitmap embedded = ProfileMusicCoverHelper.getPreferredEmbeddedCover(MediaController.getInstance().getAudioInfo());
                if (embedded != embeddedCover) {
                    embeddedCover = embedded;
                    loadCover();
                }
                setProgress(track.audioProgress);
            }
        } else {
            updateState(true);
        }
    }
}
