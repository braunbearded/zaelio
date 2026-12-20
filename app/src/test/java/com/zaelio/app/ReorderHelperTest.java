package com.zaelio.app;

import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

import android.app.Activity;
import android.os.Looper;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import com.zaelio.app.theme.ThemeStore;
import com.zaelio.app.ui.AppUi;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.TimeUnit;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowChoreographer;
import org.robolectric.shadows.ShadowDialog;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = {23, 34}, qualifiers = "w320dp-h480dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class ReorderHelperTest {
    private ActivityController<Activity> controller;
    private Activity activity;
    private AppUi ui;
    private LinearLayout root;
    private FrameLayout viewport;
    private ScrollView scroll;
    private LinearLayout rows;
    private final List<Integer> order = new ArrayList<>();
    private int changes;
    private boolean choreographerPaused;

    @Before
    public void setUp() {
        choreographerPaused = ShadowChoreographer.isPaused();
        controller = Robolectric.buildActivity(Activity.class);
        activity = controller.get();
        activity.setTheme(R.style.AppTheme);
        controller.setup();
        ui = new AppUi(activity, new ThemeStore(activity));
        root = new LinearLayout(activity);
        root.setOrientation(LinearLayout.VERTICAL);
        root.addView(new View(activity), new LinearLayout.LayoutParams(-1, ui.px(64)));
        viewport = new FrameLayout(activity);
        root.addView(viewport, new LinearLayout.LayoutParams(-1, ui.px(240)));
        scroll = new ScrollView(activity);
        viewport.addView(scroll, new FrameLayout.LayoutParams(-1, -1));
        LinearLayout content = new LinearLayout(activity);
        content.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(content);
        content.addView(new View(activity), new LinearLayout.LayoutParams(-1, ui.px(48)));
        rows = new LinearLayout(activity);
        rows.setOrientation(LinearLayout.VERTICAL);
        content.addView(rows);
        for (int i = 0; i < 14; i++) {
            int id = i;
            order.add(id);
            LinearLayout row = new LinearLayout(activity);
            row.setTag(id);
            TextView handle = ui.listIcon("⠿", "Move " + id);
            row.addView(handle, new LinearLayout.LayoutParams(ui.buttonHeight(), -1));
            row.addView(ui.titleText("Field " + id), new LinearLayout.LayoutParams(0, -1, 1));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, ui.px(64 + i % 3 * 16));
            lp.bottomMargin = ui.spaceS();
            rows.addView(row, lp);
            ReorderHelper.attach(ui, handle, rows, row, () -> changes++, direction -> {
                int from = order.indexOf(id);
                Collections.swap(order, from, from + direction);
            });
        }
        activity.setContentView(root);
        layout();
        // Settle window attachment before controlling vsync for stationary drags.
        shadowOf(Looper.getMainLooper()).idle();
        layout();
        ShadowChoreographer.setPaused(true);
    }

    @After
    public void tearDown() {
        controller.pause().stop().destroy();
        ShadowChoreographer.setPaused(choreographerPaused);
    }

    @Test
    public void stationaryEdgeDragScrollsBothWaysToBoundsAndKeepsModelAndFingerAligned() {
        View moved = rows.getChildAt(0);
        View handle = ((ViewGroup) moved).getChildAt(0);
        float bottom = edge(false);
        touch(handle, MotionEvent.ACTION_DOWN, center(handle));
        touch(handle, MotionEvent.ACTION_MOVE, bottom);
        for (int i = 0; i < 30 && rows.indexOfChild(moved) <= 2; i++) frames(1);
        assertTrue(scroll.getScrollY() > 0);
        assertTrue(rows.indexOfChild(moved) > 2);
        assertEquals(bottom, center(handle), ui.px(3));
        assertOrderMatchesRows();

        frames(150);
        assertEquals(scroll.getChildAt(0).getHeight() - scroll.getHeight(), scroll.getScrollY());
        assertEquals(rows.getChildCount() - 1, rows.indexOfChild(moved));
        int atBottom = changes;
        frames(20);
        assertEquals(atBottom, changes);

        touch(handle, MotionEvent.ACTION_MOVE, edge(true));
        frames(180);
        assertEquals(0, scroll.getScrollY());
        assertEquals(0, rows.indexOfChild(moved));
        assertOrderMatchesRows();
        touch(handle, MotionEvent.ACTION_UP, edge(true));
    }

    @Test
    public void autoScrollUsesClippedViewportRatherThanFullScrollViewHeight() {
        scroll.setLayoutParams(new FrameLayout.LayoutParams(-1, ui.px(480)));
        layout();
        assertTrue(scroll.getHeight() > viewport.getHeight());
        View handle = ((ViewGroup) rows.getChildAt(0)).getChildAt(0);
        touch(handle, MotionEvent.ACTION_DOWN, center(handle));
        touch(handle, MotionEvent.ACTION_MOVE, edge(false));
        frames(20);
        assertTrue(scroll.getScrollY() > 0);
        touch(handle, MotionEvent.ACTION_CANCEL, edge(false));
    }

    @Test
    public void releaseStopsScrollingAndNeverOpensTapMenu() {
        assertStopsAfter(MotionEvent.ACTION_UP);
    }

    @Test
    public void cancelStopsScrollingAndNeverOpensTapMenu() {
        assertStopsAfter(MotionEvent.ACTION_CANCEL);
    }

    @Test
    public void additionalPointerStopsScrollingAndNeverClicks() {
        assertStopsAfter(MotionEvent.ACTION_POINTER_DOWN);
    }

    @Test
    public void detachingScreenStopsPendingScrollAndReorderCallbacks() {
        View handle = startEdgeDrag();
        int beforeScroll = scroll.getScrollY();
        int beforeChanges = changes;
        activity.setContentView(new LinearLayout(activity));
        assertFalse(handle.isAttachedToWindow());
        shadowOf(Looper.getMainLooper()).idleFor(1, TimeUnit.SECONDS);
        assertEquals(beforeScroll, scroll.getScrollY());
        assertEquals(beforeChanges, changes);
    }

    @Test
    public void leavingEdgeStopsScrollingAndReenteringRestartsIt() {
        View handle = startEdgeDrag();
        int before = scroll.getScrollY();
        touch(handle, MotionEvent.ACTION_MOVE, (edge(true) + edge(false)) / 2);
        frames(20);
        assertEquals(before, scroll.getScrollY());
        touch(handle, MotionEvent.ACTION_MOVE, edge(false));
        frames(20);
        assertTrue(scroll.getScrollY() > before);
        touch(handle, MotionEvent.ACTION_UP, edge(false));
    }

    @Test
    public void holdingHandleAtEdgeWithoutDraggingDoesNotScrollAndTapStillWorks() {
        scroll.scrollTo(0, ui.px(48));
        layout();
        View handle = ((ViewGroup) rows.getChildAt(0)).getChildAt(0);
        int before = scroll.getScrollY();
        touch(handle, MotionEvent.ACTION_DOWN, edge(true) + ui.spaceXs());
        frames(30);
        assertEquals(before, scroll.getScrollY());
        assertEquals(0, changes);
        touch(handle, MotionEvent.ACTION_UP, edge(true) + ui.spaceXs());
        assertNotNull(ShadowDialog.getLatestDialog());
        assertTrue(ShadowDialog.getLatestDialog().isShowing());
        ShadowDialog.getLatestDialog().dismiss();
    }

    private View startEdgeDrag() {
        View handle = ((ViewGroup) rows.getChildAt(0)).getChildAt(0);
        touch(handle, MotionEvent.ACTION_DOWN, center(handle));
        touch(handle, MotionEvent.ACTION_MOVE, edge(false));
        for (int i = 0; i < 10 && scroll.getScrollY() == 0; i++) frames(1);
        assertTrue(scroll.getScrollY() > 0);
        return handle;
    }

    private void assertStopsAfter(int action) {
        View handle = startEdgeDrag();
        int beforeScroll = scroll.getScrollY();
        int beforeChanges = changes;
        int beforeDialogs = ShadowDialog.getShownDialogs().size();
        touch(handle, action, edge(false));
        frames(40);
        assertEquals(beforeScroll, scroll.getScrollY());
        assertEquals(beforeChanges, changes);
        assertEquals(beforeDialogs, ShadowDialog.getShownDialogs().size());
        assertEquals(0f, rows.getChildAt(order.indexOf(0)).getTranslationY(), 0.01f);
        assertOrderMatchesRows();
    }

    private void assertOrderMatchesRows() {
        for (int i = 0; i < order.size(); i++) assertEquals(order.get(i), rows.getChildAt(i).getTag());
    }

    private float edge(boolean top) {
        int[] location = new int[2];
        viewport.getLocationOnScreen(location);
        return location[1] + (top ? 2 : viewport.getHeight() - 2);
    }

    private float center(View view) {
        int[] location = new int[2];
        view.getLocationOnScreen(location);
        return location[1] + view.getHeight() / 2f;
    }

    private void touch(View view, int action, float rawY) {
        int[] location = new int[2];
        view.getLocationOnScreen(location);
        MotionEvent event = MotionEvent.obtain(0, SystemClock.uptimeMillis(), action,
                location[0] + view.getWidth() / 2f, rawY, 0);
        event.offsetLocation(-location[0], -location[1]);
        assertEquals(rawY, event.getRawY(), 0.01f);
        view.dispatchTouchEvent(event);
        event.recycle();
    }

    private void frames(int count) {
        for (int i = 0; i < count; i++) {
            shadowOf(Looper.getMainLooper()).idleFor(16, TimeUnit.MILLISECONDS);
            layout();
        }
    }

    private void layout() {
        root.measure(View.MeasureSpec.makeMeasureSpec(ui.px(320), View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(ui.px(480), View.MeasureSpec.EXACTLY));
        root.layout(0, 0, root.getMeasuredWidth(), root.getMeasuredHeight());
    }
}
