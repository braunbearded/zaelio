package com.zaelio.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import android.content.Context;
import android.view.View;
import android.view.ViewGroup;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.test.core.app.ApplicationProvider;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = {35, 36})
public class WindowInsetsTest {
    private Context context;
    private ActivityController<MainActivity> controller;

    @Before
    public void setUp() {
        context = ApplicationProvider.getApplicationContext();
        context.deleteDatabase("tracking.sqlite");
        controller = Robolectric.buildActivity(MainActivity.class).setup();
    }

    @After
    public void tearDown() {
        controller.pause().stop().destroy();
        context.deleteDatabase("tracking.sqlite");
    }

    @Test
    public void allScreensKeepSystemBarsCutoutAndImeOutsideContentWithoutDoublePadding() throws Exception {
        assertInsets();
        Method home = MainActivity.class.getDeclaredMethod("showHome", int.class);
        home.setAccessible(true);
        home.invoke(controller.get(), 1);
        assertInsets();
        for (String screen : new String[]{"showSettingsScreen", "showDataTransferScreen", "showAboutScreen"}) {
            Method method = MainActivity.class.getDeclaredMethod(screen);
            method.setAccessible(true);
            method.invoke(controller.get());
            assertInsets();
        }
        Field flowField = MainActivity.class.getDeclaredField("trackerFlowUi");
        flowField.setAccessible(true);
        TrackerFlowUi flow = (TrackerFlowUi) flowField.get(controller.get());
        flow.chooseTracker();
        assertInsets();
        flow.createTracker();
        assertInsets();
        try (TrackingDatabase db = new TrackingDatabase(context)) {
            Tracker tracker = db.trackers().get(0);
            flow.editTracker(tracker.id);
            assertInsets();
            flow.openSession(db.createSession(tracker.id));
            assertInsets();
        }
    }

    private void assertInsets() {
        View root = ((ViewGroup) controller.get().findViewById(android.R.id.content)).getChildAt(0);
        WindowInsetsCompat visible = new WindowInsetsCompat.Builder()
                .setInsets(WindowInsetsCompat.Type.statusBars(), Insets.of(0, 24, 0, 0))
                .setInsets(WindowInsetsCompat.Type.navigationBars(), Insets.of(0, 0, 0, 48))
                .setInsets(WindowInsetsCompat.Type.displayCutout(), Insets.of(20, 30, 15, 0))
                .setInsets(WindowInsetsCompat.Type.ime(), Insets.of(0, 0, 0, 300))
                .setVisible(WindowInsetsCompat.Type.ime(), true).build();
        assertTrue(ViewCompat.dispatchApplyWindowInsets(root, visible).isConsumed());
        ViewCompat.dispatchApplyWindowInsets(root, visible);
        assertEquals(20, root.getPaddingLeft());
        assertEquals(30, root.getPaddingTop());
        assertEquals(15, root.getPaddingRight());
        assertEquals(300, root.getPaddingBottom());
        root.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(1920, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, 1080, 1920);
        ViewGroup group = (ViewGroup) root;
        assertTrue(group.getChildAt(0).getTop() >= 30);
        assertTrue(group.getChildAt(group.getChildCount() - 1).getBottom() <= 1620);
        WindowInsetsCompat hidden = new WindowInsetsCompat.Builder(visible)
                .setInsets(WindowInsetsCompat.Type.ime(), Insets.NONE)
                .setVisible(WindowInsetsCompat.Type.ime(), false).build();
        ViewCompat.dispatchApplyWindowInsets(root, hidden);
        assertEquals(48, root.getPaddingBottom());
        WindowInsetsCompat gestureNav = new WindowInsetsCompat.Builder(hidden)
                .setInsets(WindowInsetsCompat.Type.navigationBars(), Insets.of(0, 0, 0, 16)).build();
        ViewCompat.dispatchApplyWindowInsets(root, gestureNav);
        assertEquals(16, root.getPaddingBottom());
    }
}
