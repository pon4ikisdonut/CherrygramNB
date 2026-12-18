package uz.unnarsx.cherrygram.chats.ui;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.widget.ScrollView;

import androidx.annotation.RequiresApi;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ImageReceiver;
import org.telegram.messenger.MessageObject;
import org.telegram.ui.ActionBar.ActionBarPopupWindow;
import org.telegram.ui.Cells.ChatMessageCell;
import org.telegram.ui.Components.AnimatedFileDrawable;
import org.telegram.ui.Components.ChatScrimPopupContainerLayout;
import org.telegram.ui.Components.RLottieDrawable;
import org.telegram.ui.Components.ReactionsContainerLayout;

import java.util.ArrayList;

import uz.unnarsx.cherrygram.core.configs.CherrygramMessagesConfig;

/** Full-window menu. The preview and the actions scroll independently on short screens. */
@RequiresApi(30)
public final class MessageMenuLayout extends ViewGroup {
    private final ReactionsContainerLayout reactions;
    private final ActionBarPopupWindow.ActionBarPopupWindowLayout actions;
    private final ScrollView scroller;
    private final Preview preview;
    private final boolean outgoing;
    private final int[] location = new int[2];
    private int leftInset, topInset, rightInset, bottomInset;

    public MessageMenuLayout(ChatScrimPopupContainerLayout container, ChatMessageCell source,
                             ReactionsContainerLayout reactions,
                             ActionBarPopupWindow.ActionBarPopupWindowLayout actions) {
        super(container.getContext());
        this.actions = actions;
        this.reactions = reactions;
        outgoing = source.getMessageObject().isOutOwner();
        preview = new Preview(getContext(), source);
        scroller = new ScrollView(getContext());
        scroller.setVerticalScrollBarEnabled(false);
        scroller.setOverScrollMode(OVER_SCROLL_IF_CONTENT_SCROLLS);
        scroller.addView(preview, new ScrollView.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        addView(scroller);
        addView(actions);
        container.setPopupWindowLayout(actions);
        if (reactions != null) {
            reactions.setMirrorX(!outgoing);
            reactions.setChatScrimView(container);
            addView(reactions, new LayoutParams(LayoutParams.WRAP_CONTENT, dp(74) + (int) reactions.getTopOffset()));
        }
        topInset = AndroidUtilities.statusBarHeight;
        bottomInset = AndroidUtilities.navigationBarHeight;
    }

    @Override
    public WindowInsets onApplyWindowInsets(WindowInsets insets) {
        android.graphics.Insets bars = insets.getInsets(WindowInsets.Type.systemBars()
                | WindowInsets.Type.displayCutout() | WindowInsets.Type.ime());
        if (leftInset != bars.left || topInset != bars.top || rightInset != bars.right || bottomInset != bars.bottom) {
            leftInset = bars.left;
            topInset = bars.top;
            rightInset = bars.right;
            bottomInset = bars.bottom;
            requestLayout();
        }
        return insets;
    }

    private static int exact(int size) {
        return MeasureSpec.makeMeasureSpec(Math.max(0, size), MeasureSpec.EXACTLY);
    }

    private static int atMost(int size) {
        return MeasureSpec.makeMeasureSpec(Math.max(0, size), MeasureSpec.AT_MOST);
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        int width = MeasureSpec.getSize(widthSpec);
        int height = MeasureSpec.getSize(heightSpec);
        int available = Math.max(0, height - topInset - bottomInset - dp(16));
        int innerWidth = Math.max(1, width - leftInset - rightInset - dp(20));
        if (reactions != null) {
            int reactionWidth = Math.min(innerWidth, Math.min(dp(340), reactions.getTotalWidth() + dp(16)));
            reactions.measure(exact(reactionWidth), exact(reactions.getLayoutParams().height));
            available = Math.max(0, available - reactions.getMeasuredHeight() + dp(8));
        }
        // Keep at least two actions reachable even with the keyboard open.
        int maxPreview = Math.max(0, Math.min(available / 2, available - dp(112)));
        scroller.measure(exact(Math.min(innerWidth, preview.bounds.width())), atMost(maxPreview));
        actions.measure(atMost(Math.min(innerWidth, dp(320))), atMost(available - scroller.getMeasuredHeight()));
        setMeasuredDimension(width, height);
    }

    private void place(View child, int top) {
        int left = outgoing ? getWidth() - rightInset - dp(10) - child.getMeasuredWidth() : leftInset + dp(10);
        child.layout(left, top, left + child.getMeasuredWidth(), top + child.getMeasuredHeight());
    }

    @Override
    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        getLocationOnScreen(location);
        int above = reactions == null ? 0 : reactions.getMeasuredHeight() - dp(8);
        int maxTop = getHeight() - bottomInset - dp(8) - actions.getMeasuredHeight() - scroller.getMeasuredHeight();
        int top = Math.max(topInset + dp(8) + above, Math.min(maxTop, preview.anchorTop - location[1]));
        if (reactions != null) place(reactions, top - above);
        place(scroller, top);
        place(actions, scroller.getBottom());
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        requestApplyInsets();
        setAlpha(0f);
        setTranslationY(dp(8));
        animate().alpha(1f).translationY(0).setDuration(180).start();
    }

