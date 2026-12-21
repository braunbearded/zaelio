package com.zaelio.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.TypedValue;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.checkbox.MaterialCheckBox;
import com.google.android.material.chip.Chip;
import com.google.android.material.textfield.MaterialAutoCompleteTextView;
import com.google.android.material.textfield.TextInputLayout;
import com.zaelio.app.theme.ThemeStore;
import com.zaelio.app.ui.AppUi;
import com.zaelio.app.ui.SettingsUi;
import androidx.test.core.app.ApplicationProvider;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.function.Predicate;
import org.json.JSONObject;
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

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class TrackerFlowUiTest {
    private Context context;
    private TrackingDatabase db;
    private ActivityController<Activity> controller;
    private Activity activity;
    private Handler handler;
    private TrackerFlowUi flow;
    private Runnable backAction;
    private int sessionReturns;
    private int trackerReturns;

    @Before
    public void setUp() {
        context = ApplicationProvider.getApplicationContext();
        context.deleteDatabase("tracking.sqlite");
        db = new TrackingDatabase(context);
        controller = Robolectric.buildActivity(Activity.class);
        activity = controller.get();
        activity.setTheme(R.style.AppTheme);
        controller.setup();
        handler = new Handler(Looper.getMainLooper());
        ThemeStore theme = new ThemeStore(activity);
        theme.setLanguage("de");
        flow = new TrackerFlowUi(activity, db, theme, new AppUi(activity, theme), handler,
                () -> sessionReturns++, () -> trackerReturns++, back -> backAction = back);
    }

    @After
    public void tearDown() {
        handler.removeCallbacksAndMessages(null);
        controller.pause().stop().destroy();
        db.close();
        context.deleteDatabase("tracking.sqlite");
    }

    @Test
    public void draggingFieldInRealEditorKeepsAllSessionValues() throws Exception {
        Tracker tracker = db.trackers().get(0);
        long sessionId = db.createSession(tracker.id);
        for (FieldDefinition field : tracker.fields) {
            db.saveRecords(db.session(sessionId), Collections.singletonMap(field.id,
                    Collections.singletonMap(field.key, "value-" + field.id)));
        }
        flow.editTracker(tracker.id);
        dragField(0, 1);

        Tracker saved = db.readTracker(tracker.id);
        assertEquals(tracker.fields.get(1).id, saved.fields.get(0).id);
        assertEquals(tracker.fields.get(0).id, saved.fields.get(1).id);
        assertEquals(4, db.recordCount(sessionId));
        for (FieldDefinition field : saved.fields) {
            assertEquals("value-" + field.id,
                    new JSONObject(db.records(sessionId).get(field.id).valuesJson).get(field.key));
        }
    }

    @Test
    public void renamingFieldAutosavesNewKeyAndSessionStillLoadsValue() throws Exception {
        Tracker tracker = db.trackers().get(0);
        FieldDefinition field = tracker.fields.get(0);
        long sessionId = db.createSession(tracker.id);
        db.saveRecords(db.session(sessionId), Collections.singletonMap(field.id, Collections.singletonMap(field.key, 42)));
        flow.editTracker(tracker.id);

        fieldNames().get(0).setText("Anzahl");
        fieldNames().get(0).setText("Neue Anzahl");
        assertEquals(field.key, db.readTracker(tracker.id).fields.get(0).key);
        idleEditor();

        FieldDefinition saved = db.readTracker(tracker.id).fields.get(0);
        assertEquals(field.id, saved.id);
        assertEquals("neue_anzahl", saved.key);
        JSONObject values = new JSONObject(db.records(sessionId).get(field.id).valuesJson);
        assertEquals(42, values.getInt(saved.key));
        assertFalse(values.has(field.key));
        flow.openSession(sessionId);
        assertEquals("42", find(EditText.class, input -> "42".contentEquals(input.getText())).get(0).getText().toString());
    }

    @Test
    public void newFieldsReceiveStableIdsAcrossAutosavesAndEditorReopens() throws Exception {
        flow.createTracker();
        find(Button.class, button -> "Feld hinzufügen".contentEquals(button.getText())).get(0).performClick();
        fieldNames().get(0).setText("Erstes Feld");
        idleEditor();
        Tracker tracker = db.trackers().get(0);
        long fieldId = tracker.fields.get(0).id;
        long sessionId = db.createSession(tracker.id);
        db.saveRecords(db.session(sessionId), Collections.singletonMap(fieldId, Collections.singletonMap("erstes_feld", "Kept")));

        fieldNames().get(0).setText("Umbenannt");
        find(Button.class, button -> "Feld hinzufügen".contentEquals(button.getText())).get(0).performClick();
        fieldNames().get(1).setText("Umbenannt");
        idleEditor();
        Tracker saved = db.readTracker(tracker.id);
        assertEquals(fieldId, saved.fields.get(0).id);
        long secondId = saved.fields.get(1).id;
        assertNotEquals(fieldId, secondId);
        assertEquals("umbenannt_2", saved.fields.get(1).key);
        fieldNames().get(1).setText("Zweites Feld");
        flow.editTracker(tracker.id);
        fieldNames().get(0).setText("Nochmals umbenannt");
        idleEditor();

        saved = db.readTracker(tracker.id);
        assertEquals(fieldId, saved.fields.get(0).id);
        assertEquals(secondId, saved.fields.get(1).id);
        assertEquals(1, db.recordCount(sessionId));
        assertEquals("Kept", new JSONObject(db.records(sessionId).get(fieldId).valuesJson).get("nochmals_umbenannt"));
    }

    @Test
    public void sessionControlsRemainEditableAndAutosaveChanges() throws Exception {
        Tracker tracker = db.trackers().get(0);
        long sessionId = db.createSession(tracker.id);
        flow.openSession(sessionId);
        EditText number = find(TextInputLayout.class, layout -> "Wiederholungen".contentEquals(layout.getHint())).get(0).getEditText();
        EditText note = find(TextInputLayout.class, layout -> "Notiz".contentEquals(layout.getHint())).get(0).getEditText();
        Button plus = find(Button.class, button -> "+".contentEquals(button.getText())).get(0);
        assertTrue(number.isEnabled());
        assertTrue(note.isEnabled());
        assertTrue(plus.isEnabled());

        number.setText("12");
        plus.performClick();
        note.setText("Notiz gespeichert");
        find(Button.class, button -> "Start".contentEquals(button.getText())).get(0).performClick();
        Button stop = find(Button.class, button -> "Stop".contentEquals(button.getText())).get(0);
        assertTrue(stop.isEnabled());
        stop.performClick();
        find(Button.class, button -> "Reset".contentEquals(button.getText())).get(0).performClick();
        assertEquals(0, db.recordCount(sessionId));
        shadowOf(Looper.getMainLooper()).idleFor(700, TimeUnit.MILLISECONDS);

        assertEquals(3, db.recordCount(sessionId));
        assertEquals(13L, new JSONObject(db.records(sessionId).get(tracker.fields.get(0).id).valuesJson).getLong("reps"));
        assertEquals("Notiz gespeichert", new JSONObject(db.records(sessionId).get(tracker.fields.get(2).id).valuesJson).getString("note"));
        assertEquals(0L, new JSONObject(db.records(sessionId).get(tracker.fields.get(3).id).valuesJson).getLong("duration"));
    }

    @Test
    public void numericButtonsUseAccentForPlusAndResetStyleForMinusAcrossThemesAndFieldSizes() {
        ThemeStore theme = new ThemeStore(activity);
        AppUi ui = new AppUi(activity, theme);
        long sessionId = db.createSession(db.trackers().get(0).id);
        for (int mode : new int[]{ThemeStore.THEME_LIGHT, ThemeStore.THEME_DARK}) {
            theme.setThemeMode(mode);
            theme.setAccentIndex(mode == ThemeStore.THEME_LIGHT ? 1 : 4);
            for (int size = 0; size < theme.fieldSizeCount(); size++) {
                theme.setFieldSizeIndex(size);
                flow.openSession(sessionId);
                List<MaterialButton> buttons = find(MaterialButton.class,
                        button -> "+".contentEquals(button.getText()) || "−".contentEquals(button.getText()));
                assertEquals(4, buttons.size());
                MaterialButton reset = find(MaterialButton.class,
                        button -> "Reset".contentEquals(button.getText())).get(0);
                for (MaterialButton button : buttons) {
                    boolean plus = "+".contentEquals(button.getText());
                    assertEquals(plus ? theme.accentColor() : reset.getBackgroundTintList().getDefaultColor(),
                            button.getBackgroundTintList().getDefaultColor());
                    assertEquals(plus ? theme.accentColor() : reset.getStrokeColor().getDefaultColor(),
                            button.getStrokeColor().getDefaultColor());
                    assertEquals(plus ? 0 : reset.getStrokeWidth(), button.getStrokeWidth());
                    assertEquals(plus ? theme.onAccentColor() : reset.getCurrentTextColor(), button.getCurrentTextColor());
                    assertEquals(ui.sessionFieldHeight(), button.getMinimumHeight());
                    assertEquals(ViewGroup.LayoutParams.WRAP_CONTENT, button.getLayoutParams().height);
                }
                EditText number = find(TextInputLayout.class,
                        layout -> "Wiederholungen".contentEquals(layout.getHint())).get(0).getEditText();
                number.setText("12");
                buttons.get(1).performClick();
                assertEquals("13", number.getText().toString());
                buttons.get(0).performClick();
                assertEquals("12", number.getText().toString());
            }
        }
    }

    @Test
    public void fontScaleAppliesToEditorControlsDropdownRowsAndSettingsChips() {
        ThemeStore theme = new ThemeStore(activity);
        AppUi ui = new AppUi(activity, theme);
        long trackerId = db.trackers().get(0).id;
        for (int scale = 0; scale < theme.fontScaleCount(); scale++) {
            theme.setFontScaleIndex(scale);
            float unit = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP,
                    theme.fontScale(), activity.getResources().getDisplayMetrics());
            flow.editTracker(trackerId);
            for (EditText input : find(EditText.class, view -> true)) {
                assertEquals(16 * unit, input.getTextSize(), 0.01f);
            }
            for (MaterialCheckBox checkBox : find(MaterialCheckBox.class, view -> true)) {
                assertEquals(14 * unit, checkBox.getTextSize(), 0.01f);
            }
            MaterialAutoCompleteTextView dropdown = find(MaterialAutoCompleteTextView.class, view -> true).get(0);
            View row = null;
            for (int i = 0; i < dropdown.getAdapter().getCount(); i++) {
                row = dropdown.getAdapter().getView(i, row, new LinearLayout(activity));
                assertEquals(16 * unit, ((TextView) row).getTextSize(), 0.01f);
            }
            LinearLayout root = new LinearLayout(activity);
            activity.setContentView(root);
            new SettingsUi(activity, theme, ui, () -> {}, () -> {}).render(root);
            List<Chip> chips = find(Chip.class, view -> true);
            assertFalse(chips.isEmpty());
            // Restyling a selection must not multiply the font scale again.
            activity.findViewById(9200).performClick();
            for (Chip chip : chips) {
                assertEquals(14 * unit, chip.getTextSize(), 0.01f);
            }
        }
    }

    @Test
    @Config(sdk = {23, 34})
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    public void semanticTextRolesKeepNominalSizesAndScaleOnceWithLargeSystemText() {
        ThemeStore theme = new ThemeStore(activity);
        AppUi ui = new AppUi(activity, theme);
        android.content.res.Configuration original = new android.content.res.Configuration(activity.getResources().getConfiguration());
        int originalScale = theme.fontScaleIndex();
        long sessionId = db.createSession(db.trackers().get(0).id);
        try {
            for (float systemScale : new float[]{1f, 2f}) {
                android.content.res.Configuration configuration = new android.content.res.Configuration(original);
                configuration.fontScale = systemScale;
                activity.getResources().updateConfiguration(configuration, activity.getResources().getDisplayMetrics());
                for (int scale = 0; scale < theme.fontScaleCount(); scale++) {
                    theme.setFontScaleIndex(scale);
                    org.junit.Assert.assertArrayEquals(new float[]{14, 16, 16, 18, 18, 20, 22, 24, 24},
                            new float[]{ui.textBodySp(), ui.textTitleSp(), ui.textInputSp(), ui.textSessionInputSp(),
                                    ui.textSectionTitleSp(), ui.textScreenTitleSp(), ui.textFilterTitleSp(),
                                    ui.textOverviewTitleSp(), ui.textActionSp()}, 0f);
                    TextView[] widgets = {
                            ui.bodyText("Standard"), ui.primaryButton("Start"), ui.choiceChip("Standard"),
                            ui.titleText("Standard"), ui.textInput("Text", "Standard", 1),
                            (TextView) ((LinearLayout) ui.appBar("Standard", false, null)).getChildAt(0),
                            ui.tv("Standard", ui.textSectionTitleSp()),
                            ui.text("Standard", ui.textFilterTitleSp(), theme.primaryTextColor(), true),
                            ui.text("Standard", ui.textOverviewTitleSp(), theme.primaryTextColor(), true),
                            ui.listIcon("+", "Action")
                    };
                    float[] sizes = {14, 14, 14, 16, 16, 20, 18, 22, 24, 24};
                    for (int i = 0; i < widgets.length; i++) assertRoleSize(widgets[i], sizes[i], theme);
                    LinearLayout card = new LinearLayout(activity);
                    ui.addDialogTitle(card, "Tracker");
                    ui.addDialogMessage(card, "Standard");
                    ui.addSectionHeader(card, "Tracker", "Text");
                    float[] cardSizes = {20, 14, 18, 14};
                    for (int i = 0; i < cardSizes.length; i++) assertRoleSize((TextView) card.getChildAt(i), cardSizes[i], theme);
                    flow.openSession(sessionId);
                    List<EditText> sessionInputs = find(EditText.class, input -> true);
                    assertEquals(4, sessionInputs.size());
                    for (EditText input : sessionInputs) assertRoleSize(input, 18, theme);
                    View preview = org.robolectric.util.ReflectionHelpers.callInstanceMethod(
                            new SettingsUi(activity, theme, ui, () -> {}, () -> {}), "fieldSizePreview");
                    List<EditText> previewInputs = new ArrayList<>();
                    collect(preview, EditText.class, input -> true, previewInputs);
                    assertEquals(2, previewInputs.size());
                    for (EditText input : previewInputs) assertRoleSize(input, 18, theme);
                }
            }
        } finally {
            theme.setFontScaleIndex(originalScale);
            activity.getResources().updateConfiguration(original, activity.getResources().getDisplayMetrics());
        }
    }

    private void assertRoleSize(TextView view, float nominalSp, ThemeStore theme) {
        float pixels = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP,
                nominalSp * theme.fontScale(), activity.getResources().getDisplayMetrics());
        assertEquals(pixels, view.getTextSize(), 0.01f);
    }

    @Test
    public void copyingAndDeletingFieldsInEditorKeepsOtherSessionValues() throws Exception {
        Tracker tracker = db.trackers().get(0);
        Session session = db.session(db.createSession(tracker.id));
        for (int i = 0; i < 2; i++) {
            FieldDefinition field = tracker.fields.get(i);
            db.saveRecords(session, Collections.singletonMap(field.id, Collections.singletonMap(field.key, 21 + i)));
        }
        flow.editTracker(tracker.id);

        chooseFieldAction(0, "Kopieren");

        Tracker copied = db.readTracker(tracker.id);
        FieldDefinition copy = copied.fields.get(1);
        assertEquals(tracker.fields.get(0).id, copied.fields.get(0).id);
        assertEquals(tracker.fields.get(1).id, copied.fields.get(2).id);
        assertNotEquals(tracker.fields.get(0).id, copy.id);
        assertEquals(tracker.fields.get(0).label, copy.label);
        assertEquals(tracker.fields.get(0).type, copy.type);
        assertFalse(db.records(session.id).containsKey(copy.id));
        fieldNames().get(1).setText("Kopie");
        idleEditor();
        assertEquals(copy.id, db.readTracker(tracker.id).fields.get(1).id);
        assertEquals(2, db.recordCount(session.id));
        chooseFieldAction(1, "Löschen");
        shadowOf(Looper.getMainLooper()).idleFor(DeleteGestureHelper.REMOVE_AFTER_DELETE_MS, TimeUnit.MILLISECONDS);
        assertEquals(4, db.readTracker(tracker.id).fields.size());
        assertEquals(2, db.recordCount(session.id));
        assertEquals(21, new JSONObject(db.records(session.id).get(tracker.fields.get(0).id).valuesJson).getInt("wiederholungen"));

        chooseFieldAction(0, "Löschen");
        shadowOf(Looper.getMainLooper()).idleFor(DeleteGestureHelper.REMOVE_AFTER_DELETE_MS, TimeUnit.MILLISECONDS);

        assertEquals(3, db.readTracker(tracker.id).fields.size());
        assertEquals(1, db.recordCount(session.id));
        assertFalse(db.records(session.id).containsKey(tracker.fields.get(0).id));
        assertEquals(22, new JSONObject(db.records(session.id).get(tracker.fields.get(1).id).valuesJson).getInt("zusatzgewicht"));
        assertNotNull(db.session(session.id));
    }

    @Test
    public void repeatedCopiesFollowOriginalAfterReorderAndDeletionAndKeepExistingCopyRecords() throws Exception {
        flow.createTracker();
        for (int i = 0; i < 4; i++) {
            find(Button.class, button -> "Feld hinzufügen".contentEquals(button.getText())).get(0).performClick();
            fieldNames().get(i).setText("Feld " + i);
        }
        idleEditor();
        Tracker tracker = db.trackers().get(0);
        Session session = db.session(db.createSession(tracker.id));
        Map<Long, Map<String, Object>> values = new HashMap<>();
        for (FieldDefinition field : tracker.fields) values.put(field.id, Collections.singletonMap(field.key, "value-" + field.id));
        db.saveRecords(session, values);
        Map<Long, FieldRecord> before = db.records(session.id);
        chooseFieldAction(1, "Kopieren");
        Tracker saved = db.readTracker(tracker.id);
        FieldDefinition firstCopy = saved.fields.get(2);
        assertEquals(tracker.fields.get(1).id, saved.fields.get(1).id);
        assertNotEquals(tracker.fields.get(1).id, firstCopy.id);
        db.saveRecords(session, Collections.singletonMap(firstCopy.id, Collections.singletonMap(firstCopy.key, "copy value")));
        before.put(firstCopy.id, db.records(session.id).get(firstCopy.id));
        chooseFieldAction(1, "Kopieren");
        saved = db.readTracker(tracker.id);
        long secondCopyId = saved.fields.get(2).id;
        assertNotEquals(firstCopy.id, secondCopyId);
        assertEquals(firstCopy.id, saved.fields.get(3).id);
        assertFalse(db.records(session.id).containsKey(secondCopyId));

        chooseFieldAction(0, "Löschen");
        View originalHandle = find(TextView.class, view -> "⠿".contentEquals(view.getText())).get(0);
        assertTrue(originalHandle.performAccessibilityAction(R.id.accessibility_move_down, null));
        idleEditor();
        chooseFieldAction(1, "Kopieren");
        saved = db.readTracker(tracker.id);
        assertEquals(secondCopyId, saved.fields.get(0).id);
        assertEquals(tracker.fields.get(1).id, saved.fields.get(1).id);
        assertFalse(before.containsKey(saved.fields.get(2).id));
        assertEquals(firstCopy.id, saved.fields.get(3).id);
        assertFalse(db.records(session.id).containsKey(saved.fields.get(2).id));
        assertEquals(4, db.recordCount(session.id));
        for (int i = 0; i < saved.fields.size(); i++) {
            FieldDefinition field = saved.fields.get(i);
            assertEquals(field.label, fieldNames().get(i).getText().toString());
            if (!before.containsKey(field.id)) continue;
            FieldRecord record = db.records(session.id).get(field.id);
            assertEquals(before.get(field.id).id, record.id);
            assertEquals(before.get(field.id).createdAt, record.createdAt);
            assertEquals(before.get(field.id).updatedAt, record.updatedAt);
            assertEquals(field.id == firstCopy.id ? "copy value" : "value-" + field.id,
                    new JSONObject(record.valuesJson).getString(field.key));
        }
        assertEquals(2, BackupJsonRepository.importAll(db, BackupJsonRepository.exportAll(db)));
    }

    @Test
    @Config(qualifiers = "w360dp-h800dp-mdpi")
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    public void newTrackerEdgeDragScrollsAndPersistsVisibleFieldOrderWithoutChangingRecords() throws Exception {
        flow.createTracker();
        for (int i = 0; i < 12; i++) {
            find(Button.class, button -> "Feld hinzufügen".contentEquals(button.getText())).get(0).performClick();
            fieldNames().get(i).setText("Feld " + i);
        }
        for (android.widget.ImageView expand : find(android.widget.ImageView.class,
                view -> view.getContentDescription() != null && view.getContentDescription().toString().startsWith("Feld einklappen"))) {
            expand.performClick();
        }
        idleEditor();
        Tracker tracker = db.trackers().get(0);
        Session session = db.session(db.createSession(tracker.id));
        Map<Long, Map<String, Object>> values = new HashMap<>();
        for (FieldDefinition field : tracker.fields) values.put(field.id, Collections.singletonMap(field.key, "value-" + field.id));
        db.saveRecords(session, values);
        Map<Long, FieldRecord> before = db.records(session.id);
        measureScreen();
        ScrollView scroll = find(ScrollView.class, view -> true).get(0);
        scroll.scrollTo(0, 0);
        measureScreen();
        View handle = find(TextView.class, view -> "⠿".contentEquals(view.getText())).get(0);
        View moved = (View) handle.getParent().getParent();
        ViewGroup container = (ViewGroup) moved.getParent();
        int[] location = new int[2];
        handle.getLocationOnScreen(location);
        touchAtScreenY(handle, MotionEvent.ACTION_DOWN, location[1] + handle.getHeight() / 2f);
        scroll.getLocationOnScreen(location);
        float edge = location[1] + scroll.getHeight() - 2;
        touchAtScreenY(handle, MotionEvent.ACTION_MOVE, edge);
        for (int i = 0; i < 60; i++) {
            shadowOf(Looper.getMainLooper()).idleFor(16, TimeUnit.MILLISECONDS);
            measureScreen();
        }
        assertTrue(scroll.getScrollY() > 0);
        assertTrue(container.indexOfChild(moved) > 3);
        touchAtScreenY(handle, MotionEvent.ACTION_UP, edge);
        backAction.run();
        assertEquals(1, trackerReturns);
        Tracker saved = db.readTracker(tracker.id);
        assertEquals(tracker.fields.get(0).id, saved.fields.get(container.indexOfChild(moved)).id);
        for (int i = 0; i < saved.fields.size(); i++) {
            FieldDefinition field = saved.fields.get(i);
            assertEquals(field.label, fieldNames().get(i).getText().toString());
            FieldRecord record = db.records(session.id).get(field.id);
            assertEquals(before.get(field.id).id, record.id);
            assertEquals(before.get(field.id).createdAt, record.createdAt);
            assertEquals(before.get(field.id).updatedAt, record.updatedAt);
            assertEquals(before.get(field.id).valuesJson, record.valuesJson);
        }
        db.close();
        db = new TrackingDatabase(context);
        assertEquals(JsonUtil.trackerToJson(saved), JsonUtil.trackerToJson(db.readTracker(tracker.id)));
    }

    @Test
    public void draggingAfterDeletingMiddleFieldKeepsVisibleAndPersistedOrderInSync() throws Exception {
        Tracker tracker = db.trackers().get(0);
        Session session = db.session(db.createSession(tracker.id));
        for (FieldDefinition field : tracker.fields) {
            db.saveRecords(session, Collections.singletonMap(field.id, Collections.singletonMap(field.key, "value-" + field.id)));
        }
        flow.editTracker(tracker.id);
        chooseFieldAction(1, "Löschen");
        shadowOf(Looper.getMainLooper()).idleFor(DeleteGestureHelper.REMOVE_AFTER_DELETE_MS, TimeUnit.MILLISECONDS);
        Map<Long, FieldRecord> before = db.records(session.id);

        dragField(1, -1);

        Tracker saved = db.readTracker(tracker.id);
        assertEquals(tracker.fields.get(2).id, saved.fields.get(0).id);
        assertEquals(tracker.fields.get(0).id, saved.fields.get(1).id);
        assertEquals(tracker.fields.get(3).id, saved.fields.get(2).id);
        assertEquals(saved.fields.get(0).label, fieldNames().get(0).getText().toString());
        assertEquals(3, db.recordCount(session.id));
        for (FieldDefinition field : saved.fields) {
            FieldRecord record = db.records(session.id).get(field.id);
            assertEquals(before.get(field.id).id, record.id);
            assertEquals(before.get(field.id).updatedAt, record.updatedAt);
            assertEquals("value-" + field.id, new JSONObject(record.valuesJson).get(field.key));
        }
    }

    @Test
    public void clearingExistingFieldNameDoesNotDeleteItsValues() throws Exception {
        Tracker tracker = db.trackers().get(0);
        FieldDefinition field = tracker.fields.get(0);
        Session session = db.session(db.createSession(tracker.id));
        db.saveRecords(session, Collections.singletonMap(field.id, Collections.singletonMap(field.key, 21)));
        flow.editTracker(tracker.id);

        fieldNames().get(0).setText("");

        assertEquals(4, db.readTracker(tracker.id).fields.size());
        assertEquals(field.id, db.readTracker(tracker.id).fields.get(0).id);
        assertEquals(field.label, db.readTracker(tracker.id).fields.get(0).label);
        assertEquals(21, new JSONObject(db.records(session.id).get(field.id).valuesJson).getInt(field.key));
        fieldNames().get(0).setText("Weiter");
        idleEditor();
        assertEquals(21, new JSONObject(db.records(session.id).get(field.id).valuesJson).getInt("weiter"));
    }

    @Test
    public void leavingSessionFlushesPendingChangesAndStopsTimerTicks() throws Exception {
        Tracker tracker = db.trackers().get(0);
        long sessionId = db.createSession(tracker.id);
        flow.openSession(sessionId);
        find(TextInputLayout.class, layout -> "Wiederholungen".contentEquals(layout.getHint())).get(0).getEditText().setText("11");
        EditText timer = find(TextInputLayout.class, layout -> "Dauer".contentEquals(layout.getHint())).get(0).getEditText();
        find(Button.class, button -> "Start".contentEquals(button.getText())).get(0).performClick();
        assertEquals(0, db.recordCount(sessionId));

        backAction.run();

        assertEquals(1, sessionReturns);
        assertEquals(4, db.recordCount(sessionId));
        Map<Long, FieldRecord> saved = db.records(sessionId);
        assertEquals(11, new JSONObject(saved.get(tracker.fields.get(0).id).valuesJson).getInt("reps"));
        Object stoppedAt = timer.getTag();
        shadowOf(Looper.getMainLooper()).idleFor(2, TimeUnit.SECONDS);
        assertEquals(stoppedAt, timer.getTag());
        for (FieldRecord record : saved.values()) {
            FieldRecord after = db.records(sessionId).get(record.fieldId);
            assertEquals(record.id, after.id);
            assertEquals(record.updatedAt, after.updatedAt);
        }
    }

    @Test
    public void debounceRestartsAndOnlyWritesDirtyFields() throws Exception {
        Tracker tracker = db.trackers().get(0);
        long sessionId = db.createSession(tracker.id);
        flow.openSession(sessionId);
        EditText number = find(TextInputLayout.class, layout -> "Wiederholungen".contentEquals(layout.getHint())).get(0).getEditText();
        EditText note = find(TextInputLayout.class, layout -> "Notiz".contentEquals(layout.getHint())).get(0).getEditText();
        number.setText("10");
        shadowOf(Looper.getMainLooper()).idleFor(600, TimeUnit.MILLISECONDS);
        assertEquals(0, db.recordCount(sessionId));
        number.setText("12");
        note.setText("Erste Notiz");
        shadowOf(Looper.getMainLooper()).idleFor(600, TimeUnit.MILLISECONDS);
        assertEquals(0, db.recordCount(sessionId));
        shadowOf(Looper.getMainLooper()).idleFor(100, TimeUnit.MILLISECONDS);
        assertEquals(2, db.recordCount(sessionId));
        FieldRecord numberRecord = db.records(sessionId).get(tracker.fields.get(0).id);
        assertEquals(12, new JSONObject(numberRecord.valuesJson).getInt("reps"));

        note.setText("Zweite Notiz");
        shadowOf(Looper.getMainLooper()).idleFor(700, TimeUnit.MILLISECONDS);

        assertEquals(2, db.recordCount(sessionId));
        assertEquals(numberRecord.id, db.records(sessionId).get(numberRecord.fieldId).id);
        assertEquals(numberRecord.updatedAt, db.records(sessionId).get(numberRecord.fieldId).updatedAt);
        assertEquals("Zweite Notiz", new JSONObject(db.records(sessionId).get(tracker.fields.get(2).id).valuesJson).getString("note"));
        assertFalse(db.records(sessionId).containsKey(tracker.fields.get(1).id));
    }

    @Test
    public void clearingSessionValuePersistsNullAndDoesNotPrefillDefaultInNextSession() throws Exception {
        Tracker tracker = db.trackers().get(0);
        FieldDefinition field = tracker.fields.get(0);
        Session previous = db.session(db.createSession(tracker.id));
        db.saveRecords(previous, Collections.singletonMap(field.id, Collections.singletonMap(field.key, 9)));
        flow.openSession(previous.id);
        find(TextInputLayout.class, layout -> "Wiederholungen".contentEquals(layout.getHint())).get(0).getEditText().setText("");

        shadowOf(Looper.getMainLooper()).idleFor(700, TimeUnit.MILLISECONDS);

        assertEquals(JSONObject.NULL, new JSONObject(db.records(previous.id).get(field.id).valuesJson).get(field.key));
        assertNull(db.previousValue(tracker.id, field.id, field.key));
        flow.openSession(db.createSession(tracker.id));
        assertEquals("", find(TextInputLayout.class, layout -> "Wiederholungen".contentEquals(layout.getHint())).get(0).getEditText().getText().toString());
    }

    @Test
    public void oversizedSessionTextStaysEditableBlocksExitAndRetriesWithoutChangingRecordIdentity() throws Exception {
        Tracker tracker = db.trackers().get(0);
        FieldDefinition field = tracker.fields.get(2);
        Session session = db.session(db.createSession(tracker.id));
        db.saveRecords(session, Collections.singletonMap(field.id, Collections.singletonMap(field.key, "Kept")));
        FieldRecord before = db.records(session.id).get(field.id);
        flow.openSession(session.id);
        EditText input = find(TextInputLayout.class, layout -> "Notiz".contentEquals(layout.getHint())).get(0).getEditText();
        String oversized = "😀".repeat(270_000);
        input.setText(oversized);
        shadowOf(Looper.getMainLooper()).idleFor(700, TimeUnit.MILLISECONDS);
        assertTrue(org.robolectric.shadows.ShadowToast.getTextOfLatestToast().contains("1 MiB"));
        backAction.run();
        assertEquals(0, sessionReturns);
        assertEquals(oversized, input.getText().toString());
        FieldRecord unchanged = db.records(session.id).get(field.id);
        assertEquals(before.valuesJson, unchanged.valuesJson);
        assertEquals(before.updatedAt, unchanged.updatedAt);
        input.setText("Retry");
        backAction.run();
        assertEquals(1, sessionReturns);
        FieldRecord after = db.records(session.id).get(field.id);
        assertEquals(before.id, after.id);
        assertEquals(before.createdAt, after.createdAt);
        assertEquals("Retry", JsonUtil.toMap(after.valuesJson).get(field.key));
    }

    @Test
    public void prefillDistinguishesNullMissingKeysAndExistingSessionValues() {
        Tracker tracker = db.trackers().get(0);
        Session previous = db.session(db.createSession(tracker.id));
        Object[] values = {9, 50.5, "Alte Notiz", 3500L};
        Map<Long, Map<String, Object>> records = new HashMap<>();
        for (int i = 0; i < tracker.fields.size(); i++) {
            FieldDefinition field = tracker.fields.get(i);
            records.put(field.id, Collections.singletonMap(field.key, values[i]));
        }
        db.saveRecords(previous, records);
        db.getWritableDatabase().execSQL("UPDATE field_records SET valuesJson=? WHERE fieldId=?",
                new Object[]{"{\"reps\":null}", tracker.fields.get(0).id});
        db.getWritableDatabase().execSQL("UPDATE field_records SET valuesJson='{}' WHERE fieldId=?",
                new Object[]{tracker.fields.get(1).id});
        long sessionId = db.createSession(tracker.id);
        flow.openSession(sessionId);

        assertEquals("", find(TextInputLayout.class, layout -> "Wiederholungen".contentEquals(layout.getHint())).get(0).getEditText().getText().toString());
        assertEquals("0.0", find(TextInputLayout.class, layout -> "Zusatzgewicht".contentEquals(layout.getHint())).get(0).getEditText().getText().toString());
        assertEquals("", find(TextInputLayout.class, layout -> "Notiz".contentEquals(layout.getHint())).get(0).getEditText().getText().toString());
        assertEquals(3500L, find(TextInputLayout.class, layout -> "Dauer".contentEquals(layout.getHint())).get(0).getEditText().getTag());
        assertEquals(0, db.recordCount(sessionId));
        FieldDefinition reps = tracker.fields.get(0);
        db.saveRecords(db.session(sessionId), Collections.singletonMap(reps.id, Collections.singletonMap(reps.key, 7)));
        flow.openSession(sessionId);
        assertEquals("7", find(TextInputLayout.class, layout -> "Wiederholungen".contentEquals(layout.getHint())).get(0).getEditText().getText().toString());
    }

    @Test
    public void deletingActiveSessionCancelsItsPendingSaveAndTimerTicks() {
        Tracker tracker = db.trackers().get(0);
        long id = db.createSession(tracker.id);
        flow.openSession(id);
        find(TextInputLayout.class, layout -> "Notiz".contentEquals(layout.getHint())).get(0).getEditText().setText("Not saved");
        find(Button.class, button -> "Start".contentEquals(button.getText())).get(0).performClick();
        find(Button.class, button -> "Menü".equals(button.getContentDescription())).get(0).performClick();
        Dialog dialog = ShadowDialog.getLatestDialog();
        List<Button> buttons = new ArrayList<>();
        collect(dialog.getWindow().getDecorView(), Button.class, button -> "Session löschen".contentEquals(button.getText()), buttons);
        buttons.get(0).performClick();
        shadowOf(Looper.getMainLooper()).idleFor(2, TimeUnit.SECONDS);
        assertNull(db.session(id));
        assertEquals(0, db.recordCount(id));
        assertTrue(flow.flushSession());
        assertEquals(1, sessionReturns);
    }

    @Test
    public void timerUsesMonotonicClockAndRestartHasOnlyOneTickChain() throws Exception {
        long id = db.createSession(db.trackers().get(0).id);
        flow.openSession(id);
        EditText timer = find(TextInputLayout.class, layout -> "Dauer".contentEquals(layout.getHint())).get(0).getEditText();
        Button toggle = find(Button.class, button -> "Start".contentEquals(button.getText())).get(0);
        toggle.performClick();
        java.lang.reflect.Field timerField = TrackerFlowUi.class.getDeclaredField("timers");
        timerField.setAccessible(true);
        Map<?, ?> timers = (Map<?, ?>) timerField.get(flow);
        assertEquals(60000L, android.os.SystemClock.elapsedRealtime() - (Long) timers.get("duration"));
        shadowOf(Looper.getMainLooper()).idleFor(100, TimeUnit.MILLISECONDS);
        toggle.performClick();
        assertTrue((Long) timer.getTag() >= 60100L);
        toggle.performClick();
        long resumedDuration = (Long) timer.getTag();
        int[] updates = {0};
        new AppUi(activity, new ThemeStore(activity)).onTextChanged(timer, () -> updates[0]++);
        shadowOf(Looper.getMainLooper()).idleFor(500, TimeUnit.MILLISECONDS);
        assertTrue((Long) timer.getTag() >= resumedDuration + 500);
        assertEquals(1, updates[0]);
        toggle.performClick();
        int stoppedUpdates = updates[0];
        shadowOf(Looper.getMainLooper()).idleFor(2, TimeUnit.SECONDS);
        assertEquals(stoppedUpdates, updates[0]);
        assertTrue(timers.isEmpty());
    }

    @Test
    public void sessionSaveFailureKeepsScreenAndDirtyChangesForRetry() throws Exception {
        Tracker tracker = db.trackers().get(0);
        long id = db.createSession(tracker.id);
        flow.openSession(id);
        EditText note = find(TextInputLayout.class, layout -> "Notiz".contentEquals(layout.getHint())).get(0).getEditText();
        note.setText("Retry me");
        db.getWritableDatabase().execSQL("CREATE TRIGGER reject_save BEFORE INSERT ON field_records BEGIN SELECT RAISE(ABORT,'test failure'); END");
        shadowOf(Looper.getMainLooper()).idleFor(700, TimeUnit.MILLISECONDS);
        assertEquals(0, db.recordCount(id));
        backAction.run();
        assertEquals(0, sessionReturns);
        assertFalse(flow.flushSession());
        db.getWritableDatabase().execSQL("DROP TRIGGER reject_save");
        backAction.run();
        assertEquals(1, sessionReturns);
        assertEquals("Retry me", new JSONObject(db.records(id).get(tracker.fields.get(2).id).valuesJson).getString("note"));
    }

    @Test
    public void destructiveMenuStylingDoesNotDependOnLanguageOrLabel() {
        ThemeStore theme = new ThemeStore(activity);
        AppUi ui = new AppUi(activity, theme);
        for (String language : new String[]{"de", "en", "es"}) {
            theme.setLanguage(language);
            ui.showActionMenu(null, ui.action("Löschen", () -> {}), ui.deleteAction("OK", () -> {}));
            Dialog dialog = ShadowDialog.getLatestDialog();
            List<MaterialButton> buttons = new ArrayList<>();
            collect(dialog.getWindow().getDecorView(), MaterialButton.class, button -> true, buttons);
            assertEquals(theme.surfaceColor(), buttons.get(0).getBackgroundTintList().getDefaultColor());
            assertEquals(theme.cautionFillColor(), buttons.get(1).getBackgroundTintList().getDefaultColor());
            dialog.dismiss();
        }
    }

    @Test
    public void editorDebouncesRenamesAndMigratesRecordsOnlyOnce() throws Exception {
        Tracker tracker = db.trackers().get(0);
        FieldDefinition field = tracker.fields.get(0);
        Session session = db.session(db.createSession(tracker.id));
        db.saveRecords(session, Collections.singletonMap(field.id, Collections.singletonMap(field.key, 42)));
        db.getWritableDatabase().execSQL("CREATE TABLE save_events(kind TEXT)");
        db.getWritableDatabase().execSQL("CREATE TRIGGER tracker_saved AFTER UPDATE ON trackers BEGIN INSERT INTO save_events VALUES('tracker'); END");
        db.getWritableDatabase().execSQL("CREATE TRIGGER record_renamed AFTER UPDATE OF valuesJson ON field_records BEGIN INSERT INTO save_events VALUES('record'); END");
        flow.editTracker(tracker.id);
        fieldNames().get(0).setText("A");
        shadowOf(Looper.getMainLooper()).idleFor(600, TimeUnit.MILLISECONDS);
        fieldNames().get(0).setText("Anzahl");
        shadowOf(Looper.getMainLooper()).idleFor(600, TimeUnit.MILLISECONDS);
        assertEquals(field.key, db.readTracker(tracker.id).fields.get(0).key);
        shadowOf(Looper.getMainLooper()).idleFor(100, TimeUnit.MILLISECONDS);
        assertEquals("anzahl", db.readTracker(tracker.id).fields.get(0).key);
        assertEquals(42, new JSONObject(db.records(session.id).get(field.id).valuesJson).getInt("anzahl"));
        try (android.database.Cursor cursor = db.getReadableDatabase().rawQuery("SELECT kind,COUNT(*) FROM save_events GROUP BY kind", null)) {
            assertEquals(2, cursor.getCount());
            while (cursor.moveToNext()) assertEquals(1, cursor.getInt(1));
        }
        backAction.run();
        assertEquals(1, trackerReturns);
    }

    @Test
    public void incompatibleFieldTypeBlocksAutosaveAndExitUntilCorrected() throws Exception {
        Tracker tracker = db.trackers().get(0);
        FieldDefinition field = tracker.fields.get(0);
        Session session = db.session(db.createSession(tracker.id));
        db.saveRecords(session, Collections.singletonMap(field.id, Collections.singletonMap(field.key, 42)));
        String before = BackupJsonRepository.exportAll(db);
        flow.editTracker(tracker.id);
        fieldNames().get(0).setText("Anzahl");
        MaterialAutoCompleteTextView type = find(MaterialAutoCompleteTextView.class, view -> true).get(0);
        type.setText("Text", false);
        type.getOnItemClickListener().onItemClick(null, null, 0, 0);

        idleEditor();
        backAction.run();

        assertEquals(0, trackerReturns);
        assertEquals("Text", type.getText().toString());
        assertEquals(before, BackupJsonRepository.exportAll(db));
        assertEquals("Speichern fehlgeschlagen: Feldtyp passt nicht zu gespeicherten Werten.",
                org.robolectric.shadows.ShadowToast.getTextOfLatestToast());
        type.setText("Ganzzahl", false);
        type.getOnItemClickListener().onItemClick(null, null, 1, 0);
        backAction.run();
        assertEquals(1, trackerReturns);
        assertEquals("int", db.readTracker(tracker.id).fields.get(0).type);
        assertEquals("anzahl", db.readTracker(tracker.id).fields.get(0).key);
        assertEquals(42, new JSONObject(db.records(session.id).get(field.id).valuesJson).getInt("anzahl"));
        assertEquals(1, BackupJsonRepository.importAll(db, BackupJsonRepository.exportAll(db)));
    }

    @Test
    public void editorFailedExitStaysOpenAndSuccessfulRetryFlushesDecimals() {
        Tracker tracker = db.trackers().get(0);
        flow.editTracker(tracker.id);
        EditText name = find(TextInputLayout.class, layout -> "Tracker-Name".contentEquals(layout.getHint())).get(0).getEditText();
        EditText decimals = find(TextInputLayout.class, layout -> "Nachkommastellen".contentEquals(layout.getHint())).get(1).getEditText();
        name.setText("Neu");
        decimals.setText("3");
        db.getWritableDatabase().execSQL("CREATE TRIGGER reject_editor BEFORE UPDATE ON trackers BEGIN SELECT RAISE(ABORT,'test failure'); END");
        backAction.run();
        assertEquals(0, trackerReturns);
        assertEquals("Training", db.readTracker(tracker.id).name);
        assertEquals(1, db.readTracker(tracker.id).fields.get(1).decimals);
        db.getWritableDatabase().execSQL("DROP TRIGGER reject_editor");
        backAction.run();
        assertEquals(1, trackerReturns);
        assertEquals("Neu", db.readTracker(tracker.id).name);
        assertEquals(3, db.readTracker(tracker.id).fields.get(1).decimals);
        idleEditor();
        assertEquals(1, trackerReturns);
    }

    @Test
    public void decimalCommaPersistsAndInvalidNumbersNeverOverwriteSavedValues() throws Exception {
        Tracker tracker = db.trackers().get(0);
        long id = db.createSession(tracker.id);
        flow.openSession(id);
        TextInputLayout layout = find(TextInputLayout.class, view -> "Zusatzgewicht".contentEquals(view.getHint())).get(0);
        EditText number = layout.getEditText();
        number.setText("2,5");
        idleEditor();
        assertEquals(2.5, new JSONObject(db.records(id).get(tracker.fields.get(1).id).valuesJson).getDouble("weight"), 0);
        find(Button.class, button -> "+".contentEquals(button.getText())).get(1).performClick();
        assertEquals("5.0", number.getText().toString());
        idleEditor();
        number.setText("1e999");
        assertNotNull(layout.getError());
        find(Button.class, button -> "+".contentEquals(button.getText())).get(1).performClick();
        assertEquals("1e999", number.getText().toString());
        idleEditor();
        assertEquals(5.0, new JSONObject(db.records(id).get(tracker.fields.get(1).id).valuesJson).getDouble("weight"), 0);
        backAction.run();
        assertEquals(0, sessionReturns);
        number.setText("");
        assertNull(layout.getError());
        idleEditor();
        assertTrue(new JSONObject(db.records(id).get(tracker.fields.get(1).id).valuesJson).isNull("weight"));
        number.setText("-2.5");
        idleEditor();
        assertEquals(-2.5, new JSONObject(db.records(id).get(tracker.fields.get(1).id).valuesJson).getDouble("weight"), 0);
        TextInputLayout integer = find(TextInputLayout.class, view -> "Wiederholungen".contentEquals(view.getHint())).get(0);
        integer.getEditText().setText(String.valueOf(Long.MAX_VALUE));
        find(Button.class, button -> "+".contentEquals(button.getText())).get(0).performClick();
        assertEquals(String.valueOf(Long.MAX_VALUE), integer.getEditText().getText().toString());
        assertNotNull(integer.getError());
    }

    @Test
    public void editorNumericOptionsRejectInvalidValuesWithFieldErrorsAndAcceptComma() {
        Tracker tracker = db.trackers().get(0);
        flow.editTracker(tracker.id);
        TextInputLayout increment = find(TextInputLayout.class, layout -> "Schrittweite".contentEquals(layout.getHint())).get(1);
        TextInputLayout decimals = find(TextInputLayout.class, layout -> "Nachkommastellen".contentEquals(layout.getHint())).get(1);
        increment.getEditText().setText("");
        idleEditor();
        assertNotNull(increment.getError());
        assertEquals(2.5, db.readTracker(tracker.id).fields.get(1).increment, 0);
        increment.getEditText().setText("2,5");
        decimals.getEditText().setText("1000000000000000000");
        idleEditor();
        assertNotNull(decimals.getError());
        assertNull(increment.getError());
        assertEquals(1, db.readTracker(tracker.id).fields.get(1).decimals);
        decimals.getEditText().setText("3");
        backAction.run();
        assertEquals(1, trackerReturns);
        assertNull(decimals.getError());
        assertEquals(3, db.readTracker(tracker.id).fields.get(1).decimals);
        assertEquals(2.5, db.readTracker(tracker.id).fields.get(1).increment, 0);
    }

    @Test
    public void editorExitFlushesConfirmedDeleteBeforeAnimationEndsAndOldCallbacksCannotSaveNewScreen() throws Exception {
        Tracker tracker = db.trackers().get(0);
        FieldDefinition removed = tracker.fields.get(0);
        Session session = db.session(db.createSession(tracker.id));
        db.saveRecords(session, Collections.singletonMap(removed.id, Collections.singletonMap(removed.key, 42)));
        flow.editTracker(tracker.id);
        find(TextView.class, view -> "⋮".contentEquals(view.getText())).get(0).performClick();
        Dialog dialog = ShadowDialog.getLatestDialog();
        List<Button> buttons = new ArrayList<>();
        collect(dialog.getWindow().getDecorView(), Button.class, button -> "Löschen".contentEquals(button.getText()), buttons);
        buttons.get(0).performClick();
        backAction.run();
        assertEquals(1, trackerReturns);
        assertEquals(3, db.readTracker(tracker.id).fields.size());
        assertEquals(0, db.recordCount(session.id));
        flow.createTracker();
        shadowOf(Looper.getMainLooper()).idleFor(700 + DeleteGestureHelper.REMOVE_AFTER_DELETE_MS, TimeUnit.MILLISECONDS);
        assertEquals(1, db.trackers().size());
        assertEquals(3, db.readTracker(tracker.id).fields.size());
    }

    @Test
    public void timerToggleKeepsPaletteAcrossStartStopAndReset() {
        ThemeStore theme = new ThemeStore(activity);
        long id = db.createSession(db.trackers().get(0).id);
        for (int mode : new int[]{ThemeStore.THEME_LIGHT, ThemeStore.THEME_DARK}) {
            theme.setThemeMode(mode);
            for (int accent = 0; accent < theme.accentCount(); accent++) {
                theme.setAccentIndex(accent);
                flow.openSession(id);
                Button toggle = find(Button.class, button -> "Start".contentEquals(button.getText())).get(0);
                assertEquals(theme.onAccentColor(), toggle.getCurrentTextColor());
                toggle.performClick();
                assertEquals(theme.dangerTextColor(), toggle.getCurrentTextColor());
                toggle.performClick();
                assertEquals(theme.onAccentColor(), toggle.getCurrentTextColor());
                toggle.performClick();
                find(Button.class, button -> "Reset".contentEquals(button.getText())).get(0).performClick();
                assertEquals(theme.onAccentColor(), toggle.getCurrentTextColor());
            }
        }
    }

    @Test
    @Config(qualifiers = "w360dp-h800dp-mdpi")
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    public void fieldSizesApplyToInputsButtonsAndPreviewWithoutClippingLargeText() {
        ThemeStore theme = new ThemeStore(activity);
        AppUi ui = new AppUi(activity, theme);
        theme.setSessionFieldsCollapsed(false);
        long id = db.createSession(db.trackers().get(0).id);
        android.content.res.Configuration configuration = new android.content.res.Configuration(activity.getResources().getConfiguration());
        configuration.fontScale = 2f;
        activity.getResources().updateConfiguration(configuration, activity.getResources().getDisplayMetrics());
        for (int size = 0; size < theme.fieldSizeCount(); size++) {
            theme.setFieldSizeIndex(size);
            for (int scale = 0; scale < theme.fontScaleCount(); scale++) {
                theme.setFontScaleIndex(scale);
                flow.openSession(id);
                EditText number = find(TextInputLayout.class, view -> "Wiederholungen".contentEquals(view.getHint())).get(0).getEditText();
                EditText timer = find(TextInputLayout.class, view -> "Dauer".contentEquals(view.getHint())).get(0).getEditText();
                EditText note = find(TextInputLayout.class, view -> "Notiz".contentEquals(view.getHint())).get(0).getEditText();
                note.setText("erste\nzweite\ndritte\nvierte\nfünfte\nsechste\nsiebte\nachte\nneunte\nzehnte\nelfte");
                measureScreen();
                assertEquals(new int[]{3, 6, 10}[size], note.getMaxLines());
                assertTrue(note.getLineCount() > note.getMaxLines());
                assertTrue(note.getHeight() >= note.getLineHeight() * note.getMaxLines());
                for (EditText input : new EditText[]{number, timer}) {
                    assertEquals(ui.px(48 + size * 8), input.getMinimumHeight());
                    assertTrue(input.getHeight() >= ui.sessionFieldHeight());
                    assertTrue(input.getLayout().getHeight() <= input.getHeight() - input.getCompoundPaddingTop() - input.getCompoundPaddingBottom());
                    assertEquals(ViewGroup.LayoutParams.WRAP_CONTENT, input.getLayoutParams().height);
                }
                for (Button button : find(Button.class, view -> "+".contentEquals(view.getText()) || "−".contentEquals(view.getText())
                        || "Start".contentEquals(view.getText()) || "Reset".contentEquals(view.getText()))) {
                    assertEquals(ui.sessionFieldHeight(), button.getMinimumHeight());
                    assertTrue(button.getHeight() >= ui.sessionFieldHeight());
                    assertTrue(button.getLayout().getHeight() <= button.getHeight() - button.getCompoundPaddingTop() - button.getCompoundPaddingBottom());
                }
                int numberHeight = number.getHeight();
                flow.closeScreen();
                LinearLayout root = new LinearLayout(activity);
                root.setOrientation(LinearLayout.VERTICAL);
                activity.setContentView(root);
                new SettingsUi(activity, theme, ui, () -> {}, () -> {}).render(root);
                measureScreen();
                EditText preview = find(TextInputLayout.class, view -> "Zahlfeld".contentEquals(view.getHint())).get(0).getEditText();
                assertEquals(numberHeight, preview.getHeight());
                assertEquals(ui.sessionFieldHeight(), preview.getMinimumHeight());
                assertEquals(ui.sessionTextMaxLines(), find(TextInputLayout.class, view -> "Textfeld".contentEquals(view.getHint())).get(0).getEditText().getMaxLines());
            }
        }
    }

    @Test
    public void trackerNamesLabelsDescriptionsAndValuesStayVerbatimInEveryLanguage() throws Exception {
        ThemeStore theme = new ThemeStore(activity);
        AppUi ui = new AppUi(activity, theme);
        theme.setSessionFieldsCollapsed(false);
        for (String name : new String[]{"Text", "Standard", "Gewicht"}) {
            long trackerId = TrackerJsonRepository.saveTracker(db, -1,
                    "{\"name\":\"" + name + "\",\"description\":\"Standard\",\"fields\":["
                            + "{\"key\":\"text\",\"label\":\"Text\",\"type\":\"string\",\"defaultValue\":\"Standard\"},"
                            + "{\"key\":\"standard\",\"label\":\"Standard\",\"type\":\"string\",\"defaultValue\":\"Gewicht\"},"
                            + "{\"key\":\"gewicht\",\"label\":\"Gewicht\",\"type\":\"string\",\"defaultValue\":\"Text\"}]}", true);
            long sessionId = db.createSession(trackerId);
            for (String language : new String[]{"de", "en", "es"}) {
                theme.setLanguage(language);
                flow.chooseTracker();
                assertEquals(1, find(TextView.class, view -> name.contentEquals(view.getText())).size());
                assertEquals(1, find(TextView.class, view -> ui.t("Tracker auswählen").contentEquals(view.getText())).size());
                flow.editTracker(trackerId);
                assertEquals(name, find(TextInputLayout.class, view -> ui.t("Tracker-Name").contentEquals(view.getHint())).get(0).getEditText().getText().toString());
                assertEquals("Standard", find(TextInputLayout.class, view -> ui.t("Beschreibung").contentEquals(view.getHint())).get(0).getEditText().getText().toString());
                List<TextInputLayout> names = find(TextInputLayout.class, view -> ui.t("Feldname").contentEquals(view.getHint()));
                String[] labels = {"Text", "Standard", "Gewicht"};
                for (int i = 0; i < labels.length; i++) {
                    String label = labels[i];
                    assertEquals(label, names.get(i).getEditText().getText().toString());
                    ViewGroup summarySlot = (ViewGroup) names.get(i).getParent();
                    assertEquals(label, ((TextView) ((ViewGroup) summarySlot.getChildAt(0)).getChildAt(0)).getText().toString());
                }
                assertEquals(ui.t("Text"), find(MaterialAutoCompleteTextView.class, view -> true).get(0).getText().toString());
                flow.openSession(sessionId);
                ViewGroup screen = (ViewGroup) ((ViewGroup) activity.findViewById(android.R.id.content)).getChildAt(0);
                assertEquals(name, ((TextView) ((ViewGroup) screen.getChildAt(0)).getChildAt(0)).getText().toString());
                assertEquals("Standard", find(TextInputLayout.class, view -> "Text".contentEquals(view.getHint())).get(0).getEditText().getText().toString());
                assertEquals("Gewicht", find(TextInputLayout.class, view -> "Standard".contentEquals(view.getHint())).get(0).getEditText().getText().toString());
                assertEquals("Text", find(TextInputLayout.class, view -> "Gewicht".contentEquals(view.getHint())).get(0).getEditText().getText().toString());
            }
        }
    }

    @Test
    public void accessibleEditorReorderUsesSameFieldOrderAndPreservesRecordsAfterDeletion() throws Exception {
        ThemeStore theme = new ThemeStore(activity);
        Tracker tracker = db.trackers().get(0);
        Session session = db.session(db.createSession(tracker.id));
        for (FieldDefinition field : tracker.fields) {
            db.saveRecords(session, Collections.singletonMap(field.id, Collections.singletonMap(field.key, "value-" + field.id)));
        }
        Map<Long, FieldRecord> before = db.records(session.id);
        for (String language : new String[]{"de", "en", "es"}) {
            theme.setLanguage(language);
            flow.editTracker(tracker.id);
            View handle = find(TextView.class, view -> "⠿".contentEquals(view.getText())).get(0);
            assertFalse(handle.performAccessibilityAction(R.id.accessibility_move_up, null));
            assertTrue(handle.performAccessibilityAction(R.id.accessibility_move_down, null));
            idleEditor();
            assertEquals(tracker.fields.get(1).id, db.readTracker(tracker.id).fields.get(0).id);
            assertTrue(handle.performAccessibilityAction(R.id.accessibility_move_up, null));
            idleEditor();
            assertEquals(tracker.fields.get(0).id, db.readTracker(tracker.id).fields.get(0).id);
        }
        theme.setLanguage("de");
        flow.editTracker(tracker.id);
        chooseFieldAction(1, "Löschen");
        View handle = find(TextView.class, view -> "⠿".contentEquals(view.getText())).get(0);
        assertTrue(handle.performAccessibilityAction(R.id.accessibility_move_down, null));
        idleEditor();
        Tracker saved = db.readTracker(tracker.id);
        assertEquals(tracker.fields.get(2).id, saved.fields.get(0).id);
        assertEquals(saved.fields.get(0).label, fieldNames().get(0).getText().toString());
        assertEquals(3, db.recordCount(session.id));
        for (FieldDefinition field : saved.fields) {
            FieldRecord record = db.records(session.id).get(field.id);
            assertEquals(before.get(field.id).id, record.id);
            assertEquals(before.get(field.id).createdAt, record.createdAt);
            assertEquals(before.get(field.id).updatedAt, record.updatedAt);
            assertEquals("value-" + field.id, new JSONObject(record.valuesJson).get(field.key));
        }
    }

    @Test
    @Config(qualifiers = "w360dp-h800dp-mdpi")
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    public void selectionExpansionNumericAndEditorControlsHaveAccessibleLabelsAndTouchTargets() {
        ThemeStore theme = new ThemeStore(activity);
        AppUi ui = new AppUi(activity, theme);
        theme.setFontScaleIndex(theme.fontScaleCount() - 1);
        theme.setSessionFieldsCollapsed(false);
        android.content.res.Configuration configuration = new android.content.res.Configuration(activity.getResources().getConfiguration());
        configuration.fontScale = 2f;
        activity.getResources().updateConfiguration(configuration, activity.getResources().getDisplayMetrics());
        Tracker tracker = db.trackers().get(0);
        for (String language : new String[]{"de", "en", "es"}) {
            theme.setLanguage(language);
            flow.chooseTracker();
            TextView open = find(TextView.class, view -> "›".contentEquals(view.getText())).get(0);
            assertEquals(ui.t("Neue Session") + ": " + tracker.name, open.getContentDescription());
            open.performClick();
            assertTrue(find(TextInputLayout.class, view -> "Wiederholungen".contentEquals(view.getHint())).size() > 0);
            Button plus = find(Button.class, view -> "+".contentEquals(view.getText())).get(0);
            assertEquals(ui.t("Wert erhöhen") + ": Wiederholungen", plus.getContentDescription());
            android.widget.ImageView expand = find(android.widget.ImageView.class, view -> view.isClickable()).get(0);
            assertEquals(ui.t("Feld einklappen") + ": Wiederholungen", expand.getContentDescription());
            expand.performClick();
            assertEquals(ui.t("Feld ausklappen") + ": Wiederholungen", expand.getContentDescription());
            assertEquals(ui.t("Eingeklappt"), androidx.core.view.ViewCompat.getStateDescription(expand));
            expand.performClick();
            Button timer = find(Button.class, view -> ui.t("Start").contentEquals(view.getText())).get(0);
            assertEquals(ui.t("Start") + ": Dauer", timer.getContentDescription());
            timer.performClick();
            assertEquals(ui.t("Stop") + ": Dauer", timer.getContentDescription());
            find(Button.class, view -> ui.t("Reset").contentEquals(view.getText())).get(0).performClick();
            assertEquals(ui.t("Start") + ": Dauer", timer.getContentDescription());
            flow.editTracker(tracker.id);
            for (android.widget.ImageView icon : find(android.widget.ImageView.class,
                    view -> view.getContentDescription() != null && view.getContentDescription().toString().startsWith(ui.t("Feld ausklappen")))) {
                icon.performClick();
            }
            measureScreen();
            for (TextView icon : find(TextView.class, view -> "⠿".contentEquals(view.getText()) || "⋮".contentEquals(view.getText()))) {
                assertTrue(icon.getWidth() >= ui.buttonHeight());
                assertTrue(icon.getHeight() >= ui.buttonHeight());
                assertTrue(icon.getContentDescription().toString().contains(": "));
            }
            for (android.widget.ImageView icon : find(android.widget.ImageView.class, view -> view.isClickable() && view.isShown())) {
                assertTrue(icon.getWidth() >= ui.buttonHeight());
                assertTrue(icon.getHeight() >= ui.buttonHeight());
                assertNotNull(icon.getContentDescription());
            }
            for (MaterialCheckBox checkbox : find(MaterialCheckBox.class, View::isShown)) {
                assertTrue(checkbox.getHeight() >= ui.buttonHeight());
                assertTrue(checkbox.getLayout().getHeight() <= checkbox.getHeight() - checkbox.getCompoundPaddingTop() - checkbox.getCompoundPaddingBottom());
            }
        }
    }

    @Test
    public void reorderHandleTapOpensKeyboardMenuButDragAndCancelNeverClick() {
        flow.editTracker(db.trackers().get(0).id);
        View handle = find(TextView.class, view -> "⠿".contentEquals(view.getText())).get(0);
        int dialogs = ShadowDialog.getShownDialogs().size();
        touch(handle, MotionEvent.ACTION_DOWN, 0);
        touch(handle, MotionEvent.ACTION_MOVE, 20);
        touch(handle, MotionEvent.ACTION_CANCEL, 20);
        assertEquals(dialogs, ShadowDialog.getShownDialogs().size());
        touch(handle, MotionEvent.ACTION_DOWN, 0);
        touch(handle, MotionEvent.ACTION_MOVE, 20);
        touch(handle, MotionEvent.ACTION_UP, 20);
        assertEquals(dialogs, ShadowDialog.getShownDialogs().size());
        touch(handle, MotionEvent.ACTION_DOWN, 0);
        touch(handle, MotionEvent.ACTION_UP, 0);
        Dialog menu = ShadowDialog.getLatestDialog();
        assertNotNull(menu);
        assertTrue(menu.isShowing());
        menu.dismiss();
    }

    @Test
    public void requiredFieldsShowCompletionButMissingValuesStillAutosaveAndAllowExit() throws Exception {
        long trackerId = TrackerJsonRepository.saveTracker(db, -1,
                "{\"name\":\"Standard\",\"fields\":["
                        + "{\"key\":\"text\",\"label\":\"Text\",\"type\":\"string\",\"required\":true},"
                        + "{\"key\":\"int\",\"label\":\"Ganzzahl\",\"type\":\"int\",\"required\":true},"
                        + "{\"key\":\"float\",\"label\":\"Gewicht\",\"type\":\"float\",\"required\":true},"
                        + "{\"key\":\"timer\",\"label\":\"Timer\",\"type\":\"duration\",\"required\":true}]}", true);
        ThemeStore theme = new ThemeStore(activity);
        AppUi ui = new AppUi(activity, theme);
        theme.setSessionFieldsCollapsed(true);
        Session session = db.session(db.createSession(trackerId));
        for (String language : new String[]{"de", "en", "es"}) {
            theme.setLanguage(language);
            flow.openSession(session.id);
            List<TextView> missing = find(TextView.class, view -> ui.t("Pflichtfeld: Wert fehlt").contentEquals(view.getText()));
            assertEquals(4, missing.size());
            for (TextView status : missing) assertTrue(status.isShown());
            assertTrue(flow.flushSession());
            assertEquals(4, db.recordCount(session.id));
            Map<Long, FieldRecord> before = db.records(session.id);
            List<TextInputLayout> layouts = find(TextInputLayout.class, view -> true);
            assertEquals(4, layouts.size());
            layouts.get(0).getEditText().setText("Standard");
            layouts.get(1).getEditText().setText("0");
            layouts.get(2).getEditText().setText("0,0");
            find(Button.class, view -> ui.t("Start").contentEquals(view.getText())).get(0).performClick();
            shadowOf(Looper.getMainLooper()).idleFor(500, TimeUnit.MILLISECONDS);
            assertEquals(4, find(TextView.class, view -> ui.t("Pflichtfeld: ausgefüllt").contentEquals(view.getText())).size());
            layouts.get(1).getEditText().setText("-");
            assertNotNull(layouts.get(1).getError());
            assertEquals(ui.t("Pflichtfeld: ungültiger Wert"), missing.get(1).getText().toString());
            layouts.get(1).getEditText().setText("0");
            find(Button.class, view -> ui.t("Reset").contentEquals(view.getText())).get(0).performClick();
            for (int index = 0; index < 3; index++) layouts.get(index).getEditText().setText("");
            idleEditor();
            assertEquals(4, find(TextView.class, view -> ui.t("Pflichtfeld: Wert fehlt").contentEquals(view.getText())).size());
            assertTrue(flow.flushSession());
            for (FieldRecord record : db.records(session.id).values()) {
                assertEquals(before.get(record.fieldId).id, record.id);
                assertEquals(before.get(record.fieldId).createdAt, record.createdAt);
            }
            assertTrue(new JSONObject(db.records(session.id).get(db.readTracker(trackerId).fields.get(1).id).valuesJson).isNull("int"));
            backAction.run();
            assertFalse(flow.hasOpenScreen());
        }
        assertEquals(3, sessionReturns);
    }

    @Test
    public void requiredTimerTicksUpdateCompletionOnlyOnceAndDoNotWriteEveryTick() throws Exception {
        long trackerId = TrackerJsonRepository.saveTracker(db, -1,
                "{\"name\":\"Timer\",\"fields\":[{\"key\":\"timer\",\"label\":\"Timer\",\"type\":\"duration\",\"required\":true}]}", true);
        ThemeStore theme = new ThemeStore(activity);
        theme.setSessionFieldsCollapsed(false);
        long sessionId = db.createSession(trackerId);
        flow.openSession(sessionId);
        TextView status = find(TextView.class, view -> "Pflichtfeld: Wert fehlt".contentEquals(view.getText())).get(0);
        int[] announcements = {0};
        status.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence value, int start, int count, int after) { }
            @Override public void onTextChanged(CharSequence value, int start, int before, int count) { announcements[0]++; }
            @Override public void afterTextChanged(android.text.Editable value) { }
        });
        find(Button.class, view -> "Start".contentEquals(view.getText())).get(0).performClick();
        idleEditor();
        FieldRecord saved = db.records(sessionId).values().iterator().next();
        shadowOf(Looper.getMainLooper()).idleFor(3, TimeUnit.SECONDS);
        assertEquals("Pflichtfeld: ausgefüllt", status.getText().toString());
        assertEquals(1, announcements[0]);
        assertEquals(saved.updatedAt, db.records(sessionId).values().iterator().next().updatedAt);
        find(Button.class, view -> "Reset".contentEquals(view.getText())).get(0).performClick();
        assertEquals("Pflichtfeld: Wert fehlt", status.getText().toString());
        assertEquals(2, announcements[0]);
        assertTrue(flow.flushSession());
    }

    private void measureScreen() {
        View root = activity.findViewById(android.R.id.content);
        root.measure(View.MeasureSpec.makeMeasureSpec(360, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(800, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, 360, 800);
    }

    private void chooseFieldAction(int index, String label) {
        find(android.widget.TextView.class, view -> "⋮".contentEquals(view.getText())).get(index).performClick();
        Dialog dialog = ShadowDialog.getLatestDialog();
        assertNotNull(dialog);
        List<Button> buttons = new ArrayList<>();
        collect(dialog.getWindow().getDecorView(), Button.class, button -> label.contentEquals(button.getText()), buttons);
        assertEquals(1, buttons.size());
        buttons.get(0).performClick();
        shadowOf(Looper.getMainLooper()).idleFor(700 + DeleteGestureHelper.REMOVE_AFTER_DELETE_MS, TimeUnit.MILLISECONDS);
    }

    private void idleEditor() {
        shadowOf(Looper.getMainLooper()).idleFor(700, TimeUnit.MILLISECONDS);
    }

    private List<EditText> fieldNames() {
        List<EditText> inputs = new ArrayList<>();
        for (TextInputLayout layout : find(TextInputLayout.class, view -> "Feldname".contentEquals(view.getHint()))) {
            inputs.add(layout.getEditText());
        }
        return inputs;
    }

    private <T extends View> List<T> find(Class<T> type, Predicate<T> predicate) {
        List<T> views = new ArrayList<>();
        collect(activity.findViewById(android.R.id.content), type, predicate, views);
        return views;
    }

    private <T extends View> void collect(View view, Class<T> type, Predicate<T> predicate, List<T> views) {
        if (type.isInstance(view) && predicate.test(type.cast(view))) {
            views.add(type.cast(view));
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                collect(group.getChildAt(i), type, predicate, views);
            }
        }
    }

    private void dragField(int index, int direction) {
        View content = activity.findViewById(android.R.id.content);
        content.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(1920, View.MeasureSpec.EXACTLY));
        content.layout(0, 0, 1080, 1920);
        View handle = find(TextView.class, view -> "⠿".contentEquals(view.getText())).get(index);
        ViewGroup container = (ViewGroup) handle.getParent().getParent().getParent();
        View sibling = container.getChildAt(index + direction);
        ViewGroup.MarginLayoutParams margins = (ViewGroup.MarginLayoutParams) sibling.getLayoutParams();
        float delta = direction * (sibling.getHeight() + margins.topMargin + margins.bottomMargin) * 0.75f;
        touch(handle, MotionEvent.ACTION_DOWN, 0);
        touch(handle, MotionEvent.ACTION_MOVE, delta);
        touch(handle, MotionEvent.ACTION_UP, delta);
        idleEditor();
    }

    private void touchAtScreenY(View view, int action, float rawY) {
        int[] location = new int[2];
        view.getLocationOnScreen(location);
        MotionEvent event = MotionEvent.obtain(0, SystemClock.uptimeMillis(), action,
                location[0] + view.getWidth() / 2f, rawY, 0);
        event.offsetLocation(-location[0], -location[1]);
        view.dispatchTouchEvent(event);
        event.recycle();
    }

    private void touch(View view, int action, float y) {
        MotionEvent event = MotionEvent.obtain(0, 10, action, 0, y, 0);
        view.dispatchTouchEvent(event);
        event.recycle();
    }
}
