package com.zaelio.app;

import static org.junit.Assert.*;

import android.app.Dialog;
import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Rect;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ScrollView;
import android.widget.TextView;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.test.core.app.ApplicationProvider;
import com.google.android.material.textfield.MaterialAutoCompleteTextView;
import com.zaelio.app.theme.ThemeStore;
import com.zaelio.app.ui.AppUi;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowDialog;
import org.robolectric.util.ReflectionHelpers;
import org.robolectric.util.ReflectionHelpers.ClassParameter;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36, qualifiers = "w320dp-h640dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@org.robolectric.annotation.SQLiteMode(org.robolectric.annotation.SQLiteMode.Mode.NATIVE)
public class LayoutSafetyTest {
    private Context context;
    private ActivityController<MainActivity> controller;
    private Configuration original;
    private Locale locale;

    @Before
    public void setUp() {
        context = ApplicationProvider.getApplicationContext();
        context.deleteDatabase("tracking.sqlite");
        original = new Configuration(context.getResources().getConfiguration());
        locale = Locale.getDefault();
        Configuration large = new Configuration(original);
        large.fontScale = 2f;
        context.getResources().updateConfiguration(large, context.getResources().getDisplayMetrics());
        ThemeStore theme = new ThemeStore(context);
        theme.setLanguage("de");
        theme.setFontScaleIndex(theme.fontScaleCount() - 1);
        theme.setSessionFieldsCollapsed(false);
        controller = Robolectric.buildActivity(MainActivity.class).setup();
    }

    @After
    public void tearDown() {
        controller.pause().stop().destroy();
        context.deleteDatabase("tracking.sqlite");
        context.getResources().updateConfiguration(original, context.getResources().getDisplayMetrics());
        Locale.setDefault(locale);
    }

    @Test
    public void allScreensKeepScrollableContentAndFooterReachableAtSmallWideAndLargeSizesWithIme() {
        TrackerFlowUi flow = ReflectionHelpers.getField(controller.get(), "trackerFlowUi");
        TrackingDatabase db = ReflectionHelpers.getField(controller.get(), "db");
        long tracker = db.trackers().get(0).id;
        long session = db.createSession(tracker);
        List<Runnable> screens = new ArrayList<>();
        screens.add(() -> ReflectionHelpers.callInstanceMethod(controller.get(), "showHome", ClassParameter.from(int.class, 0)));
        screens.add(() -> ReflectionHelpers.callInstanceMethod(controller.get(), "showHome", ClassParameter.from(int.class, 1)));
        for (String name : new String[]{"showSettingsScreen", "showDataTransferScreen", "showAboutScreen"}) {
            screens.add(() -> ReflectionHelpers.callInstanceMethod(controller.get(), name));
        }
        screens.add(flow::chooseTracker);
        screens.add(() -> {
            flow.editTracker(tracker);
            for (android.widget.ImageView expand : views(root(), android.widget.ImageView.class)) {
                if (expand.getContentDescription() != null && expand.getContentDescription().toString().startsWith("Feld ausklappen")) expand.performClick();
            }
        });
        screens.add(() -> flow.openSession(session));
        for (int screen = 0; screen < screens.size(); screen++) {
            screens.get(screen).run();
            ViewGroup root = root();
            for (int[] size : new int[][]{{320, 480}, {640, 360}, {1000, 700}}) {
                for (int ime : new int[]{0, size[1] / 3}) {
                    ViewCompat.dispatchApplyWindowInsets(root, new WindowInsetsCompat.Builder()
                            .setInsets(WindowInsetsCompat.Type.systemBars(), Insets.of(0, 24, 0, 24))
                            .setInsets(WindowInsetsCompat.Type.ime(), Insets.of(0, 0, 0, ime)).build());
                    measure(root, size[0], size[1]);
                    ScrollView scroll = views(root, ScrollView.class).get(0);
                    assertTrue("screen=" + screen + " size=" + size[0] + "x" + size[1] + " ime=" + ime,
                            scroll.getHeight() > 0);
                    View footer = root.getChildAt(root.getChildCount() - 1);
                    assertTrue(footer.getBottom() <= size[1] - Math.max(24, ime));
                    System.out.printf("LAYOUT_CASE screen=%d size=%dx%d ime=%d header=%d footer=%d scroll=%d%n",
                            screen, size[0], size[1], ime, root.getChildAt(0).getHeight(), footer.getHeight(), scroll.getHeight());
                    for (Button button : views(root, Button.class)) assertTextFits(button);
                    for (MaterialAutoCompleteTextView input : views(root, MaterialAutoCompleteTextView.class)) assertTextFits(input);
                    scroll.fullScroll(View.FOCUS_DOWN);
                    assertTrue(scroll.getScrollY() + scroll.getHeight() >= scroll.getChildAt(0).getHeight());
                }
            }
        }
    }