    /** Draw the bound cells directly. Animated media is snapshotted double-buffered on the UI thread
     *  so the popup window's RenderThread never reads AnimatedFileDrawable/RLottieDrawable buffers
     *  that the chat list underneath recycles and overwrites on its decode thread. */
    private static final class Preview extends View {
        private static final int MAX_SNAPSHOT_PIXELS = 1280 * 1280;

        private final ArrayList<ChatMessageCell> cells = new ArrayList<>();
        private final ArrayList<MessageObject> messages = new ArrayList<>();
        private final ArrayList<AnimatedFileDrawable> registeredAnimations = new ArrayList<>();
        private final Rect bounds = new Rect();
        private final RectF snapshotDst = new RectF();
        private final Paint snapshotPaint = new Paint(Paint.FILTER_BITMAP_FLAG);
        private final int anchorTop;

        private final Bitmap[] lastAnimatedBitmaps;
        private final Bitmap[] lastLottieBitmaps;
        private final int[] lastLottieFrames;

        private final Bitmap[] snapshots = new Bitmap[2];
        private int frontIndex;
        private int lastViewW;
        private int lastViewH;
        private boolean hasValidSnapshot;
        private boolean snapshotDirty = true;
        private boolean hasAnimatedMedia;
        private boolean hasPotentialAnimation;
        private boolean attached;
        private boolean frameWatcherScheduled;

        private final Runnable frameWatcher = new Runnable() {
            @Override
            public void run() {
                frameWatcherScheduled = false;
                if (!attached) return;
                boolean newlyAnimated = syncRegisteredAnimations();
                if (hasAnimatedMedia && (newlyAnimated || !hasValidSnapshot || hasFrameChanged())) {
                    snapshotDirty = true;
                    invalidate();
                }
                if (hasPotentialAnimation) {
                    scheduleFrameWatcher();
                }
            }
        };

        Preview(Context context, ChatMessageCell source) {
            super(context);
            MessageObject.GroupedMessages group = source.getCurrentMessagesGroup();
            if (group != null && CherrygramMessagesConfig.INSTANCE.getMsgMenuShowWholeAlbum()
                    && source.getParent() instanceof ViewGroup) {
                ViewGroup list = (ViewGroup) source.getParent();
                for (int i = 0; i < list.getChildCount(); i++) {
                    View row = list.getChildAt(i);
                    if (row instanceof ChatMessageCell) {
                        ChatMessageCell cell = (ChatMessageCell) row;
                        if (cell.getCurrentMessagesGroup() == group && !cell.isSuppressed()) include(cell);
                    }
                }
            }
            if (cells.isEmpty()) include(source);
            int count = cells.size();
            lastAnimatedBitmaps = new Bitmap[count];
            lastLottieBitmaps = new Bitmap[count];
            lastLottieFrames = new int[count];
            for (int i = 0; i < count; i++) {
                if (mayHaveAnimatedMedia(cells.get(i))) {
                    hasPotentialAnimation = true;
                    break;
                }
            }
            syncHasAnimatedMedia();
            int[] location = new int[2];
            source.getLocationOnScreen(location);
            anchorTop = location[1] - source.getTop() + bounds.top;
            bounds.inset(-dp(3), 0);
        }

        private void include(ChatMessageCell cell) {
            cells.add(cell);
            messages.add(cell.getMessageObject());
            bounds.union(cell.getLeft() + cell.getBackgroundDrawableLeft(), cell.getTop(),
                    cell.getLeft() + cell.getBackgroundDrawableRight(), cell.getBottom());
        }

        private static boolean mayHaveAnimatedMedia(ChatMessageCell cell) {
            ImageReceiver image = cell.getPhotoImage();
            if (image != null && (image.getAnimation() != null || image.getLottieAnimation() != null)) {
                return true;
            }
            MessageObject msg = cell.getMessageObject();
            return msg != null && (msg.isGif() || msg.isVideo() || msg.isRoundVideo()
                    || msg.isAnimatedSticker() || msg.isLivePhoto() || msg.isAnimatedEmoji());
        }

