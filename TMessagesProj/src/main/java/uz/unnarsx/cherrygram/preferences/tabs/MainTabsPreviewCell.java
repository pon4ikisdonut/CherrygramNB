/**
 * This is the source code of Cherrygram for Android.
 * It is licensed under GNU GPL v. 2 or later.
 * You should have received a copy of the license in this archive (see LICENSE).
 * Please, be respectful and credit the original author if you use this code.
 *
 * Copyright github.com/arsLan4k1390, 2022-2026.
 */

package uz.unnarsx.cherrygram.preferences.tabs;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.content.Context;
import android.os.SystemClock;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;

import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.CubicBezierInterpolator;
import org.telegram.ui.Components.glass.GlassTabView;

import java.util.ArrayList;
import java.util.List;

import me.vkryl.android.animator.FactorAnimator;
import uz.unnarsx.cherrygram.core.ui.mainTabs.MainTabsManager;

public class MainTabsPreviewCell extends ViewGroup implements FactorAnimator.Target {

    public GlassTabView[] tabs;

    private List<MainTabsManager.Tab> allTabs;
    private final ArrayList<MainTabsManager.Tab> displayedTabs = new ArrayList<>();
    private Theme.ResourcesProvider resourceProvider;
    private int currentAccount;
    private boolean fromSettings;
    private boolean showSearch;
    private boolean editMode;
    private Runnable onTabsChangedListener;

    private final int touchSlop;
    private float downX;
    private float downY;
    private float lastX;
    private boolean moved;
    private View touchedView;
    private View dragView;
    private int dragIndex = -1;
    private int targetIndex = -1;
    private float grabOffset;

    private final Runnable longPressRunnable = this::startDrag;

    public MainTabsPreviewCell(Context context) {
        super(context);
        touchSlop = ViewConfiguration.get(context).getScaledTouchSlop();
        setClipChildren(false);
        setClipToPadding(false);
    }

    @Override
    public void onFactorChanged(int id, float factor, float fraction, FactorAnimator callee) {
    }

    public void setEditMode(boolean editMode) {
        this.editMode = editMode;
    }

    public void setOnTabsChangedListener(Runnable listener) {
        this.onTabsChangedListener = listener;
    }

    public void setTabs(
            List<MainTabsManager.Tab> tabsList,
            Context context,
            Theme.ResourcesProvider resourceProvider,
            int currentAccount,
            boolean fromSettings,
            boolean showSearch
    ) {
        this.allTabs = tabsList;
        this.resourceProvider = resourceProvider;
        this.currentAccount = currentAccount;
        this.fromSettings = fromSettings;
        this.showSearch = showSearch;
        rebuildViews(context);
    }

    public void refreshVisualStates() {
        for (int i = 0; i < getChildCount() && i < displayedTabs.size(); i++) {
            View child = getChildAt(i);
            MainTabsManager.Tab tab = displayedTabs.get(i);
            if (child instanceof GlassTabView tabView) {
                tabView.setEnabledVisual(tab.enabled || tab.type == MainTabsManager.TabType.CHATS);
                tabView.setSelected(tab.type == MainTabsManager.TabType.CHATS, false);
            }
        }
        invalidate();
    }