    @Test
    public void editorAndSessionNavigationValuesAndRecordIdentitySurviveWideSmallRecreation() {
        TrackingDatabase db = ReflectionHelpers.getField(controller.get(), "db");
        Tracker tracker = db.trackers().get(0);
        TrackerFlowUi flow = ReflectionHelpers.getField(controller.get(), "trackerFlowUi");
        flow.editTracker(tracker.id);
        input("Tracker-Name").setText("Layout-Entwurf");
        measure(root(), 640, 360);
        controller.recreate();
        db = ReflectionHelpers.getField(controller.get(), "db");
        assertEquals("Layout-Entwurf", input("Tracker-Name").getText().toString());
        assertEquals(tracker.fields.get(2).id, db.readTracker(tracker.id).fields.get(2).id);
        Session session = db.session(db.createSession(tracker.id));
        FieldDefinition note = tracker.fields.get(2);
        db.saveRecords(session, java.util.Collections.singletonMap(note.id, java.util.Collections.singletonMap(note.key, "Before")));
        FieldRecord before = db.records(session.id).get(note.id);
        flow = ReflectionHelpers.getField(controller.get(), "trackerFlowUi");
        flow.openSession(session.id);
        input("Notiz").setText("Nach Layoutwechsel");
        input("Wiederholungen").setText("42");
        ViewCompat.dispatchApplyWindowInsets(root(), new WindowInsetsCompat.Builder()
                .setInsets(WindowInsetsCompat.Type.systemBars(), Insets.of(0, 24, 0, 24))
                .setInsets(WindowInsetsCompat.Type.ime(), Insets.of(0, 0, 0, 160)).build());
        measure(root(), 320, 480);
        controller.recreate();
        db = ReflectionHelpers.getField(controller.get(), "db");
        assertEquals("Nach Layoutwechsel", input("Notiz").getText().toString());
        assertEquals("42", input("Wiederholungen").getText().toString());
        FieldRecord after = db.records(session.id).get(note.id);
        assertEquals(before.id, after.id);
        assertEquals(before.createdAt, after.createdAt);
    }

    private android.widget.EditText input(String hint) {
        return views(root(), com.google.android.material.textfield.TextInputLayout.class).stream()
                .filter(v -> hint.contentEquals(v.getHint())).findFirst().get().getEditText();
    }

    @Test
    public void filterFooterAndItsScrollableDraftStayReachableInShortWideWindow() {
        views(root(), Button.class).stream().filter(b -> "Filter".contentEquals(b.getText())).findFirst().get().performClick();
        Dialog dialog = ShadowDialog.getLatestDialog();
        Button apply = views(dialog.getWindow().getDecorView(), Button.class).stream()
                .filter(b -> b.getText().toString().contains("anzeigen")).findFirst().get();
        ViewGroup card = (ViewGroup) apply.getParent().getParent();
        measure(card, 400, 300);
        Rect bounds = new Rect();
        apply.getDrawingRect(bounds);
        card.offsetDescendantRectToMyCoords(apply, bounds);
        assertTrue("Apply footer outside short dialog: " + bounds, bounds.bottom <= card.getHeight());
        assertTrue(views(card, ScrollView.class).get(0).getHeight() > 0);
        for (Button button : views(card, Button.class)) assertTextFits(button);
        dialog.dismiss();
    }