        private void syncHasAnimatedMedia() {
            for (int i = 0; i < cells.size(); i++) {
                ChatMessageCell cell = cells.get(i);
                if (cell.getMessageObject() != messages.get(i) || cell.isSuppressed()) continue;
                ImageReceiver image = cell.getPhotoImage();
                if (image != null && (image.getAnimation() != null || image.getLottieAnimation() != null)) {
                    hasAnimatedMedia = true;
                    hasPotentialAnimation = true;
                    return;
                }
            }
        }

        private boolean syncRegisteredAnimations() {
            boolean wasAnimated = hasAnimatedMedia;
            for (int i = 0; i < cells.size(); i++) {
                ChatMessageCell cell = cells.get(i);
                if (cell.getMessageObject() != messages.get(i) || cell.isSuppressed()) continue;
                ImageReceiver image = cell.getPhotoImage();
                if (image == null) continue;
                AnimatedFileDrawable anim = image.getAnimation();
                if (anim != null) {
                    hasAnimatedMedia = true;
                    hasPotentialAnimation = true;
                    if (attached && !registeredAnimations.contains(anim)) {
                        anim.addSecondParentView(this);
                        registeredAnimations.add(anim);
                    }
                }
                if (image.getLottieAnimation() != null) {
                    hasAnimatedMedia = true;
                    hasPotentialAnimation = true;
                }
            }
            return !wasAnimated && hasAnimatedMedia;
        }

        private void scheduleFrameWatcher() {
            if (attached && !frameWatcherScheduled) {
                frameWatcherScheduled = true;
                postOnAnimation(frameWatcher);
            }
        }

        @Override
        protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            attached = true;
            if (syncRegisteredAnimations()) {
                snapshotDirty = true;
                invalidate();
            }
            if (hasPotentialAnimation) {
                scheduleFrameWatcher();
            }
        }

        @Override
        protected void onDetachedFromWindow() {
            attached = false;
            frameWatcherScheduled = false;
            removeCallbacks(frameWatcher);
            for (int i = 0; i < registeredAnimations.size(); i++) {
                registeredAnimations.get(i).removeSecondParentView(this);
            }
            registeredAnimations.clear();
            // Drop references instead of recycling synchronously in case RenderThread still holds them.
            snapshots[0] = null;
            snapshots[1] = null;
            hasValidSnapshot = false;
            super.onDetachedFromWindow();
        }

        private boolean hasMatchedCell() {
            for (int i = 0; i < cells.size(); i++) {
                ChatMessageCell cell = cells.get(i);
                if (cell.getMessageObject() == messages.get(i) && !cell.isSuppressed()) {
                    return true;
                }
            }
            return false;
        }

        private boolean hasFrameChanged() {
            for (int i = 0; i < cells.size(); i++) {
                ChatMessageCell cell = cells.get(i);
                if (cell.getMessageObject() != messages.get(i) || cell.isSuppressed()) continue;
                ImageReceiver image = cell.getPhotoImage();
                if (image == null) continue;
                AnimatedFileDrawable anim = image.getAnimation();
                if (anim != null) {
                    if (anim.getAnimatedBitmap() != lastAnimatedBitmaps[i]) {
                        return true;
                    }
                } else if (lastAnimatedBitmaps[i] != null) {
                    return true;
                }
                RLottieDrawable lottie = image.getLottieAnimation();
                if (lottie != null) {
                    if (lottie.getAnimatedBitmap() != lastLottieBitmaps[i]
                            || lottie.getCurrentFrame() != lastLottieFrames[i]) {
                        return true;
                    }
                } else if (lastLottieBitmaps[i] != null) {
                    return true;
                }
            }
            return false;
        }

        private void recordFrameState() {
            for (int i = 0; i < cells.size(); i++) {
                ChatMessageCell cell = cells.get(i);
                if (cell.getMessageObject() != messages.get(i) || cell.isSuppressed()) {
                    lastAnimatedBitmaps[i] = null;
                    lastLottieBitmaps[i] = null;
                    lastLottieFrames[i] = 0;
                    continue;
                }
                ImageReceiver image = cell.getPhotoImage();
                AnimatedFileDrawable anim = image != null ? image.getAnimation() : null;
                lastAnimatedBitmaps[i] = anim != null ? anim.getAnimatedBitmap() : null;
                RLottieDrawable lottie = image != null ? image.getLottieAnimation() : null;
                if (lottie != null) {
                    lastLottieBitmaps[i] = lottie.getAnimatedBitmap();
                    lastLottieFrames[i] = lottie.getCurrentFrame();
                } else {
                    lastLottieBitmaps[i] = null;
                    lastLottieFrames[i] = 0;
                }
            }
        }