    private void rebuildViews(Context context) {
        cancelDragState();
        removeAllViews();
        displayedTabs.clear();

        if (allTabs == null || context == null) {
            tabs = new GlassTabView[0];
            requestLayout();
            return;
        }

        final boolean newsAllowed = MainTabsManager.isNewsAllowed(currentAccount);
        for (MainTabsManager.Tab tab : allTabs) {
            if (tab.type == MainTabsManager.TabType.NEWS && !newsAllowed && !tab.enabled) {
                continue;
            }
            displayedTabs.add(tab);
        }

        tabs = new GlassTabView[displayedTabs.size()];
        for (int i = 0; i < displayedTabs.size(); i++) {
            final MainTabsManager.Tab tab = displayedTabs.get(i);
            final boolean showSearchView = tab.type == MainTabsManager.TabType.SEARCH ? true : showSearch;
            final GlassTabView tabView = MainTabsManager.INSTANCE.createTabView(
                    context,
                    resourceProvider,
                    currentAccount,
                    tab.type,
                    fromSettings,
                    showSearchView
            );
            tabView.setSelected(tab.type == MainTabsManager.TabType.CHATS, false);
            tabView.setEnabledVisual(tab.enabled || tab.type == MainTabsManager.TabType.CHATS);
            tabView.setClickable(false);
            tabView.setFocusable(false);
            tabView.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
            tabs[i] = tabView;
            addView(tabView);
        }
        requestLayout();
        invalidate();
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        final int widthMode = MeasureSpec.getMode(widthMeasureSpec);
        final int heightMode = MeasureSpec.getMode(heightMeasureSpec);
        final int width = widthMode == MeasureSpec.UNSPECIFIED ? dp(320) : MeasureSpec.getSize(widthMeasureSpec);
        final int height = heightMode == MeasureSpec.UNSPECIFIED ? dp(48) : MeasureSpec.getSize(heightMeasureSpec);

        final int availableWidth = Math.max(0, width - getPaddingLeft() - getPaddingRight());
        final int availableHeight = Math.max(0, height - getPaddingTop() - getPaddingBottom());
        final int count = getChildCount();

        if (count > 0) {
            final float[] textSizes = {11f, 10f, 9f, 8f};
            final int tabWidth = availableWidth / count;
            final int maxTextWidth = Math.max(0, tabWidth - dp(4));

            float chosenSize = textSizes[textSizes.length - 1];
            for (float candidate : textSizes) {
                boolean fits = true;
                for (int i = 0; i < count; i++) {
                    View child = getChildAt(i);
                    if (child instanceof GlassTabView tabView) {
                        if (tabView.measureTextWidth(candidate) > maxTextWidth) {
                            fits = false;
                            break;
                        }
                    }
                }
                if (fits) {
                    chosenSize = candidate;
                    break;
                }
            }

            int used = 0;
            for (int i = 0; i < count; i++) {
                View child = getChildAt(i);
                if (child instanceof GlassTabView tabView) {
                    tabView.setTextSizeDp(chosenSize);
                }
                int w = (i == count - 1) ? (availableWidth - used) : tabWidth;
                used += w;
                child.measure(
                        MeasureSpec.makeMeasureSpec(Math.max(0, w), MeasureSpec.EXACTLY),
                        MeasureSpec.makeMeasureSpec(availableHeight, MeasureSpec.EXACTLY)
                );
            }
        }

        setMeasuredDimension(width, height);
    }

