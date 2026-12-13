package uz.unnarsx.cherrygram.chats.ui;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Rect;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.widget.ScrollView;

import androidx.annotation.RequiresApi;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.MessageObject;
import org.telegram.ui.ActionBar.ActionBarPopupWindow;
import org.telegram.ui.Cells.ChatMessageCell;
import org.telegram.ui.Components.ChatScrimPopupContainerLayout;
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

    /** Draw the bound cells directly. No screen-sized bitmap or change to the original row's visibility. */
    private static final class Preview extends View {
        private final ArrayList<ChatMessageCell> cells = new ArrayList<>();
        private final ArrayList<MessageObject> messages = new ArrayList<>();
        private final Rect bounds = new Rect();
        private final int anchorTop;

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

        @Override
        protected void onMeasure(int widthSpec, int heightSpec) {
            int width = MeasureSpec.getSize(widthSpec);
            setMeasuredDimension(width, Math.round(bounds.height() * width / (float) Math.max(1, bounds.width())));
        }

        @Override
        protected void onDraw(Canvas canvas) {
            float scale = getWidth() / (float) Math.max(1, bounds.width());
            canvas.scale(scale, scale);
            canvas.translate(-bounds.left, -bounds.top);
            for (int i = 0; i < cells.size(); i++) {
                ChatMessageCell cell = cells.get(i);
                if (cell.getMessageObject() != messages.get(i) || cell.isSuppressed()) continue;
                int save = canvas.save();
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
                canvas.restoreToCount(save);
            }
        }
    }
}