        private boolean renderSnapshot(int w, int h) {
            if (!hasMatchedCell()) {
                snapshotDirty = false;
                return hasValidSnapshot;
            }
            double pixels = (double) w * h;
            float snapshotScale = pixels > MAX_SNAPSHOT_PIXELS
                    ? (float) Math.sqrt(MAX_SNAPSHOT_PIXELS / pixels)
                    : 1f;
            int snapW = Math.max(1, Math.round(w * snapshotScale));
            int snapH = Math.max(1, Math.round(h * snapshotScale));
            boolean sizeChanged = snapshots[0] == null || snapshots[1] == null
                    || snapshots[0].getWidth() != snapW || snapshots[0].getHeight() != snapH;
            if (sizeChanged) {
                try {
                    snapshots[0] = Bitmap.createBitmap(snapW, snapH, Bitmap.Config.ARGB_8888);
                    snapshots[1] = Bitmap.createBitmap(snapW, snapH, Bitmap.Config.ARGB_8888);
                } catch (OutOfMemoryError e) {
                    snapshots[0] = null;
                    snapshots[1] = null;
                    hasValidSnapshot = false;
                    return false;
                }
                frontIndex = 0;
                hasValidSnapshot = false;
            }
            int targetIndex = hasValidSnapshot ? 1 - frontIndex : frontIndex;
            Bitmap target = snapshots[targetIndex];
            target.eraseColor(Color.TRANSPARENT);
            Canvas snapshotCanvas = new Canvas(target);
            float drawScale = snapW / (float) Math.max(1, bounds.width());
            drawCells(snapshotCanvas, drawScale, true);
            recordFrameState();
            frontIndex = targetIndex;
            lastViewW = w;
            lastViewH = h;
            hasValidSnapshot = true;
            snapshotDirty = false;
            return true;
        }

        private void drawCells(Canvas canvas, float scale, boolean toBitmap) {
            int rootSave = canvas.save();
            canvas.scale(scale, scale);
            canvas.translate(-bounds.left, -bounds.top);
            for (int i = 0; i < cells.size(); i++) {
                ChatMessageCell cell = cells.get(i);
                if (cell.getMessageObject() != messages.get(i) || cell.isSuppressed()) continue;
                boolean wasDrawingToBitmap = cell.drawingToBitmap;
                if (toBitmap) {
                    cell.drawingToBitmap = true;
                }
                int save = canvas.save();
                try {
                    canvas.translate(cell.getLeft(), cell.getTop());
                    if (cell.drawBackgroundInParent() && cell.getCurrentPosition() == null) {
                        canvas.save();
                        canvas.translate(0, cell.getPaddingTop());
                        cell.drawBackgroundInternal(canvas, true);
                        canvas.restore();
                    }
                    cell.draw(canvas);
                    canvas.translate(0, cell.getPaddingTop());
                    if (cell.hasOutboundsContent()) cell.drawOutboundsContent(canvas);
                    MessageObject.GroupedMessagePosition position = cell.getCurrentPosition();
                    if (position != null) {
                        if (position.minX == 0 && position.minY == 0) cell.drawNamesLayout(canvas, cell.getParentDrawAlpha());
                        if (position.last) cell.drawTime(canvas, cell.getParentDrawAlpha(), true);
                        if ((position.flags & cell.captionFlag()) != 0) {
                            cell.drawCaptionLayout(canvas, (position.flags & MessageObject.POSITION_FLAG_LEFT) == 0, cell.getParentDrawAlpha());
                        }
                    }
                } finally {
                    canvas.restoreToCount(save);
                    if (toBitmap) {
                        cell.drawingToBitmap = wasDrawingToBitmap;
                    }
                }
            }
            canvas.restoreToCount(rootSave);
        }

        @Override
        protected void onMeasure(int widthSpec, int heightSpec) {
            int width = MeasureSpec.getSize(widthSpec);
            setMeasuredDimension(width, Math.round(bounds.height() * width / (float) Math.max(1, bounds.width())));
        }

        @Override
        protected void onDraw(Canvas canvas) {
            int w = getWidth();
            int h = getHeight();
            if (w <= 0 || h <= 0) return;
            syncRegisteredAnimations();
            if (!hasAnimatedMedia) {
                drawCells(canvas, w / (float) Math.max(1, bounds.width()), false);
                return;
            }
            if (!hasValidSnapshot || snapshotDirty || w != lastViewW || h != lastViewH || hasFrameChanged()) {
                if (!renderSnapshot(w, h)) {
                    drawCells(canvas, w / (float) Math.max(1, bounds.width()), false);
                    return;
                }
            }
            Bitmap bitmap = snapshots[frontIndex];
            if (bitmap == null) return;
            if (bitmap.getWidth() == w && bitmap.getHeight() == h) {
                canvas.drawBitmap(bitmap, 0, 0, null);
            } else {
                snapshotDst.set(0, 0, w, h);
                canvas.drawBitmap(bitmap, null, snapshotDst, snapshotPaint);
            }
        }
    }
}