    @Override
    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        int x = getPaddingLeft();
        final int top = getPaddingTop();
        final int count = getChildCount();
        for (int i = 0; i < count; i++) {
            View child = getChildAt(i);
            final int cw = child.getMeasuredWidth();
            final int ch = child.getMeasuredHeight();
            child.layout(x, top, x + cw, top + ch);
            x += cw;
        }
    }

    private View findTabAt(float x) {
        for (int i = 0; i < getChildCount(); i++) {
            View child = getChildAt(i);
            if (x >= child.getLeft() && x <= child.getRight()) {
                return child;
            }
        }
        return null;
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent ev) {
        if (!editMode || getChildCount() == 0) {
            return super.dispatchTouchEvent(ev);
        }

        switch (ev.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = lastX = ev.getX();
                downY = ev.getY();
                moved = false;
                touchedView = findTabAt(downX);
                removeCallbacks(longPressRunnable);
                if (touchedView != null) {
                    postDelayed(longPressRunnable, ViewConfiguration.getLongPressTimeout());
                }
                return touchedView != null || super.dispatchTouchEvent(ev);

            case MotionEvent.ACTION_MOVE:
                lastX = ev.getX();
                if (dragView != null) {
                    updateDrag();
                    return true;
                }
                if (!moved && (Math.abs(ev.getX() - downX) > touchSlop || Math.abs(ev.getY() - downY) > touchSlop)) {
                    moved = true;
                    removeCallbacks(longPressRunnable);
                }
                return touchedView != null || super.dispatchTouchEvent(ev);

            case MotionEvent.ACTION_UP:
                removeCallbacks(longPressRunnable);
                if (dragView != null) {
                    endDrag();
                    return true;
                }
                if (!moved && touchedView != null && findTabAt(ev.getX()) == touchedView) {
                    toggleTab(touchedView);
                }
                touchedView = null;
                return true;

            case MotionEvent.ACTION_CANCEL:
                removeCallbacks(longPressRunnable);
                if (dragView != null) {
                    endDrag();
                    return true;
                }
                touchedView = null;
                return super.dispatchTouchEvent(ev);
        }

        return super.dispatchTouchEvent(ev);
    }

    private void toggleTab(View view) {
        final int index = indexOfChild(view);
        if (index < 0 || index >= displayedTabs.size()) {
            return;
        }
        final MainTabsManager.Tab tab = displayedTabs.get(index);
        if (tab.type == MainTabsManager.TabType.CHATS) {
            performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
            view.animate().cancel();
            view.animate().scaleX(0.92f).scaleY(0.92f).setDuration(80).withEndAction(() ->
                    view.animate().scaleX(1f).scaleY(1f).setDuration(120).start()
            ).start();
            return;
        }
        tab.enabled = !tab.enabled;
        performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
        if (view instanceof GlassTabView tabView) {
            tabView.setEnabledVisual(tab.enabled);
        }
        saveAndNotify();
    }

    private void startDrag() {
        if (touchedView == null || moved || indexOfChild(touchedView) < 0) {
            return;
        }
        dragView = touchedView;
        dragIndex = targetIndex = indexOfChild(dragView);
        if (getParent() != null) {
            getParent().requestDisallowInterceptTouchEvent(true);
        }
        grabOffset = lastX - dragView.getLeft();
        dragView.setTranslationZ(dp(8));
        dragView.animate()
                .scaleX(1.08f)
                .scaleY(1.08f)
                .setDuration(150)
                .setInterpolator(CubicBezierInterpolator.EASE_OUT_QUINT)
                .start();
        performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
    }

    private void updateDrag() {
        if (dragView == null) {
            return;
        }
        final float minLeft = getPaddingLeft();
        final float maxLeft = Math.max(minLeft, getWidth() - getPaddingRight() - dragView.getWidth());
        final float left = Math.max(minLeft, Math.min(maxLeft, lastX - grabOffset));
        dragView.setTranslationX(left - dragView.getLeft());

        final float centerX = left + dragView.getWidth() / 2f;
        int position = 0;
        final int count = getChildCount();
        for (int i = 0; i < count; i++) {
            if (i == dragIndex) continue;
            View child = getChildAt(i);
            if (child.getLeft() + child.getWidth() / 2f < centerX) {
                position++;
            }
        }
        if (left <= minLeft + dp(4)) {
            position = 0;
        } else if (left >= maxLeft - dp(4)) {
            position = count - 1;
        }

        if (position != targetIndex) {
            targetIndex = position;
            final int shift = dragView.getWidth();
            for (int i = 0; i < count; i++) {
                if (i == dragIndex) continue;
                float translation = 0;
                if (i < dragIndex && i >= targetIndex) {
                    translation = shift;
                } else if (i > dragIndex && i - 1 < targetIndex) {
                    translation = -shift;
                }
                getChildAt(i).animate()
                        .translationX(translation)
                        .setDuration(200)
                        .setInterpolator(CubicBezierInterpolator.EASE_OUT_QUINT)
                        .start();
            }
            performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
        }
    }

    private void endDrag() {
        final View view = dragView;
        final int from = dragIndex;
        final int to = targetIndex;
        dragView = null;
        dragIndex = -1;
        targetIndex = -1;
        touchedView = null;

        if (getParent() != null) {
            getParent().requestDisallowInterceptTouchEvent(false);
        }
        if (view == null) {
            return;
        }

        final long now = SystemClock.uptimeMillis();
        final MotionEvent cancel = MotionEvent.obtain(now, now, MotionEvent.ACTION_CANCEL, lastX, downY, 0);
        super.dispatchTouchEvent(cancel);
        cancel.recycle();

        float delta = 0;
        if (to > from && to < getChildCount()) {
            for (int i = from + 1; i <= to; i++) delta += getChildAt(i).getWidth();
        } else if (to < from && to >= 0) {
            for (int i = to; i < from; i++) delta -= getChildAt(i).getWidth();
        }

        view.animate()
                .translationX(delta)
                .scaleX(1f)
                .scaleY(1f)
                .setDuration(200)
                .setInterpolator(CubicBezierInterpolator.EASE_OUT_QUINT)
                .withEndAction(() -> {
                    view.setTranslationZ(0);
                    if (from != to && from >= 0 && to >= 0 && from < displayedTabs.size() && to < displayedTabs.size()) {
                        moveTab(from, to);
                    } else {
                        for (int i = 0; i < getChildCount(); i++) {
                            View c = getChildAt(i);
                            c.animate().cancel();
                            c.setTranslationX(0);
                            c.setTranslationZ(0);
                            c.setScaleX(1f);
                            c.setScaleY(1f);
                        }
                    }
                })
                .start();
    }

    private void moveTab(int fromVis, int toVis) {
        if (allTabs == null || fromVis == toVis) {
            return;
        }
        final MainTabsManager.Tab movedTab = displayedTabs.get(fromVis);
        final MainTabsManager.Tab targetTab = displayedTabs.get(toVis);
        final int fromAll = allTabs.indexOf(movedTab);
        final int toAll = allTabs.indexOf(targetTab);
        if (fromAll >= 0 && toAll >= 0 && fromAll != toAll) {
            allTabs.remove(fromAll);
            allTabs.add(toAll, movedTab);
        }
        saveAndNotify();
        rebuildViews(getContext());
    }

    private void saveAndNotify() {
        if (allTabs != null) {
            MainTabsManager.INSTANCE.saveTabs(allTabs);
        }
        if (onTabsChangedListener != null) {
            onTabsChangedListener.run();
        }
    }

    private void cancelDragState() {
        removeCallbacks(longPressRunnable);
        if (dragView != null) {
            dragView.animate().cancel();
            dragView.setTranslationZ(0);
            dragView.setScaleX(1f);
            dragView.setScaleY(1f);
        }
        dragView = null;
        touchedView = null;
        dragIndex = -1;
        targetIndex = -1;
        moved = false;
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        cancelDragState();
    }

}
