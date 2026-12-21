package com.zaelio.app;

import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewParent;
import android.view.accessibility.AccessibilityEvent;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;

import androidx.core.view.AccessibilityDelegateCompat;
import androidx.core.view.ViewCompat;
import androidx.core.view.accessibility.AccessibilityNodeInfoCompat;

import com.zaelio.app.ui.AppUi;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;

final class ReorderHelper {
    private static final long ANIMATION_MS = 140;
    private static final int AUTO_SCROLL_EDGE_DP = 48;
    private static final int AUTO_SCROLL_DP_PER_SECOND = 480;

    private ReorderHelper() {
    }

    static void attach(AppUi ui, View handle, LinearLayout container, View movedView, Runnable onChange) {
        attach(ui, handle, container, movedView, onChange, null);
    }

    static void attach(AppUi ui, View handle, LinearLayout container, View movedView, Runnable onChange, IntConsumer afterSwap) {
        ViewCompat.setAccessibilityDelegate(handle, new AccessibilityDelegateCompat() {
            @Override public void onInitializeAccessibilityNodeInfo(View view, AccessibilityNodeInfoCompat info) {
                super.onInitializeAccessibilityNodeInfo(view, info);
                info.setClassName(Button.class.getName());
                info.setStateDescription(String.format(ui.t("Position %d von %d"),
                        container.indexOfChild(movedView) + 1, container.getChildCount()));
                if (canMove(container, movedView, -1)) {
                    info.addAction(new AccessibilityNodeInfoCompat.AccessibilityActionCompat(R.id.accessibility_move_up, ui.t("Nach oben")));
                }
                if (canMove(container, movedView, 1)) {
                    info.addAction(new AccessibilityNodeInfoCompat.AccessibilityActionCompat(R.id.accessibility_move_down, ui.t("Nach unten")));
                }
            }

            @Override public boolean performAccessibilityAction(View view, int action, Bundle args) {
                if (action == R.id.accessibility_move_up || action == R.id.accessibility_move_down) {
                    return moveAccessible(handle, container, movedView,
                            action == R.id.accessibility_move_up ? -1 : 1, onChange, afterSwap);
                }
                return super.performAccessibilityAction(view, action, args);
            }
        });
        handle.setOnClickListener(v -> {
            List<AppUi.ActionItem> actions = new ArrayList<>();
            if (canMove(container, movedView, -1)) {
                actions.add(ui.action("Nach oben", () -> moveAccessible(handle, container, movedView, -1, onChange, afterSwap)));
            }
            if (canMove(container, movedView, 1)) {
                actions.add(ui.action("Nach unten", () -> moveAccessible(handle, container, movedView, 1, onChange, afterSwap)));
            }
            if (!actions.isEmpty()) ui.showActionMenu("Verschieben", actions.toArray(new AppUi.ActionItem[0]));
        });
        class Drag implements View.OnTouchListener, Runnable, View.OnAttachStateChangeListener {
            boolean active;
            boolean dragged;
            boolean frameScheduled;
            float startY;
            float lastY;
            float consumedY;
            float oldElevation;
            float oldTranslationY;
            float oldTranslationZ;
            Drawable oldBackground;
            ScrollView scroll;
            int startScrollY;
            long lastFrameAt;
            final Rect visible = new Rect();
            final int[] rootLocation = new int[2];

            @Override public boolean onTouch(View view, MotionEvent event) {
                int action = event.getActionMasked();
                if (action == MotionEvent.ACTION_DOWN) {
                    finish(false);
                    active = true;
                    dragged = false;
                    startY = lastY = event.getRawY();
                    consumedY = 0;
                    scroll = scrollAncestor(container);
                    startScrollY = scroll == null ? 0 : scroll.getScrollY();
                    oldElevation = movedView.getElevation();
                    oldTranslationY = movedView.getTranslationY();
                    oldTranslationZ = movedView.getTranslationZ();
                    oldBackground = movedView.getBackground();
                    movedView.animate().cancel();
                    movedView.setElevation(oldElevation + ui.spaceXl());
                    movedView.setTranslationZ(oldTranslationZ + ui.spaceXl());
                    movedView.setBackground(ui.dragSelectedCard());
                    movedView.setAlpha(0.96f);
                    disallowParentIntercept(handle, true);
                    return true;
                }
                if (!active) return true;
                if (action == MotionEvent.ACTION_MOVE) {
                    lastY = event.getRawY();
                    if (Math.abs(lastY - startY) > ui.spaceS()) dragged = true;
                    updatePosition();
                    if (dragged && scroll != null && !frameScheduled) {
                        lastFrameAt = SystemClock.uptimeMillis();
                        frameScheduled = true;
                        handle.postOnAnimation(this);
                    }
                } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                    boolean click = action == MotionEvent.ACTION_UP && !dragged;
                    finish(true);
                    if (click) handle.performClick();
                } else if (action == MotionEvent.ACTION_POINTER_DOWN || action == MotionEvent.ACTION_POINTER_UP) {
                    finish(false);
                }
                return true;
            }

            private void updatePosition() {
                float travel = lastY - startY + (scroll == null ? 0 : scroll.getScrollY() - startScrollY);
                float delta = clampEdgeDelta(container, movedView, travel - consumedY);
                movedView.setTranslationY(oldTranslationY + delta);
                int direction = delta > 0 ? 1 : -1;
                while (delta != 0) {
                    int distance = distance(container, movedView, direction);
                    if (distance <= 0 || Math.abs(delta) <= distance / 2f) break;
                    distance = swapSibling(container, movedView, direction);
                    if (distance <= 0) break;
                    if (afterSwap != null) afterSwap.accept(direction);
                    consumedY += direction * distance;
                    delta = clampEdgeDelta(container, movedView, travel - consumedY);
                    movedView.setTranslationY(oldTranslationY + delta);
                    direction = delta > 0 ? 1 : -1;
                    onChange.run();
                }
            }

            @Override public void run() {
                frameScheduled = false;
                if (!active || !dragged || scroll == null || !handle.isShown()
                        || !scroll.getGlobalVisibleRect(visible)) return;
                scroll.getRootView().getLocationOnScreen(rootLocation);
                float y = lastY - rootLocation[1];
                int edge = Math.min(ui.px(AUTO_SCROLL_EDGE_DP), visible.height() / 2);
                int direction = y < visible.top + edge ? -1 : y > visible.bottom - edge ? 1 : 0;
                if (direction == 0 || !scroll.canScrollVertically(direction)) return;
                long now = SystemClock.uptimeMillis();
                // Bound catch-up after a stalled frame instead of jumping through the list.
                long elapsed = Math.max(1, Math.min(32, now - lastFrameAt));
                int pixels = Math.max(1, Math.round(ui.px(AUTO_SCROLL_DP_PER_SECOND) * elapsed / 1000f));
                lastFrameAt = now;
                int before = scroll.getScrollY();
                scroll.scrollBy(0, direction * pixels);
                if (before == scroll.getScrollY()) return;
                updatePosition();
                frameScheduled = true;
                handle.postOnAnimation(this);
            }

            private void finish(boolean animate) {
                if (!active) return;
                active = false;
                handle.removeCallbacks(this);
                frameScheduled = false;
                movedView.setElevation(oldElevation);
                movedView.setTranslationZ(oldTranslationZ);
                movedView.setBackground(oldBackground);
                movedView.animate().cancel();
                if (animate) {
                    movedView.animate().translationY(oldTranslationY).alpha(1f).setDuration(ANIMATION_MS).start();
                } else {
                    movedView.setTranslationY(oldTranslationY);
                    movedView.setAlpha(1f);
                }
                disallowParentIntercept(handle, false);
            }

            @Override public void onViewAttachedToWindow(View view) { }

            @Override public void onViewDetachedFromWindow(View view) {
                finish(false);
            }
        }
        Drag drag = new Drag();
        handle.setOnTouchListener(drag);
        handle.addOnAttachStateChangeListener(drag);
    }

    private static ScrollView scrollAncestor(View view) {
        for (ViewParent parent = view.getParent(); parent != null; parent = parent.getParent()) {
            if (parent instanceof ScrollView) return (ScrollView) parent;
        }
        return null;
    }

    private static boolean moveAccessible(View handle, LinearLayout container, View movedView, int direction,
                                          Runnable onChange, IntConsumer afterSwap) {
        if (!canMove(container, movedView, direction)) return false;
        swapSibling(container, movedView, direction);
        if (afterSwap != null) afterSwap.accept(direction);
        onChange.run();
        handle.sendAccessibilityEvent(AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED);
        return true;
    }

    private static boolean canMove(LinearLayout container, View movedView, int direction) {
        int from = container.indexOfChild(movedView);
        return from >= 0 && from + direction >= 0 && from + direction < container.getChildCount();
    }

    private static float clampEdgeDelta(LinearLayout container, View movedView, float delta) {
        if (delta > 0 && distance(container, movedView, 1) <= 0) {
            return 0;
        }
        if (delta < 0 && distance(container, movedView, -1) <= 0) {
            return 0;
        }
        return delta;
    }

    private static int distance(LinearLayout container, View movedView, int direction) {
        int fromIndex = container.indexOfChild(movedView);
        int toIndex = fromIndex + direction;
        return !canMove(container, movedView, direction)
                ? 0
                : heightWithMargins(container.getChildAt(toIndex));
    }

    private static int swapSibling(LinearLayout container, View movedView, int direction) {
        int fromIndex = container.indexOfChild(movedView);
        int toIndex = fromIndex + direction;
        if (!canMove(container, movedView, direction)) {
            return 0;
        }
        View sibling = container.getChildAt(toIndex);
        int distance = heightWithMargins(sibling);
        container.removeView(sibling);
        container.addView(sibling, direction > 0 ? fromIndex : toIndex + 1);
        sibling.animate().cancel();
        sibling.setTranslationY(direction > 0 ? distance : -distance);
        sibling.animate().translationY(0).setDuration(ANIMATION_MS).start();
        return distance;
    }

    private static int heightWithMargins(View view) {
        int height = view.getHeight();
        if (view.getLayoutParams() instanceof LinearLayout.LayoutParams) {
            LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) view.getLayoutParams();
            height += lp.topMargin + lp.bottomMargin;
        }
        return height;
    }

    private static void disallowParentIntercept(View view, boolean disallow) {
        ViewParent parent = view.getParent();
        while (parent != null) {
            parent.requestDisallowInterceptTouchEvent(disallow);
            parent = parent.getParent();
        }
    }
}