    @Test
    public void navigationLabelsFitInsideTheirFooterAtLargeFont() {
        measure(root(), 320, 640);
        ViewGroup nav = (ViewGroup) root().getChildAt(2);
        for (TextView text : views(nav, TextView.class)) {
            Rect bounds = new Rect();
            text.getDrawingRect(bounds);
            nav.offsetDescendantRectToMyCoords(text, bounds);
            assertTrue("nav label clipped: " + bounds, bounds.top >= 0 && bounds.bottom <= nav.getHeight());
            assertTextFits(text);
        }
    }

    @Test
    public void longDeleteMessagesAndActionMenusCanScrollToEveryActionInShortWindows() {
        AppUi ui = new AppUi(controller.get(), new ThemeStore(context));
        ui.showActionMenu("Sortierung", ui.action("Manuell", () -> {}), ui.action("Neueste zuerst", () -> {}),
                ui.action("Älteste zuerst", () -> {}), ui.action("Trackername A–Z", () -> {}));
        assertDialogActionsReachable(ShadowDialog.getLatestDialog());
        ui.confirmDelete("Tracker löschen", "Ein sehr langer Name ".repeat(100), () -> {}, () -> {});
        assertDialogActionsReachable(ShadowDialog.getLatestDialog());
    }

    private void assertDialogActionsReachable(Dialog dialog) {
        List<Button> buttons = views(dialog.getWindow().getDecorView(), Button.class);
        Button action = buttons.stream().filter(b -> b.getText().length() > 0).findFirst().get();
        android.view.ViewParent parent = action.getParent();
        while (parent != null && !(parent instanceof ScrollView)) parent = parent.getParent();
        assertTrue("Dialog actions need a real scroll ancestor", parent instanceof ScrollView);
        ScrollView scroll = (ScrollView) parent;
        assertFalse(views(scroll, Button.class).isEmpty());
        measure(scroll, 288, 240);
        for (Button button : views(scroll, Button.class)) {
            Rect bounds = new Rect();
            button.getDrawingRect(bounds);
            scroll.offsetDescendantRectToMyCoords(button, bounds);
            scroll.scrollTo(0, Math.max(0, bounds.bottom - scroll.getHeight()));
            assertTrue(bounds.bottom <= scroll.getScrollY() + scroll.getHeight());
            assertTrue(bounds.top >= scroll.getScrollY());
            assertTextFits(button);
        }
        dialog.dismiss();
    }

    private void assertTextFits(TextView text) {
        if (text.getText().length() == 0 || text.getVisibility() != View.VISIBLE) return;
        for (android.view.ViewParent parent = text.getParent(); parent instanceof View; parent = parent.getParent()) {
            if (((View) parent).getVisibility() != View.VISIBLE) return;
        }
        assertNotNull(text.getLayout());
        assertTrue("clipped " + text.getText() + " height=" + text.getHeight() + " text=" + text.getLayout().getHeight()
                        + " spacing=" + text.getPaint().getFontSpacing() + " padding=" + text.getCompoundPaddingTop() + "/" + text.getCompoundPaddingBottom()
                        + " parent=" + text.getParent().getClass().getSimpleName() + "/" + ((View) text.getParent()).getHeight()
                        + " minimum=" + text.getMinimumHeight(),
                text.getHeight() >= text.getLayout().getHeight() + text.getCompoundPaddingTop() + text.getCompoundPaddingBottom());
    }

    private ViewGroup root() {
        return (ViewGroup) ((ViewGroup) controller.get().findViewById(android.R.id.content)).getChildAt(0);
    }

    private static void measure(View view, int width, int height) {
        view.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY));
        view.layout(0, 0, width, height);
    }

    private <T> List<T> views(View view, Class<T> type) {
        List<T> found = new ArrayList<>();
        if (type.isInstance(view)) found.add(type.cast(view));
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) found.addAll(views(group.getChildAt(i), type));
        }
        return found;
    }
}
