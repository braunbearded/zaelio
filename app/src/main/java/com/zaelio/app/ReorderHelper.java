package com.zaelio.app;

import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewParent;
import android.view.accessibility.AccessibilityEvent;
import android.widget.Button;
import android.widget.LinearLayout;

import androidx.core.view.AccessibilityDelegateCompat;
import androidx.core.view.ViewCompat;
import androidx.core.view.accessibility.AccessibilityNodeInfoCompat;

import com.zaelio.app.ui.AppUi;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;

final class ReorderHelper {
    private static final long ANIMATION_MS = 140;

    private ReorderHelper() {
    }

    static void attach(AppUi ui, View handle, LinearLayout container, View movedView, Runnable onChange) {
        attach(ui, handle, container, movedView, onChange, null);
    }

    static void attach(AppUi ui, View handle, LinearLayout container, View movedView, Runnable onChange, IntConsumer afterSwap) {
        final float[] startY = new float[1];
        final float[] consumedY = new float[1];
        final float[] oldElevation = new float[1];
        final float[] oldTranslationY = new float[1];
        final float[] oldTranslationZ = new float[1];
        final Drawable[] oldBackground = new Drawable[1];
        final boolean[] dragged = new boolean[1];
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
        handle.setOnTouchListener((v, event) -> {
            int action = event.getActionMasked();
            if (action == MotionEvent.ACTION_DOWN) {
                disallowParentIntercept(v, true);
                startY[0] = event.getRawY();
                consumedY[0] = 0;
                dragged[0] = false;
                oldElevation[0] = movedView.getElevation();
                oldTranslationY[0] = movedView.getTranslationY();
                oldTranslationZ[0] = movedView.getTranslationZ();
                oldBackground[0] = movedView.getBackground();
                movedView.animate().cancel();
                movedView.setElevation(oldElevation[0] + ui.spaceXl());
                movedView.setTranslationZ(oldTranslationZ[0] + ui.spaceXl());
                movedView.setBackground(ui.dragSelectedCard());
                movedView.setAlpha(0.96f);
                return true;
            }
            if (action == MotionEvent.ACTION_MOVE) {
                if (Math.abs(event.getRawY() - startY[0]) > ui.spaceS()) dragged[0] = true;
                float delta = clampEdgeDelta(container, movedView, event.getRawY() - startY[0] - consumedY[0]);
                movedView.setTranslationY(oldTranslationY[0] + delta);
                int direction = delta > 0 ? 1 : -1;
                while (delta != 0) {
                    int distance = distance(container, movedView, direction);
                    if (distance <= 0 || Math.abs(delta) <= distance / 2f) {
                        break;
                    }
                    distance = swapSibling(container, movedView, direction);
                    if (distance <= 0) {
                        break;
                    }
                    if (afterSwap != null) {
                        afterSwap.accept(direction);
                    }
                    consumedY[0] += direction * distance;
                    delta = clampEdgeDelta(container, movedView, event.getRawY() - startY[0] - consumedY[0]);
                    movedView.setTranslationY(oldTranslationY[0] + delta);
                    direction = delta > 0 ? 1 : -1;
                    onChange.run();
                }
                return true;
            }
            if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                movedView.setElevation(oldElevation[0]);
                movedView.setTranslationZ(oldTranslationZ[0]);
                movedView.setBackground(oldBackground[0]);
                movedView.animate().translationY(oldTranslationY[0]).alpha(1f).setDuration(ANIMATION_MS).start();
                disallowParentIntercept(v, false);
                if (action == MotionEvent.ACTION_UP && !dragged[0]) v.performClick();
                return true;
            }
            return false;
        });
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
